package com.clearpay.app.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalClearPayColors = staticCompositionLocalOf {
    ThemeCatalog.resolve(AppThemeId.WEALTH, isDark = false)
}

val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalHapticsEnabled = staticCompositionLocalOf { true }
val LocalIosFeelEnabled = staticCompositionLocalOf { true }

@Composable
fun ClearPayTheme(
    themeId: AppThemeId = AppThemeId.WEALTH,
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    iosFeelEnabled: Boolean = true,
    fontScale: Float = 1.0f,
    customFontPath: String? = null,
    reducedMotion: Boolean = false,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (appearanceMode) {
        AppearanceMode.SYSTEM -> if (themeId.defaultDark) true else systemDark
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
    }

    val target = ThemeCatalog.resolve(themeId, isDark = useDark)
    val duration = if (reducedMotion) 0 else 280

    @Composable
    fun anim(c: Color): Color {
        val animated by animateColorAsState(targetValue = c, animationSpec = tween(duration), label = "themeColor")
        return animated
    }

    val colors = ClearPayColors(
        themeId = target.themeId,
        isDark = target.isDark,
        bg = anim(target.bg),
        bgSubtle = anim(target.bgSubtle),
        card = anim(target.card),
        cardElevated = anim(target.cardElevated),
        border = anim(target.border),
        textPrimary = anim(target.textPrimary),
        textSecondary = anim(target.textSecondary),
        textMuted = anim(target.textMuted),
        accent = anim(target.accent),
        accentSoft = anim(target.accentSoft),
        onAccent = anim(target.onAccent),
        buttonPrimaryBg = anim(target.buttonPrimaryBg),
        buttonPrimaryText = anim(target.buttonPrimaryText),
        buttonSecondaryBorder = anim(target.buttonSecondaryBorder),
        navBg = anim(target.navBg),
        navSelected = anim(target.navSelected),
        navUnselected = anim(target.navUnselected),
        inputBg = anim(target.inputBg),
        inputBorder = anim(target.inputBorder),
        dialogBg = anim(target.dialogBg),
        positive = anim(target.positive),
        positiveSoft = anim(target.positiveSoft),
        negative = anim(target.negative),
        negativeSoft = anim(target.negativeSoft),
        warning = anim(target.warning),
        warningSoft = anim(target.warningSoft),
        progressTrack = anim(target.progressTrack),
        progressFill = anim(target.progressFill),
        chartIncome = anim(target.chartIncome),
        chartExpense = anim(target.chartExpense),
        chartSavings = anim(target.chartSavings),
        chartHours = anim(target.chartHours),
        chartGrid = anim(target.chartGrid)
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = colors.bg.toArgb()
                window.navigationBarColor = colors.navBg.toArgb()
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDark
                    isAppearanceLightNavigationBars = !useDark
                }
            }
        }
    }

    val m3Scheme = if (useDark) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            primaryContainer = colors.accentSoft,
            onPrimaryContainer = colors.accent,
            secondary = colors.accent,
            onSecondary = colors.onAccent,
            secondaryContainer = colors.bgSubtle,
            onSecondaryContainer = colors.textPrimary,
            background = colors.bg,
            onBackground = colors.textPrimary,
            surface = colors.card,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.bgSubtle,
            onSurfaceVariant = colors.textSecondary,
            surfaceContainerLowest = colors.bg,
            surfaceContainerLow = colors.card,
            surfaceContainer = colors.bgSubtle,
            surfaceContainerHigh = colors.bgSubtle,
            surfaceContainerHighest = colors.border,
            outline = colors.border,
            outlineVariant = colors.border,
            error = colors.negative
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            primaryContainer = colors.accentSoft,
            onPrimaryContainer = colors.accent,
            secondary = colors.accent,
            onSecondary = colors.onAccent,
            secondaryContainer = colors.bgSubtle,
            onSecondaryContainer = colors.textPrimary,
            background = colors.bg,
            onBackground = colors.textPrimary,
            surface = colors.card,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.bgSubtle,
            onSurfaceVariant = colors.textSecondary,
            surfaceContainerLowest = colors.bg,
            surfaceContainerLow = colors.card,
            surfaceContainer = colors.bgSubtle,
            surfaceContainerHigh = colors.bgSubtle,
            surfaceContainerHighest = colors.border,
            outline = colors.border,
            outlineVariant = colors.border,
            error = colors.negative
        )
    }

    CompositionLocalProvider(
        LocalClearPayColors provides colors,
        LocalReducedMotion provides reducedMotion,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalIosFeelEnabled provides iosFeelEnabled
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = buildClearPayTypography(fontScale, resolveAppFontFamily(customFontPath)),
            content = content
        )
    }
}
