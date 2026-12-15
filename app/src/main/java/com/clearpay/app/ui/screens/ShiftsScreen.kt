package com.clearpay.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clearpay.app.data.db.ShiftEntity
import com.clearpay.app.data.db.ShiftStatus
import com.clearpay.app.data.prefs.UserSettings
import com.clearpay.app.data.repo.AppSnapshot
import com.clearpay.app.domain.payroll.AlbertaHolidayRules
import com.clearpay.app.domain.payroll.CanadianPayrollEngine
import com.clearpay.app.domain.payroll.ShiftHoursInput
import com.clearpay.app.domain.schedule.ParsedScheduleShift
import com.clearpay.app.domain.schedule.ScheduleOcrParser
import com.clearpay.app.domain.schedule.ScheduleParseResult
import com.clearpay.app.domain.statement.StatementOcrProcessor
import com.clearpay.app.ui.ClearPayViewModel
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
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.max

@Composable
fun ShiftsScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel
) {
    val colors = LocalClearPayColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = snapshot.settings
    val hidden = settings.hideBalances
    var weeklyView by remember { mutableStateOf(false) }
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var editingShift by remember { mutableStateOf<ShiftEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingSchedule by remember { mutableStateOf<ScheduleParseResult?>(null) }
    var isScanningSchedule by remember { mutableStateOf(false) }

    val scheduleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isScanningSchedule = true
                try {
                    val fragRes = StatementOcrProcessor.extractFragmentsFromUris(context, uris)
                    if (fragRes.isSuccess) {
                        val docs = fragRes.getOrThrow()
                        val allShifts = mutableListOf<ParsedScheduleShift>()
                        val names = mutableListOf<String>()
                        val warns = mutableListOf<String>()
                        for ((docName, frags) in docs) {
                            names.add(docName)
                            val parsed = ScheduleOcrParser.parseOcrFragments(docName, frags)
                            allShifts.addAll(parsed.shifts)
                            parsed.warningMessage?.let { warns.add(it) }
                        }
                        if (allShifts.isEmpty()) {
                            viewModel.showBanner(warns.firstOrNull() ?: "No shifts recognized in selected schedule.")
                        } else {
                            val title = if (names.size == 1) names.first() else "${names.size} schedule files"
                            pendingSchedule = ScheduleParseResult(title, allShifts.distinctBy { it.tempId })
                        }
                    } else {
                        viewModel.showBanner(fragRes.exceptionOrNull()?.message ?: "Could not scan schedule.")
                    }
                } finally {
                    isScanningSchedule = false
                }
            }
        }
    }

    val shiftsByDate = remember(snapshot.shifts) { snapshot.shifts.groupBy { it.dateIso } }
    val selectedDateShifts = shiftsByDate[selectedDate.toString()].orEmpty()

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
                    OverlineLabel("SHIFT TRACKER")
                    Spacer(Modifier.height(2.dp))
                    Text("Work & Hours", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                }
                CleanPrimaryButton(
                    text = "Add Shift",
                    icon = LucideIcons.Plus,
                    onClick = {
                        editingShift = null
                        showEditor = true
                    }
                )
            }
        }

        // Live Clock-In / Shift Timer
        item {
            LiveShiftTimerCard(snapshot = snapshot, viewModel = viewModel)
        }

        // On-Device Schedule Screenshot Importer (detects shifts + breaks)
        item {
            CleanCard(padding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        OverlineLabel("SCHEDULE OCR · BREAK DETECTION")
                        Spacer(Modifier.height(2.dp))
                        Text("Import Schedule Screenshot", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Upload a screenshot, PDF, ICS calendar, or schedule text file to batch-add shifts and detect breaks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    CleanGhostButton(
                        text = if (isScanningSchedule) "Scanning..." else "Upload",
                        icon = LucideIcons.Download,
                        onClick = {
                            if (!isScanningSchedule) {
                                scheduleLauncher.launch(arrayOf("image/*", "application/pdf", "text/calendar", "text/csv", "text/plain", "*/*"))
                            }
                        }
                    )
                }
                if (isScanningSchedule) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                        color = colors.accent,
                        trackColor = colors.bgSubtle
                    )
                }
            }
        }

        // Weekly & Pay Period Hours Summary
        item {
            val shortFmt = DateTimeFormatter.ofPattern("MMM d")
            val weekRangeText = if (snapshot.summary.weekStartIso.isNotBlank() && snapshot.summary.weekEndIso.isNotBlank()) {
                val ws = runCatching { LocalDate.parse(snapshot.summary.weekStartIso).format(shortFmt) }.getOrNull()
                val we = runCatching { LocalDate.parse(snapshot.summary.weekEndIso).format(shortFmt) }.getOrNull()
                if (ws != null && we != null) " ($ws–$we)" else ""
            } else ""
            val periodRangeText = snapshot.summary.currentPayPeriod?.let { p ->
                val ps = runCatching { LocalDate.parse(p.startDateIso).format(shortFmt) }.getOrNull()
                val pe = runCatching { LocalDate.parse(p.endDateIso).format(shortFmt) }.getOrNull()
                if (ps != null && pe != null) " ($ps–$pe)" else ""
            }.orEmpty()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CleanCard(subtle = true, modifier = Modifier.weight(1f), padding = 16.dp) {
                    OverlineLabel("WEEKLY HOURS")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${String.format("%.2f", snapshot.summary.hoursThisWeek)}h",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        "Est. ${formatMoney(snapshot.summary.hoursThisWeek * settings.hourlyWage, settings.currency, hidden)} gross$weekRangeText",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                CleanCard(subtle = true, modifier = Modifier.weight(1f), padding = 16.dp) {
                    OverlineLabel("PAY PERIOD HOURS")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${String.format("%.2f", snapshot.summary.currentPeriodHours)}h",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        "Est. ${formatMoney(snapshot.summary.expectedNetPay, settings.currency, hidden)} net$periodRangeText",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.positive
                    )
                }
            }
        }

        // After All Upcoming Shifts Projection Card
        item {
            UpcomingShiftsProjectionCard(
                summary = snapshot.summary,
                currency = settings.currency,
                hidden = hidden
            )
        }

        // What-If Extra Shift Simulator
        item {
            WhatIfExtraShiftCard(snapshot = snapshot, hidden = hidden)
        }

        // Calendar Card (Monthly / Weekly toggle)
        item {
            CleanCard(padding = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            LucideIcons.ChevronLeft,
                            contentDescription = "Previous",
                            tint = colors.textPrimary,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (weeklyView) selectedDate = selectedDate.minusWeeks(1)
                                    else visibleMonth = visibleMonth.minusMonths(1)
                                }
                                .padding(4.dp)
                        )
                        Text(
                            text = if (weeklyView) {
                                val ws = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
                                "${ws.format(DateTimeFormatter.ofPattern("MMM d"))} – ${ws.plusDays(6).format(DateTimeFormatter.ofPattern("MMM d"))}"
                            } else {
                                visibleMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Icon(
                            LucideIcons.ChevronRight,
                            contentDescription = "Next",
                            tint = colors.textPrimary,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (weeklyView) selectedDate = selectedDate.plusWeeks(1)
                                    else visibleMonth = visibleMonth.plusMonths(1)
                                }
                                .padding(4.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.bgSubtle.copy(alpha = 0.72f))
                            .padding(3.dp)
                    ) {
                        CalendarModeChip("Month", !weeklyView) { weeklyView = false }
                        CalendarModeChip("Week", weeklyView) { weeklyView = true }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                        Text(
                            text = d,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                if (weeklyView) {
                    val ws = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (0..6).forEach { offset ->
                            val d = ws.plusDays(offset.toLong())
                            CalendarDayCell(
                                date = d,
                                isSelected = d == selectedDate,
                                isCurrentMonth = true,
                                shifts = shiftsByDate[d.toString()].orEmpty(),
                                onClick = { selectedDate = d },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    val firstDay = visibleMonth.atDay(1)
                    val leadingEmpty = firstDay.dayOfWeek.value % 7 // Sunday = 0
                    val daysInMonth = visibleMonth.lengthOfMonth()
                    val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7
                    for (rowStart in 0 until totalCells step 7) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (col in 0..6) {
                                val cellIndex = rowStart + col
                                val dayNum = cellIndex - leadingEmpty + 1
                                if (dayNum in 1..daysInMonth) {
                                    val d = visibleMonth.atDay(dayNum)
                                    CalendarDayCell(
                                        date = d,
                                        isSelected = d == selectedDate,
                                        isCurrentMonth = true,
                                        shifts = shiftsByDate[d.toString()].orEmpty(),
                                        onClick = { selectedDate = d },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f).aspectRatio(1f))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    DotLegend("Completed", colors.positive)
                    DotLegend("Upcoming", colors.chartHours)
                    DotLegend("Cancelled", colors.negative)
                    DotLegend("Stat Holiday", colors.warning)
                }
            }
        }

        // Selected Date Section
        item {
            val selectedHoliday = AlbertaHolidayRules.holidayNameOn(selectedDate)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d")),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    if (selectedHoliday != null) {
                        Spacer(Modifier.height(4.dp))
                        StatusPill(
                            "AB Holiday: $selectedHoliday (1.5x)",
                            colors.warning,
                            colors.warningSoft
                        )
                    }
                }
                CleanGhostButton(
                    text = "+ Add for date",
                    onClick = {
                        editingShift = null
                        showEditor = true
                    }
                )
            }
        }

        if (selectedDateShifts.isEmpty()) {
            item {
                CleanEmptyState(
                    icon = LucideIcons.Clock,
                    title = "No shifts on ${selectedDate.format(DateTimeFormatter.ofPattern("MMM d"))}",
                    subtitle = "Tap below to log a shift with clock-in/out times or manual hours.",
                    actionLabel = "Log Shift",
                    onAction = {
                        editingShift = null
                        showEditor = true
                    }
                )
            }
        } else {
            items(selectedDateShifts, key = { it.id }) { shift ->
                ShiftCardRow(
                    shift = shift,
                    settings = settings,
                    hidden = hidden,
                    onEdit = {
                        editingShift = shift
                        showEditor = true
                    },
                    onToggleCancel = { viewModel.toggleShiftCancelled(shift) },
                    onDelete = { viewModel.deleteShift(shift) }
                )
            }
        }

        // All Recent & Upcoming Shifts
        val otherShifts = snapshot.shifts.filter { it.dateIso != selectedDate.toString() }
        if (otherShifts.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                OverlineLabel("ALL RECORDED & UPCOMING SHIFTS (${snapshot.shifts.size})")
            }
            items(otherShifts, key = { "all_${it.id}" }) { shift ->
                ShiftCardRow(
                    shift = shift,
                    settings = settings,
                    hidden = hidden,
                    onEdit = {
                        editingShift = shift
                        showEditor = true
                    },
                    onToggleCancel = { viewModel.toggleShiftCancelled(shift) },
                    onDelete = { viewModel.deleteShift(shift) }
                )
            }
        }

        item { Spacer(Modifier.height(108.dp)) }
    }

    if (showEditor) {
        ShiftEditorDialog(
            initialDate = selectedDate,
            existing = editingShift,
            settings = settings,
            onDismiss = { showEditor = false },
            onSave = { shift ->
                viewModel.saveShift(shift)
                showEditor = false
            }
        )
    }

    pendingSchedule?.let { scheduleRes ->
        ScheduleImportReviewDialog(
            result = scheduleRes,
            currency = settings.currency,
            use24HourClock = settings.use24HourClock,
            onDismiss = { pendingSchedule = null },
            onConfirmImport = { selectedShifts ->
                viewModel.importScheduleShifts(selectedShifts)
                pendingSchedule = null
            }
        )
    }
}

