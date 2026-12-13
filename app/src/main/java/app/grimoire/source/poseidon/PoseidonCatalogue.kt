package app.grimoire.source.poseidon

import app.grimoire.source.Browse
import app.grimoire.source.Http
import app.grimoire.source.SeriesPage
import app.grimoire.source.SeriesSummary
import app.grimoire.source.SeriesType
import app.grimoire.source.Sort
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import org.jsoup.Jsoup
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale

/**
 * Poseidon's whole catalogue (about 800 series), loaded once an hour, so Découvrir and Recherche
 * can filter and sort it on the phone: the site's search API gives every series with its views,
 * chapter count and genres (newest first), its type pages give which ones are mangas or manhuas
 * (the rest are manhwas), and its "latest chapters" feed gives the order of Nouveautés.
 */
class PoseidonCatalogue(private val base: String, private val http: Http) {
    data class Entry(
        val slug: String,
        val title: String,
        val cover: String,
        val views: Int,
        val chapters: Int,
        val genres: Set<String>,
        /** Rank in the search API: 0 = the latest added. */
        val added: Int,
        val type: SeriesType,
    )

    private class Data(val entries: List<Entry>, val at: Long) {
        val bySlug = entries.associateBy { it.slug }
    }

    private val mutex = Mutex()
    private var data: Data? = null
    /** Genre name → its page slug on the site. */
    private var genrePages: Map<String, String>? = null
    /** Genre name → its id in the search API. */
    private val genreIds = mutableMapOf<String, String>()
    /** The "latest chapters" feed read so far: series in order, and the next page. */
    private val latest = mutableListOf<String>()
    private var latestPage = 1
    private var latestEnded = false
    private var latestAt = 0L

    private val file get() = cacheDir?.let { File(it, "poseidon-" + base.hashCode().toUInt().toString(16) + ".json") }

    private suspend fun load(): Data = mutex.withLock {
        data?.takeIf { System.currentTimeMillis() - it.at < TTL }?.let { return it }
        if (data == null) read()?.takeIf { System.currentTimeMillis() - it.at < DISK_TTL }?.let { data = it; return it }
        fetch().also { d -> data = d; write(d) }
    }

    private fun read(): Data? = runCatching {
        val o = JSONObject(file?.takeIf { it.exists() }?.readText() ?: return null)
        val a = o.getJSONArray("entries")
        Data(
            List(a.length()) { i ->
                val e = a.getJSONObject(i)
                val g = e.getJSONArray("g")
                Entry(
                    e.getString("s"), e.getString("t"), e.getString("c"), e.getInt("v"), e.getInt("n"),
                    List(g.length()) { g.getString(it) }.toSet(), e.getInt("a"), SeriesType.valueOf(e.getString("y")),
                )
            },
            o.getLong("at"),
        )
    }.getOrNull()

    private fun write(d: Data) {
        val f = file ?: return
        runCatching {
            val a = JSONArray()
            d.entries.forEach { e ->
                a.put(
                    JSONObject().put("s", e.slug).put("t", e.title).put("c", e.cover).put("v", e.views).put("n", e.chapters)
                        .put("g", JSONArray(e.genres.toList())).put("a", e.added).put("y", e.type.name),
                )
            }
            f.writeText(JSONObject().put("at", d.at).put("entries", a).toString())
        }
    }

    private suspend fun fetch(): Data =
        coroutineScope {
            val first = async { searchPage(1) }
            val mangas = async { typeSlugs("manga") }
            val manhuas = async { typeSlugs("manhua") }
            val (items, pages) = first.await()
            val rest = (2..pages).map { p -> async { searchPage(p).first } }.awaitAll().flatten()
            val m = mangas.await()
            val h = manhuas.await()
            val seen = HashSet<String>()
            val entries = (items + rest).filter { seen.add(it.slug) }.mapIndexed { i, e ->
                e.copy(added = i, type = if (e.slug in m) SeriesType.MANGA else if (e.slug in h) SeriesType.MANHUA else SeriesType.MANHWA)
            }
            Data(entries, System.currentTimeMillis())
        }

    private suspend fun searchPage(page: Int, query: String = ""): Pair<List<Entry>, Int> =
        PoseidonParser.catalogue(http.get("$base/api/search?q=${URLEncoder.encode(query, "UTF-8")}&page=$page&limit=50"), base)

