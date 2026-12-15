package com.clearpay.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.clearpay.app.data.db.ShiftEntity
import com.clearpay.app.data.db.ShiftStatus
import com.clearpay.app.data.db.TransactionStatus
import com.clearpay.app.data.db.TransactionType
import com.clearpay.app.data.prefs.GoalSplitRule
import com.clearpay.app.data.repo.AppSnapshot
import com.clearpay.app.domain.payroll.CanadianPayrollEngine
import com.clearpay.app.ui.ClearPayViewModel
import com.clearpay.app.ui.components.AnimatedProgressBar
import com.clearpay.app.ui.components.BarChart
import com.clearpay.app.ui.components.CleanCard
import com.clearpay.app.ui.components.CleanEmptyState
import com.clearpay.app.ui.components.CleanGhostButton
import com.clearpay.app.ui.components.CleanPrimaryButton
import com.clearpay.app.ui.components.CleanTextField
import com.clearpay.app.ui.components.LiquidGlassSurface
import com.clearpay.app.ui.components.OverlineLabel
import com.clearpay.app.ui.components.StatusPill
import com.clearpay.app.ui.components.formatMoney
import com.clearpay.app.ui.icons.LucideIcons
import com.clearpay.app.ui.theme.LocalClearPayColors
import com.clearpay.app.ui.theme.LocalIosFeelEnabled
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

