package eu.kanade.tachiyomi.extension.pt.illusia

import keiyoushi.source.model.MangasPage
import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga
import keiyoushi.utils.attrOrNull
import keiyoushi.utils.escapeMarkdown
import keiyoushi.utils.textOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

private const val STORY_PATH = "/story/"

private val volumeRegex = Regex("""Volume (\d+)""", RegexOption.IGNORE_CASE)

private val chapterRegex = Regex("""Cap[ií]tulo (\d+(?:[.,]\d+)?)""", RegexOption.IGNORE_CASE)

private const val BLOCKS = "p, div, ul, ol, li, blockquote, h1, h2, h3, h4, h5, h6, table, tr, pre, figure, figcaption, section, details"

/** The address of a novel or chapter without the site's part, the same for full and relative links. */
private fun Element.storyPath(): String = attr("href").substringAfter(STORY_PATH).substringBefore('#').trim('/')

internal fun Document.parseNovelList(): MangasPage {
    val novels = select("li.illusia-card--story:not(.illusia-card--compact)").map { card ->
        val link = card.selectFirst("a.illusia-card__title-link")!!
        SManga(
            url = link.storyPath(),
            title = link.text(),
            thumbnailUrl = card.selectFirst("img.illusia-card__cover-img")?.absUrl("src"),
        )
    }

    return MangasPage(novels, hasNextPage = selectFirst("a.next.page-numbers") != null)
}

internal fun Document.parseLatest(): MangasPage {
    val novels = select("li.illusia-hp-timeline__card").map { card ->
        val link = card.selectFirst(".illusia-hp-timeline__title a")!!
        SManga(
            url = link.storyPath(),
            title = link.text(),
            thumbnailUrl = card.selectFirst("img.illusia-hp-timeline__cover")?.absUrl("src"),
        )
    }.distinctBy { it.url }

    return MangasPage(novels, hasNextPage = false)
}

internal fun Document.parseNovelDetails(slug: String): SManga {
    val badges = select(".illusia-single-story__badge").flatMap { it.classNames() }

    return SManga(
        url = slug,
        title = selectFirst("h1.illusia-single-story__title")!!.text(),
        author = select(".illusia-single-story__credits-primary a").joinToString { it.text() }.ifEmpty { null },
        thumbnailUrl = selectFirst("img.illusia-single-story__cover-img")?.absUrl("src"),
        // A section in the description is a card for another novel.
        description = selectFirst(".illusia-single-story__description")?.clone()
            ?.apply { select("section").remove() }
            ?.paragraphs()?.joinToString("\n\n") { it.escapeMarkdown() }?.ifEmpty { null },
        genres = select(".illusia-single-story__taxonomies a").map { it.text() },
        status = when {
            "_completed" in badges || "_oneshot" in badges -> SManga.Status.COMPLETED
            "_ongoing" in badges || "_emdia" in badges -> SManga.Status.ONGOING
            "_hiatus" in badges -> SManga.Status.ON_HIATUS
            "_canceled" in badges -> SManga.Status.CANCELLED
            else -> SManga.Status.UNKNOWN
        },
        readingMode = SManga.ReadingMode.LongStrip,
    )
}

/** Chapters listed together, in a volume or not. With a [fullListUrl], [element] doesn't have all of them. */
internal class ChapterGroup(val element: Element, val volume: Int?, val fullListUrl: String?)

internal fun Document.parseChapterGroups(): List<ChapterGroup> = select(".story__chapters .chapter-group").map { group ->
    ChapterGroup(
        element = group,
        volume = group.selectFirst(".chapter-group__name")?.text()?.let(volumeRegex::find)?.groupValues?.get(1)?.toInt(),
        fullListUrl = group.selectFirst("[data-illusia-lista]")?.absUrl("data-illusia-lista"),
    )
}

