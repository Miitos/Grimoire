package app.grimoire.source.poseidon

import app.grimoire.source.Kind
import app.grimoire.source.Length
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseidonCatalogueTest {
    @Test
    fun catalogue() {
        val json = """{"mangas":[
            {"id":"b","title":"Blue Lock","slug":"blue-lock","coverImage":"storage/covers/blue-lock.webp","viewCount":1200,
             "categories":[{"categoryId":"sport"},{"categoryId":"drame"}],"_count":{"chapters":302}},
            {"id":"a","title":"Solo","slug":"solo","viewCount":5,"categories":[],"_count":{"chapters":1}}],"total":2,"pages":3}"""
        val (items, pages) = PoseidonParser.catalogue(json, "https://p.net")
        assertEquals(3, pages)
        assertEquals(listOf("blue-lock", "solo"), items.map { it.slug })
        assertEquals(1200, items[0].views)
        assertEquals(302, items[0].chapters)
        assertEquals(setOf("sport", "drame"), items[0].genres)
        assertEquals("https://p.net/api/covers/blue-lock.webp", items[0].cover)
    }

    @Test
    fun genreList() {
        val html = """<a href="/genres/action"><div><h3 class="uppercase">Action</h3><span>12</span></div></a>
            <a href="/genres/arts-martiaux"><h3>ARTS MARTIAUX</h3></a><a href="/genres/action"><h3>Action</h3></a>"""
        assertEquals(mapOf("Action" to "action", "Arts martiaux" to "arts-martiaux"), PoseidonParser.genreList(html))
    }

    @Test
    fun latest() {
        assertEquals(listOf("a", "b"), PoseidonParser.latestSlugs("""{"success":true,"data":[{"slug":"a","chapters":[]},{"slug":"b"}]}"""))
    }

    @Test
    fun foldAndLength() {
        assertEquals("academie des heros", PoseidonCatalogue.fold("Académie des Héros !"))
        assertTrue(30 in Length.SHORT)
        assertFalse(50 in Length.SHORT)
        assertTrue(201 in Length.LONG)
    }

    @Test
    fun typeMakesKind() {
        val flight = """0:{"title":"D","slug":"d","description":"x","status":"en cours","type":"MANGA","categories":[{"name":"action"}]}"""
        val push = "[1," + kotlinx.serialization.json.JsonPrimitive(flight + "\n") + "]"
        val d = PoseidonParser.details("<html><body><script>self.__next_f.push($push)</script></body></html>")!!
        assertEquals(Kind.MANGA, d.kind)
    }
}
