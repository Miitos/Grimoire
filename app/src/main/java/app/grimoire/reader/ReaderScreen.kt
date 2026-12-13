package app.grimoire.reader

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.grimoire.GrimoireApp
import app.grimoire.PageFit
import app.grimoire.eink.Appear
import app.grimoire.eink.EInk
import app.grimoire.eink.Loading
import app.grimoire.eink.LocalEInk
import app.grimoire.eink.PageKeyHandler
import app.grimoire.eink.RefreshFlash
import app.grimoire.eink.RefreshFlashOverlay
import coil3.compose.SubcomposeAsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(model: ReaderModel, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as GrimoireApp
    var menu by remember { mutableStateOf(false) }
    Immersive(hidden = !menu, keepOn = app.settings.keepScreenOn)
    DisposableEffect(Unit) { onDispose { model.leave() } }
    BackHandler { onBack() }

    var page by remember(model.chapter) { mutableIntStateOf(model.startPage) }
    var pages by remember(model.chapter) { mutableIntStateOf(0) }
    val eink = LocalEInk.current
    val ink = inkColor()
    // On e-ink the pages are on white paper and the menu is black on white, without see-through.
    val bar = if (eink) Color.White else Color(0xE6101014)
    val flash = remember { RefreshFlash { if (eink) app.settings.einkRefreshEvery else 0 } }

    Box(Modifier.fillMaxSize().background(if (eink) Color.White else Color.Black)) {
        when (val content = model.loaded) {
            null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                val err = model.error
                if (err == null) Loading(color = ink)
                else Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                    Text(err, color = ink, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { model.load(model.chapter) }) { Text("Réessayer") }
                    OutlinedButton(onClick = onBack) { Text("Retour", color = ink) }
                }
            }
            is Loaded.Images -> {
                LaunchedEffect(content) { pages = content.pages.size }
                if (model.mode == Mode.SCROLL) {
                    ScrollReader(model, content, flash, onMenu = { menu = !menu }, onPage = { page = it })
                } else {
                    PagesReader(model, content, rtl = app.settings.rightToLeft, flash, onMenu = { menu = !menu }, onPage = { page = it })
                }
            }
            is Loaded.Text -> TextReader(model, content, app.settings.textSize, flash, onMenu = { menu = !menu })
        }

        Appear(menu, modifier = Modifier.align(Alignment.TopCenter)) {
            Column {
                Row(
                    Modifier.fillMaxWidth().background(bar).statusBarsPadding().padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour", tint = ink) }
                    Column(Modifier.weight(1f)) {
                        Text(model.details.title, color = ink, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(model.chapter.name, color = if (eink) ink else ink.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                }
                if (eink) Box(Modifier.fillMaxWidth().height(1.dp).background(Color.Black))
            }
        }
        Appear(menu, modifier = Modifier.align(Alignment.BottomCenter)) {
            Column {
                if (eink) Box(Modifier.fillMaxWidth().height(1.dp).background(Color.Black))
                Column(Modifier.fillMaxWidth().background(bar).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (pages > 1 && model.loaded is Loaded.Images) {
                        Text("Page ${page + 1} / $pages", color = ink, style = MaterialTheme.typography.labelMedium)
                    }
                    // In Pages mode a whole page always shows: the size only matters in Défilement.
                    if (model.mode == Mode.SCROLL && model.loaded is Loaded.Images) {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Taille", color = ink, style = MaterialTheme.typography.labelLarge)
                            PageFit.entries.forEach { f ->
                                FilterChip(model.pageFit == f, { model.switchPageFit(f) }, { Text(f.label) })
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = { model.previous?.let { model.load(it) } }, enabled = model.previous != null) {
                            Icon(Icons.Default.SkipPrevious, "Chapitre précédent", tint = ink)
                        }
                        Mode.entries.forEach { m ->
                            FilterChip(model.mode == m, { model.switchMode(m) }, { Text(m.label) })
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { model.next?.let { model.load(it) } }, enabled = model.next != null) {
                            Icon(Icons.Default.SkipNext, "Chapitre suivant", tint = ink)
                        }
                    }
                }
            }
        }
        RefreshFlashOverlay(flash)
    }
}

/** Text and icons over the pages: white on the black reader, black on e-ink's white paper. */
@Composable
private fun inkColor() = if (LocalEInk.current) Color.Black else Color.White

/** Hides the system bars while reading, and keeps the screen on if asked. */
@Composable
internal fun Immersive(hidden: Boolean, keepOn: Boolean) {
    val view = LocalView.current
    val window = (view.context as? Activity)?.window
    DisposableEffect(hidden) {
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (hidden) controller.hide(WindowInsetsCompat.Type.systemBars()) else controller.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (window != null) WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun Page(model: Any, headers: Map<String, String>, modifier: Modifier, scale: ContentScale, screenHeight: androidx.compose.ui.unit.Dp? = null, fit: PageFit = PageFit.AUTO) {
    val context = LocalContext.current
    val app = context.applicationContext as GrimoireApp
    val eink = LocalEInk.current
    val ink = inkColor()
    var attempt by remember { mutableIntStateOf(0) }
    // Height / width of the loaded image: a page (manga, up to 2.5) or a long strip (webtoon, 8 and more).
    var ratio by remember(model) { mutableFloatStateOf(0f) }
    val fitScreen = screenHeight != null && when (fit) {
        PageFit.SCREEN -> true
        PageFit.WIDTH -> false
        PageFit.AUTO -> ratio > 0f && ratio <= 2.5f
    }
    val request = remember(model, attempt) {
        ImageRequest.Builder(context).data(model)
            .apply { if (headers.isNotEmpty()) httpHeaders(NetworkHeaders.Builder().apply { headers.forEach { (k, v) -> set(k, v) } }.build()) }
            .memoryCacheKey("$model#$attempt")
            .build()
    }
    SubcomposeAsyncImage(
        model = request, contentDescription = null,
        contentScale = if (fitScreen) ContentScale.Fit else scale,
        modifier = if (fitScreen && screenHeight != null) modifier.heightIn(max = screenHeight) else modifier,
        onSuccess = { state ->
            val image = state.result.image
            if (image.width > 0) ratio = image.height.toFloat() / image.width
        },
        colorFilter = if (eink && app.settings.einkContrast) EInk.imageFilter else null,
        // Pages are shrunk to the screen: the best filtering keeps their thin lines whole.
        filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
        loading = { Box(Modifier.fillMaxWidth().heightIn(min = 420.dp), Alignment.Center) { Loading(color = if (eink) ink else ink.copy(alpha = 0.6f)) } },
        error = {
            Box(Modifier.fillMaxWidth().heightIn(min = 300.dp), Alignment.Center) {
                TextButtonWhite("Image non chargée · Réessayer") { attempt++ }
            }
        },
    )
}

@Composable
private fun TextButtonWhite(text: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick) { Text(text, color = inkColor()) }
}

/**
 * Webtoons: pages one under the other. Pinch to zoom; zoomed in, one finger pans (sideways here,
 * up and down through the list), double tap goes back to the full width. A tap opens the menu.
 */
@Composable
private fun ScrollReader(model: ReaderModel, content: Loaded.Images, flash: RefreshFlash, onMenu: () -> Unit, onPage: (Int) -> Unit) {
    val list = rememberLazyListState(initialFirstVisibleItemIndex = model.startPage.coerceIn(0, content.pages.lastIndex.coerceAtLeast(0)))
    var scale by remember(model.chapter) { mutableFloatStateOf(1f) }
    var offsetX by remember(model.chapter) { mutableFloatStateOf(0f) }
    val eink = LocalEInk.current
    var height by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    // E-ink: the strip moves at once, page by page: a page that fits shows whole, its top at the
    // top of the screen; a taller one goes by whole screens. Nothing of the previous screen stays.
    fun screen(direction: Int) {
        if (height <= 0) return
        if (scale > 1f) {
            list.dispatchRawDelta(direction * height * 0.9f / scale)
        } else {
            scope.launch { pageStep(list, direction, height) }
        }
        flash.pageTurned()
    }
    PageKeyHandler { screen(it) }
    // The screen's height: a page fitted to the screen is at most this tall (Paramètres › Taille des pages).
    val screenHeight = with(androidx.compose.ui.platform.LocalDensity.current) { height.toDp() }.takeIf { height > 0 }

    LaunchedEffect(list, model.chapter) {
        snapshotFlow {
            val info = list.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            // At the end of the list the last page counts as reached.
            if (lastVisible >= content.pages.lastIndex && !list.canScrollForward) content.pages.lastIndex else list.firstVisibleItemIndex
        }.distinctUntilChanged().collect { p ->
            onPage(p)
            model.onPage(p, content.pages.size)
        }
    }

    Box(
        Modifier.fillMaxSize()
            .onSizeChanged { height = it.height }
            .pointerInput(model.chapter) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val fingers = event.changes.count { it.pressed }
                        val maxX = (scale - 1f) * size.width / 2f
                        if (fingers >= 2) {
                            scale = (scale * event.calculateZoom()).coerceIn(1f, 4f)
                            val pan = event.calculatePan()
                            offsetX = (offsetX + pan.x).coerceIn(-(scale - 1f) * size.width / 2f, (scale - 1f) * size.width / 2f)
                            list.dispatchRawDelta(-pan.y / scale)
                            event.changes.forEach { it.consume() }
                        } else if (fingers == 1 && scale > 1f) {
                            val pan = event.calculatePan()
                            if (pan.x != 0f || pan.y != 0f) {
                                offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                                list.dispatchRawDelta(-pan.y / scale)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .pointerInput(model.chapter, eink) {
                detectTapGestures(
                    onTap = { pos ->
                        // E-ink: the top and bottom thirds move by a screen, the middle shows the menu.
                        when {
                            eink && pos.y < size.height / 3f -> screen(-1)
                            eink && pos.y > size.height * 2f / 3f -> screen(1)
                            else -> onMenu()
                        }
                    },
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offsetX = 0f
                        } else {
                            scale = 2f
                        }
                    },
                )
            },
    ) {
        LazyColumn(
            state = list,
            userScrollEnabled = scale == 1f,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offsetX
            },
        ) {
            itemsIndexed(content.pages, key = { i, _ -> "${model.chapter.id}-$i" }) { _, p ->
                Page(p, content.headers, Modifier.fillMaxWidth(), ContentScale.FillWidth, screenHeight, model.pageFit)
            }
            item(key = "end-${model.chapter.id}") { ChapterEnd(model) }
        }
    }
}

/**
 * One step of the webtoon strip on e-ink, [direction] +1 down or -1 up, the screen being [height]
 * pixels: to the top of the next page when it starts on screen, else by a whole screen; back, to
 * the top of the current page, else to the previous page (its end when it is taller than the screen).
 */
private suspend fun pageStep(list: androidx.compose.foundation.lazy.LazyListState, direction: Int, height: Int) {
    val items = list.layoutInfo.visibleItemsInfo
    if (items.isEmpty()) return
    if (direction > 0) {
        val next = items.firstOrNull { it.offset > 0 }
        list.dispatchRawDelta(if (next != null && next.offset < height) next.offset.toFloat() else height.toFloat())
        return
    }
    val first = items.first()
    when {
        first.offset < 0 && -first.offset <= height -> list.dispatchRawDelta(first.offset.toFloat())
        first.offset < 0 -> list.dispatchRawDelta(-height.toFloat())
        first.index > 0 -> {
            list.scrollToItem(first.index - 1)
            val previous = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == first.index - 1 }
            if (previous != null && previous.size > height) list.dispatchRawDelta((previous.size - height).toFloat())
        }
    }
}

