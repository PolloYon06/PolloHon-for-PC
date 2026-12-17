package mihon.desktop.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun RetroBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = RetroPalette.Window,
    textColor: Color = RetroPalette.Text,
) {
    Text(
        text = text,
        modifier = modifier
            .retroBevel(fillColor = containerColor)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        color = textColor,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.sp,
        maxLines = 1,
    )
}

@Composable
fun RetroIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    containerColor: Color = RetroPalette.Window,
    iconColor: Color = RetroPalette.Text,
) {
    Box(
        modifier = modifier
            .retroBevel(fillColor = containerColor)
            .padding(2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(11.dp),
            tint = iconColor,
        )
    }
}

object RetroIcons {
    val Play: ImageVector by lazy {
        ImageVector.Builder(
            name = "RetroPlay",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                // Pixel-art play triangle from ic_retro_play.xml
                val rects = listOf(
                    floatArrayOf(3f, 2f, 2f, 12f),
                    floatArrayOf(5f, 3f, 2f, 10f),
                    floatArrayOf(7f, 4f, 2f, 8f),
                    floatArrayOf(9f, 5f, 2f, 6f),
                    floatArrayOf(11f, 6f, 2f, 4f),
                    floatArrayOf(13f, 7f, 1f, 2f),
                )
                for ((x, y, w, h) in rects) {
                    moveTo(x, y)
                    horizontalLineToRelative(w)
                    verticalLineToRelative(h)
                    horizontalLineToRelative(-w)
                    close()
                }
            }
        }.build()
    }

    val Folder: ImageVector by lazy {
        ImageVector.Builder(
            name = "RetroFolder",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(1f, 3f)
                horizontalLineToRelative(5f)
                verticalLineToRelative(-1f)
                horizontalLineToRelative(5f)
                verticalLineToRelative(2f)
                horizontalLineToRelative(4f)
                verticalLineToRelative(9f)
                horizontalLineToRelative(-14f)
                close()
            }
        }.build()
    }

    val Bookmark: ImageVector by lazy {
        ImageVector.Builder(
            name = "RetroBookmark",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(4f, 2f)
                horizontalLineToRelative(8f)
                verticalLineToRelative(12f)
                lineToRelative(-4f, -3f)
                lineToRelative(-4f, 3f)
                close()
            }
        }.build()
    }
}
