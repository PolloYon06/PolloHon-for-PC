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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import mihon.desktop.theme.DesktopReaderMode
import mihon.desktop.theme.DesktopThemeMode
import mihon.desktop.theme.LocalDesktopGraph
import mihon.desktop.theme.RetroBadge
import mihon.desktop.theme.RetroBevelStyle
import mihon.desktop.theme.RetroIcons
import mihon.desktop.theme.RetroPalette
import mihon.desktop.theme.retroBevel
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.CollectionsBookmark
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.Explore
import mihon.icons.materialsymbols.rounded.Folder
import mihon.icons.materialsymbols.rounded.Newspaper
import mihon.icons.materialsymbols.rounded.Refresh
import mihon.icons.materialsymbols.rounded.Schedule
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.rounded.Settings
import mihon.icons.materialsymbols.roundedfilled.Extension
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

private enum class DesktopTab(val icon: ImageVector) {
    LIBRARY(MaterialSymbols.Rounded.CollectionsBookmark),
    UPDATES(MaterialSymbols.Rounded.Newspaper),
    HISTORY(MaterialSymbols.Rounded.Schedule),
    BROWSE(MaterialSymbols.Rounded.Explore),
    MORE(MaterialSymbols.Rounded.Settings),
}

private const val KEIYOUSHI_INDEX_URL =
    "https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.min.json"

class HomeScreen : Screen {

    @Composable
    override fun Content() {
        var selectedTab by rememberSaveable { mutableStateOf(DesktopTab.LIBRARY) }

        Row(modifier = Modifier.fillMaxSize()) {
            NavigationRail(
                modifier = Modifier.fillMaxHeight(),
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                DesktopTab.entries.forEach { tab ->
                    val label = when (tab) {
                        DesktopTab.LIBRARY -> stringResource(MR.strings.label_library)
                        DesktopTab.UPDATES -> stringResource(MR.strings.label_recent_updates)
                        DesktopTab.HISTORY -> stringResource(MR.strings.label_recent_manga)
                        DesktopTab.BROWSE -> stringResource(MR.strings.browse)
                        DesktopTab.MORE -> stringResource(MR.strings.label_more)
                    }
                    NavigationRailItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = label) },
                        label = { Text(label) },
                    )
                }
            }

            VerticalDivider()

            Surface(modifier = Modifier.weight(1f).fillMaxHeight()) {
                when (selectedTab) {
                    DesktopTab.LIBRARY -> LibraryPane()
                    DesktopTab.UPDATES -> UpdatesPane()
                    DesktopTab.HISTORY -> HistoryPane()
                    DesktopTab.BROWSE -> BrowsePane()
                    DesktopTab.MORE -> MoreSettingsPane()
                }
            }
        }
    }
}

