package com.clearpay.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearpay.app.data.db.TransactionType
import com.clearpay.app.data.repo.AppSnapshot
import com.clearpay.app.notifications.NotificationRoutes
import com.clearpay.app.ui.AppOverlayRoute
import com.clearpay.app.ui.ClearPayViewModel
import com.clearpay.app.ui.MainTab
import com.clearpay.app.ui.components.AppleAtmosphericCanvas
import com.clearpay.app.ui.components.CleanCard
import com.clearpay.app.ui.components.CleanPrimaryButton
import com.clearpay.app.ui.components.LiquidGlassSurface
import com.clearpay.app.ui.components.OverlineLabel
import com.clearpay.app.ui.icons.LucideIcons
import com.clearpay.app.ui.screens.AboutSupportScreen
import com.clearpay.app.ui.screens.ActivityScreen
import com.clearpay.app.ui.screens.BudgetsScreen
import com.clearpay.app.ui.screens.DataPrivacyScreen
import com.clearpay.app.ui.screens.EmploymentSettingsScreen
import com.clearpay.app.ui.screens.FinancialPreferencesScreen
import com.clearpay.app.ui.screens.GeneralSettingsScreen
import com.clearpay.app.ui.screens.GlobalSearchScreen
import com.clearpay.app.ui.screens.GoalTransferDialog
import com.clearpay.app.ui.screens.GoalsScreen
import com.clearpay.app.ui.screens.HomeDashboardScreen
import com.clearpay.app.ui.screens.NotificationSettingsScreen
import com.clearpay.app.ui.screens.OnboardingScreen
import com.clearpay.app.ui.screens.PaychequeReviewScreen
import com.clearpay.app.ui.screens.PaydayConfirmScreen
import com.clearpay.app.ui.screens.SettingsMenuScreen
import com.clearpay.app.ui.screens.ShiftEditorDialog
import com.clearpay.app.ui.screens.ShiftsScreen
import com.clearpay.app.ui.screens.ThemeSelectorScreen
import com.clearpay.app.ui.screens.TransactionEditorDialog
import com.clearpay.app.ui.screens.WeeklyReportScreen
import com.clearpay.app.ui.theme.ClearPayTheme
import com.clearpay.app.ui.theme.LocalClearPayColors
import com.clearpay.app.ui.theme.LocalHapticsEnabled
import com.clearpay.app.ui.theme.LocalIosFeelEnabled
import com.clearpay.app.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import java.time.LocalDate

class MainActivity : FragmentActivity() {

    private val viewModel: ClearPayViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleLaunchIntent(intent)

