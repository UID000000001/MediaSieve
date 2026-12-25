package com.mediasieve.app

import android.Manifest
import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mediasieve.app.data.legal.LegalDocuments
import com.mediasieve.app.ui.components.FirstLaunchLegalConsentDialog
import com.mediasieve.app.ui.components.PinLockOverlay
import com.mediasieve.app.ui.screens.AboutAndLegalScreen
import com.mediasieve.app.ui.screens.AppearanceScreen
import com.mediasieve.app.ui.screens.CategoriesScreen
import com.mediasieve.app.ui.screens.HistoryScreen
import com.mediasieve.app.ui.screens.HomeScreen
import com.mediasieve.app.ui.screens.OrganizerGridScreen
import com.mediasieve.app.ui.screens.PrivacySettingsScreen
import com.mediasieve.app.ui.screens.TrashScreen
import com.mediasieve.app.ui.screens.TriageScreen
import com.mediasieve.app.ui.theme.GlobalBackgroundCanvas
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
    const val APPEARANCE = "appearance"
    const val ABOUT = "about"
}

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val legacyStorageLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshStoragePermission()
    }

    private val backgroundImagePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackgroundFromUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by viewModel.settings.collectAsState()
            var resolvedDark by remember { mutableStateOf(true) }

            LaunchedEffect(resolvedDark) {
                val style = if (resolvedDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            LaunchedEffect(settings.flagSecureEnabled) {
                if (settings.flagSecureEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            MediaSieveTheme(
                settings = settings,
                onResolvedDarkMode = { resolvedDark = it }
            ) {
                GlobalBackgroundCanvas {
                    MediaSieveRoot(
                        viewModel = viewModel,
                        canUseBiometrics = canAuthenticateBiometrically(),
                        deviceHasLockScreen = isDeviceSecure(),
                        onRequestStoragePermission = { requestStorageAccess() },
                        onPickBackgroundImage = {
                            backgroundImagePicker.launch(arrayOf("image/*"))
                        },
                        onOpenExternalUrl = { url -> openExternalUrl(url) },
                        onTriggerBiometric = { title -> showBiometricPrompt(title) },
                        onTriggerDeviceCredentialRecovery = { showDeviceCredentialRecoveryPrompt() },
                        onExitApp = { finishAffinity() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshStoragePermission()
    }

    private fun openExternalUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }.onFailure {
            viewModel.showMessage("无法打开浏览器，请复制链接手动访问：$url")
        }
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

    private fun isDeviceSecure(): Boolean {
        val km = getSystemService(KeyguardManager::class.java)
        return km?.isDeviceSecure == true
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

    @Suppress("DEPRECATION")
    private fun showDeviceCredentialRecoveryPrompt() {
        if (!isDeviceSecure()) {
            viewModel.showMessage("当前手机未开启系统锁屏密码，请使用密保问题或备用恢复码")
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.onDeviceCredentialRecoverySucceeded()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) {
                        viewModel.showMessage("系统验证未完成：$errString")
                    }
                }
            }
        )
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle("验证手机锁屏以重置隐私密码")
            .setSubtitle("请使用本机锁屏密码、图案、指纹或面部验证身份")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            builder.setDeviceCredentialAllowed(true)
        }
        runCatching { prompt.authenticate(builder.build()) }.onFailure {
            viewModel.showMessage("无法调起系统锁屏验证，请改用密保问题或恢复码")
        }
    }
}

@Composable
private fun MediaSieveRoot(
    viewModel: MainViewModel,
    canUseBiometrics: Boolean,
    deviceHasLockScreen: Boolean,
    onRequestStoragePermission: () -> Unit,
    onPickBackgroundImage: () -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onTriggerBiometric: (String) -> Unit,
    onTriggerDeviceCredentialRecovery: () -> Unit,
    onExitApp: () -> Unit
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
    val pinnedFolders by viewModel.pinnedFolders.collectAsState()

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
    val isCurrentFolderPinned = remember(uiState.currentFolderPath, pinnedFolders) {
        uiState.currentFolderPath != null && pinnedFolders.any { it.path == uiState.currentFolderPath }
    }
    val isCurrentFolderCategory = remember(uiState.currentFolderPath, categories) {
        val current = uiState.currentFolderPath ?: return@remember false
        val norm = com.mediasieve.app.data.storage.CategoryFolderHelper.normalizePath(current)
        categories.any { com.mediasieve.app.data.storage.CategoryFolderHelper.normalizePath(it.targetPath) == norm }
    }
    val effectiveDefaultCategoryRoot = remember(settings.defaultCategoryRootPath) {
        viewModel.effectiveDefaultCategoryRoot()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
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
                        pinnedFolders = pinnedFolders,
                        pinnedFolderCounts = uiState.pinnedFolderCounts,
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
                        onQuickToggleDayNight = viewModel::quickToggleDayNight,
                        onOpenFolder = { path, recursive ->
                            viewModel.openFolder(path, recursive)
                            navController.navigate(Routes.ORGANIZER)
                        },
                        onPinFolder = { path, recursive -> viewModel.pinFolder(path, recursive) },
                        onUnpinFolder = viewModel::unpinFolder,
                        onAddFolderAsCategory = { path -> viewModel.promoteFolderToCategory(path) },
                        onNavigateCategories = { navController.navigate(Routes.CATEGORIES) },
                        onNavigateTrash = { navController.navigate(Routes.TRASH) },
                        onNavigateHistory = { navController.navigate(Routes.HISTORY) },
                        onNavigatePrivacy = { navController.navigate(Routes.PRIVACY) },
                        onNavigateAppearance = { navController.navigate(Routes.APPEARANCE) },
                        onNavigateAbout = { navController.navigate(Routes.ABOUT) },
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
                        pinnedFolders = pinnedFolders,
                        recentFolders = recentFolders,
                        isCurrentFolderPinned = isCurrentFolderPinned,
                        isCurrentFolderCategory = isCurrentFolderCategory,
                        isCopyMode = settings.copyInsteadOfMove,
                        disguisePrivateNames = settings.disguisePrivateNames,
                        storageRootPath = viewModel.storageRootPath(),
                        defaultCategoryRootPath = effectiveDefaultCategoryRoot,
                        onBack = { navController.popBackStack() },
                        onTogglePinCurrentFolder = {
                            uiState.currentFolderPath?.let { path ->
                                viewModel.togglePinFolder(path, uiState.includeSubfolders)
                            }
                        },
                        onPromoteCurrentFolderAsCategory = {
                            uiState.currentFolderPath?.let { path ->
                                viewModel.promoteFolderToCategory(path)
                            }
                        },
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
                        onTransferSelectedToFolder = viewModel::transferSelectedToFolder,
                        onTrashSelected = viewModel::trashSelectedItems,
                        onStartVisualScan = { viewModel.startVisualScan(onlyFiltered = false) },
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
                        currentFolderPath = uiState.currentFolderPath,
                        sessionOrganizedCount = uiState.sessionOrganizedCount,
                        categories = visibleCategories,
                        pinnedFolders = pinnedFolders,
                        quickFolders = uiState.quickFolders,
                        recentFolders = recentFolders,
                        storageRootPath = viewModel.storageRootPath(),
                        discreetMode = uiState.discreetMode,
                        disguisePrivateNames = settings.disguisePrivateNames,
                        isCopyMode = settings.copyInsteadOfMove,
                        fourWayGestureMode = settings.fourWayGestureMode,
                        onBack = { navController.popBackStack() },
                        onIndexChange = viewModel::setTriageIndex,
                        onClassifyItem = viewModel::classifySingleItem,
                        onTransferItemToFolder = viewModel::transferSingleItemToFolder,
                        onTrashItem = viewModel::trashSingleItem,
                        onUndoLast = viewModel::undoLastOperation,
                        onToggleDiscreetMode = viewModel::toggleDiscreetMode,
                        onToggleFourWayGesture = viewModel::setFourWayGestureMode,
                        onShowMessage = viewModel::showMessage,
                        onListChildren = viewModel::listDirectoryChildren,
                        onCreateSubfolder = viewModel::createSubfolder
                    )
                }

                composable(Routes.CATEGORIES) {
                    CategoriesScreen(
                        categories = categories,
                        discreetMode = uiState.discreetMode,
                        disguisePrivateNames = settings.disguisePrivateNames,
                        storageRootPath = viewModel.storageRootPath(),
                        defaultCategoryRootPath = effectiveDefaultCategoryRoot,
                        hasCustomDefaultRoot = settings.defaultCategoryRootPath.isNotBlank(),
                        onBack = { navController.popBackStack() },
                        onSaveCategory = viewModel::saveCategory,
                        onRebindCategoryFolder = viewModel::rebindCategoryFolder,
                        onImportExistingFolders = viewModel::importExistingFoldersAsCategories,
                        onRemoveUnusedEmptyDefaults = viewModel::removeUnusedEmptyDefaultCategories,
                        onSetDefaultCategoryRoot = viewModel::setDefaultCategoryRootPath,
                        onDeleteCategory = viewModel::deleteCategory,
                        onToggleNoMedia = viewModel::toggleCategoryNoMedia,
                        onMoveOrder = viewModel::moveCategoryOrder,
                        onOpenCategoryFolder = { cat ->
                            viewModel.openPrivateCategoryFolder(cat) {
                                viewModel.openFolder(cat.targetPath, includeSubfolders = false)
                                navController.navigate(Routes.ORGANIZER)
                            }
                        },
                        onDiscoverExistingMediaFolders = viewModel::discoverExistingMediaFolders,
                        onInspectStatuses = viewModel::inspectCategoryFolderStatuses,
                        onCountDirectMedia = viewModel::countDirectMediaInPath,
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
                        deviceHasLockScreen = deviceHasLockScreen,
                        latestGeneratedRecoveryCode = uiState.latestGeneratedRecoveryCode,
                        onBack = { navController.popBackStack() },
                        onNavigateAppearance = { navController.navigate(Routes.APPEARANCE) },
                        onNavigateAbout = { navController.navigate(Routes.ABOUT) },
                        onSetPin = viewModel::savePin,
                        onClearPin = viewModel::clearPin,
                        onSetBiometric = viewModel::setBiometricEnabled,
                        onSetAppLockOnLaunch = viewModel::setAppLockOnLaunch,
                        onSetProtectPrivateCategories = viewModel::setProtectPrivateCategories,
                        onSetAllowDeviceCredentialRecovery = viewModel::setAllowDeviceCredentialRecovery,
                        onSaveSecurityQuestion = viewModel::saveSecurityQuestion,
                        onClearSecurityQuestion = viewModel::clearSecurityQuestion,
                        onGenerateRecoveryCode = viewModel::generateNewRecoveryCode,
                        onDismissGeneratedRecoveryCode = viewModel::dismissGeneratedRecoveryCode,
                        onClearRecoveryCode = viewModel::clearRecoveryCode,
                        onSetFlagSecure = viewModel::setFlagSecureEnabled,
                        onSetDefaultDiscreetBlur = viewModel::setDefaultDiscreetBlur,
                        onSetDisguisePrivateNames = viewModel::setDisguisePrivateNames,
                        onSetHidePrivateInDiscreet = viewModel::setHidePrivateInDiscreet,
                        onSetConflictPolicy = viewModel::setConflictPolicy,
                        onSetCopyMode = viewModel::setCopyInsteadOfMove,
                        onSetFourWayGesture = viewModel::setFourWayGestureMode,
                        onNotifyCopied = viewModel::showMessage
                    )
                }

                composable(Routes.APPEARANCE) {
                    AppearanceScreen(
                        settings = settings,
                        isImportingBackground = uiState.isImportingBackground,
                        onBack = { navController.popBackStack() },
                        onSelectThemeMode = viewModel::setThemeMode,
                        onSelectAccentColor = viewModel::setAccentColor,
                        onPickBackgroundImage = onPickBackgroundImage,
                        onClearBackground = viewModel::clearCustomBackground,
                        onSetScrimAlpha = viewModel::setBackgroundScrimAlpha,
                        onSetBlurDp = viewModel::setBackgroundBlurDp,
                        onSetCardOpacity = viewModel::setCardOpacity
                    )
                }

                composable(Routes.ABOUT) {
                    AboutAndLegalScreen(
                        isCheckingUpdate = uiState.isCheckingUpdate,
                        updateResult = uiState.updateCheckResult,
                        onBack = { navController.popBackStack() },
                        onCheckForUpdate = viewModel::checkForUpdates,
                        onDismissUpdateResult = viewModel::dismissUpdateResult,
                        onOpenUrl = onOpenExternalUrl,
                        onNotifyCopied = viewModel::showMessage
                    )
                }
            }
        }

        // First-launch Legal Agreement, Privacy Policy & Disclaimer Consent Gate
        val needsLegalConsent = settings.legalConsentAcceptedVersion in 0 until LegalDocuments.CURRENT_CONSENT_VERSION
        if (needsLegalConsent) {
            FirstLaunchLegalConsentDialog(
                onAccept = viewModel::acceptLegalConsent,
                onDeclineAndExit = onExitApp
            )
        }

        // Full-app PIN/Biometric Launch Lock OR On-Demand Private Unlock Gate with Dual Recovery
        val showLock = (uiState.isAppLocked || uiState.unlockPromptTitle != null) && !needsLegalConsent
        if (showLock && settings.hasPin) {
            val lockTitle = uiState.unlockPromptTitle ?: "折光归序隐私保护已锁定"
            val biometricAllowed = settings.biometricEnabled && canUseBiometrics
            LaunchedEffect(lockTitle, biometricAllowed) {
                if (biometricAllowed && !uiState.isRecoveryResetStepOpen) {
                    onTriggerBiometric(lockTitle)
                }
            }
            PinLockOverlay(
                title = lockTitle,
                showBiometricButton = biometricAllowed,
                allowCancel = !uiState.isAppLocked,
                canRecoverViaDeviceCredential = settings.allowDeviceCredentialRecovery && deviceHasLockScreen,
                hasSecurityQuestion = settings.hasSecurityQuestion,
                securityQuestionText = settings.securityQuestion,
                hasRecoveryCode = settings.hasRecoveryCode,
                isRecoveryResetStepOpen = uiState.isRecoveryResetStepOpen,
                onRequestBiometric = { onTriggerBiometric(lockTitle) },
                onVerifyPin = viewModel::verifyPinAttempt,
                onRequestDeviceCredentialRecovery = onTriggerDeviceCredentialRecovery,
                onVerifySecurityAnswer = viewModel::verifySecurityAnswerForRecovery,
                onVerifyRecoveryCode = viewModel::verifyRecoveryCodeForRecovery,
                onCompleteRecoveryWithNewPin = viewModel::finishRecoveryWithNewPin,
                onCompleteRecoveryByClearingPin = viewModel::finishRecoveryByClearingPin,
                onDismissRecoveryResetStep = viewModel::dismissRecoveryResetStep,
                onCancel = viewModel::cancelPinUnlock
            )
        }
    }
}
