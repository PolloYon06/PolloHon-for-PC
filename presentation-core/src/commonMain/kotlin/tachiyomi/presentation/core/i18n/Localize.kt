package tachiyomi.presentation.core.i18n

import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource as mokoStringResource

@Composable
fun stringResource(resource: StringResource): String {
    return mokoStringResource(resource)
}

@Composable
fun stringResource(resource: StringResource, vararg args: Any): String {
    return mokoStringResource(resource, *args)
}

@Composable
fun pluralStringResource(resource: PluralsResource, count: Int): String {
    return mokoStringResource(resource, count)
}

@Composable
fun pluralStringResource(resource: PluralsResource, count: Int, vararg args: Any): String {
    return mokoStringResource(resource, count, *args)
}
