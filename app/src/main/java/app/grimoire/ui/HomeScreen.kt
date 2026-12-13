package app.grimoire.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.font.FontWeight
import app.grimoire.Category
import app.grimoire.source.Browse
import app.grimoire.source.Length
import app.grimoire.source.SeriesType
import app.grimoire.source.Sort
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AssistChip
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.CircularProgressIndicator
import app.grimoire.eink.Loading
import app.grimoire.eink.LocalEInk
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import app.grimoire.Feed
import app.grimoire.Lister
import app.grimoire.MainViewModel
import app.grimoire.Screen
import app.grimoire.book.Books
import app.grimoire.Tab as HomeTab
import app.grimoire.data.seriesKey
import app.grimoire.suite.SuiteBanner
import app.grimoire.suite.SuiteTopBar
import app.grimoire.suite.Tone
import app.grimoire.suite.UpdateBanner

@Composable
fun HomeScreen(vm: MainViewModel) {
    val online by vm.app.online.collectAsState()
    val storeError by vm.store.error.collectAsState()
    Scaffold(
        bottomBar = {
            BottomBar(
                listOf(
                    NavItem("Bibliothèque", Icons.AutoMirrored.Filled.MenuBook, vm.tab == HomeTab.LIBRARY) { vm.tab = HomeTab.LIBRARY },
                    NavItem("Découvrir", Icons.Default.Explore, vm.tab == HomeTab.DISCOVER) { vm.tab = HomeTab.DISCOVER },
                    NavItem("Recherche", Icons.Default.Search, vm.tab == HomeTab.SEARCH) { vm.tab = HomeTab.SEARCH },
                    NavItem("Paramètres", Icons.Default.Settings, false) { vm.open(Screen.Settings) },
                ),
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            when (vm.tab) {
                HomeTab.LIBRARY -> LibraryTab(vm, online) { Banners(vm, online, storeError) }
                HomeTab.DISCOVER -> DiscoverTab(vm, online) { Banners(vm, online, storeError) }
                HomeTab.SEARCH -> SearchTab(vm, online) { Banners(vm, online, storeError) }
            }
        }
    }
}

/** The title line of a tab: the big title, then its buttons. */
@Composable
private fun Header(title: String, aside: String? = null, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        ScreenTitle(title, Modifier.weight(1f))
        if (aside != null) Text(aside, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 8.dp))
        actions()
    }
}

@Composable
private fun Banners(vm: MainViewModel, online: Boolean, storeError: String?) {
    val context = LocalContext.current
    UpdateBanner(vm.updates)
    storeError?.let { SuiteBanner(it, tone = Tone.Error, title = "Fichier illisible", icon = Icons.Default.ErrorOutline) }
    if (!vm.storageOk) {
        SuiteBanner(
            "Autorise l'accès aux fichiers pour garder ta bibliothèque dans Documents/Grimoire et la synchroniser avec Synchrotron.",
            tone = Tone.Accent, icon = Icons.Default.Folder,
        ) {
            TextButton(onClick = {
                if (Build.VERSION.SDK_INT >= 30) {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}")))
                    }.onFailure { context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
                }
            }) { Text("Autoriser") }
        }
    }
    if (!online) SuiteBanner("Seuls les chapitres téléchargés sont lisibles.", title = "Hors ligne", icon = Icons.Default.CloudOff)
    if (vm.syncing) SuiteBanner("Tes lectures se synchronisent ; ce que tu lis entre-temps est gardé.", title = "Synchronisation", icon = Icons.Default.Sync, progress = -1f)
    if (vm.importing) SuiteBanner("Import du livre…", progress = -1f)
    vm.notice?.let { SuiteBanner(it) }
}

private enum class LibraryFilter(val label: String, val bookLabel: String) {
    READING("En cours", "En cours"), UNREAD("Non lus", ""), ALL("Toutes", "Tous"), DONE("Terminées", "Lus")
}

