package com.clearpay.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.clearpay.app.data.db.CategoryBudgetEntity
import com.clearpay.app.data.db.RecurringExpenseEntity
import com.clearpay.app.data.db.TransactionEntity
import com.clearpay.app.data.db.TransactionStatus
import com.clearpay.app.data.db.TransactionType
import com.clearpay.app.data.repo.AppSnapshot
import com.clearpay.app.ui.ClearPayViewModel
import com.clearpay.app.ui.components.AnimatedProgressBar
import com.clearpay.app.ui.components.CategoryDonutChart
import com.clearpay.app.ui.components.CleanCard
import com.clearpay.app.ui.components.CleanEmptyState
import com.clearpay.app.ui.components.CleanGhostButton
import com.clearpay.app.ui.components.CleanPrimaryButton
import com.clearpay.app.ui.components.CleanTextField
import com.clearpay.app.ui.components.OverlineLabel
import com.clearpay.app.ui.components.StatusPill
import com.clearpay.app.ui.components.formatMoney
import com.clearpay.app.ui.icons.LucideIcons
import com.clearpay.app.ui.theme.LocalClearPayColors
import java.time.LocalDate
import kotlin.math.max

@Composable
fun BudgetsScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel
) {
    val colors = LocalClearPayColors.current
    val settings = snapshot.settings
    val hidden = settings.hideBalances
    var editingBudget by remember { mutableStateOf<CategoryBudgetEntity?>(null) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showRecurringDialog by remember { mutableStateOf(false) }
    var editingRecurring by remember { mutableStateOf<RecurringExpenseEntity?>(null) }

    val today = LocalDate.now()
    val thisMonthStart = today.withDayOfMonth(1)
    val lastMonthStart = thisMonthStart.minusMonths(1)
    val lastMonthEnd = thisMonthStart.minusDays(1)

    val spentByCategoryThisMonth = remember(snapshot.transactions) {
        snapshot.transactions
            .filter {
                it.status == TransactionStatus.COMPLETED &&
                    it.type == TransactionType.EXPENSE &&
                    runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.let { d ->
                        !d.isBefore(thisMonthStart) && !d.isAfter(today)
                    } == true
            }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { max(0.0, it.amount - it.reimbursedAmount) } }
    }

    val lastMonthTotal = remember(snapshot.transactions) {
        snapshot.transactions
            .filter {
                it.status == TransactionStatus.COMPLETED &&
                    it.type == TransactionType.EXPENSE &&
                    runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.let { d ->
                        !d.isBefore(lastMonthStart) && !d.isAfter(lastMonthEnd)
                    } == true
            }
            .sumOf { max(0.0, it.amount - it.reimbursedAmount) }
    }

    val totalBudget = snapshot.budgets.sumOf { it.monthlyLimit }.coerceAtLeast(0.0)
    val totalSpentThisMonth = spentByCategoryThisMonth.values.sum()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Transparent),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    OverlineLabel("SPENDING & LIMITS")
                    Spacer(Modifier.height(2.dp))
                    Text("Budgets", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                }
                CleanPrimaryButton(
                    text = "Add Category",
                    icon = LucideIcons.Plus,
                    onClick = {
                        editingBudget = null
                        showBudgetDialog = true
                    }
                )
            }
        }

        // Monthly Budget Overview + Comparison
        item {
            CleanCard(subtle = true, padding = 20.dp) {
                OverlineLabel("MONTHLY BUDGET OVERVIEW")
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Text(
                        formatMoney(totalSpentThisMonth, settings.currency, hidden),
                        style = MaterialTheme.typography.displayMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        "of ${formatMoney(totalBudget, settings.currency, hidden)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                Spacer(Modifier.height(10.dp))
                val frac = if (totalBudget > 0) (totalSpentThisMonth / totalBudget).toFloat() else 0f
                AnimatedProgressBar(
                    progress = frac,
                    fillColor = if (frac > 1f) colors.negative else if (frac > 0.85f) colors.warning else colors.positive
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Remaining: ${formatMoney(max(0.0, totalBudget - totalSpentThisMonth), settings.currency, hidden)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Text(
                        "Last month: ${formatMoney(lastMonthTotal, settings.currency, hidden)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            }
        }

        // Spending Analytics Donut
        item {
            CleanCard(padding = 20.dp) {
                OverlineLabel("SPENDING ANALYTICS")
                Spacer(Modifier.height(10.dp))
                CategoryDonutChart(
                    slices = spentByCategoryThisMonth.entries.map { it.key to it.value }.sortedByDescending { it.second }
                )
            }
        }

        item {
            OverlineLabel("CATEGORY BUDGETS")
        }

        if (snapshot.budgets.isEmpty()) {
            item {
                CleanEmptyState(
                    icon = LucideIcons.PieChart,
                    title = "No category budgets yet",
                    subtitle = "Create limits for Food, Transportation, Shopping, or custom categories.",
                    actionLabel = "Add Category",
                    onAction = {
                        editingBudget = null
                        showBudgetDialog = true
                    }
                )
            }
        } else {
            items(snapshot.budgets, key = { it.id }) { budget ->
                val spent = spentByCategoryThisMonth[budget.category] ?: 0.0
                val ratio = if (budget.monthlyLimit > 0) (spent / budget.monthlyLimit).toFloat() else 0f
                val barColor = when {
                    ratio > 1f -> colors.negative
                    ratio > 0.85f -> colors.warning
                    else -> colors.accent
                }

                CleanCard(padding = 16.dp, onClick = {
                    editingBudget = budget
                    showBudgetDialog = true
                }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(budget.category, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            if (ratio >= 0.85f) {
                                StatusPill(
                                    if (ratio > 1f) "Over" else "Near limit",
                                    if (ratio > 1f) colors.negative else colors.warning,
                                    if (ratio > 1f) colors.negativeSoft else colors.warningSoft
                                )
                            }
                        }
                        Text(
                            "${formatMoney(spent, settings.currency, hidden)} / ${formatMoney(budget.monthlyLimit, settings.currency, hidden)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    AnimatedProgressBar(progress = ratio, fillColor = barColor)
                }
            }
        }

        // Recurring Expenses Section
        item {
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                OverlineLabel("RECURRING EXPENSES")
                CleanGhostButton("Add Recurring", onClick = {
                    editingRecurring = null
                    showRecurringDialog = true
                })
            }
        }

        if (snapshot.recurringExpenses.isEmpty()) {
            item {
                CleanEmptyState(
                    icon = LucideIcons.Refresh,
                    title = "No recurring expenses",
                    subtitle = "Track subscriptions, transit passes, or monthly plans."
                )
            }
        } else {
            items(snapshot.recurringExpenses, key = { "rec_${it.id}" }) { item ->
                CleanCard(padding = 14.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text(
                                "${item.category} · Day ${item.dayOfMonth} · ${item.paymentMethod}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatMoney(item.amount, settings.currency, hidden), style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "Log now",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accent,
                                    modifier = Modifier.clickable {
                                        viewModel.saveTransaction(
                                            TransactionEntity(
                                                title = item.title,
                                                amount = item.amount,
                                                type = TransactionType.EXPENSE,
                                                category = item.category,
                                                paymentMethod = item.paymentMethod,
                                                dateIso = LocalDate.now().toString(),
                                                status = TransactionStatus.COMPLETED,
                                                notes = "Recurring expense"
                                            )
                                        )
                                        viewModel.showBanner("Logged ${item.title} expense.")
                                    }
                                )
                                Text(
                                    "Delete",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.negative,
                                    modifier = Modifier.clickable { viewModel.deleteRecurring(item) }
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(108.dp)) }
    }

    if (showBudgetDialog) {
        BudgetEditorDialog(
            existing = editingBudget,
            currency = settings.currency,
            onDismiss = { showBudgetDialog = false },
            onDelete = editingBudget?.let { b ->
                {
                    viewModel.deleteBudget(b)
                    showBudgetDialog = false
                }
            },
            onSave = { b ->
                viewModel.saveBudget(b)
                showBudgetDialog = false
            }
        )
    }

    if (showRecurringDialog) {
        RecurringEditorDialog(
            existing = editingRecurring,
            settings = settings,
            onDismiss = { showRecurringDialog = false },
            onSave = { rec ->
                viewModel.saveRecurring(rec)
                showRecurringDialog = false
            }
        )
    }
}

@Composable
private fun BudgetEditorDialog(
    existing: CategoryBudgetEntity?,
    currency: String,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (CategoryBudgetEntity) -> Unit
) {
    val colors = LocalClearPayColors.current
    var category by remember { mutableStateOf(existing?.category ?: "") }
    var limitText by remember { mutableStateOf(existing?.let { String.format("%.2f", it.monthlyLimit) } ?: "50.00") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.dialogBg,
        title = { Text(if (existing == null) "New Category Budget" else "Edit Budget", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CleanTextField(category, { category = it }, "CATEGORY NAME", placeholder = "e.g. Dining Out")
                CleanTextField(limitText, { limitText = it }, "MONTHLY LIMIT ($currency)", prefix = "$", keyboardType = KeyboardType.Decimal)
                if (onDelete != null) {
                    HorizontalDivider(color = colors.border)
                    Text("Delete category", style = MaterialTheme.typography.labelLarge, color = colors.negative, modifier = Modifier.clickable { onDelete() })
                }
            }
        },
        confirmButton = {
            CleanPrimaryButton("Save", onClick = {
                if (category.isNotBlank()) {
                    onSave(
                        CategoryBudgetEntity(
                            id = existing?.id ?: 0L,
                            category = category.trim(),
                            monthlyLimit = limitText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 50.0,
                            isCustom = existing?.isCustom ?: true,
                            isDemo = existing?.isDemo ?: false
                        )
                    )
                }
            })
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        }
    )
}

@Composable
private fun RecurringEditorDialog(
    existing: RecurringExpenseEntity?,
    settings: com.clearpay.app.data.prefs.UserSettings,
    onDismiss: () -> Unit,
    onSave: (RecurringExpenseEntity) -> Unit
) {
    val colors = LocalClearPayColors.current
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amountText by remember { mutableStateOf(existing?.let { String.format("%.2f", it.amount) } ?: "10.00") }
    var category by remember { mutableStateOf(existing?.category ?: "Subscriptions") }
    var dayText by remember { mutableStateOf((existing?.dayOfMonth ?: 1).toString()) }
    var active by remember { mutableStateOf(existing?.isActive ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.dialogBg,
        title = { Text("Recurring Expense", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CleanTextField(title, { title = it }, "NAME", placeholder = "e.g. Spotify")
                CleanTextField(amountText, { amountText = it }, "AMOUNT (${settings.currency})", prefix = "$", keyboardType = KeyboardType.Decimal)
                CleanTextField(category, { category = it }, "CATEGORY")
                CleanTextField(dayText, { dayText = it }, "DAY OF MONTH (1-28)", keyboardType = KeyboardType.Number)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Active", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    com.clearpay.app.ui.components.CupertinoSwitch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            CleanPrimaryButton("Save", onClick = {
                if (title.isNotBlank()) {
                    onSave(
                        RecurringExpenseEntity(
                            id = existing?.id ?: 0L,
                            title = title.trim(),
                            amount = amountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            category = category.ifBlank { "Subscriptions" },
                            paymentMethod = settings.customPaymentMethods.firstOrNull() ?: "Debit card",
                            dayOfMonth = (dayText.toIntOrNull() ?: 1).coerceIn(1, 28),
                            isActive = active
                        )
                    )
                }
            })
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        }
    )
}
