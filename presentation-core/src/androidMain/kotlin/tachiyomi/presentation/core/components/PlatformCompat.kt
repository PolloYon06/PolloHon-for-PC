package tachiyomi.presentation.core.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
) {
    BackHandler(enabled = enabled, onBack = onBack)
}

actual fun Modifier.platformSystemGestureExclusion(): Modifier = systemGestureExclusion()

@OptIn(ExperimentalLayoutApi::class)
@Composable
actual fun isPlatformImeVisible(): Boolean = WindowInsets.isImeVisible
