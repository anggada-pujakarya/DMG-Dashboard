package net.pujakarya.dmgdashboard.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Neutral {
    val Canvas = Color(0xFFF8FAFC)
    val Surface = Color(0xFFFFFFFF)
    val Border = Color(0xFFE2E8F0)
    val Text = Color(0xFF0F172A)
    val TextSecondary = Color(0xFF475569)
    val TextMuted = Color(0xFF64748B)
    val Track = Color(0xFFF1F5F9)
}

/** Creator identity palettes. Text colors are dark enough for WCAG AA on the pastel containers. */
@Immutable
data class CreatorPalette(
    val container: Color,
    val containerStrong: Color,
    val accent: Color,
    val strong: Color,
    val onContainer: Color,
    val series: List<Color>,
)

val DedyPalette = CreatorPalette(
    container = Color(0xFFEBF2FF),
    containerStrong = Color(0xFFDCE8FF),
    accent = Color(0xFF4F7DF3),
    strong = Color(0xFF2B50B8),
    onContainer = Color(0xFF102454),
    series = listOf(Color(0xFF2B50B8), Color(0xFF4F7DF3), Color(0xFF8DAEF8), Color(0xFFBFD2FB), Color(0xFF6B7FA8), Color(0xFFCBD5E1), Color(0xFF94A3B8)),
)

val AnyaPalette = CreatorPalette(
    container = Color(0xFFFCEBF2),
    containerStrong = Color(0xFFF8DCE8),
    accent = Color(0xFFC44D7D),
    strong = Color(0xFF8C2350),
    onContainer = Color(0xFF4A102B),
    series = listOf(Color(0xFF8C2350), Color(0xFFC44D7D), Color(0xFFE38BB0), Color(0xFFF3C3D7), Color(0xFFA0607C), Color(0xFFCBD5E1), Color(0xFF94A3B8)),
)

fun paletteFor(key: String?): CreatorPalette = if (key == "ANYA") AnyaPalette else DedyPalette

object StatusColors {
    val PublishedBg = Color(0xFFDCFCE7); val PublishedFg = Color(0xFF166534)
    val AdaptedBg = Color(0xFFFEF3C7); val AdaptedFg = Color(0xFF92400E)
    val RejectedBg = Color(0xFFFFE4E6); val RejectedFg = Color(0xFF9F1239)
    val PendingBg = Color(0xFFF1F5F9); val PendingFg = Color(0xFF334155)
    val PaidBg = Color(0xFFF3E8FF); val PaidFg = Color(0xFF6B21A8)
    val OrganicBg = Color(0xFFE0F2FE); val OrganicFg = Color(0xFF075985)
    val TopBg = Color(0xFFDCFCE7); val TopFg = Color(0xFF166534)
    val BottomBg = Color(0xFFFFE4E6); val BottomFg = Color(0xFF9F1239)
    val WarnBg = Color(0xFFFFF7ED); val WarnFg = Color(0xFF9A3412)
}

private val Sans = FontFamily.SansSerif

/** Tabular figures so numbers line up in tables and KPI tiles. */
val Numeric = TextStyle(fontFamily = Sans, fontFeatureSettings = "tnum")

private val AppTypography = Typography(
    headlineSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = Sans, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp),
)

private val AppColors = lightColorScheme(
    primary = Color(0xFF1E3A8A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFF8C2350),
    onSecondary = Color.White,
    background = Neutral.Canvas,
    onBackground = Neutral.Text,
    surface = Neutral.Surface,
    onSurface = Neutral.Text,
    surfaceVariant = Neutral.Track,
    onSurfaceVariant = Neutral.TextSecondary,
    surfaceContainer = Neutral.Surface,
    surfaceContainerLow = Neutral.Canvas,
    surfaceContainerHigh = Color(0xFFF1F5F9),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Neutral.Border,
    error = Color(0xFFB91C1C),
)

@Composable
fun DmgTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColors, typography = AppTypography, content = content)
}
