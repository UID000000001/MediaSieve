package com.mediasieve.app.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediasieve.app.MediaSieveApp
import com.mediasieve.app.data.ai.DeviceDisplayProfile
import com.mediasieve.app.data.ai.SmartClassifier
import com.mediasieve.app.data.db.AiAnalysisEntity
import com.mediasieve.app.data.db.AppDatabase
import com.mediasieve.app.data.db.CategoryEntity
import com.mediasieve.app.data.db.OperationEntity
import com.mediasieve.app.data.db.PinnedFolderEntity
import com.mediasieve.app.data.db.RecentFolderEntity
import com.mediasieve.app.data.db.TrashEntity
import com.mediasieve.app.data.model.CategoryTarget
import com.mediasieve.app.data.model.ConflictPolicy
import com.mediasieve.app.data.model.FilterState
import com.mediasieve.app.data.model.FolderSummary
import com.mediasieve.app.data.model.MediaItem
import com.mediasieve.app.data.model.OperationAction
import com.mediasieve.app.data.model.OperationRecord
import com.mediasieve.app.data.model.SmartBucket
import com.mediasieve.app.data.model.TrashEntry
import com.mediasieve.app.data.prefs.AppSettings
import com.mediasieve.app.data.storage.DirectoryEntry
import com.mediasieve.app.data.storage.FileOpOutcome
import com.mediasieve.app.data.storage.MediaMetadataExtractor
import com.mediasieve.app.domain.FilterEngine
import com.mediasieve.app.security.PinHasher
import com.mediasieve.app.ui.theme.BackgroundImageManager
import com.mediasieve.app.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import com.mediasieve.app.BuildConfig
import com.mediasieve.app.data.legal.LegalDocuments
import com.mediasieve.app.data.update.UpdateCheckResult
import com.mediasieve.app.data.update.UpdateChecker
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class WorkspaceUiState(
    val hasStoragePermission: Boolean = false,
    val quickFolders: List<FolderSummary> = emptyList(),
    val pinnedFolderCounts: Map<String, Int> = emptyMap(),
    val isDiscoveringFolders: Boolean = false,
    val currentFolderPath: String? = null,
    val currentFolderName: String = "",
    val includeSubfolders: Boolean = false,
    val allItems: List<MediaItem> = emptyList(),
    val isScanning: Boolean = false,
    val scanDone: Int = 0,
    val scanTotal: Int = 0,
    val isAiScanning: Boolean = false,
    val aiScanModeLabel: String = "",
    val aiDone: Int = 0,
    val aiTotal: Int = 0,
    val isBatchOperating: Boolean = false,
    val batchDone: Int = 0,
    val batchTotal: Int = 0,
    val filterState: FilterState = FilterState(),
    val selectedPaths: Set<String> = emptySet(),
    val triageIndex: Int = 0,
    val sessionOrganizedCount: Int = 0,
    val discreetMode: Boolean = false,
    val isAppLocked: Boolean = false,
    val unlockPromptTitle: String? = null,
    val isRecoveryResetStepOpen: Boolean = false,
    val latestGeneratedRecoveryCode: String? = null,
    val isImportingBackground: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val updateCheckResult: UpdateCheckResult? = null,
    val snackbarMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app: MediaSieveApp = application as MediaSieveApp
    private val db = app.database
    private val settingsStore = app.settingsStore
    private val folderRepo = app.folderRepository
    private val fileOps = app.fileOperationManager
    private val aiAnalyzer = app.aiAnalyzer

    private val displayProfile: DeviceDisplayProfile = resolveDisplayProfile(application)

    private val _uiState = MutableStateFlow(WorkspaceUiState())
    val uiState: StateFlow<WorkspaceUiState> = _uiState.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val categories: StateFlow<List<CategoryTarget>> = db.categoryDao().observeAll()
        .map { list -> list.map { it.toModel() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val trashEntries: StateFlow<List<TrashEntry>> = db.trashDao().observeAll()
        .map { list -> list.map { it.toModel() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val operationHistory: StateFlow<List<OperationRecord>> = db.operationDao().observeRecent()
        .map { list -> list.map { it.toModel() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentFolders: StateFlow<List<RecentFolderEntity>> = db.recentFolderDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pinnedFolders: StateFlow<List<PinnedFolderEntity>> = db.pinnedFolderDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val filteredItems: StateFlow<List<MediaItem>> = _uiState
        .map { state -> FilterEngine.apply(state.allItems, state.filterState) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val bucketCounts: StateFlow<Map<SmartBucket, Int>> = _uiState
        .map { state -> FilterEngine.countBuckets(state.allItems) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val visibleCategories: StateFlow<List<CategoryTarget>> = combine(
        categories,
        settings,
        _uiState.map { it.discreetMode }
    ) { cats, prefs, discreet ->
        if (discreet && prefs.hidePrivateInDiscreet) {
            cats.filterNot { it.isPrivate }
        } else {
            cats
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var scanJob: Job? = null
    private var aiScanJob: Job? = null
    private var pendingUnlockCallback: (() -> Unit)? = null

    init {
        viewModelScope.launch {
            seedDefaultCategoriesIfEmpty()
            val initialSettings = settingsStore.settingsFlow.first()
            _uiState.update {
                it.copy(
                    discreetMode = initialSettings.defaultDiscreetBlur,
                    isAppLocked = initialSettings.hasPin && initialSettings.appLockOnLaunch
                )
            }
            refreshStoragePermission()
        }
        viewModelScope.launch {
            pinnedFolders.collect { list ->
                refreshPinnedFolderCounts(list)
            }
        }
    }

    private suspend fun seedDefaultCategoriesIfEmpty() = withContext(Dispatchers.IO) {
        if (db.categoryDao().count() == 0) {
            db.categoryDao().insertAll(AppDatabase.defaultCategories())
        }
    }

    fun refreshStoragePermission() {
        val granted = checkHasAllFilesPermission()
        _uiState.update { it.copy(hasStoragePermission = granted) }
        if (granted) {
            discoverQuickFolders()
            viewModelScope.launch { refreshPinnedFolderCounts(pinnedFolders.value) }
        }
    }

    fun checkHasAllFilesPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun discoverQuickFolders() {
        viewModelScope.launch {
            _uiState.update { it.copy(isDiscoveringFolders = true) }
            val discovered = withContext(Dispatchers.IO) {
                folderRepo.discoverQuickFolders()
            }
            refreshPinnedFolderCounts(pinnedFolders.value)
            _uiState.update {
                it.copy(
                    quickFolders = discovered,
                    isDiscoveringFolders = false
                )
            }
        }
    }

    private suspend fun refreshPinnedFolderCounts(pinned: List<PinnedFolderEntity>) {
        if (pinned.isEmpty() || !checkHasAllFilesPermission()) return
        val counts = withContext(Dispatchers.IO) {
            pinned.associate { entity ->
                val dir = File(entity.path)
                val count = if (dir.exists() && dir.isDirectory) {
                    if (entity.includeSubfolders) {
                        folderRepo.collectMediaFiles(entity.path, includeSubfolders = true).size
                    } else {
                        folderRepo.countDirectMedia(dir)
                    }
                } else {
                    0
                }
                entity.path to count
            }
        }
        _uiState.update { it.copy(pinnedFolderCounts = counts) }
    }

    // ==================== Pinned Folders ====================

    fun pinFolder(path: String, includeSubfolders: Boolean = false, customName: String? = null) {
        val dir = File(path)
        val displayName = customName?.takeIf { it.isNotBlank() } ?: dir.name.ifBlank { path }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val currentCount = db.pinnedFolderDao().getAll().size
                db.pinnedFolderDao().upsert(
                    PinnedFolderEntity(
                        path = path,
                        displayName = displayName,
                        includeSubfolders = includeSubfolders,
                        pinnedAtMs = System.currentTimeMillis(),
                        sortOrder = currentCount
                    )
                )
            }
            showMessage("已将「$displayName」固定到首页")
        }
    }

    fun unpinFolder(path: String) {
        val displayName = File(path).name.ifBlank { path }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                db.pinnedFolderDao().deleteByPath(path)
            }
            showMessage("已取消固定「$displayName」")
        }
    }

    fun togglePinFolder(path: String, includeSubfolders: Boolean = false) {
        val alreadyPinned = pinnedFolders.value.any { it.path == path }
        if (alreadyPinned) {
            unpinFolder(path)
        } else {
            pinFolder(path, includeSubfolders)
        }
    }

    suspend fun listDirectoryChildren(parentPath: String, showHidden: Boolean): List<DirectoryEntry> {
        return withContext(Dispatchers.IO) {
            folderRepo.listSubdirectories(parentPath, showHidden)
        }
    }

    suspend fun createSubfolder(parentPath: String, name: String): File? {
        return withContext(Dispatchers.IO) {
            folderRepo.createSubfolder(parentPath, name)
        }
    }

    fun storageRootPath(): String = folderRepo.storageRoot.absolutePath

    // ==================== Folder Scanning ====================

    fun openFolder(folderPath: String, includeSubfolders: Boolean = false) {
        val dir = File(folderPath)
        val displayName = dir.name.ifBlank { folderPath }
        scanJob?.cancel()
        aiScanJob?.cancel()

        _uiState.update {
            it.copy(
                currentFolderPath = folderPath,
                currentFolderName = displayName,
                includeSubfolders = includeSubfolders,
                allItems = emptyList(),
                selectedPaths = emptySet(),
                filterState = FilterState(),
                triageIndex = 0,
                sessionOrganizedCount = 0,
                isScanning = true,
                scanDone = 0,
                scanTotal = 0,
                isAiScanning = false,
                aiDone = 0,
                aiTotal = 0
            )
        }

        scanJob = viewModelScope.launch {
            withContext(Dispatchers.IO) {
                db.recentFolderDao().upsert(
                    RecentFolderEntity(
                        path = folderPath,
                        displayName = displayName,
                        lastOpenedMs = System.currentTimeMillis(),
                        includeSubfolders = includeSubfolders
                    )
                )
            }

            val files = withContext(Dispatchers.IO) {
                folderRepo.collectMediaFiles(folderPath, includeSubfolders)
            }
            val aiCacheMap = withContext(Dispatchers.IO) {
                db.aiAnalysisDao().getAll().associateBy { it.filePath }
            }

            _uiState.update { it.copy(scanTotal = files.size, scanDone = 0) }
            if (files.isEmpty()) {
                _uiState.update { it.copy(isScanning = false) }
                return@launch
            }

            val extracted = ArrayList<MediaItem>(files.size)
            val semaphore = Semaphore(6)
            val chunkSize = 48

            for (chunk in files.chunked(chunkSize)) {
                if (!isActive) return@launch
                val chunkItems = withContext(Dispatchers.IO) {
                    coroutineScope {
                        chunk.map { file ->
                            async {
                                semaphore.withPermit {
                                    val cached = aiCacheMap[file.absolutePath]?.takeIf {
                                        it.fileSize == file.length() &&
                                            it.lastModifiedMs == file.lastModified()
                                    }?.toSignals()
                                    MediaMetadataExtractor.extract(
                                        file = file,
                                        cachedAiSignals = cached,
                                        displayProfile = displayProfile
                                    )
                                }
                            }
                        }.awaitAll().filterNotNull()
                    }
                }
                extracted.addAll(chunkItems)
                val snapshot = extracted.toList()
                _uiState.update {
                    it.copy(
                        allItems = snapshot,
                        scanDone = snapshot.size.coerceAtMost(files.size)
                    )
                }
            }

            _uiState.update { it.copy(isScanning = false, scanDone = files.size) }
        }
    }

    fun toggleIncludeSubfolders() {
        val current = _uiState.value.currentFolderPath ?: return
        openFolder(current, includeSubfolders = !_uiState.value.includeSubfolders)
    }

    fun rescanCurrentFolder() {
        val current = _uiState.value.currentFolderPath ?: return
        openFolder(current, includeSubfolders = _uiState.value.includeSubfolders)
    }

    // ==================== Fast Visual Feature Scan & On-Device ML Kit AI Scan ====================

    fun startVisualScan(onlyFiltered: Boolean = false) {
        if (_uiState.value.isAiScanning) return
        val targets = (if (onlyFiltered) filteredItems.value else _uiState.value.allItems)
            .filter { it.aiSignals?.visualAnalyzed != true }

        if (targets.isEmpty()) {
            showMessage("当前所有媒体已完成视觉特征分析")
            return
        }

        aiScanJob?.cancel()
        _uiState.update {
            it.copy(
                isAiScanning = true,
                aiScanModeLabel = "极速视觉特征分析中 · 识别二次元/截图/实拍/色彩",
                aiDone = 0,
                aiTotal = targets.size
            )
        }

        aiScanJob = viewModelScope.launch {
            var completed = 0
            val chunkSize = 12
            val semaphore = Semaphore(4)

            for (chunk in targets.chunked(chunkSize)) {
                if (!isActive) break
                val analyzedPairs = coroutineScope {
                    chunk.map { item ->
                        async {
                            semaphore.withPermit {
                                val signals = aiAnalyzer.analyzeVisualOnly(item, item.aiSignals)
                                item to signals
                            }
                        }
                    }.awaitAll()
                }
                val updatedMap = HashMap<String, com.mediasieve.app.data.model.AiSignals>()
                withContext(Dispatchers.IO) {
                    for ((item, signals) in analyzedPairs) {
                        completed++
                        if (signals != null) {
                            db.aiAnalysisDao().upsert(
                                AiAnalysisEntity.fromSignals(
                                    path = item.path,
                                    size = item.sizeBytes,
                                    lastModified = item.lastModifiedMs,
                                    signals = signals
                                )
                            )
                            updatedMap[item.path] = signals
                        }
                    }
                }
                _uiState.update { state ->
                    val updatedList = if (updatedMap.isEmpty()) {
                        state.allItems
                    } else {
                        state.allItems.map { existing ->
                            val sig = updatedMap[existing.path]
                            if (sig != null) {
                                SmartClassifier.applyClassification(
                                    existing.copy(aiSignals = sig),
                                    displayProfile
                                )
                            } else {
                                existing
                            }
                        }
                    }
                    state.copy(allItems = updatedList, aiDone = completed)
                }
            }
            _uiState.update { it.copy(isAiScanning = false, aiScanModeLabel = "") }
            showMessage("极速视觉特征分析完成 ($completed/${targets.size})")
        }
    }

    fun startAiScan(onlyFiltered: Boolean = false) {
        if (_uiState.value.isAiScanning) return
        val targets = (if (onlyFiltered) filteredItems.value else _uiState.value.allItems)
            .filter { it.aiSignals?.mlKitAnalyzed != true }

        if (targets.isEmpty()) {
            showMessage("当前所有媒体已完成本地 AI + 视觉融合分析")
            return
        }

        aiScanJob?.cancel()
        _uiState.update {
            it.copy(
                isAiScanning = true,
                aiScanModeLabel = "本地 ML Kit + 视觉特征融合分析中 · 人脸/文字/画风",
                aiDone = 0,
                aiTotal = targets.size
            )
        }

        aiScanJob = viewModelScope.launch {
            var completed = 0
            for (item in targets) {
                if (!isActive) break
                val signals = aiAnalyzer.analyze(item, item.aiSignals)
                completed++
                if (signals != null) {
                    withContext(Dispatchers.IO) {
                        db.aiAnalysisDao().upsert(
                            AiAnalysisEntity.fromSignals(
                                path = item.path,
                                size = item.sizeBytes,
                                lastModified = item.lastModifiedMs,
                                signals = signals
                            )
                        )
                    }
                    _uiState.update { state ->
                        val updatedList = state.allItems.map { existing ->
                            if (existing.path == item.path) {
                                SmartClassifier.applyClassification(
                                    existing.copy(aiSignals = signals),
                                    displayProfile
                                )
                            } else {
                                existing
                            }
                        }
                        state.copy(allItems = updatedList, aiDone = completed)
                    }
                } else {
                    _uiState.update { it.copy(aiDone = completed) }
                }
            }
            _uiState.update { it.copy(isAiScanning = false, aiScanModeLabel = "") }
            showMessage("本地 AI + 视觉融合分析完成 ($completed/${targets.size})")
        }
    }

    fun stopAiScan() {
        aiScanJob?.cancel()
        aiScanJob = null
        _uiState.update { it.copy(isAiScanning = false, aiScanModeLabel = "") }
        showMessage("已暂停分析（已完成的结果已自动缓存）")
    }

    // ==================== Filtering & Selection ====================

    fun updateFilter(transform: (FilterState) -> FilterState) {
        _uiState.update { state ->
            state.copy(
                filterState = transform(state.filterState),
                triageIndex = 0
            )
        }
    }

    fun selectBucket(bucket: SmartBucket?) {
        updateFilter { it.copy(selectedBucket = bucket) }
    }

    fun clearAllFilters() {
        updateFilter { FilterState(sortOption = it.sortOption) }
    }

    fun toggleSelection(path: String) {
        _uiState.update { state ->
            val next = if (path in state.selectedPaths) {
                state.selectedPaths - path
            } else {
                state.selectedPaths + path
            }
            state.copy(selectedPaths = next)
        }
    }

    fun selectAllFiltered() {
        val allPaths = filteredItems.value.map { it.path }.toSet()
        _uiState.update { it.copy(selectedPaths = allPaths) }
    }

    fun invertSelectionFiltered() {
        val visible = filteredItems.value.map { it.path }.toSet()
        _uiState.update { state ->
            val next = (visible - state.selectedPaths)
            state.copy(selectedPaths = next)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedPaths = emptySet()) }
    }

    fun setTriageIndex(index: Int) {
        val maxIdx = (filteredItems.value.size - 1).coerceAtLeast(0)
        _uiState.update { it.copy(triageIndex = index.coerceIn(0, maxIdx)) }
    }

    fun openTriageAt(path: String) {
        val idx = filteredItems.value.indexOfFirst { it.path == path }.coerceAtLeast(0)
        _uiState.update { it.copy(triageIndex = idx) }
    }

    // ==================== Classify / Move / Copy / Trash / Undo ====================

    fun classifySingleItem(item: MediaItem, category: CategoryTarget) {
        classifyItems(listOf(item), category)
    }

    fun classifySelectedItems(category: CategoryTarget) {
        val selected = _uiState.value.selectedPaths
        if (selected.isEmpty()) return
        val targets = _uiState.value.allItems.filter { it.path in selected }
        classifyItems(targets, category)
    }

    fun classifyItems(items: List<MediaItem>, category: CategoryTarget) {
        if (items.isEmpty()) return
        val prefs = settings.value
        val isCopy = prefs.copyInsteadOfMove
        val policy = prefs.conflictPolicy
        val batchId = UUID.randomUUID().toString()
        val displayCatName = category.effectiveName(_uiState.value.discreetMode, prefs.disguisePrivateNames)

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBatchOperating = items.size > 1,
                    batchDone = 0,
                    batchTotal = items.size
                )
            }

            val movedPaths = HashSet<String>()
            val records = ArrayList<OperationEntity>(items.size)
            var skippedCount = 0
            var failedCount = 0
            val targetDir = File(category.targetPath)

            withContext(Dispatchers.IO) {
                items.forEachIndexed { idx, item ->
                    when (
                        val outcome = fileOps.moveOrCopy(
                            sourceFile = File(item.path),
                            targetDir = targetDir,
                            isCopy = isCopy,
                            conflictPolicy = policy,
                            ensureNoMedia = category.createNoMedia
                        )
                    ) {
                        is FileOpOutcome.Success -> {
                            if (!isCopy) movedPaths.add(item.path)
                            records.add(
                                OperationEntity(
                                    batchId = batchId,
                                    action = if (isCopy) OperationAction.COPY.name else OperationAction.MOVE.name,
                                    sourcePath = outcome.sourcePath,
                                    destinationPath = outcome.destinationPath,
                                    categoryName = category.name,
                                    sizeBytes = outcome.sizeBytes,
                                    originalLastModifiedMs = outcome.originalLastModifiedMs,
                                    timestampMs = System.currentTimeMillis()
                                )
                            )
                        }
                        is FileOpOutcome.Skipped -> skippedCount++
                        is FileOpOutcome.Failure -> failedCount++
                    }
                    if (items.size > 1) {
                        _uiState.update { it.copy(batchDone = idx + 1) }
                    }
                }
                if (records.isNotEmpty()) {
                    db.operationDao().insertAll(records)
                }
            }

            _uiState.update { state ->
                val remaining = if (movedPaths.isEmpty()) {
                    state.allItems
                } else {
                    state.allItems.filterNot { it.path in movedPaths }
                }
                val newFilteredCount = FilterEngine.apply(remaining, state.filterState).size
                val clampedIndex = if (newFilteredCount == 0) 0 else state.triageIndex.coerceAtMost(newFilteredCount - 1)
                state.copy(
                    allItems = remaining,
                    selectedPaths = state.selectedPaths - movedPaths,
                    triageIndex = clampedIndex,
                    sessionOrganizedCount = state.sessionOrganizedCount + records.size,
                    isBatchOperating = false
                )
            }

            val verb = if (isCopy) "已复制" else "已归类"
            val summary = buildString {
                append("$verb ${records.size} 项 → 「$displayCatName」")
                if (category.createNoMedia) append(" (.nomedia)")
                if (skippedCount > 0) append(" · 跳过 $skippedCount")
                if (failedCount > 0) append(" · 失败 $failedCount")
            }
            showMessage(summary)
        }
    }

    fun transferSingleItemToFolder(
        item: MediaItem,
        targetDirPath: String,
        isCopy: Boolean,
        ensureNoMedia: Boolean
    ) {
        transferItemsToFolder(listOf(item), targetDirPath, isCopy, ensureNoMedia)
    }

    fun transferSelectedToFolder(
        targetDirPath: String,
        isCopy: Boolean,
        ensureNoMedia: Boolean
    ) {
        val selected = _uiState.value.selectedPaths
        if (selected.isEmpty()) return
        val targets = _uiState.value.allItems.filter { it.path in selected }
        transferItemsToFolder(targets, targetDirPath, isCopy, ensureNoMedia)
    }

    fun transferItemsToFolder(
        items: List<MediaItem>,
        targetDirPath: String,
        isCopy: Boolean,
        ensureNoMedia: Boolean
    ) {
        if (items.isEmpty()) return
        val prefs = settings.value
        val policy = prefs.conflictPolicy
        val batchId = UUID.randomUUID().toString()
        val targetDir = File(targetDirPath)
        val folderLabel = targetDir.name.ifBlank { targetDirPath }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBatchOperating = items.size > 1,
                    batchDone = 0,
                    batchTotal = items.size
                )
            }

            val movedPaths = HashSet<String>()
            val processedPaths = HashSet<String>()
            val records = ArrayList<OperationEntity>(items.size)
            var skippedCount = 0
            var failedCount = 0

            withContext(Dispatchers.IO) {
                items.forEachIndexed { idx, item ->
                    when (
                        val outcome = fileOps.moveOrCopy(
                            sourceFile = File(item.path),
                            targetDir = targetDir,
                            isCopy = isCopy,
                            conflictPolicy = policy,
                            ensureNoMedia = ensureNoMedia
                        )
                    ) {
                        is FileOpOutcome.Success -> {
                            processedPaths.add(item.path)
                            if (!isCopy) movedPaths.add(item.path)
                            records.add(
                                OperationEntity(
                                    batchId = batchId,
                                    action = if (isCopy) OperationAction.COPY.name else OperationAction.MOVE.name,
                                    sourcePath = outcome.sourcePath,
                                    destinationPath = outcome.destinationPath,
                                    categoryName = "目录: $folderLabel",
                                    sizeBytes = outcome.sizeBytes,
                                    originalLastModifiedMs = outcome.originalLastModifiedMs,
                                    timestampMs = System.currentTimeMillis()
                                )
                            )
                        }
                        is FileOpOutcome.Skipped -> skippedCount++
                        is FileOpOutcome.Failure -> failedCount++
                    }
                    if (items.size > 1) {
                        _uiState.update { it.copy(batchDone = idx + 1) }
                    }
                }
                if (records.isNotEmpty()) {
                    db.operationDao().insertAll(records)
                }
            }

            _uiState.update { state ->
                val remaining = if (movedPaths.isEmpty()) {
                    state.allItems
                } else {
                    state.allItems.filterNot { it.path in movedPaths }
                }
                val newFilteredCount = FilterEngine.apply(remaining, state.filterState).size
                val clampedIndex = if (newFilteredCount == 0) 0 else state.triageIndex.coerceAtMost(newFilteredCount - 1)
                state.copy(
                    allItems = remaining,
                    selectedPaths = state.selectedPaths - processedPaths,
                    triageIndex = clampedIndex,
                    sessionOrganizedCount = state.sessionOrganizedCount + records.size,
                    isBatchOperating = false
                )
            }

            val verb = if (isCopy) "已复制" else "已移动"
            val summary = buildString {
                append("$verb ${records.size} 项 → 「$folderLabel」")
                if (ensureNoMedia) append(" (.nomedia)")
                if (skippedCount > 0) append(" · 跳过 $skippedCount")
                if (failedCount > 0) append(" · 失败 $failedCount")
            }
            showMessage(summary)
        }
    }

    fun trashSingleItem(item: MediaItem) {
        trashItems(listOf(item))
    }

    fun trashSelectedItems() {
        val selected = _uiState.value.selectedPaths
        if (selected.isEmpty()) return
        val targets = _uiState.value.allItems.filter { it.path in selected }
        trashItems(targets)
    }

    fun trashItems(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val batchId = UUID.randomUUID().toString()

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBatchOperating = items.size > 1,
                    batchDone = 0,
                    batchTotal = items.size
                )
            }

            val trashedPaths = HashSet<String>()
            val opRecords = ArrayList<OperationEntity>(items.size)
            var failed = 0

            withContext(Dispatchers.IO) {
                items.forEachIndexed { idx, item ->
                    when (val outcome = fileOps.moveToTrash(File(item.path))) {
                        is FileOpOutcome.Success -> {
                            trashedPaths.add(item.path)
                            val now = System.currentTimeMillis()
                            db.trashDao().insert(
                                TrashEntity(
                                    originalPath = outcome.sourcePath,
                                    trashPath = outcome.destinationPath,
                                    fileName = item.name,
                                    mediaType = item.mediaType.name,
                                    sizeBytes = outcome.sizeBytes,
                                    originalLastModifiedMs = outcome.originalLastModifiedMs,
                                    deletedAtMs = now
                                )
                            )
                            opRecords.add(
                                OperationEntity(
                                    batchId = batchId,
                                    action = OperationAction.TRASH.name,
                                    sourcePath = outcome.sourcePath,
                                    destinationPath = outcome.destinationPath,
                                    categoryName = "回收站",
                                    sizeBytes = outcome.sizeBytes,
                                    originalLastModifiedMs = outcome.originalLastModifiedMs,
                                    timestampMs = now
                                )
                            )
                        }
                        else -> failed++
                    }
                    if (items.size > 1) {
                        _uiState.update { it.copy(batchDone = idx + 1) }
                    }
                }
                if (opRecords.isNotEmpty()) {
                    db.operationDao().insertAll(opRecords)
                }
            }

            _uiState.update { state ->
                val remaining = state.allItems.filterNot { it.path in trashedPaths }
                val newFilteredCount = FilterEngine.apply(remaining, state.filterState).size
                val clampedIndex = if (newFilteredCount == 0) 0 else state.triageIndex.coerceAtMost(newFilteredCount - 1)
                state.copy(
                    allItems = remaining,
                    selectedPaths = state.selectedPaths - trashedPaths,
                    triageIndex = clampedIndex,
                    sessionOrganizedCount = state.sessionOrganizedCount + opRecords.size,
                    isBatchOperating = false
                )
            }

            showMessage(
                if (failed == 0) "已移入回收站 ${opRecords.size} 项（可随时撤销或还原）"
                else "已移入回收站 ${opRecords.size} 项，失败 $failed 项"
            )
        }
    }

    fun undoLastOperation() {
        viewModelScope.launch {
            val latest = withContext(Dispatchers.IO) {
                db.operationDao().getLatestUndoable()
            }
            if (latest == null) {
                showMessage("没有可撤销的最近操作")
                return@launch
            }
            undoBatch(latest.batchId)
        }
    }

    fun undoBatch(batchId: String) {
        viewModelScope.launch {
            val records = withContext(Dispatchers.IO) {
                db.operationDao().getUndoableByBatch(batchId)
            }
            if (records.isEmpty()) {
                showMessage("该批次操作已撤销")
                return@launch
            }

            var successCount = 0
            val restoredFiles = ArrayList<MediaItem>()
            val currentFolder = _uiState.value.currentFolderPath
            val includeSub = _uiState.value.includeSubfolders

            withContext(Dispatchers.IO) {
                for (entity in records) {
                    val model = entity.toModel()
                    when (val outcome = fileOps.undoOperation(model)) {
                        is FileOpOutcome.Success -> {
                            successCount++
                            db.operationDao().markUndone(entity.id)
                            if (model.action == OperationAction.TRASH) {
                                db.trashDao().deleteByTrashPath(model.destinationPath)
                            }
                            if (model.action != OperationAction.COPY && currentFolder != null) {
                                val restoredFile = File(outcome.destinationPath)
                                val belongsToCurrent = if (includeSub) {
                                    restoredFile.absolutePath.startsWith(currentFolder)
                                } else {
                                    restoredFile.parentFile?.absolutePath == currentFolder
                                }
                                if (belongsToCurrent && restoredFile.exists()) {
                                    val cachedAi = db.aiAnalysisDao().getByPath(restoredFile.absolutePath)?.toSignals()
                                    MediaMetadataExtractor.extract(
                                        file = restoredFile,
                                        cachedAiSignals = cachedAi,
                                        displayProfile = displayProfile
                                    )?.let { restoredFiles.add(it) }
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            }

            if (restoredFiles.isNotEmpty()) {
                _uiState.update { state ->
                    val existingPaths = state.allItems.map { it.path }.toSet()
                    val toAdd = restoredFiles.filterNot { it.path in existingPaths }
                    val merged = state.allItems + toAdd
                    val newFiltered = FilterEngine.apply(merged, state.filterState)
                    val targetIdx = newFiltered.indexOfFirst { it.path == restoredFiles.first().path }
                        .takeIf { it >= 0 } ?: state.triageIndex
                    state.copy(
                        allItems = merged,
                        triageIndex = targetIdx,
                        sessionOrganizedCount = (state.sessionOrganizedCount - successCount).coerceAtLeast(0)
                    )
                }
            }

            showMessage("已撤销 $successCount 项操作")
        }
    }

    // ==================== Trash Management ====================

    fun restoreTrashEntry(entry: TrashEntry) {
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                val res = fileOps.restoreFromTrash(
                    trashFile = File(entry.trashPath),
                    originalPath = entry.originalPath,
                    originalLastModifiedMs = entry.originalLastModifiedMs
                )
                if (res is FileOpOutcome.Success) {
                    db.trashDao().deleteById(entry.id)
                }
                res
            }
            if (outcome is FileOpOutcome.Success) {
                showMessage("已还原「${entry.fileName}」到原目录")
                maybeRefreshCurrentFolderAfterRestore(outcome.destinationPath)
            } else {
                showMessage("还原失败：文件可能已被外部移除")
            }
        }
    }

    fun restoreAllTrash() {
        viewModelScope.launch {
            val all = trashEntries.value
            if (all.isEmpty()) return@launch
            var restored = 0
            withContext(Dispatchers.IO) {
                for (entry in all) {
                    val res = fileOps.restoreFromTrash(
                        File(entry.trashPath),
                        entry.originalPath,
                        entry.originalLastModifiedMs
                    )
                    if (res is FileOpOutcome.Success) {
                        db.trashDao().deleteById(entry.id)
                        restored++
                    }
                }
            }
            showMessage("已全部还原 $restored 个文件")
            if (_uiState.value.currentFolderPath != null) {
                rescanCurrentFolder()
            }
        }
    }

    fun permanentlyDeleteTrashEntry(entry: TrashEntry) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                fileOps.permanentlyDelete(File(entry.trashPath))
                db.trashDao().deleteById(entry.id)
            }
            showMessage("已彻底删除「${entry.fileName}」")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val all = trashEntries.value
            if (all.isEmpty()) return@launch
            var deleted = 0
            withContext(Dispatchers.IO) {
                for (entry in all) {
                    if (fileOps.permanentlyDelete(File(entry.trashPath))) {
                        deleted++
                    }
                }
                db.trashDao().clearAll()
            }
            showMessage("已清空回收站，释放 $deleted 个文件")
        }
    }

    private suspend fun maybeRefreshCurrentFolderAfterRestore(restoredPath: String) {
        val current = _uiState.value.currentFolderPath ?: return
        val file = File(restoredPath)
        val matches = if (_uiState.value.includeSubfolders) {
            file.absolutePath.startsWith(current)
        } else {
            file.parentFile?.absolutePath == current
        }
        if (matches && file.exists()) {
            val extracted = withContext(Dispatchers.IO) {
                MediaMetadataExtractor.extract(file, displayProfile = displayProfile)
            } ?: return
            _uiState.update { state ->
                if (state.allItems.any { it.path == extracted.path }) state
                else state.copy(allItems = state.allItems + extracted)
            }
        }
    }

    // ==================== Category Management ====================

    fun effectiveDefaultCategoryRoot(): String {
        val custom = settings.value.defaultCategoryRootPath.trim()
        if (custom.isNotEmpty()) return custom
        return File(folderRepo.storageRoot, "Pictures/Rayline").absolutePath
    }

    fun setDefaultCategoryRootPath(path: String) {
        viewModelScope.launch {
            settingsStore.setDefaultCategoryRootPath(path)
            val label = if (path.isBlank()) "默认目录 (/Pictures/Rayline)" else path.removePrefix(storageRootPath()).ifBlank { path }
            showMessage("新建分类默认总目录已设为：$label")
        }
    }

    suspend fun discoverExistingMediaFolders(): List<DirectoryEntry> = withContext(Dispatchers.IO) {
        folderRepo.discoverExistingMediaFolders()
    }

    suspend fun inspectCategoryFolderStatuses(
        targets: List<CategoryTarget>
    ): Map<Long, com.mediasieve.app.data.storage.CategoryFolderStatus> = withContext(Dispatchers.IO) {
        targets.associate { cat ->
            cat.id to com.mediasieve.app.data.storage.CategoryFolderHelper.inspectStatus(
                targetPath = cat.targetPath,
                countMedia = folderRepo::countDirectMedia
            )
        }
    }

    suspend fun countDirectMediaInPath(path: String): Int = withContext(Dispatchers.IO) {
        val dir = File(path)
        if (dir.exists() && dir.isDirectory) folderRepo.countDirectMedia(dir) else 0
    }

    fun saveCategory(category: CategoryTarget) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val targetDir = File(category.targetPath)
                if (!targetDir.exists()) {
                    targetDir.mkdirs()
                }
                fileOps.setNoMedia(targetDir, category.createNoMedia)

                val entity = CategoryEntity.fromModel(
                    if (category.id == 0L) {
                        category.copy(sortOrder = categories.value.size)
                    } else {
                        category
                    }
                )
                val savedId = if (entity.id == 0L) {
                    db.categoryDao().insert(entity)
                } else {
                    db.categoryDao().update(entity)
                    entity.id
                }
                category.gestureDirection?.let { dir ->
                    db.categoryDao().clearGestureDirection(dir.name, savedId)
                }
            }
            showMessage("已保存分类「${category.name}」")
        }
    }

    fun rebindCategoryFolder(
        category: CategoryTarget,
        newPath: String,
        migrateExistingFiles: Boolean
    ) {
        val cleanNewPath = newPath.trim()
        if (cleanNewPath.isEmpty()) return
        val oldPath = category.targetPath
        val helper = com.mediasieve.app.data.storage.CategoryFolderHelper

        viewModelScope.launch {
            var movedCount = 0
            var failedCount = 0

            withContext(Dispatchers.IO) {
                val newDir = File(cleanNewPath)
                if (!newDir.exists()) newDir.mkdirs()
                fileOps.setNoMedia(newDir, category.createNoMedia)

                if (migrateExistingFiles &&
                    helper.normalizePath(oldPath) != helper.normalizePath(cleanNewPath)
                ) {
                    val oldDir = File(oldPath)
                    if (oldDir.exists() && oldDir.isDirectory) {
                        val filesToMove = folderRepo.collectMediaFiles(oldPath, includeSubfolders = false)
                        if (filesToMove.isNotEmpty()) {
                            val batchId = UUID.randomUUID().toString()
                            val policy = settings.value.conflictPolicy
                            val opRecords = ArrayList<OperationEntity>(filesToMove.size)
                            for (src in filesToMove) {
                                when (
                                    val outcome = fileOps.moveOrCopy(
                                        sourceFile = src,
                                        targetDir = newDir,
                                        isCopy = false,
                                        conflictPolicy = policy,
                                        ensureNoMedia = category.createNoMedia
                                    )
                                ) {
                                    is FileOpOutcome.Success -> {
                                        movedCount++
                                        opRecords.add(
                                            OperationEntity(
                                                batchId = batchId,
                                                action = OperationAction.MOVE.name,
                                                sourcePath = outcome.sourcePath,
                                                destinationPath = outcome.destinationPath,
                                                categoryName = "迁移:${category.name}",
                                                sizeBytes = outcome.sizeBytes,
                                                originalLastModifiedMs = outcome.originalLastModifiedMs,
                                                timestampMs = System.currentTimeMillis()
                                            )
                                        )
                                    }
                                    is FileOpOutcome.Skipped -> Unit
                                    is FileOpOutcome.Failure -> failedCount++
                                }
                            }
                            if (opRecords.isNotEmpty()) {
                                db.operationDao().insertAll(opRecords)
                            }
                        }
                    }
                }

                db.categoryDao().update(
                    CategoryEntity.fromModel(category.copy(targetPath = cleanNewPath))
                )
            }

            val msg = buildString {
                append("已将「${category.name}」目标更换为 ${File(cleanNewPath).name}")
                if (migrateExistingFiles) {
                    append("，并迁移了 $movedCount 个文件")
                    if (failedCount > 0) append("（失败 $failedCount）")
                }
            }
            showMessage(msg)
        }
    }

    fun importExistingFoldersAsCategories(paths: List<String>) {
        if (paths.isEmpty()) return
        val helper = com.mediasieve.app.data.storage.CategoryFolderHelper

        viewModelScope.launch {
            var added = 0
            var skipped = 0
            withContext(Dispatchers.IO) {
                val existing = db.categoryDao().getAll()
                val existingNorm = existing.map { helper.normalizePath(it.targetPath) }.toHashSet()
                var nextOrder = existing.size
                val toInsert = ArrayList<CategoryEntity>()

                for (rawPath in paths) {
                    val norm = helper.normalizePath(rawPath)
                    if (norm.isBlank() || !existingNorm.add(norm)) {
                        skipped++
                        continue
                    }
                    val model = helper.buildCategoryFromExistingFolder(rawPath, sortOrder = nextOrder++)
                    toInsert.add(CategoryEntity.fromModel(model))
                    added++
                }
                if (toInsert.isNotEmpty()) {
                    db.categoryDao().insertAll(toInsert)
                }
            }

            showMessage(
                when {
                    added > 0 && skipped > 0 -> "已批量导入 $added 个已有文件夹为分类目标（跳过 $skipped 个已存在）"
                    added > 0 -> "已批量导入 $added 个已有文件夹为分类目标"
                    else -> "所选文件夹均已在分类目标列表中"
                }
            )
        }
    }

    fun promoteFolderToCategory(path: String, customName: String? = null) {
        val helper = com.mediasieve.app.data.storage.CategoryFolderHelper
        viewModelScope.launch {
            val addedName: String? = withContext(Dispatchers.IO) {
                val existing = db.categoryDao().getAll()
                val targetNorm = helper.normalizePath(path)
                if (existing.any { helper.normalizePath(it.targetPath) == targetNorm }) {
                    return@withContext null
                }
                val model = helper.buildCategoryFromExistingFolder(
                    folderPath = path,
                    sortOrder = existing.size,
                    customName = customName
                )
                db.categoryDao().insert(CategoryEntity.fromModel(model))
                model.name
            }
            if (addedName != null) {
                showMessage("已将「$addedName」设为分类目标（可在精分槽和批量分类中使用）")
            } else {
                showMessage("该文件夹已在分类目标列表中")
            }
        }
    }

    fun removeUnusedEmptyDefaultCategories(categoryIds: List<Long>) {
        if (categoryIds.isEmpty()) {
            showMessage("没有可清理的空默认分类")
            return
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                categoryIds.forEach { id -> db.categoryDao().deleteById(id) }
            }
            showMessage("已清理 ${categoryIds.size} 个未使用的空分类（不会删除磁盘上的任何文件）")
        }
    }

    fun toggleCategoryNoMedia(category: CategoryTarget) {
        val nextEnabled = !category.createNoMedia
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                fileOps.setNoMedia(File(category.targetPath), nextEnabled)
                db.categoryDao().update(
                    CategoryEntity.fromModel(category.copy(createNoMedia = nextEnabled))
                )
            }
            showMessage(
                if (nextEnabled) "已为「${category.name}」写入 .nomedia（系统相册将隐藏）"
                else "已移除「${category.name}」的 .nomedia（系统相册将恢复显示）"
            )
        }
    }

    fun deleteCategory(category: CategoryTarget) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                db.categoryDao().deleteById(category.id)
            }
            showMessage("已删除分类「${category.name}」（原有文件保留在磁盘中）")
        }
    }

    fun moveCategoryOrder(fromIndex: Int, toIndex: Int) {
        val list = categories.value.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        viewModelScope.launch(Dispatchers.IO) {
            list.forEachIndexed { idx, cat ->
                db.categoryDao().update(CategoryEntity.fromModel(cat.copy(sortOrder = idx)))
            }
        }
    }

    // ==================== Privacy, Security & Dual Forgot-PIN Recovery ====================

    fun toggleDiscreetMode() {
        val currentlyDiscreet = _uiState.value.discreetMode
        val prefs = settings.value
        if (currentlyDiscreet && prefs.hasPin && prefs.protectPrivateCategories) {
            requestPinUnlock(title = "验证密码以关闭防社死模糊模式") {
                _uiState.update { it.copy(discreetMode = false) }
            }
        } else {
            _uiState.update { it.copy(discreetMode = !currentlyDiscreet) }
        }
    }

    fun openPrivateCategoryFolder(category: CategoryTarget, onAllowed: () -> Unit) {
        val prefs = settings.value
        if (category.isPrivate && prefs.hasPin && prefs.protectPrivateCategories) {
            requestPinUnlock(title = "解锁私密分类「${category.name}」") {
                onAllowed()
            }
        } else {
            onAllowed()
        }
    }

    fun requestPinUnlock(title: String, onSuccess: () -> Unit) {
        pendingUnlockCallback = onSuccess
        _uiState.update { it.copy(unlockPromptTitle = title, isRecoveryResetStepOpen = false) }
    }

    fun cancelPinUnlock() {
        pendingUnlockCallback = null
        _uiState.update { it.copy(unlockPromptTitle = null, isRecoveryResetStepOpen = false) }
    }

    fun verifyPinAttempt(pin: String): Boolean {
        val prefs = settings.value
        val valid = PinHasher.verifyPin(pin, prefs.pinSalt, prefs.pinHash)
        if (valid) {
            onAuthenticationSucceeded()
        }
        return valid
    }

    fun onAuthenticationSucceeded() {
        val callback = pendingUnlockCallback
        pendingUnlockCallback = null
        _uiState.update {
            it.copy(
                isAppLocked = false,
                unlockPromptTitle = null,
                isRecoveryResetStepOpen = false
            )
        }
        callback?.invoke()
    }

    fun onDeviceCredentialRecoverySucceeded() {
        _uiState.update { it.copy(isRecoveryResetStepOpen = true) }
    }

    fun verifySecurityAnswerForRecovery(answer: String): Boolean {
        val prefs = settings.value
        val ok = PinHasher.verifySecurityAnswer(answer, prefs.securityAnswerSalt, prefs.securityAnswerHash)
        if (ok) {
            _uiState.update { it.copy(isRecoveryResetStepOpen = true) }
        }
        return ok
    }

    fun verifyRecoveryCodeForRecovery(code: String): Boolean {
        val prefs = settings.value
        val ok = PinHasher.verifyRecoveryCode(code, prefs.recoveryCodeSalt, prefs.recoveryCodeHash)
        if (ok) {
            _uiState.update { it.copy(isRecoveryResetStepOpen = true) }
        }
        return ok
    }

    fun finishRecoveryWithNewPin(newPin: String) {
        viewModelScope.launch {
            settingsStore.setPin(newPin)
            onAuthenticationSucceeded()
            showMessage("密码已重置并解锁（所有数据已完整保留）")
        }
    }

    fun finishRecoveryByClearingPin() {
        viewModelScope.launch {
            settingsStore.clearPin()
            onAuthenticationSucceeded()
            showMessage("已清除隐私密码并解锁（所有数据已完整保留）")
        }
    }

    fun dismissRecoveryResetStep() {
        _uiState.update { it.copy(isRecoveryResetStepOpen = false) }
    }

    fun savePin(pin: String) {
        viewModelScope.launch {
            settingsStore.setPin(pin)
            showMessage("已启用隐私密码锁（建议同时配置找回方式）")
        }
    }

    fun clearPin() {
        viewModelScope.launch {
            settingsStore.clearPin()
            showMessage("已清除隐私密码锁")
        }
    }

    fun setAllowDeviceCredentialRecovery(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAllowDeviceCredentialRecovery(enabled) }
    }

    fun saveSecurityQuestion(question: String, answer: String) {
        if (question.isBlank() || answer.isBlank()) return
        viewModelScope.launch {
            settingsStore.setSecurityQuestion(question, answer)
            showMessage("已保存密保问题（答案已加盐哈希存储）")
        }
    }

    fun clearSecurityQuestion() {
        viewModelScope.launch {
            settingsStore.clearSecurityQuestion()
            showMessage("已清除密保问题")
        }
    }

    fun generateNewRecoveryCode() {
        viewModelScope.launch {
            val plainCode = PinHasher.generateRecoveryCode()
            settingsStore.saveGeneratedRecoveryCode(plainCode)
            _uiState.update { it.copy(latestGeneratedRecoveryCode = plainCode) }
            showMessage("已生成新的备用恢复码，请妥善保存")
        }
    }

    fun dismissGeneratedRecoveryCode() {
        _uiState.update { it.copy(latestGeneratedRecoveryCode = null) }
    }

    fun clearRecoveryCode() {
        viewModelScope.launch {
            settingsStore.clearRecoveryCode()
            _uiState.update { it.copy(latestGeneratedRecoveryCode = null) }
            showMessage("已清除备用恢复码")
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setBiometricEnabled(enabled) }
    }

    fun setAppLockOnLaunch(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAppLockOnLaunch(enabled) }
    }

    fun setProtectPrivateCategories(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setProtectPrivateCategories(enabled) }
    }

    fun setFlagSecureEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setFlagSecureEnabled(enabled) }
    }

    fun setDefaultDiscreetBlur(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDefaultDiscreetBlur(enabled) }
    }

    fun setDisguisePrivateNames(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDisguisePrivateNames(enabled) }
    }

    fun setHidePrivateInDiscreet(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setHidePrivateInDiscreet(enabled) }
    }

    fun setConflictPolicy(policy: ConflictPolicy) {
        viewModelScope.launch { settingsStore.setConflictPolicy(policy) }
    }

    fun setCopyInsteadOfMove(copy: Boolean) {
        viewModelScope.launch { settingsStore.setCopyInsteadOfMove(copy) }
    }

    fun setFourWayGestureMode(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setFourWayGestureMode(enabled) }
    }

    // ==================== Theme & Custom Background ====================

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun quickToggleDayNight(currentlyDark: Boolean) {
        val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        viewModelScope.launch {
            settingsStore.setThemeMode(next)
            showMessage(if (next == ThemeMode.LIGHT) "已切换为浅色模式" else "已切换为深色模式")
        }
    }

    fun setAccentColor(colorHex: Long, fromBackground: Boolean = false) {
        viewModelScope.launch { settingsStore.setAccentColor(colorHex, fromBackground) }
    }

    fun importBackgroundFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingBackground = true) }
            val result = withContext(Dispatchers.IO) {
                BackgroundImageManager.importFromUri(app, uri)
            }
            _uiState.update { it.copy(isImportingBackground = false) }
            if (result != null) {
                settingsStore.saveCustomBackground(
                    path = result.savedFilePath,
                    isDark = result.isDarkBackground,
                    extractedColors = result.extractedColors,
                    autoAdoptAccent = true,
                    autoAdaptThemeMode = true
                )
                val tone = if (result.isDarkBackground) "深色壁纸 → 已自动适配深色模式" else "浅色壁纸 → 已自动适配浅色模式"
                showMessage("背景已应用：$tone，提取 ${result.extractedColors.size} 组主题色")
            } else {
                showMessage("读取背景图片失败，请换一张图片试试")
            }
        }
    }

    fun clearCustomBackground() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                BackgroundImageManager.clearSavedBackgrounds(app)
            }
            settingsStore.clearCustomBackground()
            showMessage("已恢复纯色背景主题")
        }
    }

    fun setBackgroundScrimAlpha(alpha: Float) {
        viewModelScope.launch { settingsStore.setBackgroundScrimAlpha(alpha) }
    }

    fun setBackgroundBlurDp(blurDp: Float) {
        viewModelScope.launch { settingsStore.setBackgroundBlurDp(blurDp) }
    }

    fun setCardOpacity(opacity: Float) {
        viewModelScope.launch { settingsStore.setCardOpacity(opacity) }
    }

    // ==================== Update Checker & Legal Consent ====================

    fun checkForUpdates() {
        if (_uiState.value.isCheckingUpdate) return
        _uiState.update { it.copy(isCheckingUpdate = true, updateCheckResult = null) }
        viewModelScope.launch {
            val result = UpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
            _uiState.update {
                it.copy(
                    isCheckingUpdate = false,
                    updateCheckResult = result
                )
            }
            when (result) {
                is UpdateCheckResult.UpToDate -> showMessage("当前已是最新版本 (v${result.currentVersion})")
                is UpdateCheckResult.Error -> showMessage(result.message)
                is UpdateCheckResult.UpdateAvailable -> showMessage("发现新版本 ${result.latest.tagName}！")
            }
        }
    }

    fun dismissUpdateResult() {
        _uiState.update { it.copy(updateCheckResult = null) }
    }

    fun acceptLegalConsent() {
        viewModelScope.launch {
            settingsStore.acceptLegalConsent(LegalDocuments.CURRENT_CONSENT_VERSION)
        }
    }

    fun clearOperationHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            db.operationDao().clearAll()
        }
        showMessage("已清空历史记录")
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        scanJob?.cancel()
        aiScanJob?.cancel()
    }

    @Suppress("DEPRECATION")
    private fun resolveDisplayProfile(application: Application): DeviceDisplayProfile {
        return runCatching {
            val wm = application.getSystemService(WindowManager::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = wm.currentWindowMetrics.bounds
                DeviceDisplayProfile(bounds.width(), bounds.height())
            } else {
                val dm = DisplayMetrics()
                wm.defaultDisplay.getRealMetrics(dm)
                DeviceDisplayProfile(dm.widthPixels, dm.heightPixels)
            }
        }.getOrDefault(DeviceDisplayProfile(1080, 2400))
    }
}
