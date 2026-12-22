package com.mediasieve.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mediasieve.app.ui.components.PinLockOverlay
import com.mediasieve.app.ui.screens.CategoriesScreen
import com.mediasieve.app.ui.screens.HistoryScreen
import com.mediasieve.app.ui.screens.HomeScreen
import com.mediasieve.app.ui.screens.OrganizerGridScreen
import com.mediasieve.app.ui.screens.PrivacySettingsScreen
import com.mediasieve.app.ui.screens.TrashScreen
import com.mediasieve.app.ui.screens.TriageScreen
import com.mediasieve.app.ui.theme.MediaSieveTheme
import com.mediasieve.app.ui.viewmodel.MainViewModel

private object Routes {
    const val HOME = "home"
    const val ORGANIZER = "organizer"
    const val TRIAGE = "triage"
    const val CATEGORIES = "categories"
    const val TRASH = "trash"
    const val HISTORY = "history"
    const val PRIVACY = "privacy"
}

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val legacyStorageLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshStoragePermission()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by viewModel.settings.collectAsState()

            // Dynamically apply FLAG_SECURE when user toggles anti-screenshot / recents hiding
            LaunchedEffect(settings.flagSecureEnabled) {
                if (settings.flagSecureEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            MediaSieveTheme {
                MediaSieveRoot(
                    viewModel = viewModel,
                    canUseBiometrics = canAuthenticateBiometrically(),
                    onRequestStoragePermission = { requestStorageAccess() },
                    onTriggerBiometric = { title -> showBiometricPrompt(title) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshStoragePermission()
    }

    private fun requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appIntent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:$packageName")
            )
            runCatching { startActivity(appIntent) }.onFailure {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            val perms = arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
            val missing = perms.any {
                ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
            }
            if (missing) {
                legacyStorageLauncher.launch(perms)
            } else {
                viewModel.refreshStoragePermission()
            }
        }
    }

    private fun canAuthenticateBiometrically(): Boolean {
        val manager = BiometricManager.from(this)
        val result = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun showBiometricPrompt(title: String) {
        if (!canAuthenticateBiometrically()) return
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.onAuthenticationSucceeded()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle("使用指纹或面部识别快速验证")
            .setNegativeButtonText("改用密码")
            .build()
        prompt.authenticate(info)
    }
}

@Composable
private fun MediaSieveRoot(
    viewModel: MainViewModel,
    canUseBiometrics: Boolean,
    onRequestStoragePermission: () -> Unit,
    onTriggerBiometric: (String) -> Unit
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val visibleCategories by viewModel.visibleCategories.collectAsState()
    val filteredItems by viewModel.filteredItems.collectAsState()
    val bucketCounts by viewModel.bucketCounts.collectAsState()
    val trashEntries by viewModel.trashEntries.collectAsState()
    val operationHistory by viewModel.operationHistory.collectAsState()
    val recentFolders by viewModel.recentFolders.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val undoableCount = remember(operationHistory) {
        operationHistory.count { !it.undone }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        ) { _ ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        hasStoragePermission = uiState.hasStoragePermission,
                        quickFolders = uiState.quickFolders,
                        isDiscoveringFolders = uiState.isDiscoveringFolders,
                        recentFolders = recentFolders,
                        categories = categories,
                        trashEntries = trashEntries,
                        undoableCount = undoableCount,
                        discreetMode = uiState.discreetMode,
                        hasPin = settings.hasPin,
                        storageRootPath = viewModel.storageRootPath(),
                        onRequestPermission = onRequestStoragePermission,
                        onRefreshFolders = viewModel::discoverQuickFolders,
                        onToggleDiscreetMode = viewModel::toggleDiscreetMode,
                        onOpenFolder = { path, recursive ->
                            viewModel.openFolder(path, recursive)
                            navController.navigate(Routes.ORGANIZER)
                        },
                        onNavigateCategories = { navController.navigate(Routes.CATEGORIES) },
                        onNavigateTrash = { navController.navigate(Routes.TRASH) },
                        onNavigateHistory = { navController.navigate(Routes.HISTORY) },
                        onNavigatePrivacy = { navController.navigate(Routes.PRIVACY) },
                        onListChildren = viewModel::listDirectoryChildren,
                        onCreateSubfolder = viewModel::createSubfolder
                    )
                }

                composable(Routes.ORGANIZER) {
                    OrganizerGridScreen(
                        uiState = uiState,
                        filteredItems = filteredItems,
                        bucketCounts = bucketCounts,
                        categories = visibleCategories,
                        isCopyMode = settings.copyInsteadOfMove,
                        disguisePrivateNames = settings.disguisePrivateNames,
                        storageRootPath = viewModel.storageRootPath(),
                        onBack = { navController.popBackStack() },
                        onOpenTriage = { startPath ->
                            if (startPath != null) {
                                viewModel.openTriageAt(startPath)
                            } else {
                                viewModel.setTriageIndex(0)
                            }
                            navController.navigate(Routes.TRIAGE)
                        },
                        onSelectBucket = viewModel::selectBucket,
                        onUpdateFilter = viewModel::updateFilter,
                        onResetFilters = viewModel::clearAllFilters,
                        onToggleSelection = viewModel::toggleSelection,
                        onSelectAllFiltered = viewModel::selectAllFiltered,
                        onInvertSelection = viewModel::invertSelectionFiltered,
                        onClearSelection = viewModel::clearSelection,
                        onClassifySelected = viewModel::classifySelectedItems,
                        onTrashSelected = viewModel::trashSelectedItems,
                        onStartAiScan = { viewModel.startAiScan(onlyFiltered = false) },
                        onStopAiScan = viewModel::stopAiScan,
                        onToggleDiscreetMode = viewModel::toggleDiscreetMode,
                        onToggleCopyMode = viewModel::setCopyInsteadOfMove,
                        onUndoLast = viewModel::undoLastOperation,
                        onRescan = viewModel::rescanCurrentFolder,
                        onSaveNewCategory = viewModel::saveCategory,
                        onListChildren = viewModel::listDirectoryChildren,
                        onCreateSubfolder = viewModel::createSubfolder
                    )
                }

                composable(Routes.TRIAGE) {
                    TriageScreen(
                        items = filteredItems,
                        currentIndex = uiState.triageIndex,
                        sessionOrganizedCount = uiState.sessionOrganizedCount,
                        categories = visibleCategories,
                        discreetMode = uiState.discreetMode,
                        disguisePrivateNames = settings.disguisePrivateNames,
                        isCopyMode = settings.copyInsteadOfMove,
                        fourWayGestureMode = settings.fourWayGestureMode,
                        onBack = { navController.popBackStack() },
                        onIndexChange = viewModel::setTriageIndex,
                        onClassifyItem = viewModel::classifySingleItem,
                        onTrashItem = viewModel::trashSingleItem,
                        onUndoLast = viewModel::undoLastOperation,
                        onToggleDiscreetMode = viewModel::toggleDiscreetMode,
                        onToggleFourWayGesture = viewModel::setFourWayGestureMode
                    )
                }

                composable(Routes.CATEGORIES) {
                    CategoriesScreen(
                        categories = categories,
                        discreetMode = uiState.discreetMode,
                        disguisePrivateNames = settings.disguisePrivateNames,
                        storageRootPath = viewModel.storageRootPath(),
                        onBack = { navController.popBackStack() },
                        onSaveCategory = viewModel::saveCategory,
                        onDeleteCategory = viewModel::deleteCategory,
                        onToggleNoMedia = viewModel::toggleCategoryNoMedia,
                        onMoveOrder = viewModel::moveCategoryOrder,
                        onOpenCategoryFolder = { cat ->
                            viewModel.openPrivateCategoryFolder(cat) {
                                viewModel.openFolder(cat.targetPath, includeSubfolders = false)
                                navController.navigate(Routes.ORGANIZER)
                            }
                        },
                        onListChildren = viewModel::listDirectoryChildren,
                        onCreateSubfolder = viewModel::createSubfolder
                    )
                }

                composable(Routes.TRASH) {
                    TrashScreen(
                        entries = trashEntries,
                        discreetMode = uiState.discreetMode,
                        onBack = { navController.popBackStack() },
                        onRestore = viewModel::restoreTrashEntry,
                        onRestoreAll = viewModel::restoreAllTrash,
                        onDeletePermanently = viewModel::permanentlyDeleteTrashEntry,
                        onEmptyTrash = viewModel::emptyTrash
                    )
                }

                composable(Routes.HISTORY) {
                    HistoryScreen(
                        records = operationHistory,
                        onBack = { navController.popBackStack() },
                        onUndoBatch = viewModel::undoBatch,
                        onClearHistory = viewModel::clearOperationHistory
                    )
                }

                composable(Routes.PRIVACY) {
                    PrivacySettingsScreen(
                        settings = settings,
                        canUseBiometrics = canUseBiometrics,
                        onBack = { navController.popBackStack() },
                        onSetPin = viewModel::savePin,
                        onClearPin = viewModel::clearPin,
                        onSetBiometric = viewModel::setBiometricEnabled,
                        onSetAppLockOnLaunch = viewModel::setAppLockOnLaunch,
                        onSetProtectPrivateCategories = viewModel::setProtectPrivateCategories,
                        onSetFlagSecure = viewModel::setFlagSecureEnabled,
                        onSetDefaultDiscreetBlur = viewModel::setDefaultDiscreetBlur,
                        onSetDisguisePrivateNames = viewModel::setDisguisePrivateNames,
                        onSetHidePrivateInDiscreet = viewModel::setHidePrivateInDiscreet,
                        onSetConflictPolicy = viewModel::setConflictPolicy,
                        onSetCopyMode = viewModel::setCopyInsteadOfMove,
                        onSetFourWayGesture = viewModel::setFourWayGestureMode
                    )
                }
            }
        }

        // Full-app PIN/Biometric Launch Lock OR On-Demand Private Unlock Gate
        val showLock = uiState.isAppLocked || uiState.unlockPromptTitle != null
        if (showLock && settings.hasPin) {
            val lockTitle = uiState.unlockPromptTitle ?: "媒筛隐私保护已锁定"
            val biometricAllowed = settings.biometricEnabled && canUseBiometrics
            LaunchedEffect(lockTitle, biometricAllowed) {
                if (biometricAllowed) {
                    onTriggerBiometric(lockTitle)
                }
            }
            PinLockOverlay(
                title = lockTitle,
                showBiometricButton = biometricAllowed,
                allowCancel = !uiState.isAppLocked,
                onRequestBiometric = { onTriggerBiometric(lockTitle) },
                onVerifyPin = viewModel::verifyPinAttempt,
                onCancel = viewModel::cancelPinUnlock
            )
        }
    }
}
