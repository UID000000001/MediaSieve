package com.mediasieve.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mediasieve.app.data.model.ConflictPolicy
import com.mediasieve.app.security.PinHasher
import com.mediasieve.app.ui.theme.ThemeMode
import com.mediasieve.app.ui.theme.ThemePresets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mediasieve_settings"
)

data class AppSettings(
    // Security & PIN Lock
    val hasPin: Boolean = false,
    val pinSalt: String = "",
    val pinHash: String = "",
    val biometricEnabled: Boolean = false,
    val appLockOnLaunch: Boolean = false,
    val protectPrivateCategories: Boolean = true,
    // Dual-method Forgot PIN Recovery
    val allowDeviceCredentialRecovery: Boolean = true,
    val securityQuestion: String = "",
    val securityAnswerSalt: String = "",
    val securityAnswerHash: String = "",
    val recoveryCodeSalt: String = "",
    val recoveryCodeHash: String = "",
    // Anti-embarrassment & Screen Protection
    val flagSecureEnabled: Boolean = false,
    val defaultDiscreetBlur: Boolean = false,
    val disguisePrivateNames: Boolean = true,
    val hidePrivateInDiscreet: Boolean = false,
    // File Organization Behavior
    val conflictPolicy: ConflictPolicy = ConflictPolicy.AUTO_RENAME,
    val copyInsteadOfMove: Boolean = false,
    val fourWayGestureMode: Boolean = false,
    val defaultCategoryRootPath: String = "",
    // Appearance, Light/Dark & Custom Background Theme
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColorHex: Long = ThemePresets.DEFAULT_ACCENT_HEX,
    val useBackgroundAccent: Boolean = true,
    val customBackgroundPath: String = "",
    val backgroundIsDark: Boolean = true,
    val backgroundExtractedColors: List<Long> = emptyList(),
    val backgroundScrimAlpha: Float = 0.42f,
    val backgroundBlurDp: Float = 6f,
    val cardOpacity: Float = 0.86f,
    // Legal Consent (-1 while loading, 0 if not yet accepted)
    val legalConsentAcceptedVersion: Int = -1
) {
    val hasSecurityQuestion: Boolean
        get() = securityQuestion.isNotBlank() && securityAnswerSalt.isNotBlank() && securityAnswerHash.isNotBlank()

    val hasRecoveryCode: Boolean
        get() = recoveryCodeSalt.isNotBlank() && recoveryCodeHash.isNotBlank()

    val hasCustomBackground: Boolean
        get() = customBackgroundPath.isNotBlank()

    fun hasAnyRecoveryMethod(deviceHasLockScreen: Boolean): Boolean {
        return (allowDeviceCredentialRecovery && deviceHasLockScreen) ||
            hasSecurityQuestion ||
            hasRecoveryCode
    }
}

class PrivacySettingsStore(private val context: Context) {

    private object Keys {
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val APP_LOCK_ON_LAUNCH = booleanPreferencesKey("app_lock_on_launch")
        val PROTECT_PRIVATE_CATEGORIES = booleanPreferencesKey("protect_private_categories")

        val ALLOW_DEVICE_CREDENTIAL_RECOVERY = booleanPreferencesKey("allow_device_credential_recovery")
        val SECURITY_QUESTION = stringPreferencesKey("security_question")
        val SECURITY_ANSWER_SALT = stringPreferencesKey("security_answer_salt")
        val SECURITY_ANSWER_HASH = stringPreferencesKey("security_answer_hash")
        val RECOVERY_CODE_SALT = stringPreferencesKey("recovery_code_salt")
        val RECOVERY_CODE_HASH = stringPreferencesKey("recovery_code_hash")

        val FLAG_SECURE_ENABLED = booleanPreferencesKey("flag_secure_enabled")
        val DEFAULT_DISCREET_BLUR = booleanPreferencesKey("default_discreet_blur")
        val DISGUISE_PRIVATE_NAMES = booleanPreferencesKey("disguise_private_names")
        val HIDE_PRIVATE_IN_DISCREET = booleanPreferencesKey("hide_private_in_discreet")

        val CONFLICT_POLICY = stringPreferencesKey("conflict_policy")
        val COPY_INSTEAD_OF_MOVE = booleanPreferencesKey("copy_instead_of_move")
        val FOUR_WAY_GESTURE_MODE = booleanPreferencesKey("four_way_gesture_mode")
        val DEFAULT_CATEGORY_ROOT_PATH = stringPreferencesKey("default_category_root_path")

        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR_HEX = longPreferencesKey("accent_color_hex")
        val USE_BACKGROUND_ACCENT = booleanPreferencesKey("use_background_accent")
        val CUSTOM_BACKGROUND_PATH = stringPreferencesKey("custom_background_path")
        val BACKGROUND_IS_DARK = booleanPreferencesKey("background_is_dark")
        val BACKGROUND_EXTRACTED_COLORS = stringPreferencesKey("background_extracted_colors")
        val BACKGROUND_SCRIM_ALPHA = floatPreferencesKey("background_scrim_alpha")
        val BACKGROUND_BLUR_DP = floatPreferencesKey("background_blur_dp")
        val CARD_OPACITY = floatPreferencesKey("card_opacity")

