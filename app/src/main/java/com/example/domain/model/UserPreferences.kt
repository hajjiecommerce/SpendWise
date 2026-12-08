package com.example.domain.model

/** App color theme mode. */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

/** App language setting supporting English (LTR) and Arabic (RTL). */
enum class AppLanguage(val code: String) {
    SYSTEM("system"),
    ENGLISH("en"),
    ARABIC("ar");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

/** AI & API integration mode: built-in Firebase AI Logic or user-supplied API key. */
enum class ApiProviderMode {
    BUILT_IN_AI,
    CUSTOM_GEMINI,
    CUSTOM_OPENAI
}

/**
 * User preferences persisted locally in Jetpack DataStore.
 */
data class UserPreferences(
    val currencyCode: String = "USD",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val notificationsEnabled: Boolean = true,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val pinLockEnabled: Boolean = false,
    val pinCode: String = "",
    val biometricEnabled: Boolean = false,
    val lastBudgetAlertMonthKey: String = "",
    val apiProviderMode: ApiProviderMode = ApiProviderMode.BUILT_IN_AI,
    val customApiKey: String = "",
    val customApiBaseUrl: String = DEFAULT_OPENAI_BASE_URL,
    val customApiModel: String = ""
) {
    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
        const val DEFAULT_OPENAI_BASE_URL = "https://api.openai.com/v1"
        const val DEFAULT_OPENAI_MODEL = "gpt-4o-mini"
    }
}
