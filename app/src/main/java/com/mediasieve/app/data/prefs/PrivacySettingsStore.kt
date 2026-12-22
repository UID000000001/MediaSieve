package com.mediasieve.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mediasieve.app.data.model.ConflictPolicy
import com.mediasieve.app.security.PinHasher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mediasieve_settings"
)

data class AppSettings(
    val hasPin: Boolean = false,
    val pinSalt: String = "",
    val pinHash: String = "",
    val biometricEnabled: Boolean = false,
    val appLockOnLaunch: Boolean = false,
    val protectPrivateCategories: Boolean = true,
    val flagSecureEnabled: Boolean = false,
    val defaultDiscreetBlur: Boolean = false,
    val disguisePrivateNames: Boolean = true,
    val hidePrivateInDiscreet: Boolean = false,
    val conflictPolicy: ConflictPolicy = ConflictPolicy.AUTO_RENAME,
    val copyInsteadOfMove: Boolean = false,
    val fourWayGestureMode: Boolean = false
)

class PrivacySettingsStore(private val context: Context) {

    private object Keys {
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val APP_LOCK_ON_LAUNCH = booleanPreferencesKey("app_lock_on_launch")
        val PROTECT_PRIVATE_CATEGORIES = booleanPreferencesKey("protect_private_categories")
        val FLAG_SECURE_ENABLED = booleanPreferencesKey("flag_secure_enabled")
        val DEFAULT_DISCREET_BLUR = booleanPreferencesKey("default_discreet_blur")
        val DISGUISE_PRIVATE_NAMES = booleanPreferencesKey("disguise_private_names")
        val HIDE_PRIVATE_IN_DISCREET = booleanPreferencesKey("hide_private_in_discreet")
        val CONFLICT_POLICY = stringPreferencesKey("conflict_policy")
        val COPY_INSTEAD_OF_MOVE = booleanPreferencesKey("copy_instead_of_move")
        val FOUR_WAY_GESTURE_MODE = booleanPreferencesKey("four_way_gesture_mode")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val salt = prefs[Keys.PIN_SALT].orEmpty()
        val hash = prefs[Keys.PIN_HASH].orEmpty()
        val policyName = prefs[Keys.CONFLICT_POLICY]
        AppSettings(
            hasPin = salt.isNotBlank() && hash.isNotBlank(),
            pinSalt = salt,
            pinHash = hash,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            appLockOnLaunch = prefs[Keys.APP_LOCK_ON_LAUNCH] ?: false,
            protectPrivateCategories = prefs[Keys.PROTECT_PRIVATE_CATEGORIES] ?: true,
            flagSecureEnabled = prefs[Keys.FLAG_SECURE_ENABLED] ?: false,
            defaultDiscreetBlur = prefs[Keys.DEFAULT_DISCREET_BLUR] ?: false,
            disguisePrivateNames = prefs[Keys.DISGUISE_PRIVATE_NAMES] ?: true,
            hidePrivateInDiscreet = prefs[Keys.HIDE_PRIVATE_IN_DISCREET] ?: false,
            conflictPolicy = policyName?.let {
                runCatching { ConflictPolicy.valueOf(it) }.getOrNull()
            } ?: ConflictPolicy.AUTO_RENAME,
            copyInsteadOfMove = prefs[Keys.COPY_INSTEAD_OF_MOVE] ?: false,
            fourWayGestureMode = prefs[Keys.FOUR_WAY_GESTURE_MODE] ?: false
        )
    }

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
}
