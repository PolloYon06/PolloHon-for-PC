package mihon.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.transitions.SlideTransition
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.launch
import mihon.desktop.di.DesktopInjektRegistrar
import mihon.desktop.theme.DesktopTheme
import mihon.desktop.ui.HomeScreen

fun main() {
    val appDirs = DesktopAppDirs.resolve().apply { ensureCreated() }
    val graph = createGraphFactory<DesktopGraph.Factory>().create(
        appDirs = appDirs,
        isDebugBuild = true,
    )

    // Register Injekt bridge BEFORE loading any APK extensions
    DesktopInjektRegistrar.install(graph)

    // Wire Coil3 to the app's OkHttpClient
    SingletonImageLoader.setSafe { context ->
        ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { graph.networkHelper.client }))
            }
            .build()
    }

    // Initialize DB, load installed APK extensions (dex2jar), and scan local manga directory
    graph.database
    graph.appScope.launch {
        runCatching { graph.extensionManager.loadAllInstalled() }
        runCatching { graph.localScanner.scanAndImportLocalManga() }
        runCatching {
            if (graph.getExtensionStores.get().isNotEmpty()) {
                graph.extensionManager.refreshAvailableExtensions()
            }
        }
    }

    application {
        val windowState = rememberWindowState(width = 1200.dp, height = 780.dp)
        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "PolloHon for PC",
        ) {
            DesktopTheme(graph = graph) {
                Navigator(HomeScreen()) { navigator ->
                    SlideTransition(navigator)
                }
            }
        }
    }
}
