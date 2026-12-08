package com.example.presentation.add_expense

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.R
import com.example.domain.model.CurrencyCatalog
import com.example.domain.model.Expense
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PredefinedCategories
import com.example.domain.model.RecurrenceInterval
import com.example.presentation.components.CurrencyPickerSheet
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Screen 2 — Add/Edit Expense ModalBottomSheet with large auto-formatted numeric amount,
 * scrollable category chips, DatePicker, expandable note, payment toggle, recurrence selector,
 * haptic feedback, and Lottie success confirmation.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddExpenseSheet(
    viewModel: AddExpenseViewModel,
    defaultCurrency: String,
    initialExpense: Expense?,
    isArabic: Boolean,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val saveStatus by viewModel.saveStatus.collectAsStateWithLifecycle()

    var amountText by remember(initialExpense) {
        mutableStateOf(
            if (initialExpense != null) "%.2f".format(Locale.US, initialExpense.amount) else ""
        )
    }
    var selectedCurrency by remember(initialExpense, defaultCurrency) {
        mutableStateOf(initialExpense?.currencyCode ?: defaultCurrency)
    }
    var currencyMenuExpanded by remember { mutableStateOf(false) }
    var selectedCategoryId by remember(initialExpense) {
        mutableStateOf(initialExpense?.categoryId ?: PredefinedCategories.all.first().id)
    }
    var selectedDateMillis by remember(initialExpense) {
        mutableLongStateOf(initialExpense?.dateEpochMillis ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var noteExpanded by remember(initialExpense) {
        mutableStateOf(!initialExpense?.note.isNullOrBlank())
    }
    var noteText by remember(initialExpense) {
        mutableStateOf(initialExpense?.note.orEmpty())
    }
    var paymentMethod by remember(initialExpense) {
        mutableStateOf(initialExpense?.paymentMethod ?: PaymentMethod.CARD)
    }
    var recurrence by remember(initialExpense) {
        mutableStateOf(initialExpense?.recurrence ?: RecurrenceInterval.NONE)
    }

    LaunchedEffect(Unit) {
        viewModel.resetStatus()
    }

    LaunchedEffect(saveStatus) {
        if (saveStatus is SaveExpenseStatus.Saved) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(950)
            viewModel.resetStatus()
            onDismiss()
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedDateMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (currencyMenuExpanded) {
        CurrencyPickerSheet(
            selectedCode = selectedCurrency,
            isArabic = isArabic,
            onSelect = { code ->
                selectedCurrency = code
                currencyMenuExpanded = false
            },
            onDismiss = { currencyMenuExpanded = false },
            title = stringResource(R.string.field_currency)
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        if (saveStatus is SaveExpenseStatus.Saved) {
            val successComposition by rememberLottieComposition(
                LottieCompositionSpec.RawRes(R.raw.anim_success)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LottieAnimation(
                    composition = successComposition,
                    iterations = 1,
                    modifier = Modifier.size(140.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.expense_saved_message),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
                    .navigationBarsPadding()
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(
                        if (initialExpense == null) R.string.sheet_add_expense else R.string.sheet_edit_expense
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                // Amount + Currency selector row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1) {
                                amountText = filtered
                            }
                        },
                        label = { Text(stringResource(R.string.field_amount)) },
                        placeholder = { Text("0.00") },
                        textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        prefix = {
                            Text(
                                text = CurrencyCatalog.find(selectedCurrency).symbol + " ",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("expense_amount_input")
                    )

                    val selectedInfo = CurrencyCatalog.find(selectedCurrency)
                    OutlinedButton(
                        onClick = { currencyMenuExpanded = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(60.dp)
                            .testTag("expense_currency_button")
                    ) {
                        Text(
                            text = "${selectedInfo.flag} ${selectedInfo.code}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Multi-currency conversion preview against base USD & display currency
                val previewVal = amountText.toDoubleOrNull() ?: 1.0
                if (!selectedCurrency.equals(defaultCurrency, ignoreCase = true)) {
                    val converted = CurrencyCatalog.convert(previewVal, selectedCurrency, defaultCurrency)
                    Text(
                        text = "${CurrencyCatalog.exchangeRateLabel(selectedCurrency, defaultCurrency)} • ≈ ${
                            CurrencyCatalog.format(converted, defaultCurrency)
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                } else if (!selectedCurrency.equals(CurrencyCatalog.BASE_CURRENCY_CODE, ignoreCase = true)) {
                    val usdVal = CurrencyCatalog.toUsd(previewVal, selectedCurrency)
                    Text(
                        text = "${CurrencyCatalog.rateAgainstUsdLabel(selectedCurrency)} • ≈ ${
                            CurrencyCatalog.format(usdVal, CurrencyCatalog.BASE_CURRENCY_CODE)
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Horizontal scrollable Category chips
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.field_category),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PredefinedCategories.all.forEach { category ->
                            val selected = category.id == selectedCategoryId
                            FilterChip(
                                selected = selected,
                                onClick = { selectedCategoryId = category.id },
                                label = { Text(category.localizedName(isArabic)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = category.icon,
                                        contentDescription = null,
                                        tint = if (selected) category.color else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = category.color.copy(alpha = 0.2f),
                                    selectedLabelColor = MaterialTheme.colorScheme.onSurface
                                ),
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                    }
                }

                // Date Picker Row
                val formattedDate = SimpleDateFormat(
                    "EEE, dd MMM yyyy",
                    if (isArabic) Locale.forLanguageTag("ar") else Locale.ENGLISH
                ).format(Date(selectedDateMillis))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showDatePicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.field_date),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formattedDate,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Payment Method Toggle
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.field_payment_method),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val methods = listOf(
                            PaymentMethod.CASH to Pair(R.string.payment_cash, Icons.Rounded.Payments),
                            PaymentMethod.CARD to Pair(R.string.payment_card, Icons.Rounded.CreditCard),
                            PaymentMethod.WALLET to Pair(R.string.payment_wallet, Icons.Rounded.Wallet)
                        )
                        methods.forEachIndexed { idx, (method, meta) ->
                            SegmentedButton(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = methods.size),
                                icon = {
                                    Icon(
                                        imageVector = meta.second,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            ) {
                                Text(stringResource(meta.first))
                            }
                        }
                    }
                }

                // Recurrence Interval Selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.field_recurrence),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            RecurrenceInterval.NONE to R.string.recurrence_none,
                            RecurrenceInterval.DAILY to R.string.recurrence_daily,
                            RecurrenceInterval.WEEKLY to R.string.recurrence_weekly,
                            RecurrenceInterval.MONTHLY to R.string.recurrence_monthly
                        ).forEach { (interval, labelRes) ->
                            FilterChip(
                                selected = recurrence == interval,
                                onClick = { recurrence = interval },
                                label = { Text(stringResource(labelRes)) },
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }

                // Expandable Note section
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { noteExpanded = !noteExpanded }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.field_note),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (noteExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null
                        )
                    }
                    AnimatedVisibility(visible = noteExpanded) {
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { if (it.length <= 300) noteText = it },
                            placeholder = { Text(stringResource(R.string.field_note_hint)) },
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("expense_note_input")
                        )
                    }
                }

                if (saveStatus is SaveExpenseStatus.Error) {
                    val errCode = (saveStatus as SaveExpenseStatus.Error).message
                    val errText = if (errCode == "INVALID_AMOUNT") {
                        stringResource(R.string.error_invalid_amount)
                    } else {
                        errCode
                    }
                    Text(
                        text = errText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.saveExpense(
                            editingId = initialExpense?.id,
                            amountText = amountText,
                            currencyCode = selectedCurrency,
                            categoryId = selectedCategoryId,
                            dateMillis = selectedDateMillis,
                            note = noteText,
                            paymentMethod = paymentMethod,
                            recurrence = recurrence
                        )
                    },
                    enabled = saveStatus !is SaveExpenseStatus.Saving,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_expense_button")
                ) {
                    if (saveStatus is SaveExpenseStatus.Saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = stringResource(
                                if (initialExpense == null) R.string.action_save else R.string.action_update
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