        val LEGAL_CONSENT_VERSION = intPreferencesKey("legal_consent_version")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val salt = prefs[Keys.PIN_SALT].orEmpty()
        val hash = prefs[Keys.PIN_HASH].orEmpty()
        val policyName = prefs[Keys.CONFLICT_POLICY]
        val themeName = prefs[Keys.THEME_MODE]
        val extractedRaw = prefs[Keys.BACKGROUND_EXTRACTED_COLORS].orEmpty()
        val extractedList = extractedRaw.split(",")
            .mapNotNull { token -> token.trim().toLongOrNull(16) }

        AppSettings(
            hasPin = salt.isNotBlank() && hash.isNotBlank(),
            pinSalt = salt,
            pinHash = hash,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            appLockOnLaunch = prefs[Keys.APP_LOCK_ON_LAUNCH] ?: false,
            protectPrivateCategories = prefs[Keys.PROTECT_PRIVATE_CATEGORIES] ?: true,
            allowDeviceCredentialRecovery = prefs[Keys.ALLOW_DEVICE_CREDENTIAL_RECOVERY] ?: true,
            securityQuestion = prefs[Keys.SECURITY_QUESTION].orEmpty(),
            securityAnswerSalt = prefs[Keys.SECURITY_ANSWER_SALT].orEmpty(),
            securityAnswerHash = prefs[Keys.SECURITY_ANSWER_HASH].orEmpty(),
            recoveryCodeSalt = prefs[Keys.RECOVERY_CODE_SALT].orEmpty(),
            recoveryCodeHash = prefs[Keys.RECOVERY_CODE_HASH].orEmpty(),
            flagSecureEnabled = prefs[Keys.FLAG_SECURE_ENABLED] ?: false,
            defaultDiscreetBlur = prefs[Keys.DEFAULT_DISCREET_BLUR] ?: false,
            disguisePrivateNames = prefs[Keys.DISGUISE_PRIVATE_NAMES] ?: true,
            hidePrivateInDiscreet = prefs[Keys.HIDE_PRIVATE_IN_DISCREET] ?: false,
            conflictPolicy = policyName?.let {
                runCatching { ConflictPolicy.valueOf(it) }.getOrNull()
            } ?: ConflictPolicy.AUTO_RENAME,
            copyInsteadOfMove = prefs[Keys.COPY_INSTEAD_OF_MOVE] ?: false,
            fourWayGestureMode = prefs[Keys.FOUR_WAY_GESTURE_MODE] ?: false,
            defaultCategoryRootPath = prefs[Keys.DEFAULT_CATEGORY_ROOT_PATH].orEmpty(),
            themeMode = themeName?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            accentColorHex = prefs[Keys.ACCENT_COLOR_HEX] ?: ThemePresets.DEFAULT_ACCENT_HEX,
            useBackgroundAccent = prefs[Keys.USE_BACKGROUND_ACCENT] ?: true,
            customBackgroundPath = prefs[Keys.CUSTOM_BACKGROUND_PATH].orEmpty(),
            backgroundIsDark = prefs[Keys.BACKGROUND_IS_DARK] ?: true,
            backgroundExtractedColors = extractedList,
            backgroundScrimAlpha = prefs[Keys.BACKGROUND_SCRIM_ALPHA] ?: 0.42f,
            backgroundBlurDp = prefs[Keys.BACKGROUND_BLUR_DP] ?: 6f,
            cardOpacity = prefs[Keys.CARD_OPACITY] ?: 0.86f,
            legalConsentAcceptedVersion = prefs[Keys.LEGAL_CONSENT_VERSION] ?: 0
        )
    }

    // ==================== PIN & Recovery ====================