@Composable
fun ShiftCardRow(
    shift: ShiftEntity,
    settings: UserSettings,
    hidden: Boolean,
    onEdit: () -> Unit,
    onToggleCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val calc = remember(shift, settings) {
        val parsedDate = runCatching { LocalDate.parse(shift.dateIso) }.getOrDefault(LocalDate.now())
        CanadianPayrollEngine.calculatePaychequeForShifts(
            shifts = listOf(
                ShiftHoursInput(
                    date = parsedDate,
                    totalHours = shift.totalHours,
                    hourlyWageOverride = shift.hourlyWage,
                    isStatHoliday = shift.isStatHoliday
                )
            ),
            profile = settings.toPayrollProfile().copy(hourlyWage = shift.hourlyWage)
        )
    }
    val dateLabel = runCatching {
        LocalDate.parse(shift.dateIso).format(DateTimeFormatter.ofPattern("EEE, MMM d"))
    }.getOrDefault(shift.dateIso)

    val timeLabel = if (shift.clockInMinutes != null && shift.clockOutMinutes != null) {
        "${formatMinutes(shift.clockInMinutes, settings.use24HourClock)} – ${formatMinutes(shift.clockOutMinutes, settings.use24HourClock)} · ${shift.breakMinutes}m break"
    } else {
        "Manual entry · ${shift.breakMinutes}m break"
    }

    val (pillText, pillFg, pillBg) = when (shift.status) {
        ShiftStatus.COMPLETED -> Triple("Completed", colors.positive, colors.positiveSoft)
        ShiftStatus.UPCOMING -> Triple("Upcoming", colors.accent, colors.accentSoft)
        ShiftStatus.CANCELLED -> Triple("Cancelled", colors.negative, colors.negativeSoft)
    }

    CleanCard(padding = 16.dp, onClick = onEdit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(dateLabel, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    StatusPill(pillText, pillFg, pillBg)
                    if (shift.isStatHoliday) {
                        StatusPill("1.5x STAT", colors.warning, colors.warningSoft)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("${shift.employer} · $timeLabel", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                if (shift.notes.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(shift.notes, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "${String.format("%.2f", shift.totalHours)}h",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Text(
                    "Est. ${formatMoney(calc.netPay, settings.currency, hidden)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (shift.status == ShiftStatus.CANCELLED) colors.textMuted else colors.positive
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Gross ${formatMoney(calc.grossEarnings, settings.currency, hidden)} @ $${String.format("%.2f", shift.hourlyWage)}/hr",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (shift.status == ShiftStatus.CANCELLED) "Restore" else "Cancel",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.clickable { onToggleCancel() }
                )
                Text(
                    text = "Delete",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.negative,
                    modifier = Modifier.clickable { onDelete() }
                )
            }
        }
    }
}

@Composable
fun ShiftEditorDialog(
    initialDate: LocalDate,
    existing: ShiftEntity?,
    settings: UserSettings,
    onDismiss: () -> Unit,
    onSave: (ShiftEntity) -> Unit
) {
    val colors = LocalClearPayColors.current
    var dateText by remember { mutableStateOf(existing?.dateIso ?: initialDate.toString()) }
    var employer by remember { mutableStateOf(existing?.employer ?: settings.employerName) }
    var wageText by remember { mutableStateOf(String.format("%.2f", existing?.hourlyWage ?: settings.hourlyWage)) }
    var manualHoursMode by remember {
        mutableStateOf(existing != null && (existing.clockInMinutes == null || existing.clockOutMinutes == null))
    }
    var clockInHour by remember { mutableIntStateOf((existing?.clockInMinutes ?: (12 * 60)) / 60) }
    var clockInMin by remember { mutableIntStateOf((existing?.clockInMinutes ?: (12 * 60)) % 60) }
    var clockOutHour by remember { mutableIntStateOf((existing?.clockOutMinutes ?: (16 * 60 + 30)) / 60) }
    var clockOutMin by remember { mutableIntStateOf((existing?.clockOutMinutes ?: (16 * 60 + 30)) % 60) }
    var breakMinsText by remember { mutableStateOf((existing?.breakMinutes ?: 0).toString()) }
    var manualHoursText by remember { mutableStateOf(String.format("%.2f", existing?.totalHours ?: settings.typicalShiftHours)) }
    var isStatHoliday by remember {
        mutableStateOf(existing?.isStatHoliday ?: (AlbertaHolidayRules.holidayNameOn(initialDate) != null))
    }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var status by remember {
        mutableStateOf(
            existing?.status ?: if (initialDate.isAfter(LocalDate.now())) ShiftStatus.UPCOMING else ShiftStatus.COMPLETED
        )
    }

    val breakMins = breakMinsText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val inTotal = clockInHour * 60 + clockInMin
    val outTotal = clockOutHour * 60 + clockOutMin
    val rawDiffMins = if (outTotal >= inTotal) outTotal - inTotal else (24 * 60 - inTotal + outTotal)
    val computedHours = if (manualHoursMode) {
        max(0.0, manualHoursText.toDoubleOrNull() ?: 0.0)
    } else {
        CanadianPayrollEngine.round2(max(0, rawDiffMins - breakMins) / 60.0)
    }
    val wage = max(0.0, wageText.toDoubleOrNull() ?: settings.hourlyWage)
    val previewDate = runCatching { LocalDate.parse(dateText.trim()) }.getOrDefault(initialDate)
    val detectedHolidayName = AlbertaHolidayRules.holidayNameOn(previewDate)
    val recommendedBreak = if (settings.autoBreakThresholdHours > 0.0 && rawDiffMins > (settings.autoBreakThresholdHours * 60).toInt()) {
        settings.autoBreakMinutes.coerceAtLeast(0)
    } else 0
    val previewCalc = CanadianPayrollEngine.calculatePaychequeForShifts(
        shifts = listOf(
            ShiftHoursInput(
                date = previewDate,
                totalHours = computedHours,
                hourlyWageOverride = wage,
                isStatHoliday = isStatHoliday
            )
        ),
        profile = settings.toPayrollProfile().copy(hourlyWage = wage)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.dialogBg,
        title = {
            Text(
                if (existing == null) "Log Work Shift" else "Edit Work Shift",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (settings.shiftPresets.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OverlineLabel("QUICK PRESETS")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            settings.shiftPresets.forEach { preset ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.bgSubtle)
                                        .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                        .clickable {
                                            manualHoursMode = false
                                            clockInHour = preset.clockInMinutes / 60
                                            clockInMin = preset.clockInMinutes % 60
                                            clockOutHour = preset.clockOutMinutes / 60
                                            clockOutMin = preset.clockOutMinutes % 60
                                            breakMinsText = preset.breakMinutes.toString()
                                            if (notes.isBlank()) notes = preset.label
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        preset.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
                CleanTextField(dateText, { dateText = it }, "WORK DATE (YYYY-MM-DD)")
                CleanTextField(employer, { employer = it }, "EMPLOYER")
                CleanTextField(wageText, { wageText = it }, "HOURLY WAGE", prefix = "$", keyboardType = KeyboardType.Decimal)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enter total hours manually", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    com.clearpay.app.ui.components.CupertinoSwitch(checked = manualHoursMode, onCheckedChange = { manualHoursMode = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val multLabel = String.format("%.1fx", settings.statHolidayMultiplier)
                        Text("Statutory / public holiday ($multLabel)", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                        Text(
                            if (detectedHolidayName != null) "Detected Holiday: $detectedHolidayName"
                            else "Apply holiday premium pay multiplier ($multLabel)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (detectedHolidayName != null) colors.warning else colors.textMuted
                        )
                    }
                    com.clearpay.app.ui.components.CupertinoSwitch(checked = isStatHoliday, onCheckedChange = { isStatHoliday = it })
                }

                if (manualHoursMode) {
                    CleanTextField(manualHoursText, { manualHoursText = it }, "TOTAL HOURS WORKED", keyboardType = KeyboardType.Decimal)
                } else {
                    TimeStepperRow("Clock-in", clockInHour, clockInMin, settings.use24HourClock) { h, m ->
                        clockInHour = h; clockInMin = m
                    }
                    TimeStepperRow("Clock-out", clockOutHour, clockOutMin, settings.use24HourClock) { h, m ->
                        clockOutHour = h; clockOutMin = m
                    }
                    CleanTextField(breakMinsText, { breakMinsText = it }, "BREAK DURATION (MINUTES)", keyboardType = KeyboardType.Number)
                    if (recommendedBreak > 0 && breakMins == 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.warningSoft)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Rule: >${String.format("%.0f", settings.autoBreakThresholdHours)}h shifts usually include a ${recommendedBreak}m break",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.warning,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            StepChip("+$recommendedBreak" + "m") { breakMinsText = recommendedBreak.toString() }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShiftStatus.entries.forEach { st ->
                        val active = status == st
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) colors.accentSoft else colors.bgSubtle)
                                .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(8.dp))
                                .clickable { status = st }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(st.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium, color = if (active) colors.accent else colors.textSecondary)
                        }
                    }
                }

                CleanTextField(notes, { notes = it }, "NOTES (OPTIONAL)", placeholder = "e.g. Drive-thru")

                // Live Preview Box
                CleanCard(subtle = true, padding = 14.dp) {
                    OverlineLabel("AUTOMATIC CALCULATION")
                    Spacer(Modifier.height(6.dp))
                    BreakdownRow("Total hours", "${String.format("%.2f", computedHours)}h")
                    BreakdownRow("Gross earnings", formatMoney(previewCalc.grossEarnings, settings.currency))
                    BreakdownRow("Est. deductions", "-${formatMoney(previewCalc.totalDeductions, settings.currency)}")
                    BreakdownRow("Est. take-home", formatMoney(previewCalc.netPay, settings.currency), colors.positive)
                }
            }
        },
        confirmButton = {
            CleanPrimaryButton(
                text = "Save Shift",
                onClick = {
                    val validDate = runCatching { LocalDate.parse(dateText.trim()).toString() }.getOrDefault(initialDate.toString())
                    onSave(
                        ShiftEntity(
                            id = existing?.id ?: 0L,
                            dateIso = validDate,
                            clockInMinutes = if (manualHoursMode) null else inTotal,
                            clockOutMinutes = if (manualHoursMode) null else outTotal,
                            breakMinutes = if (manualHoursMode) 0 else breakMins,
                            totalHours = computedHours,
                            hourlyWage = wage,
                            employer = employer.ifBlank { settings.employerName },
                            status = status,
                            notes = notes.trim(),
                            payPeriodId = existing?.payPeriodId,
                            isStatHoliday = isStatHoliday,
                            isDemo = existing?.isDemo ?: false
                        )
                    )
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}

@Composable
private fun TimeStepperRow(
    label: String,
    hour: Int,
    minute: Int,
    use24Hour: Boolean,
    onChange: (Int, Int) -> Unit
) {
    val colors = LocalClearPayColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(colors.bgSubtle)
            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StepChip("-30m") {
                val total = ((hour * 60 + minute - 30) + 1440) % 1440
                onChange(total / 60, total % 60)
            }
            Text(
                formatMinutes(hour * 60 + minute, use24Hour),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary
            )
            StepChip("+30m") {
                val total = (hour * 60 + minute + 30) % 1440
                onChange(total / 60, total % 60)
            }
        }
    }
}

@Composable
private fun StepChip(text: String, onClick: () -> Unit) {
    val colors = LocalClearPayColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = colors.textPrimary)
    }
}

