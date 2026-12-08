package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ApiProviderMode
import com.example.domain.model.AppLanguage
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import com.example.domain.repository.ApiProviderModeProxy
import com.example.domain.repository.PreferencesRepository
import com.example.domain.repository.ThemeModeProxy
import com.example.util.PinSecurityHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.spendWiseDataStore: DataStore<Preferences> by preferencesDataStore(name = "spendwise_prefs")

/**
 * Jetpack DataStore Preferences implementation for theme, currency, language, lock, and widget state.
 */
class DataStorePreferencesRepository(
    private val context: Context
) : PreferencesRepository {

    private object Keys {
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val PIN_LOCK_ENABLED = booleanPreferencesKey("pin_lock_enabled")
        val PIN_CODE = stringPreferencesKey("pin_code")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val LAST_BUDGET_ALERT_MONTH = stringPreferencesKey("last_budget_alert_month")
        val WIDGET_TODAY_TOTAL = stringPreferencesKey("widget_today_total")
        val WIDGET_CURRENCY_CODE = stringPreferencesKey("widget_currency_code")
        val API_PROVIDER_MODE = stringPreferencesKey("api_provider_mode")
        val CUSTOM_API_KEY = stringPreferencesKey("custom_api_key")
        val CUSTOM_API_BASE_URL = stringPreferencesKey("custom_api_base_url")
        val CUSTOM_API_MODEL = stringPreferencesKey("custom_api_model")
    }

    override val preferencesFlow: Flow<UserPreferences> =
        context.spendWiseDataStore.data.map { prefs ->
            UserPreferences(
                currencyCode = prefs[Keys.CURRENCY_CODE] ?: "USD",
                themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] }
                    ?: ThemeMode.SYSTEM,
                dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
                language = AppLanguage.fromCode(prefs[Keys.LANGUAGE_CODE] ?: "system"),
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                reminderHour = prefs[Keys.REMINDER_HOUR] ?: 20,
                reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
                pinLockEnabled = prefs[Keys.PIN_LOCK_ENABLED] ?: false,
                pinCode = prefs[Keys.PIN_CODE] ?: "",
                biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
                lastBudgetAlertMonthKey = prefs[Keys.LAST_BUDGET_ALERT_MONTH] ?: "",
                apiProviderMode = ApiProviderMode.entries.firstOrNull {
                    it.name == prefs[Keys.API_PROVIDER_MODE]
                } ?: ApiProviderMode.BUILT_IN_AI,
                customApiKey = prefs[Keys.CUSTOM_API_KEY] ?: "",
                customApiBaseUrl = prefs[Keys.CUSTOM_API_BASE_URL] ?: UserPreferences.DEFAULT_OPENAI_BASE_URL,
                customApiModel = prefs[Keys.CUSTOM_API_MODEL] ?: ""
            )
        }

    override suspend fun updateCurrency(currencyCode: String) {
        context.spendWiseDataStore.edit { it[Keys.CURRENCY_CODE] = currencyCode }
    }

    override suspend fun updateThemeMode(themeMode: ThemeModeProxy) {
        context.spendWiseDataStore.edit { it[Keys.THEME_MODE] = themeMode.name }
    }

    override suspend fun updateDynamicColor(enabled: Boolean) {
        context.spendWiseDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    override suspend fun updateLanguage(languageCode: String) {
        context.spendWiseDataStore.edit { it[Keys.LANGUAGE_CODE] = languageCode }
    }

    override suspend fun updateNotifications(enabled: Boolean, hour: Int, minute: Int) {
        context.spendWiseDataStore.edit {
            it[Keys.NOTIFICATIONS_ENABLED] = enabled
            it[Keys.REMINDER_HOUR] = hour
            it[Keys.REMINDER_MINUTE] = minute
        }
    }

    override suspend fun updatePinLock(enabled: Boolean, pinCode: String) {
        val persistedValue = if (enabled && pinCode.isNotBlank()) {
            PinSecurityHelper.hashPin(pinCode)
        } else {
            ""
        }
        context.spendWiseDataStore.edit {
            it[Keys.PIN_LOCK_ENABLED] = enabled
            it[Keys.PIN_CODE] = persistedValue
        }
    }

    override suspend fun updateBiometricLock(enabled: Boolean) {
        context.spendWiseDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    override suspend fun updateLastBudgetAlertMonthKey(monthKey: String) {
        context.spendWiseDataStore.edit { it[Keys.LAST_BUDGET_ALERT_MONTH] = monthKey }
    }

    override suspend fun updateWidgetTodayTotal(formattedTodayTotal: String, currencyCode: String) {
        context.spendWiseDataStore.edit {
            it[Keys.WIDGET_TODAY_TOTAL] = formattedTodayTotal
            it[Keys.WIDGET_CURRENCY_CODE] = currencyCode
        }
        // Also mirror into SharedPreferences for synchronous AppWidgetProvider RemoteViews reads
        context.getSharedPreferences("spendwise_widget_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("today_total", formattedTodayTotal)
            .putString("currency_code", currencyCode)
            .apply()
    }

    override suspend fun updateApiConfig(
        mode: ApiProviderModeProxy,
        apiKey: String,
        baseUrl: String,
        model: String
    ) {
        context.spendWiseDataStore.edit {
            it[Keys.API_PROVIDER_MODE] = mode.name
            it[Keys.CUSTOM_API_KEY] = apiKey.trim()
            it[Keys.CUSTOM_API_BASE_URL] = baseUrl.trim()
            it[Keys.CUSTOM_API_MODEL] = model.trim()
        }
    }

    override suspend fun clearPreferences() {
        context.spendWiseDataStore.edit { it.clear() }
    }
}
