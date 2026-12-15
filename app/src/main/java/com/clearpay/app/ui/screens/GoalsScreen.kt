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
import com.clearpay.app.data.db.SavingsGoalEntity
import com.clearpay.app.data.repo.AppSnapshot
import com.clearpay.app.ui.ClearPayViewModel
import com.clearpay.app.ui.components.AnimatedCircularRing
import com.clearpay.app.ui.components.AnimatedCurrencyText
import com.clearpay.app.ui.components.AnimatedProgressBar
import com.clearpay.app.ui.components.CleanCard
import com.clearpay.app.ui.components.CleanEmptyState
import com.clearpay.app.ui.components.CleanGhostButton
import com.clearpay.app.ui.components.CleanPrimaryButton
import com.clearpay.app.ui.components.CleanTextField
import com.clearpay.app.ui.components.ExpandableSection
import com.clearpay.app.ui.components.OverlineLabel
import com.clearpay.app.ui.components.StatusPill
import com.clearpay.app.ui.components.formatMoney
import com.clearpay.app.ui.icons.LucideIcons
import com.clearpay.app.ui.theme.LocalClearPayColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.max

@Composable
fun GoalsScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel
) {
    val colors = LocalClearPayColors.current
    val settings = snapshot.settings
    val hidden = settings.hideBalances
    var showGoalEditor by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var transferTarget by remember { mutableStateOf<Pair<SavingsGoalEntity, Boolean>?>(null) } // Boolean = isDeposit

    val monthStart = LocalDate.now().withDayOfMonth(1)
    val savedThisMonth = remember(snapshot.contributions) {
        snapshot.contributions
            .filter {
                runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.let { d ->
                    !d.isBefore(monthStart)
                } == true
            }
            .sumOf { it.amount }
    }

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
                    OverlineLabel("SAVINGS & TARGETS")
                    Spacer(Modifier.height(2.dp))
                    Text("Goals", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                }
                CleanPrimaryButton(
                    text = "New Goal",
                    icon = LucideIcons.Plus,
                    onClick = {
                        editingGoal = null
                        showGoalEditor = true
                    }
                )
            }
        }

        // Total Savings Banner (Unified single-balance earmark model)
        item {
            val summary = snapshot.summary
            val firstGoalProj = snapshot.goals.firstOrNull()?.let { summary.goalProjections[it.id] }
            CleanCard(subtle = true, padding = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OverlineLabel("EARMARKED IN GOALS")
                    StatusPill(
                        "Projected: ${formatMoney(summary.projectedBalanceAfterUpcoming, settings.currency, hidden)}",
                        colors.accent,
                        colors.accentSoft
                    )
                }
                Spacer(Modifier.height(6.dp))
                AnimatedCurrencyText(
                    amount = summary.totalSavings,
                    currency = settings.currency,
                    hidden = hidden,
                    style = MaterialTheme.typography.displayMedium,
                    color = colors.positive
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Part of your ${formatMoney(summary.availableBalance, settings.currency, hidden)} bank balance · Safe to spend: ${formatMoney(summary.netWorth, settings.currency, hidden)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Saved this month: ${formatMoney(firstGoalProj?.savedThisMonth ?: savedThisMonth, settings.currency, hidden)} · Setting money aside earmarks your balance without adding fake cash.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
                if (summary.totalSavings > summary.availableBalance + 0.01) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Note: Goal earmarks exceed current bank balance by ${formatMoney(summary.totalSavings - summary.availableBalance, settings.currency, hidden)}.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.warning
                    )
                    Spacer(Modifier.height(8.dp))
                    CleanGhostButton(
                        text = "Sync Bank Balance to ${formatMoney(summary.totalSavings, settings.currency, hidden)}",
                        onClick = { viewModel.syncRealBankBalance(summary.totalSavings) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (snapshot.goals.isEmpty()) {
            item {
                CleanEmptyState(
                    icon = LucideIcons.Target,
                    title = "No savings goals yet",
                    subtitle = "Set a goal like Emergency Fund or New Laptop and track every paycheque allocation.",
                    actionLabel = "Create Savings Goal",
                    onAction = {
                        editingGoal = null
                        showGoalEditor = true
                    }
                )
            }
        } else {
            items(snapshot.goals, key = { it.id }) { goal ->
                val pct = if (goal.targetAmount > 0) (goal.currentAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f) else 0f
                val remaining = max(0.0, goal.targetAmount - goal.currentAmount)
                val contribs = snapshot.contributions.filter { it.goalId == goal.id }
                val proj = snapshot.summary.goalProjections[goal.id]
                val monthFmt = DateTimeFormatter.ofPattern("MMM yyyy")
                val regularMonths = proj?.regularMonthsLeft ?: run {
                    val pace = max(settings.defaultSavingsAllocationAmount * 2.0, savedThisMonth)
                    if (remaining <= 0.0) 0 else ceil(remaining / max(1.0, pace)).toInt()
                }
                val regularEst = if (remaining <= 0.0) "Completed" else {
                    (proj?.regularEstimatedDate ?: LocalDate.now().plusMonths(regularMonths.toLong())).format(monthFmt)
                }
                val projectedEst = if (remaining <= 0.0) "Completed" else {
                    (proj?.projectedEstimatedDate ?: LocalDate.now().plusMonths(regularMonths.toLong())).format(monthFmt)
                }

                CleanCard(padding = 20.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(goal.name, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                                if (goal.isPrimary) StatusPill("PRIMARY", colors.accent, colors.accentSoft)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Target ${formatMoney(goal.targetAmount, settings.currency, hidden)} · Est. $regularEst",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    "Projected: $projectedEst",
                                    colors.positive,
                                    colors.positiveSoft
                                )
                            }
                        }
                        AnimatedCircularRing(
                            progress = pct,
                            color = colors.positive,
                            centerText = "${(pct * 100).toInt()}%"
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    AnimatedProgressBar(progress = pct, fillColor = colors.positive)
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Saved: ${formatMoney(goal.currentAmount, settings.currency, hidden)}", style = MaterialTheme.typography.labelLarge, color = colors.positive)
                        Text("Remaining: ${formatMoney(remaining, settings.currency, hidden)}", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CleanPrimaryButton(
                            text = "Contribute",
                            onClick = { transferTarget = goal to true },
                            modifier = Modifier.weight(1f)
                        )
                        CleanGhostButton(
                            text = "Withdraw",
                            onClick = { transferTarget = goal to false }
                        )
                        CleanGhostButton(
                            text = "Edit",
                            onClick = {
                                editingGoal = goal
                                showGoalEditor = true
                            }
                        )
                    }

                    if (proj != null) {
                        Spacer(Modifier.height(10.dp))
                        ExpandableSection("How Est. & Projected Month work") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Est. uses your steady per-paycheque allocation or recent savings contributions (excluding initial setup). Projected Month factors in your Projected Balance from upcoming shifts, recent income, paycheques, and saving habits.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                                HorizontalDivider(color = colors.border)
                                BreakdownRow("Remaining to target", formatMoney(proj.remaining, settings.currency, hidden))
                                BreakdownRow(
                                    "Regular Est. pace",
                                    "${formatMoney(proj.regularMonthlyPace, settings.currency, hidden)}/mo · $regularEst"
                                )
                                BreakdownRow(
                                    "Recent 60d monthly income",
                                    formatMoney(proj.recentMonthlyIncome, settings.currency, hidden),
                                    colors.positive
                                )
                                BreakdownRow(
                                    "Recent 60d monthly spend",
                                    "-${formatMoney(proj.recentMonthlyExpenses, settings.currency, hidden)}",
                                    colors.negative
                                )
                                BreakdownRow(
                                    "Upcoming shifts boost",
                                    "+${formatMoney(proj.projectedBoostFromUpcoming, settings.currency, hidden)}",
                                    colors.accent
                                )
                                BreakdownRow(
                                    "Projected pace & month",
                                    "${formatMoney(proj.projectedMonthlyPace, settings.currency, hidden)}/mo · $projectedEst",
                                    colors.positive
                                )
                            }
                        }
                    }

                    if (contribs.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        ExpandableSection("Contribution history (${contribs.size})") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                contribs.take(8).forEach { c ->
                                    val sign = if (c.amount >= 0) "+" else "-"
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${c.sourceLabel} · ${c.dateIso}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                        Text(
                                            "$sign${formatMoney(kotlin.math.abs(c.amount), settings.currency, hidden)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (c.amount >= 0) colors.positive else colors.negative
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(108.dp)) }
    }

    if (showGoalEditor) {
        GoalEditorDialog(
            existing = editingGoal,
            currency = settings.currency,
            onDismiss = { showGoalEditor = false },
            onDelete = editingGoal?.let { g ->
                {
                    viewModel.deleteGoal(g)
                    showGoalEditor = false
                }
            },
            onSave = { g ->
                viewModel.saveGoal(g)
                showGoalEditor = false
            }
        )
    }

    transferTarget?.let { (goal, isDeposit) ->
        GoalTransferDialog(
            goal = goal,
            isDeposit = isDeposit,
            currency = settings.currency,
            onDismiss = { transferTarget = null },
            onConfirm = { amount, note, alsoAddToBank ->
                if (isDeposit) viewModel.contributeToGoal(goal.id, amount, note, alsoAddToBank)
                else viewModel.withdrawFromGoal(goal.id, amount, note)
                transferTarget = null
            }
        )
    }
}

@Composable
private fun GoalEditorDialog(
    existing: SavingsGoalEntity?,
    currency: String,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (SavingsGoalEntity) -> Unit
) {
    val colors = LocalClearPayColors.current
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var targetText by remember { mutableStateOf(existing?.let { String.format("%.2f", it.targetAmount) } ?: "1000.00") }
    var targetDateText by remember { mutableStateOf(existing?.targetDateIso ?: LocalDate.now().plusMonths(6).toString()) }
    var isPrimary by remember { mutableStateOf(existing?.isPrimary ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.dialogBg,
        title = { Text(if (existing == null) "New Savings Goal" else "Edit Goal", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CleanTextField(name, { name = it }, "GOAL NAME", placeholder = "e.g. Emergency Fund")
                CleanTextField(targetText, { targetText = it }, "TARGET AMOUNT ($currency)", prefix = "$", keyboardType = KeyboardType.Decimal)
                CleanTextField(targetDateText, { targetDateText = it }, "TARGET DATE (YYYY-MM-DD)")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Primary goal on dashboard", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    com.clearpay.app.ui.components.CupertinoSwitch(checked = isPrimary, onCheckedChange = { isPrimary = it })
                }
                if (onDelete != null) {
                    HorizontalDivider(color = colors.border)
                    Text("Delete goal", style = MaterialTheme.typography.labelLarge, color = colors.negative, modifier = Modifier.clickable { onDelete() })
                }
            }
        },
        confirmButton = {
            CleanPrimaryButton("Save Goal", onClick = {
                if (name.isNotBlank()) {
                    onSave(
                        SavingsGoalEntity(
                            id = existing?.id ?: 0L,
                            name = name.trim(),
                            targetAmount = targetText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 100.0,
                            currentAmount = existing?.currentAmount ?: 0.0,
                            targetDateIso = runCatching { LocalDate.parse(targetDateText.trim()).toString() }.getOrNull(),
                            isPrimary = isPrimary,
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
fun GoalTransferDialog(
    goal: SavingsGoalEntity,
    isDeposit: Boolean,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (Double, String, Boolean) -> Unit
) {
    val colors = LocalClearPayColors.current
    var amountText by remember { mutableStateOf("50.00") }
    var note by remember { mutableStateOf("") }
    var alsoAddToBank by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.dialogBg,
        title = {
            Text(
                if (isDeposit) "Contribute to ${goal.name}" else "Withdraw from ${goal.name}",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (isDeposit) "Earmarks money inside your bank balance for this goal without subtracting from your real balance."
                    else "Releases earmarked funds from this goal back into Safe to Spend.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                CleanTextField(amountText, { amountText = it }, "AMOUNT ($currency)", prefix = "$", keyboardType = KeyboardType.Decimal)
                CleanTextField(note, { note = it }, "NOTE (OPTIONAL)", placeholder = "e.g. Paycheque allocation")
                if (isDeposit) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("New deposit into bank", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            Text("Turn ON if this money wasn't already in your Balance", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                        }
                        com.clearpay.app.ui.components.CupertinoSwitch(checked = alsoAddToBank, onCheckedChange = { alsoAddToBank = it })
                    }
                }
            }
        },
        confirmButton = {
            CleanPrimaryButton(if (isDeposit) "Add Funds" else "Withdraw", onClick = {
                val amt = amountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                if (amt > 0) onConfirm(amt, note, alsoAddToBank)
            })
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        }
    )
}