@Composable
private fun LibraryTab(vm: MainViewModel, online: Boolean, banners: @Composable () -> Unit) {
    val data by vm.data.collectAsState()
    val done by vm.app.downloads.done.collectAsState()
    val books by vm.app.books.present.collectAsState()
    val pickBook = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::openBookFile) }
    var filter by rememberSaveable { mutableStateOf(LibraryFilter.READING) }
    val category = vm.category
    val isBooks = category == Category.BOOK
    // Reading the series map makes the counts follow refreshes.
    vm.series.size
    val counts = data.library.groupingBy { Category.of(it) }.eachCount()
    val items = data.library
        .filter { Category.of(it) == category }
        .map { it to vm.unread(it) }
        .filter { (item, unread) ->
            // Marking chapters read by hand counts as started, like reading one.
            val started = data.progress[item.key]?.let { it.last != null || it.read.isNotEmpty() } == true
            when (filter) {
                LibraryFilter.READING -> !started || unread > 0
                LibraryFilter.UNREAD -> unread > 0
                LibraryFilter.ALL -> true
                LibraryFilter.DONE -> started && unread == 0
            }
        }
        .sortedByDescending { (item, _) -> data.progress[item.key]?.last?.at ?: item.added }

    Header("Bibliothèque") {
        if (!isBooks) {
            if (vm.refreshing && LocalEInk.current) Text("Recherche…", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(end = 8.dp))
            else if (vm.refreshing) CircularProgressIndicator(Modifier.padding(end = 8.dp).size(22.dp), strokeWidth = 2.dp)
            else IconButton(onClick = { vm.refreshLibrary() }, enabled = online) { Icon(Icons.Default.Refresh, "Chercher les nouveaux chapitres") }
        }
        IconButton(onClick = { pickBook.launch(arrayOf("application/epub+zip", "application/octet-stream")) }) { Icon(Icons.Default.Add, "Ajouter un livre (EPUB)") }
    }
    banners()
    Segmented(
        Category.entries.map { c ->
            val n = counts[c] ?: 0
            Segment(c, c.label, if (c == Category.BOOK) (if (n > 1) "$n livres" else "$n livre") else (if (n > 1) "$n séries" else "$n série"))
        },
        category, { vm.pickCategory(it) }, Modifier.padding(horizontal = 16.dp),
    )
    val filters = LibraryFilter.entries.filter { !isBooks || it != LibraryFilter.UNREAD }
    PillRow(
        filters.map { it to if (isBooks) it.bookLabel else it.label }, { it == filter }, { filter = it },
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
    )
    if (items.isEmpty()) {
        Empty(
            when {
                data.library.isEmpty() -> "Ta bibliothèque est vide.\nTrouve une série dans Découvrir ou Recherche : touche + pour la garder ici.\nPour un livre, ouvre un fichier EPUB avec Grimoire ou touche + en haut."
                counts[category] == null && isBooks -> "Aucun livre.\nOuvre un fichier EPUB avec Grimoire ou touche + en haut."
                counts[category] == null -> "Aucun ${category.label.lowercase().dropLast(1)} dans ta bibliothèque.\nTrouves-en dans Découvrir."
                else -> "Rien dans « ${if (isBooks) filter.bookLabel else filter.label} »."
            },
        )
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(140.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(items, key = { it.first.key }) { (item, unread) ->
            val progress = data.progress[item.key]
            val last = progress?.last
            if (item.source == Books.SOURCE) {
                val read = Books.READ in progress?.read.orEmpty()
                val state = when {
                    read -> "Lu"
                    last != null -> "${Books.percent(last)} %"
                    else -> "Pas commencé"
                }
                SeriesCell(
                    title = item.title, cover = item.cover ?: vm.app.books.localCover(item.slug), source = item.source,
                    subtitle = if (item.slug in books) state else "$state · fichier absent",
                    progress = if (read) 1f else last?.let { Books.percent(it) / 100f } ?: 0f,
                    onClick = { vm.open(Screen.Book(item.slug)) },
                )
            } else {
                val offline = done.any { it.startsWith(seriesKey(item.source, item.slug.replace('/', '_')) + ":") }
                val total = vm.cachedChapters(item.source, item.slug).count { !it.locked }
                SeriesCell(
                    title = item.title, cover = item.cover, source = item.source,
                    badge = unread.takeIf { it > 0 }?.toString(),
                    subtitle = when {
                        unread == 0 && progress?.read.orEmpty().isNotEmpty() -> "Tout lu"
                        last != null && unread > 0 -> "${last.chapterName} · $unread non lu" + if (unread > 1) "s" else ""
                        last != null -> last.chapterName
                        else -> "Pas commencé"
                    },
                    progress = if (total > 0) (total - unread).toFloat() / total else 0f,
                    enabled = online || offline,
                    onClick = { vm.open(Screen.Series(item.source, item.slug, item.title, item.cover)) },
                )
            }
        }
    }
}