@Composable
fun OverlayTopBar(
    overline: String,
    title: String,
    onBack: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val iosFeel = LocalIosFeelEnabled.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iosFeel) {
            LiquidGlassSurface(
                modifier = Modifier
                    .size(42.dp)
                    .clickable { onBack() },
                shape = CircleShape
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(LucideIcons.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.bgSubtle)
                    .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(LucideIcons.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column {
            OverlineLabel(overline)
            Text(title, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
        }
    }
}

@Composable
fun PaychequeReviewScreen(
    periodId: Long,
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel,
    onBack: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val settings = snapshot.settings
    val hidden = settings.hideBalances
    val period = snapshot.payPeriods.firstOrNull { it.id == periodId }
        ?: snapshot.summary.currentPayPeriod

    var showShiftDialog by remember { mutableStateOf(false) }
    var editingShift by remember { mutableStateOf<ShiftEntity?>(null) }

    var q1 by remember { mutableStateOf(true) }
    var q2 by remember { mutableStateOf(false) }
    var q3 by remember { mutableStateOf(false) }
    var q4 by remember { mutableStateOf(false) }
    var q5 by remember { mutableStateOf(false) }

    val periodShifts = remember(snapshot.shifts, period) {
        if (period == null) emptyList()
        else {
            val s = LocalDate.parse(period.startDateIso)
            val e = LocalDate.parse(period.endDateIso)
            snapshot.shifts.filter { sh ->
                runCatching { LocalDate.parse(sh.dateIso) }.getOrNull()?.let { d ->
                    !d.isBefore(s) && !d.isAfter(e)
                } == true
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OverlayTopBar("PRE-PAYDAY REVIEW", "Paycheque Review", onBack)
        }

        if (period == null) {
            item {
                CleanEmptyState(
                    icon = LucideIcons.Clock,
                    title = "No active pay period",
                    subtitle = "Configure your payday schedule in Employment Settings."
                )
            }
            return@LazyColumn
        }

        item {
            CleanCard(subtle = true, padding = 18.dp) {
                StatusPill("PAYDAY ${period.paydayIso}", colors.accent, colors.accentSoft)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Pay period ${period.startDateIso} to ${period.endDateIso}",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Review your shifts and estimated Canadian payroll deductions before payday. Money will not be marked received until you confirm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Wrong payday dates? Edit payday schedule →",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent,
                    modifier = Modifier.clickable {
                        viewModel.pushOverlay(com.clearpay.app.ui.AppOverlayRoute.EmploymentSettings)
                    }
                )
            }
        }

        // 5 Mandatory Review Questions
        item {
            CleanCard(padding = 18.dp) {
                OverlineLabel("SHIFT REVIEW CHECKLIST")
                Spacer(Modifier.height(10.dp))
                CheckQuestionRow("1. Are all your recorded shifts for this pay period correct?", q1) { q1 = it }
                CheckQuestionRow("2. Did you work any additional shifts that haven't been entered?", q2) { q2 = it }
                CheckQuestionRow("3. Do you have any new shifts to add?", q3) { q3 = it }
                CheckQuestionRow("4. Did any shifts get cancelled?", q4) { q4 = it }
                CheckQuestionRow("5. Do any existing shift hours need correcting?", q5) { q5 = it }
                Spacer(Modifier.height(10.dp))
                CleanGhostButton(
                    text = "+ Add Missing Shift",
                    onClick = {
                        editingShift = null
                        showShiftDialog = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            OverlineLabel("SHIFTS IN THIS PAY PERIOD (${periodShifts.size})")
        }

        if (periodShifts.isEmpty()) {
            item {
                CleanEmptyState(
                    icon = LucideIcons.Calendar,
                    title = "No shifts logged in this period",
                    subtitle = "Add any shifts worked between ${period.startDateIso} and ${period.endDateIso}.",
                    actionLabel = "Add Shift",
                    onAction = {
                        editingShift = null
                        showShiftDialog = true
                    }
                )
            }
        } else {
            items(periodShifts, key = { it.id }) { shift ->
                ShiftCardRow(
                    shift = shift,
                    settings = settings,
                    hidden = hidden,
                    onEdit = {
                        editingShift = shift
                        showShiftDialog = true
                    },
                    onToggleCancel = { viewModel.toggleShiftCancelled(shift) },
                    onDelete = { viewModel.deleteShift(shift) }
                )
            }
        }

        // Complete Summary Before Confirming
        item {
            CleanCard(subtle = true, padding = 20.dp) {
                OverlineLabel("FINAL PAYCHEQUE ESTIMATE SUMMARY")
                Spacer(Modifier.height(10.dp))
                TaxBreakdownTable(period, settings.currency, hidden)
                Spacer(Modifier.height(14.dp))
                CleanPrimaryButton(
                    text = "Confirm & Finish Review",
                    icon = LucideIcons.Check,
                    onClick = { viewModel.markPeriodReviewed(period.id) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item { Spacer(Modifier.height(40.dp)) }
    }

    if (showShiftDialog) {
        ShiftEditorDialog(
            initialDate = period?.endDateIso?.let { LocalDate.parse(it) }?.coerceAtMost(LocalDate.now()) ?: LocalDate.now(),
            existing = editingShift,
            settings = settings,
            onDismiss = { showShiftDialog = false },
            onSave = { s ->
                viewModel.saveShift(s)
                showShiftDialog = false
            }
        )
    }
}

@Composable
private fun CheckQuestionRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalClearPayColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
    }
}

@Composable
fun PaydayConfirmScreen(
    periodId: Long,
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel,
    onBack: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val settings = snapshot.settings
    val period = snapshot.payPeriods.firstOrNull { it.id == periodId }
        ?: snapshot.summary.awaitingPaymentPeriod
        ?: snapshot.summary.currentPayPeriod

    var actualAmountText by remember(period) {
        mutableStateOf(String.format("%.2f", period?.estimatedNet ?: 0.0))
    }
    var paymentMethod by remember { mutableStateOf("Bank transfer") }
    var usePercentSplit by remember(settings.paydaySplitPercentEnabled) {
        mutableStateOf(settings.paydaySplitPercentEnabled)
    }
    var selectedGoalId by remember(snapshot.goals) { mutableStateOf(snapshot.goals.firstOrNull()?.id) }
    var allocateText by remember { mutableStateOf(String.format("%.2f", settings.defaultSavingsAllocationAmount)) }
    var saveAsDefaultSplit by remember { mutableStateOf(true) }
    val splitPercents = remember(snapshot.goals, settings.paydayAutoSplitRules) {
        mutableStateMapOf<Long, Float>().apply {
            val rules = settings.paydayAutoSplitRules.associate { it.goalId to it.percent.toFloat() }
            if (rules.isNotEmpty()) {
                snapshot.goals.forEach { g -> put(g.id, rules[g.id] ?: 0f) }
            } else {
                snapshot.goals.forEachIndexed { idx, g ->
                    put(g.id, if (idx == 0) settings.defaultPaydaySplitPercent.toFloat().coerceIn(0f, 100f) else 0f)
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            OverlayTopBar("PAYDAY CONFIRMATION", "Have you been paid?", onBack)
        }

        if (period == null) {
            item {
                CleanEmptyState(
                    icon = LucideIcons.DollarSign,
                    title = "No pending paycheque",
                    subtitle = "All current pay periods are up to date."
                )
            }
            return@LazyColumn
        }

        val actualVal = actualAmountText.toDoubleOrNull() ?: 0.0
        val diff = CanadianPayrollEngine.round2(actualVal - period.estimatedNet)

        item {
            CleanCard(subtle = true, padding = 20.dp) {
                OverlineLabel("PAY PERIOD ${period.startDateIso} – ${period.endDateIso}")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Estimated take-home: ${formatMoney(period.estimatedNet, settings.currency)}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Based on ${String.format("%.2f", period.estimatedHours)} hours worked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        item {
            CleanCard(padding = 20.dp) {
                CleanTextField(
                    value = actualAmountText,
                    onValueChange = { actualAmountText = it },
                    label = "ACTUAL AMOUNT RECEIVED (${settings.currency})",
                    prefix = "$",
                    keyboardType = KeyboardType.Decimal
                )
                Spacer(Modifier.height(10.dp))
                val diffLabel = when {
                    abs(diff) < 0.01 -> "Matches estimate exactly"
                    diff > 0 -> "+${formatMoney(diff, settings.currency)} above estimate"
                    else -> "-${formatMoney(abs(diff), settings.currency)} below estimate"
                }
                StatusPill(
                    label = diffLabel,
                    fg = if (diff >= 0) colors.positive else colors.warning,
                    bg = if (diff >= 0) colors.positiveSoft else colors.warningSoft
                )

                Spacer(Modifier.height(14.dp))
                OverlineLabel("PAYMENT METHOD")
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    settings.customPaymentMethods.forEach { method ->
                        FilterChip(method, paymentMethod == method) { paymentMethod = method }
                    }
                }

                if (snapshot.goals.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OverlineLabel("PAYDAY GOAL AUTO-SPLIT")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip("% Split", usePercentSplit) { usePercentSplit = true }
                            FilterChip("$ Fixed", !usePercentSplit) { usePercentSplit = false }
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    if (usePercentSplit) {
                        val primaryGoal = snapshot.goals.first()
                        val totalPct = splitPercents.values.sum().coerceIn(0f, 100f)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0, 25, 50, 75, 100).forEach { presetPct ->
                                val isActive = kotlin.math.abs((splitPercents[primaryGoal.id] ?: 0f) - presetPct) < 1f &&
                                    snapshot.goals.drop(1).all { (splitPercents[it.id] ?: 0f) < 1f }
                                FilterChip("$presetPct%", isActive) {
                                    snapshot.goals.forEachIndexed { idx, g ->
                                        splitPercents[g.id] = if (idx == 0) presetPct.toFloat() else 0f
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))

                        snapshot.goals.forEach { goal ->
                            val currentPct = splitPercents[goal.id] ?: 0f
                            val otherSum = splitPercents.entries.filter { it.key != goal.id }.sumOf { it.value.toDouble() }.toFloat()
                            val maxAllowed = (100f - otherSum).coerceAtLeast(0f)
                            val estDollar = CanadianPayrollEngine.round2(actualVal * (currentPct / 100.0))
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(goal.name, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                    Text(
                                        "${currentPct.toInt()}% (${formatMoney(estDollar, settings.currency)})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.positive
                                    )
                                }
                                Slider(
                                    value = currentPct.coerceIn(0f, maxAllowed),
                                    onValueChange = { v ->
                                        splitPercents[goal.id] = v.coerceIn(0f, maxAllowed)
                                    },
                                    valueRange = 0f..100f
                                )
                            }
                        }

                        val totalAllocatedDollars = CanadianPayrollEngine.round2(actualVal * (totalPct / 100.0))
                        val keepCash = CanadianPayrollEngine.round2((actualVal - totalAllocatedDollars).coerceAtLeast(0.0))
                        CleanCard(subtle = true, padding = 12.dp) {
                            BreakdownRow("Allocated to goals (${totalPct.toInt()}%)", formatMoney(totalAllocatedDollars, settings.currency), colors.positive)
                            BreakdownRow("Remaining Safe to Spend", formatMoney(keepCash, settings.currency))
                        }
                        CheckQuestionRow("Save % split as my default for next payday", saveAsDefaultSplit) {
                            saveAsDefaultSplit = it
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip("None", selectedGoalId == null) { selectedGoalId = null }
                            snapshot.goals.forEach { g ->
                                FilterChip(g.name, selectedGoalId == g.id) { selectedGoalId = g.id }
                            }
                        }
                        if (selectedGoalId != null) {
                            Spacer(Modifier.height(10.dp))
                            CleanTextField(
                                value = allocateText,
                                onValueChange = { allocateText = it },
                                label = "ALLOCATION AMOUNT (${settings.currency})",
                                prefix = "$",
                                keyboardType = KeyboardType.Decimal
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                CleanPrimaryButton(
                    text = "Yes, I've Been Paid",
                    icon = LucideIcons.Check,
                    onClick = {
                        if (usePercentSplit && snapshot.goals.isNotEmpty()) {
                            val totalPct = splitPercents.values.sum().coerceAtLeast(0f)
                            val scale = if (totalPct > 100f) 100f / totalPct else 1f
                            val rules = snapshot.goals.mapNotNull { g ->
                                val pct = ((splitPercents[g.id] ?: 0f) * scale).toDouble()
                                if (pct > 0.5) GoalSplitRule(g.id, pct) else null
                            }
                            if (saveAsDefaultSplit) {
                                viewModel.updateSettings { s ->
                                    s.copy(
                                        paydaySplitPercentEnabled = true,
                                        paydayAutoSplitRules = rules
                                    )
                                }
                            }
                            val allocations = rules.map { rule ->
                                rule.goalId to CanadianPayrollEngine.round2(actualVal * (rule.percent / 100.0))
                            }
                            viewModel.confirmPaychequeWithSplits(
                                periodId = period.id,
                                actualAmount = actualVal,
                                paymentMethod = paymentMethod,
                                allocations = allocations
                            )
                        } else {
                            viewModel.confirmPaychequeReceived(
                                periodId = period.id,
                                actualAmount = actualVal,
                                paymentMethod = paymentMethod,
                                allocateGoalId = selectedGoalId,
                                allocateAmount = if (selectedGoalId != null) allocateText.toDoubleOrNull() ?: 0.0 else 0.0
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                CleanGhostButton(
                    text = "Not Yet (Keep Pending)",
                    onClick = { viewModel.markPaydayNotYet(period.id) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun WeeklyReportScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel,
    onBack: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val settings = snapshot.settings
    val hidden = settings.hideBalances
    val today = LocalDate.now()
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    val weekEnd = weekStart.plusDays(6)
    val nextWeekStart = weekStart.plusWeeks(1)
    val nextWeekEnd = nextWeekStart.plusDays(6)

    var showShiftDialog by remember { mutableStateOf(false) }
    var editingShift by remember { mutableStateOf<ShiftEntity?>(null) }

    val thisWeekShifts = snapshot.shifts.filter {
        it.status != ShiftStatus.CANCELLED &&
            runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.let { d ->
                !d.isBefore(weekStart) && !d.isAfter(weekEnd)
            } == true
    }
    val nextWeekShifts = snapshot.shifts.filter {
        runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.let { d ->
            !d.isBefore(nextWeekStart) && !d.isAfter(nextWeekEnd)
        } == true
    }

    val weekHours = thisWeekShifts.sumOf { it.totalHours }
    val weekCalc = CanadianPayrollEngine.calculatePaychequeFromGross(
        grossEarnings = weekHours * settings.hourlyWage,
        regularHours = weekHours,
        profile = settings.toPayrollProfile()
    )
    val weekExpenses = snapshot.transactions.filter {
        it.status == TransactionStatus.COMPLETED &&
            it.type == TransactionType.EXPENSE &&
            runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.let { d ->
                !d.isBefore(weekStart) && !d.isAfter(weekEnd)
            } == true
    }.sumOf { it.amount }

    val dailyHoursBars = (0..6).map { offset ->
        val d = weekStart.plusDays(offset.toLong())
        val h = thisWeekShifts.filter { it.dateIso == d.toString() }.sumOf { it.totalHours }
        d.format(DateTimeFormatter.ofPattern("EEE")) to h
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            OverlayTopBar("WEEKLY FINANCIAL & SHIFT REVIEW", "Weekly Report", onBack)
        }

        item {
            CleanCard(subtle = true, padding = 20.dp) {
                OverlineLabel("${weekStart.format(DateTimeFormatter.ofPattern("MMM d"))} – ${weekEnd.format(DateTimeFormatter.ofPattern("MMM d"))}")
                Spacer(Modifier.height(10.dp))
                BreakdownRow("Hours worked this week", "${String.format("%.2f", weekHours)}h")
                BreakdownRow("Gross earnings (est.)", formatMoney(weekCalc.grossEarnings, settings.currency, hidden))
                BreakdownRow("Estimated take-home", formatMoney(weekCalc.netPay, settings.currency, hidden), colors.positive)
                BreakdownRow("Weekly expenses", "-${formatMoney(weekExpenses, settings.currency, hidden)}", colors.negative)
                BreakdownRow("Total saved", formatMoney(snapshot.summary.totalSavings, settings.currency, hidden), colors.positive)
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                BreakdownRow(
                    "Next payday (${snapshot.summary.nextPayday ?: "Soon"})",
                    "Est. ${formatMoney(snapshot.summary.expectedNetPay, settings.currency, hidden)}"
                )
            }
        }

        item {
            CleanCard(padding = 20.dp) {
                OverlineLabel("HOURS WORKED THIS WEEK")
                Spacer(Modifier.height(12.dp))
                BarChart(bars = dailyHoursBars)
            }
        }

        snapshot.goals.firstOrNull()?.let { goal ->
            item {
                val pct = if (goal.targetAmount > 0) (goal.currentAmount / goal.targetAmount).toFloat() else 0f
                CleanCard(padding = 18.dp) {
                    OverlineLabel("SAVINGS GOAL PROGRESS")
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(goal.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text("${(pct * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = colors.positive)
                    }
                    Spacer(Modifier.height(8.dp))
                    AnimatedProgressBar(progress = pct, fillColor = colors.positive)
                }
            }
        }

        // Combined Weekly Shift Review section
        item {
            CleanCard(subtle = true, padding = 18.dp) {
                OverlineLabel("NEXT WEEK SHIFT REVIEW")
                Spacer(Modifier.height(6.dp))
                Text("Plan next week (${nextWeekStart.format(DateTimeFormatter.ofPattern("MMM d"))} – ${nextWeekEnd.format(DateTimeFormatter.ofPattern("MMM d"))})", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "• Do you have any new shifts next week?\n• Have any shifts changed?\n• Have any shifts been cancelled?",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                CleanPrimaryButton(
                    text = "Add Shift for Next Week",
                    icon = LucideIcons.Plus,
                    onClick = {
                        editingShift = null
                        showShiftDialog = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        items(nextWeekShifts, key = { "nw_${it.id}" }) { shift ->
            ShiftCardRow(
                shift = shift,
                settings = settings,
                hidden = hidden,
                onEdit = {
                    editingShift = shift
                    showShiftDialog = true
                },
                onToggleCancel = { viewModel.toggleShiftCancelled(shift) },
                onDelete = { viewModel.deleteShift(shift) }
            )
        }

        item { Spacer(Modifier.height(40.dp)) }
    }

    if (showShiftDialog) {
        ShiftEditorDialog(
            initialDate = nextWeekStart.plusDays(1),
            existing = editingShift,
            settings = settings,
            onDismiss = { showShiftDialog = false },
            onSave = { s ->
                viewModel.saveShift(s)
                showShiftDialog = false
            }
        )
    }
}

@Composable
fun GlobalSearchScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel,
    onBack: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val settings = snapshot.settings
    val hidden = settings.hideBalances
    var query by remember { mutableStateOf("") }

    val matchingShifts = remember(query, snapshot.shifts) {
        if (query.isBlank()) snapshot.shifts.take(5)
        else snapshot.shifts.filter {
            it.employer.contains(query, true) || it.dateIso.contains(query, true) || it.notes.contains(query, true)
        }
    }
    val matchingTxs = remember(query, snapshot.transactions) {
        if (query.isBlank()) snapshot.transactions.take(5)
        else snapshot.transactions.filter {
            it.title.contains(query, true) || it.category.contains(query, true) ||
                it.paymentMethod.contains(query, true) || it.dateIso.contains(query, true)
        }
    }
    val matchingPeriods = remember(query, snapshot.payPeriods) {
        if (query.isBlank()) snapshot.payPeriods.take(3)
        else snapshot.payPeriods.filter {
            it.paydayIso.contains(query, true) || it.status.name.contains(query, true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OverlayTopBar("SEARCH EVERYTHING", "Global Search", onBack)
            CleanTextField(
                value = query,
                onValueChange = { query = it },
                label = "SEARCH SHIFTS, TRANSACTIONS, PAYCHEQUES",
                placeholder = "Type employer, category, date, or method..."
            )
        }

        item { OverlineLabel("PAYCHEQUES (${matchingPeriods.size})") }
        items(matchingPeriods, key = { "sp_${it.id}" }) { p ->
            CleanCard(padding = 14.dp, onClick = { viewModel.pushOverlay(com.clearpay.app.ui.AppOverlayRoute.PaychequeReview(p.id)) }) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Payday ${p.paydayIso}", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text("${p.startDateIso} – ${p.endDateIso} · ${p.status.name}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                    Text(
                        formatMoney(p.actualPaidAmount ?: p.estimatedNet, settings.currency, hidden),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.positive
                    )
                }
            }
        }

        item { OverlineLabel("SHIFTS (${matchingShifts.size})") }
        items(matchingShifts, key = { "ss_${it.id}" }) { s ->
            ShiftCardRow(s, settings, hidden, onEdit = {}, onToggleCancel = { viewModel.toggleShiftCancelled(s) }, onDelete = { viewModel.deleteShift(s) })
        }

        item { OverlineLabel("TRANSACTIONS & EXPENSES (${matchingTxs.size})") }
        items(matchingTxs, key = { "st_${it.id}" }) { tx ->
            TransactionRowCard(tx, settings.currency, hidden, onEdit = {}, onDelete = { viewModel.deleteTransaction(tx) })
        }
    }
}
