package eu.kanade.tachiyomi.extension.pt.illusia

import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Those using [page] run against pages saved from the site, in the folder given by ILLUSIA_PAGES. */
class ParserTest {

    private fun page(name: String): Document {
        val folder = System.getenv("ILLUSIA_PAGES")
        assumeTrue("ILLUSIA_PAGES not set", folder != null)
        return Jsoup.parse(File(folder, "$name.htm"), "UTF-8", "https://illusia.com.br/")
    }

    private fun Document.paragraphs() = (parseContent().single() as Block.Text).paragraphs

    private fun chapter(content: String) = Jsoup.parse("<section id=chapter-content><div>$content</div></section>")

    @Test
    fun lists() {
        val urls = listOf("lista", "lista2", "busca", "filtro").associateWith { name ->
            val result = page(name).parseNovelList()
            assertEquals(name, 10, result.mangas.size)
            assertTrue(name, result.hasNextPage)
            result.mangas.forEach {
                assertTrue(it.url, it.url.isNotEmpty() && '/' !in it.url)
                assertTrue(it.url, it.title.isNotEmpty())
                // The browser points the covers of some saved pages to its own copies.
                val covers = if (name in listOf("lista", "busca")) "${name}_files/" else "wp-content/uploads/"
                assertTrue(it.url, it.thumbnailUrl!!.startsWith("https://illusia.com.br/$covers"))
            }
            result.mangas.map { it.url }
        }
        assertTrue(urls.getValue("lista").intersect(urls.getValue("lista2").toSet()).isEmpty())
        assertTrue("eds-escravo-das-sombras" in urls.getValue("busca"))
    }

    @Test
    fun lastPage() {
        val document = page("busca")
        document.select("a.next").remove()
        assertFalse(document.parseNovelList().hasNextPage)
    }

    @Test
    fun latest() {
        val result = page("inicio").parseLatest()
        assertTrue(result.mangas.size in 10..18)
        assertEquals("a-espada-ilumina-a-terra-desolada", result.mangas[0].url)
        assertEquals("A Espada Ilumina a Terra Desolada", result.mangas[0].title)
        assertTrue(result.mangas.all { it.thumbnailUrl!!.startsWith("https://illusia.com.br/wp-content/uploads/") })
        assertFalse(result.hasNextPage)
    }

    @Test
    fun details() {
        val novel = page("novel").parseNovelDetails("ldm-lorde-dos-misterios")
        assertEquals("Lorde dos Mistérios", novel.title)
        assertEquals("Cuttlefish That Loves Diving", novel.author)
        assertEquals(SManga.Status.COMPLETED, novel.status)
        assertEquals("https://illusia.com.br/wp-content/uploads/2023/04/capa-illusia-lorde-dos-misterios.webp", novel.thumbnailUrl)
        assertEquals(10, novel.genres.size)
        assertEquals("Chinesa", novel.genres.first())
        val description = novel.description!!
        assertTrue(description, description.startsWith("Com a ascensão do vapor"))
        assertTrue(description, "\n\nAcordando para enfrentar" in description)
        assertFalse(description, "1368" in description)

        assertEquals(SManga.Status.ONGOING, page("novel2").parseNovelDetails("x").status)
    }

    @Test
    fun longListIsFetched() {
        val group = page("novel").parseChapterGroups().single()
        assertEquals(null, group.volume)
        assertEquals(10, group.element.parseChapters(null).size)
        assertEquals(
            "https://illusia.com.br/wp-admin/admin-ajax.php?action=illusia_lista_capitulos&obra=228440&grupo=nao-assinado&v=28f5710448c2",
            group.fullListUrl,
        )

        val chapters = listOf(page("capitulos").parseChapters(null)).inReadingOrder()
        assertEquals(1437, chapters.size)
        assertEquals(1437, chapters.map { it.url }.toSet().size)
        assertEquals((1..1437).toList(), chapters.map { Regex("""Capítulo (\d+)""").find(it.name)!!.groupValues[1].toInt() })
        assertEquals("Capítulo 1 – Carmesim", chapters.first().name)
        assertEquals("ldm-lorde-dos-misterios/ldm-lorde-dos-misterios-capitulo-1", chapters.first().url)
        assertEquals(1680457849000L, chapters.first().dateUpload)
        assertEquals(0, chapters.count { it.dateUpload == 0L })
    }

    @Test
    fun volumes() {
        val groups = page("novel2").parseChapterGroups()
        assertEquals(listOf(null, 0), groups.map { it.volume })
        assertTrue(groups.all { it.fullListUrl == null })

        val names = groups.map { it.element.parseChapters(it.volume) }.inReadingOrder().map { it.name }
        assertEquals(39, names.size)
        assertEquals(listOf("Parte 1", "Parte 2", "Parte 3", "Vol.0 Capítulo 1: A Estação de Ikebukuro (1)"), names.take(4))
        assertEquals("Vol.0 Capítulo 36: Sobras do Jantar (2)", names.last())
    }