@Composable
private fun DiscoverTab(vm: MainViewModel, online: Boolean, banners: @Composable () -> Unit) {
    val data by vm.data.collectAsState()
    val enabled = data.sources.filter { it.enabled }
    val isBooks = vm.category == Category.BOOK
    LaunchedEffect(online, enabled.map { it.id }, vm.category) {
        vm.loadGenres()
        val l = vm.discover.listing
        if (!isBooks && online && enabled.isNotEmpty() && (l.items.isEmpty() || vm.discover.sources.isEmpty()) && !l.loading) vm.discover()
    }
    Header("Découvrir", aside = enabled.singleOrNull()?.name)
    banners()
    Segmented(Category.entries.map { Segment(it, it.label) }, vm.category, { vm.pickCategory(it) }, Modifier.padding(horizontal = 16.dp))
    if (isBooks) {
        BooksDiscover(vm, online)
        return
    }
    UnderlineTabs(Feed.entries.map { it to it.label }, vm.feed, { vm.discover(feed = it) }, Modifier.padding(top = 6.dp))
    SourceChips(vm, vm.discoverSource, online) { vm.discover(source = it) }
    if (vm.feed == Feed.GENRES && vm.genres.isNotEmpty()) {
        PillRow(
            vm.genres.map { it to it }, { it == vm.discoverGenre }, { vm.discover(genre = it) },
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
        )
    }
    when {
        enabled.isEmpty() -> NoSource(vm)
        !online -> Empty("Hors ligne : Découvrir a besoin d'internet.\nTa bibliothèque montre ce qui est téléchargé.")
        else -> ListingList(
            vm, vm.discover, ranked = vm.feed == Feed.POPULAR || vm.feed == Feed.GENRES,
            showSource = vm.discoverSource == null && enabled.size > 1,
            emptyText = if (vm.feed == Feed.GENRES && vm.genres.isEmpty()) "Cette source ne classe pas par genre." else "Rien pour l'instant.",
        )
    }
}

