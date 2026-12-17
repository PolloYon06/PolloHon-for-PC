package mihon.desktop

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.JavaScriptEngine
import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import mihon.core.metro.AppCoroutineScope
import mihon.core.metro.IsDebugBuild
import mihon.desktop.extension.DesktopExtensionManager
import mihon.desktop.local.DesktopLocalScanner
import mihon.desktop.theme.DesktopUiPreferences
import mihon.domain.extension.interactor.AddExtensionStore
import mihon.domain.extension.interactor.GetExtensionStores
import mihon.domain.extension.interactor.RemoveExtensionStore
import nl.adaptivity.xmlutil.XmlDeclMode
import nl.adaptivity.xmlutil.core.XmlVersion
import nl.adaptivity.xmlutil.serialization.XML
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.storage.FolderProvider
import tachiyomi.data.Database
import tachiyomi.domain.category.interactor.CreateCategoryWithName
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.UpdateChapter
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.RemoveHistory
import tachiyomi.domain.history.interactor.UpsertHistory
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetMangaWithChapters
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.domain.updates.interactor.GetUpdates

@DependencyGraph(
    scope = AppScope::class,
    bindingContainers = [DesktopBindings::class],
)
interface DesktopGraph {
    val appDirs: DesktopAppDirs

    @AppCoroutineScope
    val appScope: CoroutineScope

    val json: Json
    val xml: XML
    val protoBuf: ProtoBuf

    val preferenceStore: PreferenceStore
    val uiPreferences: DesktopUiPreferences
    val folderProvider: FolderProvider
    val storageManager: StorageManager
    val database: Database
    val networkHelper: NetworkHelper
    val javaScriptEngine: JavaScriptEngine
    val sourceManager: SourceManager
    val desktopSourceManager: DesktopSourceManager
    val extensionManager: DesktopExtensionManager
    val localScanner: DesktopLocalScanner

    val mangaRepository: MangaRepository
    val chapterRepository: ChapterRepository
    val libraryPreferences: LibraryPreferences

    val getCategories: GetCategories
    val createCategoryWithName: CreateCategoryWithName
    val getLibraryManga: GetLibraryManga
    val getMangaWithChapters: GetMangaWithChapters
    val getChaptersByMangaId: GetChaptersByMangaId
    val updateChapter: UpdateChapter
    val getUpdates: GetUpdates
    val getHistory: GetHistory
    val upsertHistory: UpsertHistory
    val removeHistory: RemoveHistory
    val getExtensionStores: GetExtensionStores
    val addExtensionStore: AddExtensionStore
    val removeExtensionStore: RemoveExtensionStore

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides appDirs: DesktopAppDirs,
            @Provides @IsDebugBuild isDebugBuild: Boolean,
        ): DesktopGraph
    }
}

@BindingContainer
object DesktopBindings {
    @Provides
    @SingleIn(AppScope::class)
    @AppCoroutineScope
    fun providesAppCoroutineScope(@IsDebugBuild isDebugBuild: Boolean): CoroutineScope {
        val handler = CoroutineExceptionHandler { _, throwable ->
            if (isDebugBuild) {
                throwable.printStackTrace()
            }
        }
        return CoroutineScope(SupervisorJob() + Dispatchers.IO + handler)
    }

    @Provides
    @SingleIn(AppScope::class)
    fun providesJson(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Provides
    @SingleIn(AppScope::class)
    fun providesXML(): XML = XML.v1 {
        policy {
            ignoreUnknownChildren()
            autoPolymorphic = true
        }
        xmlDeclMode = XmlDeclMode.Charset
        xmlVersion = XmlVersion.XML10
        setIndent(2)
    }

    @Provides
    @SingleIn(AppScope::class)
    fun providesProtoBuf(): ProtoBuf = ProtoBuf
}