    @Test
    fun chapterText() {
        val document = page("capitulo")
        val paragraphs = document.paragraphs()
        assertEquals("Carmesim", document.parseChapterTitle())
        assertEquals("“Dói!” [1]", paragraphs[0])
        assertEquals("“Dói tanto!”", paragraphs[1])
        assertEquals("“Todos morrerão, inclusive eu.”", paragraphs[53])
        assertEquals(71 + 1 + 4, paragraphs.size)
        assertEquals("Notas", paragraphs[71])
        assertEquals("[1] vou usar aspas para pensamentos internos", paragraphs[72])
        assertTrue(paragraphs.last().startsWith("[4] Nota para novos leitores"))
        assertTrue(paragraphs.none { "adsbygoogle" in it || "↩" in it })
    }

    /** "T3" for three paragraphs, "I" for an image. */
    private fun List<Block>.outline() = joinToString(" ") { if (it is Block.Text) "T${it.paragraphs.size}" else "I" }

    @Test
    fun imageBetweenParagraphs() {
        val blocks = page("imagem").parseContent()
        val (before, image, after) = blocks
        assertEquals(3, blocks.size)
        assertEquals("https://pbs.twimg.com/media/E2blRL_XIAQMMkk.png:orig", (image as Block.Image).url)
        assertTrue((before as Block.Text).paragraphs.last().startsWith("— Ah, tudo bem."))
        assertEquals("— Pode sim, sem problemas", (after as Block.Text).paragraphs.first().take(25))
    }

    @Test
    fun manyImages() {
        val blocks = page("imagem2").parseContent()
        val images = blocks.filterIsInstance<Block.Image>()
        assertEquals(22, images.size)
        assertTrue(images.all { it.url.startsWith("https://od.lk/s/") && ' ' !in it.url })
        assertTrue(blocks.first() is Block.Image)
        assertEquals("ATO 1 | Jornada do Cupim", (blocks[1] as Block.Text).paragraphs.first())
        assertTrue(blocks.filterIsInstance<Block.Text>().none { text -> text.paragraphs.any { '\uFFFC' in it } })
    }

    @Test
    fun imageForms() {
        val blocks = Jsoup.parse(
            "<section id=chapter-content><p>um <img class=emoji alt='😀' src=/e.png> dois<img src='/wp-content/a b.png'>três</p>" +
                "<figure><img data-src=https://x.com/b.png src='data:image/gif;base64,R0'><figcaption>legenda</figcaption></figure>" +
                "<img src='data:image/gif;base64,R0'><img></section>",
            "https://illusia.com.br/story/x/y/",
        ).parseContent()
        assertEquals("T1 I T1 I T1", blocks.outline())
        assertEquals(listOf("um 😀 dois"), (blocks[0] as Block.Text).paragraphs)
        assertEquals("https://illusia.com.br/wp-content/a%20b.png", (blocks[1] as Block.Image).url)
        assertEquals("https://x.com/b.png", (blocks[3] as Block.Image).url)
        assertEquals(listOf("legenda"), (blocks[4] as Block.Text).paragraphs)
    }

    @Test
    fun keepsTextOutsideParagraphs() {
        val document = chapter(
            "solto<p>um<br>dois <b>três</b></p><blockquote><p>quatro</p>cinco</blockquote><ul><li>seis</li><li>sete</li></ul>" +
                "<p>&nbsp;</p><p style='display: none'>oculto</p><script>x()</script><ins>anúncio</ins><hr>fim",
        )
        assertEquals(listOf("solto", "um", "dois três", "quatro", "cinco", "seis", "sete", "fim"), document.paragraphs())
    }

    @Test
    fun lockedChapter() {
        val document = chapter("<form class=post-password-form><p>Digite a senha</p></form>")
        assertThrows(Exception::class.java) { document.parseContent() }
    }

    @Test
    fun numberingRestartedInEachVolume() {
        fun volume(vararg names: String) = names.map { SChapter(url = it, name = it) }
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
    fun searchAddresses() {
        val base = "https://illusia.com.br"
        assertEquals("$base/?s=&post_type=fcn_story&orderby=modified&order=desc&genres=1241", searchUrl(base, 1, genre = "1241").toString())
        assertEquals("$base/page/2/?s=sombras&post_type=fcn_story&orderby=relevance&order=desc", searchUrl(base, 2, "sombras").toString())
        assertEquals("$base/?s=&post_type=fcn_story&orderby=title&order=asc", searchUrl(base, 1, orderBy = "title").toString())
    }
}
