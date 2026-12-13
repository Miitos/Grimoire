package app.grimoire.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebSearchTemplateTest {
    @Test
    fun template() {
        assertEquals("https://s.org/ebooks?query={q}", WebSearch.fromTemplate("https://s.org/ebooks?query={searchTerms}&per-page={count}&page={startPage}"))
        assertEquals("https://s.org/search?a=1&q={q}", WebSearch.fromTemplate("https://s.org/search?a=1&page={startPage?}&q={searchTerms}"))
        assertEquals("https://s.org/s/{q}", WebSearch.fromTemplate("https://s.org/s/{searchTerms}"))
        assertNull(WebSearch.fromTemplate("https://s.org/"))
    }
}
