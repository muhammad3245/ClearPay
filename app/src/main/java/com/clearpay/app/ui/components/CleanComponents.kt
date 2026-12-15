package com.clearpay.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clearpay.app.ui.theme.AppThemeId
import com.clearpay.app.ui.theme.JetBrainsMonoFamily
import com.clearpay.app.ui.theme.LocalClearPayColors
import com.clearpay.app.ui.theme.LocalHapticsEnabled
import com.clearpay.app.ui.theme.LocalIosFeelEnabled
import com.clearpay.app.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

fun formatMoney(amount: Double, currency: String = "CAD", hidden: Boolean = false): String {
    if (hidden) return "••••••"
    val locale = when (currency.uppercase()) {
        "USD" -> Locale.US
        "GBP" -> Locale.UK
        "EUR" -> Locale.GERMANY
        "AUD" -> Locale("en", "AU")
        "NZD" -> Locale("en", "NZ")
        else -> Locale.CANADA
    }
    val nf = NumberFormat.getCurrencyInstance(locale)
    val upper = currency.uppercase()
    if (upper !in setOf("CAD", "USD", "GBP", "EUR", "AUD", "NZD")) {
        runCatching { nf.currency = java.util.Currency.getInstance(upper) }
    }
    val base = nf.format(amount)
    return if (upper in setOf("CAD", "GBP", "EUR")) base else "$base $upper"
}

@Composable
fun OverlineLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LocalClearPayColors.current.textSecondary
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Atmospheric iOS depth canvas rendered behind screens so frosted glass cards and Liquid Glass bars
 * naturally catch soft sapphire/indigo lighting (or the active theme's harmonious hue).
 */
@Composable
fun AppleAtmosphericCanvas(modifier: Modifier = Modifier) {
    val colors = LocalClearPayColors.current
    val iosFeel = LocalIosFeelEnabled.current
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = colors.bg)
        if (!iosFeel || (colors.themeId == AppThemeId.OLED_BLACK && colors.isDark)) {
            return@Canvas
        }
        val isCupertino = colors.themeId == AppThemeId.CUPERTINO
        val orb1 = when {
            isCupertino && colors.isDark -> Color(0xFF4338CA).copy(alpha = 0.34f) // Deep Indigo
            isCupertino -> Color(0xFF818CF8).copy(alpha = 0.22f) // Soft Periwinkle Mist
            colors.isDark -> colors.accent.copy(alpha = 0.24f)
            else -> colors.accent.copy(alpha = 0.16f)
        }
        val orb2 = when {
            isCupertino && colors.isDark -> Color(0xFF0A84FF).copy(alpha = 0.24f) // Sapphire Blue
            isCupertino -> Color(0xFF38BDF8).copy(alpha = 0.18f) // Cool Sky Mist
            colors.isDark -> colors.chartHours.copy(alpha = 0.18f)
            else -> colors.chartHours.copy(alpha = 0.12f)
        }
        val orb3 = when {
            isCupertino && colors.isDark -> Color(0xFF6D28D9).copy(alpha = 0.22f) // Deep Purple
            isCupertino -> Color(0xFFC4B5FD).copy(alpha = 0.22f) // Soft Lavender Mist
            colors.isDark -> colors.positive.copy(alpha = 0.12f)
            else -> colors.positive.copy(alpha = 0.09f)
        }

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(orb1, Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.10f),
                radius = size.width * 0.85f
            ),
            radius = size.width * 0.85f,
            center = Offset(size.width * 0.88f, size.height * 0.10f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(orb2, Color.Transparent),
                center = Offset(size.width * 0.12f, size.height * 0.42f),
                radius = size.width * 0.78f
            ),
            radius = size.width * 0.78f,
            center = Offset(size.width * 0.12f, size.height * 0.42f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(orb3, Color.Transparent),
                center = Offset(size.width * 0.78f, size.height * 0.86f),
                radius = size.width * 0.75f
            ),
            radius = size.width * 0.75f,
            center = Offset(size.width * 0.78f, size.height * 0.86f)
        )
    }
}

