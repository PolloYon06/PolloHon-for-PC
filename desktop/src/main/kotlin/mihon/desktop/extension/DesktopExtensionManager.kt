package mihon.desktop.extension

import com.googlecode.d2j.dex.Dex2jar
import com.googlecode.d2j.reader.MultiDexFileReader
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.data.extension.service.ExtensionStoreService
import mihon.desktop.DesktopAppDirs
import mihon.desktop.DesktopSourceManager
import mihon.domain.extension.interactor.GetExtensionStores
import net.dongliu.apk.parser.ApkFile
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.net.URL
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap

data class DesktopLoadedExtension(
    val pkgName: String,
    val name: String,
    val versionName: String,
    val versionCode: Long,
    val lang: String,
    val isNsfw: Boolean,
    val apkFile: File,
    val sources: List<Source>,
    val loadError: String? = null,
)

@Inject
@SingleIn(AppScope::class)
class DesktopExtensionManager(
    private val appDirs: DesktopAppDirs,
    private val networkHelper: NetworkHelper,
    private val extensionStoreService: ExtensionStoreService,
    private val getExtensionStores: GetExtensionStores,
    private val desktopSourceManager: DesktopSourceManager,
) {
    private val extensionsDir: File get() = appDirs.dataDir.resolve("extensions").toFile().apply { mkdirs() }
    private val dexCacheDir: File get() = appDirs.cacheDir.resolve("dex2jar").toFile().apply { mkdirs() }

    private val classLoaders = ConcurrentHashMap<String, URLClassLoader>()

    private val _installedExtensions = MutableStateFlow<List<DesktopLoadedExtension>>(emptyList())
    val installedExtensions: StateFlow<List<DesktopLoadedExtension>> = _installedExtensions.asStateFlow()

    private val _availableExtensions = MutableStateFlow<List<Extension.Available>>(emptyList())
    val availableExtensions: StateFlow<List<Extension.Available>> = _availableExtensions.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    /**
     * Scans installed APK files in the extensions directory, transpiles via dex2jar if not yet
     * cached, instantiates `Source` / `SourceFactory` classes, and updates `DesktopSourceManager`.
     */
    suspend fun loadAllInstalled(): List<DesktopLoadedExtension> = withContext(Dispatchers.IO) {
        val apkFiles = extensionsDir.listFiles { f -> f.isFile && f.extension.equals("apk", ignoreCase = true) }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()

        val loaded = apkFiles.mapNotNull { apk ->
            loadSingleApk(apk)
        }
        _installedExtensions.value = loaded
        desktopSourceManager.setLoadedSources(loaded.flatMap { it.sources })
        loaded
    }

    /**
     * Fetches available extensions across all configured `ExtensionStore` repositories.
     */
    suspend fun refreshAvailableExtensions(): Result<List<Extension.Available>> = withContext(Dispatchers.IO) {
        _isRefreshing.value = true
        try {
            val stores = getExtensionStores.get()
            val all = mutableListOf<Extension.Available>()
            var lastError: Throwable? = null
            for (store in stores) {
                extensionStoreService.getExtensions(store)
                    .onSuccess { list -> all += list }
                    .onFailure { err -> lastError = err }
            }
            val sorted = all.sortedWith(compareBy<Extension.Available> { it.lang }.thenBy { it.name.lowercase() })
            _availableExtensions.value = sorted
            val err = lastError
            if (sorted.isEmpty() && err != null) {
                Result.failure(err)
            } else {
                Result.success(sorted)
            }
        } finally {
            _isRefreshing.value = false
        }
    }

    /**
     * Downloads an `Extension.Available` `.apk`, transpiles it via `dex2jar`, and loads its sources.
     */
    suspend fun installFromStore(ext: Extension.Available): Result<DesktopLoadedExtension> =
        withContext(Dispatchers.IO) {
            runCatching {
                val response = networkHelper.client.newCall(GET(ext.apkUrl)).awaitSuccess()
                val tmpApk = File(extensionsDir, "${ext.pkgName}.apk.part")
                response.body.byteStream().use { input ->
                    tmpApk.outputStream().use { output -> input.copyTo(output) }
                }
                val targetApk = File(extensionsDir, "${ext.pkgName}.apk")
                closeClassLoader(ext.pkgName)
                Files.move(tmpApk.toPath(), targetApk.toPath(), StandardCopyOption.REPLACE_EXISTING)

                val loaded = loadSingleApk(targetApk)
                    ?: error("APK could not be parsed as a Mihon extension")
                if (loaded.loadError != null) {
                    error(loaded.loadError)
                }
                reloadRegistryWith(loaded)
                loaded
            }
        }

    /**
     * Copies a local `.apk` file into the extensions folder, transpiles it, and loads its sources.
     */
    suspend fun installLocalApk(sourceApk: File): Result<DesktopLoadedExtension> = withContext(Dispatchers.IO) {
        runCatching {
            require(sourceApk.isFile && sourceApk.exists()) { "APK file not found: ${sourceApk.absolutePath}" }
            val meta = ApkFile(sourceApk).use { it.apkMeta }
            val pkgName = meta.packageName ?: sourceApk.nameWithoutExtension
            val targetApk = File(extensionsDir, "$pkgName.apk")
            closeClassLoader(pkgName)
            Files.copy(sourceApk.toPath(), targetApk.toPath(), StandardCopyOption.REPLACE_EXISTING)

            val loaded = loadSingleApk(targetApk)
                ?: error("APK is not a valid Mihon extension")
            if (loaded.loadError != null) {
                error(loaded.loadError)
            }
            reloadRegistryWith(loaded)
            loaded
        }
    }

    suspend fun uninstall(pkgName: String) = withContext(Dispatchers.IO) {
        closeClassLoader(pkgName)
        val current = _installedExtensions.value.filterNot { it.pkgName == pkgName }
        _installedExtensions.value = current
        desktopSourceManager.setLoadedSources(current.flatMap { it.sources })

        File(extensionsDir, "$pkgName.apk").delete()
        dexCacheDir.listFiles { f -> f.name.startsWith("$pkgName-") }?.forEach { it.delete() }
    }

    private fun reloadRegistryWith(updated: DesktopLoadedExtension) {
        val list = _installedExtensions.value.filterNot { it.pkgName == updated.pkgName } + updated
        val sorted = list.sortedBy { it.name.lowercase() }
        _installedExtensions.value = sorted
        desktopSourceManager.setLoadedSources(sorted.flatMap { it.sources })
    }

    private fun closeClassLoader(pkgName: String) {
        classLoaders.remove(pkgName)?.let { runCatching { it.close() } }
    }

    private fun loadSingleApk(apkFile: File): DesktopLoadedExtension? {
        return try {
            val (pkgName, extName, versionName, versionCode, isNsfw, sourceClassSpec) =
                ApkFile(apkFile).use { parsed ->
                    val meta = parsed.apkMeta
                    val manifestDoc = Jsoup.parse(parsed.manifestXml, "", Parser.xmlParser())
                    val metaTags = manifestDoc.select("meta-data").associate { el ->
                        val k = el.attr("android:name").ifBlank { el.attr("name") }
                        val v = el.attr("android:value").ifBlank { el.attr("value") }
                        k to v
                    }
                    val hasExtFeature = manifestDoc.select("uses-feature").any { el ->
                        val n = el.attr("android:name").ifBlank { el.attr("name") }
                        n == EXTENSION_FEATURE
                    }
                    val classes = metaTags[METADATA_SOURCE_CLASS]
                    if (!hasExtFeature && classes.isNullOrBlank()) {
                        return null
                    }
                    val cleanName = (meta.label ?: meta.packageName)
                        .removePrefix("Tachiyomi: ")
                        .removePrefix("Mihon: ")
                        .trim()
                    val nsfw = metaTags[METADATA_NSFW] == "1"
                    ManifestMetadata(
                        pkgName = meta.packageName,
                        name = cleanName,
                        versionName = meta.versionName ?: "1.0",
                        versionCode = meta.versionCode ?: 1L,
                        isNsfw = nsfw,
                        sourceClasses = classes.orEmpty(),
                    )
                }

            if (sourceClassSpec.isBlank()) {
                return DesktopLoadedExtension(
                    pkgName = pkgName,
                    name = extName,
                    versionName = versionName,
                    versionCode = versionCode,
                    lang = "",
                    isNsfw = isNsfw,
                    apkFile = apkFile,
                    sources = emptyList(),
                    loadError = "Missing $METADATA_SOURCE_CLASS in AndroidManifest.xml",
                )
            }

            val jarFile = ensureTranspiledJar(apkFile, pkgName, versionCode)
            closeClassLoader(pkgName)
            val loader = ChildFirstExtensionClassLoader(
                urls = arrayOf(jarFile.toURI().toURL()),
                parent = this::class.java.classLoader,
            )
            classLoaders[pkgName] = loader

            val classNames = sourceClassSpec.split(";")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { cls -> if (cls.startsWith(".")) "$pkgName$cls" else cls }

            val loadedSources = mutableListOf<Source>()
            for (className in classNames) {
                val instance = Class.forName(className, false, loader)
                    .getDeclaredConstructor()
                    .newInstance()
                when (instance) {
                    is Source -> loadedSources += instance
                    is SourceFactory -> loadedSources += instance.createSources()
                    else -> error("Unexpected extension class type: ${instance.javaClass.name}")
                }
            }

            val langs = loadedSources.map { it.lang }.toSet()
            val lang = when (langs.size) {
                0 -> ""
                1 -> langs.first()
                else -> "all"
            }

            DesktopLoadedExtension(
                pkgName = pkgName,
                name = extName,
                versionName = versionName,
                versionCode = versionCode,
                lang = lang,
                isNsfw = isNsfw,
                apkFile = apkFile,
                sources = loadedSources,
            )
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e) { "Failed to load extension APK: ${apkFile.name}" }
            DesktopLoadedExtension(
                pkgName = apkFile.nameWithoutExtension,
                name = apkFile.nameWithoutExtension,
                versionName = "?",
                versionCode = 0L,
                lang = "",
                isNsfw = false,
                apkFile = apkFile,
                sources = emptyList(),
                loadError = "${e::class.simpleName}: ${e.message}",
            )
        }
    }

    private fun ensureTranspiledJar(apkFile: File, pkgName: String, versionCode: Long): File {
        val targetJar = File(dexCacheDir, "$pkgName-$versionCode-${apkFile.lastModified()}.jar")
        if (targetJar.isFile && targetJar.length() > 0L) {
            return targetJar
        }

        // Remove older cached jars for this package
        dexCacheDir.listFiles { f -> f.name.startsWith("$pkgName-") }?.forEach { it.delete() }

        val tmpJar = File(dexCacheDir, "${targetJar.name}.tmp")
        val reader = MultiDexFileReader.open(apkFile.readBytes())
        Dex2jar.from(reader)
            .reUseReg(false)
            .topoLogicalSort()
            .skipDebug(true)
            .optimizeSynchronized(false)
            .noCode(false)
            .to(tmpJar.toPath())

        Files.move(tmpJar.toPath(), targetJar.toPath(), StandardCopyOption.REPLACE_EXISTING)
        return targetJar
    }

    private data class ManifestMetadata(
        val pkgName: String,
        val name: String,
        val versionName: String,
        val versionCode: Long,
        val isNsfw: Boolean,
        val sourceClasses: String,
    )

    companion object {
        private const val EXTENSION_FEATURE = "tachiyomi.extension"
        private const val METADATA_SOURCE_CLASS = "tachiyomi.extension.class"
        private const val METADATA_NSFW = "tachiyomi.extension.nsfw"
    }
}

