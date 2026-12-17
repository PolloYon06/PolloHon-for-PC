package mihon.desktop.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class RetroBevelStyle {
    Raised,
    Sunken,
}

object RetroPalette {
    val Window = Color(0xFFC0C0C0)
    val WindowDark = Color(0xFF808080)
    val Highlight = Color(0xFFFFFFFF)
    val Light = Color(0xFFDFDFDF)
    val Shadow = Color(0xFF808080)
    val Dark = Color(0xFF000000)
    val Text = Color(0xFF000000)

    val TitleBarStart = Color(0xFF000080)
    val TitleBarEnd = Color(0xFF1084D0)
    val TitleBarText = Color(0xFFFFFFFF)

    val Teal = Color(0xFF008080)
    val Selection = Color(0xFF000080)
    val SelectionText = Color(0xFFFFFFFF)

    val BadgeUnread = Color(0xFFFFFF00)
    val BadgeText = Color(0xFF000000)
}

fun Modifier.retroBevel(
    style: RetroBevelStyle = RetroBevelStyle.Raised,
    fillColor: Color? = null,
    borderWidth: Dp = 1.dp,
    innerBorderWidth: Dp = 1.dp,
    lightColor: Color = RetroPalette.Highlight,
    highlightColor: Color = RetroPalette.Light,
    shadowColor: Color = RetroPalette.Shadow,
    darkColor: Color = RetroPalette.Dark,
): Modifier = drawBehind {
    if (fillColor != null) {
        drawRect(fillColor)
    }

    val outer = borderWidth.toPx().coerceAtLeast(0f)
    val inner = innerBorderWidth.toPx().coerceAtLeast(0f)
    if (outer <= 0f && inner <= 0f) return@drawBehind

    val outerTopLeft = if (style == RetroBevelStyle.Raised) lightColor else darkColor
    val outerBottomRight = if (style == RetroBevelStyle.Raised) darkColor else lightColor

    if (outer > 0f) {
        drawRect(outerTopLeft, Offset.Zero, Size(size.width, outer))
        drawRect(outerTopLeft, Offset.Zero, Size(outer, size.height))
        drawRect(outerBottomRight, Offset(0f, size.height - outer), Size(size.width, outer))
        drawRect(outerBottomRight, Offset(size.width - outer, 0f), Size(outer, size.height))
    }

    if (inner <= 0f || size.width <= outer * 2 || size.height <= outer * 2) return@drawBehind

    val innerTopLeft = if (style == RetroBevelStyle.Raised) highlightColor else shadowColor
    val innerBottomRight = if (style == RetroBevelStyle.Raised) shadowColor else highlightColor
    val innerWidth = (size.width - outer * 2).coerceAtLeast(0f)
    val innerHeight = (size.height - outer * 2).coerceAtLeast(0f)

    drawRect(innerTopLeft, Offset(outer, outer), Size(innerWidth, inner))
    drawRect(innerTopLeft, Offset(outer, outer), Size(inner, innerHeight))
    drawRect(innerBottomRight, Offset(outer, size.height - outer - inner), Size(innerWidth, inner))
    drawRect(innerBottomRight, Offset(size.width - outer - inner, outer), Size(inner, innerHeight))
}
