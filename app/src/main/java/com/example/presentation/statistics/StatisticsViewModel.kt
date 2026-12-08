package com.example.presentation.statistics

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.CurrencyCatalog
import com.example.domain.model.Expense
import com.example.domain.model.PredefinedCategories
import com.example.domain.repository.ExpenseRepository
import com.example.domain.repository.PreferencesRepository
import com.example.domain.usecase.ExpenseAnalyticsUseCase
import com.example.domain.usecase.ExportBackupSerializer
import com.example.domain.usecase.StatisticsSummary
import com.example.presentation.components.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Combined Statistics screen payload. */
data class StatisticsData(
    val summary: StatisticsSummary,
    val expenses: List<Expense>,
    val displayCurrency: String
)

/**
 * ViewModel for Screen 4 — Statistics & Reports, computing 7-day trend, category distribution,
 * month-over-month comparison, and CSV/PDF export.
 */
class StatisticsViewModel(
    expenseRepository: ExpenseRepository,
    preferencesRepository: PreferencesRepository,
    currentUserId: String
) : ViewModel() {

    val uiState: StateFlow<UiState<StatisticsData>> = combine(
        expenseRepository.observeExpenses(currentUserId),
        preferencesRepository.preferencesFlow
    ) { expenses, prefs ->
        val summary = ExpenseAnalyticsUseCase.computeStatistics(
            expenses = expenses,
            displayCurrency = prefs.currencyCode
        )
        StatisticsData(
            summary = summary,
            expenses = expenses,
            displayCurrency = prefs.currencyCode
        )
    }
        .map<StatisticsData, UiState<StatisticsData>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing statistics", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load statistics"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    suspend fun exportCsvToUri(context: Context, uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val data = (uiState.value as? UiState.Success)?.data
                ?: error("Statistics data not loaded")
            val csv = ExportBackupSerializer.exportToCsv(data.expenses, data.displayCurrency)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(csv.toByteArray(Charsets.UTF_8))
            } ?: error("Cannot open output stream")
        }
    }

    suspend fun exportPdfToUri(context: Context, uri: Uri, isArabic: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val data = (uiState.value as? UiState.Success)?.data
                    ?: error("Statistics data not loaded")
                val pdf = PdfDocument()
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas

                val titlePaint = Paint().apply {
                    textSize = 20f
                    isFakeBoldText = true
                    color = android.graphics.Color.rgb(61, 90, 254)
                }
                val headingPaint = Paint().apply {
                    textSize = 14f
                    isFakeBoldText = true
                    color = android.graphics.Color.BLACK
                }
                val bodyPaint = Paint().apply {
                    textSize = 11f
                    color = android.graphics.Color.DKGRAY
                }

                var y = 54f
                canvas.drawText("SpendWise — Expense Report", 40f, y, titlePaint)
                y += 28f
                canvas.drawText(
                    "This Month: ${CurrencyCatalog.format(data.summary.thisMonthTotal, data.displayCurrency)} | " +
                        "Last Month: ${CurrencyCatalog.format(data.summary.lastMonthTotal, data.displayCurrency)}",
                    40f,
                    y,
                    headingPaint
                )
                y += 28f
                canvas.drawText("Recent Transactions:", 40f, y, headingPaint)
                y += 20f

                val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                data.expenses.sortedByDescending { it.dateEpochMillis }.take(28).forEach { exp ->
                    val cat = PredefinedCategories.findById(exp.categoryId).localizedName(isArabic)
                    val amt = CurrencyCatalog.format(
                        CurrencyCatalog.convert(exp.amount, exp.currencyCode, data.displayCurrency),
                        data.displayCurrency
                    )
                    val line = "${fmt.format(Date(exp.dateEpochMillis))}  |  $cat  |  $amt  |  ${exp.note.orEmpty().take(36)}"
                    canvas.drawText(line, 40f, y, bodyPaint)
                    y += 18f
                }

                pdf.finishPage(page)
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    pdf.writeTo(stream)
                } ?: error("Cannot open output stream")
                pdf.close()
            }
        }

    private companion object {
        const val TAG = "StatsVM"
    }
}
