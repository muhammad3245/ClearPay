package com.clearpay.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.clearpay.app.data.db.PayPeriodStatus
import com.clearpay.app.data.db.ShiftStatus
import com.clearpay.app.data.db.TransactionStatus
import com.clearpay.app.data.db.TransactionType
import com.clearpay.app.data.prefs.DashboardWidgetId
import com.clearpay.app.data.repo.AppSnapshot
import com.clearpay.app.ui.AppOverlayRoute
import com.clearpay.app.ui.ClearPayViewModel
import com.clearpay.app.ui.MainTab
import com.clearpay.app.ui.components.AnimatedCircularRing
import com.clearpay.app.ui.components.AnimatedCurrencyText
import com.clearpay.app.ui.components.AnimatedProgressBar
import com.clearpay.app.ui.components.BarChart
import com.clearpay.app.ui.components.CategoryDonutChart
import com.clearpay.app.ui.components.ChartPoint
import com.clearpay.app.ui.components.ChartRange
import com.clearpay.app.ui.components.ChartRangeSelector
import com.clearpay.app.ui.components.CleanCard
import com.clearpay.app.ui.components.CleanGhostButton
import com.clearpay.app.ui.components.CleanPrimaryButton
import com.clearpay.app.ui.components.CleanTextField
import com.clearpay.app.ui.components.DualLineAreaChart
import com.clearpay.app.ui.components.ExpandableSection
import com.clearpay.app.ui.components.LiquidGlassSurface
import com.clearpay.app.ui.components.OverlineLabel
import com.clearpay.app.ui.components.StaggeredEntrance
import com.clearpay.app.ui.components.StatusPill
import com.clearpay.app.ui.components.formatMoney
import com.clearpay.app.ui.icons.LucideIcons
import com.clearpay.app.ui.theme.LocalClearPayColors
import com.clearpay.app.ui.theme.LocalIosFeelEnabled
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.max

