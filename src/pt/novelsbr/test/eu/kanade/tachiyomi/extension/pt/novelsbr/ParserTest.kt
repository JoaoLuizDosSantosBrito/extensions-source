package eu.kanade.tachiyomi.extension.pt.novelsbr

import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.time.Instant

/** Runs against pages saved from the site, in the folder given by NOVELSBR_PAGES. */
class ParserTest {

    private fun page(name: String): Document {
        val folder = System.getenv("NOVELSBR_PAGES")
        assumeTrue("NOVELSBR_PAGES not set", folder != null)
        return Jsoup.parse(File(folder, "$name.htm"), "UTF-8", "https://novels-br.com/novels")
    }

    @Test
    fun lists() {
        val urls = listOf("lista", "lista2", "busca").map { name ->
            val result = page(name).parseNovelList()
            assertEquals(name, 16, result.mangas.size)
            assertTrue(name, result.hasNextPage)
            result.mangas.forEach {
                assertTrue(it.url, it.url.isNotEmpty() && '/' !in it.url)
                assertTrue(it.url, it.title.isNotEmpty())
                assertTrue(it.url, it.thumbnailUrl!!.startsWith("https://novels-br.com/s3/"))
            }
            result.mangas.map { it.url }
        }
        assertTrue(urls[0].intersect(urls[1].toSet()).isEmpty())
        assertEquals("33: Depois de Salvarem um Mundo", page("lista").parseNovelList().mangas[1].title)
    }

    @Test
    fun lastPage() {
        val document = page("busca")
        document.selectFirst("#next-page")!!.addClass("disabled")
        assertEquals(false, document.parseNovelList().hasNextPage)
    }

    @Test
    fun details() {
        val novel = page("novel").parseNovelDetails("escravo-das-sombras")
        assertEquals("Escravo das Sombras", novel.title)
        assertEquals("Guiltythree", novel.author)
        assertEquals(SManga.Status.ONGOING, novel.status)
        assertEquals("https://novels-br.com/s3/escravo-das-sombras.jpeg", novel.thumbnailUrl)
        assertEquals(listOf("Ação", "Romance", "Magia", "Aventura", "Fantasia Sombria", "Transmigração", "Super Poderes"), novel.genres)
        assertTrue(novel.description!!.startsWith("Crescendo na pobreza"))
    }

    @Test
    fun chapters() {
        val chapters = page("novel").parseChapterList()
        assertEquals(3280, chapters.size)
        assertEquals(3280, chapters.map { it.url }.toSet().size)
        assertEquals("Vida e Morte", chapters.first().name)
        assertEquals("Capítulo 1: O Pesadelo Começa", chapters.last().name)
        assertEquals("escravo-das-sombras/volume-unico-capitulo-1--o-pesadelo-comeca", chapters.last().url)
        assertEquals(Instant.parse("2024-04-02T07:52:00Z").toEpochMilli(), chapters.last().dateUpload)
        assertEquals(0, chapters.count { it.dateUpload == 0L })
    }

    @Test
    fun latest() {
        val result = page("inicio").parseLatest()
        assertEquals(11, result.mangas.size)
        assertEquals("Além do Tempo", result.mangas[0].title)
        assertEquals("abe-o-mago", result.mangas[1].url)
        assertEquals("stolgiforme", result.mangas[2].url)
        assertTrue(result.mangas.all { it.thumbnailUrl!!.startsWith("https://novels-br.com/s3/") })
        assertFalse(result.hasNextPage)
    }

    @Test
    fun completedWithVolumes() {
        val document = page("novel2")
        assertEquals(SManga.Status.COMPLETED, document.parseNovelDetails("lorde-dos-misterios").status)

        val chapters = document.parseChapterList()
        assertEquals(1440, chapters.size)
        assertEquals("Vol.1 Capítulo 1 – Carmesim", chapters.last().name)
        assertEquals((1..29).toSet(), chapters.map { it.volume }.toSet())
        assertEquals(0, chapters.count { it.dateUpload == 0L })
    }

    @Test
    fun singleVolumeHasNoPrefix() {
        assertTrue(page("novel").parseChapterList().all { it.volume == null && !it.name.startsWith("Vol.") })
    }

    @Test
    fun chapterText() {
        val document = page("capitulo")
        val paragraphs = document.parseParagraphs()
        assertEquals("A Verdade Revelada", document.parseChapterTitle())
        assertEquals(62, paragraphs.size)
        assertTrue(paragraphs.none { "novels-br.com" in it })
    }

    private fun numbers(name: String) = page(name).parseChapterList().asReversed().mapNotNull {
        Regex("""Capítulo (\d+)""").find(it.name)?.groupValues?.get(1)?.toInt()
    }

    @Test
    fun chaptersInOrder() {
        listOf("novel" to 3033, "novel2" to 1432).forEach { (name, last) ->
            val numbers = numbers(name)
            assertEquals(name, numbers.sorted(), numbers)
            assertEquals(name, last, numbers.last())
        }
        assertEquals(emptyList<Int>(), (1..1432) - numbers("novel2").toSet())
        assertEquals(listOf(2498, 2499, 2595), (1..3033) - numbers("novel").toSet())
    }

    private fun volume(vararg names: String) = names.map { SChapter(url = it, name = it) }

    @Test
    fun numberingRestartedInEachVolume() {
        val order = listOf(
            volume("Vol.1 Prólogo", "Vol.1 Capítulo 1", "Vol.1 Capítulo 3", "Vol.1 Capítulo 2"),
            volume("Vol.2 Capítulo 1", "Vol.2 Extra", "Vol.2 Capítulo 2", "Vol.2 Capítulo 3"),
        ).inReadingOrder().map { it.name }

        assertEquals(
            listOf(
                "Vol.1 Prólogo", "Vol.1 Capítulo 1", "Vol.1 Capítulo 2", "Vol.1 Capítulo 3",
                "Vol.2 Capítulo 1", "Vol.2 Extra", "Vol.2 Capítulo 2", "Vol.2 Capítulo 3",
            ),
            order,
        )
    }

    @Test
    fun chaptersWithoutNumbersKeepTheirOrder() {
        val names = arrayOf("Prólogo", "O Começo", "A Queda", "Epílogo")
        assertEquals(names.toList(), listOf(volume(*names)).inReadingOrder().map { it.name })
    }
}
