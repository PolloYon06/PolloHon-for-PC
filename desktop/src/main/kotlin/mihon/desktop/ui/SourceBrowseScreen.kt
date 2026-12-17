package mihon.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mihon.desktop.theme.LocalDesktopGraph
import mihon.desktop.theme.RetroBevelStyle
import mihon.desktop.theme.RetroPalette
import mihon.desktop.theme.retroBevel
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.rounded.Search
import tachiyomi.domain.manga.model.Manga
import tachiyomi.presentation.core.util.collectAsState

private enum class BrowseFeedMode {
    POPULAR,
    LATEST,
    SEARCH,
}

data class SourceBrowseScreen(val sourceId: Long) : Screen {

    @Composable
    override fun Content() {
        val graph = LocalDesktopGraph.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val isClassicWeb by graph.uiPreferences.classicWebMode.collectAsState()
        val columns by graph.uiPreferences.gridColumns.collectAsState()

        var source by remember { mutableStateOf<Source?>(null) }
        var mode by rememberSaveable { mutableStateOf(BrowseFeedMode.POPULAR) }
        var queryInput by rememberSaveable { mutableStateOf("") }
        var activeQuery by rememberSaveable { mutableStateOf("") }
        var currentPage by remember { mutableIntStateOf(1) }
        var hasNextPage by remember { mutableStateOf(false) }
        var items by remember { mutableStateOf<List<SManga>>(emptyList()) }
        var isLoading by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        suspend fun loadPage(page: Int, reset: Boolean) {
            val s = source ?: graph.sourceManager.get(sourceId)?.also { source = it }
            if (s == null) {
                errorMessage = "Source not found"
                return
            }
            isLoading = true
            errorMessage = null
            runCatching {
                withContext(Dispatchers.IO) {
                    when (mode) {
                        BrowseFeedMode.POPULAR -> s.getPopularManga(page)
                        BrowseFeedMode.LATEST -> s.getLatestUpdates(page)
                        BrowseFeedMode.SEARCH -> s.getSearchManga(page, activeQuery, s.getFilterList())
                    }
                }
            }.onSuccess { result ->
                items = if (reset) result.mangas else (items + result.mangas).distinctBy { it.url }
                hasNextPage = result.hasNextPage
                currentPage = page
            }.onFailure { err ->
                errorMessage = "${err::class.simpleName}: ${err.message}"
            }
            isLoading = false
        }

        LaunchedEffect(sourceId, mode, activeQuery) {
            source = graph.sourceManager.get(sourceId)
            loadPage(page = 1, reset = true)
        }

        fun submitSearch() {
            activeQuery = queryInput.trim()
            mode = if (activeQuery.isBlank()) BrowseFeedMode.POPULAR else BrowseFeedMode.SEARCH
        }

        Surface(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IconButton(onClick = { navigator.pop() }) {
                        Icon(MaterialSymbols.AutoMirroredRounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = source?.let { "${it.name} (${it.lang.uppercase()})" } ?: "Source",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = mode == BrowseFeedMode.POPULAR,
                        onClick = { mode = BrowseFeedMode.POPULAR },
                        label = { Text("Popular") },
                    )
                    if (source?.supportsLatest == true) {
                        FilterChip(
                            selected = mode == BrowseFeedMode.LATEST,
                            onClick = { mode = BrowseFeedMode.LATEST },
                            label = { Text("Latest") },
                        )
                    }
                    OutlinedTextField(
                        value = queryInput,
                        onValueChange = { queryInput = it },
                        placeholder = { Text("Search source...") },
                        leadingIcon = { Icon(MaterialSymbols.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .width(260.dp)
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.key == Key.Enter) {
                                    submitSearch()
                                    true
                                } else {
                                    false
                                }
                            },
                    )
                    Button(onClick = ::submitSearch) {
                        Text("Go")
                    }
                }
                HorizontalDivider()

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns.coerceIn(2, 10)),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    items(items, key = { it.url }) { sManga ->
                        RemoteMangaCard(
                            manga = sManga,
                            isClassicWeb = isClassicWeb,
                            onClick = {
                                scope.launch {
                                    val dbManga = withContext(Dispatchers.IO) {
                                        graph.mangaRepository.getMangaByUrlAndSourceId(sManga.url, sourceId)
                                            ?: run {
                                                val toInsert = Manga.create().copy(
                                                    source = sourceId,
                                                    url = sManga.url,
                                                    title = sManga.title,
                                                    author = sManga.author,
                                                    artist = sManga.artist,
                                                    description = sManga.description,
                                                    genre = sManga.getGenres(),
                                                    status = sManga.status.toLong(),
                                                    thumbnailUrl = sManga.thumbnail_url,
                                                )
                                                graph.mangaRepository.insertNetworkManga(listOf(toInsert)).first()
                                            }
                                    }
                                    navigator.push(MangaDetailScreen(dbManga.id))
                                }
                            },
                        )
                    }

                    if (isLoading || hasNextPage) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator()
                                } else if (hasNextPage) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch { loadPage(currentPage + 1, reset = false) }
                                        },
                                    ) {
                                        Text("Load More")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteMangaCard(
    manga: SManga,
    isClassicWeb: Boolean,
    onClick: () -> Unit,
) {
    if (isClassicWeb) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .retroBevel(fillColor = RetroPalette.Window)
                .clickable(onClick = onClick)
                .padding(3.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .retroBevel(style = RetroBevelStyle.Sunken, fillColor = RetroPalette.WindowDark)
                    .padding(2.dp),
            ) {
                if (!manga.thumbnail_url.isNullOrBlank()) {
                    AsyncImage(
                        model = manga.thumbnail_url,
                        contentDescription = manga.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
            Spacer(modifier = Modifier.padding(1.dp))
            Text(
                text = manga.title,
                color = RetroPalette.Text,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
            )
        }
    } else {
        Surface(
            tonalElevation = 2.dp,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    if (!manga.thumbnail_url.isNullOrBlank()) {
                        AsyncImage(
                            model = manga.thumbnail_url,
                            contentDescription = manga.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
                Text(
                    text = manga.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }
    }
}
