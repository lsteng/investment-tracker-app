package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "resonteng_prefs")

data class UserSettings(
    val hasDcaPlan: Boolean = false,
    val monthlyTargetAmount: Double = 0.0,
    val dcaDayOfMonth: Int = 6,
    val reminderEnabled: Boolean = false,
    val reminderDay: Int = 5,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val hasInitializedSampleData: Boolean = false,
    val isSampleDataBannerVisible: Boolean = true,
    val lastSheetUrl: String = "",
    val lastPrivateSheetInput: String = "",
    val googleWebClientId: String = ""
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val HAS_USER_DCA_PLAN = booleanPreferencesKey("has_user_dca_plan")
        val MONTHLY_TARGET = doublePreferencesKey("monthly_target_amount")
        val DCA_DAY = intPreferencesKey("dca_day_of_month")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_DAY = intPreferencesKey("reminder_day")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val HAS_INIT_SAMPLE = booleanPreferencesKey("has_initialized_sample_data")
        val SAMPLE_BANNER_VISIBLE = booleanPreferencesKey("sample_banner_visible")
        val LAST_SHEET_URL = stringPreferencesKey("last_sheet_url")
        val LAST_PRIVATE_SHEET_INPUT = stringPreferencesKey("last_private_sheet_input")
        val GOOGLE_WEB_CLIENT_ID = stringPreferencesKey("google_web_client_id")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val storedTarget = prefs[Keys.MONTHLY_TARGET]
        // Previously MONTHLY_TARGET was only written when the user explicitly saved a DCA plan.
        // If absent on upgrade or fresh install, the user has NOT configured a real DCA plan yet.
        val hasDcaPlan = prefs[Keys.HAS_USER_DCA_PLAN] ?: (storedTarget != null && storedTarget > 0.0)
        val effectiveTarget = if (hasDcaPlan) (storedTarget ?: 0.0).coerceAtLeast(0.0) else 0.0
        UserSettings(
            hasDcaPlan = hasDcaPlan && effectiveTarget > 0.0,
            monthlyTargetAmount = effectiveTarget,
            dcaDayOfMonth = prefs[Keys.DCA_DAY] ?: 6,
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            reminderDay = prefs[Keys.REMINDER_DAY] ?: 5,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 9,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
            hasInitializedSampleData = prefs[Keys.HAS_INIT_SAMPLE] ?: false,
            isSampleDataBannerVisible = prefs[Keys.SAMPLE_BANNER_VISIBLE] ?: true,
            lastSheetUrl = prefs[Keys.LAST_SHEET_URL] ?: "",
            lastPrivateSheetInput = prefs[Keys.LAST_PRIVATE_SHEET_INPUT] ?: "",
            googleWebClientId = prefs[Keys.GOOGLE_WEB_CLIENT_ID] ?: ""
        )
    }

    suspend fun getSettingsOnce(): UserSettings = settingsFlow.first()

    suspend fun updateDcaPlanConfig(monthlyTarget: Double, dayOfMonth: Int) {
        context.dataStore.edit { prefs ->
            val safeTarget = monthlyTarget.coerceAtLeast(0.0)
            prefs[Keys.MONTHLY_TARGET] = safeTarget
            prefs[Keys.DCA_DAY] = dayOfMonth.coerceIn(1, 28)
            prefs[Keys.HAS_USER_DCA_PLAN] = safeTarget > 0.0
        }
    }

    suspend fun clearDcaPlanConfig() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.MONTHLY_TARGET)
            prefs[Keys.HAS_USER_DCA_PLAN] = false
        }
    }

    suspend fun updateReminderConfig(
        enabled: Boolean,
        day: Int,
        hour: Int,
        minute: Int
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REMINDER_ENABLED] = enabled
            prefs[Keys.REMINDER_DAY] = day.coerceIn(1, 28)
            prefs[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun markSampleInitialized(bannerVisible: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_INIT_SAMPLE] = true
            prefs[Keys.SAMPLE_BANNER_VISIBLE] = bannerVisible
        }
    }

    suspend fun setSampleBannerVisible(visible: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SAMPLE_BANNER_VISIBLE] = visible
        }
    }

    suspend fun saveLastSheetUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SHEET_URL] = url.trim()
        }
    }

    suspend fun saveLastPrivateSheetInput(input: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_PRIVATE_SHEET_INPUT] = input.trim()
        }
    }

    suspend fun saveGoogleWebClientId(clientId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GOOGLE_WEB_CLIENT_ID] = clientId.trim()
        }
    }
}