/** Manga: one page per screen, swiped (right to left if asked); taps on the sides turn the page. */
@Composable
private fun PagesReader(model: ReaderModel, content: Loaded.Images, rtl: Boolean, flash: RefreshFlash, onMenu: () -> Unit, onPage: (Int) -> Unit) {
    val count = content.pages.size + 1 // + the end card
    val pager = rememberPagerState(initialPage = model.startPage.coerceIn(0, count - 1)) { count }
    val scope = rememberCoroutineScope()
    var scale by remember(model.chapter) { mutableFloatStateOf(1f) }
    var offset by remember(model.chapter) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val eink = LocalEInk.current

    /** Next (+1) or previous (-1) page: at once on e-ink, sliding otherwise. Past the end card, the next chapter. */
    fun turn(direction: Int) {
        val target = pager.currentPage + direction
        if (target >= count) {
            model.next?.let { model.load(it) }
            return
        }
        val page = target.coerceIn(0, count - 1)
        scope.launch { if (eink) pager.scrollToPage(page) else pager.animateScrollToPage(page) }
    }
    PageKeyHandler { turn(it) }

    LaunchedEffect(pager, model.chapter) {
        var first = true
        snapshotFlow { pager.currentPage }.collect { p ->
            if (!first) flash.pageTurned()
            first = false
            scale = 1f
            offset = androidx.compose.ui.geometry.Offset.Zero
            val pageIndex = p.coerceAtMost(content.pages.lastIndex)
            onPage(pageIndex)
            model.onPage(pageIndex, content.pages.size)
        }
    }

    Box(
        Modifier.fillMaxSize()
            .pointerInput(model.chapter) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    // E-ink: the pager does not slide; a swipe is measured here and turns the page at once.
                    var swipe = androidx.compose.ui.geometry.Offset.Zero
                    var swiping = eink
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || scale > 1f) swiping = false
                        if (swiping && fingers == 1) {
                            swipe += event.calculatePan()
                            if (swipe.getDistance() > viewConfiguration.touchSlop) event.changes.forEach { it.consume() }
                        }
                        if (fingers >= 2 || (fingers == 1 && scale > 1f)) {
                            if (fingers >= 2) scale = (scale * event.calculateZoom()).coerceIn(1f, 4f)
                            val pan = event.calculatePan()
                            if (fingers >= 2 || pan != androidx.compose.ui.geometry.Offset.Zero) {
                                val maxX = (scale - 1f) * size.width / 2f
                                val maxY = (scale - 1f) * size.height / 2f
                                offset = androidx.compose.ui.geometry.Offset(
                                    (offset.x + pan.x).coerceIn(-maxX, maxX), (offset.y + pan.y).coerceIn(-maxY, maxY),
                                )
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    if (swiping && kotlin.math.abs(swipe.x) > 48.dp.toPx() && kotlin.math.abs(swipe.x) > kotlin.math.abs(swipe.y)) {
                        // A swipe towards the start of the reading direction brings the next page.
                        val forward = if (rtl) swipe.x > 0 else swipe.x < 0
                        turn(if (forward) 1 else -1)
                    }
                }
            }
            .pointerInput(model.chapter, rtl) {
                detectTapGestures(
                    onTap = { pos ->
                        val third = size.width / 3f
                        val forward = if (rtl) pos.x < third else pos.x > 2 * third
                        val backward = if (rtl) pos.x > 2 * third else pos.x < third
                        when {
                            scale > 1f || (!forward && !backward) -> onMenu()
                            forward -> turn(1)
                            else -> turn(-1)
                        }
                    },
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = androidx.compose.ui.geometry.Offset.Zero
                        } else {
                            scale = 2f
                        }
                    },
                )
            },
    ) {
        HorizontalPager(
            state = pager,
            reverseLayout = rtl,
            userScrollEnabled = scale == 1f && !eink,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize(),
        ) { i ->
            if (i == content.pages.size) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { ChapterEnd(model) }
            } else {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    if (i == pager.currentPage) {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                }, Alignment.Center) {
                    Page(content.pages[i], content.headers, Modifier.fillMaxSize(), ContentScale.Fit)
                }
            }
        }
    }
}