        setContent {
            val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
            val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
            val overlayStack by viewModel.overlayStack.collectAsStateWithLifecycle()
            val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

            val settings = snapshot?.settings
            ClearPayTheme(
                themeId = settings?.themeId ?: com.clearpay.app.ui.theme.AppThemeId.CUPERTINO,
                appearanceMode = settings?.appearanceMode ?: com.clearpay.app.ui.theme.AppearanceMode.SYSTEM,
                iosFeelEnabled = settings?.iosFeelEnabled ?: true,
                fontScale = settings?.fontScale ?: 1.0f,
                customFontPath = settings?.customFontPath,
                reducedMotion = settings?.reducedMotion ?: false,
                hapticsEnabled = settings?.hapticsEnabled ?: true
            ) {
                val snap = snapshot
                if (snap == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(LocalClearPayColors.current.bg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("ClearPay Beta", style = MaterialTheme.typography.headlineLarge, color = LocalClearPayColors.current.textPrimary)
                    }
                } else {
                    ClearPayRoot(
                        activity = this,
                        snapshot = snap,
                        selectedTab = selectedTab,
                        overlayStack = overlayStack,
                        statusBanner = statusBanner,
                        viewModel = viewModel
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppForegrounded()
    }

    private fun handleLaunchIntent(intent: Intent?) {
        val target = intent?.getStringExtra(NotificationRoutes.EXTRA_NAV_TARGET)
        val periodId = intent?.getLongExtra(NotificationRoutes.EXTRA_PERIOD_ID, -1L) ?: -1L
        if (!target.isNullOrBlank()) {
            viewModel.handleNotificationRoute(target, periodId)
        }
    }
}

@Composable
private fun ClearPayRoot(
    activity: FragmentActivity,
    snapshot: AppSnapshot,
    selectedTab: MainTab,
    overlayStack: List<AppOverlayRoute>,
    statusBanner: String?,
    viewModel: ClearPayViewModel
) {
    val colors = LocalClearPayColors.current
    val context = LocalContext.current
    val reducedMotion = LocalReducedMotion.current
    var unlocked by remember(snapshot.settings.biometricLockEnabled) {
        mutableStateOf(!snapshot.settings.biometricLockEnabled)
    }

    // Request POST_NOTIFICATIONS on Android 13+ once onboarding is completed
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(snapshot.settings.onboardingCompleted) {
        if (snapshot.settings.onboardingCompleted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Auto-dismiss banner
    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(3200)
            viewModel.clearBanner()
        }
    }

    // Optional Biometric Lock Gate
    if (!unlocked && snapshot.settings.biometricLockEnabled) {
        LaunchedEffect(Unit) {
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock ClearPay")
                .setSubtitle("Verify your identity to view your financial dashboard")
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                .build()
            val prompt = BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        unlocked = true
                    }
                }
            )
            prompt.authenticate(promptInfo)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg),
            contentAlignment = Alignment.Center
        ) {
            AppleAtmosphericCanvas()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                CleanCard(padding = 24.dp) {
                    OverlineLabel("PRIVACY LOCK")
                    Spacer(Modifier.height(6.dp))
                    Text("ClearPay is locked", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                    Spacer(Modifier.height(14.dp))
                    CleanPrimaryButton("Unlock", onClick = { unlocked = true })
                }
            }
        }
        return
    }

    // First-time onboarding
    if (!snapshot.settings.onboardingCompleted) {
        Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
            AppleAtmosphericCanvas()
            OnboardingScreen(
                initialSettings = snapshot.settings,
                isReplay = false,
                onFinish = { r ->
                    viewModel.completeOnboarding(
                        employer = r.employer,
                        hourlyWage = r.hourlyWage,
                        currency = r.currency,
                        province = r.province,
                        payFrequency = r.payFrequency,
                        customDays = r.customDays,
                        lastPayday = r.lastPayday,
                        lastPaychequeAmount = r.lastPaychequeAmount,
                        lastPayPeriodHours = r.lastPayPeriodHours,
                        deductionMode = r.deductionMode,
                        manualDeductionPct = r.manualDeductionPct,
                        availableMoney = r.availableMoney,
                        currentSavings = r.currentSavings,
                        goalName = r.goalName,
                        goalTarget = r.goalTarget,
                        seedDemoData = r.seedDemoData,
                        countryRegion = r.countryRegion,
                        age = r.age,
                        paydayLagDays = r.paydayLagDays,
                        customIncomeTaxPct = r.customIncomeTaxPct,
                        customPensionPct = r.customPensionPct,
                        customInsurancePct = r.customInsurancePct
                    )
                }
            )
        }
        return
    }

    // Native Android Back-button handling
    BackHandler(enabled = overlayStack.isNotEmpty() || selectedTab != MainTab.HOME) {
        if (!viewModel.popOverlay()) {
            viewModel.selectTab(MainTab.HOME)
        }
    }

    // Quick Add modals
    var showQuickMenu by remember { mutableStateOf(false) }
    var showQuickShift by remember { mutableStateOf(false) }
    var showQuickIncome by remember { mutableStateOf(false) }
    var showQuickExpense by remember { mutableStateOf(false) }
    var showQuickGoalContrib by remember { mutableStateOf(false) }

    val activeOverlay = overlayStack.lastOrNull()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        AppleAtmosphericCanvas()
        val isDesktopWide = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isDesktopWide && activeOverlay == null) {
                DesktopSidebarNav(
                    selectedTab = selectedTab,
                    onSelectTab = { viewModel.selectTab(it) },
                    onOpenSettings = { viewModel.pushOverlay(AppOverlayRoute.Settings) }
                )
            }

            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.statusBars
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .then(if (activeOverlay != null) Modifier.navigationBarsPadding() else Modifier)
                ) {
                    if (activeOverlay != null) {
                        AnimatedContent(
                            targetState = activeOverlay,
                            transitionSpec = {
                                val appleEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
                                if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                else (slideInHorizontally(tween(320, easing = appleEase)) { it / 4 } + fadeIn(tween(240))) togetherWith
                                    (slideOutHorizontally(tween(240, easing = appleEase)) { -it / 6 } + fadeOut(tween(180)))
                            },
                            label = "overlayNav"
                        ) { route ->
                            when (route) {
                                AppOverlayRoute.Settings -> SettingsMenuScreen(snapshot, viewModel) { viewModel.popOverlay() }
                                AppOverlayRoute.ThemeSelector -> ThemeSelectorScreen(snapshot, viewModel) { viewModel.popOverlay() }
                                AppOverlayRoute.GeneralSettings -> GeneralSettingsScreen(snapshot, viewModel) { viewModel.popOverlay() }
                                AppOverlayRoute.EmploymentSettings -> EmploymentSettingsScreen(snapshot, viewModel) { viewModel.popOverlay() }
                                AppOverlayRoute.NotificationSettings -> NotificationSettingsScreen(snapshot, viewModel) { viewModel.popOverlay() }
                                AppOverlayRoute.FinancialPreferences -> FinancialPreferencesScreen(snapshot, viewModel) { viewModel.popOverlay() }
                                AppOverlayRoute.DataPrivacy -> DataPrivacyScreen(snapshot, viewModel) { viewModel.popOverlay() }
                                AppOverlayRoute.AboutSupport -> AboutSupportScreen(snapshot, viewModel) { viewModel.popOverlay() }
                                AppOverlayRoute.GlobalSearch -> GlobalSearchScreen(snapshot, viewModel) { viewModel.popOverlay() }
                                AppOverlayRoute.WeeklyReport -> WeeklyReportScreen(snapshot, viewModel) { viewModel.popOverlay() }
                                is AppOverlayRoute.PaychequeReview -> PaychequeReviewScreen(route.periodId, snapshot, viewModel) { viewModel.popOverlay() }
                                is AppOverlayRoute.PaydayConfirm -> PaydayConfirmScreen(route.periodId, snapshot, viewModel) { viewModel.popOverlay() }
                                AppOverlayRoute.OnboardingReplay -> OnboardingScreen(
                                    initialSettings = snapshot.settings,
                                    isReplay = true,
                                    onCancelReplay = { viewModel.popOverlay() },
                                    onFinish = { r ->
                                        viewModel.completeOnboarding(
                                            employer = r.employer,
                                            hourlyWage = r.hourlyWage,
                                            currency = r.currency,
                                            province = r.province,
                                            payFrequency = r.payFrequency,
                                            customDays = r.customDays,
                                            lastPayday = r.lastPayday,
                                            lastPaychequeAmount = r.lastPaychequeAmount,
                                            lastPayPeriodHours = r.lastPayPeriodHours,
                                            deductionMode = r.deductionMode,
                                            manualDeductionPct = r.manualDeductionPct,
                                            availableMoney = r.availableMoney,
                                            currentSavings = r.currentSavings,
                                            goalName = r.goalName,
                                            goalTarget = r.goalTarget,
                                            seedDemoData = false,
                                            countryRegion = r.countryRegion,
                                            age = r.age,
                                            paydayLagDays = r.paydayLagDays,
                                            customIncomeTaxPct = r.customIncomeTaxPct,
                                            customPensionPct = r.customPensionPct,
                                            customInsurancePct = r.customInsurancePct
                                        )
                                        viewModel.popOverlay()
                                    }
                                )
                            }
                        }
                    } else {
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                else fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                            },
                            label = "tabNav"
                        ) { tab ->
                            when (tab) {
                                MainTab.HOME -> HomeDashboardScreen(snapshot, viewModel) { showQuickShift = true }
                                MainTab.SHIFTS -> ShiftsScreen(snapshot, viewModel)
                                MainTab.ACTIVITY -> ActivityScreen(snapshot, viewModel)
                                MainTab.BUDGETS -> BudgetsScreen(snapshot, viewModel)
                                MainTab.GOALS -> GoalsScreen(snapshot, viewModel)
                            }
                        }
                    }

                    // Bottom navigation + Quick Add FAB (adapts between iOS Liquid Glass dock and Classic docked bar)
                    if (!isDesktopWide && activeOverlay == null) {
                        val iosFeel = LocalIosFeelEnabled.current
                        val hapticsEnabled = LocalHapticsEnabled.current
                        val haptic = LocalHapticFeedback.current
                        val rot by animateFloatAsState(
                            targetValue = if (showQuickMenu && !reducedMotion) 45f else 0f,
                            animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
                            label = "fabRot"
                        )

                        if (iosFeel) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(116.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Transparent,
                                                colors.bg.copy(alpha = 0.72f),
                                                colors.bg.copy(alpha = 0.94f)
                                            )
                                        )
                                    )
                            )
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.End
                        ) {
                            AnimatedVisibility(
                                visible = showQuickMenu,
                                enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { 24 },
                                exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { 24 },
                                modifier = Modifier.padding(
                                    end = 16.dp,
                                    bottom = if (iosFeel) 10.dp else 12.dp
                                )
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    QuickAddPill("Log Shift", LucideIcons.Clock) {
                                        showQuickMenu = false; showQuickShift = true
                                    }
                                    QuickAddPill("Add Expense", LucideIcons.ArrowUpRight) {
                                        showQuickMenu = false; showQuickExpense = true
                                    }
                                    QuickAddPill("Add Income", LucideIcons.ArrowDownLeft) {
                                        showQuickMenu = false; showQuickIncome = true
                                    }
                                    if (snapshot.goals.isNotEmpty()) {
                                        QuickAddPill("Add to Savings", LucideIcons.Target) {
                                            showQuickMenu = false; showQuickGoalContrib = true
                                        }
                                    }
                                }
                            }

                            if (iosFeel) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .navigationBarsPadding()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LiquidGlassBottomDock(
                                        selectedTab = selectedTab,
                                        onSelectTab = {
                                            showQuickMenu = false
                                            viewModel.selectTab(it)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )

                                    LiquidGlassSurface(
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                showQuickMenu = !showQuickMenu
                                            },
                                        shape = CircleShape,
                                        tintColor = if (showQuickMenu) colors.accent else null
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = LucideIcons.Plus,
                                                contentDescription = "Quick Add",
                                                tint = if (showQuickMenu) colors.onAccent else colors.accent,
                                                modifier = Modifier.size(23.dp).rotate(rot)
                                            )
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(end = 16.dp, bottom = 12.dp)
                                            .size(54.dp)
                                            .clip(CircleShape)
                                            .background(colors.buttonPrimaryBg)
                                            .clickable {
                                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                showQuickMenu = !showQuickMenu
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = LucideIcons.Plus,
                                            contentDescription = "Quick Add",
                                            tint = colors.buttonPrimaryText,
                                            modifier = Modifier.size(22.dp).rotate(rot)
                                        )
                                    }
                                    ClassicDockedNavBar(
                                        selectedTab = selectedTab,
                                        onSelectTab = {
                                            showQuickMenu = false
                                            viewModel.selectTab(it)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (statusBanner != null) {
                        val iosFeelBanner = LocalIosFeelEnabled.current
                        if (iosFeelBanner) {
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                shape = RoundedCornerShape(100.dp)
                            ) {
                                Text(
                                    text = statusBanner,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(horizontal = 20.dp, vertical = 10.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.cardElevated)
                                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = statusBanner,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQuickShift) {
        ShiftEditorDialog(
            initialDate = LocalDate.now(),
            existing = null,
            settings = snapshot.settings,
            onDismiss = { showQuickShift = false },
            onSave = { s ->
                viewModel.saveShift(s)
                showQuickShift = false
            }
        )
    }

    if (showQuickExpense || showQuickIncome) {
        TransactionEditorDialog(
            existing = null,
            settings = snapshot.settings,
            payPeriods = snapshot.payPeriods,
            categories = (snapshot.budgets.map { it.category } + snapshot.settings.customIncomeCategories).distinct(),
            initialType = if (showQuickIncome) TransactionType.INCOME else TransactionType.EXPENSE,
            onDismiss = { showQuickExpense = false; showQuickIncome = false },
            onSave = { tx ->
                viewModel.saveTransaction(tx)
                showQuickExpense = false
                showQuickIncome = false
            }
        )
    }

    if (showQuickGoalContrib && snapshot.goals.isNotEmpty()) {
        GoalTransferDialog(
            goal = snapshot.goals.first(),
            isDeposit = true,
            currency = snapshot.settings.currency,
            onDismiss = { showQuickGoalContrib = false },
            onConfirm = { amt, note, alsoAddToBank ->
                viewModel.contributeToGoal(snapshot.goals.first().id, amt, note, alsoAddToBank)
                showQuickGoalContrib = false
            }
        )
    }
}

private fun tabIcon(tab: MainTab): ImageVector = when (tab) {
    MainTab.HOME -> LucideIcons.Home
    MainTab.SHIFTS -> LucideIcons.Calendar
    MainTab.ACTIVITY -> LucideIcons.Activity
    MainTab.BUDGETS -> LucideIcons.PieChart
    MainTab.GOALS -> LucideIcons.Target
}

@Composable
private fun ClassicDockedNavBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    val colors = LocalClearPayColors.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.navBg)
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.border))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectTab(tab)
                        }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = tabIcon(tab),
                        contentDescription = tab.title,
                        tint = if (selected) colors.navSelected else colors.navUnselected,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) colors.navSelected else colors.navUnselected,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassBottomDock(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalClearPayColors.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current

    LiquidGlassSurface(
        modifier = modifier.height(62.dp),
        shape = RoundedCornerShape(32.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            if (selected) colors.accentSoft else Color.Transparent
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectTab(tab)
                        }
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tabIcon(tab),
                        contentDescription = tab.title,
                        tint = if (selected) colors.accent else colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) colors.accent else colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopSidebarNav(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalClearPayColors.current
    Column(
        modifier = Modifier
            .width(220.dp)
            .fillMaxHeight()
            .background(colors.navBg)
            .border(1.dp, colors.border)
            .safeDrawingPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OverlineLabel("PERSONAL FINANCE")
            Text("ClearPay", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            Spacer(Modifier.height(14.dp))
            MainTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) colors.accentSoft else colors.navBg)
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(tabIcon(tab), contentDescription = null, tint = if (selected) colors.navSelected else colors.navUnselected, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(tab.title, style = MaterialTheme.typography.labelLarge, color = if (selected) colors.navSelected else colors.navUnselected)
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { onOpenSettings() }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(LucideIcons.Settings, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text("Settings", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
        }
    }
}

@Composable
private fun QuickAddPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val colors = LocalClearPayColors.current
    LiquidGlassSurface(
        modifier = Modifier.clickable { onClick() },
        shape = RoundedCornerShape(100.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
        }
    }
}
