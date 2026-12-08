package com.example.data.service

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.domain.repository.BudgetRepository
import com.example.domain.repository.ExpenseRepository
import com.example.domain.repository.PreferencesRepository
import com.example.domain.usecase.ExportBackupSerializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Generated standard JSON backup artifact ready for local save or OS sharing. */
data class FinancialExportArtifact(
    val fileName: String,
    val jsonContent: String,
    val expensesCount: Int,
    val budgetsCount: Int
)

/** Summary returned after restoring a JSON backup archive. */
data class BackupRestoreSummary(
    val expensesRestored: Int,
    val budgetsRestored: Int
) {
    val totalRestored: Int get() = expensesRestored + budgetsRestored
}

/**
 * Service responsible for exporting user financial records (expenses, budgets, and currency settings)
 * into a standard JSON format, saving locally via Storage Access Framework, sharing via FileProvider,
 * and restoring from JSON backup archives.
 */
class FinancialBackupService(
    private val expenseRepository: ExpenseRepository,
    private val budgetRepository: BudgetRepository,
    private val preferencesRepository: PreferencesRepository
) {

    fun suggestedBackupFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(nowMillis))
        return "spendwise_backup_$stamp.json"
    }

    /**
     * Collects the user's current expenses, budgets, and primary currency preference
     * and serializes them into a standard JSON backup document.
     */
    suspend fun buildStandardJsonExport(
        userId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<FinancialExportArtifact> = withContext(Dispatchers.IO) {
        runCatching {
            val expenses = expenseRepository.observeExpenses(userId).first()
            val budgets = budgetRepository.observeBudgets(userId).first()
            val prefs = preferencesRepository.preferencesFlow.first()
            val jsonContent = ExportBackupSerializer.exportToJson(
                expenses = expenses,
                budgets = budgets,
                nowMillis = nowMillis,
                primaryCurrency = prefs.currencyCode
            )
            FinancialExportArtifact(
                fileName = suggestedBackupFileName(nowMillis),
                jsonContent = jsonContent,
                expensesCount = expenses.size,
                budgetsCount = budgets.size
            )
        }
    }

    /**
     * Exports financial data to standard JSON and writes it to a user-selected local document [destinationUri].
     */
    suspend fun saveBackupLocally(
        context: Context,
        userId: String,
        destinationUri: Uri
    ): Result<FinancialExportArtifact> = withContext(Dispatchers.IO) {
        runCatching {
            val artifact = buildStandardJsonExport(userId).getOrThrow()
            context.contentResolver.openOutputStream(destinationUri)?.use { stream ->
                stream.write(artifact.jsonContent.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Unable to open local backup destination")
            artifact
        }
    }

    /**
     * Exports financial data to a cached `.json` file and creates an Android share chooser [Intent]
     * backed by [FileProvider] so the user can send it via email, cloud drive, or messaging apps.
     */
    suspend fun createShareBackupIntent(
        context: Context,
        userId: String,
        chooserTitle: String
    ): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            val artifact = buildStandardJsonExport(userId).getOrThrow()
            val exportDir = File(context.cacheDir, EXPORTS_CACHE_DIR).apply { mkdirs() }
            // Clean previous cached export files so cache stays tidy
            exportDir.listFiles()?.forEach { oldFile ->
                if (oldFile.isFile) oldFile.delete()
            }
            val targetFile = File(exportDir, artifact.fileName)
            targetFile.writeText(artifact.jsonContent, Charsets.UTF_8)

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = MIME_JSON
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, artifact.fileName)
                clipData = ClipData.newRawUri(artifact.fileName, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(sendIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    /**
     * Reads a JSON backup archive from [sourceUri] and restores expenses, budgets, and currency preference.
     */
    suspend fun restoreBackupFromUri(
        context: Context,
        userId: String,
        sourceUri: Uri
    ): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(sourceUri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: error("Unable to read backup file")

            val details = ExportBackupSerializer.importDetailedFromJson(raw, userId).getOrThrow()
            val expCount = expenseRepository.importExpenses(userId, details.expenses).getOrThrow()
            val budCount = budgetRepository.importBudgets(userId, details.budgets).getOrThrow()
            details.primaryCurrency?.let { code ->
                preferencesRepository.updateCurrency(code)
            }
            BackupRestoreSummary(
                expensesRestored = expCount,
                budgetsRestored = budCount
            )
        }
    }

    private companion object {
        const val EXPORTS_CACHE_DIR = "exports"
        const val MIME_JSON = "application/json"
    }
}
