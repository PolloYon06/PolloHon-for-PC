package mihon.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import mihon.desktop.local.DesktopLocalScanner
import mihon.desktop.theme.LocalDesktopGraph
import mihon.desktop.theme.RetroBadge
import mihon.desktop.theme.RetroBevelStyle
import mihon.desktop.theme.RetroIcons
import mihon.desktop.theme.RetroPalette
import mihon.desktop.theme.retroBevel
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.rounded.Bookmark
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Favorite
import mihon.icons.materialsymbols.rounded.Refresh
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.time.Clock
import mihon.icons.materialsymbols.roundedfilled.Bookmark as BookmarkFilled
import mihon.icons.materialsymbols.roundedfilled.Favorite as FavoriteFilled

data class MangaDetailScreen(val mangaId: Long) : Screen {

    @Composable
    override fun Content() {
        val graph = LocalDesktopGraph.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val isClassicWeb by graph.uiPreferences.classicWebMode.collectAsState()

        var flow by remember { mutableStateOf<Flow<Pair<Manga, List<Chapter>>>>(emptyFlow()) }
        var isSyncingRemote by remember { mutableStateOf(false) }
        var syncError by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(mangaId) {
            flow = graph.getMangaWithChapters.subscribe(mangaId)
            val m = graph.mangaRepository.getMangaById(mangaId)
            if (m.source != DesktopLocalScanner.LOCAL_SOURCE_ID && !m.initialized) {
                isSyncingRemote = true
                graph.localScanner.refreshRemoteManga(m)
                    .onFailure { syncError = it.message }
                isSyncingRemote = false
            }
        }
        val state by flow.collectAsState(initial = null)
        val pair = state

        Surface(modifier = Modifier.fillMaxSize()) {
            if (pair == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Loading manga...")
                }
                return@Surface
            }

            val (manga, rawChapters) = pair
            val chapters = remember(rawChapters) { rawChapters.sortedByDescending { it.sourceOrder } }
            val nextUnread = remember(rawChapters) {
                rawChapters.sortedBy { it.sourceOrder }.firstOrNull { !it.read }
                    ?: rawChapters.minByOrNull { it.sourceOrder }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { navigator.pop() }) {
                        Icon(MaterialSymbols.AutoMirroredRounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = manga.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (manga.source != DesktopLocalScanner.LOCAL_SOURCE_ID) {
                        OutlinedButton(
                            enabled = !isSyncingRemote,
                            onClick = {
                                scope.launch {
                                    isSyncingRemote = true
                                    syncError = null
                                    graph.localScanner.refreshRemoteManga(manga)
                                        .onFailure { syncError = it.message }
                                    isSyncingRemote = false
                                }
                            },
                        ) {
                            Icon(
                                MaterialSymbols.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isSyncingRemote) "Refreshing..." else "Refresh")
                        }
                    }
                }
                HorizontalDivider()

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            // Cover box
                            Box(
                                modifier = Modifier
                                    .width(160.dp)
                                    .height(230.dp)
                                    .then(
                                        if (isClassicWeb) {
                                            Modifier.retroBevel(
                                                style = RetroBevelStyle.Sunken,
                                                fillColor = RetroPalette.WindowDark,
                                            ).padding(2.dp)
                                        } else {
                                            Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!manga.thumbnailUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = manga.thumbnailUrl,
                                        contentDescription = manga.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                } else {
                                    Icon(
                                        imageVector = RetroIcons.Folder,
                                        contentDescription = null,
                                        modifier = Modifier.size(48.dp),
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = manga.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (!manga.author.isNullOrBlank()) {
                                    Text(
                                        text = "Author: ${manga.author}",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                if (!manga.artist.isNullOrBlank() && manga.artist != manga.author) {
                                    Text(
                                        text = "Artist: ${manga.artist}",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                if (!manga.genre.isNullOrEmpty()) {
                                    Text(
                                        text = manga.genre.orEmpty().joinToString(" • "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                if (!manga.description.isNullOrBlank()) {
                                    Text(
                                        text = manga.description.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 5,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    val inLibrary = manga.favorite
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                graph.mangaRepository.update(
                                                    MangaUpdate(manga.id) {
                                                        favoriteAt = if (inLibrary) null else Clock.System.now()
                                                    },
                                                )
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (inLibrary) {
                                                MaterialSymbols.RoundedFilled.FavoriteFilled
                                            } else {
                                                MaterialSymbols.Rounded.Favorite
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (inLibrary) {
                                                stringResource(MR.strings.in_library)
                                            } else {
                                                stringResource(MR.strings.add_to_library)
                                            },
                                        )
                                    }

                                    if (nextUnread != null) {
                                        Button(
                                            onClick = {
                                                navigator.push(DesktopReaderScreen(manga.id, nextUnread.id))
                                            },
                                        ) {
                                            Text(stringResource(MR.strings.action_resume))
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider()
                    }

                    item {
                        if (syncError != null) {
                            Text(
                                text = "Sync error: $syncError",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Text(
                            text = "${chapters.size} Chapters",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }

                    items(chapters, key = { it.id }) { chapter ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (isClassicWeb) {
                                        Modifier.retroBevel(fillColor = MaterialTheme.colorScheme.surfaceContainerLow)
                                    } else {
                                        Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    },
                                )
                                .clickable {
                                    navigator.push(DesktopReaderScreen(manga.id, chapter.id))
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = chapter.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (chapter.read) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                val subtitleParts = buildList {
                                    if (!chapter.scanlator.isNullOrBlank()) add(chapter.scanlator.orEmpty())
                                    if (chapter.lastPageRead > 0 && !chapter.read) {
                                        add("Page ${chapter.lastPageRead + 1}")
                                    }
                                }
                                if (subtitleParts.isNotEmpty()) {
                                    Text(
                                        text = subtitleParts.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (!chapter.read && isClassicWeb) {
                                RetroBadge(
                                    text = "NEW",
                                    containerColor = RetroPalette.BadgeUnread,
                                    textColor = RetroPalette.BadgeText,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }

                            IconButton(
                                onClick = {
                                    scope.launch {
                                        graph.updateChapter.await(
                                            ChapterUpdate(chapter.id) {
                                                bookmark = !chapter.bookmark
                                            },
                                        )
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = if (chapter.bookmark) {
                                        MaterialSymbols.RoundedFilled.BookmarkFilled
                                    } else {
                                        MaterialSymbols.Rounded.Bookmark
                                    },
                                    contentDescription = "Bookmark",
                                )
                            }

                            IconButton(
                                onClick = {
                                    scope.launch {
                                        graph.updateChapter.await(
                                            ChapterUpdate(chapter.id) {
                                                read = !chapter.read
                                            },
                                        )
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.Check,
                                    contentDescription = "Toggle read",
                                    tint = if (chapter.read) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}