/**
 * Child-first classloader for transpiled extension JARs, delegating host/shared API packages
 * to the application classloader so `Source`, `OkHttpClient`, `Injekt`, and Android shims
 * share identical class definitions with the host.
 */
private class ChildFirstExtensionClassLoader(
    urls: Array<URL>,
    parent: ClassLoader,
) : URLClassLoader(urls, parent) {

    override fun loadClass(name: String, resolve: Boolean): Class<*> {
        synchronized(getClassLoadingLock(name)) {
            findLoadedClass(name)?.let {
                if (resolve) resolveClass(it)
                return it
            }

            if (HOST_FIRST_PREFIXES.any { name.startsWith(it) }) {
                return super.loadClass(name, resolve)
            }

            return try {
                val found = findClass(name)
                if (resolve) resolveClass(found)
                found
            } catch (_: ClassNotFoundException) {
                super.loadClass(name, resolve)
            }
        }
    }

    companion object {
        private val HOST_FIRST_PREFIXES = listOf(
            "java.",
            "javax.",
            "jdk.",
            "sun.",
            "kotlin.",
            "kotlinx.",
            "android.",
            "androidx.preference.",
            "androidx.compose.runtime.",
            "eu.kanade.tachiyomi.source.",
            "eu.kanade.tachiyomi.network.",
            "eu.kanade.tachiyomi.util.",
            "okhttp3.",
            "okio.",
            "org.jsoup.",
            "rx.",
            "uy.kohesive.injekt.",
            "nl.adaptivity.xmlutil.",
        )
    }
}