@Composable
fun HomeDashboardScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel,
    onOpenQuickShift: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val settings = snapshot.settings
    val summary = snapshot.summary
    val hidden = settings.hideBalances
    val dateFmt = DateTimeFormatter.ofPattern("MMM d")
    var selectedChartRange by remember { mutableStateOf(ChartRange.D30) }
    var selectedChartTab by remember { mutableIntStateOf(0) } // 0=Income/Exp, 1=Savings, 2=Categories, 3=Hours
    var showBalanceSync by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Apple Large Title Bar + Floating Glass Toolbar
        item {
            val subtitleText = when (settings.dashboardSubtitleStyle) {
                "EMPLOYER_WAGE" -> "${settings.employerName} · ${formatMoney(settings.hourlyWage, settings.currency, hidden)}/hr"
                "EMPLOYER_AGE" -> "${settings.employerName} · ${if (settings.countryRegion == "Canada") settings.provinceCode else settings.countryRegion} · Age ${settings.age}"
                "CUSTOM" -> settings.customSubtitleTag.ifBlank { settings.employerName }
                else -> "${settings.employerName} · ${if (settings.countryRegion == "Canada") settings.provinceCode else settings.countryRegion}"
            }
            val isBetaBuild = com.clearpay.app.BuildConfig.APPLICATION_ID.endsWith(".beta")
            Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isBetaBuild) {
                        StatusPill("BETA", colors.accent, colors.accentSoft)
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ClearPay",
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconActionCircle(
                            icon = if (hidden) LucideIcons.EyeOff else LucideIcons.Eye,
                            onClick = { viewModel.updateSettings { it.copy(hideBalances = !it.hideBalances) } }
                        )
                        IconActionCircle(
                            icon = LucideIcons.Search,
                            onClick = { viewModel.pushOverlay(AppOverlayRoute.GlobalSearch) }
                        )
                        IconActionCircle(
                            icon = LucideIcons.Bell,
                            onClick = { viewModel.pushOverlay(AppOverlayRoute.WeeklyReport) }
                        )
                        IconActionCircle(
                            icon = LucideIcons.Settings,
                            onClick = { viewModel.pushOverlay(AppOverlayRoute.Settings) }
                        )
                    }
                }
            }
        }

        // Demo indicator banner
        if (settings.demoDataActive) {
            item {
                val isBetaBuild = com.clearpay.app.BuildConfig.APPLICATION_ID.endsWith(".beta")
                CleanCard(subtle = true, padding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                if (isBetaBuild) "Apple Design Beta · Sandbox Data" else "Sample demo data active",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                if (isBetaBuild) "Isolated test environment. Your normal ClearPay data is untouched."
                                else "Explore charts & workflows or clear anytime in Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        CleanGhostButton(if (isBetaBuild) "Reset" else "Clear Demo", onClick = { viewModel.deleteDemoData() })
                    }
                }
            }
        }

        // Payday Confirmation Banner (on or past payday)
        summary.awaitingPaymentPeriod?.let { awaiting ->
            item {
                StaggeredEntrance(0) {
                    CleanCard(padding = 18.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            StatusPill("AWAITING PAYMENT", colors.warning, colors.warningSoft)
                            Text("Payday ${LocalDate.parse(awaiting.paydayIso).format(dateFmt)}", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Have you received your paycheque?", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Estimated take-home: ${formatMoney(awaiting.estimatedNet, settings.currency, hidden)} (${String.format("%.2f", awaiting.estimatedHours)}h).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CleanPrimaryButton(
                                text = "Yes, I've been paid",
                                onClick = { viewModel.pushOverlay(AppOverlayRoute.PaydayConfirm(awaiting.id)) },
                                modifier = Modifier.weight(1f)
                            )
                            CleanGhostButton(
                                text = "Not yet",
                                onClick = { viewModel.markPaydayNotYet(awaiting.id) }
                            )
                        }
                    }
                }
            }
        }

        // Pre-Payday Review Banner (1 day before payday)
        summary.reviewReadyPeriod?.let { reviewPeriod ->
            item {
                StaggeredEntrance(0) {
                    CleanCard(subtle = true, padding = 18.dp) {
                        StatusPill("PAYDAY TOMORROW", colors.accent, colors.accentSoft)
                        Spacer(Modifier.height(10.dp))
                        Text("Let's review your earnings", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Verify your shifts and deductions before ${LocalDate.parse(reviewPeriod.paydayIso).format(dateFmt)}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(Modifier.height(12.dp))
                        CleanPrimaryButton(
                            text = "Review Shifts & Paycheque",
                            onClick = { viewModel.pushOverlay(AppOverlayRoute.PaychequeReview(reviewPeriod.id)) }
                        )
                    }
                }
            }
        }

        // Live Clock-In / Clock-Out Shift Timer
        item(key = "live_shift_timer") {
            StaggeredEntrance(0) {
                LiveShiftTimerCard(snapshot = snapshot, viewModel = viewModel)
            }
        }

        // Ordered & user-customizable dashboard widgets
        val activeWidgets = settings.widgetOrder.filter { it !in settings.hiddenWidgets }
        activeWidgets.forEachIndexed { idx, widgetId ->
            when (widgetId) {
                DashboardWidgetId.BALANCE_SUMMARY -> item(key = widgetId.name) {
                    StaggeredEntrance(idx) {
                        val iosFeel = LocalIosFeelEnabled.current
                        val isCupertino = colors.themeId == com.clearpay.app.ui.theme.AppThemeId.CUPERTINO
                        val ratio = if (summary.availableBalance > 0.0) {
                            (summary.totalSavings / summary.availableBalance).toFloat().coerceIn(0f, 1f)
                        } else 0f

                        if (iosFeel) {
                            val cardGrad = if (isCupertino) {
                                Brush.linearGradient(
                                    listOf(Color(0xFF0E1B42), Color(0xFF1D2961), Color(0xFF392166))
                                )
                            } else {
                                Brush.linearGradient(
                                    listOf(colors.buttonPrimaryBg, colors.accent.copy(alpha = 0.90f))
                                )
                            }
                            val cardFg = if (isCupertino) Color.White else colors.buttonPrimaryText
                            val cardSubFg = if (isCupertino) Color(0xFFC7D2FE) else colors.buttonPrimaryText.copy(alpha = 0.78f)
                            val goalHighlight = if (isCupertino) Color(0xFF4ADE80) else cardFg
                            val viewGoalTint = if (isCupertino) Color(0xFF93C5FD) else cardSubFg
                            val barFill = if (isCupertino) Color(0xFF4ADE80) else cardFg
                            val barTrack = if (isCupertino) Color.White.copy(alpha = 0.18f) else cardFg.copy(alpha = 0.22f)
                            val walletShape = RoundedCornerShape(26.dp)

                            // Layered Apple Wallet Stack (back card lip + metallic frosted front card)
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .height(22.dp)
                                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                                        .background(
                                            if (isCupertino) Color(0xFF312E81).copy(alpha = 0.55f)
                                            else colors.accent.copy(alpha = 0.35f)
                                        )
                                        .border(
                                            width = 0.75.dp,
                                            color = Color.White.copy(alpha = 0.28f),
                                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                                        )
                                )

                                Box(
                                    modifier = Modifier
                                        .padding(top = 8.dp)
                                        .fillMaxWidth()
                                        .shadow(
                                            elevation = if (colors.isDark) 20.dp else 14.dp,
                                            shape = walletShape,
                                            ambientColor = Color(0xFF1E1B4B).copy(alpha = 0.45f),
                                            spotColor = Color(0xFF1E1B4B).copy(alpha = 0.45f)
                                        )
                                        .clip(walletShape)
                                        .background(cardGrad)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.White.copy(alpha = 0.14f), Color.Transparent)
                                            )
                                        )
                                        .border(
                                            width = 0.9.dp,
                                            brush = Brush.verticalGradient(
                                                listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.08f))
                                            ),
                                            shape = walletShape
                                        )
                                        .padding(22.dp)
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "CLEARPAY WALLET · ${settings.currency}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cardSubFg
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(100.dp))
                                                    .background(Color.White.copy(alpha = 0.16f))
                                                    .border(0.7.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(100.dp))
                                                    .clickable { showBalanceSync = true }
                                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                                            ) {
                                                Text(
                                                    text = "Sync Balance",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = cardFg
                                                )
                                            }
                                        }

                                        Spacer(Modifier.height(10.dp))
                                        AnimatedCurrencyText(
                                            amount = summary.availableBalance,
                                            currency = settings.currency,
                                            hidden = hidden,
                                            color = cardFg,
                                            style = MaterialTheme.typography.displayLarge
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Unified bank & wallet balance",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cardSubFg
                                        )

                                        if (summary.totalSavings > summary.availableBalance + 0.01) {
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = "Goals exceed balance by ${formatMoney(summary.totalSavings - summary.availableBalance, settings.currency, hidden)} · Tap Sync",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFFDE047),
                                                modifier = Modifier.clickable { showBalanceSync = true }
                                            )
                                        }

                                        Spacer(Modifier.height(16.dp))
                                        AnimatedProgressBar(
                                            progress = ratio,
                                            height = 6.dp,
                                            fillColor = barFill,
                                            trackColor = barTrack
                                        )
                                        Spacer(Modifier.height(14.dp))

                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Column {
                                                Text("SAFE TO SPEND", style = MaterialTheme.typography.labelSmall, color = cardSubFg)
                                                Spacer(Modifier.height(3.dp))
                                                AnimatedCurrencyText(
                                                    amount = summary.netWorth,
                                                    currency = settings.currency,
                                                    hidden = hidden,
                                                    style = MaterialTheme.typography.titleLarge,
                                                    color = cardFg
                                                )
                                                Text(
                                                    text = if (summary.netWorth > 0.0) {
                                                        "${formatMoney(summary.safeToSpendPerDay, settings.currency, hidden)}/day · ${max(1L, summary.daysUntilPayday)}d left"
                                                    } else {
                                                        "Unallocated cash"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cardSubFg
                                                )
                                            }
                                            Column(
                                                horizontalAlignment = Alignment.End,
                                                modifier = Modifier.clickable { viewModel.selectTab(MainTab.GOALS) }
                                            ) {
                                                Text("IN GOALS", style = MaterialTheme.typography.labelSmall, color = cardSubFg)
                                                Spacer(Modifier.height(3.dp))
                                                AnimatedCurrencyText(
                                                    amount = summary.totalSavings,
                                                    currency = settings.currency,
                                                    hidden = hidden,
                                                    style = MaterialTheme.typography.titleLarge,
                                                    color = goalHighlight
                                                )
                                                Text(
                                                    text = "View Goals ›",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = viewGoalTint
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Classic Flat Precision Balance Card (preserves chosen theme)
                            CleanCard(padding = 22.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OverlineLabel("AVAILABLE BALANCE · ${settings.currency}")
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.bgSubtle)
                                            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                            .clickable { showBalanceSync = true }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = "Sync Balance",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.accent
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                AnimatedCurrencyText(
                                    amount = summary.availableBalance,
                                    currency = settings.currency,
                                    hidden = hidden,
                                    color = colors.textPrimary,
                                    style = MaterialTheme.typography.displayLarge
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Unified bank & wallet balance",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                                if (summary.totalSavings > summary.availableBalance + 0.01) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Goals exceed balance by ${formatMoney(summary.totalSavings - summary.availableBalance, settings.currency, hidden)} · Tap Sync",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.warning,
                                        modifier = Modifier.clickable { showBalanceSync = true }
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                AnimatedProgressBar(
                                    progress = ratio,
                                    height = 6.dp,
                                    fillColor = colors.positive,
                                    trackColor = colors.progressTrack
                                )
                                Spacer(Modifier.height(14.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        OverlineLabel("SAFE TO SPEND")
                                        Spacer(Modifier.height(3.dp))
                                        AnimatedCurrencyText(
                                            amount = summary.netWorth,
                                            currency = settings.currency,
                                            hidden = hidden,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = if (summary.netWorth > 0.0) {
                                                "${formatMoney(summary.safeToSpendPerDay, settings.currency, hidden)}/day · ${max(1L, summary.daysUntilPayday)}d left"
                                            } else "Unallocated cash",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        modifier = Modifier.clickable { viewModel.selectTab(MainTab.GOALS) }
                                    ) {
                                        OverlineLabel("IN GOALS")
                                        Spacer(Modifier.height(3.dp))
                                        AnimatedCurrencyText(
                                            amount = summary.totalSavings,
                                            currency = settings.currency,
                                            hidden = hidden,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = colors.positive
                                        )
                                        Text(
                                            text = "View Goals ›",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                DashboardWidgetId.NEXT_PAYCHEQUE -> item(key = widgetId.name) {
                    StaggeredEntrance(idx) {
                        val period = summary.currentPayPeriod
                        CleanCard(subtle = true, padding = 20.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OverlineLabel("NEXT PAYCHEQUE")
                                val countdown = when {
                                    summary.daysUntilPayday > 1 -> "In ${summary.daysUntilPayday} days"
                                    summary.daysUntilPayday == 1L -> "Tomorrow"
                                    summary.daysUntilPayday == 0L -> "Today"
                                    else -> "${-summary.daysUntilPayday}d past"
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Edit payday",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accent,
                                        modifier = Modifier.clickable { viewModel.pushOverlay(AppOverlayRoute.EmploymentSettings) }
                                    )
                                    StatusPill(countdown, colors.accent, colors.accentSoft)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            val periodLabel = period?.let { p ->
                                val ps = runCatching { LocalDate.parse(p.startDateIso).format(dateFmt) }.getOrNull()
                                val pe = runCatching { LocalDate.parse(p.endDateIso).format(dateFmt) }.getOrNull()
                                if (ps != null && pe != null) " · Period $ps–$pe" else ""
                            }.orEmpty()
                            Text(
                                text = "Expected ${summary.nextPayday?.format(dateFmt) ?: "Soon"}$periodLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            AnimatedCurrencyText(
                                amount = summary.expectedNetPay,
                                currency = settings.currency,
                                hidden = hidden,
                                style = MaterialTheme.typography.displayMedium
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Based on ${String.format("%.2f", summary.currentPeriodHours)} hours worked · $${String.format("%.2f", settings.hourlyWage)}/hr · Estimated payroll deductions",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            if (period != null) {
                                Spacer(Modifier.height(8.dp))
                                val estLabel = when (settings.deductionMode) {
                                    com.clearpay.app.domain.payroll.DeductionMode.ESTIMATED_CRA -> "CRA ${period.snapshotTaxYear} estimate"
                                    com.clearpay.app.domain.payroll.DeductionMode.CUSTOM_BREAKDOWN -> "Custom tax estimate"
                                    com.clearpay.app.domain.payroll.DeductionMode.MANUAL_PERCENTAGE -> "${String.format("%.1f", settings.manualDeductionPercent)}% deduction"
                                    com.clearpay.app.domain.payroll.DeductionMode.MANUAL_FIXED_PER_PERIOD -> "Fixed deduction"
                                }
                                ExpandableSection("Estimated tax & deduction breakdown", estLabel) {
                                    TaxBreakdownTable(period, settings.currency, hidden)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CleanGhostButton(
                                        text = if (period.status == PayPeriodStatus.REVIEWED) "Reviewed" else "Review Shifts",
                                        onClick = { viewModel.pushOverlay(AppOverlayRoute.PaychequeReview(period.id)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    CleanPrimaryButton(
                                        text = "Add Shift",
                                        onClick = onOpenQuickShift,
                                        icon = LucideIcons.Plus,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                DashboardWidgetId.UPCOMING_PROJECTION -> item(key = widgetId.name) {
                    StaggeredEntrance(idx) {
                        UpcomingShiftsProjectionCard(
                            summary = summary,
                            currency = settings.currency,
                            hidden = hidden,
                            onClick = { viewModel.selectTab(MainTab.SHIFTS) }
                        )
                    }
                }

                DashboardWidgetId.WEEKLY_HOURS -> item(key = widgetId.name) {
                    StaggeredEntrance(idx) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CleanCard(modifier = Modifier.weight(1f), padding = 16.dp, onClick = { viewModel.selectTab(MainTab.SHIFTS) }) {
                                OverlineLabel("HOURS THIS WEEK")
                                Spacer(Modifier.height(6.dp))
                                Text("${String.format("%.1f", summary.hoursThisWeek)}h", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                                Spacer(Modifier.height(2.dp))
                                val wkLabel = if (summary.weekStartIso.isNotBlank() && summary.weekEndIso.isNotBlank()) {
                                    val s = runCatching { LocalDate.parse(summary.weekStartIso).format(dateFmt) }.getOrNull()
                                    val e = runCatching { LocalDate.parse(summary.weekEndIso).format(dateFmt) }.getOrNull()
                                    if (s != null && e != null) "$s–$e · ${String.format("%.1f", summary.currentPeriodHours)}h period" else "${String.format("%.1f", summary.currentPeriodHours)}h in pay period"
                                } else "${String.format("%.1f", summary.currentPeriodHours)}h in pay period"
                                Text(wkLabel, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                            CleanCard(modifier = Modifier.weight(1f), padding = 16.dp, onClick = { viewModel.selectTab(MainTab.ACTIVITY) }) {
                                OverlineLabel("THIS MONTH")
                                Spacer(Modifier.height(6.dp))
                                Text("+${formatMoney(summary.monthlyIncome, settings.currency, hidden)}", style = MaterialTheme.typography.titleLarge, color = colors.positive)
                                Spacer(Modifier.height(2.dp))
                                Text("-${formatMoney(summary.monthlyExpenses, settings.currency, hidden)} spent", style = MaterialTheme.typography.bodySmall, color = colors.negative)
                            }
                        }
                    }
                }

                DashboardWidgetId.CHARTS -> item(key = widgetId.name) {
                    StaggeredEntrance(idx) {
                        CleanCard(padding = 20.dp) {
                            OverlineLabel("ANALYTICS")
                            Spacer(Modifier.height(4.dp))
                            Text("Financial Trends", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                            Spacer(Modifier.height(12.dp))
                            ChartRangeSelector(selected = selectedChartRange, onSelect = { selectedChartRange = it })
                            Spacer(Modifier.height(12.dp))

                            // iOS Segmented Chart Type Track
                            val chartTabs = listOf("Income", "Savings", "Categories", "Hours")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.bgSubtle)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                chartTabs.forEachIndexed { tIdx, label ->
                                    val active = tIdx == selectedChartTab
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (active) colors.card else Color.Transparent)
                                            .clickable { selectedChartTab = tIdx }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (active) colors.textPrimary else colors.textSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))

                            when (selectedChartTab) {
                                0 -> DualLineAreaChart(
                                    points = buildIncomeExpensePoints(snapshot, selectedChartRange),
                                    primaryLabel = "Income",
                                    secondaryLabel = "Expenses",
                                    primaryColor = colors.chartIncome,
                                    secondaryColor = colors.chartExpense
                                )
                                1 -> DualLineAreaChart(
                                    points = buildSavingsPoints(snapshot, selectedChartRange),
                                    primaryLabel = "Cumulative Savings",
                                    primaryColor = colors.chartSavings
                                )
                                2 -> CategoryDonutChart(slices = buildCategorySlices(snapshot, selectedChartRange))
                                3 -> BarChart(bars = buildWeeklyHoursBars(snapshot))
                            }
                        }
                    }
                }

                DashboardWidgetId.SAVINGS_GOALS -> item(key = widgetId.name) {
                    StaggeredEntrance(idx) {
                        val primaryGoal = snapshot.goals.firstOrNull()
                        CleanCard(padding = 20.dp, onClick = { viewModel.selectTab(MainTab.GOALS) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    OverlineLabel("SAVINGS GOAL")
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        primaryGoal?.name ?: "Create your first goal",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = colors.textPrimary
                                    )
                                    if (primaryGoal != null) {
                                        val remaining = max(0.0, primaryGoal.targetAmount - primaryGoal.currentAmount)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "${formatMoney(primaryGoal.currentAmount, settings.currency, hidden)} of ${formatMoney(primaryGoal.targetAmount, settings.currency, hidden)} · ${formatMoney(remaining, settings.currency, hidden)} left",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                                if (primaryGoal != null && primaryGoal.targetAmount > 0) {
                                    val pct = (primaryGoal.currentAmount / primaryGoal.targetAmount).toFloat().coerceIn(0f, 1f)
                                    AnimatedCircularRing(
                                        progress = pct,
                                        centerText = "${(pct * 100).toInt()}%"
                                    )
                                }
                            }
                            if (primaryGoal != null && primaryGoal.targetAmount > 0) {
                                Spacer(Modifier.height(14.dp))
                                AnimatedProgressBar(
                                    progress = (primaryGoal.currentAmount / primaryGoal.targetAmount).toFloat(),
                                    fillColor = colors.positive
                                )
                            }
                        }
                    }
                }

                DashboardWidgetId.BUDGET_SNAPSHOT -> item(key = widgetId.name) {
                    StaggeredEntrance(idx) {
                        val totalLimit = snapshot.budgets.sumOf { it.monthlyLimit }.coerceAtLeast(1.0)
                        val spentFrac = (summary.monthlyExpenses / totalLimit).toFloat().coerceIn(0f, 1f)
                        CleanCard(padding = 20.dp, onClick = { viewModel.selectTab(MainTab.BUDGETS) }) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                OverlineLabel("MONTHLY BUDGETS")
                                Text(
                                    "${formatMoney(summary.monthlyExpenses, settings.currency, hidden)} / ${formatMoney(totalLimit, settings.currency, hidden)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            AnimatedProgressBar(
                                progress = spentFrac,
                                fillColor = if (spentFrac > 0.9f) colors.negative else colors.accent
                            )
                        }
                    }
                }

                DashboardWidgetId.SMART_INSIGHTS -> item(key = widgetId.name) {
                    StaggeredEntrance(idx) {
                        CleanCard(subtle = true, padding = 20.dp) {
                            OverlineLabel("SMART INSIGHTS")
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                InsightMetric("Avg Weekly Pay", formatMoney(summary.avgWeeklyEarnings, settings.currency, hidden))
                                InsightMetric("Avg Hours/Wk", "${String.format("%.1f", summary.avgWeeklyHours)}h")
                                InsightMetric("Savings Rate", "${summary.monthlySavingsRatePct.toInt()}%")
                            }
                        }
                    }
                }

                DashboardWidgetId.TAX_SUMMARY -> item(key = widgetId.name) {
                    StaggeredEntrance(idx) {
                        val ytd = summary.ytdTaxSummary
                        CleanCard(padding = 20.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OverlineLabel("YTD T4 & TAX REFUND (${ytd.taxYear})")
                                StatusPill(
                                    label = if (ytd.estimatedTaxRefund > 0) "Est. Refund" else "Tax-Free BPA",
                                    fg = colors.positive,
                                    bg = colors.positiveSoft
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column {
                                    Text("Est. Tax Refund", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                    AnimatedCurrencyText(
                                        amount = ytd.estimatedTaxRefund,
                                        currency = settings.currency,
                                        hidden = hidden,
                                        style = MaterialTheme.typography.headlineLarge,
                                        color = colors.positive
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("YTD Gross", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                    Text(
                                        formatMoney(ytd.ytdGross, settings.currency, hidden),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            ExpandableSection("T4 breakdown & BPA room") {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BreakdownRow("Federal tax withheld", formatMoney(ytd.ytdFederalTaxPaid, settings.currency, hidden))
                                    BreakdownRow("${settings.provinceCode} tax withheld", formatMoney(ytd.ytdProvincialTaxPaid, settings.currency, hidden))
                                    BreakdownRow("EI premiums paid", formatMoney(ytd.ytdEiPaid, settings.currency, hidden))
                                    BreakdownRow("Fed tax-free BPA left", formatMoney(ytd.federalBpaRemaining, settings.currency, hidden), colors.positive)
                                    BreakdownRow("${settings.provinceCode} tax-free BPA left", formatMoney(ytd.provincialBpaRemaining, settings.currency, hidden), colors.positive)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(108.dp)) }
    }

    if (showBalanceSync) {
        BalanceSyncDialog(
            snapshot = snapshot,
            onDismiss = { showBalanceSync = false },
            onSave = { newRealBalance ->
                viewModel.syncRealBankBalance(newRealBalance)
                showBalanceSync = false
            }
        )
    }
}

@Composable
private fun BalanceSyncDialog(
    snapshot: AppSnapshot,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    val colors = LocalClearPayColors.current
    val settings = snapshot.settings
    val summary = snapshot.summary
    var balanceText by remember(summary.availableBalance) {
        mutableStateOf(String.format("%.2f", summary.availableBalance))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.dialogBg,
        title = {
            Column {
                OverlineLabel("BALANCE RECONCILIATION")
                Text("Sync Bank Balance", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CleanCard(subtle = true, padding = 12.dp) {
                    OverlineLabel("HOW BALANCE IS COMPUTED")
                    Spacer(Modifier.height(6.dp))
                    BreakdownRow("Starting balance", formatMoney(settings.startingAvailableBalance, settings.currency))
                    BreakdownRow("+ Completed income", "+${formatMoney(summary.totalCompletedIncome, settings.currency)}", colors.positive)
                    BreakdownRow("- Net expenses", "-${formatMoney(summary.totalCompletedNetExpenses, settings.currency)}", colors.negative)
                    HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 4.dp))
                    BreakdownRow("Current balance", formatMoney(summary.availableBalance, settings.currency))
                }
                CleanTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = "ACTUAL BANK / WALLET BALANCE (${settings.currency})",
                    prefix = "$",
                    keyboardType = KeyboardType.Decimal
                )
                if (summary.totalSavings > summary.availableBalance + 0.01) {
                    CleanGhostButton(
                        text = "Match Earmarked (${formatMoney(summary.totalSavings, settings.currency)})",
                        onClick = { balanceText = String.format("%.2f", summary.totalSavings) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            CleanPrimaryButton("Save Balance", onClick = {
                val parsed = balanceText.toDoubleOrNull()
                if (parsed != null && parsed >= 0.0) onSave(parsed)
            })
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        }
    )
}

@Composable
fun UpcomingShiftsProjectionCard(
    summary: com.clearpay.app.data.repo.FinancialSummary,
    currency: String,
    hidden: Boolean,
    onClick: (() -> Unit)? = null
) {
    val colors = LocalClearPayColors.current
    CleanCard(padding = 20.dp, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OverlineLabel("AFTER ALL UPCOMING SHIFTS")
            StatusPill(
                "${summary.upcomingShiftsCount} scheduled",
                colors.chartHours,
                colors.chartHours.copy(alpha = if (colors.isDark) 0.18f else 0.12f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (summary.upcomingShiftsCount > 0) "Estimated take-home from upcoming shifts"
            else "No upcoming shifts scheduled yet",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        Spacer(Modifier.height(4.dp))
        AnimatedCurrencyText(
            amount = summary.upcomingShiftsEstimatedNet,
            currency = currency,
            hidden = hidden,
            style = MaterialTheme.typography.displayMedium,
            color = colors.positive
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${String.format("%.2f", summary.upcomingShiftsHours)}h upcoming · Est. gross ${formatMoney(summary.upcomingShiftsGross, currency, hidden)}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(10.dp))
        BreakdownRow(
            "All unpaid + upcoming (${String.format("%.2f", summary.allOpenAndUpcomingHours)}h)",
            "+${formatMoney(summary.allOpenAndUpcomingEstimatedNet, currency, hidden)}",
            colors.positive
        )
        Spacer(Modifier.height(4.dp))
        BreakdownRow(
            "Projected balance after all shifts",
            formatMoney(summary.projectedBalanceAfterUpcoming, currency, hidden),
            colors.textPrimary
        )
    }
}

@Composable
internal fun LiveShiftTimerCard(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel
) {
    val colors = LocalClearPayColors.current
    val settings = snapshot.settings
    val startMillis = settings.activeShiftStartMillis

    if (startMillis == null) {
        CleanCard(subtle = true, padding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    OverlineLabel("LIVE SHIFT TIMER")
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Tap Clock In when your shift starts",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Spacer(Modifier.width(10.dp))
                CleanPrimaryButton(
                    text = "Clock In",
                    onClick = { viewModel.clockInNow() }
                )
            }
        }
        return
    }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startMillis) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val totalSec = ((nowMillis - startMillis).coerceAtLeast(0L) / 1000L)
    val netSec = (totalSec - settings.activeShiftBreakMinutes * 60L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    val paidHours = netSec / 3600.0
    val estGross = paidHours * settings.hourlyWage

    CleanCard(padding = 18.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill("SHIFT IN PROGRESS", colors.positive, colors.positiveSoft)
            Text(
                text = String.format("%02d:%02d:%02d", hrs, mins, secs),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Break: ${settings.activeShiftBreakMinutes}m · Paid: ${String.format("%.2f", paidHours)}h",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Text(
                text = "Est. gross ${formatMoney(estGross, settings.currency, settings.hideBalances)}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.positive
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CleanGhostButton(
                text = "+15m Break",
                onClick = { viewModel.addActiveBreakMinutes(15) }
            )
            CleanPrimaryButton(
                text = "Clock Out & Save",
                onClick = { viewModel.clockOutAndSaveShift() },
                modifier = Modifier.weight(1f)
            )
            CleanGhostButton(
                text = "Discard",
                onClick = { viewModel.discardActiveShift() }
            )
        }
    }
}

@Composable
fun TaxBreakdownTable(
    period: com.clearpay.app.data.db.PayPeriodEntity,
    currency: String,
    hidden: Boolean
) {
    val colors = LocalClearPayColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BreakdownRow("Gross earnings (${String.format("%.2f", period.estimatedHours)}h)", formatMoney(period.estimatedGross, currency, hidden))
        BreakdownRow(
            if (period.estimatedProvincialTax == 0.0 && period.estimatedFederalTax > 0.0) "Income tax (est.)" else "Federal tax (est.)",
            "-${formatMoney(period.estimatedFederalTax, currency, hidden)}",
            colors.textSecondary
        )
        if (period.estimatedProvincialTax > 0.0 || period.snapshotAge < 18) {
            BreakdownRow("${period.snapshotProvinceCode} provincial tax (est.)", "-${formatMoney(period.estimatedProvincialTax, currency, hidden)}", colors.textSecondary)
        }
        BreakdownRow(
            if (period.snapshotAge < 18) "CPP / Pension (exempt under 18)" else "CPP / Pension",
            if (period.snapshotAge < 18 && period.estimatedCpp == 0.0) "$0.00" else "-${formatMoney(period.estimatedCpp, currency, hidden)}",
            colors.textSecondary
        )
        BreakdownRow("EI / Insurance", "-${formatMoney(period.estimatedEi, currency, hidden)}", colors.textSecondary)
        HorizontalDivider(color = colors.border)
        BreakdownRow("Estimated net pay", formatMoney(period.estimatedNet, currency, hidden), colors.positive)
    }
}

@Composable
fun BreakdownRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = LocalClearPayColors.current.textPrimary
) {
    val colors = LocalClearPayColors.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Text(value, style = MaterialTheme.typography.labelLarge, color = valueColor)
    }
}

@Composable
private fun InsightMetric(label: String, value: String) {
    val colors = LocalClearPayColors.current
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
    }
}

@Composable
private fun IconActionCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val colors = LocalClearPayColors.current
    LiquidGlassSurface(
        modifier = Modifier
            .size(44.dp)
            .clickable { onClick() },
        shape = CircleShape
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(19.dp))
        }
    }
}

private fun filterCutoff(range: ChartRange): LocalDate? =
    range.days?.let { LocalDate.now().minusDays(it.toLong()) }

private fun buildIncomeExpensePoints(snapshot: AppSnapshot, range: ChartRange): List<ChartPoint> {
    val cutoff = filterCutoff(range)
    val fmt = DateTimeFormatter.ofPattern("MMM d")
    val grouped = snapshot.transactions
        .filter { tx ->
            tx.status == TransactionStatus.COMPLETED &&
                (tx.type == TransactionType.INCOME || tx.type == TransactionType.EXPENSE) &&
                runCatching { LocalDate.parse(tx.dateIso) }.getOrNull()?.let { d ->
                    cutoff == null || !d.isBefore(cutoff)
                } == true
        }
        .groupBy { it.dateIso }
        .toSortedMap()

    return grouped.map { (dateIso, list) ->
        val inc = list.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val exp = list.filter { it.type == TransactionType.EXPENSE }.sumOf { max(0.0, it.amount - it.reimbursedAmount) }
        ChartPoint(
            label = runCatching { LocalDate.parse(dateIso).format(fmt) }.getOrDefault(dateIso),
            primaryValue = inc,
            secondaryValue = exp
        )
    }
}

private fun buildSavingsPoints(snapshot: AppSnapshot, range: ChartRange): List<ChartPoint> {
    val cutoff = filterCutoff(range)
    val fmt = DateTimeFormatter.ofPattern("MMM d")
    val ordered = snapshot.contributions
        .sortedBy { it.dateIso }
    var running = 0.0
    val out = mutableListOf<ChartPoint>()
    for (c in ordered) {
        running = max(0.0, running + c.amount)
        val d = runCatching { LocalDate.parse(c.dateIso) }.getOrNull()
        if (cutoff == null || (d != null && !d.isBefore(cutoff))) {
            out.add(ChartPoint(label = d?.format(fmt) ?: c.dateIso, primaryValue = running))
        }
    }
    if (out.isEmpty() && snapshot.summary.totalSavings > 0) {
        out.add(ChartPoint("Today", snapshot.summary.totalSavings))
    }
    return out
}

private fun buildCategorySlices(snapshot: AppSnapshot, range: ChartRange): List<Pair<String, Double>> {
    val cutoff = filterCutoff(range)
    return snapshot.transactions
        .filter { tx ->
            tx.status == TransactionStatus.COMPLETED &&
                tx.type == TransactionType.EXPENSE &&
                runCatching { LocalDate.parse(tx.dateIso) }.getOrNull()?.let { d ->
                    cutoff == null || !d.isBefore(cutoff)
                } == true
        }
        .groupBy { it.category }
        .map { (cat, list) -> cat to list.sumOf { max(0.0, it.amount - it.reimbursedAmount) } }
        .sortedByDescending { it.second }
}

private fun buildWeeklyHoursBars(snapshot: AppSnapshot): List<Pair<String, Double>> {
    val today = LocalDate.now()
    val firstDow = DayOfWeek.of(snapshot.settings.firstDayOfWeek.coerceIn(1, 7))
    val thisWeekStart = today.with(TemporalAdjusters.previousOrSame(firstDow))
    val fmt = DateTimeFormatter.ofPattern("M/d")
    return (3 downTo 0).map { weeksBack ->
        val start = thisWeekStart.minusWeeks(weeksBack.toLong())
        val end = start.plusDays(6)
        val hours = snapshot.shifts
            .filter {
                it.status != ShiftStatus.CANCELLED &&
                    runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.let { d ->
                        !d.isBefore(start) && !d.isAfter(end)
                    } == true
            }
            .sumOf { it.totalHours }
        start.format(fmt) to hours
    }
}
