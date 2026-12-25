package com.mediasieve.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediasieve.app.data.model.CategoryTarget
import com.mediasieve.app.data.model.FilterState
import com.mediasieve.app.data.model.MediaItem
import com.mediasieve.app.data.model.SmartBucket
import com.mediasieve.app.data.storage.DirectoryEntry
import com.mediasieve.app.ui.components.CategoryEditorDialog
import com.mediasieve.app.ui.components.CategoryPickerSheet
import com.mediasieve.app.ui.components.FilterBottomSheet
import com.mediasieve.app.ui.components.MediaGridTile
import com.mediasieve.app.data.db.PinnedFolderEntity
import com.mediasieve.app.data.db.RecentFolderEntity
import com.mediasieve.app.ui.components.CrossFolderTransferSheet
import com.mediasieve.app.ui.theme.CategoryIcons
import com.mediasieve.app.ui.theme.LocalAppVisualContext
import com.mediasieve.app.ui.theme.RoseDanger
import com.mediasieve.app.ui.theme.VioletSecondary
import com.mediasieve.app.ui.viewmodel.WorkspaceUiState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizerGridScreen(
    uiState: WorkspaceUiState,
    filteredItems: List<MediaItem>,
    bucketCounts: Map<SmartBucket, Int>,
    categories: List<CategoryTarget>,
    pinnedFolders: List<PinnedFolderEntity>,
    recentFolders: List<RecentFolderEntity>,
    isCurrentFolderPinned: Boolean,
    isCurrentFolderCategory: Boolean,
    isCopyMode: Boolean,
    disguisePrivateNames: Boolean,
    storageRootPath: String,
    defaultCategoryRootPath: String,
    onBack: () -> Unit,
    onTogglePinCurrentFolder: () -> Unit,
    onPromoteCurrentFolderAsCategory: () -> Unit,
    onOpenTriage: (String?) -> Unit,
    onSelectBucket: (SmartBucket?) -> Unit,
    onUpdateFilter: ((FilterState) -> FilterState) -> Unit,
    onResetFilters: () -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAllFiltered: () -> Unit,
    onInvertSelection: () -> Unit,
    onClearSelection: () -> Unit,
    onClassifySelected: (CategoryTarget) -> Unit,
    onTransferSelectedToFolder: (String, Boolean, Boolean) -> Unit,
    onTrashSelected: () -> Unit,
    onStartVisualScan: () -> Unit,
    onStartAiScan: () -> Unit,
    onStopAiScan: () -> Unit,
    onToggleDiscreetMode: () -> Unit,
    onToggleCopyMode: (Boolean) -> Unit,
    onUndoLast: () -> Unit,
    onRescan: () -> Unit,
    onSaveNewCategory: (CategoryTarget) -> Unit,
    onListChildren: suspend (String, Boolean) -> List<DirectoryEntry>,
    onCreateSubfolder: suspend (String, String) -> File?
) {
    val colors = MaterialTheme.colorScheme
    val visual = LocalAppVisualContext.current

    var showFilterSheet by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showCrossFolderSheet by remember { mutableStateOf(false) }
    var showCreateCategory by remember { mutableStateOf(false) }
    var showAiModeSheet by remember { mutableStateOf(false) }

    val selectionMode = uiState.selectedPaths.isNotEmpty()
    val analyzedCount = remember(uiState.allItems) { uiState.allItems.count { it.aiSignals != null } }
    val visualCount = remember(uiState.allItems) { uiState.allItems.count { it.aiSignals?.visualAnalyzed == true } }
    val mlKitCount = remember(uiState.allItems) { uiState.allItems.count { it.aiSignals?.mlKitAnalyzed == true } }

    if (showFilterSheet) {
        FilterBottomSheet(
            filterState = uiState.filterState,
            matchedCount = filteredItems.size,
            onUpdateFilter = onUpdateFilter,
            onResetFilters = onResetFilters,
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showCategoryPicker) {
        CategoryPickerSheet(
            title = "批量归类已选 ${uiState.selectedPaths.size} 项",
            categories = categories,
            isCopyMode = isCopyMode,
            discreetMode = uiState.discreetMode,
            disguisePrivateNames = disguisePrivateNames,
            onToggleCopyMode = onToggleCopyMode,
            onSelectCategory = onClassifySelected,
            onCreateNewCategory = { showCreateCategory = true },
            onOpenCrossFolderTransfer = { showCrossFolderSheet = true },
            onDismiss = { showCategoryPicker = false }
        )
    }

    if (showCrossFolderSheet) {
        CrossFolderTransferSheet(
            itemCount = uiState.selectedPaths.size,
            currentFolderPath = uiState.currentFolderPath,
            defaultCopyMode = isCopyMode,
            pinnedFolders = pinnedFolders,
            quickFolders = uiState.quickFolders,
            recentFolders = recentFolders,
            storageRootPath = storageRootPath,
            onListChildren = onListChildren,
            onCreateSubfolder = onCreateSubfolder,
            onExecuteTransfer = onTransferSelectedToFolder,
            onDismiss = { showCrossFolderSheet = false }
        )
    }

    if (showCreateCategory) {
        CategoryEditorDialog(
            initial = null,
            storageRootPath = storageRootPath,
            defaultCategoryRootPath = defaultCategoryRootPath,
            onListChildren = onListChildren,
            onCreateSubfolder = onCreateSubfolder,
            onSave = onSaveNewCategory,
            onDismiss = { showCreateCategory = false }
        )
    }

    if (showAiModeSheet) {
        val aiSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAiModeSheet = false },
            sheetState = aiSheetState,
            containerColor = colors.surface.copy(alpha = 0.98f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("选择本地智能分析引擎", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "两种引擎均 100% 本地离线运行，可单独执行也可叠加融合，结果自动缓存。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.primaryContainer.copy(alpha = 0.45f))
                        .clickable {
                            showAiModeSheet = false
                            onStartVisualScan()
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.primary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "极速视觉特征分析（已完成 $visualCount/${uiState.allItems.size}）",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                        Text(
                            text = "纯像素毫秒级分析：识别二次元插画、界面截图、实拍画风与高饱和色彩，适合大文件夹秒扫。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VioletSecondary.copy(alpha = 0.14f))
                        .clickable {
                            showAiModeSheet = false
                            onStartAiScan()
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(VioletSecondary.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = VioletSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "完整 AI 模型 + 视觉融合分析（已完成 $mlKitCount/${uiState.allItems.size}）",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                        Text(
                            text = "运行内置 Google ML Kit 端侧模型并融合视觉特征：人脸检测、中英文 OCR、语义标签与疑似敏感提示。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = visual.scaffoldContainerColor(),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = visual.topBarContainerColor()
                ),
                navigationIcon = {
                    IconButton(onClick = if (selectionMode) onClearSelection else onBack) {
                        Icon(
                            imageVector = if (selectionMode) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = if (selectionMode) "已选 ${uiState.selectedPaths.size} 项"
                            else uiState.currentFolderName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "剩余 ${uiState.allItems.size} · 当前显示 ${filteredItems.size} · 已整理 ${uiState.sessionOrganizedCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onPromoteCurrentFolderAsCategory) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Rounded.Category,
                            contentDescription = if (isCurrentFolderCategory) "已是分类目标" else "将当前目录设为分类目标",
                            tint = if (isCurrentFolderCategory) VioletSecondary else colors.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onTogglePinCurrentFolder) {
                        Icon(
                            imageVector = if (isCurrentFolderPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (isCurrentFolderPinned) "取消固定到首页" else "固定此文件夹到首页",
                            tint = if (isCurrentFolderPinned) colors.primary else colors.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onUndoLast) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "撤销上一步",
                            tint = colors.onSurface
                        )
                    }
                    IconButton(onClick = onToggleDiscreetMode) {
                        Icon(
                            imageVector = if (uiState.discreetMode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "防社死模糊",
                            tint = if (uiState.discreetMode) RoseDanger else colors.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showFilterSheet = true }) {
                        BadgedBox(
                            badge = {
                                if (uiState.filterState.activeFilterCount > 0) {
                                    Badge(containerColor = colors.primary) {
                                        Text(
                                            text = uiState.filterState.activeFilterCount.toString(),
                                            color = colors.onPrimary
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = "多维筛选",
                                tint = if (uiState.filterState.activeFilterCount > 0) colors.primary else colors.onSurface
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (selectionMode) {
                Surface(
                    color = colors.surface.copy(alpha = 0.96f),
                    tonalElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(categories.take(6), key = { it.id }) { cat ->
                                val color = Color(cat.colorHex)
                                val label = cat.effectiveName(uiState.discreetMode, disguisePrivateNames)
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(color.copy(alpha = 0.16f))
                                        .clickable { onClassifySelected(cat) }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = CategoryIcons.resolve(cat.iconKey),
                                        contentDescription = null,
                                        tint = color,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = label,
                                        color = color,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        val allFilteredSelected = filteredItems.isNotEmpty() &&
                            filteredItems.all { it.path in uiState.selectedPaths }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (allFilteredSelected) onClearSelection() else onSelectAllFiltered()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text(if (allFilteredSelected) "全不选" else "全选", fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = onInvertSelection,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("反选", fontSize = 11.sp)
                            }
                            Button(
                                onClick = { showCrossFolderSheet = true },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.DriveFileMove,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "跨目录移/复",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                            FilledTonalButton(
                                onClick = { showCategoryPicker = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text("分类", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            FilledTonalButton(
                                onClick = onTrashSelected,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = RoseDanger.copy(alpha = 0.18f),
                                    contentColor = RoseDanger
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "回收站",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (uiState.isScanning) {
                ProgressStrip(
                    label = "正在极速扫描元数据与 EXIF (${uiState.scanDone}/${uiState.scanTotal})…",
                    progress = if (uiState.scanTotal > 0) uiState.scanDone.toFloat() / uiState.scanTotal else null,
                    accent = colors.primary
                )
            }
            if (uiState.isBatchOperating) {
                ProgressStrip(
                    label = "正在批量整理文件 (${uiState.batchDone}/${uiState.batchTotal})…",
                    progress = if (uiState.batchTotal > 0) uiState.batchDone.toFloat() / uiState.batchTotal else null,
                    accent = colors.primary
                )
            }
            if (uiState.isAiScanning) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VioletSecondary.copy(alpha = 0.14f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${uiState.aiScanModeLabel.ifBlank { "本地智能分析中" }} (${uiState.aiDone}/${uiState.aiTotal})",
                            style = MaterialTheme.typography.labelSmall,
                            color = VioletSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = {
                                if (uiState.aiTotal > 0) uiState.aiDone.toFloat() / uiState.aiTotal else 0f
                            },
                            color = VioletSecondary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(onClick = onStopAiScan, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.StopCircle,
                            contentDescription = "暂停分析",
                            tint = VioletSecondary
                        )
                    }
                }
            }

            // Smart Bucket Strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "bucket_all") {
                    BucketPill(
                        label = "全部",
                        count = uiState.allItems.size,
                        color = colors.primary,
                        selected = uiState.filterState.selectedBucket == null,
                        onClick = { onSelectBucket(null) }
                    )
                }
                items(SmartBucket.entries, key = { it.name }) { bucket ->
                    val count = bucketCounts[bucket] ?: 0
                    if (count > 0 || uiState.filterState.selectedBucket == bucket) {
                        BucketPill(
                            label = bucket.displayName,
                            count = count,
                            color = Color(bucket.colorHex),
                            selected = uiState.filterState.selectedBucket == bucket,
                            onClick = {
                                onSelectBucket(if (uiState.filterState.selectedBucket == bucket) null else bucket)
                            }
                        )
                    }
                }
            }

            // Action Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    enabled = filteredItems.isNotEmpty(),
                    onClick = { onOpenTriage(null) },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "极速全屏精分 (${filteredItems.size})",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                FilledTonalButton(
                    enabled = !uiState.isAiScanning && uiState.allItems.isNotEmpty(),
                    onClick = { showAiModeSheet = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = VioletSecondary.copy(alpha = 0.16f),
                        contentColor = VioletSecondary
                    ),
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp)
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (analyzedCount > 0) "AI/视觉($analyzedCount)" else "AI/视觉",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (filteredItems.isNotEmpty()) {
                    val allFilteredSelected = filteredItems.all { it.path in uiState.selectedPaths }
                    FilledTonalButton(
                        onClick = {
                            if (allFilteredSelected) onClearSelection() else onSelectAllFiltered()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (allFilteredSelected) colors.primaryContainer else colors.surfaceVariant,
                            contentColor = if (allFilteredSelected) colors.primary else colors.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = if (allFilteredSelected) Icons.Rounded.Deselect else Icons.Rounded.SelectAll,
                            contentDescription = if (allFilteredSelected) "取消全选" else "全选当前",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (uiState.filterState.hasAnyFilter) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = buildString {
                            uiState.filterState.selectedBucket?.let { append("智能分桶: ${it.displayName}  ") }
                            if (uiState.filterState.activeFilterCount > 0) {
                                append("高级条件: ${uiState.filterState.activeFilterCount} 项")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary
                    )
                    TextButton(
                        onClick = onResetFilters,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("清除筛选", fontSize = 12.sp)
                    }
                }
            }

            if (filteredItems.isEmpty() && !uiState.isScanning) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(52.dp)
                        )
                        Text(
                            text = if (uiState.allItems.isEmpty()) "该目录已整理干净！" else "当前筛选条件下没有匹配文件",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = if (uiState.allItems.isEmpty()) {
                                "本次共整理了 ${uiState.sessionOrganizedCount} 个文件，随时可点击右上角撤销或返回选择其他目录。"
                            } else {
                                "你可以重置筛选条件查看剩余的 ${uiState.allItems.size} 个媒体文件。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (uiState.filterState.hasAnyFilter) {
                                Button(onClick = onResetFilters) { Text("显示全部文件") }
                            } else {
                                OutlinedButton(onClick = onRescan) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("重新扫描")
                                }
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredItems, key = { it.path }) { item ->
                        val isSelected = item.path in uiState.selectedPaths
                        MediaGridTile(
                            item = item,
                            isSelected = isSelected,
                            selectionMode = selectionMode,
                            discreetMode = uiState.discreetMode,
                            onClick = {
                                if (selectionMode) {
                                    onToggleSelection(item.path)
                                } else {
                                    onOpenTriage(item.path)
                                }
                            },
                            onLongClick = { onToggleSelection(item.path) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BucketPill(
    label: String,
    count: Int,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) color.copy(alpha = 0.22f) else scheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            color = if (selected) color else scheme.onSurface,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
        Text(
            text = count.toString(),
            color = if (selected) color else scheme.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ProgressStrip(
    label: String,
    progress: Float?,
    accent: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
        Spacer(modifier = Modifier.height(4.dp))
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = accent,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            LinearProgressIndicator(
                color = accent,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
