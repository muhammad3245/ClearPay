package com.clearpay.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.Settings
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.clearpay.app.data.prefs.DashboardWidgetId
import com.clearpay.app.data.prefs.DateFormatOption
import com.clearpay.app.data.prefs.GoalSplitRule
import com.clearpay.app.data.prefs.ShiftPreset
import com.clearpay.app.data.repo.AppSnapshot
import com.clearpay.app.domain.payroll.CanadianPayrollEngine
import com.clearpay.app.domain.payroll.CanadianProvince
import com.clearpay.app.domain.payroll.DeductionMode
import com.clearpay.app.domain.payroll.OvertimeRulePreset
import com.clearpay.app.domain.payroll.PayFrequency
import com.clearpay.app.domain.payroll.PaystubCalibrationResult
import com.clearpay.app.domain.payroll.PaystubOcrParser
import com.clearpay.app.domain.statement.StatementOcrProcessor
import com.clearpay.app.notifications.NotificationScheduler
import com.clearpay.app.ui.AppOverlayRoute
import com.clearpay.app.ui.ClearPayViewModel
import com.clearpay.app.ui.components.CleanCard
import com.clearpay.app.ui.components.CleanGhostButton
import com.clearpay.app.ui.components.CleanPrimaryButton
import com.clearpay.app.ui.components.CleanTextField
import com.clearpay.app.ui.components.CupertinoSwitch
import com.clearpay.app.ui.components.ExpandableSection
import com.clearpay.app.ui.components.OverlineLabel
import com.clearpay.app.ui.components.StatusPill
import com.clearpay.app.ui.components.formatMoney
import com.clearpay.app.ui.icons.LucideIcons
import com.clearpay.app.ui.theme.AppThemeId
import com.clearpay.app.ui.theme.AppearanceMode
import com.clearpay.app.ui.theme.LocalClearPayColors
import com.clearpay.app.ui.theme.LocalIosFeelEnabled
import com.clearpay.app.ui.theme.ThemeCatalog
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun SettingsMenuScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel,
    onBack: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val settings = snapshot.settings

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OverlayTopBar("PREFERENCES & SYSTEM", "Settings", onBack)
        }

        item {
            OverlineLabel("APPEARANCE & TYPOGRAPHY")
            Spacer(Modifier.height(6.dp))
            CleanCard(padding = 4.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.setIosFeelEnabled(!settings.iosFeelEnabled) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val iosFeelActive = LocalIosFeelEnabled.current
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (iosFeelActive) Color(0xFF0A84FF) else colors.bgSubtle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            LucideIcons.Sparkles,
                            contentDescription = null,
                            tint = if (iosFeelActive) Color.White else colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Toggle iOS Feel", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (settings.iosFeelEnabled) "Frosted glass, Wallet & Liquid dock on · keeps active theme"
                            else "Off · Classic flat Wealthsimple cards",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    CupertinoSwitch(
                        checked = settings.iosFeelEnabled,
                        onCheckedChange = { viewModel.setIosFeelEnabled(it) }
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(start = 62.dp), color = colors.border.copy(alpha = 0.55f))
                SettingsNavRow(
                    icon = LucideIcons.Palette,
                    badgeColor = Color(0xFF5E5CE6),
                    title = "Themes & Appearance",
                    subtitle = "${settings.themeId.title} · ${settings.appearanceMode.label} · ${AppThemeId.entries.size} themes",
                    onClick = { viewModel.pushOverlay(AppOverlayRoute.ThemeSelector) }
                )
                HorizontalDivider(modifier = Modifier.padding(start = 62.dp), color = colors.border.copy(alpha = 0.55f))
                SettingsNavRow(
                    icon = LucideIcons.Sliders,
                    badgeColor = Color(0xFF636366),
                    title = "General & Typography",
                    subtitle = "${settings.customFontName ?: "Nunito Rounded"} · ${settings.currency} · ${settings.dateFormat.label}",
                    onClick = { viewModel.pushOverlay(AppOverlayRoute.GeneralSettings) }
                )
            }
        }

        item {
            OverlineLabel("WORK, PAYROLL & REMINDERS")
            Spacer(Modifier.height(6.dp))
            CleanCard(padding = 4.dp) {
                SettingsNavRow(
                    icon = LucideIcons.Briefcase,
                    badgeColor = Color(0xFF0A84FF),
                    title = "Employment & Payroll",
                    subtitle = "${settings.employerName} · $${String.format("%.2f", settings.hourlyWage)}/hr · Age ${settings.age} (${settings.provinceCode})",
                    onClick = { viewModel.pushOverlay(AppOverlayRoute.EmploymentSettings) }
                )
                HorizontalDivider(modifier = Modifier.padding(start = 62.dp), color = colors.border.copy(alpha = 0.55f))
                SettingsNavRow(
                    icon = LucideIcons.Bell,
                    badgeColor = Color(0xFFFF453A),
                    title = "Notifications & Schedule",
                    subtitle = if (settings.weeklyReviewEnabled) "Sunday ${settings.weeklyReviewHour}:00 · Payday alerts on" else "Reminders paused",
                    onClick = { viewModel.pushOverlay(AppOverlayRoute.NotificationSettings) }
                )
                HorizontalDivider(modifier = Modifier.padding(start = 62.dp), color = colors.border.copy(alpha = 0.55f))
                SettingsNavRow(
                    icon = LucideIcons.Target,
                    badgeColor = Color(0xFF30D158),
                    title = "Financial Preferences",
                    subtitle = "Dashboard widgets, presets, methods & categories",
                    onClick = { viewModel.pushOverlay(AppOverlayRoute.FinancialPreferences) }
                )
            }
        }

        item {
            OverlineLabel("SECURITY, DATA & SUPPORT")
            Spacer(Modifier.height(6.dp))
            CleanCard(padding = 4.dp) {
                SettingsNavRow(
                    icon = LucideIcons.Shield,
                    badgeColor = Color(0xFF5856D6),
                    title = "Data & Privacy",
                    subtitle = "JSON/CSV export, backup, biometric lock & reset",
                    onClick = { viewModel.pushOverlay(AppOverlayRoute.DataPrivacy) }
                )
                HorizontalDivider(modifier = Modifier.padding(start = 62.dp), color = colors.border.copy(alpha = 0.55f))
                SettingsNavRow(
                    icon = LucideIcons.Info,
                    badgeColor = Color(0xFF64748B),
                    title = "About & Support",
                    subtitle = "v3.0.0 · Apple Design & Liquid Glass · Open-source info",
                    onClick = { viewModel.pushOverlay(AppOverlayRoute.AboutSupport) }
                )
            }
        }

        item { Spacer(Modifier.height(40.dp)) }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val iosFeel = LocalIosFeelEnabled.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (iosFeel) badgeColor else colors.bgSubtle)
                .then(
                    if (!iosFeel) Modifier.border(1.dp, colors.border, RoundedCornerShape(9.dp))
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (iosFeel) Color.White else colors.accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        Icon(LucideIcons.ChevronRight, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun ThemeSelectorScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel,
    onBack: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val settings = snapshot.settings
    var previewThemeId by remember(settings.themeId) { mutableStateOf(settings.themeId) }
    var previewMode by remember(settings.appearanceMode) { mutableStateOf(settings.appearanceMode) }
    val previewDark = when (previewMode) {
        AppearanceMode.DARK -> true
        AppearanceMode.LIGHT -> false
        AppearanceMode.SYSTEM -> previewThemeId.defaultDark || colors.isDark
    }
    val previewPalette = remember(previewThemeId, previewDark) {
        ThemeCatalog.resolve(previewThemeId, previewDark)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            OverlayTopBar("${AppThemeId.entries.size} COORDINATED PALETTES", "Themes & Appearance", onBack)
        }

        // Toggle iOS Feel concurrently over ANY theme
        item {
            CleanCard(
                padding = 16.dp,
                onClick = { viewModel.setIosFeelEnabled(!settings.iosFeelEnabled) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Toggle iOS Feel", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "Applies frosted glass, Apple Wallet hero card & Liquid Glass dock while concurrently keeping your current theme (${settings.themeId.title}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    CupertinoSwitch(
                        checked = settings.iosFeelEnabled,
                        onCheckedChange = { viewModel.setIosFeelEnabled(it) }
                    )
                }
            }
        }

        // Appearance Mode (Light / Dark / System Default)
        item {
            OverlineLabel("APPEARANCE MODE")
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppearanceMode.entries.forEach { mode ->
                    val active = previewMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) colors.buttonPrimaryBg else colors.bgSubtle)
                            .border(1.dp, if (active) colors.buttonPrimaryBg else colors.border, RoundedCornerShape(8.dp))
                            .clickable {
                                previewMode = mode
                                viewModel.setAppearanceMode(mode)
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) colors.buttonPrimaryText else colors.textSecondary
                        )
                    }
                }
            }
        }

        // Interactive Theme Preview Card
        item {
            val iosFeelPreview = settings.iosFeelEnabled
            OverlineLabel(
                "INTERACTIVE PREVIEW — ${previewThemeId.title.uppercase()}" +
                    if (iosFeelPreview) " + iOS FEEL" else " · CLASSIC"
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (iosFeelPreview) 22.dp else 12.dp))
                    .background(previewPalette.bg)
                    .border(1.dp, previewPalette.border, RoundedCornerShape(if (iosFeelPreview) 22.dp else 12.dp))
            ) {
                if (iosFeelPreview && !(previewThemeId == AppThemeId.OLED_BLACK && previewPalette.isDark)) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val orb = if (previewThemeId == AppThemeId.CUPERTINO) {
                            Color(0xFF4338CA).copy(alpha = if (previewPalette.isDark) 0.34f else 0.22f)
                        } else {
                            previewPalette.accent.copy(alpha = if (previewPalette.isDark) 0.24f else 0.16f)
                        }
                        drawCircle(
                            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                                colors = listOf(orb, Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.15f),
                                radius = size.width * 0.7f
                            ),
                            radius = size.width * 0.7f,
                            center = Offset(size.width * 0.85f, size.height * 0.15f)
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (iosFeelPreview) "Dashboard Preview · iOS Glass" else "Dashboard Preview · Classic",
                            style = MaterialTheme.typography.labelSmall,
                            color = previewPalette.textMuted
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(previewPalette.accentSoft)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(previewThemeId.title, style = MaterialTheme.typography.labelSmall, color = previewPalette.accent)
                        }
                    }
                    // Balance card preview
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(if (iosFeelPreview) 16.dp else 10.dp))
                            .background(
                                if (iosFeelPreview) previewPalette.card.copy(alpha = if (previewPalette.isDark) 0.74f else 0.82f)
                                else previewPalette.card
                            )
                            .border(
                                1.dp,
                                if (iosFeelPreview) Color.White.copy(alpha = if (previewPalette.isDark) 0.20f else 0.75f)
                                else previewPalette.border,
                                RoundedCornerShape(if (iosFeelPreview) 16.dp else 10.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Text("AVAILABLE BALANCE", style = MaterialTheme.typography.labelSmall, color = previewPalette.textMuted)
                        Text("$428.50 CAD", style = MaterialTheme.typography.headlineMedium, color = previewPalette.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(100.dp))
                                .background(previewPalette.progressTrack)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.62f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(previewPalette.progressFill)
                            )
                        }
                    }
                    // Mini chart preview
                    Canvas(modifier = Modifier.fillMaxWidth().height(42.dp)) {
                        val pts = listOf(0.75f, 0.55f, 0.62f, 0.35f, 0.42f, 0.15f)
                        val path = Path()
                        pts.forEachIndexed { idx, yFrac ->
                            val x = (idx.toFloat() / (pts.size - 1)) * size.width
                            val y = size.height * yFrac
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, previewPalette.chartIncome, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                        drawLine(previewPalette.chartGrid, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                    }
                    // Sample Nav Bar preview
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(if (iosFeelPreview) 100.dp else 8.dp))
                            .background(
                                if (iosFeelPreview) previewPalette.navBg.copy(alpha = 0.78f)
                                else previewPalette.navBg
                            )
                            .border(1.dp, previewPalette.border, RoundedCornerShape(if (iosFeelPreview) 100.dp else 8.dp))
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        listOf("Home", "Shifts", "Activity", "Budgets", "Goals").forEachIndexed { i, label ->
                            Text(
                                label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (i == 0) previewPalette.navSelected else previewPalette.navUnselected
                            )
                        }
                    }

                    if (previewThemeId != settings.themeId) {
                        CleanPrimaryButton(
                            text = "Apply ${previewThemeId.title} Theme",
                            onClick = { viewModel.setTheme(previewThemeId) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        item {
            OverlineLabel("ALL ${AppThemeId.entries.size} THEMES (TAP TO PREVIEW & APPLY)")
        }

        items(AppThemeId.entries, key = { it.name }) { theme ->
            val p = ThemeCatalog.resolve(theme, isDark = when (previewMode) {
                AppearanceMode.DARK -> true
                AppearanceMode.LIGHT -> false
                AppearanceMode.SYSTEM -> theme.defaultDark || colors.isDark
            })
            val selected = settings.themeId == theme
            CleanCard(
                padding = 14.dp,
                onClick = {
                    previewThemeId = theme
                    viewModel.setTheme(theme)
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        // Swatch trio
                        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                            Box(Modifier.size(22.dp).clip(CircleShape).background(p.bg).border(1.dp, p.border, CircleShape))
                            Box(Modifier.size(22.dp).clip(CircleShape).background(p.card).border(1.dp, p.border, CircleShape))
                            Box(Modifier.size(22.dp).clip(CircleShape).background(p.accent).border(1.dp, p.border, CircleShape))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(theme.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text(theme.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                    }
                    if (selected) {
                        StatusPill("Active", colors.positive, colors.positiveSoft)
                    }
                }
            }
        }
    }
}

@Composable
fun GeneralSettingsScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel,
    onBack: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = snapshot.settings

    val fontPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = runCatching {
                    var displayName = "Custom Font"
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) displayName = c.getString(idx)
                        }
                    }
                    val ext = if (displayName.endsWith(".otf", ignoreCase = true)) ".otf" else ".ttf"
                    val dir = File(context.filesDir, "custom_fonts").apply { mkdirs() }
                    val outFile = File(dir, "active_custom_font$ext")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        outFile.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Cannot read selected file")
                    // Validate font binary before applying
                    android.graphics.Typeface.createFromFile(outFile)
                    displayName to outFile.absolutePath
                }
                if (res.isSuccess) {
                    val (name, path) = res.getOrThrow()
                    viewModel.updateSettings { it.copy(customFontName = name, customFontPath = path) }
                    viewModel.showBanner("Applied local font: $name")
                } else {
                    viewModel.showBanner("Invalid font file. Please select a valid .ttf or .otf file.")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color.Transparent),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { OverlayTopBar("DISPLAY & INTERACTION", "General Settings", onBack) }

        item {
            CleanCard(padding = 18.dp) {
                OverlineLabel("TYPOGRAPHY & SCALING")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (s.customFontName != null) "Active Typeface: ${s.customFontName} (Local)"
                    else "Active Typeface: Nunito Rounded (Built-in OFL)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CleanPrimaryButton(
                        text = "Import Local Font (.ttf / .otf)",
                        onClick = {
                            fontPickerLauncher.launch(
                                arrayOf(
                                    "font/ttf",
                                    "font/otf",
                                    "application/x-font-ttf",
                                    "application/x-font-opentype",
                                    "application/octet-stream",
                                    "*/*"
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (s.customFontPath != null) {
                        CleanGhostButton(
                            text = "Reset",
                            onClick = {
                                viewModel.updateSettings { it.copy(customFontName = null, customFontPath = null) }
                                viewModel.showBanner("Restored built-in Nunito Rounded font.")
                            }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Text Scale: ${String.format("%.2f", s.fontScale)}x", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Slider(
                    value = s.fontScale,
                    onValueChange = { viewModel.updateSettings { prev -> prev.copy(fontScale = it) } },
                    valueRange = 0.85f..1.25f
                )
            }
        }

        item {
            var customCurText by remember(s.currency) {
                mutableStateOf(if (s.currency in listOf("CAD", "USD", "GBP", "EUR", "AUD")) "" else s.currency)
            }
            CleanCard(padding = 18.dp) {
                OverlineLabel("CURRENCY & DATE FORMAT")
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("CAD", "USD", "GBP", "EUR", "AUD").forEach { cur ->
                        FilterChip(cur, s.currency == cur) {
                            customCurText = ""
                            viewModel.updateSettings { it.copy(currency = cur) }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CleanTextField(
                        value = customCurText,
                        onValueChange = { customCurText = it.uppercase().take(4) },
                        label = "CUSTOM CURRENCY CODE",
                        placeholder = "e.g. NZD, CHF",
                        modifier = Modifier.weight(1f)
                    )
                    CleanPrimaryButton("Apply", onClick = {
                        val code = customCurText.trim().uppercase()
                        if (code.length >= 3) {
                            viewModel.updateSettings { it.copy(currency = code) }
                            viewModel.showBanner("Currency set to $code.")
                        }
                    })
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateFormatOption.entries.forEach { opt ->
                        FilterChip(opt.label, s.dateFormat == opt) { viewModel.updateSettings { it.copy(dateFormat = opt) } }
                    }
                }
                Spacer(Modifier.height(14.dp))
                OverlineLabel("WORK WEEK STARTS ON (WEEKLY RESET DAY)")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(DayOfWeek.SUNDAY to "Sunday", DayOfWeek.MONDAY to "Monday", DayOfWeek.SATURDAY to "Saturday").forEach { (dow, label) ->
                        FilterChip(label, s.firstDayOfWeek == dow.value) {
                            viewModel.updateSettings { it.copy(firstDayOfWeek = dow.value) }
                        }
                    }
                }
            }
        }

        item {
            var customTag by remember(s.customSubtitleTag) { mutableStateOf(s.customSubtitleTag) }
            CleanCard(padding = 18.dp) {
                OverlineLabel("DASHBOARD HEADER SUBTITLE")
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "EMPLOYER_REGION" to "Employer · Region",
                        "EMPLOYER_WAGE" to "Employer · Wage",
                        "EMPLOYER_AGE" to "Employer · Age",
                        "CUSTOM" to "Custom Tag"
                    ).forEach { (key, label) ->
                        FilterChip(label, s.dashboardSubtitleStyle == key) {
                            viewModel.updateSettings { it.copy(dashboardSubtitleStyle = key) }
                        }
                    }
                }
                if (s.dashboardSubtitleStyle == "CUSTOM") {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CleanTextField(
                            value = customTag,
                            onValueChange = { customTag = it },
                            label = "CUSTOM HEADER TAG",
                            placeholder = "e.g. Barista · Full-Time",
                            modifier = Modifier.weight(1f)
                        )
                        CleanPrimaryButton("Save", onClick = {
                            viewModel.updateSettings { it.copy(customSubtitleTag = customTag.trim()) }
                            viewModel.showBanner("Updated dashboard header tag.")
                        })
                    }
                }
            }
        }

        item {
            CleanCard(padding = 18.dp) {
                OverlineLabel("EXPERIENCE & MOTION")
                Spacer(Modifier.height(8.dp))
                ToggleRow("24-hour clock", s.use24HourClock) { v -> viewModel.updateSettings { it.copy(use24HourClock = v) } }
                ToggleRow("Haptic feedback", s.hapticsEnabled) { v -> viewModel.updateSettings { it.copy(hapticsEnabled = v) } }
                ToggleRow("Sound effects", s.soundEffectsEnabled) { v -> viewModel.updateSettings { it.copy(soundEffectsEnabled = v) } }
                ToggleRow("Animations enabled", s.animationsEnabled) { v -> viewModel.updateSettings { it.copy(animationsEnabled = v, reducedMotion = !v) } }
                ToggleRow("Reduced motion", s.reducedMotion) { v -> viewModel.updateSettings { it.copy(reducedMotion = v) } }
                ToggleRow("Hide balances by default", s.hideBalances) { v -> viewModel.updateSettings { it.copy(hideBalances = v) } }
                ToggleRow("Compact dashboard layout", s.compactDashboardLayout) { v -> viewModel.updateSettings { it.copy(compactDashboardLayout = v) } }
            }
        }
    }
}

