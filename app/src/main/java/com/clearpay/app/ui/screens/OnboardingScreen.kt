package com.clearpay.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.clearpay.app.data.prefs.UserSettings
import com.clearpay.app.domain.payroll.CanadianProvince
import com.clearpay.app.domain.payroll.DeductionMode
import com.clearpay.app.domain.payroll.PayFrequency
import com.clearpay.app.ui.components.AnimatedProgressBar
import com.clearpay.app.ui.components.CleanCard
import com.clearpay.app.ui.components.CleanGhostButton
import com.clearpay.app.ui.components.CleanPrimaryButton
import com.clearpay.app.ui.components.CleanTextField
import com.clearpay.app.ui.components.OverlineLabel
import com.clearpay.app.ui.icons.LucideIcons
import com.clearpay.app.ui.theme.LocalClearPayColors
import java.time.LocalDate

data class OnboardingResult(
    val employer: String,
    val hourlyWage: Double,
    val currency: String,
    val countryRegion: String,
    val province: CanadianProvince,
    val age: Int,
    val payFrequency: PayFrequency,
    val customDays: Int,
    val paydayLagDays: Int,
    val lastPayday: LocalDate,
    val lastPaychequeAmount: Double,
    val lastPayPeriodHours: Double,
    val deductionMode: DeductionMode,
    val manualDeductionPct: Double,
    val customIncomeTaxPct: Double,
    val customPensionPct: Double,
    val customInsurancePct: Double,
    val availableMoney: Double,
    val currentSavings: Double,
    val goalName: String,
    val goalTarget: Double,
    val seedDemoData: Boolean
)

