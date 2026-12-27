package eu.kanade.tachiyomi.extension.pt.novelsbr

import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.addSingleton

class TextPagesTest {

    @Test
    fun splitsEveryLineOnce() {
        val heights = List(500) { if (it % 7 == 0) 30 else 60 }
        val bottoms = heights.runningReduce(Int::plus)
        val pages = splitLines(bottoms, 2088)

        assertEquals(bottoms.indices.toList(), pages.flatten())
        assertTrue(pages.all { lines -> lines.sumOf { heights[it] } <= 2088 })
        assertTrue(pages.dropLast(1).all { lines -> lines.sumOf { heights[it] } > 2088 - 60 })
    }

    @Test
    fun keepsLinesTallerThanThePage() {
        assertEquals(listOf(0..0, 1..1, 2..2), splitLines(listOf(300, 310, 700), 100))
        assertEquals(emptyList<IntRange>(), splitLines(emptyList(), 100))
    }

    @Test
    fun pageSurvivesTheUrl() {
        Injekt.addSingleton(Json { ignoreUnknownKeys = true })
        val text = "Título – “aspas” 100% & #\n\nSegundo parágrafo… 😀 <b>"
        val style = TextStyle(Theme.SEPIA, FontSize.HUGE, Font.SERIF, Spacing.WIDE)
        val url = TextPage(text, 6, style).toUrl()
        val page = TextPage.fromFragment(url.toHttpUrl().fragment!!)

        assertEquals(text, page.text)
        assertEquals(6, page.headingLength)
        assertEquals(Theme.SEPIA, page.style.theme)
        assertEquals(FontSize.HUGE, page.style.size)
        assertEquals(Font.SERIF, page.style.font)
        assertEquals(Spacing.WIDE, page.style.spacing)
        assertEquals(url, url.toHttpUrl().toString())
    }

    @Test
    fun readsPagesOfOlderVersions() {
        Injekt.addSingleton(Json { ignoreUnknownKeys = true })
        val old = """{"text":"abc","headingLength":0,"style":{"theme":"SEPIA"}}"""
        val page = TextPage.fromFragment(java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(old.toByteArray()))

        assertEquals("abc", page.text)
        assertEquals(Margin.MEDIUM, page.style.margin)
        assertEquals(2160, page.height)
    }

    @Test
    fun cropBordersKeepsTheMargins() {
        Theme.entries.forEach { theme ->
            listOf(300, 1500, 2160, 2230).forEach { height ->
                val plain = Gray(1080, height, theme)
                val marked = Gray(1080, height, theme).apply { edgeMarks(1080, height).forEach { fill(it, theme.edgeMark) } }

                assertTrue("$theme $height", plain.crop().max() >= 72)
                assertTrue("$theme $height ${marked.crop()}", marked.crop().max() <= 1)
            }
        }
    }

    /** A page with a block of text inside its margins, and what the app's image-decoder (borders.cpp) crops of each side. */
    private class Gray(val width: Int, val height: Int, theme: Theme) {
        private val pixels = IntArray(width * height) { luminance(theme.background) }

        init {
            fill(Mark(72, 80, width - 72, height - 80), theme.foreground)
        }

        fun fill(mark: Mark, color: Int) {
            for (y in mark.top until mark.bottom) for (x in mark.left until mark.right) pixels[y * width + x] = luminance(color)
        }

        fun crop(): List<Int> {
            val top = scan(width, height) { line, i -> pixels[line * width + i] }
            val bottom = scan(width, height) { line, i -> pixels[(height - 1 - line) * width + i] }
            val left = scan(height, width, top, height - bottom) { line, i -> pixels[i * width + line] }
            val right = scan(height, width, top, height - bottom) { line, i -> pixels[i * width + width - 1 - line] }
            return listOf(top, bottom, left, right)
        }

        private fun scan(length: Int, lines: Int, from: Int = 0, to: Int = length, pixel: (Int, Int) -> Int): Int {
            val limit = Math.round(length * 0.0025f / 2)
            val first = (from until to step 2).map { pixel(0, it) }
            val black = first.count { it < 191 }
            val white = first.count { it >= 191 }
            if (white > limit && black > limit) return 0
            val filled: (Int) -> Boolean = if (black > limit) ({ it > 63 }) else ({ it < 191 })
            return (1 until lines).firstOrNull { line -> (from until to step 2).count { filled(pixel(line, it)) } > limit } ?: 0
        }

        private fun luminance(color: Int) = ((color shr 16 and 0xFF) * 299 + (color shr 8 and 0xFF) * 587 + (color and 0xFF) * 114) / 1000
    }
}
