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
    val lastBudgetAlertMonthKey: String = ""
)