internal fun Element.parseChapters(volume: Int?): List<SChapter> = select(".chapter-group__list-item[data-post-id]").mapNotNull { item ->
    val link = item.selectFirst("a.chapter-group__list-item-link[href]") ?: return@mapNotNull null
    val name = link.text()
    SChapter(
        url = link.storyPath(),
        // Apps without tachiyomix 1.7 ignore the volume, but skip a "Vol.1" when reading the number off the name.
        name = if (volume != null) "Vol.$volume $name" else name,
        volume = volume,
        dateUpload = item.selectFirst("time")?.attrOrNull("datetime")?.toLongOrNull()?.times(1000) ?: 0L,
    )
}

/** Puts chapters in the order of their numbers, only within each group in a novel that numbers every volume from 1. */
internal fun List<List<SChapter>>.inReadingOrder(): List<SChapter> {
    val seen = mutableSetOf<Double>()
    val repeated = sumOf { group ->
        val numbers = group.mapNotNull { it.numberInName() }
        numbers.count { it in seen }.also { seen += numbers }
    }
    val restarts = repeated > sumOf { it.size } / 10

    return if (restarts) flatMap { it.sortedByNumber() } else flatten().sortedByNumber()
}

/** Chapters without a number stay after the one they are listed after. */
private fun List<SChapter>.sortedByNumber(): List<SChapter> {
    var last = Double.NEGATIVE_INFINITY
    return map { chapter ->
        last = chapter.numberInName() ?: last
        last to chapter
    }.sortedBy { it.first }.map { it.second }
}

private fun SChapter.numberInName(): Double? = chapterRegex.find(name)?.groupValues?.get(1)?.replace(',', '.')?.toDouble()

internal fun Document.parseChapterTitle(): String = selectFirst("h1.chapter__title")!!.text()

/** A run of paragraphs, or an image, in a chapter. */
internal sealed interface Block {
    class Text(val paragraphs: List<String>) : Block
    class Image(val url: String) : Block
}

/** The chapter's text and images, with the translator's notes numbered in the text and listed at the end. */
internal fun Document.parseContent(): List<Block> {
    if (selectFirst("form.post-password-form") != null) throw Exception("Capítulo protegido por senha no site")

    val content = selectFirst("#chapter-content")?.clone() ?: return emptyList()
    // A copied element loses the address its links are relative to.
    content.setBaseUri(baseUri())
    val notes = content.select(".illusia-fn-item .illusia-fn-content").mapIndexedNotNull { index, note ->
        note.textOrNull()?.let { "[${index + 1}] $it" }
    }
    content.select(".illusia-fn-container, script, style, noscript, ins, button, iframe, [hidden], [style*=display: none], [style*=display:none]").remove()
    content.select("sup.illusia-fn-sup").forEach { it.text("[${it.text()}]") }
    content.select("img").forEach { image ->
        val text = if (image.hasClass("emoji")) image.attr("alt") else image.imageUrl()?.let { "$LINE_BREAK$IMAGE_MARK$it$LINE_BREAK" }
        image.tagName("span").text(text.orEmpty())
    }

    val lines = content.paragraphs() + if (notes.isEmpty()) emptyList() else listOf("Notas") + notes
    return buildList {
        val paragraphs = mutableListOf<String>()
        fun endText() {
            if (paragraphs.isNotEmpty()) add(Block.Text(paragraphs.toList()))
            paragraphs.clear()
        }
        lines.forEach { line ->
            if (line.startsWith(IMAGE_MARK)) {
                endText()
                add(Block.Image(line.removePrefix(IMAGE_MARK)))
            } else {
                paragraphs += line
            }
        }
        endText()
    }
}

private fun Element.imageUrl(): String? = (absUrl("data-src").ifEmpty { absUrl("src") }).toHttpUrlOrNull()?.toString()

/** The text of the innermost blocks, split at line breaks, with the text left loose between them. */
private fun Element.paragraphs(): List<String> {
    select("br").forEach { it.text(LINE_BREAK).tagName("span") }
    select(BLOCKS).forEach { it.prependText(LINE_BREAK).appendText(LINE_BREAK) }

    return text().split(LINE_BREAK).map { it.trim(' ', '\u00A0') }.filter { it.isNotEmpty() }
}

private const val LINE_BREAK = "\u2028"

private const val IMAGE_MARK = "\uFFFC"
