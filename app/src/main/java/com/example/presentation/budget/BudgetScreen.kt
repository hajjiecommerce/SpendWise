package com.example.presentation.budget

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.Budget
import com.example.domain.model.CurrencyCatalog
import com.example.domain.usecase.BudgetEvaluation
import com.example.presentation.components.DashboardShimmerSkeleton
import com.example.presentation.components.ErrorStateCard
import com.example.presentation.components.UiState
import com.example.ui.theme.LocalSemanticColors
import java.util.Locale

/**
 * Screen 5 — Budget Management: Set monthly overall & category budgets,
 * view color-coded progress bars, >=80% warning badges, and configure monthly auto-reset.
 */
@Composable
fun BudgetScreen(
    viewModel: BudgetViewModel,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var editingTarget by remember { mutableStateOf<BudgetEvaluation?>(null) }

    when (val state = uiState) {
        is UiState.Loading -> DashboardShimmerSkeleton(modifier)
        is UiState.Error -> Box(
            modifier = modifier.fillMaxSize().padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            ErrorStateCard(message = state.message)
        }
        is UiState.Success -> {
            val data = state.data
            val overall = data.evaluations.firstOrNull { it.isOverall }
            val categoryItems = data.evaluations.filter { !it.isOverall }

            editingTarget?.let { target ->
                BudgetEditDialog(
                    target = target,
                    currencyCode = data.displayCurrency,
                    isArabic = isArabic,
                    onDismiss = { editingTarget = null },
                    onSave = { limit, autoReset ->
                        val catId = if (target.isOverall) Budget.OVERALL_BUDGET_ID else target.category!!.id
                        viewModel.saveBudget(catId, limit, data.displayCurrency, autoReset)
                        editingTarget = null
                    },
                    onDelete = {
                        val catId = if (target.isOverall) Budget.OVERALL_BUDGET_ID else target.category!!.id
                        viewModel.deleteBudget(catId)
                        editingTarget = null
                    }
                )
            }

            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 820.dp)
                        .testTag("budgets_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Text(
                            text = stringResource(R.string.budgets_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (overall != null) {
                        item {
                            BudgetProgressCard(
                                evaluation = overall,
                                currencyCode = data.displayCurrency,
                                isArabic = isArabic,
                                onClick = { editingTarget = overall },
                                modifier = Modifier.testTag("overall_budget_card")
                            )
                        }
                    }

                    item {
                        Text(
                            text = stringResource(R.string.budgets_category_section),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }

                    items(categoryItems, key = { it.category!!.id }) { eval ->
                        BudgetProgressCard(
                            evaluation = eval,
                            currencyCode = data.displayCurrency,
                            isArabic = isArabic,
                            onClick = { editingTarget = eval }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetProgressCard(
    evaluation: BudgetEvaluation,
    currencyCode: String,
    isArabic: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = evaluation.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600),
        label = "cat_budget_progress"
    )
    val barColor = when {
        evaluation.isExceeded -> semantic.danger
        evaluation.isWarning -> semantic.warning
        else -> semantic.healthy
    }

    val title = if (evaluation.isOverall) {
        stringResource(R.string.budgets_overall_title)
    } else {
        evaluation.category!!.localizedName(isArabic)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (evaluation.isOverall) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (evaluation.isOverall) 0.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (evaluation.isOverall) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                evaluation.category!!.color.copy(alpha = 0.2f)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (evaluation.isOverall) {
                            Icons.Rounded.AccountBalanceWallet
                        } else {
                            evaluation.category!!.icon
                        },
                        contentDescription = title,
                        tint = if (evaluation.isOverall) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            evaluation.category!!.color
                        }
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    val subtitle = if (evaluation.limitAmount > 0.0) {
                        stringResource(
                            R.string.budgets_spent_of,
                            CurrencyCatalog.format(evaluation.spentAmount, currencyCode, decimals = 0),
                            CurrencyCatalog.format(evaluation.limitAmount, currencyCode, decimals = 0)
                        )
                    } else {
                        "${CurrencyCatalog.format(evaluation.spentAmount, currencyCode, decimals = 0)} • ${
                            stringResource(R.string.budgets_not_set)
                        }"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (evaluation.isExceeded || evaluation.isWarning) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = barColor.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = barColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(
                                    if (evaluation.isExceeded) R.string.budgets_exceeded_badge else R.string.budgets_warning_badge
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = barColor
                            )
                        }
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.budgets_set_limit),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (evaluation.limitAmount > 0.0) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    color = barColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    strokeCap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun BudgetEditDialog(
    target: BudgetEvaluation,
    currencyCode: String,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSave: (Double, Boolean) -> Unit,
    onDelete: () -> Unit
) {
    var limitText by remember(target) {
        mutableStateOf(
            if (target.limitAmount > 0.0) "%.0f".format(Locale.US, target.limitAmount) else ""
        )
    }
    var autoReset by remember(target) {
        mutableStateOf(target.budget?.autoResetMonthly ?: true)
    }

    val title = if (target.isOverall) {
        stringResource(R.string.budgets_overall_title)
    } else {
        target.category!!.localizedName(isArabic)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${stringResource(R.string.budgets_edit_limit)}: $title") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1) limitText = filtered
                    },
                    label = { Text(stringResource(R.string.budgets_limit_label, currencyCode)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_limit_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.budgets_auto_reset),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(R.string.budgets_auto_reset_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoReset,
                        onCheckedChange = { autoReset = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = limitText.toDoubleOrNull() ?: 0.0
                    onSave(value.coerceAtLeast(0.0), autoReset)
                },
                modifier = Modifier.testTag("save_budget_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            Row {
                if (target.budget != null) {
                    TextButton(onClick = onDelete) {
                        Text(
                            text = stringResource(R.string.action_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}
