package app.grimoire

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import app.grimoire.eink.EInk

/** How the pages of a chapter are sized in Défilement (Pages mode always shows a whole page). */
enum class PageFit(val raw: String, val label: String) {
    /** Pages (manga, ratio up to 2.5) fit the screen; long webtoon strips take the width. */
    AUTO("auto", "Auto"),
    WIDTH("width", "Largeur de l'écran"),
    SCREEN("screen", "Écran entier");

    companion object {
        fun of(raw: String?) = entries.firstOrNull { it.raw == raw } ?: AUTO
    }
}

/** Device-only preferences (not synced): they depend on the phone, not on the reader. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var wifiOnlyDownloads: Boolean
        get() = prefs.getBoolean("wifi_only", true)
        set(v) = prefs.edit().putBoolean("wifi_only", v).apply()

    var keepScreenOn: Boolean
        get() = prefs.getBoolean("keep_screen_on", true)
        set(v) = prefs.edit().putBoolean("keep_screen_on", v).apply()

    /** Pages mode reads right to left (Japanese manga). */
    var rightToLeft: Boolean
        get() = prefs.getBoolean("rtl", false)
        set(v) = prefs.edit().putBoolean("rtl", v).apply()

    var textSize: Int
        get() = prefs.getInt("text_size", 18)
        set(v) = prefs.edit().putInt("text_size", v).apply()

    /** When the library's chapter lists were last checked for new chapters. */
    var libraryCheckedAt: Long
        get() = prefs.getLong("library_checked_at", 0)
        set(v) = prefs.edit().putLong("library_checked_at", v).apply()


    /**
     * Where the book reader's menu button sits, as fractions of the free space (0, 1: bottom left).
     * Moved by dragging it.
     */
    var menuButtonX: Float
        get() = prefs.getFloat("menu_button_x", 0f)
        set(v) = prefs.edit().putFloat("menu_button_x", v).apply()

    var menuButtonY: Float
        get() = prefs.getFloat("menu_button_y", 1f)
        set(v) = prefs.edit().putFloat("menu_button_y", v).apply()

    private val tucked = mutableStateOf(prefs.getBoolean("menu_button_tucked", false))

    /** The menu button is put away on the side: only a thin tab shows at the screen's edge. */
    var menuButtonTucked: Boolean
        get() = tucked.value
        set(v) { tucked.value = v; prefs.edit().putBoolean("menu_button_tucked", v).apply() }

    /** Page colours of the book reader ([app.grimoire.book.BookTheme]); "auto" follows the app. */
    var bookTheme: String
        get() = prefs.getString("book_theme", "auto") ?: "auto"
        set(v) = prefs.edit().putString("book_theme", v).apply()

    private val fit = mutableStateOf(PageFit.of(prefs.getString("page_fit", null)))

    /** Size of manga pages in Défilement; Compose state, so an open reader follows a change. */
    var pageFit: PageFit
        get() = fit.value
        set(v) { fit.value = v; prefs.edit().putString("page_fit", v.raw).apply() }

    /**
     * The size chosen in the reader for one series, else the default: Auto for webtoons (long
     * strips take the width whatever the setting), the setting for mangas.
     */
    fun pageFitFor(series: String, kind: app.grimoire.source.Kind): PageFit =
        prefs.getString("page_fit:$series", null)?.let(PageFit::of) ?: if (kind == app.grimoire.source.Kind.MANGA) pageFit else PageFit.AUTO

    fun setPageFitFor(series: String, fit: PageFit) = prefs.edit().putString("page_fit:$series", fit.raw).apply()

    // Liseuse (e-ink) mode. Kept as Compose state too, so screens follow a change at once.
    private val eink = mutableStateOf(prefs.getBoolean("eink", EInk.isBoox))
    private val refreshEvery = mutableIntStateOf(prefs.getInt("eink_refresh_every", 6))
    private val contrast = mutableStateOf(prefs.getBoolean("eink_contrast", true))

    /** Liseuse mode: contrasted light theme, no animations; on by default on a Boox. */
    var einkMode: Boolean
        get() = eink.value
        set(v) { eink.value = v; prefs.edit().putBoolean("eink", v).apply() }

    /** The volume keys turn pages in the readers (page keys and arrows always do). */
    var volumeKeysTurnPages: Boolean
        get() = prefs.getBoolean("volume_keys", EInk.isBoox)
        set(v) = prefs.edit().putBoolean("volume_keys", v).apply()

    /** Liseuse mode: a full refresh (clears ghosting) every this many page turns; 0 never. */
    var einkRefreshEvery: Int
        get() = refreshEvery.intValue
        set(v) { refreshEvery.intValue = v; prefs.edit().putInt("eink_refresh_every", v).apply() }

    /** Liseuse mode: images more saturated and contrasted, for a colour e-ink screen. */
    var einkContrast: Boolean
        get() = contrast.value
        set(v) { contrast.value = v; prefs.edit().putBoolean("eink_contrast", v).apply() }
}
