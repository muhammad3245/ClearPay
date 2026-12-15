package com.clearpay.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

enum class AppearanceMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light Mode"),
    DARK("Dark Mode")
}

enum class AppThemeId(
    val title: String,
    val subtitle: String,
    val defaultDark: Boolean = false
) {
    CUPERTINO("Cupertino Glass", "Apple grouped surfaces, System Blue & Liquid Glass"),
    WEALTH("Wealth", "Sophisticated green & editorial neutrals"),
    SNOW("Snow", "Bright white & soft gallery grey"),
    MIDNIGHT("Midnight", "Deep navy & muted slate blue", defaultDark = true),
    OLED_BLACK("OLED Black", "True black with refined contrast", defaultDark = true),
    WARM_NEUTRAL("Warm Neutral", "Cream, linen & warm charcoal"),
    OCEAN("Ocean", "Deep marine blue & crisp aqua"),
    LAVENDER("Lavender", "Soft lilac & muted violet"),
    FOREST("Forest", "Natural pine & moss neutrals"),
    ROSE("Rose", "Muted blush & warm rosewood"),
    SUNSET("Sunset", "Warm amber, coral & terracotta"),
    GRAPHITE("Graphite", "Premium charcoal & brushed silver", defaultDark = true),
    ARCTIC("Arctic", "Icy glacier blue & cool alabaster"),
    MOCHA("Mocha", "Roasted espresso & earthy stone"),
    EMERALD("Emerald", "Deep emerald & restrained champagne gold"),
    SAKURA("Sakura", "Delicate blossom pink & porcelain"),
    AMETHYST("Amethyst", "Rich plum & deep indigo"),
    SANDSTONE("Sandstone", "Warm desert sand & clay"),
    CYBER("Cyber", "Dark obsidian with restrained cyan accents", defaultDark = true)
}

/**
 * Full coordinated color palette for every UI surface, control, chart, and indicator.
 * Strictly adheres to Clean Design principles: structured hairline borders, calm hierarchy,
 * and zero garish gradients.
 */
data class ClearPayColors(
    val themeId: AppThemeId,
    val isDark: Boolean,
    val bg: Color,
    val bgSubtle: Color,
    val card: Color,
    val cardElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val buttonPrimaryBg: Color,
    val buttonPrimaryText: Color,
    val buttonSecondaryBorder: Color,
    val navBg: Color,
    val navSelected: Color,
    val navUnselected: Color,
    val inputBg: Color,
    val inputBorder: Color,
    val dialogBg: Color,
    val positive: Color,
    val positiveSoft: Color,
    val negative: Color,
    val negativeSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val progressTrack: Color,
    val progressFill: Color,
    val chartIncome: Color,
    val chartExpense: Color,
    val chartSavings: Color,
    val chartHours: Color,
    val chartGrid: Color
)

object ThemeCatalog {