@Composable
fun OnboardingScreen(
    initialSettings: UserSettings,
    isReplay: Boolean = false,
    onCancelReplay: (() -> Unit)? = null,
    onFinish: (OnboardingResult) -> Unit
) {
    val colors = LocalClearPayColors.current
    val totalSteps = if (isReplay) 10 else 13
    var step by remember { mutableIntStateOf(0) }

    var employer by remember { mutableStateOf(if (isReplay) initialSettings.employerName else "") }
    var wageText by remember { mutableStateOf(if (isReplay) String.format("%.2f", initialSettings.hourlyWage) else "") }
    var currency by remember { mutableStateOf(initialSettings.currency) }
    var customCurrencyText by remember { mutableStateOf(if (initialSettings.currency !in listOf("CAD", "USD", "GBP", "EUR", "AUD")) initialSettings.currency else "") }
    var countryRegion by remember { mutableStateOf(initialSettings.countryRegion) }
    var province by remember {
        mutableStateOf(
            CanadianProvince.entries.firstOrNull { it.code == initialSettings.provinceCode }
                ?: CanadianProvince.AB
        )
    }
    var ageText by remember { mutableStateOf(initialSettings.age.toString()) }
    var payFrequency by remember { mutableStateOf(initialSettings.payFrequency) }
    var customDaysText by remember { mutableStateOf(initialSettings.customPayPeriodDays.toString()) }
    var paydayLagText by remember { mutableStateOf(initialSettings.paydayLagDays.toString()) }
    var lastPaydayText by remember { mutableStateOf(initialSettings.lastPaydayIso) }
    var lastAmountText by remember { mutableStateOf(if (isReplay && initialSettings.lastPaychequeAmount > 0.0) String.format("%.2f", initialSettings.lastPaychequeAmount) else "") }
    var lastHoursText by remember { mutableStateOf(if (isReplay && initialSettings.lastPayPeriodHours > 0.0) String.format("%.1f", initialSettings.lastPayPeriodHours) else "") }
    var deductionMode by remember { mutableStateOf(initialSettings.deductionMode) }
    var manualPctText by remember { mutableStateOf(String.format("%.1f", initialSettings.manualDeductionPercent)) }
    var customTaxPctText by remember { mutableStateOf(String.format("%.1f", initialSettings.customIncomeTaxPercent)) }
    var customPensionPctText by remember { mutableStateOf(String.format("%.1f", initialSettings.customPensionPercent)) }
    var customInsurancePctText by remember { mutableStateOf(String.format("%.1f", initialSettings.customInsurancePercent)) }

    var availableText by remember { mutableStateOf(if (isReplay && initialSettings.startingAvailableBalance > 0.0) String.format("%.2f", initialSettings.startingAvailableBalance) else "0.00") }
    var currentSavingsText by remember { mutableStateOf("0.00") }
    var goalName by remember { mutableStateOf("") }
    var goalTargetText by remember { mutableStateOf("1500.00") }
    var includeDemoData by remember { mutableStateOf(!isReplay) }

    val optionalSteps = setOf(6, 7, 10, 11, 12)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Transparent)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        // Top header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OverlineLabel(if (isReplay) "UPDATE SETUP" else "WELCOME TO CLEARPAY")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${step + 1} of $totalSteps",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                if (isReplay && onCancelReplay != null) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary,
                        modifier = Modifier.clickable { onCancelReplay() }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        AnimatedProgressBar(progress = (step + 1).toFloat() / totalSteps.toFloat(), height = 4.dp)
        Spacer(Modifier.height(28.dp))

        // Animated question step
        Box(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val appleEase = androidx.compose.animation.core.CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
                    if (targetState >= initialState) {
                        (slideInHorizontally(androidx.compose.animation.core.tween(320, easing = appleEase)) { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally(androidx.compose.animation.core.tween(240, easing = appleEase)) { -it / 3 } + fadeOut())
                    } else {
                        (slideInHorizontally(androidx.compose.animation.core.tween(320, easing = appleEase)) { -it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally(androidx.compose.animation.core.tween(240, easing = appleEase)) { it / 3 } + fadeOut())
                    }
                },
                label = "onboardingStep"
            ) { s ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Clean Cupertino icon badge instead of decorative 01/02/03 numbers (apple-design SKILL.md)
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        val stepIcon = when {
                            s <= 3 -> LucideIcons.Briefcase
                            s <= 8 -> LucideIcons.Calendar
                            s <= 11 -> LucideIcons.Target
                            else -> LucideIcons.Sparkles
                        }
                        Icon(stepIcon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.height(14.dp))

                    when (s) {
                        0 -> {
                            QuestionTitle("What is your employer or workplace name?")
                            QuestionSub("Used to label your shifts and upcoming paycheques.")
                            Spacer(Modifier.height(24.dp))
                            CleanTextField(
                                value = employer,
                                onValueChange = { employer = it },
                                label = "EMPLOYER NAME",
                                placeholder = "e.g. Starbucks, Target, Local Cafe"
                            )
                        }
                        1 -> {
                            QuestionTitle("What is your hourly wage?")
                            QuestionSub("You can update this anytime or override per shift.")
                            Spacer(Modifier.height(24.dp))
                            CleanTextField(
                                value = wageText,
                                onValueChange = { wageText = it },
                                label = "HOURLY WAGE ($currency)",
                                placeholder = "17.50",
                                prefix = "$",
                                keyboardType = KeyboardType.Decimal
                            )
                        }
                        2 -> {
                            QuestionTitle("Which currency do you use?")
                            QuestionSub("Pick your currency or enter any 3-letter ISO code.")
                            Spacer(Modifier.height(16.dp))
                            listOf(
                                "CAD" to "Canadian Dollar (CAD)",
                                "USD" to "US Dollar (USD)",
                                "GBP" to "British Pound (GBP)",
                                "EUR" to "Euro (EUR)",
                                "AUD" to "Australian Dollar (AUD)"
                            ).forEach { (code, label) ->
                                SelectOptionRow(
                                    title = label,
                                    selected = currency == code,
                                    onClick = {
                                        currency = code
                                        customCurrencyText = ""
                                    }
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            Spacer(Modifier.height(6.dp))
                            CleanTextField(
                                value = customCurrencyText,
                                onValueChange = {
                                    customCurrencyText = it.uppercase().take(4)
                                    if (customCurrencyText.length >= 3) currency = customCurrencyText
                                },
                                label = "OR CUSTOM CURRENCY CODE",
                                placeholder = "e.g. NZD, CHF, JPY"
                            )
                        }
                        3 -> {
                            QuestionTitle("Where do you work?")
                            QuestionSub("Sets your payroll tax engine, overtime defaults, and statutory age rules.")
                            Spacer(Modifier.height(14.dp))
                            listOf(
                                "Canada" to "Canada (CRA 2026 Auto Brackets)",
                                "United States" to "United States (Custom Tax %)",
                                "United Kingdom" to "United Kingdom (Custom Tax %)",
                                "International" to "Europe / Australia / Other"
                            ).forEach { (reg, label) ->
                                SelectOptionRow(
                                    title = label,
                                    selected = countryRegion == reg,
                                    onClick = {
                                        countryRegion = reg
                                        if (reg != "Canada" && deductionMode == DeductionMode.ESTIMATED_CRA) {
                                            deductionMode = DeductionMode.CUSTOM_BREAKDOWN
                                        } else if (reg == "Canada") {
                                            deductionMode = DeductionMode.ESTIMATED_CRA
                                        }
                                    }
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            CleanTextField(
                                value = ageText,
                                onValueChange = { ageText = it },
                                label = if (countryRegion == "Canada") "YOUR AGE (CPP EXEMPT < 18)" else "YOUR AGE (OPTIONAL)",
                                placeholder = "25",
                                keyboardType = KeyboardType.Number
                            )
                            if (countryRegion == "Canada") {
                                Spacer(Modifier.height(12.dp))
                                OverlineLabel("PROVINCE / TERRITORY")
                                Spacer(Modifier.height(6.dp))
                                CanadianProvince.entries.forEach { p ->
                                    SelectOptionRow(
                                        title = "${p.displayName} (${p.code})",
                                        selected = province == p,
                                        onClick = { province = p }
                                    )
                                    Spacer(Modifier.height(6.dp))
                                }
                            }
                        }
                        4 -> {
                            QuestionTitle("When do you receive your paycheque?")
                            QuestionSub("Used to automatically group shifts into pay periods and predict paydays.")
                            Spacer(Modifier.height(16.dp))
                            PayFrequency.entries.forEach { freq ->
                                SelectOptionRow(
                                    title = freq.displayName,
                                    selected = payFrequency == freq,
                                    onClick = { payFrequency = freq }
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            if (payFrequency == PayFrequency.CUSTOM) {
                                Spacer(Modifier.height(8.dp))
                                CleanTextField(
                                    value = customDaysText,
                                    onValueChange = { customDaysText = it },
                                    label = "DAYS BETWEEN PAYDAYS",
                                    placeholder = "14",
                                    keyboardType = KeyboardType.Number
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            CleanTextField(
                                value = paydayLagText,
                                onValueChange = { paydayLagText = it },
                                label = "PAYROLL PROCESSING LAG DAYS (0 = SAME DAY)",
                                placeholder = "0",
                                keyboardType = KeyboardType.Number
                            )
                        }
                        5 -> {
                            QuestionTitle("When was your last payday?")
                            QuestionSub("Format YYYY-MM-DD. We calculate every future payday from this date.")
                            Spacer(Modifier.height(24.dp))
                            CleanTextField(
                                value = lastPaydayText,
                                onValueChange = { lastPaydayText = it },
                                label = "LAST PAYDAY (YYYY-MM-DD)",
                                placeholder = LocalDate.now().minusDays(7).toString()
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CleanGhostButton("7 days ago", { lastPaydayText = LocalDate.now().minusDays(7).toString() })
                                CleanGhostButton("14 days ago", { lastPaydayText = LocalDate.now().minusDays(14).toString() })
                            }
                        }
                        6 -> {
                            QuestionTitle("What was the amount of your last paycheque?")
                            QuestionSub("Optional — helps calibrate your starting history.")
                            Spacer(Modifier.height(24.dp))
                            CleanTextField(
                                value = lastAmountText,
                                onValueChange = { lastAmountText = it },
                                label = "LAST PAYCHEQUE AMOUNT ($currency)",
                                prefix = "$",
                                keyboardType = KeyboardType.Decimal
                            )
                        }
                        7 -> {
                            QuestionTitle("How many hours did you work during that pay period?")
                            QuestionSub("Optional — helps compute baseline weekly insights.")
                            Spacer(Modifier.height(24.dp))
                            CleanTextField(
                                value = lastHoursText,
                                onValueChange = { lastHoursText = it },
                                label = "HOURS WORKED",
                                placeholder = "19.5",
                                keyboardType = KeyboardType.Decimal
                            )
                        }
                        8 -> {
                            QuestionTitle("How should payroll deductions be calculated?")
                            QuestionSub("Choose automatic Canadian payroll rules or customize your own tax percentages.")
                            Spacer(Modifier.height(16.dp))
                            if (countryRegion == "Canada") {
                                val parsedAge = ageText.toIntOrNull() ?: 25
                                SelectOptionRow(
                                    title = "Automatic CRA & ${province.displayName} payroll estimates",
                                    subtitle = if (parsedAge < 18) "Federal/provincial brackets, CPP ($0 under 18), EI (1.63%)"
                                    else "Federal/provincial brackets, CPP (5.95%), EI (1.63%)",
                                    selected = deductionMode == DeductionMode.ESTIMATED_CRA,
                                    onClick = { deductionMode = DeductionMode.ESTIMATED_CRA }
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                            SelectOptionRow(
                                title = "Custom itemized tax breakdown (%)",
                                subtitle = "Set income tax %, pension/social security %, and insurance %",
                                selected = deductionMode == DeductionMode.CUSTOM_BREAKDOWN,
                                onClick = { deductionMode = DeductionMode.CUSTOM_BREAKDOWN }
                            )
                            if (deductionMode == DeductionMode.CUSTOM_BREAKDOWN) {
                                Spacer(Modifier.height(10.dp))
                                CleanTextField(customTaxPctText, { customTaxPctText = it }, "INCOME TAX (%)", keyboardType = KeyboardType.Decimal)
                                Spacer(Modifier.height(8.dp))
                                CleanTextField(customPensionPctText, { customPensionPctText = it }, "PENSION / SOCIAL SECURITY (%)", keyboardType = KeyboardType.Decimal)
                                Spacer(Modifier.height(8.dp))
                                CleanTextField(customInsurancePctText, { customInsurancePctText = it }, "INSURANCE / EI (%)", keyboardType = KeyboardType.Decimal)
                            }
                            Spacer(Modifier.height(10.dp))
                            SelectOptionRow(
                                title = "Single flat deduction percentage",
                                subtitle = "Use one overall percentage for all deductions",
                                selected = deductionMode == DeductionMode.MANUAL_PERCENTAGE,
                                onClick = { deductionMode = DeductionMode.MANUAL_PERCENTAGE }
                            )
                            if (deductionMode == DeductionMode.MANUAL_PERCENTAGE) {
                                Spacer(Modifier.height(10.dp))
                                CleanTextField(
                                    value = manualPctText,
                                    onValueChange = { manualPctText = it },
                                    label = "TOTAL DEDUCTION PERCENTAGE (%)",
                                    keyboardType = KeyboardType.Decimal
                                )
                            }
                        }
                        9 -> {
                            QuestionTitle("How much money is currently in your bank or wallet?")
                            QuestionSub("Your single real balance. Any savings goals are earmarked inside this same balance.")
                            Spacer(Modifier.height(24.dp))
                            CleanTextField(
                                value = availableText,
                                onValueChange = { availableText = it },
                                label = "TOTAL BALANCE ($currency)",
                                prefix = "$",
                                keyboardType = KeyboardType.Decimal
                            )
                        }
                        10 -> {
                            QuestionTitle("How much of that balance are you setting aside for savings?")
                            QuestionSub("Optional — earmarked toward your first savings goal without duplicating your bank balance.")
                            Spacer(Modifier.height(24.dp))
                            CleanTextField(
                                value = currentSavingsText,
                                onValueChange = { currentSavingsText = it },
                                label = "EARMARKED SAVINGS ($currency)",
                                prefix = "$",
                                keyboardType = KeyboardType.Decimal
                            )
                        }
                        11 -> {
                            QuestionTitle("What are you saving for?")
                            QuestionSub("Example: Emergency Fund, New Laptop, or Travel")
                            Spacer(Modifier.height(20.dp))
                            CleanTextField(
                                value = goalName,
                                onValueChange = { goalName = it },
                                label = "GOAL NAME",
                                placeholder = "e.g. Emergency Fund"
                            )
                            Spacer(Modifier.height(14.dp))
                            CleanTextField(
                                value = goalTargetText,
                                onValueChange = { goalTargetText = it },
                                label = "TARGET AMOUNT ($currency)",
                                placeholder = "1500.00",
                                prefix = "$",
                                keyboardType = KeyboardType.Decimal
                            )
                        }
                        12 -> {
                            QuestionTitle("Ready to launch your dashboard")
                            QuestionSub("Everything stays 100% offline on your device. No account required.")
                            Spacer(Modifier.height(20.dp))
                            CleanCard(subtle = true) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Include realistic demo data", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "Adds sample shifts, paycheque, expenses, and budgets so charts aren't empty. Clearly marked and removable anytime.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    com.clearpay.app.ui.components.CupertinoSwitch(checked = includeDemoData, onCheckedChange = { includeDemoData = it })
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (step > 0) {
                CleanGhostButton("Back", onClick = { step-- })
            } else {
                Spacer(Modifier.width(80.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (step in optionalSteps && step < totalSteps - 1) {
                    CleanGhostButton("Skip", onClick = { step++ })
                }
                CleanPrimaryButton(
                    text = if (step == totalSteps - 1) "Finish Setup" else "Continue",
                    onClick = {
                        if (step < totalSteps - 1) {
                            step++
                        } else {
                            val parsedDate = runCatching { LocalDate.parse(lastPaydayText.trim()) }
                                .getOrElse { LocalDate.now().minusDays(7) }
                            onFinish(
                                OnboardingResult(
                                    employer = employer.trim(),
                                    hourlyWage = wageText.toDoubleOrNull() ?: 17.50,
                                    currency = currency,
                                    countryRegion = countryRegion,
                                    province = province,
                                    age = (ageText.toIntOrNull() ?: 25).coerceIn(12, 100),
                                    payFrequency = payFrequency,
                                    customDays = customDaysText.toIntOrNull() ?: 14,
                                    paydayLagDays = (paydayLagText.toIntOrNull() ?: 0).coerceIn(0, 14),
                                    lastPayday = parsedDate,
                                    lastPaychequeAmount = lastAmountText.toDoubleOrNull() ?: 0.0,
                                    lastPayPeriodHours = lastHoursText.toDoubleOrNull() ?: 0.0,
                                    deductionMode = deductionMode,
                                    manualDeductionPct = manualPctText.toDoubleOrNull() ?: 15.0,
                                    customIncomeTaxPct = customTaxPctText.toDoubleOrNull() ?: 12.0,
                                    customPensionPct = customPensionPctText.toDoubleOrNull() ?: 5.0,
                                    customInsurancePct = customInsurancePctText.toDoubleOrNull() ?: 1.5,
                                    availableMoney = availableText.toDoubleOrNull() ?: 0.0,
                                    currentSavings = currentSavingsText.toDoubleOrNull() ?: 0.0,
                                    goalName = goalName.trim(),
                                    goalTarget = goalTargetText.toDoubleOrNull() ?: 0.0,
                                    seedDemoData = includeDemoData
                                )
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun QuestionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineLarge,
        color = LocalClearPayColors.current.textPrimary
    )
}

@Composable
private fun QuestionSub(text: String) {
    Spacer(Modifier.height(8.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = LocalClearPayColors.current.textSecondary
    )
}

@Composable
private fun SelectOptionRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalClearPayColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.accentSoft else colors.card)
            .border(1.dp, if (selected) colors.accent else colors.border, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
        }
        if (selected) {
            Icon(LucideIcons.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
        }
    }
}
