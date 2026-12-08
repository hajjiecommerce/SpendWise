package com.example.presentation.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.CustomAiApiClient
import com.example.data.service.FinancialBackupService
import com.example.domain.model.ApiProviderMode
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import com.example.domain.repository.BudgetRepository
import com.example.domain.repository.ExpenseRepository
import com.example.domain.repository.PreferencesRepository
import com.example.util.ApiSecurityValidator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel for Screen 6 — Settings, managing preferences, currency, theme, language,
 * PIN/biometric security, standard JSON backup/share/restore, and data clear.
 */
class SettingsViewModel(
    private val expenseRepository: ExpenseRepository,
    private val budgetRepository: BudgetRepository,
    private val preferencesRepository: PreferencesRepository,
    private val currentUserId: String,
    private val onDataMutated: () -> Unit,
    private val backupService: FinancialBackupService = FinancialBackupService(
        expenseRepository = expenseRepository,
        budgetRepository = budgetRepository,
        preferencesRepository = preferencesRepository
    )
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserPreferences()
        )

    fun setCurrency(code: String) {
        viewModelScope.launch {
            preferencesRepository.updateCurrency(code)
            onDataMutated()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.updateThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateDynamicColor(enabled) }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch { preferencesRepository.updateLanguage(code) }
    }

    fun setNotifications(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch { preferencesRepository.updateNotifications(enabled, hour, minute) }
    }

    fun setPinLock(enabled: Boolean, pinCode: String) {
        viewModelScope.launch { preferencesRepository.updatePinLock(enabled, pinCode) }
    }

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateBiometricLock(enabled) }
    }

    fun saveApiConfig(
        mode: ApiProviderMode,
        apiKey: String,
        baseUrl: String,
        model: String
    ) {
        viewModelScope.launch {
            val cleanBase = ApiSecurityValidator.normalizeBaseUrl(
                baseUrl,
                UserPreferences.DEFAULT_OPENAI_BASE_URL
            )
            preferencesRepository.updateApiConfig(mode, apiKey.trim(), cleanBase, model.trim())
        }
    }

    fun clearApiConfig() {
        viewModelScope.launch {
            preferencesRepository.updateApiConfig(
                mode = ApiProviderMode.BUILT_IN_AI,
                apiKey = "",
                baseUrl = UserPreferences.DEFAULT_OPENAI_BASE_URL,
                model = ""
            )
        }
    }

    suspend fun testApiConnection(
        mode: ApiProviderMode,
        apiKey: String,
        baseUrl: String,
        model: String
    ): Result<String> = CustomAiApiClient.testConnection(mode, apiKey, baseUrl, model)

    fun suggestedBackupFileName(): String = backupService.suggestedBackupFileName()

    suspend fun exportBackupJson(context: Context, uri: Uri): Result<Unit> =
        backupService.saveBackupLocally(context, currentUserId, uri).map {}

    suspend fun createShareBackupIntent(context: Context, chooserTitle: String): Result<Intent> =
        backupService.createShareBackupIntent(context, currentUserId, chooserTitle)

    suspend fun importBackupJson(context: Context, uri: Uri): Result<Int> =
        backupService.restoreBackupFromUri(context, currentUserId, uri).map { summary ->
            onDataMutated()
            summary.totalRestored
        }

    suspend fun clearAllUserData(): Result<Unit> {
        val expRes = expenseRepository.clearAllExpenses(currentUserId)
        val budRes = budgetRepository.clearAllBudgets(currentUserId)
        onDataMutated()
        return if (expRes.isSuccess && budRes.isSuccess) {
            Result.success(Unit)
        } else {
            expRes.exceptionOrNull()?.let { Result.failure(it) }
                ?: budRes
        }
    }
}
