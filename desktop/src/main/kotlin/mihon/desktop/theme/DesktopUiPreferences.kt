package mihon.desktop.theme

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum

enum class DesktopThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

enum class DesktopReaderMode(val label: String) {
    PAGED_LTR("Paged (Left to Right)"),
    PAGED_RTL("Paged (Right to Left)"),
    WEBTOON("Webtoon (Vertical)"),
}

@Inject
@SingleIn(AppScope::class)
class DesktopUiPreferences(
    preferenceStore: PreferenceStore,
) {
    val themeMode: Preference<DesktopThemeMode> =
        preferenceStore.getEnum("pref_desktop_theme_mode", DesktopThemeMode.DARK)

    val classicWebMode: Preference<Boolean> =
        preferenceStore.getBoolean("pref_classic_web_mode", true)

    val themeDarkAmoled: Preference<Boolean> =
        preferenceStore.getBoolean("pref_theme_dark_amoled_key", false)

    val gridColumns: Preference<Int> =
        preferenceStore.getInt("pref_desktop_grid_columns", 5)

    val defaultReaderMode: Preference<DesktopReaderMode> =
        preferenceStore.getEnum("pref_desktop_reader_mode", DesktopReaderMode.PAGED_LTR)
}
