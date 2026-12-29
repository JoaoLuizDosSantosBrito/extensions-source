package eu.kanade.tachiyomi.extension.pt.illusia

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import keiyoushi.utils.parseAs
import keiyoushi.utils.toJsonString
import kotlinx.serialization.Serializable
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.Buffer
import java.util.Base64

private const val HOST = "illusia-text"

private const val PAGE_WIDTH = 1080
private const val PAGE_HEIGHT = 2160
private const val CHAPTER_PADDING = 72

// Room above a page's first line for accents taller than the font's ascent; the line above it leaves that much free.
private const val PAGE_PADDING = 4

private const val EDGE_MARK_LENGTH = 16

private const val PARAGRAPH_SEPARATOR = "\n\n"

/** A slice of a chapter drawn as one image. The first [headingLength] characters of [text] are the chapter's title. */
@Serializable
internal class TextPage(
    val text: String,
    val headingLength: Int,
    val style: TextStyle,
    val height: Int = PAGE_HEIGHT,
    val topPadding: Int = PAGE_PADDING,
) {
    fun toUrl(): String = "https://$HOST/#" +
        Base64.getUrlEncoder().withoutPadding().encodeToString(toJsonString().encodeToByteArray())

    companion object {
        fun fromFragment(fragment: String): TextPage = Base64.getUrlDecoder().decode(fragment).decodeToString().parseAs()
    }
}

internal fun chapterText(title: String?, paragraphs: List<String>): String = (listOfNotNull(title) + paragraphs).joinToString(PARAGRAPH_SEPARATOR)

/**
 * Splits the chapter between lines. A page ends where the next one's first line starts, so that the text runs on evenly
 * when the reader joins the pages into a strip. Text after an image has no [title].
 */
internal fun createTextPages(title: String?, paragraphs: List<String>, style: TextStyle): List<TextPage> {
    val text = chapterText(title, paragraphs)
    val layout = TextPage(text, title?.length ?: 0, style).createLayout()

    val starts = splitLines(List(layout.lineCount, layout::getLineBottom), PAGE_HEIGHT - CHAPTER_PADDING)
        .mapNotNull { lines -> lines.firstOrNull { text.substring(layout.getLineStart(it), layout.getLineEnd(it)).isNotBlank() } }

    return starts.mapIndexed { index, start ->
        val next = starts.getOrNull(index + 1)
        val topPadding = if (index == 0) CHAPTER_PADDING else PAGE_PADDING
        val textHeight = (if (next != null) layout.getLineTop(next) else layout.height) - layout.getLineTop(start)

        TextPage(
            text = text.substring(layout.getLineStart(start), next?.let(layout::getLineStart) ?: text.length).trim(),
            headingLength = if (index == 0 && title != null) title.length else 0,
            style = style,
            height = textHeight + topPadding + if (next != null) -PAGE_PADDING else CHAPTER_PADDING,
            topPadding = topPadding,
        )
    }
}

internal class Mark(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * Faint lines, one pixel in from the edges of two opposite corners. The app's "Crop borders" removes plain edges, and
 * the margins with them, unless it finds something there.
 */
internal fun edgeMarks(width: Int, height: Int): List<Mark> = listOf(
    Mark(0, 1, EDGE_MARK_LENGTH, 2),
    Mark(1, 0, 2, EDGE_MARK_LENGTH),
    Mark(width - EDGE_MARK_LENGTH, height - 2, width, height - 1),
    Mark(width - 2, height - EDGE_MARK_LENGTH, width - 1, height),
)

/** Groups lines, given by the position of their bottoms, into pages of at most [height]. */
internal fun splitLines(bottoms: List<Int>, height: Int): List<IntRange> = buildList {
    var first = 0
    var top = 0
    bottoms.forEachIndexed { line, bottom ->
        if (bottom - top > height && line > first) {
            add(first until line)
            first = line
            top = bottoms[line - 1]
        }
    }
    if (first < bottoms.size) add(first..bottoms.lastIndex)
}

private fun TextPage.createLayout(): StaticLayout {
    val spannable = SpannableString(text)
    if (headingLength > 0) {
        spannable.setSpan(RelativeSizeSpan(1.35f), 0, headingLength, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        spannable.setSpan(StyleSpan(Typeface.BOLD), 0, headingLength, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    // The blank line between paragraphs is drawn at half height.
    var separator = text.indexOf(PARAGRAPH_SEPARATOR)
    while (separator != -1) {
        spannable.setSpan(RelativeSizeSpan(0.5f), separator + 1, separator + 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        separator = text.indexOf(PARAGRAPH_SEPARATOR, separator + 2)
    }

    val textStyle = style
    val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
        color = textStyle.theme.foreground
        textSize = textStyle.size.pixels
        typeface = textStyle.font.typeface
    }

    return StaticLayout.Builder.obtain(spannable, 0, spannable.length, paint, PAGE_WIDTH - 2 * style.margin.pixels)
        .setLineSpacing(0f, style.spacing.multiplier)
        .setIncludePad(false)
        .build()
}

internal object TextPageInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.host != HOST) return chain.proceed(request)

        val page = TextPage.fromFragment(request.url.fragment!!)
        val bitmap = Bitmap.createBitmap(PAGE_WIDTH, page.height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(page.style.theme.background)
            val paint = Paint().apply { color = page.style.theme.edgeMark }
            edgeMarks(PAGE_WIDTH, page.height).forEach { drawRect(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat(), paint) }
            translate(page.style.margin.pixels.toFloat(), page.topPadding.toFloat())
            page.createLayout().draw(this)
        }

        val image = Buffer()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, image.outputStream())
        bitmap.recycle()

        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(image.asResponseBody("image/png".toMediaType(), image.size))
            .build()
    }
}
