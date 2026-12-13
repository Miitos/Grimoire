package app.grimoire.source

/** How chapters of a series are best read: the reader's default mode follows it. */
enum class Kind(val raw: String) {
    MANGA("manga"), WEBTOON("webtoon"), NOVEL("novel");

    companion object {
        fun of(raw: String?) = entries.firstOrNull { it.raw == raw } ?: WEBTOON
    }
}

/**
 * A series in a list. [type], [chapters] and [views] are known only to sources that list them
 * (shown under the cover); null otherwise.
 */
data class SeriesSummary(
    val slug: String,
    val title: String,
    val cover: String?,
    val type: SeriesType? = null,
    val chapters: Int? = null,
    val views: Int? = null,
)

/** The kind of comic, as the sites sort them: Japanese manga, Korean manhwa (webtoon), Chinese manhua. */
enum class SeriesType(val label: String) { MANGA("Manga"), MANHWA("Webtoon"), MANHUA("Manhua") }

/** Orders of Explorer. */
enum class Sort(val label: String) {
    POPULAR("Populaires"), LATEST("Nouveaux chapitres"), RECENT("Ajouts récents"), ALPHA("A → Z"), CHAPTERS("Plus longs")
}

/** Ranges of the number of chapters. */
enum class Length(val label: String, val min: Int, val max: Int) {
    ALL("Tous", 0, Int.MAX_VALUE), SHORT("< 50", 0, 49), MID("50 – 200", 50, 200), LONG("200 +", 201, Int.MAX_VALUE);

    operator fun contains(n: Int) = n in min..max
}

/** What to list: [types] and [genres] empty mean all; several genres = any of them. */
data class Browse(
    val types: Set<SeriesType> = emptySet(),
    val sort: Sort = Sort.POPULAR,
    val genres: Set<String> = emptySet(),
    val length: Length = Length.ALL,
    val query: String = "",
) {
    val filtered get() = types.isNotEmpty() || genres.isNotEmpty() || length != Length.ALL
}

data class SeriesPage(val items: List<SeriesSummary>, val hasNext: Boolean)

/** [id] is the source's own chapter id (Poseidon: the number as text); [locked] = premium, not readable. */
data class ChapterInfo(
    val id: String,
    val name: String,
    val number: Float,
    val date: Long,
    val locked: Boolean = false,
)

data class SeriesDetails(
    val slug: String,
    val title: String,
    val cover: String?,
    val author: String? = null,
    val artist: String? = null,
    val status: String? = null,
    val genres: List<String> = emptyList(),
    val description: String? = null,
    val kind: Kind = Kind.WEBTOON,
    /** Newest first. */
    val chapters: List<ChapterInfo> = emptyList(),
)

sealed interface ChapterContent {
    data class Images(val urls: List<String>) : ChapterContent
    /** For sources of regular books: the chapter's paragraphs. */
    data class Text(val paragraphs: List<String>) : ChapterContent
}

/** A source the user added: a [type] from the catalog, with its address and options. */
data class SourceConfig(
    val id: String,
    val type: String,
    val name: String,
    val baseUrl: String,
    val enabled: Boolean = true,
    val options: Map<String, String> = emptyMap(),
)

interface Source {
    val config: SourceConfig
    suspend fun popular(page: Int): SeriesPage
    suspend fun latest(page: Int): SeriesPage
    suspend fun search(query: String, page: Int): SeriesPage
    /** Slug → type of the series the source lists, to sort the library into shelves; empty if unknown. */
    suspend fun types(): Map<String, SeriesType> = emptyMap()
    /** The genres [browse] can filter on; empty for a source without filters. */
    suspend fun genres(): List<String> = emptyList()
    /**
     * A filtered, ordered list. Without filters of its own, a source gives its search, its
     * popular list or its latest one; with filters it cannot apply, nothing.
     */
    suspend fun browse(b: Browse, page: Int): SeriesPage = when {
        b.filtered -> SeriesPage(emptyList(), hasNext = false)
        b.query.isNotBlank() -> search(b.query, page)
        b.sort == Sort.LATEST || b.sort == Sort.RECENT -> latest(page)
        else -> popular(page)
    }
    suspend fun details(slug: String): SeriesDetails
    suspend fun content(slug: String, chapter: ChapterInfo): ChapterContent
    /** Headers to send with every image of this source. */
    fun imageHeaders(): Map<String, String>
    /** Where to open a series in a browser (and the WebView login). */
    fun seriesUrl(slug: String): String
}

/** A boolean option of a source type, shown as a switch in the source's settings. */
data class OptionSpec(val key: String, val label: String, val hint: String, val default: Boolean)

/** An entry of the built-in catalog: what "Ajouter une source" offers. */
data class SourceType(
    val id: String,
    val name: String,
    val lang: String,
    val description: String,
    val defaultBaseUrl: String,
    val options: List<OptionSpec> = emptyList(),
    /** The site has accounts (premium chapters…): a WebView login is offered. */
    val hasLogin: Boolean = false,
    val create: (SourceConfig, Http) -> Source,
)

object Catalog {
    val types: List<SourceType> = listOf(app.grimoire.source.poseidon.PoseidonScans.TYPE)

    fun type(id: String) = types.firstOrNull { it.id == id }
}

class SourceException(message: String) : Exception(message)
