package mihon.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import kotlinx.coroutines.launch
import mihon.desktop.local.DesktopPageSource
import mihon.desktop.theme.DesktopReaderMode
import mihon.desktop.theme.LocalDesktopGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.history.model.HistoryUpdate
import kotlin.math.roundToInt
import kotlin.time.Clock

data class DesktopReaderScreen(
    val mangaId: Long,
    val initialChapterId: Long,
) : Screen {

    @Composable
    override fun Content() {
        val graph = LocalDesktopGraph.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val focusRequester = remember { FocusRequester() }

        var activeChapterId by remember { mutableStateOf(initialChapterId) }
        var chapters by remember { mutableStateOf<List<Chapter>>(emptyList()) }
        var currentChapter by remember { mutableStateOf<Chapter?>(null) }
        var pages by remember { mutableStateOf<List<DesktopPageSource>>(emptyList()) }
        var isLoading by remember { mutableStateOf(true) }
        var currentPage by remember { mutableIntStateOf(0) }
        var readerMode by remember { mutableStateOf(graph.uiPreferences.defaultReaderMode.get()) }
        var zoom by remember { mutableFloatStateOf(1f) }
        var pan by remember { mutableStateOf(Offset.Zero) }
        val decodedPages = remember { mutableStateMapOf<Int, ImageBitmap?>() }
        val sessionStartMs = remember(activeChapterId) { System.currentTimeMillis() }

        LaunchedEffect(mangaId, activeChapterId) {
            isLoading = true
            decodedPages.clear()
            zoom = 1f
            pan = Offset.Zero

            val manga = graph.mangaRepository.getMangaById(mangaId)
            val allChapters = graph.getChaptersByMangaId.await(mangaId)
                .sortedBy { it.sourceOrder }
            chapters = allChapters
            val target = allChapters.firstOrNull { it.id == activeChapterId }
            currentChapter = target

            if (target != null) {
                val resolved = runCatching { graph.localScanner.resolvePages(manga, target) }
                    .getOrDefault(emptyList())
                pages = resolved
                currentPage = target.lastPageRead.coerceIn(0, (resolved.size - 1).coerceAtLeast(0))

                graph.upsertHistory.await(
                    HistoryUpdate(
                        chapterId = target.id,
                        readAt = Clock.System.now(),
                        sessionReadDuration = 0L,
                    ),
                )
            } else {
                pages = emptyList()
                currentPage = 0
            }
            isLoading = false
            focusRequester.requestFocus()
        }

        // Persist progress when page changes
        LaunchedEffect(activeChapterId, currentPage, pages.size) {
            val chapter = currentChapter ?: return@LaunchedEffect
            if (pages.isEmpty()) return@LaunchedEffect
            val reachedEnd = currentPage >= pages.lastIndex
            graph.updateChapter.await(
                ChapterUpdate(chapter.id) {
                    lastPageRead = currentPage
                    if (reachedEnd) {
                        read = true
                    }
                },
            )
            val elapsed = (System.currentTimeMillis() - sessionStartMs).coerceAtLeast(0L)
            graph.upsertHistory.await(
                HistoryUpdate(
                    chapterId = chapter.id,
                    readAt = Clock.System.now(),
                    sessionReadDuration = elapsed,
                ),
            )
        }

        val currentIndexInChapters = chapters.indexOfFirst { it.id == activeChapterId }
        val prevChapter = chapters.getOrNull(currentIndexInChapters - 1)
        val nextChapter = chapters.getOrNull(currentIndexInChapters + 1)

        fun stepPage(delta: Int) {
            if (pages.isEmpty()) return
            val next = currentPage + delta
            when {
                next in pages.indices -> {
                    currentPage = next
                    pan = Offset.Zero
                }
                next > pages.lastIndex && nextChapter != null -> {
                    activeChapterId = nextChapter.id
                }
                next < 0 && prevChapter != null -> {
                    activeChapterId = prevChapter.id
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF121415))
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Escape -> {
                            navigator.pop()
                            true
                        }
                        Key.DirectionRight -> {
                            stepPage(if (readerMode == DesktopReaderMode.PAGED_RTL) -1 else 1)
                            true
                        }
                        Key.DirectionLeft -> {
                            stepPage(if (readerMode == DesktopReaderMode.PAGED_RTL) 1 else -1)
                            true
                        }
                        Key.Spacebar, Key.PageDown -> {
                            if (readerMode != DesktopReaderMode.WEBTOON) {
                                stepPage(1)
                                true
                            } else {
                                false
                            }
                        }
                        Key.PageUp -> {
                            if (readerMode != DesktopReaderMode.WEBTOON) {
                                stepPage(-1)
                                true
                            } else {
                                false
                            }
                        }
                        Key.Equals, Key.NumPadAdd -> {
                            zoom = (zoom + 0.2f).coerceAtMost(3f)
                            true
                        }
                        Key.Minus, Key.NumPadSubtract -> {
                            zoom = (zoom - 0.2f).coerceAtLeast(0.5f)
                            if (zoom <= 1f) pan = Offset.Zero
                            true
                        }
                        Key.Zero, Key.NumPad0 -> {
                            zoom = 1f
                            pan = Offset.Zero
                            true
                        }
                        Key.LeftBracket -> {
                            if (prevChapter != null) activeChapterId = prevChapter.id
                            true
                        }
                        Key.RightBracket -> {
                            if (nextChapter != null) activeChapterId = nextChapter.id
                            true
                        }
                        else -> false
                    }
                },
        ) {
            // Top Chrome Bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = { navigator.pop() }) {
                        Icon(MaterialSymbols.AutoMirroredRounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentChapter?.name ?: "Reader",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                        )
                        Text(
                            text = if (pages.isNotEmpty()) {
                                "Page ${currentPage + 1} / ${pages.size}  •  Arrows / Space to navigate, Esc to exit"
                            } else {
                                "Esc to exit"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    DesktopReaderMode.entries.forEach { mode ->
                        FilterChip(
                            selected = readerMode == mode,
                            onClick = {
                                readerMode = mode
                                graph.uiPreferences.defaultReaderMode.set(mode)
                            },
                            label = {
                                Text(
                                    when (mode) {
                                        DesktopReaderMode.PAGED_LTR -> "LTR"
                                        DesktopReaderMode.PAGED_RTL -> "RTL"
                                        DesktopReaderMode.WEBTOON -> "Webtoon"
                                    },
                                )
                            },
                        )
                    }

                    TextButton(onClick = {
                        zoom = (zoom - 0.2f).coerceAtLeast(0.5f)
                        if (zoom <= 1f) pan = Offset.Zero
                    }) {
                        Text("-")
                    }
                    Text(
                        text = "${(zoom * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    TextButton(onClick = { zoom = (zoom + 0.2f).coerceAtMost(3f) }) {
                        Text("+")
                    }
                }
            }

            // Viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, panChange, zoomChange, _ ->
                            zoom = (zoom * zoomChange).coerceIn(0.5f, 3f)
                            if (zoom > 1f) {
                                pan += panChange
                            } else {
                                pan = Offset.Zero
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                when {
                    isLoading -> CircularProgressIndicator()
                    pages.isEmpty() -> Text(
                        text = "No readable image pages found for this chapter.",
                        color = Color.White,
                    )
                    readerMode == DesktopReaderMode.WEBTOON -> {
                        val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage)
                        LaunchedEffect(listState.firstVisibleItemIndex) {
                            currentPage = listState.firstVisibleItemIndex
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = zoom,
                                    scaleY = zoom,
                                    translationX = pan.x,
                                    translationY = pan.y,
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            itemsIndexed(pages) { idx, source ->
                                val bitmap = decodedPages[idx]
                                LaunchedEffect(activeChapterId, idx) {
                                    if (!decodedPages.containsKey(idx)) {
                                        decodedPages[idx] = graph.localScanner.decodePage(source)
                                    }
                                }
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = "Page ${idx + 1}",
                                        modifier = Modifier.fillMaxWidth(0.75f),
                                        contentScale = ContentScale.FillWidth,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().height(320.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val idx = currentPage.coerceIn(pages.indices)
                        val source = pages[idx]
                        val bitmap = decodedPages[idx]
                        LaunchedEffect(activeChapterId, idx) {
                            if (!decodedPages.containsKey(idx)) {
                                decodedPages[idx] = graph.localScanner.decodePage(source)
                            }
                            // Preload next page
                            val nextIdx = idx + 1
                            if (nextIdx in pages.indices && !decodedPages.containsKey(nextIdx)) {
                                scope.launch {
                                    decodedPages[nextIdx] = graph.localScanner.decodePage(pages[nextIdx])
                                }
                            }
                        }

                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = "Page ${idx + 1}",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = zoom,
                                        scaleY = zoom,
                                        translationX = pan.x,
                                        translationY = pan.y,
                                    ),
                                contentScale = ContentScale.Fit,
                            )
                        } else {
                            CircularProgressIndicator()
                        }
                    }
                }
            }

            // Bottom Page Slider & Chapter Nav
            if (pages.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextButton(
                            enabled = prevChapter != null,
                            onClick = { if (prevChapter != null) activeChapterId = prevChapter.id },
                        ) {
                            Text("Prev Ch")
                        }
                        if (pages.size > 1 && readerMode != DesktopReaderMode.WEBTOON) {
                            Slider(
                                value = currentPage.toFloat(),
                                onValueChange = { currentPage = it.roundToInt().coerceIn(pages.indices) },
                                valueRange = 0f..pages.lastIndex.toFloat(),
                                steps = (pages.size - 2).coerceAtLeast(0),
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        Text(
                            text = "${currentPage + 1} / ${pages.size}",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        TextButton(
                            enabled = nextChapter != null,
                            onClick = { if (nextChapter != null) activeChapterId = nextChapter.id },
                        ) {
                            Text("Next Ch")
                        }
                    }
                }
            }
        }
    }
}