/**
 * Native-feeling Apple iOS Switch (51x31 capsule with crisp elevated circular knob and spring glide).
 */
@Composable
fun CupertinoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalClearPayColors.current
    val reducedMotion = LocalReducedMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.positive else if (colors.isDark) Color(0xFF39393D) else Color(0xFFD6D6DB),
        animationSpec = tween(if (reducedMotion) 0 else 200),
        label = "cuperSwitchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
        label = "cuperSwitchThumb"
    )
    Box(
        modifier = modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(RoundedCornerShape(100.dp))
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(27.dp)
                .shadow(elevation = 3.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

/**
 * Functional-layer Liquid Glass surface (per Apple HIG liquid-glass.md):
 * Translucent tinted surface + specular rim gradient + elevation shadow.
 * Strictly reserved for floating navigation bars, toolbars, and floating controls — never content cards.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(100.dp),
    tintColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalClearPayColors.current
    val baseBg = tintColor ?: if (colors.isDark) {
        colors.card.copy(alpha = 0.68f)
    } else {
        Color.White.copy(alpha = 0.78f)
    }
    val topSpec = if (colors.isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.75f)
    val bottomSpec = if (colors.isDark) Color.Black.copy(alpha = 0.10f) else colors.bgSubtle.copy(alpha = 0.22f)
    val rimBrush = Brush.verticalGradient(
        listOf(
            if (colors.isDark) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.96f),
            colors.border.copy(alpha = if (colors.isDark) 0.45f else 0.50f)
        )
    )
    Box(
        modifier = modifier
            .shadow(
                elevation = if (colors.isDark) 20.dp else 14.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.60f else 0.14f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.60f else 0.14f)
            )
            .clip(shape)
            .background(baseBg)
            .background(Brush.verticalGradient(listOf(topSpec, bottomSpec)))
            .border(width = 0.9.dp, brush = rimBrush, shape = shape),
        content = content
    )
}

@Composable
fun SectionHeader(
    overline: String,
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    val colors = LocalClearPayColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            OverlineLabel(overline)
            Spacer(Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
        }
        if (action != null) {
            Spacer(Modifier.width(12.dp))
            action()
        }
    }
}

@Composable
fun CleanCard(
    modifier: Modifier = Modifier,
    subtle: Boolean = false,
    padding: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalClearPayColors.current
    val iosFeel = LocalIosFeelEnabled.current
    val reducedMotion = LocalReducedMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null && !reducedMotion) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "cardScale"
    )
    val cardShape = RoundedCornerShape(if (iosFeel) 22.dp else 12.dp)
    val surfaceBg = if (iosFeel) {
        if (subtle) {
            colors.bgSubtle.copy(alpha = if (colors.isDark) 0.68f else 0.74f)
        } else {
            colors.card.copy(alpha = if (colors.isDark) 0.72f else 0.82f)
        }
    } else {
        if (subtle) colors.bgSubtle else colors.card
    }
    val borderStroke = if (iosFeel) {
        val specBorder = Brush.verticalGradient(
            listOf(
                if (colors.isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.85f),
                colors.border.copy(alpha = if (colors.isDark) 0.45f else 0.48f)
            )
        )
        BorderStroke(0.8.dp, specBorder)
    } else {
        BorderStroke(1.dp, colors.border)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(cardShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null
                    ) {
                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                } else Modifier
            ),
        shape = cardShape,
        color = surfaceBg,
        border = borderStroke,
        shadowElevation = if (iosFeel && !subtle && !colors.isDark) 2.dp else 0.dp
    ) {
        Column(
            modifier = Modifier.padding(padding),
            content = content
        )
    }
}

@Composable
fun CleanPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val colors = LocalClearPayColors.current
    val reducedMotion = LocalReducedMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
        label = "btnScale"
    )

    Button(
        onClick = {
            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(100.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.buttonPrimaryBg,
            contentColor = colors.buttonPrimaryText,
            disabledContainerColor = colors.border,
            disabledContentColor = colors.textMuted
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 13.dp),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .scale(scale)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun CleanGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    tint: Color? = null
) {
    val colors = LocalClearPayColors.current
    val reducedMotion = LocalReducedMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
        label = "ghostScale"
    )
    val fg = tint ?: colors.accent

    OutlinedButton(
        onClick = {
            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(100.dp),
        border = BorderStroke(0.85.dp, colors.buttonSecondaryBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = colors.bgSubtle.copy(alpha = 0.5f),
            contentColor = fg
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .scale(scale)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun StatusPill(
    label: String,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun AnimatedCurrencyText(
    amount: Double,
    currency: String = "CAD",
    hidden: Boolean = false,
    style: TextStyle = MaterialTheme.typography.displayMedium,
    color: Color = LocalClearPayColors.current.textPrimary,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val animated by animateFloatAsState(
        targetValue = amount.toFloat(),
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 550, easing = FastOutSlowInEasing),
        label = "moneyAnim"
    )
    Text(
        text = formatMoney(animated.toDouble(), currency, hidden),
        style = style.copy(fontFeatureSettings = "tnum"),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun AnimatedProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    fillColor: Color = LocalClearPayColors.current.progressFill,
    trackColor: Color = LocalClearPayColors.current.progressTrack
) {
    val reducedMotion = LocalReducedMotion.current
    val anim by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(if (reducedMotion) 0 else 650, easing = FastOutSlowInEasing),
        label = "progressBar"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(100.dp))
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(anim)
                .height(height)
                .clip(RoundedCornerShape(100.dp))
                .background(fillColor)
        )
    }
}

@Composable
fun AnimatedCircularRing(
    progress: Float,
    size: Dp = 56.dp,
    strokeWidth: Dp = 5.dp,
    color: Color = LocalClearPayColors.current.accent,
    trackColor: Color = LocalClearPayColors.current.progressTrack,
    centerText: String
) {
    val colors = LocalClearPayColors.current
    val reducedMotion = LocalReducedMotion.current
    val anim by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(if (reducedMotion) 0 else 700, easing = FastOutSlowInEasing),
        label = "ringProgress"
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * anim,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Text(
            text = centerText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = JetBrainsMonoFamily
            ),
            color = colors.textPrimary
        )
    }
}

@Composable
fun CleanTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    prefix: String? = null,
    singleLine: Boolean = true
) {
    val colors = LocalClearPayColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        OverlineLabel(label)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = if (placeholder.isNotBlank()) {
                { Text(placeholder, color = colors.textMuted, style = MaterialTheme.typography.bodyMedium) }
            } else null,
            prefix = if (prefix != null) {
                { Text(prefix, color = colors.textSecondary, style = MaterialTheme.typography.bodyLarge) }
            } else null,
            singleLine = singleLine,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.inputBg,
                unfocusedContainerColor = colors.inputBg,
                focusedBorderColor = colors.accent,
                unfocusedBorderColor = colors.inputBorder.copy(alpha = 0.55f),
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                cursorColor = colors.accent
            ),
            textStyle = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun StaggeredEntrance(
    index: Int,
    content: @Composable () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion) {
        content()
        return
    }
    val appleEase = remember { CubicBezierEasing(0.32f, 0.72f, 0f, 1f) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceIn(0, 6) * 45L))
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(320, easing = appleEase)) + slideInVertically(tween(340, easing = appleEase)) { 22 },
        exit = fadeOut(tween(150))
    ) {
        content()
    }
}

@Composable
fun CleanEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = LocalClearPayColors.current
    CleanCard(subtle = true, padding = 28.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                CleanPrimaryButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}

@Composable
fun ExpandableSection(
    title: String,
    subtitle: String? = null,
    initiallyExpanded: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = LocalClearPayColors.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
            }
            Text(
                text = if (expanded) "Hide" else "Show",
                style = MaterialTheme.typography.labelMedium,
                color = colors.accent
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(240)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(180))
        ) {
            Column(modifier = Modifier.padding(top = 6.dp)) {
                content()
            }
        }
    }
}