    suspend fun setPin(pin: String) {
        val salt = PinHasher.generateSaltHex()
        val hash = PinHasher.hashPin(pin, salt)
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_HASH] = hash
        }
    }

    suspend fun clearPin() {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(Keys.PIN_SALT)
            prefs.remove(Keys.PIN_HASH)
            prefs[Keys.BIOMETRIC_ENABLED] = false
            prefs[Keys.APP_LOCK_ON_LAUNCH] = false
        }
    }

    suspend fun setAllowDeviceCredentialRecovery(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.ALLOW_DEVICE_CREDENTIAL_RECOVERY] = enabled }
    }

    suspend fun setSecurityQuestion(question: String, answer: String) {
        val salt = PinHasher.generateSaltHex()
        val hash = PinHasher.hashSecurityAnswer(answer, salt)
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SECURITY_QUESTION] = question.trim()
            prefs[Keys.SECURITY_ANSWER_SALT] = salt
            prefs[Keys.SECURITY_ANSWER_HASH] = hash
        }
    }

    suspend fun clearSecurityQuestion() {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(Keys.SECURITY_QUESTION)
            prefs.remove(Keys.SECURITY_ANSWER_SALT)
            prefs.remove(Keys.SECURITY_ANSWER_HASH)
        }
    }

    suspend fun saveGeneratedRecoveryCode(plainCode: String) {
        val salt = PinHasher.generateSaltHex()
        val hash = PinHasher.hashRecoveryCode(plainCode, salt)
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.RECOVERY_CODE_SALT] = salt
            prefs[Keys.RECOVERY_CODE_HASH] = hash
        }
    }

    suspend fun clearRecoveryCode() {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(Keys.RECOVERY_CODE_SALT)
            prefs.remove(Keys.RECOVERY_CODE_HASH)
        }
    }

    // ==================== Privacy & Workflow ====================

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAppLockOnLaunch(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.APP_LOCK_ON_LAUNCH] = enabled }
    }

    suspend fun setProtectPrivateCategories(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.PROTECT_PRIVATE_CATEGORIES] = enabled }
    }

    suspend fun setFlagSecureEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.FLAG_SECURE_ENABLED] = enabled }
    }

    suspend fun setDefaultDiscreetBlur(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_DISCREET_BLUR] = enabled }
    }

    suspend fun setDisguisePrivateNames(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DISGUISE_PRIVATE_NAMES] = enabled }
    }

    suspend fun setHidePrivateInDiscreet(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.HIDE_PRIVATE_IN_DISCREET] = enabled }
    }

    suspend fun setConflictPolicy(policy: ConflictPolicy) {
        context.settingsDataStore.edit { it[Keys.CONFLICT_POLICY] = policy.name }
    }

    suspend fun setCopyInsteadOfMove(copy: Boolean) {
        context.settingsDataStore.edit { it[Keys.COPY_INSTEAD_OF_MOVE] = copy }
    }

    suspend fun setFourWayGestureMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.FOUR_WAY_GESTURE_MODE] = enabled }
    }

    suspend fun setDefaultCategoryRootPath(path: String) {
        context.settingsDataStore.edit { prefs ->
            val trimmed = path.trim()
            if (trimmed.isEmpty()) {
                prefs.remove(Keys.DEFAULT_CATEGORY_ROOT_PATH)
            } else {
                prefs[Keys.DEFAULT_CATEGORY_ROOT_PATH] = trimmed
            }
        }
    }

    // ==================== Theme & Custom Background ====================

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentColor(colorHex: Long, fromBackground: Boolean = false) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.ACCENT_COLOR_HEX] = colorHex
            prefs[Keys.USE_BACKGROUND_ACCENT] = fromBackground
        }
    }

    suspend fun setUseBackgroundAccent(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.USE_BACKGROUND_ACCENT] = enabled }
    }

    suspend fun saveCustomBackground(
        path: String,
        isDark: Boolean,
        extractedColors: List<Long>,
        autoAdoptAccent: Boolean = true,
        autoAdaptThemeMode: Boolean = true
    ) {
        val serializedColors = extractedColors.joinToString(",") { it.toString(16) }
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_BACKGROUND_PATH] = path
            prefs[Keys.BACKGROUND_IS_DARK] = isDark
            prefs[Keys.BACKGROUND_EXTRACTED_COLORS] = serializedColors
            if (autoAdoptAccent && extractedColors.isNotEmpty()) {
                prefs[Keys.ACCENT_COLOR_HEX] = extractedColors.first()
                prefs[Keys.USE_BACKGROUND_ACCENT] = true
            }
            if (autoAdaptThemeMode) {
                prefs[Keys.THEME_MODE] = ThemeMode.AUTO_BY_BACKGROUND.name
            }
        }
    }

    suspend fun clearCustomBackground() {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(Keys.CUSTOM_BACKGROUND_PATH)
            prefs.remove(Keys.BACKGROUND_EXTRACTED_COLORS)
            prefs[Keys.USE_BACKGROUND_ACCENT] = false
            if (prefs[Keys.THEME_MODE] == ThemeMode.AUTO_BY_BACKGROUND.name) {
                prefs[Keys.THEME_MODE] = ThemeMode.SYSTEM.name
            }
        }
    }

    suspend fun setBackgroundScrimAlpha(alpha: Float) {
        context.settingsDataStore.edit { it[Keys.BACKGROUND_SCRIM_ALPHA] = alpha.coerceIn(0f, 0.85f) }
    }

    suspend fun setBackgroundBlurDp(blurDp: Float) {
        context.settingsDataStore.edit { it[Keys.BACKGROUND_BLUR_DP] = blurDp.coerceIn(0f, 24f) }
    }

    suspend fun setCardOpacity(opacity: Float) {
        context.settingsDataStore.edit { it[Keys.CARD_OPACITY] = opacity.coerceIn(0.55f, 1.0f) }
    }

    suspend fun acceptLegalConsent(version: Int) {
        context.settingsDataStore.edit { it[Keys.LEGAL_CONSENT_VERSION] = version }
    }
}
