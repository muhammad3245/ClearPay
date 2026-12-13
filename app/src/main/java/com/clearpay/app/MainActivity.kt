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
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import com.clearpay.app.ui.components.CleanCard
import com.clearpay.app.ui.components.CleanPrimaryButton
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
                themeId = settings?.themeId ?: com.clearpay.app.ui.theme.AppThemeId.WEALTH,
                appearanceMode = settings?.appearanceMode ?: com.clearpay.app.ui.theme.AppearanceMode.SYSTEM,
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
                        Text("ClearPay", style = MaterialTheme.typography.headlineLarge, color = LocalClearPayColors.current.textPrimary)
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
                .background(colors.bg)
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
        return
    }

    // First-time onboarding
    if (!snapshot.settings.onboardingCompleted) {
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
                containerColor = colors.bg,
                bottomBar = {
                    if (!isDesktopWide && activeOverlay == null) {
                        CleanBottomNavBar(
                            selectedTab = selectedTab,
                            onSelectTab = { viewModel.selectTab(it) }
                        )
                    }
                },
                floatingActionButton = {
                    if (activeOverlay == null) {
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AnimatedVisibility(visible = showQuickMenu) {
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            FloatingActionButton(
                                onClick = { showQuickMenu = !showQuickMenu },
                                shape = CircleShape,
                                containerColor = colors.buttonPrimaryBg,
                                contentColor = colors.buttonPrimaryText,
                                elevation = FloatingActionButtonDefaults.elevation(2.dp)
                            ) {
                                Icon(
                                    if (showQuickMenu) LucideIcons.Close else LucideIcons.Plus,
                                    contentDescription = "Quick Add"
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .then(if (activeOverlay != null) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                ) {
                    if (activeOverlay != null) {
                        AnimatedContent(
                            targetState = activeOverlay,
                            transitionSpec = {
                                if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                else (slideInHorizontally { it / 5 } + fadeIn(tween(220))) togetherWith
                                    (slideOutHorizontally { -it / 5 } + fadeOut(tween(180)))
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

                    if (statusBanner != null) {
                        Snackbar(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(16.dp),
                            containerColor = colors.buttonPrimaryBg,
                            contentColor = colors.buttonPrimaryText
                        ) {
                            Text(statusBanner, style = MaterialTheme.typography.bodyMedium)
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
private fun CleanBottomNavBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    val colors = LocalClearPayColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.navBg)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = colors.border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = tabIcon(tab),
                        contentDescription = tab.title,
                        tint = if (selected) colors.navSelected else colors.navUnselected,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) colors.navSelected else colors.navUnselected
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
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(100.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
    }
}