@Composable
fun EmploymentSettingsScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel,
    onBack: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = snapshot.settings
    val ytd = snapshot.summary.ytdTaxSummary

    var employer by remember(s) { mutableStateOf(s.employerName) }
    var wageText by remember(s) { mutableStateOf(String.format("%.2f", s.hourlyWage)) }
    var ageText by remember(s) { mutableStateOf(s.age.toString()) }
    var countryRegion by remember(s) { mutableStateOf(s.countryRegion) }
    var province by remember(s) { mutableStateOf(CanadianProvince.entries.firstOrNull { it.code == s.provinceCode } ?: CanadianProvince.AB) }
    var payFreq by remember(s) { mutableStateOf(s.payFrequency) }
    var lastPaydayText by remember(s) { mutableStateOf(s.lastPaydayIso) }
    var typicalHoursText by remember(s) { mutableStateOf(String.format("%.1f", s.typicalShiftHours)) }
    var paydayLagText by remember(s) { mutableStateOf(s.paydayLagDays.toString()) }
    var extraDedText by remember(s) { mutableStateOf(String.format("%.2f", s.extraPeriodDeduction)) }
    var deductionMode by remember(s) { mutableStateOf(s.deductionMode) }
    var manualPctText by remember(s) { mutableStateOf(String.format("%.1f", s.manualDeductionPercent)) }
    var manualFixedText by remember(s) { mutableStateOf(String.format("%.2f", s.manualDeductionFixed)) }
    var customTaxPctText by remember(s) { mutableStateOf(String.format("%.1f", s.customIncomeTaxPercent)) }
    var customPensionPctText by remember(s) { mutableStateOf(String.format("%.1f", s.customPensionPercent)) }
    var customInsPctText by remember(s) { mutableStateOf(String.format("%.1f", s.customInsurancePercent)) }
    var otPreset by remember(s) { mutableStateOf(s.overtimeRulePreset) }
    var dailyOtText by remember(s) { mutableStateOf(String.format("%.1f", s.dailyOvertimeThresholdHours)) }
    var weeklyOtText by remember(s) { mutableStateOf(String.format("%.1f", s.weeklyOvertimeThresholdHours)) }
    var otMultText by remember(s) { mutableStateOf(String.format("%.2f", s.overtimeMultiplier)) }
    var includeVacationPay by remember(s) { mutableStateOf(s.includeVacationPay4Pct) }
    var vacPctText by remember(s) { mutableStateOf(String.format("%.1f", s.vacationPayPercent)) }
    var autoBreakThresholdText by remember(s) { mutableStateOf(String.format("%.1f", s.autoBreakThresholdHours)) }
    var autoBreakMinsText by remember(s) { mutableStateOf(s.autoBreakMinutes.toString()) }
    var paystubResult by remember { mutableStateOf<PaystubCalibrationResult?>(null) }
    var isScanningStub by remember { mutableStateOf(false) }

    val paystubLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isScanningStub = true
                try {
                    val fragRes = StatementOcrProcessor.extractFragmentsFromUris(context, listOf(uri))
                    val firstDoc = fragRes.getOrNull()?.firstOrNull()
                    if (firstDoc == null || firstDoc.second.isEmpty()) {
                        viewModel.showBanner("Could not read paystub text; try a clearer PDF or screenshot.")
                    } else {
                        val parsed = PaystubOcrParser.parseOcrFragments(firstDoc.first, firstDoc.second, s.toPayrollProfile())
                        paystubResult = parsed
                        parsed.warningMessage?.let { viewModel.showBanner(it) }
                    }
                } finally {
                    isScanningStub = false
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color.Transparent),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { OverlayTopBar("CANADIAN PAYROLL ENGINE", "Employment & Payroll", onBack) }

        // YTD T4 & Tax Refund Estimator Card
        item {
            CleanCard(subtle = true, padding = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OverlineLabel("YTD T4 & TAX REFUND (${ytd.taxYear})")
                    StatusPill(
                        if (ytd.estimatedTaxRefund > 0.0) "Est. Refund" else "BPA Protected",
                        colors.positive,
                        colors.positiveSoft
                    )
                }
                Spacer(Modifier.height(8.dp))
                BreakdownRow("YTD Gross earnings", formatMoney(ytd.ytdGross, s.currency))
                BreakdownRow("Federal + ${s.provinceCode} tax withheld", formatMoney(ytd.ytdFederalTaxPaid + ytd.ytdProvincialTaxPaid, s.currency))
                BreakdownRow("EI premiums paid", formatMoney(ytd.ytdEiPaid, s.currency))
                BreakdownRow("Fed tax-free BPA left", formatMoney(ytd.federalBpaRemaining, s.currency), colors.positive)
                BreakdownRow("${s.provinceCode} tax-free BPA left", formatMoney(ytd.provincialBpaRemaining, s.currency), colors.positive)
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                BreakdownRow("Est. T4 income tax refund", formatMoney(ytd.estimatedTaxRefund, s.currency), colors.positive)
            }
        }

        // 1-Tap Paystub Calibrator (OCR)
        item {
            CleanCard(padding = 18.dp) {
                OverlineLabel("PAYSTUB OCR CALIBRATOR")
                Spacer(Modifier.height(4.dp))
                Text("1-Tap Paystub Calibration", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Scan one paystub (PDF or screenshot) to auto-detect wage, lag days, 4% vacation pay, and extra deductions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                CleanGhostButton(
                    text = if (isScanningStub) "Scanning paystub..." else "Scan Paystub (PDF / Image)",
                    icon = LucideIcons.Download,
                    onClick = {
                        if (!isScanningStub) {
                            paystubLauncher.launch(arrayOf("image/*", "application/pdf", "*/*"))
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                paystubResult?.let { res ->
                    Spacer(Modifier.height(12.dp))
                    CleanCard(subtle = true, padding = 12.dp) {
                        OverlineLabel("DETECTED FROM ${res.fileName}")
                        Spacer(Modifier.height(6.dp))
                        res.grossPay?.let { BreakdownRow("Gross Pay", formatMoney(it, s.currency)) }
                        res.netPay?.let { BreakdownRow("Net Pay", formatMoney(it, s.currency), colors.positive) }
                        res.hourlyRate?.let { BreakdownRow("Hourly Rate", "$${String.format("%.2f", it)}/hr") }
                        res.suggestedLagDays?.let { BreakdownRow("Detected Payday Lag", "$it days") }
                        if (res.detectedVacationPay4Pct) {
                            BreakdownRow("4% Vacation Pay", "Included on cheque", colors.positive)
                        }
                        if (res.suggestedExtraDeduction > 0.0) {
                            BreakdownRow("Residual Extra Deduction", formatMoney(res.suggestedExtraDeduction, s.currency), colors.warning)
                        }
                        Spacer(Modifier.height(10.dp))
                        CleanPrimaryButton(
                            text = "Apply Calibration to Form",
                            onClick = {
                                res.hourlyRate?.let { wageText = String.format("%.2f", it) }
                                res.suggestedLagDays?.let { paydayLagText = it.toString() }
                                if (res.detectedVacationPay4Pct) includeVacationPay = true
                                extraDedText = String.format("%.2f", res.suggestedExtraDeduction)
                                viewModel.showBanner("Paystub calibration filled below. Tap Save to lock in!")
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        item {
            CleanCard(padding = 18.dp) {
                CleanTextField(employer, { employer = it }, "EMPLOYER NAME")
                Spacer(Modifier.height(12.dp))
                CleanTextField(wageText, { wageText = it }, "HOURLY WAGE (${s.currency})", prefix = "$", keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(12.dp))
                CleanTextField(ageText, { ageText = it }, "EMPLOYEE AGE (CPP EXEMPT < 18)", keyboardType = KeyboardType.Number)
                Spacer(Modifier.height(12.dp))
                CleanTextField(lastPaydayText, { lastPaydayText = it }, "LAST PAYDAY (YYYY-MM-DD)")
                Spacer(Modifier.height(12.dp))
                CleanTextField(typicalHoursText, { typicalHoursText = it }, "TYPICAL SHIFT HOURS", keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(12.dp))
                CleanTextField(
                    paydayLagText,
                    { paydayLagText = it },
                    "PAYROLL CUTOFF / PROCESSING LAG (DAYS)",
                    keyboardType = KeyboardType.Number
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "0 = No cutoff (ends on payday) · 4 = Ends Sunday before Thursday payday",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        0 to "No cutoff (0d)",
                        4 to "Sun→Thu (4d)",
                        5 to "Sat→Thu (5d)",
                        7 to "1 wk (7d)"
                    ).forEach { (lag, label) ->
                        FilterChip(label, paydayLagText.toIntOrNull() == lag) { paydayLagText = lag.toString() }
                    }
                }
                Spacer(Modifier.height(12.dp))
                CleanTextField(
                    extraDedText,
                    { extraDedText = it },
                    "EXTRA PER-PERIOD DEDUCTION (${s.currency})",
                    prefix = "$",
                    keyboardType = KeyboardType.Decimal
                )

                Spacer(Modifier.height(14.dp))
                OverlineLabel("COUNTRY & TAX REGION")
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Canada", "United States", "United Kingdom", "International").forEach { reg ->
                        FilterChip(reg, countryRegion == reg) {
                            countryRegion = reg
                            if (reg != "Canada" && deductionMode == DeductionMode.ESTIMATED_CRA) {
                                deductionMode = DeductionMode.CUSTOM_BREAKDOWN
                            }
                        }
                    }
                }

                if (countryRegion == "Canada") {
                    Spacer(Modifier.height(14.dp))
                    OverlineLabel("PROVINCE / TERRITORY")
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CanadianProvince.entries.forEach { p ->
                            FilterChip(p.code, province == p) { province = p }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                OverlineLabel("PAY FREQUENCY")
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PayFrequency.entries.forEach { f ->
                        FilterChip(f.displayName, payFreq == f) { payFreq = f }
                    }
                }

                Spacer(Modifier.height(14.dp))
                OverlineLabel("DEDUCTION MODE")
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (countryRegion == "Canada") {
                        FilterChip("CRA T4127 Auto", deductionMode == DeductionMode.ESTIMATED_CRA) { deductionMode = DeductionMode.ESTIMATED_CRA }
                    }
                    FilterChip("Custom Split %", deductionMode == DeductionMode.CUSTOM_BREAKDOWN) { deductionMode = DeductionMode.CUSTOM_BREAKDOWN }
                    FilterChip("Manual %", deductionMode == DeductionMode.MANUAL_PERCENTAGE) { deductionMode = DeductionMode.MANUAL_PERCENTAGE }
                    FilterChip("Manual Fixed", deductionMode == DeductionMode.MANUAL_FIXED_PER_PERIOD) { deductionMode = DeductionMode.MANUAL_FIXED_PER_PERIOD }
                }

                when (deductionMode) {
                    DeductionMode.CUSTOM_BREAKDOWN -> {
                        Spacer(Modifier.height(10.dp))
                        CleanTextField(customTaxPctText, { customTaxPctText = it }, "INCOME TAX (%)", keyboardType = KeyboardType.Decimal)
                        Spacer(Modifier.height(8.dp))
                        CleanTextField(customPensionPctText, { customPensionPctText = it }, "PENSION / SOCIAL SECURITY (%)", keyboardType = KeyboardType.Decimal)
                        Spacer(Modifier.height(8.dp))
                        CleanTextField(customInsPctText, { customInsPctText = it }, "INSURANCE / EI (%)", keyboardType = KeyboardType.Decimal)
                    }
                    DeductionMode.MANUAL_PERCENTAGE -> {
                        Spacer(Modifier.height(10.dp))
                        CleanTextField(manualPctText, { manualPctText = it }, "MANUAL DEDUCTION (%)", keyboardType = KeyboardType.Decimal)
                    }
                    DeductionMode.MANUAL_FIXED_PER_PERIOD -> {
                        Spacer(Modifier.height(10.dp))
                        CleanTextField(manualFixedText, { manualFixedText = it }, "FIXED DEDUCTION PER PAYDAY (${s.currency})", prefix = "$", keyboardType = KeyboardType.Decimal)
                    }
                    DeductionMode.ESTIMATED_CRA -> Unit
                }

                Spacer(Modifier.height(14.dp))
                OverlineLabel("OVERTIME & BREAK RULES")
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OvertimeRulePreset.entries.forEach { preset ->
                        FilterChip(preset.displayName, otPreset == preset) {
                            otPreset = preset
                            if (preset != OvertimeRulePreset.CUSTOM) {
                                dailyOtText = String.format("%.1f", preset.dailyThresholdHours)
                                weeklyOtText = String.format("%.1f", preset.weeklyThresholdHours)
                            }
                        }
                    }
                }
                if (otPreset == OvertimeRulePreset.CUSTOM) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CleanTextField(dailyOtText, { dailyOtText = it }, "DAILY OT (H, 0=OFF)", keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f))
                        CleanTextField(weeklyOtText, { weeklyOtText = it }, "WEEKLY OT (H, 0=OFF)", keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f))
                    }
                }
                if (otPreset != OvertimeRulePreset.NONE) {
                    Spacer(Modifier.height(8.dp))
                    CleanTextField(otMultText, { otMultText = it }, "OVERTIME MULTIPLIER (E.G. 1.5)", keyboardType = KeyboardType.Decimal)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CleanTextField(autoBreakThresholdText, { autoBreakThresholdText = it }, "BREAK REMINDER > HOURS (0=OFF)", keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f))
                    CleanTextField(autoBreakMinsText, { autoBreakMinsText = it }, "BREAK MINS", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                }

                Spacer(Modifier.height(10.dp))
                ToggleRow("Include vacation pay on cheque", includeVacationPay) { includeVacationPay = it }
                if (includeVacationPay) {
                    CleanTextField(vacPctText, { vacPctText = it }, "VACATION PAY (%)", keyboardType = KeyboardType.Decimal)
                }

                // Live Payday Schedule Preview
                val previewAnchor = runCatching { LocalDate.parse(lastPaydayText.trim()) }.getOrNull()
                val previewLag = (paydayLagText.toIntOrNull() ?: s.paydayLagDays).coerceIn(0, 14)
                if (previewAnchor != null) {
                    val prevWin = CanadianPayrollEngine.payPeriodContaining(
                        targetDate = LocalDate.now(),
                        anchorPayday = previewAnchor,
                        frequency = payFreq,
                        customDays = s.customPayPeriodDays,
                        paydayLagDays = previewLag
                    )
                    val nextWin = CanadianPayrollEngine.nextPayPeriodAfter(
                        current = prevWin,
                        anchorPayday = previewAnchor,
                        frequency = payFreq,
                        customDays = s.customPayPeriodDays,
                        paydayLagDays = previewLag
                    )
                    val pFmt = DateTimeFormatter.ofPattern("EEE, MMM d")
                    Spacer(Modifier.height(12.dp))
                    CleanCard(subtle = true, padding = 12.dp) {
                        OverlineLabel("SCHEDULE PREVIEW")
                        Spacer(Modifier.height(6.dp))
                        BreakdownRow("Current work period", "${prevWin.startDate.format(pFmt)} – ${prevWin.endDate.format(pFmt)}")
                        BreakdownRow("Next payday", prevWin.payday.format(pFmt), colors.positive)
                        BreakdownRow("Following payday", nextWin.payday.format(pFmt))
                    }
                }

                Spacer(Modifier.height(14.dp))
                CleanPrimaryButton(
                    text = "Save & Recalculate Open Pay Periods",
                    onClick = {
                        val newWage = wageText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: s.hourlyWage
                        val newAge = ageText.toIntOrNull()?.coerceIn(12, 100) ?: s.age
                        val validPayday = runCatching { LocalDate.parse(lastPaydayText.trim()).toString() }.getOrDefault(s.lastPaydayIso)
                        val newLag = (paydayLagText.toIntOrNull() ?: s.paydayLagDays).coerceIn(0, 14)
                        val newExtraDed = (extraDedText.toDoubleOrNull() ?: s.extraPeriodDeduction).coerceAtLeast(0.0)
                        viewModel.updateSettings {
                            it.copy(
                                employerName = employer.ifBlank { "My Workplace" },
                                age = newAge,
                                countryRegion = countryRegion,
                                provinceCode = province.code,
                                payFrequency = payFreq,
                                lastPaydayIso = validPayday,
                                typicalShiftHours = typicalHoursText.toDoubleOrNull()?.coerceIn(0.5, 24.0) ?: 6.0,
                                paydayLagDays = newLag,
                                extraPeriodDeduction = newExtraDed,
                                deductionMode = deductionMode,
                                manualDeductionPercent = manualPctText.toDoubleOrNull()?.coerceIn(0.0, 80.0) ?: it.manualDeductionPercent,
                                manualDeductionFixed = manualFixedText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: it.manualDeductionFixed,
                                customIncomeTaxPercent = customTaxPctText.toDoubleOrNull()?.coerceIn(0.0, 60.0) ?: it.customIncomeTaxPercent,
                                customPensionPercent = customPensionPctText.toDoubleOrNull()?.coerceIn(0.0, 30.0) ?: it.customPensionPercent,
                                customInsurancePercent = customInsPctText.toDoubleOrNull()?.coerceIn(0.0, 30.0) ?: it.customInsurancePercent,
                                overtimeRulePreset = otPreset,
                                applyAlbertaOvertime844 = otPreset != OvertimeRulePreset.NONE,
                                dailyOvertimeThresholdHours = dailyOtText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: otPreset.dailyThresholdHours,
                                weeklyOvertimeThresholdHours = weeklyOtText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: otPreset.weeklyThresholdHours,
                                overtimeMultiplier = otMultText.toDoubleOrNull()?.coerceIn(1.0, 3.0) ?: it.overtimeMultiplier,
                                includeVacationPay4Pct = includeVacationPay,
                                vacationPayPercent = vacPctText.toDoubleOrNull()?.coerceIn(0.0, 25.0) ?: it.vacationPayPercent,
                                autoBreakThresholdHours = autoBreakThresholdText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: it.autoBreakThresholdHours,
                                autoBreakMinutes = autoBreakMinsText.toIntOrNull()?.coerceIn(0, 180) ?: it.autoBreakMinutes
                            )
                        }
                        if (newWage != s.hourlyWage) {
                            viewModel.updateHourlyWage(newWage)
                        } else {
                            viewModel.showBanner("Employment settings updated. Historical paid paycheques preserved.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            CleanGhostButton(
                text = "Replay Onboarding Setup (Keeps History)",
                onClick = { viewModel.pushOverlay(AppOverlayRoute.OnboardingReplay) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun NotificationSettingsScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel,
    onBack: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val s = snapshot.settings
    val nextWeekly = remember(s) {
        NotificationScheduler.computeNextWeeklyTrigger(s)
            .format(DateTimeFormatter.ofPattern("EEE, MMM d 'at' h:mm a z"))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color.Transparent),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { OverlayTopBar("NATIVE REMINDERS", "Notification Settings", onBack) }

        item {
            CleanCard(subtle = true, padding = 16.dp) {
                OverlineLabel("NEXT SCHEDULED WEEKLY REVIEW")
                Spacer(Modifier.height(4.dp))
                Text(nextWeekly, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text("Time zone: ${s.timeZoneId}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
        }

        item {
            CleanCard(padding = 18.dp) {
                OverlineLabel("SCHEDULED REMINDERS")
                Spacer(Modifier.height(8.dp))
                ToggleRow("Sunday weekly financial & shift review", s.weeklyReviewEnabled) { v -> viewModel.updateSettings { it.copy(weeklyReviewEnabled = v) } }
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Weekly summary hour (${s.weeklyReviewHour}:00)", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CleanGhostButton("-1h", { viewModel.updateSettings { it.copy(weeklyReviewHour = (it.weeklyReviewHour + 23) % 24) } })
                        CleanGhostButton("+1h", { viewModel.updateSettings { it.copy(weeklyReviewHour = (it.weeklyReviewHour + 1) % 24) } })
                    }
                }
                ToggleRow("Pre-payday shift review (1 day before)", s.paydayReviewEnabled) { v -> viewModel.updateSettings { it.copy(paydayReviewEnabled = v) } }
                ToggleRow("Payday confirmation prompt", s.paydayConfirmEnabled) { v -> viewModel.updateSettings { it.copy(paydayConfirmEnabled = v) } }
                ToggleRow("Savings goal milestones", s.savingsNotificationsEnabled) { v -> viewModel.updateSettings { it.copy(savingsNotificationsEnabled = v) } }
                ToggleRow("Budget spending warnings", s.budgetWarningsEnabled) { v -> viewModel.updateSettings { it.copy(budgetWarningsEnabled = v) } }
                ToggleRow("Monthly financial summary", s.monthlyReportEnabled) { v -> viewModel.updateSettings { it.copy(monthlyReportEnabled = v) } }
                ToggleRow("Quiet hours (${s.quietHoursStartHour}:00 – ${s.quietHoursEndHour}:00)", s.quietHoursEnabled) { v -> viewModel.updateSettings { it.copy(quietHoursEnabled = v) } }
                ToggleRow("Notification sound", s.notificationSoundEnabled) { v -> viewModel.updateSettings { it.copy(notificationSoundEnabled = v) } }
            }
        }

        item {
            CleanCard(padding = 18.dp) {
                OverlineLabel("TEST NATIVE NOTIFICATIONS")
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CleanPrimaryButton("Send Test Weekly Review", onClick = { viewModel.sendTestNotification("weekly") }, modifier = Modifier.fillMaxWidth())
                    CleanGhostButton("Send Test Pre-Payday Review", onClick = { viewModel.sendTestNotification("payday_review") }, modifier = Modifier.fillMaxWidth())
                    CleanGhostButton("Send Test Payday Confirmation", onClick = { viewModel.sendTestNotification("payday_confirm") }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
fun FinancialPreferencesScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel,
    onBack: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val s = snapshot.settings
    var allocText by remember(s) { mutableStateOf(String.format("%.2f", s.defaultSavingsAllocationAmount)) }
    var newMethodText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color.Transparent),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { OverlayTopBar("CUSTOMIZATION", "Financial Preferences", onBack) }

        item {
            var splitPctText by remember(s) { mutableStateOf(s.defaultPaydaySplitPercent.toInt().toString()) }
            var splitEnabled by remember(s) { mutableStateOf(s.paydaySplitPercentEnabled) }
            CleanCard(padding = 18.dp) {
                OverlineLabel("PAYDAY AUTO-SPLIT (UP TO 100%)")
                Spacer(Modifier.height(6.dp))
                ToggleRow("Use % split on payday confirmation", splitEnabled) { splitEnabled = it }
                if (splitEnabled) {
                    Spacer(Modifier.height(8.dp))
                    CleanTextField(splitPctText, { splitPctText = it }, "DEFAULT % TO PRIMARY GOAL (0–100%)", keyboardType = KeyboardType.Number)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 25, 50, 75, 100).forEach { pct ->
                            FilterChip("$pct%", splitPctText.toIntOrNull() == pct) { splitPctText = pct.toString() }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    CleanPrimaryButton("Save % Split Default", onClick = {
                        val pct = (splitPctText.toDoubleOrNull() ?: 100.0).coerceIn(0.0, 100.0)
                        val primaryId = snapshot.goals.firstOrNull()?.id
                        val nextRules = if (primaryId != null && pct > 0.0) listOf(GoalSplitRule(primaryId, pct)) else emptyList()
                        viewModel.updateSettings {
                            it.copy(
                                paydaySplitPercentEnabled = true,
                                defaultPaydaySplitPercent = pct,
                                paydayAutoSplitRules = nextRules
                            )
                        }
                        viewModel.showBanner("Saved ${pct.toInt()}% payday goal split default.")
                    })
                } else {
                    Spacer(Modifier.height(8.dp))
                    CleanTextField(allocText, { allocText = it }, "DEFAULT FIXED ALLOCATION (${s.currency})", prefix = "$", keyboardType = KeyboardType.Decimal)
                    Spacer(Modifier.height(10.dp))
                    CleanPrimaryButton("Save Fixed Allocation", onClick = {
                        val v = allocText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 50.0
                        viewModel.updateSettings {
                            it.copy(paydaySplitPercentEnabled = false, defaultSavingsAllocationAmount = v)
                        }
                        viewModel.showBanner("Default fixed paycheque allocation saved.")
                    })
                }
            }
        }

        item {
            var newMethodText by remember { mutableStateOf("") }
            CleanCard(padding = 18.dp) {
                OverlineLabel("PAYMENT METHODS (TAP TO REMOVE)")
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.customPaymentMethods.forEach { m ->
                        FilterChip(m, true) {
                            if (s.customPaymentMethods.size > 1) {
                                viewModel.updateSettings { it.copy(customPaymentMethods = it.customPaymentMethods - m) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CleanTextField(newMethodText, { newMethodText = it }, "ADD METHOD", placeholder = "e.g. Apple Pay", modifier = Modifier.weight(1f))
                    CleanPrimaryButton("Add", onClick = {
                        if (newMethodText.isNotBlank()) {
                            viewModel.updateSettings { it.copy(customPaymentMethods = (it.customPaymentMethods + newMethodText.trim()).distinct()) }
                            newMethodText = ""
                        }
                    })
                }
            }
        }

        item {
            var newExpCat by remember { mutableStateOf("") }
            var newIncCat by remember { mutableStateOf("") }
            CleanCard(padding = 18.dp) {
                OverlineLabel("CUSTOM EXPENSE CATEGORIES (TAP TO REMOVE)")
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.customExpenseCategories.forEach { cat ->
                        FilterChip(cat, true) {
                            if (s.customExpenseCategories.size > 1) {
                                viewModel.updateSettings { it.copy(customExpenseCategories = it.customExpenseCategories - cat) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CleanTextField(newExpCat, { newExpCat = it }, "ADD EXPENSE CATEGORY", placeholder = "e.g. Fitness, Pet", modifier = Modifier.weight(1f))
                    CleanPrimaryButton("Add", onClick = {
                        if (newExpCat.isNotBlank()) {
                            viewModel.updateSettings { it.copy(customExpenseCategories = (it.customExpenseCategories + newExpCat.trim()).distinct()) }
                            newExpCat = ""
                        }
                    })
                }

                Spacer(Modifier.height(16.dp))
                OverlineLabel("CUSTOM INCOME CATEGORIES (TAP TO REMOVE)")
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.customIncomeCategories.forEach { cat ->
                        FilterChip(cat, true) {
                            if (s.customIncomeCategories.size > 1) {
                                viewModel.updateSettings { it.copy(customIncomeCategories = it.customIncomeCategories - cat) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CleanTextField(newIncCat, { newIncCat = it }, "ADD INCOME CATEGORY", placeholder = "e.g. Freelance, Tips", modifier = Modifier.weight(1f))
                    CleanPrimaryButton("Add", onClick = {
                        if (newIncCat.isNotBlank()) {
                            viewModel.updateSettings { it.copy(customIncomeCategories = (it.customIncomeCategories + newIncCat.trim()).distinct()) }
                            newIncCat = ""
                        }
                    })
                }
            }
        }

        item {
            var presetLabel by remember { mutableStateOf("") }
            var startTimeText by remember { mutableStateOf("09:00") }
            var endTimeText by remember { mutableStateOf("17:00") }
            var breakMinsText by remember { mutableStateOf("30") }
            CleanCard(padding = 18.dp) {
                OverlineLabel("QUICK SHIFT PRESETS")
                Spacer(Modifier.height(6.dp))
                s.shiftPresets.forEach { preset ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            Text(
                                "${preset.breakMinutes}m break",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }
                        CleanGhostButton("Remove", onClick = {
                            viewModel.updateSettings { it.copy(shiftPresets = it.shiftPresets.filterNot { p -> p.id == preset.id }) }
                        })
                    }
                }
                Spacer(Modifier.height(10.dp))
                CleanTextField(presetLabel, { presetLabel = it }, "NEW PRESET LABEL", placeholder = "e.g. Closing (4:00–11:00 PM)")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CleanTextField(startTimeText, { startTimeText = it }, "START (HH:MM 24H)", modifier = Modifier.weight(1f))
                    CleanTextField(endTimeText, { endTimeText = it }, "END (HH:MM 24H)", modifier = Modifier.weight(1f))
                    CleanTextField(breakMinsText, { breakMinsText = it }, "BREAK (M)", keyboardType = KeyboardType.Number, modifier = Modifier.weight(0.8f))
                }
                Spacer(Modifier.height(10.dp))
                CleanPrimaryButton("Add Shift Preset", onClick = {
                    fun parseHhMm(raw: String, fallback: Int): Int {
                        val parts = raw.trim().split(":")
                        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: return fallback
                        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
                        return h * 60 + m
                    }
                    val startM = parseHhMm(startTimeText, 9 * 60)
                    val endM = parseHhMm(endTimeText, 17 * 60)
                    val brk = breakMinsText.toIntOrNull()?.coerceIn(0, 180) ?: 0
                    val label = presetLabel.trim().ifBlank { "Custom ($startTimeText–$endTimeText)" }
                    val newPreset = ShiftPreset(
                        id = "preset_${System.currentTimeMillis()}",
                        label = label,
                        clockInMinutes = startM,
                        clockOutMinutes = endM,
                        breakMinutes = brk
                    )
                    viewModel.updateSettings { it.copy(shiftPresets = it.shiftPresets + newPreset) }
                    presetLabel = ""
                    viewModel.showBanner("Added shift preset: $label")
                }, modifier = Modifier.fillMaxWidth())
            }
        }

        item {
            CleanCard(padding = 18.dp) {
                OverlineLabel("DASHBOARD WIDGETS (REORDER & HIDE)")
                Spacer(Modifier.height(8.dp))
                s.widgetOrder.forEachIndexed { idx, w ->
                    val visible = w !in s.hiddenWidgets
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(w.title, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (idx > 0) {
                                CleanGhostButton("Up", {
                                    val mutable = s.widgetOrder.toMutableList()
                                    val prev = mutable[idx - 1]
                                    mutable[idx - 1] = w
                                    mutable[idx] = prev
                                    viewModel.updateSettings { it.copy(widgetOrder = mutable) }
                                })
                            }
                            CupertinoSwitch(
                                checked = visible,
                                onCheckedChange = { show ->
                                    val nextHidden = if (show) s.hiddenWidgets - w else s.hiddenWidgets + w
                                    viewModel.updateSettings { it.copy(hiddenWidgets = nextHidden) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DataPrivacyScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel,
    onBack: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmAction by remember { mutableStateOf<String?>(null) }

    val biometricAvailable = remember {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.repo.buildBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                viewModel.showBanner("JSON backup exported locally.")
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val csv = viewModel.repo.buildCsvExport()
                context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
                viewModel.showBanner("CSV export saved.")
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val res = viewModel.repo.restoreFromBackupJson(raw)
                if (res.isSuccess) viewModel.showBanner("Backup restored successfully.")
                else viewModel.showBanner("Invalid backup file.")
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color.Transparent),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { OverlayTopBar("LOCAL-FIRST STORAGE", "Data & Privacy", onBack) }

        item {
            CleanCard(subtle = true, padding = 16.dp) {
                Text("100% Local & Private", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "All shifts, paycheques, transactions, and settings stay inside an encrypted local app sandbox. Zero external servers or logins.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        item {
            CleanCard(padding = 18.dp) {
                OverlineLabel("SECURITY")
                Spacer(Modifier.height(6.dp))
                ToggleRow(
                    label = if (biometricAvailable) "Biometric / Device Lock on launch" else "Device lock unavailable on device",
                    checked = snapshot.settings.biometricLockEnabled,
                    onCheckedChange = { enabled ->
                        if (biometricAvailable) viewModel.updateSettings { it.copy(biometricLockEnabled = enabled) }
                    }
                )
            }
        }

        item {
            CleanCard(padding = 18.dp) {
                OverlineLabel("EXPORT, BACKUP & RESTORE")
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CleanPrimaryButton("Export Local Backup (JSON)", icon = LucideIcons.Download, onClick = {
                        exportJsonLauncher.launch("clearpay-backup-${LocalDate.now()}.json")
                    }, modifier = Modifier.fillMaxWidth())
                    CleanGhostButton("Export Transactions & Shifts (CSV)", onClick = {
                        exportCsvLauncher.launch("clearpay-export-${LocalDate.now()}.csv")
                    }, modifier = Modifier.fillMaxWidth())
                    CleanGhostButton("Restore Backup from JSON", onClick = {
                        restoreBackupLauncher.launch(arrayOf("application/json", "*/*"))
                    }, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        item {
            CleanCard(padding = 18.dp) {
                OverlineLabel("DESTRUCTIVE ACTIONS")
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CleanGhostButton("Delete Demo Data", tint = colors.warning, onClick = { confirmAction = "demo" }, modifier = Modifier.fillMaxWidth())
                    CleanGhostButton("Clear Transaction History", tint = colors.negative, onClick = { confirmAction = "tx" }, modifier = Modifier.fillMaxWidth())
                    CleanGhostButton("Reset All Application Data", tint = colors.negative, onClick = { confirmAction = "reset" }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }

    confirmAction?.let { act ->
        val (title, body) = when (act) {
            "demo" -> "Delete demo data?" to "Removes sample demo shifts, paycheques, and transactions while keeping your real entries."
            "tx" -> "Clear transaction history?" to "Permanently deletes all recorded transactions."
            else -> "Reset all application data?" to "Permanently deletes everything and restarts onboarding."
        }
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            containerColor = colors.dialogBg,
            title = { Text(title, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary) },
            text = { Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary) },
            confirmButton = {
                CleanPrimaryButton("Confirm", onClick = {
                    when (act) {
                        "demo" -> viewModel.deleteDemoData()
                        "tx" -> viewModel.clearTransactionHistory()
                        else -> viewModel.resetAllData()
                    }
                    confirmAction = null
                })
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = null }) { Text("Cancel", color = colors.textSecondary) }
            }
        )
    }
}

@Composable
fun AboutSupportScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel,
    onBack: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color.Transparent),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { OverlayTopBar("INFORMATION", "About & Support", onBack) }

        item {
            CleanCard(subtle = true, padding = 18.dp) {
                Text("ClearPay Open Finance", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text("Version 3.0.0 · Build 8 · Apple Design & Liquid Glass Edition", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                Spacer(Modifier.height(6.dp))
                Text("100% local-first with Kotlin, Jetpack Compose, Room SQLite, and WorkManager.", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
            }
        }

        item {
            CleanCard(padding = 18.dp) {
                ExpandableSection("Payroll & tax calculation methodology", "CRA 2026 & Global Custom Engine", initiallyExpanded = true) {
                    Text(
                        "• Supports both Canadian 2026 CRA T4127 federal/provincial tax brackets (with age-based CPP exemptions) and universal Custom Tax / Pension / Insurance percentage splits for any region.\n" +
                            "• Customizable overtime rules: Daily & weekly thresholds (e.g. 8h/44h, 8h/40h, 40h/wk, or disabled) plus configurable overtime and statutory holiday multipliers.\n" +
                            "• Customizable payroll processing lag days, shift break reminders, and paycheque auto-split allocations.\n" +
                            "• All payroll figures are clearly labeled estimates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                HorizontalDivider(color = colors.border)
                ExpandableSection("Notification troubleshooting", "Alarms & battery optimization") {
                    Text(
                        "If reminders are delayed on Android, ensure Notifications are allowed and Battery Usage is set to Unrestricted for ClearPay.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    CleanGhostButton("Open App Notification Settings", onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    })
                }
                HorizontalDivider(color = colors.border)
                ExpandableSection("Open-source & font licenses", "SIL OFL 1.1 & Apache 2.0") {
                    Text(
                        "• Apple SF Pro Rounded is restricted by Apple's license to Apple OS platforms only and is not redistributed.\n" +
                            "• Bundled Typeface: Nunito (SIL Open Font License 1.1) & JetBrains Mono (SIL OFL 1.1).\n" +
                            "• Jetpack Compose, Room, DataStore, WorkManager, Kotlinx Serialization (Apache 2.0).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }

        item {
            CleanGhostButton(
                text = "Copy Diagnostic Info for Bug Report",
                onClick = {
                    val info = "ClearPay v1.0.0 | Theme=${snapshot.settings.themeId.name} | Mode=${snapshot.settings.appearanceMode.name} | Prov=${snapshot.settings.provinceCode} | Age=${snapshot.settings.age} | Shifts=${snapshot.shifts.size}"
                    clipboard.setText(AnnotatedString(info))
                    viewModel.showBanner("Diagnostic summary copied to clipboard.")
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalClearPayColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.weight(1f))
        CupertinoSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
