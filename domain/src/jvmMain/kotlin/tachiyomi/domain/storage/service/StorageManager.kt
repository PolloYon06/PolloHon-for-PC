package tachiyomi.domain.storage.service

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.shareIn
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.storage.FolderProvider
import java.io.File
import java.net.URI

@Inject
@SingleIn(AppScope::class)
class StorageManager(
    @AppCoroutineScope private val scope: CoroutineScope,
    private val folderProvider: FolderProvider,
    storagePreferences: StoragePreferences,
) {
    @Volatile
    private var baseDir: File = resolveBaseDir(storagePreferences.baseStorageDirectory.get())

    private val _changes: Channel<Unit> = Channel(Channel.UNLIMITED)
    val changes = _changes.receiveAsFlow()
        .shareIn(scope, SharingStarted.Lazily, 1)

    init {
        ensureSubdirectories(baseDir)
        storagePreferences.baseStorageDirectory.changes()
            .drop(1)
            .distinctUntilChanged()
            .onEach { path ->
                baseDir = resolveBaseDir(path)
                ensureSubdirectories(baseDir)
                _changes.send(Unit)
            }
            .launchIn(scope)
    }

    private fun resolveBaseDir(configured: String): File {
        val dir = when {
            configured.isBlank() -> folderProvider.directory()
            configured.startsWith("file:") -> runCatching {
                File(URI.create(configured))
            }.getOrElse { File(configured) }
            else -> File(configured)
        }
        return dir.apply { mkdirs() }
    }

    private fun ensureSubdirectories(parent: File) {
        File(parent, AUTOMATIC_BACKUPS_PATH).mkdirs()
        File(parent, LOCAL_SOURCE_PATH).mkdirs()
        File(parent, DOWNLOADS_PATH).mkdirs()
    }

    fun getAutomaticBackupsDirectory(): File = File(baseDir, AUTOMATIC_BACKUPS_PATH).apply { mkdirs() }

    fun getDownloadsDirectory(): File = File(baseDir, DOWNLOADS_PATH).apply { mkdirs() }

    fun getLocalSourceDirectory(): File = File(baseDir, LOCAL_SOURCE_PATH).apply { mkdirs() }
}

private const val AUTOMATIC_BACKUPS_PATH = "autobackup"
private const val DOWNLOADS_PATH = "downloads"
private const val LOCAL_SOURCE_PATH = "local"
