package dev.rodip.pocketshaker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import dev.rodip.pocketshaker.resources.*
import org.jetbrains.compose.resources.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val PrintInk = Color(0xFF271C36)
val Orange = Color(0xFFF4542F)
val HeartRed = Color(0xFFC52F4A)

private val day = lightColorScheme(
    primary = Color(0xFF5935AD), onPrimary = Color.White,
    primaryContainer = Color(0xFFDED3FD), onPrimaryContainer = Color(0xFF493758),
    secondary = Color(0xFF136345), secondaryContainer = Color(0xFFD8F2E6),
    background = Color(0xFFFCFBFE), onBackground = PrintInk,
    surface = Color(0xFFFCFBFE), onSurface = PrintInk, surfaceVariant = Color(0xFFF1EEF5),
    surfaceContainer = Color(0xFFFCFBFE), surfaceContainerHigh = Color(0xFFFCFBFE),
    onSurfaceVariant = Color(0xFF70677C), outlineVariant = Color(0xFFE7E3EB), error = HeartRed
)
private val night = darkColorScheme(
    primary = Color(0xFFC9B4FF), onPrimary = Color(0xFF281443),
    primaryContainer = Color(0xFF49346B), onPrimaryContainer = Color(0xFFE7DAFF),
    secondary = Color(0xFF93E0C0), secondaryContainer = Color(0xFF153C36),
    background = Color(0xFF191521), onBackground = Color(0xFFFBF7FF),
    surface = Color(0xFF191521), onSurface = Color(0xFFFBF7FF), surfaceVariant = Color(0xFF302A3C),
    surfaceContainer = Color(0xFF292234), surfaceContainerHigh = Color(0xFF31283F),
    onSurfaceVariant = Color(0xFFBFB6CF), outlineVariant = Color(0xFF494055), error = Color(0xFFFF94A2)
)

val Paper @Composable get() = MaterialTheme.colorScheme.surface
val Ink @Composable get() = MaterialTheme.colorScheme.onSurface
val Muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val Line @Composable get() = MaterialTheme.colorScheme.outlineVariant
val Mist @Composable get() = MaterialTheme.colorScheme.surfaceVariant
val Lilac @Composable get() = MaterialTheme.colorScheme.primaryContainer
val Violet @Composable get() = MaterialTheme.colorScheme.primary
val Berry @Composable get() = MaterialTheme.colorScheme.error
val Pine @Composable get() = MaterialTheme.colorScheme.secondary
val Mint @Composable get() = MaterialTheme.colorScheme.secondaryContainer

@Composable
fun windowWidthDp() = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp().value }

private val Body = staticCompositionLocalOf<FontFamily> { FontFamily.Default }
private val Display = staticCompositionLocalOf<FontFamily> { FontFamily.Default }

@Composable
fun body(size: Int = 15, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Body.current, fontWeight = weight, fontSize = size.sp,
    lineHeight = (size * 1.33).sp, letterSpacing = (-0.13).sp
)
@Composable
fun bold(size: Int = 15) = body(size, FontWeight.SemiBold)
@Composable
fun heading(size: Int = 22) = TextStyle(
    fontFamily = Display.current, fontWeight = FontWeight.Bold, fontSize = size.sp,
    lineHeight = (size * 1.22).sp, letterSpacing = (-size * .036).sp
)

val Control = RoundedCornerShape(16.dp)

@Composable
fun ShakerTheme(content: @Composable () -> Unit) {
    val bodyFont = FontFamily(
        Font(Res.font.onest_400), Font(Res.font.onest_500, FontWeight.Medium),
        Font(Res.font.onest_600, FontWeight.SemiBold), Font(Res.font.onest_700, FontWeight.Bold)
    )
    val displayFont = FontFamily(Font(Res.font.unbounded_700, FontWeight.Bold))
    CompositionLocalProvider(Body provides bodyFont, Display provides displayFont) {
        ShakerColorsAndType(content)
    }
}

@Composable
private fun ShakerColorsAndType(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (androidx.compose.foundation.isSystemInDarkTheme()) night else day,
        typography = Typography(
            bodyLarge = body(16), bodyMedium = body(14), bodySmall = body(12),
            headlineSmall = heading(), titleLarge = heading(19), titleMedium = bold(16),
            labelLarge = bold(), labelMedium = bold(13), labelSmall = bold(12)
        ),
        content = content
    )
}