@Composable
private fun LibraryPane() {
    val graph = LocalDesktopGraph.current
    val navigator = LocalNavigator.currentOrThrow
    val scope = rememberCoroutineScope()

    val libraryItems by graph.getLibraryManga.subscribe().collectAsState(initial = emptyList())
    val categories by graph.getCategories.subscribe().collectAsState(initial = emptyList())
    val isClassicWeb by graph.uiPreferences.classicWebMode.collectAsState()
    val columns by graph.uiPreferences.gridColumns.collectAsState()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val filtered = remember(libraryItems, searchQuery, selectedCategoryId) {
        libraryItems.filter { item ->
            val matchesSearch = searchQuery.isBlank() ||
                item.manga.title.contains(searchQuery, ignoreCase = true) ||
                item.manga.author?.contains(searchQuery, ignoreCase = true) == true
            val matchesCat = selectedCategoryId == null || selectedCategoryId in item.categories
            matchesSearch && matchesCat
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "${stringResource(MR.strings.label_library)} (${filtered.size})",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(MR.strings.action_search)) },
                leadingIcon = { Icon(MaterialSymbols.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.width(280.dp),
            )
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val imported = graph.localScanner.scanAndImportLocalManga()
                        statusMessage = if (imported > 0) {
                            "Imported $imported new local manga"
                        } else {
                            "Local folder scanned (up to date)"
                        }
                    }
                },
            ) {
                Icon(MaterialSymbols.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Scan Local")
            }
        }

        if (categories.size > 1) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedCategoryId == null,
                    onClick = { selectedCategoryId = null },
                    label = { Text("All") },
                )
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.name) },
                    )
                }
            }
        }

        if (statusMessage != null) {
            Text(
                text = statusMessage.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
            )
        }

        HorizontalDivider()

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Your library is empty",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    val localPath = graph.storageManager.getLocalSourceDirectory().absolutePath
                    Text(
                        text = "Drop .cbz/.zip files or manga folders into $localPath " +
                            "and click 'Scan Local', or browse extensions.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = { openFolderOnDesktop(graph.storageManager.getLocalSourceDirectory()) }) {
                        Icon(MaterialSymbols.Rounded.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Local Manga Folder")
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns.coerceIn(2, 10)),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(filtered, key = { it.id }) { item ->
                    DesktopLibraryCard(
                        item = item,
                        isClassicWeb = isClassicWeb,
                        onClick = { navigator.push(MangaDetailScreen(item.manga.id)) },
                        onContinueReading = {
                            scope.launch {
                                val chapters = graph.getChaptersByMangaId.await(item.manga.id)
                                    .sortedBy { it.sourceOrder }
                                val target = chapters.firstOrNull { !it.read } ?: chapters.firstOrNull()
                                if (target != null) {
                                    navigator.push(DesktopReaderScreen(item.manga.id, target.id))
                                } else {
                                    navigator.push(MangaDetailScreen(item.manga.id))
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopLibraryCard(
    item: LibraryManga,
    isClassicWeb: Boolean,
    onClick: () -> Unit,
    onContinueReading: () -> Unit,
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
                if (!item.manga.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.manga.thumbnailUrl,
                        contentDescription = item.manga.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = RetroIcons.Folder,
                            contentDescription = null,
                            tint = RetroPalette.Highlight,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }

                if (item.unreadCount > 0) {
                    RetroBadge(
                        text = item.unreadCount.toString(),
                        containerColor = RetroPalette.BadgeUnread,
                        textColor = RetroPalette.BadgeText,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(RetroPalette.Window)
                    .drawBehind {
                        val stroke = 1.dp.toPx()
                        drawLine(
                            color = RetroPalette.Dark,
                            start = Offset(0f, stroke / 2f),
                            end = Offset(size.width, stroke / 2f),
                            strokeWidth = stroke,
                        )
                    }
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.manga.title,
                    color = RetroPalette.Text,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 5.dp, vertical = 3.dp),
                )
                if (item.totalChapters > 0) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .retroBevel(fillColor = RetroPalette.Window)
                            .clickable(onClick = onContinueReading),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = RetroIcons.Play,
                            contentDescription = stringResource(MR.strings.action_resume),
                            tint = RetroPalette.Text,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }
    } else {
        Surface(
            tonalElevation = 2.dp,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    if (!item.manga.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = item.manga.thumbnailUrl,
                            contentDescription = item.manga.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    if (item.unreadCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                        ) {
                            Text(
                                text = item.unreadCount.toString(),
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = item.manga.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }
    }
}

@Composable
private fun UpdatesPane() {
    val graph = LocalDesktopGraph.current
    val navigator = LocalNavigator.currentOrThrow
    val after = remember { Instant.fromEpochMilliseconds(System.currentTimeMillis()) - 90.days }
    val updatesFlow = remember(after) {
        graph.getUpdates.subscribe(
            instant = after,
            unread = null,
            started = null,
            bookmarked = null,
            hideExcludedScanlators = false,
            includedCategories = emptyList(),
            excludedCategories = emptyList(),
        )
    }
    val updates by updatesFlow.collectAsState(initial = emptyList())

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(MR.strings.label_recent_updates),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
        )
        HorizontalDivider()

        if (updates.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No recent chapter updates",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(updates, key = { it.chapterId }) { item ->
                    Surface(
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                navigator.push(DesktopReaderScreen(item.mangaId, item.chapterId))
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.mangaTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = item.chapterName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (item.read) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryPane() {
    val graph = LocalDesktopGraph.current
    val navigator = LocalNavigator.currentOrThrow
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    val historyFlow = remember(query) { graph.getHistory.subscribe(query) }
    val history by historyFlow.collectAsState(initial = emptyList())

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(MR.strings.label_recent_manga),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(MR.strings.action_search)) },
                leadingIcon = { Icon(MaterialSymbols.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.width(260.dp),
            )
            if (history.isNotEmpty()) {
                OutlinedButton(
                    onClick = { scope.launch { graph.removeHistory.awaitAll() } },
                ) {
                    Text("Clear All")
                }
            }
        }
        HorizontalDivider()

        if (history.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No reading history yet",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(history, key = { it.id }) { item ->
                    Surface(
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                navigator.push(DesktopReaderScreen(item.mangaId, item.chapterId))
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (item.chapterNumber >= 0) {
                                        "Chapter ${item.chapterNumber}"
                                    } else {
                                        "Resume chapter"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { scope.launch { graph.removeHistory.await(item) } },
                            ) {
                                Icon(MaterialSymbols.Rounded.Delete, contentDescription = "Remove")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowsePane() {
    val graph = LocalDesktopGraph.current
    val navigator = LocalNavigator.currentOrThrow
    val scope = rememberCoroutineScope()

    val sources by graph.sourceManager.sources.collectAsState(initial = emptyList())
    val stores by graph.getExtensionStores.subscribe().collectAsState(initial = emptyList())
    val installedExts by graph.extensionManager.installedExtensions.collectAsState()
    val availableExts by graph.extensionManager.availableExtensions.collectAsState()
    val isRefreshingCatalog by graph.extensionManager.isRefreshing.collectAsState()

    var repoUrlInput by rememberSaveable { mutableStateOf("") }
    var repoStatus by remember { mutableStateOf<String?>(null) }
    var extSearchQuery by rememberSaveable { mutableStateOf("") }
    var selectedLang by rememberSaveable { mutableStateOf("en") }
    var installingPkg by remember { mutableStateOf<String?>(null) }

    val availableLanguages = remember(availableExts) {
        (listOf("all") + availableExts.map { it.lang }.distinct().sorted()).distinct()
    }
    val filteredAvailable = remember(availableExts, extSearchQuery, selectedLang) {
        availableExts.filter { ext ->
            val langOk = selectedLang == "all" || ext.lang.equals(selectedLang, ignoreCase = true) || ext.lang == "all"
            val queryOk = extSearchQuery.isBlank() ||
                ext.name.contains(extSearchQuery, ignoreCase = true) ||
                ext.pkgName.contains(extSearchQuery, ignoreCase = true)
            langOk && queryOk
        }.take(100)
    }
    val installedByPkg = remember(installedExts) { installedExts.associateBy { it.pkgName } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = stringResource(MR.strings.browse),
                style = MaterialTheme.typography.headlineSmall,
            )
            HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
        }

        // 1. Loaded Sources Section (click to browse!)
        item {
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Loaded Online Sources (${sources.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (sources.isEmpty()) {
                        Text(
                            text = "Install an APK extension below (from Keiyoushi or a local .apk) " +
                                "to browse online manga sources.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        sources.forEach { source ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { navigator.push(SourceBrowseScreen(source.id)) }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        source.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "${source.lang.uppercase()} • ID ${source.id}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                OutlinedButton(onClick = { navigator.push(SourceBrowseScreen(source.id)) }) {
                                    Text("Browse")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Local Manga Section
        item {
            val localDir = graph.storageManager.getLocalSourceDirectory()
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(MaterialSymbols.Rounded.Folder, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Local Manga Source", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Path: ${localDir.absolutePath}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { openFolderOnDesktop(localDir) }) {
                            Text("Open Folder")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val count = graph.localScanner.scanAndImportLocalManga()
                                    repoStatus = "Local scan complete ($count new manga imported)"
                                }
                            },
                        ) {
                            Text("Scan & Import")
                        }
                    }
                }
            }
        }

        // 3. Installed APK Extensions (dex2jar Option A)
        item {
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(MaterialSymbols.RoundedFilled.Extension, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Installed APK Extensions (${installedExts.size})",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = {
                                val chosen = pickLocalApkFile()
                                if (chosen != null) {
                                    scope.launch {
                                        repoStatus = "Transpiling & loading ${chosen.name} via dex2jar..."
                                        val res = graph.extensionManager.installLocalApk(chosen)
                                        repoStatus = res.fold(
                                            onSuccess = { "Loaded ${it.name} (${it.sources.size} sources)" },
                                            onFailure = { "APK load failed: ${it.message}" },
                                        )
                                    }
                                }
                            },
                        ) {
                            Text("Install Local .apk...")
                        }
                    }

                    installedExts.forEach { ext ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${ext.name} v${ext.versionName}",
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    text = ext.loadError
                                        ?: "${ext.pkgName} • ${ext.sources.size} source(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ext.loadError != null) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        graph.extensionManager.uninstall(ext.pkgName)
                                    }
                                },
                            ) {
                                Icon(MaterialSymbols.Rounded.Delete, contentDescription = "Uninstall")
                            }
                        }
                    }
                }
            }
        }

        // 4. Extension Repositories & Store Catalog
        item {
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Extension Repositories (${stores.size})",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (stores.isNotEmpty()) {
                            Button(
                                enabled = !isRefreshingCatalog,
                                onClick = {
                                    scope.launch {
                                        repoStatus = "Fetching extension catalog..."
                                        val res = graph.extensionManager.refreshAvailableExtensions()
                                        repoStatus = res.fold(
                                            onSuccess = { "Loaded ${it.size} extensions from repositories" },
                                            onFailure = { "Catalog fetch error: ${it.message}" },
                                        )
                                    }
                                },
                            ) {
                                Icon(
                                    MaterialSymbols.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isRefreshingCatalog) "Loading..." else "Refresh Catalog")
                            }
                        }
                    }

                    val hasKeiyoushi = stores.any { it.indexUrl == KEIYOUSHI_INDEX_URL }
                    if (!hasKeiyoushi) {
                        Button(
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    repoStatus = "Adding Keiyoushi repository..."
                                    val res = graph.addExtensionStore(KEIYOUSHI_INDEX_URL)
                                    repoStatus = res.fold(
                                        onSuccess = {
                                            graph.extensionManager.refreshAvailableExtensions()
                                            "Keiyoushi repository added & catalog loaded!"
                                        },
                                        onFailure = { "Failed: ${it.message}" },
                                    )
                                }
                            },
                        ) {
                            Icon(
                                MaterialSymbols.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(MR.strings.extensionStoresScreen_addRecommendedStore))
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = repoUrlInput,
                            onValueChange = { repoUrlInput = it },
                            placeholder = { Text("https://.../index.min.json") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            enabled = repoUrlInput.isNotBlank(),
                            onClick = {
                                val url = repoUrlInput.trim()
                                scope.launch(Dispatchers.IO) {
                                    val res = graph.addExtensionStore(url)
                                    repoStatus = res.fold(
                                        onSuccess = {
                                            repoUrlInput = ""
                                            graph.extensionManager.refreshAvailableExtensions()
                                            "Repository added"
                                        },
                                        onFailure = { "Failed: ${it.message}" },
                                    )
                                }
                            },
                        ) {
                            Text("Add Repo")
                        }
                    }

                    if (repoStatus != null) {
                        Text(
                            text = repoStatus.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    stores.forEach { store ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(store.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    store.indexUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        graph.removeExtensionStore(store.indexUrl)
                                    }
                                },
                            ) {
                                Icon(MaterialSymbols.Rounded.Delete, contentDescription = "Remove store")
                            }
                        }
                    }

                    if (availableExts.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = extSearchQuery,
                                onValueChange = { extSearchQuery = it },
                                placeholder = { Text("Filter ${availableExts.size} extensions...") },
                                leadingIcon = { Icon(MaterialSymbols.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            listOf("all", "en", "es", "ja", "pt-BR").filter {
                                it in availableLanguages
                            }.forEach { lang ->
                                FilterChip(
                                    selected = selectedLang == lang,
                                    onClick = { selectedLang = lang },
                                    label = { Text(lang.uppercase()) },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (filteredAvailable.isNotEmpty()) {
            items(filteredAvailable, key = { "${it.store.indexUrl}:${it.pkgName}" }) { ext ->
                val installed = installedByPkg[ext.pkgName]
                val isInstalling = installingPkg == ext.pkgName
                Surface(tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ext.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${ext.lang.uppercase()} • v${ext.versionName} • ${ext.pkgName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(
                            enabled = !isInstalling && installed?.versionCode != ext.versionCode,
                            onClick = {
                                scope.launch {
                                    installingPkg = ext.pkgName
                                    repoStatus = "Downloading & transpiling ${ext.name}..."
                                    val res = graph.extensionManager.installFromStore(ext)
                                    repoStatus = res.fold(
                                        onSuccess = { "Installed ${it.name} (${it.sources.size} sources ready)" },
                                        onFailure = { "Install failed for ${ext.name}: ${it.message}" },
                                    )
                                    installingPkg = null
                                }
                            },
                        ) {
                            Text(
                                when {
                                    isInstalling -> "Installing..."
                                    installed == null -> "Install"
                                    installed.versionCode < ext.versionCode -> "Update"
                                    else -> "Installed"
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun pickLocalApkFile(): File? {
    val dialog = FileDialog(null as Frame?, "Select Mihon Extension APK", FileDialog.LOAD).apply {
        setFilenameFilter { _, name -> name.lowercase().endsWith(".apk") }
        isVisible = true
    }
    val dir = dialog.directory ?: return null
    val file = dialog.file ?: return null
    return File(dir, file)
}

@Composable
private fun MoreSettingsPane() {
    val graph = LocalDesktopGraph.current
    val uiPrefs = graph.uiPreferences

    val isClassicWeb by uiPrefs.classicWebMode.collectAsState()
    val themeMode by uiPrefs.themeMode.collectAsState()
    val isAmoled by uiPrefs.themeDarkAmoled.collectAsState()
    val gridColumns by uiPrefs.gridColumns.collectAsState()
    val readerMode by uiPrefs.defaultReaderMode.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = stringResource(MR.strings.label_settings),
                style = MaterialTheme.typography.headlineSmall,
            )
            HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
        }

        item {
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Classic Web (Win95 Retro) Mode", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Hard 3D bevels, monospace headings, sharp corners, and CRT scanline overlay",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = isClassicWeb,
                            onCheckedChange = { uiPrefs.classicWebMode.set(it) },
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Theme Mode:", style = MaterialTheme.typography.bodyMedium)
                        DesktopThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { uiPrefs.themeMode.set(mode) },
                                label = { Text(mode.name) },
                            )
                        }
                    }

                    if (!isClassicWeb) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Pure Black (AMOLED) Dark Mode",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = isAmoled,
                                onCheckedChange = { uiPrefs.themeDarkAmoled.set(it) },
                            )
                        }
                    }

                    Column {
                        Text("Library Grid Columns: $gridColumns", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = gridColumns.toFloat(),
                            onValueChange = { uiPrefs.gridColumns.set(it.roundToInt().coerceIn(2, 10)) },
                            valueRange = 2f..10f,
                            steps = 7,
                        )
                    }
                }
            }
        }

        item {
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Reader Defaults & Shortcuts", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DesktopReaderMode.entries.forEach { mode ->
                            FilterChip(
                                selected = readerMode == mode,
                                onClick = { uiPrefs.defaultReaderMode.set(mode) },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                    Text(
                        text = "Shortcuts: Left/Right Arrows or Space (flip page) • " +
                            "[ / ] (prev/next chapter) • + / - / 0 (zoom) • Esc (back)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Arch Linux / XDG Paths", style = MaterialTheme.typography.titleMedium)
                    Text("Data & SQLite DB: ${graph.appDirs.dataDir}", style = MaterialTheme.typography.bodySmall)
                    Text("Config & Prefs: ${graph.appDirs.configDir}", style = MaterialTheme.typography.bodySmall)
                    Text("Cache: ${graph.appDirs.cacheDir}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Downloads: ${graph.storageManager.getDownloadsDirectory().absolutePath}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(onClick = { openFolderOnDesktop(graph.appDirs.dataDir.toFile()) }) {
                            Text("Open Data Dir")
                        }
                        OutlinedButton(onClick = { openFolderOnDesktop(graph.appDirs.configDir.toFile()) }) {
                            Text("Open Config Dir")
                        }
                    }
                }
            }
        }
    }
}

private fun openFolderOnDesktop(dir: File) {
    dir.mkdirs()
    runCatching {
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().open(dir)
        } else {
            ProcessBuilder("xdg-open", dir.absolutePath).start()
        }
    }
}
