package eu.kanade.tachiyomi.extension.pt.novelsbr

import keiyoushi.source.model.MangasPage
import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga
import keiyoushi.utils.escapeMarkdown
import keiyoushi.utils.textOrNull
import keiyoushi.utils.tryParseDateTime
import org.jsoup.nodes.Document
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val NOVELS_PATH = "/novels/"

private val volumeRegex = Regex("""Volume (\d+)""")

private val chapterRegex = Regex("""Cap[ií]tulo (\d+(?:[.,]\d+)?)""", RegexOption.IGNORE_CASE)

private val dateFormat = DateTimeFormatter.ofPattern("dd 'de' MMMM 'de' yyyy 'as' HH:mm", Locale.forLanguageTag("pt-BR"))
    .withZone(ZoneId.of("America/Sao_Paulo"))

internal fun Document.parseNovelList(): MangasPage {
    val novels = select("div.card:has(img.custom-card-img)").map { card ->
        SManga(
            url = card.selectFirst("a.custom-link")!!.attr("href").removePrefix(NOVELS_PATH),
            title = card.selectFirst("h2.card-title")!!.text(),
            thumbnailUrl = card.selectFirst("img.custom-card-img")?.absUrl("src"),
        )
    }

    return MangasPage(novels, hasNextPage = selectFirst("#next-page:not(.disabled)") != null)
}

internal fun Document.parseLatest(): MangasPage {
    val novels = select(".product__item:has(a[id^=lancamentos-], a[id^=recent-])").map { item ->
        val link = item.selectFirst("h5 > a")!!
        SManga(
            url = link.attr("href").removePrefix(NOVELS_PATH),
            title = link.text(),
            thumbnailUrl = item.selectFirst(".product__item__pic")?.absUrl("data-setbg"),
        )
    }.distinctBy { it.url }

    return MangasPage(novels, hasNextPage = false)
}

internal fun Document.parseNovelDetails(slug: String): SManga {
    val header = selectFirst("#hero-novel")!!

    return SManga(
        url = slug,
        title = header.selectFirst("h1")!!.text(),
        author = header.selectFirst("h3")?.textOrNull(),
        thumbnailUrl = header.selectFirst("img.header-img")?.absUrl("src"),
        description = header.selectFirst("p")?.textOrNull()?.escapeMarkdown(),
        genres = select(".tags a[href*=categoryId]").map { it.text() },
        status = when (header.selectFirst("h5")?.text()?.substringBefore(" - ")?.lowercase()) {
            "em andamento" -> SManga.Status.ONGOING
            "concluído" -> SManga.Status.COMPLETED
            else -> SManga.Status.UNKNOWN
        },
        readingMode = SManga.ReadingMode.LongStrip,
    )
}

internal fun Document.parseChapterList(): List<SChapter> = select("#volumes > .accordion-item").map { item ->
    val volume = volumeRegex.matchEntire(item.selectFirst(".accordion-button")!!.text())?.groupValues?.get(1)?.toInt()

    item.select("li > a").map { link ->
        val name = link.selectFirst("strong")!!.text()
        SChapter(
            url = link.attr("href").removePrefix(NOVELS_PATH),
            // Apps without tachiyomix 1.7 ignore the volume, but skip a "Vol.1" when reading the number off the name.
            name = if (volume != null) "Vol.$volume $name" else name,
            volume = volume,
            dateUpload = dateFormat.tryParseDateTime(link.selectFirst("small")?.text()),
        )
    }
}.inReadingOrder().asReversed()

/**
 * The site lists the chapters of each volume as they were published, and some came out late, even volumes later. This
 * puts them in the order of their numbers, only within each volume in a novel that numbers every volume from 1.
 */
internal fun List<List<SChapter>>.inReadingOrder(): List<SChapter> {
    val seen = mutableSetOf<Double>()
    val repeated = sumOf { volume ->
        val numbers = volume.mapNotNull { it.numberInName() }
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

internal fun Document.parseChapterTitle(): String = selectFirst("h2.chapter-title")!!.text()

// The site adds paragraphs and links that its readers don't see.
internal fun Document.parseParagraphs(): List<String> = select(".chapter-content > :not([style*=display: none])")
    .mapNotNull { it.textOrNull() }