/** A single rounded stroke for the bar tools, navigation and actions. */
enum class Symbol(val path: String, solid: Boolean = false) {
    Search("M17 10a7.5 7.5 0 1 1-15 0a7.5 7.5 0 1 1 15 0M15 15.5L21.5 22"),
    Sliders("M3 7H7M12 7H21M3 17H13M18 17H21M12 7a2.5 2.5 0 1 0-5 0a2.5 2.5 0 1 0 5 0M18 17a2.5 2.5 0 1 0-5 0a2.5 2.5 0 1 0 5 0"),
    Cocktail("M3 4H21L12 14ZM12 14V21M7 21H17M7 8H17M15 10L20 2"),
    Bottles("M3 21V12Q3 10 5 9V3H9V9Q11 10 11 12V21ZM3 14H11M3 18H11M15 21V14L14 12V11L16 9V5H19V9L21 11V12L20 14V21ZM15 16H20M5 6H9"),
    Heart("M12 21C9 18.5 2 14 2 8.5C2 2.5 9 1.5 12 6C15 1.5 22 2.5 22 8.5C22 14 15 18.5 12 21Z"),
    Saved(Heart.path, true),
    Bag("M5 7H19L21 20Q21 22 19 22H5Q3 22 3 20ZM8 10V6A4 4 0 1 1 16 6V10"),
    Book("M12 6C10 4 6 3.5 2 4.5V19C5 18 10 18.5 12 20C14 18.5 19 18 22 19V4.5C18 3.5 14 4 12 6V20M5.5 9L8.5 9.5M15.5 9.5L18.5 9M5.5 13L8.5 13.5"),
    Dice("M4 5L15 2Q18 1.2 19 4.3L22 15Q22.8 18 19.7 19L9 22Q6 22.8 5 19.7L2 9Q1.2 6 4 5ZM7.3 8.9H7.4M15.1 6.7H15.2M12 12H12.1M8.9 17.1H9M16.7 15.1H16.8"),
    Star("M12 1L15.4 8L23 9.3L17.6 14.6L18.8 22L12 18.4L5.2 22L6.4 14.6L1 9.3L8.6 8Z", true),
    Left("M20 12H4M11 5L4 12L11 19"),
    Right("M9 5L16 12L9 19"),
    Down("M5 9L12 16L19 9"),
    Plus("M5 12H19M12 5V19"),
    Minus("M5 12H19"),
    Close("M6 6L18 18M6 18L18 6"),
    Check("M4 12L9.5 17.5L20 6.5"),
    Edit("M3 21L4.5 15L17.5 2Q19 1 21.5 4Q23 5.5 21.5 7L9 19.5ZM15 5L19 9M14 21H22"),
    Sort("M7 4V20L3 16M7 20L11 16M17 20V4L13 8M17 4L21 8"),
    Share("M10 14L18 6M11 5H19V13M7 6H5Q3 6 3 8V19Q3 21 5 21H16Q18 21 18 19V17"),
    Send("M9 11L16 6M9 13L16 18M9 12a3.3 3.3 0 1 1-6.6 0a3.3 3.3 0 1 1 6.6 0M22 5a3 3 0 1 1-6 0a3 3 0 1 1 6 0M22 19a3 3 0 1 1-6 0a3 3 0 1 1 6 0"),
    Trash("M3 6H21M9 6V3H15V6M5 6L6 20Q6 21 8 21H16Q18 21 18 20L19 6M10 10V17M14 10V17"),
    List("M9 6H21M9 12H21M9 18H21M3 6H4M3 12H4M3 18H4"),
    Cup("M6 21H18L20 5H4ZM5 11Q9 9 12 11T19 11M14 14L18 2H22"),
    Clock("M22 12a10 10 0 1 1-20 0a10 10 0 1 1 20 0M12 6V12L16 14"),
    Info("M22 12a10 10 0 1 1-20 0a10 10 0 1 1 20 0M12 11V17M12 7H12.1");

    val vector by lazy {
        val ink = SolidColor(Color.Black)
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = PathParser().parsePathString(path).toNodes(),
            fill = if (solid) ink else null,
            stroke = if (solid) null else ink,
            strokeLineWidth = if (this == Dice) 2.1f else 1.85f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
        ).build()
    }
}

@Composable
fun Glyph(
    icon: Symbol,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    size: Dp = 22.dp,
    description: String? = null,
) {
    Icon(icon.vector, contentDescription = description, modifier = modifier.size(size), tint = color)
}

@Composable
fun Action(
    icon: Symbol, label: String, modifier: Modifier = Modifier,
    color: Color = Ink, background: Color = Color.Transparent, size: Dp = 22.dp,
    enabled: Boolean = true, onClick: () -> Unit
) {
    IconButton(onClick, modifier.size(48.dp), enabled = enabled) {
        Box(Modifier.background(background, CircleShape).padding(9.dp)) {
            Glyph(icon, color = if (enabled) color else color.copy(.35f), size = size, description = label)
        }
    }
}
