package app.grimoire.eink

import android.os.Build
import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import kotlinx.coroutines.delay

/**
 * E-ink screens (Boox Color and other Onyx readers): what changes when the app runs on one.
 * Every animation costs a slow, ghosting screen refresh there, so the "liseuse" mode shows
 * things at once (no fades, no sliding pages, no spinning wheels), uses a contrasted light theme,
 * turns pages with the device's buttons, and can clear the ghosting with a full refresh.
 */
object EInk {
    /** Onyx Boox readers report "ONYX" as manufacturer; the brand or model says Boox on some. */
    val isBoox: Boolean = listOf(Build.MANUFACTURER, Build.BRAND, Build.MODEL)
        .any { it.orEmpty().contains("onyx", ignoreCase = true) || it.orEmpty().contains("boox", ignoreCase = true) }

    /**
     * Images for a colour e-ink screen (Kaleido): its colours are pale and its thin lines faint, so
     * pages and covers are shown more saturated (colour only: no effect on black and white) and a
     * little darker. The darkening keeps white as it is and every grey distinct: a contrast around
     * mid-grey would turn the screentones of a manga white and its dark greys into black blocks.
     */
    val imageFilter: ColorFilter by lazy {
        val c = 1.15f
        val t = 255f * (1f - c)
        val contrast = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        val saturation = ColorMatrix().apply { setToSaturation(1.5f) }
        contrast.timesAssign(saturation)
        ColorFilter.colorMatrix(contrast)
    }
}

/** True in "liseuse" mode; given by [app.grimoire.ui.GrimoireTheme]. */
val LocalEInk = staticCompositionLocalOf { false }

/** Shows or hides at once in liseuse mode, with a fade otherwise. */
@Composable
fun Appear(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (LocalEInk.current) {
        if (visible) Box(modifier) { content() }
    } else {
        AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) { content() }
    }
}

/** A loading wheel, or a still "Chargement…" in liseuse mode (a spinning wheel refreshes the screen without end). */
@Composable
fun Loading(modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    if (LocalEInk.current) {
        Text("Chargement…", modifier = modifier, color = if (color == Color.Unspecified) LocalContentColor.current else color, style = MaterialTheme.typography.labelLarge)
    } else if (color == Color.Unspecified) {
        CircularProgressIndicator(modifier)
    } else {
        CircularProgressIndicator(modifier, color = color)
    }
}

/** An endless progress bar, or a still line of text in liseuse mode. */
@Composable
fun LoadingBar(modifier: Modifier = Modifier) {
    if (LocalEInk.current) Text("Chargement…", modifier = modifier, style = MaterialTheme.typography.labelMedium)
    else LinearProgressIndicator(modifier.fillMaxWidth())
}

/**
 * Physical buttons that turn pages: the volume keys (if allowed in the settings), the page keys
 * some readers and covers send, and a keyboard's arrows. The reader on screen registers itself
 * with [PageKeyHandler]; [app.grimoire.MainActivity] hands it the keys.
 */
object PageKeys {
    var handler: ((Int) -> Unit)? = null

    fun isVolume(code: Int) = code == KeyEvent.KEYCODE_VOLUME_DOWN || code == KeyEvent.KEYCODE_VOLUME_UP

    /** +1 forward, -1 back, null for any other key. */
    fun direction(code: Int): Int? = when (code) {
        KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_MEDIA_NEXT -> 1
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_MEDIA_PREVIOUS -> -1
        else -> null
    }
}

/** While on screen, the page keys call [onTurn] with +1 (forward) or -1 (back). */
@Composable
fun PageKeyHandler(onTurn: (Int) -> Unit) {
    val current by rememberUpdatedState(onTurn)
    DisposableEffect(Unit) {
        val handler: (Int) -> Unit = { current(it) }
        PageKeys.handler = handler
        onDispose { if (PageKeys.handler === handler) PageKeys.handler = null }
    }
}

/**
 * Clears e-ink ghosting: after every [every] page turns (0: never), the screen goes black for an
 * instant, which makes the reader redraw the whole page cleanly.
 */
class RefreshFlash(private val every: () -> Int) {
    var flashing by mutableStateOf(false)
        private set
    private var turns = 0

    fun pageTurned() {
        val n = every()
        if (n <= 0) return
        if (++turns >= n) {
            turns = 0
            flashing = true
        }
    }

    internal fun done() {
        flashing = false
    }
}

/** Draws the black instant of [flash]; put it last, above the page. */
@Composable
fun RefreshFlashOverlay(flash: RefreshFlash) {
    if (flash.flashing) {
        Box(Modifier.fillMaxSize().background(Color.Black))
        LaunchedEffect(Unit) {
            delay(150)
            flash.done()
        }
    }
}
