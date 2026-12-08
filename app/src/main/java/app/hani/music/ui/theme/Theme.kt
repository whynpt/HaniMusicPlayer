package app.hani.music.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

internal enum class MusicPalette(
    val label: String,
    background: Long,
    panel: Long,
    text: Long,
    primary: Long,
    accent: Long,
    val isDark: Boolean = false
) {
    WarmWhite("暖白 × 墨绿", 0xFFF8F7F1, 0xFFFFFEFA, 0xFF232923, 0xFF344D3A, 0xFFDCE6CC),
    TwilightBlue("暮蓝 × 琥珀", 0xFFF2F3FB, 0xFFFAFAFF, 0xFF202338, 0xFF3C4D9A, 0xFFFFC477),
    DeepMoss("深苔 × 浅叶", 0xFF20231F, 0xFF282C26, 0xFFF4F3E8, 0xFFC2D8AA, 0xFFDCE6CC, true),
    NightBlue("夜蓝 × 琥珀", 0xFF141726, 0xFF1E2237, 0xFFF3F2FD, 0xFFC2CCFF, 0xFFFFC477, true),
    CreamClay("奶油 × 陶土", 0xFFFFF5E8, 0xFFFFFCF7, 0xFF38241F, 0xFF8E3F30, 0xFFEDAA87),
    SeaSalt("海盐 × 青蓝", 0xFFEFF8F7, 0xFFFBFEFD, 0xFF18383A, 0xFF14646C, 0xFF80CFC5),
    MistPink("雾粉 × 酒红", 0xFFFCF0F3, 0xFFFFF9FB, 0xFF3D2431, 0xFF843A58, 0xFFE8ABBA),
    OatCaramel("燕麦 × 焦糖", 0xFFF6F0E5, 0xFFFFFDF6, 0xFF392E26, 0xFF7B4C2B, 0xFFDDB47C),
    MoonWisteria("月白 × 藤紫", 0xFFF5F1FA, 0xFFFCF9FF, 0xFF2F2541, 0xFF614485, 0xFFC8ABE4),
    GraphiteIce("石墨 × 冰蓝", 0xFF161A20, 0xFF222831, 0xFFEBF2F7, 0xFFA1C9EE, 0xFFC4E9E8, true);

    val swatches = listOf(Color(background), Color(panel), Color(text), Color(primary), Color(accent))
    val colorScheme = createPaletteScheme(
        Color(background), Color(panel), Color(text), Color(primary), Color(accent), isDark
    )

    companion object {
        fun forSystem(isDark: Boolean): MusicPalette = if (isDark) DeepMoss else WarmWhite
    }
}

private fun createPaletteScheme(
    background: Color,
    panel: Color,
    text: Color,
    primary: Color,
    accent: Color,
    isDark: Boolean
): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    val onPrimary = contentColorFor(primary)
    val muted = lerp(text, panel, 0.24f)
    val selection = lerp(panel, accent, if (isDark) 0.16f else 0.55f)
    val player = lerp(primary, Color.Black, if (isDark) 0.72f else 0.24f)

    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = lerp(panel, primary, 0.14f),
        onPrimaryContainer = text,
        inversePrimary = accent,
        secondary = primary,
        onSecondary = onPrimary,
        secondaryContainer = selection,
        onSecondaryContainer = text,
        tertiary = primary,
        onTertiary = onPrimary,
        tertiaryContainer = accent,
        onTertiaryContainer = contentColorFor(accent),
        background = background,
        onBackground = text,
        surface = panel,
        onSurface = text,
        surfaceVariant = lerp(panel, text, 0.08f),
        onSurfaceVariant = muted,
        surfaceTint = primary,
        inverseSurface = player,
        inverseOnSurface = Color.White,
        outline = lerp(panel, text, 0.56f),
        outlineVariant = lerp(panel, text, 0.16f),
        surfaceBright = lerp(panel, Color.White, if (isDark) 0.08f else 0.16f),
        surfaceDim = lerp(panel, Color.Black, 0.08f),
        surfaceContainerLowest = background,
        surfaceContainerLow = panel,
        surfaceContainer = lerp(panel, text, 0.03f),
        surfaceContainerHigh = lerp(panel, text, 0.05f),
        surfaceContainerHighest = lerp(panel, text, 0.08f)
    )
}

private fun contentColorFor(background: Color): Color =
    if (background.luminance() > 0.179f) Color.Black else Color.White

@Composable
internal fun LocalMusicTheme(palette: MusicPalette, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = palette.colorScheme, typography = MusicTypography, content = content)
}

private val MusicTypography = Typography(
    headlineLarge = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, letterSpacing = 0.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp)
)