@Composable
private fun ChapterEnd(model: ReaderModel) {
    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Fin · ${model.chapter.name}", color = inkColor(), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(16.dp))
        val next = model.next
        if (next != null) Button(onClick = { model.load(next) }) { Text("Suivant : ${next.name}") }
        else Text("Dernier chapitre disponible", color = inkColor().copy(alpha = if (LocalEInk.current) 1f else 0.7f))
    }
}

/** Regular books: paragraphs, at the chosen size. */
@Composable
private fun TextReader(model: ReaderModel, content: Loaded.Text, size: Int, flash: RefreshFlash, onMenu: () -> Unit) {
    val list = rememberLazyListState()
    val eink = LocalEInk.current
    var height by remember { mutableIntStateOf(0) }
    fun screen(direction: Int) {
        if (height <= 0) return
        list.dispatchRawDelta(direction * height * 0.9f)
        flash.pageTurned()
    }
    PageKeyHandler { screen(it) }
    LaunchedEffect(list, model.chapter) {
        snapshotFlow { !list.canScrollForward }.distinctUntilChanged().collect { end ->
            model.onPage(if (end) content.paragraphs.lastIndex else list.firstVisibleItemIndex, content.paragraphs.size)
        }
    }
    LazyColumn(
        state = list,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 48.dp),
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .onSizeChanged { height = it.height }
            .pointerInput(eink) {
                detectTapGestures(onTap = { pos ->
                    when {
                        eink && pos.y < this.size.height / 3f -> screen(-1)
                        eink && pos.y > this.size.height * 2f / 3f -> screen(1)
                        else -> onMenu()
                    }
                })
            },
    ) {
        itemsIndexed(content.paragraphs) { _, p ->
            Text(p, fontSize = size.sp, lineHeight = (size * 1.5f).sp, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(bottom = 12.dp))
        }
        item { ChapterEndText(model) }
    }
}

@Composable
private fun ChapterEndText(model: ReaderModel) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val next = model.next
        if (next != null) Button(onClick = { model.load(next) }) { Text("Suivant : ${next.name}") }
    }
}