@Composable
private fun CalendarModeChip(label: String, active: Boolean, onClick: () -> Unit) {
    val colors = LocalClearPayColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) colors.buttonPrimaryBg else colors.bgSubtle)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) colors.buttonPrimaryText else colors.textSecondary
        )
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    isSelected: Boolean,
    isCurrentMonth: Boolean,
    shifts: List<ShiftEntity>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalClearPayColors.current
    val isToday = date == LocalDate.now()
    val isStatHoliday = AlbertaHolidayRules.holidayNameOn(date) != null
    val dotColor = when {
        shifts.any { it.status == ShiftStatus.COMPLETED } -> colors.positive
        shifts.any { it.status == ShiftStatus.UPCOMING } -> colors.chartHours
        shifts.any { it.status == ShiftStatus.CANCELLED } -> colors.negative
        isStatHoliday -> colors.warning
        else -> null
    }

    Column(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) colors.buttonPrimaryBg else if (isToday) colors.accentSoft else colors.bg)
            .border(
                width = if ((isToday || isStatHoliday) && !isSelected) 1.dp else 0.dp,
                color = when {
                    isToday && !isSelected -> colors.accent
                    isStatHoliday && !isSelected -> colors.warning.copy(alpha = 0.55f)
                    else -> colors.bg
                },
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isSelected) colors.buttonPrimaryText else if (isCurrentMonth) colors.textPrimary else colors.textMuted
        )
        if (dotColor != null) {
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) colors.buttonPrimaryText else dotColor)
            )
        }
    }
}

