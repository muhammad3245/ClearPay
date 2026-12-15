package com.clearpay.app.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.clearpay.app.R
import java.io.File

val NunitoRoundedFamily = FontFamily(
    Font(R.font.nunito_regular, FontWeight.Normal),
    Font(R.font.nunito_medium, FontWeight.Medium),
    Font(R.font.nunito_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_bold, FontWeight.Bold),
    Font(R.font.nunito_extrabold, FontWeight.ExtraBold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium)
)

/**
 * Resolves either a user-imported local TTF/OTF font file or falls back safely to Nunito Rounded.
 */
fun resolveAppFontFamily(customFontPath: String?): FontFamily {
    if (customFontPath.isNullOrBlank()) return NunitoRoundedFamily
    val file = File(customFontPath)
    if (!file.exists() || file.length() == 0L) return NunitoRoundedFamily
    return runCatching {
        val tf = Typeface.createFromFile(file)
        FontFamily(androidx.compose.ui.text.font.Typeface(tf))
    }.getOrElse { NunitoRoundedFamily }
}

fun buildClearPayTypography(
    scale: Float = 1.0f,
    fontFamily: FontFamily = NunitoRoundedFamily
): Typography {
    fun s(v: Float) = (v * scale).sp
    return Typography(
        displayLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = s(38f),
            lineHeight = s(44f),
            letterSpacing = (-0.5).sp,
            fontFeatureSettings = "tnum"
        ),
        displayMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = s(28f),
            lineHeight = s(34f),
            letterSpacing = (-0.3).sp,
            fontFeatureSettings = "tnum"
        ),
        headlineLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = s(34f), // Apple Large Title
            lineHeight = s(41f),
            letterSpacing = (-0.4).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = s(22f), // Apple Title 2
            lineHeight = s(28f)
        ),
        titleLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = s(20f), // Apple Title 3
            lineHeight = s(25f)
        ),
        titleMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = s(17f), // Apple Headline
            lineHeight = s(22f)
        ),
        bodyLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = s(17f), // Apple Body (mobile default 17 pt)
            lineHeight = s(22f)
        ),
        bodyMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = s(15f), // Apple Subhead
            lineHeight = s(20f)
        ),
        bodySmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = s(13f), // Apple Footnote
            lineHeight = s(18f)
        ),
        labelLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = s(15f),
            lineHeight = s(20f)
        ),
        labelMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = s(12f), // Apple Caption 1
            lineHeight = s(16f)
        ),
        labelSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = s(12f), // Raised above 11pt minimum floor
            lineHeight = s(16f),
            letterSpacing = 0.3.sp
        )
    )
}