    /** Every series of a type page (/genres/manga), following its pages. */
    private suspend fun typeSlugs(type: String): Set<String> = coroutineScope {
        val html = http.get("$base/genres/$type")
        val first = PoseidonParser.genre(html, base)
        val slugs = first.items.mapTo(HashSet()) { it.slug }
        if (!first.hasNext || first.items.isEmpty()) return@coroutineScope slugs
        // "112 séries" on the first page says how many pages follow.
        val total = Regex("(\\d+)\\s*séries").find(Jsoup.parse(html).text())?.groupValues?.get(1)?.toIntOrNull()
        if (total != null) {
            val pages = (total + first.items.size - 1) / first.items.size
            (2..pages.coerceAtMost(40)).map { p -> async { PoseidonParser.genre(http.get("$base/genres/$type?page=$p"), base).items } }
                .awaitAll().forEach { list -> list.mapTo(slugs) { it.slug } }
        } else {
            var page = 2
            while (page <= 40) {
                val p = PoseidonParser.genre(http.get("$base/genres/$type?page=$page"), base)
                p.items.mapTo(slugs) { it.slug }
                if (!p.hasNext || p.items.isEmpty()) break
                page++
            }
        }
        slugs
    }

    suspend fun genres(): List<String> = genrePagesOrLoad().keys.toList()

    /** The type of every series, as the site's type pages sort them. */
    suspend fun types(): Map<String, SeriesType> = load().entries.associate { it.slug to it.type }

    /** The type of a series if the catalogue is already in memory or on disk; never fetches. */
    fun knownType(slug: String): SeriesType? = (data ?: read()?.also { data = it })?.bySlug?.get(slug)?.type

    private suspend fun genrePagesOrLoad(): Map<String, String> = genrePages ?: PoseidonParser.genreList(http.get("$base/genres"))
        .filterValues { it !in TYPE_PAGES }.also { genrePages = it }

    /**
     * The search API names genres by id only: the id of a genre is the one shared by every series
     * of its page.
     */
    private suspend fun genreId(name: String, d: Data): String? {
        genreIds[name]?.let { return it }
        val page = genrePagesOrLoad()[name] ?: return null
        val slugs = PoseidonParser.genre(http.get("$base/genres/$page"), base).items.map { it.slug }
        val sets = slugs.mapNotNull { d.bySlug[it]?.genres }
        if (sets.isEmpty()) return null
        val common = sets.reduce { a, b -> a intersect b }
        // Several shared ids (a small genre inside a bigger one): the rarest is the genre itself.
        val id = common.minByOrNull { g -> d.entries.count { g in it.genres } } ?: return null
        genreIds[name] = id
        return id
    }

    suspend fun browse(b: Browse, page: Int): SeriesPage {
        val d = load()
        val ids = b.genres.mapNotNull { genreId(it, d) }.toSet()
        if (b.genres.isNotEmpty() && ids.isEmpty()) return SeriesPage(emptyList(), false)
        val found = if (b.query.isBlank()) null else matching(b.query, d)
        val keep: (Entry) -> Boolean = { e ->
            (b.types.isEmpty() || e.type in b.types) &&
                (ids.isEmpty() || e.genres.any { it in ids }) &&
                e.chapters in b.length &&
                (found == null || e.slug in found)
        }
        val from = (page - 1) * PAGE
        val list: List<Entry> = when (b.sort) {
            Sort.LATEST -> return latest(d, keep, from)
            Sort.POPULAR -> d.entries.filter(keep).sortedByDescending { it.views }
            Sort.RECENT -> d.entries.filter(keep).sortedBy { it.added }
            Sort.ALPHA -> d.entries.filter(keep).sortedBy { fold(it.title) }
            Sort.CHAPTERS -> d.entries.filter(keep).sortedByDescending { it.chapters }
        }
        return SeriesPage(list.drop(from).take(PAGE).map(::summary), hasNext = list.size > from + PAGE)
    }

    /** Series whose title holds the words, plus what the site's own search finds (other titles). */
    private suspend fun matching(query: String, d: Data): Set<String> {
        val words = fold(query).split(' ').filter { it.isNotBlank() }
        val local = d.entries.filter { e -> fold(e.title).let { t -> words.all { it in t } } }.map { it.slug }
        val remote = runCatching { searchPage(1, query).first.map { it.slug } }.getOrDefault(emptyList())
        return (local + remote).toSet()
    }