@Composable
private fun WhatIfExtraShiftCard(
    snapshot: AppSnapshot,
    hidden: Boolean
) {
    val colors = LocalClearPayColors.current
    val settings = snapshot.settings
    val summary = snapshot.summary
    var extraShifts by remember { mutableIntStateOf(1) }

    val shiftHours = settings.typicalShiftHours.coerceAtLeast(1.0)
    val extraHours = extraShifts * shiftHours
    val currentNet = summary.expectedNetPay
    val simulatedPeriod = remember(extraShifts, summary.currentPeriodHours, settings) {
        val simulatedTotalHours = summary.currentPeriodHours + extraHours
        CanadianPayrollEngine.calculatePaychequeForShifts(
            shifts = listOf(
                ShiftHoursInput(
                    date = LocalDate.now(),
                    totalHours = simulatedTotalHours,
                    hourlyWageOverride = settings.hourlyWage
                )
            ),
            profile = settings.toPayrollProfile()
        )
    }
    val extraNet = max(0.0, simulatedPeriod.netPay - currentNet)
    val newProjectedBalance = summary.projectedBalanceAfterUpcoming + extraNet

    val primaryGoal = snapshot.goals.firstOrNull()
    val primaryProjection = primaryGoal?.let { summary.goalProjections[it.id] }
    val daysEarlierText = if (primaryGoal != null && primaryProjection != null && primaryProjection.projectedMonthlyPace > 1.0 && extraNet > 0.0) {
        val baselineDays = primaryProjection.projectedMonthsLeft * 30.0
        val newRemaining = max(0.0, primaryProjection.remaining - extraNet)
        val newDays = (newRemaining / primaryProjection.projectedMonthlyPace) * 30.0
        val savedDays = (baselineDays - newDays).toInt().coerceAtLeast(1)
        "Reaches ${primaryGoal.name} ~$savedDays day${if (savedDays == 1) "" else "s"} earlier"
    } else {
        "Simulated at ${String.format("%.1f", shiftHours)}h/shift · $${String.format("%.2f", settings.hourlyWage)}/hr"
    }

    CleanCard(subtle = true, padding = 16.dp) {
        ExpandableSection(
            title = "What-If Extra Shift Simulator",
            subtitle = "See how +1, +2, or +3 shifts boost take-home & goals"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1, 2, 3).forEach { count ->
                    val active = extraShifts == count
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) colors.buttonPrimaryBg else colors.card)
                            .border(1.dp, if (active) colors.buttonPrimaryBg else colors.border, RoundedCornerShape(8.dp))
                            .clickable { extraShifts = count }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "+$count shift${if (count > 1) "s" else ""}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) colors.buttonPrimaryText else colors.textPrimary
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            BreakdownRow(
                "Extra hours (+${String.format("%.1f", extraHours)}h)",
                "+${formatMoney(extraNet, settings.currency, hidden)} net",
                colors.positive
            )
            Spacer(Modifier.height(4.dp))
            BreakdownRow(
                "New projected balance",
                formatMoney(newProjectedBalance, settings.currency, hidden)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                daysEarlierText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.accent
            )
        }
    }
}

