package mihon.desktop.local

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import mihon.core.archive.ArchiveReader
import mihon.core.common.extensions.EMPTY
import org.jetbrains.skia.Image
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterRemoteUpdate
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaRemoteUpdate
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.storage.service.StorageManager
import java.io.File
import kotlin.time.Clock
import kotlin.time.Instant

sealed interface DesktopPageSource {
    data class LocalFile(val file: File) : DesktopPageSource
    data class ArchiveItem(val archiveFile: File, val entryName: String) : DesktopPageSource
    data class RemoteUrl(val url: String) : DesktopPageSource
    data class HttpSourcePage(val source: HttpSource, val page: Page) : DesktopPageSource
}

@Inject
@SingleIn(AppScope::class)
class DesktopLocalScanner(
    private val storageManager: StorageManager,
    private val mangaRepository: MangaRepository,
    private val chapterRepository: ChapterRepository,
    private val networkHelper: NetworkHelper,
    private val sourceManager: SourceManager,
) {
    suspend fun scanAndImportLocalManga(): Int = withContext(Dispatchers.IO) {
        val localRoot = storageManager.getLocalSourceDirectory()
        val entries = localRoot.listFiles()?.sortedBy { it.name.lowercase() }.orEmpty()
        var importedCount = 0
        val now = Clock.System.now()

        for (entry in entries) {
            if (entry.name.startsWith(".")) continue
            val isArchive = entry.isFile && entry.extension.lowercase() in ARCHIVE_EXTENSIONS
            if (!entry.isDirectory && !isArchive) continue

            val mangaUrl = entry.absolutePath
            val title = if (isArchive) entry.nameWithoutExtension else entry.name
            val coverFile = findCoverFile(entry)

            var manga = mangaRepository.getMangaByUrlAndSourceId(mangaUrl, LOCAL_SOURCE_ID)
            if (manga == null) {
                val toInsert = Manga.create().copy(
                    source = LOCAL_SOURCE_ID,
                    url = mangaUrl,
                    title = title,
                    thumbnailUrl = coverFile?.toURI()?.toString(),
                    favoriteAt = now,
                    initialized = true,
                )
                manga = mangaRepository.insertNetworkManga(listOf(toInsert)).firstOrNull() ?: continue
                importedCount++
            } else if (manga.favoriteAt == null) {
                mangaRepository.update(
                    MangaUpdate(manga.id) {
                        favoriteAt = now
                    },
                )
            }

            val discoveredChapters = discoverChapters(manga.id, entry)
            syncChapters(manga.id, discoveredChapters)
        }
        importedCount
    }

    /**
     * Fetches updated metadata & chapter list from a loaded online extension `Source` and persists
     * them into SQLite.
     */
    suspend fun refreshRemoteManga(manga: Manga): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val source = sourceManager.get(manga.source)
                ?: error("Source ${manga.source} is not currently loaded")

            val sManga = SManga.create().apply {
                url = manga.url
                title = manga.title
                author = manga.author
                artist = manga.artist
                description = manga.description
                genre = manga.genre?.joinToString(", ")
                status = manga.status.toInt()
                thumbnail_url = manga.thumbnailUrl
                initialized = manga.initialized
            }
            val existingChapters = chapterRepository.getChapterByMangaId(manga.id)
            val sExisting = existingChapters.map { ch ->
                SChapter.create().apply {
                    url = ch.url
                    name = ch.name
                    date_upload = ch.dateUpload?.toEpochMilliseconds() ?: 0L
                    chapter_number = ch.chapterNumber.toFloat()
                    scanlator = ch.scanlator
                }
            }

            val update = source.getMangaUpdate(
                manga = sManga,
                chapters = sExisting,
                fetchDetails = true,
                fetchChapters = true,
            )

            val remote = update.manga
            val now = Clock.System.now()
            mangaRepository.updateRemote(
                MangaRemoteUpdate(
                    id = manga.id,
                    title = remote.title.takeIf { it.isNotBlank() } ?: manga.title,
                    author = remote.author ?: manga.author,
                    artist = remote.artist ?: manga.artist,
                    description = remote.description ?: manga.description,
                    genre = remote.getGenres() ?: manga.genre,
                    status = remote.status.toLong(),
                    thumbnailUrl = remote.thumbnail_url ?: manga.thumbnailUrl,
                    updateStrategy = remote.update_strategy,
                    memo = JsonObject.EMPTY,
                    initialized = true,
                    coverLastModified = now,
                ),
            )

            val discovered = update.chapters.mapIndexed { idx, sCh ->
                Chapter.create().copy(
                    mangaId = manga.id,
                    url = sCh.url,
                    name = sCh.name,
                    dateUpload = sCh.date_upload.takeIf { it > 0L }?.let(Instant::fromEpochMilliseconds),
                    chapterNumber = sCh.chapter_number.toDouble(),
                    scanlator = sCh.scanlator,
                    dateFetch = now,
                    sourceOrder = (update.chapters.size - 1 - idx).toLong().coerceAtLeast(0L),
                )
            }
            syncChapters(manga.id, discovered)
        }
    }

    private fun findCoverFile(entry: File): File? {
        if (!entry.isDirectory) return null
        val files = entry.listFiles().orEmpty()
        files.firstOrNull { it.isFile && it.nameWithoutExtension.lowercase() == "cover" && it.isImageFile() }
            ?.let { return it }
        return files.filter { it.isFile && it.isImageFile() }.minByOrNull { it.name.lowercase() }
    }

    private fun discoverChapters(mangaId: Long, mangaEntry: File): List<Chapter> {
        val now = Clock.System.now()
        if (mangaEntry.isFile && mangaEntry.extension.lowercase() in ARCHIVE_EXTENSIONS) {
            return listOf(
                Chapter.create().copy(
                    mangaId = mangaId,
                    url = mangaEntry.absolutePath,
                    name = mangaEntry.nameWithoutExtension,
                    chapterNumber = 1.0,
                    dateFetch = now,
                    sourceOrder = 0L,
                ),
            )
        }

        val children = mangaEntry.listFiles()?.filter { !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()

        val subChapters = children.filter { child ->
            child.isDirectory || (child.isFile && child.extension.lowercase() in ARCHIVE_EXTENSIONS)
        }

        if (subChapters.isNotEmpty()) {
            return subChapters.mapIndexed { index, child ->
                val name = if (child.isFile) child.nameWithoutExtension else child.name
                Chapter.create().copy(
                    mangaId = mangaId,
                    url = child.absolutePath,
                    name = name,
                    chapterNumber = parseChapterNumber(name) ?: (index + 1).toDouble(),
                    dateFetch = now,
                    sourceOrder = index.toLong(),
                )
            }
        }

        val directImages = children.filter { it.isFile && it.isImageFile() }
        if (directImages.isNotEmpty()) {
            return listOf(
                Chapter.create().copy(
                    mangaId = mangaId,
                    url = mangaEntry.absolutePath,
                    name = "Chapter 1",
                    chapterNumber = 1.0,
                    dateFetch = now,
                    sourceOrder = 0L,
                ),
            )
        }

        return emptyList()
    }

    private suspend fun syncChapters(mangaId: Long, discovered: List<Chapter>) {
        val existing = chapterRepository.getChapterByMangaId(mangaId)
        val existingByUrl = existing.associateBy { it.url }
        val discoveredUrls = discovered.map { it.url }.toSet()

        val toAdd = discovered.filter { it.url !in existingByUrl }
        val toRemove = existing.filter { it.url !in discoveredUrls }.map { it.id }
        if (toAdd.isNotEmpty() || toRemove.isNotEmpty()) {
            chapterRepository.updateFromRemote(
                removedIds = toRemove,
                added = toAdd,
                updated = emptyList<ChapterRemoteUpdate>(),
            )
        }
    }

    suspend fun resolvePages(manga: Manga, chapter: Chapter): List<DesktopPageSource> = withContext(Dispatchers.IO) {
        if (manga.source != LOCAL_SOURCE_ID) {
            val source = sourceManager.get(manga.source)
            if (source != null) {
                val sChapter = SChapter.create().apply {
                    url = chapter.url
                    name = chapter.name
                    chapter_number = chapter.chapterNumber.toFloat()
                    scanlator = chapter.scanlator
                }
                val pages = source.getPageList(sChapter)
                return@withContext if (source is HttpSource) {
                    pages.map { page -> DesktopPageSource.HttpSourcePage(source, page) }
                } else {
                    pages.mapNotNull { page -> page.imageUrl?.let(DesktopPageSource::RemoteUrl) }
                }
            }
        }

        val url = chapter.url
        if (url.startsWith("http://") || url.startsWith("https://")) {
            return@withContext listOf(DesktopPageSource.RemoteUrl(url))
        }

        val file = File(url)
        if (!file.exists()) return@withContext emptyList()

        if (file.isDirectory) {
            return@withContext file.listFiles()
                ?.filter { it.isFile && it.isImageFile() }
                ?.sortedBy { it.name.lowercase() }
                ?.map { DesktopPageSource.LocalFile(it) }
                .orEmpty()
        }

        if (file.isFile && file.extension.lowercase() in ARCHIVE_EXTENSIONS) {
            return@withContext ArchiveReader(file).use { reader ->
                reader.useEntries { entries ->
                    entries
                        .filter { it.isFile && isImageName(it.name) }
                        .map { it.name }
                        .sortedBy { it.lowercase() }
                        .toList()
                }
            }.map { entryName ->
                DesktopPageSource.ArchiveItem(file, entryName)
            }
        }

        emptyList()
    }

    suspend fun decodePage(source: DesktopPageSource): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = when (source) {
                is DesktopPageSource.LocalFile -> source.file.readBytes()
                is DesktopPageSource.ArchiveItem -> ArchiveReader(source.archiveFile).use { reader ->
                    reader.getInputStream(source.entryName)?.use { it.readBytes() }
                }
                is DesktopPageSource.RemoteUrl -> {
                    networkHelper.client.newCall(GET(source.url)).execute().use { resp ->
                        if (!resp.isSuccessful) null else resp.body.bytes()
                    }
                }
                is DesktopPageSource.HttpSourcePage -> {
                    val page = source.page
                    if (page.imageUrl.isNullOrBlank()) {
                        page.imageUrl = source.source.getImageUrl(page)
                    }
                    source.source.getImage(page).use { resp ->
                        if (!resp.isSuccessful) null else resp.body.bytes()
                    }
                }
            } ?: return@runCatching null
            Image.makeFromEncoded(bytes).toComposeImageBitmap()
        }.getOrNull()
    }

    private fun parseChapterNumber(name: String): Double? {
        val match = CHAPTER_NUMBER_REGEX.find(name) ?: return null
        return match.value.toDoubleOrNull()
    }

    companion object {
        const val LOCAL_SOURCE_ID = 0L
        private val ARCHIVE_EXTENSIONS = setOf("cbz", "zip")
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif")
        private val CHAPTER_NUMBER_REGEX = Regex("""\d+(\.\d+)?""")

        private fun File.isImageFile(): Boolean = extension.lowercase() in IMAGE_EXTENSIONS

        private fun isImageName(name: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in IMAGE_EXTENSIONS && !name.substringAfterLast('/').startsWith(".")
        }
    }
}