    fun resolve(themeId: AppThemeId, isDark: Boolean): ClearPayColors {
        return when (themeId) {
            AppThemeId.CUPERTINO -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFF2F2F7), lightSubtle = Color(0xFFE5E5EA), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFD1D1D6), lightText = Color(0xFF000000), lightText2 = Color(0xFF434349), lightMuted = Color(0xFF5E5E64),
                lightAccent = Color(0xFF0071EC), lightBtn = Color(0xFF0071EC),
                darkBg = Color(0xFF000000), darkSubtle = Color(0xFF2C2C2E), darkCard = Color(0xFF1C1C1E),
                darkBorder = Color(0xFF38383A), darkText = Color(0xFFFFFFFF), darkText2 = Color(0xFFA8A8B3), darkMuted = Color(0xFF8E8E93),
                darkAccent = Color(0xFF0A84FF), darkBtn = Color(0xFF0974DF),
                chart2 = Color(0xFFFF453A), chart3 = Color(0xFF30D158), chart4 = Color(0xFF5E5CE6)
            )
            AppThemeId.WEALTH -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFFFFFFF), lightSubtle = Color(0xFFF7F6F2), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFE8E6E1), lightText = Color(0xFF0F0E0C), lightText2 = Color(0xFF6B6760), lightMuted = Color(0xFFA8A49F),
                lightAccent = Color(0xFF16A34A), lightBtn = Color(0xFF0F0E0C),
                darkBg = Color(0xFF0E100E), darkSubtle = Color(0xFF151815), darkCard = Color(0xFF1B1F1B),
                darkBorder = Color(0xFF2B312B), darkText = Color(0xFFF5F4F0), darkText2 = Color(0xFFA5ACA5), darkMuted = Color(0xFF6F766F),
                darkAccent = Color(0xFF22C55E), darkBtn = Color(0xFFF5F4F0),
                chart2 = Color(0xFFDC2626), chart3 = Color(0xFF16A34A), chart4 = Color(0xFF2563EB)
            )
            AppThemeId.SNOW -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFFFFFFF), lightSubtle = Color(0xFFF8F9FA), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFE5E7EB), lightText = Color(0xFF111827), lightText2 = Color(0xFF6B7280), lightMuted = Color(0xFF9CA3AF),
                lightAccent = Color(0xFF1F2937), lightBtn = Color(0xFF111827),
                darkBg = Color(0xFF111317), darkSubtle = Color(0xFF181B20), darkCard = Color(0xFF1F2329),
                darkBorder = Color(0xFF2E333B), darkText = Color(0xFFF9FAFB), darkText2 = Color(0xFF9CA3AF), darkMuted = Color(0xFF6B7280),
                darkAccent = Color(0xFFE5E7EB), darkBtn = Color(0xFFF9FAFB),
                chart2 = Color(0xFFE11D48), chart3 = Color(0xFF10B981), chart4 = Color(0xFF3B82F6)
            )
            AppThemeId.MIDNIGHT -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFF8FAFC), lightSubtle = Color(0xFFF1F5F9), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFE2E8F0), lightText = Color(0xFF0F172A), lightText2 = Color(0xFF475569), lightMuted = Color(0xFF94A3B8),
                lightAccent = Color(0xFF1E3A8A), lightBtn = Color(0xFF0F172A),
                darkBg = Color(0xFF0A0F1C), darkSubtle = Color(0xFF111827), darkCard = Color(0xFF162033),
                darkBorder = Color(0xFF23324D), darkText = Color(0xFFF1F5F9), darkText2 = Color(0xFF94A3B8), darkMuted = Color(0xFF64748B),
                darkAccent = Color(0xFF60A5FA), darkBtn = Color(0xFF60A5FA),
                chart2 = Color(0xFFF43F5E), chart3 = Color(0xFF34D399), chart4 = Color(0xFF38BDF8)
            )
            AppThemeId.OLED_BLACK -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFFAFAFA), lightSubtle = Color(0xFFF2F2F2), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFE0E0E0), lightText = Color(0xFF000000), lightText2 = Color(0xFF525252), lightMuted = Color(0xFF8A8A8A),
                lightAccent = Color(0xFF000000), lightBtn = Color(0xFF000000),
                darkBg = Color(0xFF000000), darkSubtle = Color(0xFF0A0A0A), darkCard = Color(0xFF121212),
                darkBorder = Color(0xFF262626), darkText = Color(0xFFFFFFFF), darkText2 = Color(0xFFA3A3A3), darkMuted = Color(0xFF737373),
                darkAccent = Color(0xFFFFFFFF), darkBtn = Color(0xFFFFFFFF),
                chart2 = Color(0xFFEF4444), chart3 = Color(0xFF22C55E), chart4 = Color(0xFF38BDF8)
            )
            AppThemeId.WARM_NEUTRAL -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFFBF9F5), lightSubtle = Color(0xFFF3EFE6), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFE5DFD2), lightText = Color(0xFF1C1917), lightText2 = Color(0xFF6B655D), lightMuted = Color(0xFFA39C91),
                lightAccent = Color(0xFF78716C), lightBtn = Color(0xFF1C1917),
                darkBg = Color(0xFF161412), darkSubtle = Color(0xFF1F1C18), darkCard = Color(0xFF26221E),
                darkBorder = Color(0xFF38322C), darkText = Color(0xFFF5F2EC), darkText2 = Color(0xFFB3ACA0), darkMuted = Color(0xFF7A7368),
                darkAccent = Color(0xFFD6CEBE), darkBtn = Color(0xFFF5F2EC),
                chart2 = Color(0xFFDC2626), chart3 = Color(0xFF16A34A), chart4 = Color(0xFFD97706)
            )
            AppThemeId.OCEAN -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFF6FAFC), lightSubtle = Color(0xFFECF4F8), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFD6E6EE), lightText = Color(0xFF0B2536), lightText2 = Color(0xFF47667A), lightMuted = Color(0xFF8AA4B5),
                lightAccent = Color(0xFF0284C7), lightBtn = Color(0xFF0369A1),
                darkBg = Color(0xFF071521), darkSubtle = Color(0xFF0D2030), darkCard = Color(0xFF12293D),
                darkBorder = Color(0xFF1E3F5B), darkText = Color(0xFFF0F9FF), darkText2 = Color(0xFF93C5FD), darkMuted = Color(0xFF64748B),
                darkAccent = Color(0xFF38BDF8), darkBtn = Color(0xFF38BDF8),
                chart2 = Color(0xFFFB7185), chart3 = Color(0xFF2DD4BF), chart4 = Color(0xFF0EA5E9)
            )
            AppThemeId.LAVENDER -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFFAF9FD), lightSubtle = Color(0xFFF2EFFA), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFE5DFF3), lightText = Color(0xFF1E1733), lightText2 = Color(0xFF645B7F), lightMuted = Color(0xFF9F96B8),
                lightAccent = Color(0xFF7C3AED), lightBtn = Color(0xFF5B21B6),
                darkBg = Color(0xFF120F1D), darkSubtle = Color(0xFF1A1629), darkCard = Color(0xFF231D36),
                darkBorder = Color(0xFF352D4F), darkText = Color(0xFFF5F3FF), darkText2 = Color(0xFFC4B5FD), darkMuted = Color(0xFF8B7EB0),
                darkAccent = Color(0xFFA78BFA), darkBtn = Color(0xFFA78BFA),
                chart2 = Color(0xFFF43F5E), chart3 = Color(0xFF10B981), chart4 = Color(0xFF8B5CF6)
            )
            AppThemeId.FOREST -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFF7FAF7), lightSubtle = Color(0xFFEDF4EE), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFD8E6DA), lightText = Color(0xFF122316), lightText2 = Color(0xFF4B6350), lightMuted = Color(0xFF8AA18E),
                lightAccent = Color(0xFF15803D), lightBtn = Color(0xFF14532D),
                darkBg = Color(0xFF0B160E), darkSubtle = Color(0xFF122116), darkCard = Color(0xFF182C1E),
                darkBorder = Color(0xFF27422F), darkText = Color(0xFFECFDF5), darkText2 = Color(0xFF9CC2A7), darkMuted = Color(0xFF62846C),
                darkAccent = Color(0xFF4ADE80), darkBtn = Color(0xFF4ADE80),
                chart2 = Color(0xFFEF4444), chart3 = Color(0xFF22C55E), chart4 = Color(0xFF0EA5E9)
            )
            AppThemeId.ROSE -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFFDF9FA), lightSubtle = Color(0xFFF9EFF2), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFF0DCE2), lightText = Color(0xFF2B121B), lightText2 = Color(0xFF785360), lightMuted = Color(0xFFB3909C),
                lightAccent = Color(0xFFBE185D), lightBtn = Color(0xFF9D174D),
                darkBg = Color(0xFF180D12), darkSubtle = Color(0xFF221319), darkCard = Color(0xFF2B1920),
                darkBorder = Color(0xFF422732), darkText = Color(0xFFFFF1F2), darkText2 = Color(0xFFFDA4AF), darkMuted = Color(0xFF9E6E7B),
                darkAccent = Color(0xFFF472B6), darkBtn = Color(0xFFF472B6),
                chart2 = Color(0xFFE11D48), chart3 = Color(0xFF10B981), chart4 = Color(0xFFEC4899)
            )
            AppThemeId.SUNSET -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFFFFBF7), lightSubtle = Color(0xFFFEF3EA), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFF3DFCE), lightText = Color(0xFF29160A), lightText2 = Color(0xFF7C5941), lightMuted = Color(0xFFB59680),
                lightAccent = Color(0xFFEA580C), lightBtn = Color(0xFFC2410C),
                darkBg = Color(0xFF1A100A), darkSubtle = Color(0xFF24170F), darkCard = Color(0xFF2E1E14),
                darkBorder = Color(0xFF472F20), darkText = Color(0xFFFFF7ED), darkText2 = Color(0xFFFDBA74), darkMuted = Color(0xFF9E7559),
                darkAccent = Color(0xFFFB923C), darkBtn = Color(0xFFFB923C),
                chart2 = Color(0xFFEF4444), chart3 = Color(0xFF10B981), chart4 = Color(0xFFF97316)
            )
            AppThemeId.GRAPHITE -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFF8F8F9), lightSubtle = Color(0xFFEFEFF2), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFDCDCE2), lightText = Color(0xFF18181B), lightText2 = Color(0xFF52525B), lightMuted = Color(0xFFA1A1AA),
                lightAccent = Color(0xFF3F3F46), lightBtn = Color(0xFF18181B),
                darkBg = Color(0xFF141416), darkSubtle = Color(0xFF1C1C1F), darkCard = Color(0xFF242428),
                darkBorder = Color(0xFF34343B), darkText = Color(0xFFF4F4F5), darkText2 = Color(0xFFA1A1AA), darkMuted = Color(0xFF71717A),
                darkAccent = Color(0xFFD4D4D8), darkBtn = Color(0xFFE4E4E7),
                chart2 = Color(0xFFF87171), chart3 = Color(0xFF34D399), chart4 = Color(0xFF94A3B8)
            )
            AppThemeId.ARCTIC -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFF8FBFE), lightSubtle = Color(0xFFEDF5FC), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFD8E8F5), lightText = Color(0xFF0E2439), lightText2 = Color(0xFF4E6D8A), lightMuted = Color(0xFF93ADC4),
                lightAccent = Color(0xFF0369A1), lightBtn = Color(0xFF0C4A6E),
                darkBg = Color(0xFF0B141D), darkSubtle = Color(0xFF111E2B), darkCard = Color(0xFF172838),
                darkBorder = Color(0xFF253D54), darkText = Color(0xFFF0F9FF), darkText2 = Color(0xFFBAE6FD), darkMuted = Color(0xFF6B8BA6),
                darkAccent = Color(0xFF7DD3FC), darkBtn = Color(0xFF7DD3FC),
                chart2 = Color(0xFFFB7185), chart3 = Color(0xFF2DD4BF), chart4 = Color(0xFF38BDF8)
            )
            AppThemeId.MOCHA -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFFAF7F4), lightSubtle = Color(0xFFF2ECE4), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFE4D9CB), lightText = Color(0xFF261C15), lightText2 = Color(0xFF6E5849), lightMuted = Color(0xFFA69283),
                lightAccent = Color(0xFF78350F), lightBtn = Color(0xFF451A03),
                darkBg = Color(0xFF16110D), darkSubtle = Color(0xFF201914), darkCard = Color(0xFF29201A),
                darkBorder = Color(0xFF3F3229), darkText = Color(0xFFFAF5F0), darkText2 = Color(0xFFD6C2B2), darkMuted = Color(0xFF8C7768),
                darkAccent = Color(0xFFD97706), darkBtn = Color(0xFFD97706),
                chart2 = Color(0xFFEF4444), chart3 = Color(0xFF22C55E), chart4 = Color(0xFFF59E0B)
            )
            AppThemeId.EMERALD -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFF6FAF8), lightSubtle = Color(0xFFEAF3EE), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFD1E5DA), lightText = Color(0xFF0B2219), lightText2 = Color(0xFF436456), lightMuted = Color(0xFF84A193),
                lightAccent = Color(0xFF047857), lightBtn = Color(0xFF064E3B),
                darkBg = Color(0xFF071611), darkSubtle = Color(0xFF0D2119), darkCard = Color(0xFF122C22),
                darkBorder = Color(0xFF1F4738), darkText = Color(0xFFECFDF5), darkText2 = Color(0xFFA7F3D0), darkMuted = Color(0xFF5D8F7B),
                darkAccent = Color(0xFFD4AF37), darkBtn = Color(0xFF10B981),
                chart2 = Color(0xFFF87171), chart3 = Color(0xFFD4AF37), chart4 = Color(0xFF34D399)
            )
            AppThemeId.SAKURA -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFFFFAFC), lightSubtle = Color(0xFFFDF0F5), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFF5DCE6), lightText = Color(0xFF2B131D), lightText2 = Color(0xFF7D5464), lightMuted = Color(0xFFBA96A4),
                lightAccent = Color(0xFFDB2777), lightBtn = Color(0xFF9D174D),
                darkBg = Color(0xFF180E13), darkSubtle = Color(0xFF22141B), darkCard = Color(0xFF2C1B23),
                darkBorder = Color(0xFF452A37), darkText = Color(0xFFFDF2F8), darkText2 = Color(0xFFF9A8D4), darkMuted = Color(0xFF9E6B84),
                darkAccent = Color(0xFFF472B6), darkBtn = Color(0xFFF472B6),
                chart2 = Color(0xFFF43F5E), chart3 = Color(0xFF34D399), chart4 = Color(0xFFF472B6)
            )
            AppThemeId.AMETHYST -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFFAF8FE), lightSubtle = Color(0xFFF1ECFC), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFE2D8F6), lightText = Color(0xFF1E1338), lightText2 = Color(0xFF5D4C85), lightMuted = Color(0xFF9A8BBF),
                lightAccent = Color(0xFF6D28D9), lightBtn = Color(0xFF4C1D95),
                darkBg = Color(0xFF110C1E), darkSubtle = Color(0xFF19122B), darkCard = Color(0xFF211838),
                darkBorder = Color(0xFF352857), darkText = Color(0xFFF5F3FF), darkText2 = Color(0xFFC4B5FD), darkMuted = Color(0xFF7F6EA8),
                darkAccent = Color(0xFF818CF8), darkBtn = Color(0xFF818CF8),
                chart2 = Color(0xFFFB7185), chart3 = Color(0xFF34D399), chart4 = Color(0xFF818CF8)
            )
            AppThemeId.SANDSTONE -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFFDF9F4), lightSubtle = Color(0xFFF5ECE0), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFE9D8C3), lightText = Color(0xFF2B1C12), lightText2 = Color(0xFF785B47), lightMuted = Color(0xFFB39884),
                lightAccent = Color(0xFFC2410C), lightBtn = Color(0xFF7C2D12),
                darkBg = Color(0xFF18120E), darkSubtle = Color(0xFF221A14), darkCard = Color(0xFF2C221A),
                darkBorder = Color(0xFF453529), darkText = Color(0xFFFFF7ED), darkText2 = Color(0xFFFED7AA), darkMuted = Color(0xFF9C7E67),
                darkAccent = Color(0xFFFB923C), darkBtn = Color(0xFFFB923C),
                chart2 = Color(0xFFEF4444), chart3 = Color(0xFF22C55E), chart4 = Color(0xFFF97316)
            )
            AppThemeId.CYBER -> makePalette(
                id = themeId, isDark = isDark,
                lightBg = Color(0xFFF5FAFC), lightSubtle = Color(0xFFE8F4F8), lightCard = Color(0xFFFFFFFF),
                lightBorder = Color(0xFFCBE4EC), lightText = Color(0xFF0A1D24), lightText2 = Color(0xFF3E616E), lightMuted = Color(0xFF809FA9),
                lightAccent = Color(0xFF0891B2), lightBtn = Color(0xFF0E7490),
                darkBg = Color(0xFF070A0F), darkSubtle = Color(0xFF0E141E), darkCard = Color(0xFF131C2A),
                darkBorder = Color(0xFF1E2D42), darkText = Color(0xFFECFEFF), darkText2 = Color(0xFF67E8F9), darkMuted = Color(0xFF527285),
                darkAccent = Color(0xFF22D3EE), darkBtn = Color(0xFF22D3EE),
                chart2 = Color(0xFFF43F5E), chart3 = Color(0xFF10B981), chart4 = Color(0xFF22D3EE)
            )
        }
    }

    private fun makePalette(
        id: AppThemeId,
        isDark: Boolean,
        lightBg: Color,
        lightSubtle: Color,
        lightCard: Color,
        lightBorder: Color,
        lightText: Color,
        lightText2: Color,
        lightMuted: Color,
        lightAccent: Color,
        lightBtn: Color,
        darkBg: Color,
        darkSubtle: Color,
        darkCard: Color,
        darkBorder: Color,
        darkText: Color,
        darkText2: Color,
        darkMuted: Color,
        darkAccent: Color,
        darkBtn: Color,
        chart2: Color,
        chart3: Color,
        chart4: Color
    ): ClearPayColors {
        val bg = if (isDark) darkBg else lightBg
        val subtle = if (isDark) darkSubtle else lightSubtle
        val card = if (isDark) darkCard else lightCard
        val border = if (isDark) darkBorder else lightBorder
        val text1 = if (isDark) darkText else lightText
        val text2 = if (isDark) darkText2 else lightText2
        val muted = if (isDark) darkMuted else lightMuted
        val accent = if (isDark) darkAccent else lightAccent
        val btn = if (isDark) darkBtn else lightBtn
        val onBtn = if (btn.luminance() > 0.42f) Color(0xFF0B0B0A) else Color(0xFFFFFFFF)
        val onAccent = if (accent.luminance() > 0.42f) Color(0xFF0B0B0A) else Color(0xFFFFFFFF)
        val positive = if (isDark) Color(0xFF30D158) else Color(0xFF16833A)
        val negative = if (isDark) Color(0xFFFF453A) else Color(0xFFD70015)
        val warning = if (isDark) Color(0xFFFF9F0A) else Color(0xFFB25000)

        return ClearPayColors(
            themeId = id,
            isDark = isDark,
            bg = bg,
            bgSubtle = subtle,
            card = card,
            cardElevated = if (isDark) card.copy(alpha = 0.96f) else card,
            border = border,
            textPrimary = text1,
            textSecondary = text2,
            textMuted = muted,
            accent = accent,
            accentSoft = accent.copy(alpha = if (isDark) 0.22f else 0.12f),
            onAccent = onAccent,
            buttonPrimaryBg = btn,
            buttonPrimaryText = onBtn,
            buttonSecondaryBorder = border,
            navBg = if (isDark) darkSubtle else lightBg,
            navSelected = accent,
            navUnselected = muted,
            inputBg = subtle,
            inputBorder = border,
            dialogBg = card,
            positive = positive,
            positiveSoft = positive.copy(alpha = if (isDark) 0.16f else 0.10f),
            negative = negative,
            negativeSoft = negative.copy(alpha = if (isDark) 0.16f else 0.10f),
            warning = warning,
            warningSoft = warning.copy(alpha = if (isDark) 0.16f else 0.10f),
            progressTrack = border,
            progressFill = accent,
            chartIncome = positive,
            chartExpense = chart2,
            chartSavings = chart3,
            chartHours = chart4,
            chartGrid = border
        )
    }
}