@Composable
fun ScheduleImportReviewDialog(
    result: ScheduleParseResult,
    currency: String,
    use24HourClock: Boolean,
    onDismiss: () -> Unit,
    onConfirmImport: (List<ParsedScheduleShift>) -> Unit
) {
    val colors = LocalClearPayColors.current
    var items by remember(result) { mutableStateOf(result.shifts) }
    val selectedCount = items.count { it.selected }
    val totalSelectedHours = items.filter { it.selected }.sumOf { it.totalHours }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.dialogBg,
        title = {
            Column {
                OverlineLabel("SCHEDULE OCR · BREAKS DETECTED")
                Text("Review Work Schedule", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CleanCard(subtle = true, padding = 12.dp) {
                    Text(result.sourceName, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "$selectedCount shift${if (selectedCount == 1) "" else "s"} selected · ${String.format("%.2f", totalSelectedHours)} total paid hrs ($currency)",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.positive
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items.forEachIndexed { idx, s ->
                        val dateStr = s.date.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
                        val spanMins = if (s.clockOutMinutes >= s.clockInMinutes) {
                            s.clockOutMinutes - s.clockInMinutes
                        } else {
                            24 * 60 - s.clockInMinutes + s.clockOutMinutes
                        }
                        CleanCard(subtle = true, padding = 10.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = s.selected,
                                    onCheckedChange = { checked ->
                                        items = items.toMutableList().also { it[idx] = s.copy(selected = checked) }
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(dateStr, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                                        if (s.isStatHoliday) {
                                            StatusPill(s.holidayName ?: "1.5x STAT", colors.warning, colors.warningSoft)
                                        }
                                    }
                                    Text(
                                        "${formatMinutes(s.clockInMinutes, use24HourClock)} – ${formatMinutes(s.clockOutMinutes, use24HourClock)} · ${String.format("%.2f", s.totalHours)}h paid",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                    Text(
                                        "${s.breakMinutes}m break (${s.breakSource.label})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (s.breakMinutes > 0) colors.accent else colors.textMuted
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Break:", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                                listOf(0, 15, 30).forEach { brk ->
                                    val active = s.breakMinutes == brk
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (active) colors.accentSoft else colors.card)
                                            .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(6.dp))
                                            .clickable {
                                                val newHours = CanadianPayrollEngine.round2(max(0, spanMins - brk) / 60.0)
                                                items = items.toMutableList().also {
                                                    it[idx] = s.copy(breakMinutes = brk, totalHours = newHours)
                                                }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("${brk}m", style = MaterialTheme.typography.labelSmall, color = if (active) colors.accent else colors.textSecondary)
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (s.isStatHoliday) colors.warningSoft else colors.card)
                                        .border(1.dp, if (s.isStatHoliday) colors.warning else colors.border, RoundedCornerShape(6.dp))
                                        .clickable {
                                            items = items.toMutableList().also {
                                                it[idx] = s.copy(isStatHoliday = !s.isStatHoliday)
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("1.5x", style = MaterialTheme.typography.labelSmall, color = if (s.isStatHoliday) colors.warning else colors.textMuted)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            CleanPrimaryButton(
                text = "Import $selectedCount Shift${if (selectedCount == 1) "" else "s"}",
                onClick = { onConfirmImport(items) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        }
    )
}

@Composable
private fun DotLegend(label: String, color: androidx.compose.ui.graphics.Color) {
    val colors = LocalClearPayColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
    }
}

fun formatMinutes(totalMins: Int, use24Hour: Boolean): String {
    val h = (totalMins / 60) % 24
    val m = totalMins % 60
    return if (use24Hour) {
        String.format("%02d:%02d", h, m)
    } else {
        val amPm = if (h < 12) "AM" else "PM"
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        String.format("%d:%02d %s", h12, m, amPm)
    }
}
