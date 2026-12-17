package tachiyomi.presentation.core.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
) {
    // Desktop back/escape handling is managed at the Window/Navigator level.
}

actual fun Modifier.platformSystemGestureExclusion(): Modifier = this

@Composable
actual fun isPlatformImeVisible(): Boolean = false
