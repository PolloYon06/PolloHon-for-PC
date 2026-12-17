package tachiyomi.presentation.core.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
expect fun PlatformBackHandler(
    enabled: Boolean = true,
    onBack: () -> Unit,
)

expect fun Modifier.platformSystemGestureExclusion(): Modifier

@Composable
expect fun isPlatformImeVisible(): Boolean
