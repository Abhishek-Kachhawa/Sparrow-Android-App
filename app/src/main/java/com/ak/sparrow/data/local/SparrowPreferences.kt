package com.ak.sparrow.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ak.sparrow.data.model.AuthUser
import com.ak.sparrow.data.model.CallTemplateType
import com.ak.sparrow.data.model.ThemeMode
import com.ak.sparrow.data.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sparrowDataStore: DataStore<Preferences> by preferencesDataStore(name = "sparrow_prefs")

class SparrowPreferences(private val context: Context) {

    private object Keys {
        val SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val NOTIFICATION_SETUP_COMPLETED = booleanPreferencesKey("notification_setup_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USER_NAME = stringPreferencesKey("user_name")
        val DAILY_LIMIT = intPreferencesKey("daily_limit")
        val MONTHLY_LIMIT = intPreferencesKey("monthly_limit")
        val FIRST_CALL_ONLY = booleanPreferencesKey("first_call_only")
        val ENABLED_CALL_TYPES = stringSetPreferencesKey("enabled_call_types")
        val AUTH_TOKEN = stringPreferencesKey("auth_token")
        val AUTH_USER_ID = stringPreferencesKey("auth_user_id")
        val AUTH_EMAIL = stringPreferencesKey("auth_email")
        val AUTH_IS_REGISTERED = booleanPreferencesKey("auth_is_registered")
        val AUTH_DOB = stringPreferencesKey("auth_dob")
        val AUTH_PHONE = stringPreferencesKey("auth_phone")
        val AUTH_GENDER = stringPreferencesKey("auth_gender")
        val AUTH_PHOTO = stringPreferencesKey("auth_photo")
        val FCM_TOKEN = stringPreferencesKey("fcm_token")
    }

    val userSettings: Flow<UserSettings> = context.sparrowDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrNull()
        } ?: ThemeMode.SYSTEM

        val enabledCallTypes = prefs[Keys.ENABLED_CALL_TYPES]?.mapNotNull { name ->
            runCatching { CallTemplateType.valueOf(name) }.getOrNull()
        }?.toSet() ?: setOf(
            CallTemplateType.MISSED,
            CallTemplateType.INCOMING,
            CallTemplateType.ONGOING,
            CallTemplateType.OUTGOING,
        )

        val authUser = AuthUser(
            id = prefs[Keys.AUTH_USER_ID] ?: "",
            name = prefs[Keys.USER_NAME] ?: "",
            email = prefs[Keys.AUTH_EMAIL] ?: "",
            isRegistered = prefs[Keys.AUTH_IS_REGISTERED] ?: false,
            dob = prefs[Keys.AUTH_DOB] ?: "",
            phoneNumber = prefs[Keys.AUTH_PHONE] ?: "",
            gender = prefs[Keys.AUTH_GENDER] ?: "",
            profilePhoto = prefs[Keys.AUTH_PHOTO],
        )

        UserSettings(
            isServiceEnabled = prefs[Keys.SERVICE_ENABLED] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            notificationSetupCompleted = prefs[Keys.NOTIFICATION_SETUP_COMPLETED] ?: false,
            fcmToken = prefs[Keys.FCM_TOKEN] ?: "",
            themeMode = theme,
            userName = (prefs[Keys.USER_NAME] ?: "").ifBlank { "Sparrow User" },
            authToken = prefs[Keys.AUTH_TOKEN] ?: "",
            authUser = authUser,
            dailyLimit = prefs[Keys.DAILY_LIMIT] ?: 500,
            monthlyLimit = prefs[Keys.MONTHLY_LIMIT] ?: 10_000,
            firstCallOnly = prefs[Keys.FIRST_CALL_ONLY] ?: true,
            enabledCallTypes = enabledCallTypes,
        )
    }

    suspend fun getSnapshot(): UserSettings = userSettings.first()

    suspend fun setServiceEnabled(enabled: Boolean) {
        context.sparrowDataStore.edit { it[Keys.SERVICE_ENABLED] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.sparrowDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setNotificationSetupCompleted(completed: Boolean) {
        context.sparrowDataStore.edit { it[Keys.NOTIFICATION_SETUP_COMPLETED] = completed }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.sparrowDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUserName(name: String) {
        context.sparrowDataStore.edit { it[Keys.USER_NAME] = name.trim().ifEmpty { "Arjun Mehta" } }
    }

    suspend fun setLimits(daily: Int, monthly: Int) {
        context.sparrowDataStore.edit {
            it[Keys.DAILY_LIMIT] = daily.coerceIn(1, 50_000)
            it[Keys.MONTHLY_LIMIT] = monthly.coerceIn(daily.coerceAtLeast(1), 500_000)
        }
    }

    suspend fun setFirstCallOnly(firstCallOnly: Boolean) {
        context.sparrowDataStore.edit { it[Keys.FIRST_CALL_ONLY] = firstCallOnly }
    }

    suspend fun setCallTypeEnabled(callType: CallTemplateType, enabled: Boolean) {
        context.sparrowDataStore.edit { prefs ->
            val current = prefs[Keys.ENABLED_CALL_TYPES]?.toMutableSet()
                ?: CallTemplateType.entries.map { it.name }.toMutableSet()
            if (enabled) current.add(callType.name) else current.remove(callType.name)
            prefs[Keys.ENABLED_CALL_TYPES] = current
        }
    }

    suspend fun saveAuthSession(token: String, user: AuthUser) {
        context.sparrowDataStore.edit { prefs ->
            prefs[Keys.AUTH_TOKEN] = token
            prefs[Keys.AUTH_USER_ID] = user.id
            prefs[Keys.AUTH_EMAIL] = user.email
            prefs[Keys.AUTH_IS_REGISTERED] = user.isRegistered
            if (user.name.isNotBlank()) {
                prefs[Keys.USER_NAME] = user.name
            }
            prefs[Keys.AUTH_DOB] = user.dob
            prefs[Keys.AUTH_PHONE] = user.phoneNumber
            prefs[Keys.AUTH_GENDER] = user.gender
            if (user.profilePhoto != null) {
                prefs[Keys.AUTH_PHOTO] = user.profilePhoto
            } else {
                prefs.remove(Keys.AUTH_PHOTO)
            }
        }
    }

    suspend fun clearAuthSession() {
        context.sparrowDataStore.edit { prefs ->
            prefs.remove(Keys.AUTH_TOKEN)
            prefs.remove(Keys.AUTH_USER_ID)
            prefs.remove(Keys.AUTH_EMAIL)
            prefs.remove(Keys.AUTH_IS_REGISTERED)
            prefs.remove(Keys.AUTH_DOB)
            prefs.remove(Keys.AUTH_PHONE)
            prefs.remove(Keys.AUTH_GENDER)
            prefs.remove(Keys.AUTH_PHOTO)
            prefs.remove(Keys.NOTIFICATION_SETUP_COMPLETED)
        }
    }

    suspend fun saveFcmToken(token: String) {
        val cleaned = token.trim()
        if (cleaned.isEmpty()) return
        context.sparrowDataStore.edit { prefs ->
            prefs[Keys.FCM_TOKEN] = cleaned
        }
    }

    suspend fun getFcmToken(): String {
        return context.sparrowDataStore.data.map { it[Keys.FCM_TOKEN] ?: "" }.first()
    }
}