/** Découvrir › Livres: books come from files, and from the websites set up in Recherche. */
@Composable
private fun BooksDiscover(vm: MainViewModel, online: Boolean) {
    val data by vm.data.collectAsState()
    val pickBook = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::openBookFile) }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Les livres viennent de fichiers EPUB : ouvre-en un, ou cherche-le sur un site ; il arrive dans Bibliothèque › Livres.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = { pickBook.launch(arrayOf("application/epub+zip", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Icon(Icons.Default.Folder, null)
            Spacer(Modifier.size(8.dp))
            Text("Ouvrir un fichier EPUB")
        }
        if (data.webSearches.isNotEmpty()) {
            Caption("Sites de livres", Modifier.padding(top = 8.dp))
            data.webSearches.forEach { w ->
                OutlinedButton(onClick = { vm.openWeb(w, "") }, enabled = online, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(Icons.Default.Public, null)
                    Spacer(Modifier.size(8.dp))
                    Text(w.name, maxLines = 1)
                }
            }
        } else {
            Text("Ajoute un site de livres dans Paramètres › Sources pour y chercher depuis Recherche.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SearchTab(vm: MainViewModel, online: Boolean, banners: @Composable () -> Unit) {
    val data by vm.data.collectAsState()
    val enabled = data.sources.filter { it.enabled }
    var text by rememberSaveable { mutableStateOf(vm.query) }
    var open by rememberSaveable { mutableStateOf(false) }
    val f = vm.filters
    val active = (if (f.types.isNotEmpty()) 1 else 0) + f.genres.size + (if (f.length != Length.ALL) 1 else 0)
    val scopeName = vm.searchSource?.let { id -> enabled.firstOrNull { it.id == id }?.name }
    LaunchedEffect(online, enabled.map { it.id }) {
        vm.loadGenres()
        if (online && enabled.isNotEmpty() && vm.search.sources.isEmpty()) vm.search()
    }
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            text, { text = it },
            placeholder = { Text(if (scopeName != null) "Rechercher dans $scopeName" else "Titre…", maxLines = 1) },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                if (text.isNotEmpty()) IconButton(onClick = { text = ""; vm.search("") }) { Icon(Icons.Default.Close, "Effacer") }
            },
            singleLine = true, enabled = online,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.search(text) }),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(8.dp))
        Pill(if (active > 0) "Filtres · $active" else "Filtres", open, { open = !open })
    }
    banners()
    SourceChips(vm, vm.searchSource, online) { vm.search(text, it) }
    // Configured websites: the same search, opened inside Grimoire (books found there land in the library).
    if (data.webSearches.isNotEmpty() && text.isNotBlank()) {
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(data.webSearches.size) { i ->
                val w = data.webSearches[i]
                AssistChip(
                    onClick = { vm.openWeb(w, text) }, enabled = online,
                    label = { Text(w.name, maxLines = 1) },
                    leadingIcon = { Icon(Icons.Default.Public, null, Modifier.size(18.dp)) },
                )
            }
        }
    }
    when {
        enabled.isEmpty() -> NoSource(vm)
        !online -> Empty("Hors ligne : la recherche a besoin d'internet.")
        else -> ListingGrid(
            vm, vm.search, showSource = vm.searchSource == null && enabled.size > 1,
            emptyText = if (vm.query.isNotBlank()) "Aucun résultat pour « ${vm.query} »." else "Aucune série avec ces filtres.",
        ) {
            if (open) FiltersPanel(vm, f) { vm.search(text, filters = it) }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (vm.query.isNotBlank()) "« ${vm.query} » · " else "") + "Trié par ${f.sort.label.lowercase()}",
                    fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f),
                )
                if (active > 0 || f.sort != Sort.POPULAR || vm.query.isNotBlank()) {
                    TextButton(onClick = { text = ""; vm.search("", filters = Browse()) }) { Text("Réinitialiser") }
                }
            }
        }
    }
}

@Composable
private fun FiltersPanel(vm: MainViewModel, f: Browse, onChange: (Browse) -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    Column(
        Modifier.fillMaxWidth().border(1.5.dp, ink, RoundedCornerShape(10.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Caption("Type")
            val types: List<Pair<SeriesType?, String>> = listOf(null to "Tout") + SeriesType.entries.map { it to if (it == SeriesType.MANHWA) "Webtoon (manhwa)" else it.label }
            PillFlow(types, { t -> if (t == null) f.types.isEmpty() else f.types == setOf(t) }, { t -> onChange(f.copy(types = setOfNotNull(t))) })
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Caption("Trier par")
            PillFlow(Sort.entries.map { it to it.label }, { it == f.sort }, { onChange(f.copy(sort = it)) })
        }
        if (vm.genres.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Caption("Genres")
                    Text(" · plusieurs possibles", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                PillFlow(vm.genres.map { it to it }, { it in f.genres }, { g -> onChange(f.copy(genres = if (g in f.genres) f.genres - g else f.genres + g)) })
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Caption("Chapitres")
            PillFlow(Length.entries.map { it to it.label }, { it == f.length }, { onChange(f.copy(length = it)) })
        }
    }
}

/** "Toutes" then one chip per enabled source; hidden with a single source. */
@Composable
private fun SourceChips(vm: MainViewModel, selected: String?, online: Boolean, onPick: (String?) -> Unit) {
    val data by vm.data.collectAsState()
    val enabled = data.sources.filter { it.enabled }
    if (enabled.size < 2) return
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { FilterChip(selected == null, { onPick(null) }, { Text("Toutes les sources") }, enabled = online) }
        items(enabled, key = { it.id }) { s -> FilterChip(selected == s.id, { onPick(s.id) }, { Text(s.name) }, enabled = online) }
    }
}

@Composable
private fun NoSource(vm: MainViewModel) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Empty("Aucune source active.")
        TextButton(onClick = { vm.open(Screen.Sources) }) { Text("Gérer les sources") }
    }
}