    /** Nouveautés: the latest chapters feed, read further until the page is full of kept series. */
    private suspend fun latest(d: Data, keep: (Entry) -> Boolean, from: Int): SeriesPage = mutex.withLock {
        if (System.currentTimeMillis() - latestAt > LATEST_TTL || from == 0) {
            latest.clear(); latestPage = 1; latestEnded = false; latestAt = System.currentTimeMillis()
        }
        var fetched = 0
        fun kept() = latest.mapNotNull { d.bySlug[it] }.filter(keep)
        while (!latestEnded && kept().size < from + PAGE && fetched < MAX_FEED_PAGES) {
            val slugs = PoseidonParser.latestSlugs(http.get("$base/api/manga/lastchapters?limit=16&page=$latestPage"))
            fetched++
            latestPage++
            if (slugs.isEmpty()) latestEnded = true
            slugs.forEach { if (it !in latest) latest += it }
        }
        val all = kept()
        SeriesPage(all.drop(from).take(PAGE).map(::summary), hasNext = !latestEnded || all.size > from + PAGE)
    }

    private fun summary(e: Entry) = SeriesSummary(e.slug, e.title, e.cover, e.type, e.chapters, e.views)

    companion object {
        private const val TTL = 3_600_000L
        /** On disk, kept half a day: the app opens on it at once (views and counts move slowly). */
        private const val DISK_TTL = 12 * 3_600_000L

        /** Where the catalogue is kept between launches; set by the app. */
        @Volatile var cacheDir: File? = null
        private const val LATEST_TTL = 600_000L
        private const val PAGE = 24
        private const val MAX_FEED_PAGES = 12
        private val TYPE_PAGES = setOf("manga", "manhua", "manhwa")

        private val shared = mutableMapOf<String, PoseidonCatalogue>()

        /** One catalogue per site address, kept when the source is rebuilt. */
        @Synchronized
        fun of(base: String, http: Http) = shared.getOrPut(base) { PoseidonCatalogue(base, http) }

        fun fold(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").lowercase(Locale.FRENCH).replace(Regex("[^a-z0-9]+"), " ").trim()
    }
}

/** The JSON and HTML pieces of the catalogue, kept here so they can be tested on saved pages. */
internal fun PoseidonParser.catalogue(json: String, base: String): Pair<List<PoseidonCatalogue.Entry>, Int> {
    val o = JSONObject(json)
    val a = o.optJSONArray("mangas")
    val items = List(a?.length() ?: 0) { i ->
        val m = a!!.getJSONObject(i)
        val slug = m.getString("slug")
        val cats = m.optJSONArray("categories")
        PoseidonCatalogue.Entry(
            slug = slug,
            title = m.optString("title"),
            cover = "$base/api/covers/$slug.webp",
            views = m.optInt("viewCount"),
            chapters = m.optJSONObject("_count")?.optInt("chapters") ?: 0,
            genres = List(cats?.length() ?: 0) { cats!!.getJSONObject(it).optString("categoryId") }.filter { it.isNotBlank() }.toSet(),
            added = 0,
            type = SeriesType.MANHWA,
        )
    }
    return items to o.optInt("pages", 1).coerceIn(1, 60)
}

/** The genres page: name → slug of each genre's own page. */
internal fun PoseidonParser.genreList(html: String): Map<String, String> =
    Jsoup.parse(html).select("a[href^=/genres/]").mapNotNull { a ->
        val slug = a.attr("href").removePrefix("/genres/").substringBefore("?").substringBefore("/")
        val name = (a.selectFirst("h3") ?: a).text().trim()
        if (slug.isBlank() || name.isBlank()) null else name.lowercase(Locale.FRENCH).replaceFirstChar { it.titlecase(Locale.FRENCH) } to slug
    }.distinctBy { it.second }.toMap()

internal fun PoseidonParser.latestSlugs(json: String): List<String> {
    val a = JSONObject(json).optJSONArray("data") ?: return emptyList()
    return List(a.length()) { a.getJSONObject(it).optString("slug") }.filter { it.isNotBlank() }
}
