package eu.kanade.tachiyomi.extension.pt.illusia

import keiyoushi.source.model.MangasPage
import keiyoushi.source.model.SManga
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class AltTitlesTest {

    private fun first(query: String) = findByAltTitle(query).firstOrNull()?.url

    @Test
    fun findsByOtherNames() {
        mapOf(
            "shadow slave" to "eds-escravo-das-sombras",
            "Lord of the Mysteries" to "ldm-lorde-dos-misterios",
            "lotm" to "ldm-lorde-dos-misterios",
            "Reverend Insanity" to "reverendo-da-insanidade",
            "omniscient reader" to "ponto-de-vista-do-leitor-onisciente",
            "Trash of the Count’s Family" to "o-lixo-da-familia-do-conde",
        ).forEach { (query, url) ->
            assertEquals(query, url, first(query))
        }
    }

    @Test
    fun ignoresOtherQueries() {
        listOf("", "  ", "a", "??", "sombras", "hadow slave").forEach { assertEquals(it, null, first(it)) }
    }

    @Test
    fun putsMatchesFirst(): Unit = runBlocking {
        val found = findByAltTitle("shadow slave")
        val site = MangasPage(listOf(SManga(url = "x", title = "X"), SManga(url = "eds-escravo-das-sombras", title = "E")), true)
        val listed = site.withAltTitles(found) { error("already in the results") }
        assertEquals(listOf("eds-escravo-das-sombras", "x"), listed.mangas.map { it.url })

        val searched = MangasPage(emptyList(), false).withAltTitles(found) {
            assertEquals("Escravo das Sombras", it)
            listOf(SManga(url = "outra", title = "Outra"), SManga(url = "eds-escravo-das-sombras", title = it, thumbnailUrl = "capa"))
        }
        assertEquals(listOf("capa"), searched.mangas.map { it.thumbnailUrl })
    }
}
