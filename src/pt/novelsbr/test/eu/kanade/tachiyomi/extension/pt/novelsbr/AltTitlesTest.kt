package eu.kanade.tachiyomi.extension.pt.novelsbr

import keiyoushi.source.model.MangasPage
import keiyoushi.source.model.SManga
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AltTitlesTest {

    private fun first(query: String) = findByAltTitle(query).firstOrNull()?.url

    @Test
    fun findsByOtherNames() {
        mapOf(
            "shadow slave" to "escravo-das-sombras",
            "  Shadow  Sla" to "escravo-das-sombras",
            "Lord of the Mysteries" to "lorde-dos-misterios",
            "lotm" to "lorde-dos-misterios",
            "heavens path" to "library-of-heavens-path",
            "Heaven\u2019s Path" to "library-of-heavens-path",
            "Tate no Yuusha" to "a-ascensao-do-heroi-do-escudo",
        ).forEach { (query, url) ->
            assertEquals(query, url, first(query))
        }
        assertEquals(setOf("lorde-dos-misterios", "circulo-da-inevitabilidade"), findByAltTitle("Mysteries").map { it.url }.toSet())
        assertEquals("trigo-e-loba", first("spice and wolf"))
    }

    @Test
    fun ignoresOtherQueries() {
        listOf("", "  ", "a", "??", "sombras", "hadow slave").forEach { assertEquals(it, null, first(it)) }
        assertTrue(findByAltTitle("the").size <= 3)
    }

    @Test
    fun putsMatchesFirst(): Unit = runBlocking {
        val site = MangasPage(listOf(SManga(url = "x", title = "X"), SManga(url = "escravo-das-sombras", title = "E")), true)
        val listed = site.withAltTitles(findByAltTitle("shadow slave")) { error("already in the results") }
        assertEquals(listOf("escravo-das-sombras", "x"), listed.mangas.map { it.url })
        assertEquals(true, listed.hasNextPage)

        val empty = MangasPage(emptyList(), false)
        val searched = empty.withAltTitles(findByAltTitle("shadow slave")) {
            assertEquals("Escravo das Sombras", it)
            listOf(SManga(url = "outra", title = "Outra"), SManga(url = "escravo-das-sombras", title = it, thumbnailUrl = "capa"))
        }
        assertEquals(listOf("capa"), searched.mangas.map { it.thumbnailUrl })

        val missing = empty.withAltTitles(findByAltTitle("shadow slave")) { emptyList() }
        assertEquals("Escravo das Sombras", missing.mangas.single().title)
    }
}