/** What a list says under a title: type (when mixed), chapters, views. */
private fun meta(s: app.grimoire.source.SeriesSummary, withType: Boolean, source: String?): String? = listOfNotNull(
    s.type?.label?.takeIf { withType },
    s.chapters?.let { if (it > 1) "$it chapitres" else "$it chapitre" },
    s.views?.takeIf { it > 0 }?.let { "${shortCount(it)} vues" },
    source,
).joinToString(" · ").ifBlank { null }

/** Infinite list of a [Lister] (Découvrir): rows with rank and an add button. */
@Composable
private fun ListingList(vm: MainViewModel, lister: Lister, ranked: Boolean, showSource: Boolean, emptyText: String) {
    val data by vm.data.collectAsState()
    val listing = lister.listing
    val list = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= list.layoutInfo.totalItemsCount - 6 } ?: false }
    }
    LaunchedEffect(nearEnd, listing.items.size) { if (nearEnd) lister.more() }
    LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 6.dp)) {
        items(listing.items.size, key = { listing.items[it].key }) { i ->
            val f = listing.items[i]
            SeriesRow(
                f.series.title, f.series.cover, f.source,
                meta = meta(f.series, withType = vm.category == Category.WEBTOON, source = if (showSource) data.sources.firstOrNull { it.id == f.source }?.name else null),
                rank = if (ranked) i + 1 else null,
                inLibrary = data.library.any { it.key == f.key },
                onToggle = { vm.toggleLibrary(f.source, f.series) },
                onClick = { vm.open(Screen.Series(f.source, f.series.slug, f.series.title, f.series.cover)) },
            )
        }
        item { ListingFooter(vm, lister, emptyText) }
    }
}

/** Infinite grid of a [Lister] (Recherche), under a [header] that scrolls with it. */
@Composable
private fun ListingGrid(vm: MainViewModel, lister: Lister, showSource: Boolean, emptyText: String, header: @Composable () -> Unit = {}) {
    val data by vm.data.collectAsState()
    val listing = lister.listing
    val grid = rememberLazyGridState()
    val nearEnd by remember {
        derivedStateOf { grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= grid.layoutInfo.totalItemsCount - 6 } ?: false }
    }
    LaunchedEffect(nearEnd, listing.items.size) { if (nearEnd) lister.more() }
    LazyVerticalGrid(
        state = grid,
        columns = GridCells.Adaptive(120.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { header() } }
        items(listing.items, key = { it.key }) { f ->
            SeriesCell(
                f.series.title, f.series.cover, f.source,
                tag = f.series.type?.label,
                subtitle = meta(f.series.copy(views = null, type = null), withType = false, source = if (showSource) data.sources.firstOrNull { it.id == f.source }?.name else null),
                onClick = { vm.open(Screen.Series(f.source, f.series.slug, f.series.title, f.series.cover)) },
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) { ListingFooter(vm, lister, emptyText) }
    }
}

/** Under a list: the errors of failing sources with a retry, loading, or the empty text. */
@Composable
private fun ListingFooter(vm: MainViewModel, lister: Lister, emptyText: String) {
    val data by vm.data.collectAsState()
    val listing = lister.listing
    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        listing.errors.forEach { (id, e) ->
            val name = data.sources.firstOrNull { it.id == id }?.name ?: id
            Text("$name : $e", color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
        when {
            listing.loading -> Loading()
            listing.errors.isNotEmpty() -> TextButton(onClick = { lister.retry() }) { Text("Réessayer") }
            listing.items.isEmpty() && !lister.hasNext -> Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun Empty(text: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun Modifier.tappable(onClick: () -> Unit): Modifier = clickable(onClick = onClick)
