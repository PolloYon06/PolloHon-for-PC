package mihon.desktop.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import mihon.desktop.DesktopGraph
import tachiyomi.presentation.core.util.collectAsState

val LocalDesktopGraph = staticCompositionLocalOf<DesktopGraph> {
    error("LocalDesktopGraph not provided")
}

@Composable
fun DesktopTheme(
    graph: DesktopGraph,
    content: @Composable () -> Unit,
) {
    val uiPrefs = graph.uiPreferences
    val themeMode by uiPrefs.themeMode.collectAsState()
    val isClassicWeb by uiPrefs.classicWebMode.collectAsState()
    val isAmoled by uiPrefs.themeDarkAmoled.collectAsState()
    val systemDark = isSystemInDarkTheme()

    val isDark = when (themeMode) {
        DesktopThemeMode.SYSTEM -> systemDark
        DesktopThemeMode.DARK -> true
        DesktopThemeMode.LIGHT -> false
    }

    val baseScheme = if (isClassicWeb) {
        if (isDark) RetroDarkScheme else RetroLightScheme
    } else {
        if (isDark) DefaultDarkScheme else DefaultLightScheme
    }

    val scheme = if (isDark && isAmoled && !isClassicWeb) {
        baseScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            onBackground = Color.White,
            onSurface = Color.White,
        )
    } else {
        baseScheme
    }

    CompositionLocalProvider(LocalDesktopGraph provides graph) {
        MaterialTheme(
            colorScheme = scheme,
            typography = remember(isClassicWeb) { if (isClassicWeb) classicWebTypography else Typography() },
            shapes = remember(isClassicWeb) { if (isClassicWeb) classicWebShapes else Shapes() },
        ) {
            if (!isClassicWeb) {
                content()
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(scheme.background)
                        .classicWebFrame(scheme = scheme, isDark = isDark),
                ) {
                    content()
                }
            }
        }
    }
}

private val classicWebTypography: Typography = Typography().let { base ->
    val mono = FontFamily.Monospace
    base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = mono),
        displayMedium = base.displayMedium.copy(fontFamily = mono),
        displaySmall = base.displaySmall.copy(fontFamily = mono),
        headlineLarge = base.headlineLarge.copy(fontFamily = mono),
        headlineMedium = base.headlineMedium.copy(fontFamily = mono),
        headlineSmall = base.headlineSmall.copy(fontFamily = mono),
        titleLarge = base.titleLarge.copy(fontFamily = mono),
        titleMedium = base.titleMedium.copy(fontFamily = mono),
        titleSmall = base.titleSmall.copy(fontFamily = mono),
        labelLarge = base.labelLarge.copy(fontFamily = mono),
        labelMedium = base.labelMedium.copy(fontFamily = mono),
        labelSmall = base.labelSmall.copy(fontFamily = mono),
    )
}

private val classicWebShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(2.dp),
    large = RoundedCornerShape(2.dp),
    extraLarge = RoundedCornerShape(2.dp),
)

private fun Modifier.classicWebFrame(scheme: ColorScheme, isDark: Boolean): Modifier = drawWithContent {
    drawContent()

    val scanlineColor = if (isDark) Color.White.copy(alpha = 0.02f) else Color.Black.copy(alpha = 0.025f)
    val lineHeight = 1.dp.toPx()
    val lineSpacing = 3.dp.toPx()
    var y = 0f
    while (y < size.height) {
        drawRect(
            color = scanlineColor,
            topLeft = Offset(0f, y),
            size = Size(size.width, lineHeight),
        )
        y += lineSpacing
    }

    val frameWidth = 1.dp.toPx()
    drawRect(
        color = scheme.outline.copy(alpha = 0.45f),
        topLeft = Offset(frameWidth / 2, frameWidth / 2),
        size = Size(size.width - frameWidth, size.height - frameWidth),
        style = Stroke(width = frameWidth),
    )
}

private val RetroDarkScheme = darkColorScheme(
    primary = Color(0xFF9BCBC3),
    onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF174E47),
    onPrimaryContainer = Color(0xFFB8E5DC),
    inversePrimary = Color(0xFF006A60),
    secondary = Color(0xFFAFC6DF),
    onSecondary = Color(0xFF19334B),
    secondaryContainer = Color(0xFF304A63),
    onSecondaryContainer = Color(0xFFD1E4FF),
    tertiary = Color(0xFFD5C28D),
    onTertiary = Color(0xFF392F14),
    tertiaryContainer = Color(0xFF514527),
    onTertiaryContainer = Color(0xFFF2E0AA),
    background = Color(0xFF252B2C),
    onBackground = Color(0xFFE0E4E1),
    surface = Color(0xFF292F30),
    onSurface = Color(0xFFE0E4E1),
    surfaceVariant = Color(0xFF394243),
    onSurfaceVariant = Color(0xFFC3D0CE),
    surfaceTint = Color(0xFF9BCBC3),
    inverseSurface = Color(0xFFE0E4E1),
    inverseOnSurface = Color(0xFF252B2C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF869795),
    outlineVariant = Color(0xFF4C5A59),
    surfaceContainerLowest = Color(0xFF202526),
    surfaceContainerLow = Color(0xFF2D3435),
    surfaceContainer = Color(0xFF333A3B),
    surfaceContainerHigh = Color(0xFF3A4243),
    surfaceContainerHighest = Color(0xFF424A4B),
)

private val RetroLightScheme = lightColorScheme(
    primary = Color(0xFF00665D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB8E5DC),
    onPrimaryContainer = Color(0xFF00201C),
    inversePrimary = Color(0xFF9BCBC3),
    secondary = Color(0xFF405A73),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD1E4FF),
    onSecondaryContainer = Color(0xFF101F32),
    tertiary = Color(0xFF6D5D30),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF2E0AA),
    onTertiaryContainer = Color(0xFF241A00),
    background = Color(0xFFD6D5D0),
    onBackground = Color(0xFF202627),
    surface = Color(0xFFF3F0E8),
    onSurface = Color(0xFF202627),
    surfaceVariant = Color(0xFFE4E1D8),
    onSurfaceVariant = Color(0xFF414B49),
    surfaceTint = Color(0xFF00665D),
    inverseSurface = Color(0xFF303637),
    inverseOnSurface = Color(0xFFF0F1EC),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF707A78),
    outlineVariant = Color(0xFFBFC8C5),
    surfaceContainerLowest = Color(0xFFF7F5EF),
    surfaceContainerLow = Color(0xFFECEAE3),
    surfaceContainer = Color(0xFFE4E1D8),
    surfaceContainerHigh = Color(0xFFDEDDD6),
    surfaceContainerHighest = Color(0xFFD8D8D2),
)

private val DefaultDarkScheme = darkColorScheme()
private val DefaultLightScheme = lightColorScheme()
