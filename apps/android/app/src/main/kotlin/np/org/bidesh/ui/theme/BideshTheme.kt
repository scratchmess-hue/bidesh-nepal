package np.org.bidesh.ui.theme

import android.content.Context
import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class AppThemeMode {
    PASSPORT_DAYLIGHT,
    MIDNIGHT_FLIGHT,
    HIGH_CONTRAST
}

object BideshColors {
    val PassportMaroon = Color(0xFF6E1423)
    val PassportMaroonDark = Color(0xFF4A0C17)
    val HimalayanSlate = Color(0xFF0F172A)
    val BrushedGold = Color(0xFFD4AF37)
    val SoftGold = Color(0xFFF3E5AB)
    val WarmParchment = Color(0xFFFAF7F2)
    val DarkSurface = Color(0xFF161B26)
    val EmeraldVerified = Color(0xFF10B981)
    val AmberCaution = Color(0xFFD97706)
    val CrimsonAlert = Color(0xFFDC2626)
}

private val LightColors = lightColorScheme(
    primary = BideshColors.PassportMaroon,
    onPrimary = Color.White,
    secondary = BideshColors.BrushedGold,
    onSecondary = BideshColors.HimalayanSlate,
    background = BideshColors.WarmParchment,
    onBackground = BideshColors.HimalayanSlate,
    surface = Color.White,
    onSurface = BideshColors.HimalayanSlate,
    surfaceVariant = Color(0xFFF1ECE3),
    onSurfaceVariant = Color(0xFF334155),
    error = BideshColors.CrimsonAlert
)

private val DarkColors = darkColorScheme(
    primary = BideshColors.BrushedGold,
    onPrimary = BideshColors.HimalayanSlate,
    secondary = BideshColors.PassportMaroon,
    onSecondary = Color.White,
    background = Color(0xFF090D16),
    onBackground = Color(0xFFF8FAFC),
    surface = BideshColors.DarkSurface,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFFCBD5E1),
    error = Color(0xFFEF4444)
)

private val HighContrastColors = lightColorScheme(
    primary = Color(0xFF4A000E),
    onPrimary = Color.White,
    secondary = Color(0xFF9A6700),
    onSecondary = Color.White,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color.Black,
    error = Color(0xFFB91C1C)
)

fun loadDevanagariFontFamily(context: Context): FontFamily {
    return try {
        val tf = Typeface.createFromAsset(context.assets, "fonts/NotoSansDevanagari.ttf")
        FontFamily(tf)
    } catch (_: Exception) {
        FontFamily.SansSerif
    }
}

@Composable
fun BideshTheme(
    themeMode: AppThemeMode,
    fontScale: Float = 1.0f,
    fontFamily: FontFamily = FontFamily.SansSerif,
    content: @Composable () -> Unit
) {
    val colors = when (themeMode) {
        AppThemeMode.PASSPORT_DAYLIGHT -> LightColors
        AppThemeMode.MIDNIGHT_FLIGHT -> DarkColors
        AppThemeMode.HIGH_CONTRAST -> HighContrastColors
    }
    val effectiveScale = if (themeMode == AppThemeMode.HIGH_CONTRAST) maxOf(fontScale, 1.15f) else fontScale
    val typography = Typography(
        headlineMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = (22 * effectiveScale).sp, lineHeight = (30 * effectiveScale).sp),
        titleLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = (18 * effectiveScale).sp, lineHeight = (26 * effectiveScale).sp),
        titleMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = (16 * effectiveScale).sp, lineHeight = (22 * effectiveScale).sp),
        bodyLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Normal, fontSize = (15 * effectiveScale).sp, lineHeight = (22 * effectiveScale).sp),
        bodyMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Normal, fontSize = (13.5f * effectiveScale).sp, lineHeight = (20 * effectiveScale).sp),
        labelLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = (13 * effectiveScale).sp)
    )

    MaterialTheme(
        colorScheme = colors,
        typography = typography,
        content = content
    )
}
