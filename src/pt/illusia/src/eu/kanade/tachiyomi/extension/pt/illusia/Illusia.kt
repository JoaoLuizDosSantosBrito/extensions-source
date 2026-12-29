package eu.kanade.tachiyomi.extension.pt.illusia

import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.model.FilterList
import keiyoushi.annotation.Source
import keiyoushi.network.Fetch
import keiyoushi.network.get
import keiyoushi.network.rateLimit
import keiyoushi.source.KeiSource
import keiyoushi.source.model.MangasPage
import keiyoushi.source.model.Page
import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga
import keiyoushi.source.model.SMangaUpdate
import keiyoushi.utils.asJsoup
import keiyoushi.utils.firstInstanceOrNull
import keiyoushi.utils.getPreferencesLazy
import kotlinx.serialization.json.JsonElement
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

@Source
abstract class Illusia :
    KeiSource(),
    ConfigurableSource {

    private val preferences by getPreferencesLazy()

    // Only the site's own pages are limited: covers are static files, and a chapter's images are mostly on other sites.
    override fun OkHttpClient.Builder.configureClient() = addInterceptor(TextPageInterceptor)
        .rateLimit(1) { it.host == baseUrl.toHttpUrl().host && it.pathSegments.first() != "wp-content" }

    override suspend fun getPopularMangaList(page: Int): MangasPage = search(searchUrl(baseUrl, page, orderBy = "comment_count"))

    override suspend fun getLatestMangaList(page: Int): MangasPage = client.get(baseUrl, Fetch.DOCUMENT).asJsoup().parseLatest()

    override suspend fun getSearchMangaList(page: Int, query: String, filters: FilterList): MangasPage {
        val text = query.trim()
        val genre = filters.firstInstanceOrNull<GenreFilter>()?.selected.orEmpty()
        val nationality = filters.firstInstanceOrNull<NationalityFilter>()?.selected.orEmpty()
        val status = filters.firstInstanceOrNull<StatusFilter>()?.selected.orEmpty()
        val rating = filters.firstInstanceOrNull<RatingFilter>()?.selected.orEmpty()
        val orderBy = filters.firstInstanceOrNull<OrderFilter>()?.selected.orEmpty()

        val result = search(searchUrl(baseUrl, page, text, orderBy, genre, nationality, status, rating))
        if (page > 1 || listOf(genre, nationality, status, rating).any { it.isNotEmpty() }) return result

        return result.withAltTitles(findByAltTitle(text)) { title -> search(searchUrl(baseUrl, 1, title)).mangas }
    }

    private suspend fun search(url: HttpUrl): MangasPage = client.get(url, Fetch.DOCUMENT).asJsoup().parseNovelList()

    override suspend fun getMangaByUrl(url: HttpUrl): SManga? {
        if (url.host != baseUrl.toHttpUrl().host || url.pathSegments[0] != "story") return null
        val slug = url.pathSegments.getOrNull(1)?.ifEmpty { null } ?: return null

        return getMangaUpdate(SManga(url = slug, title = ""), emptyList(), fetchDetails = true, fetchChapters = false).manga()
    }

    override fun getMangaUrl(manga: SManga): String = "$baseUrl/story/${manga.url}/"

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        val document = client.get(getMangaUrl(manga), Fetch.DOCUMENT).asJsoup()
        val details = document.parseNovelDetails(manga.url)
        if (!fetchChapters) return SMangaUpdate(details, chapters)

        // The page only has the first and last chapters of a long group.
        val groups = document.parseChapterGroups().map { group ->
            val items = group.fullListUrl?.let { client.get(it, Fetch.XHR).asJsoup() } ?: group.element
            items.parseChapters(group.volume)
        }

        return SMangaUpdate(details, groups.inReadingOrder().asReversed())
    }

    override fun getChapterUrl(chapter: SChapter): String = "$baseUrl/story/${chapter.url}/"

    override suspend fun getPageList(chapter: SChapter): List<Page> {
        val document = client.get(getChapterUrl(chapter), Fetch.DOCUMENT).asJsoup()
        val blocks = document.parseContent()
        if (blocks.isEmpty()) return emptyList()

        val title = document.parseChapterTitle()
        val style = preferences.textStyle()
        val heading = if (blocks.first() is Block.Image) createTextPages(title, emptyList(), style) else emptyList()
        val pages = blocks.flatMapIndexed { index, block ->
            when (block) {
                is Block.Text -> createTextPages(title.takeIf { index == 0 }, block.paragraphs, style).map { it.toUrl() }
                is Block.Image -> listOf(block.url)
            }
        }

        return (heading.map { it.toUrl() } + pages).mapIndexed { index, url -> Page(index, imageUrl = url) }
    }

    override fun getFilterList(data: JsonElement?): FilterList = FilterList(OrderFilter(), GenreFilter(), NationalityFilter(), StatusFilter(), RatingFilter())

    override fun setupPreferenceScreen(screen: PreferenceScreen) = screen.addTextStylePreferences()
}

/** Without an [orderBy], a text search puts the closest novels first, and a list the last updated ones. */
internal fun searchUrl(
    baseUrl: String,
    page: Int,
    query: String = "",
    orderBy: String = "",
    genre: String = "",
    nationality: String = "",
    status: String = "",
    rating: String = "",
): HttpUrl = baseUrl.toHttpUrl().newBuilder().apply {
    if (page > 1) addPathSegments("page/$page/")
    addQueryParameter("s", query)
    addQueryParameter("post_type", "fcn_story")
    addQueryParameter("orderby", orderBy.ifEmpty { if (query.isEmpty()) "modified" else "relevance" })
    addQueryParameter("order", if (orderBy == "title") "asc" else "desc")
    if (genre.isNotEmpty()) addQueryParameter("genres", genre)
    if (nationality.isNotEmpty()) addQueryParameter("fandoms", nationality)
    if (status.isNotEmpty()) addQueryParameter("story_status", status)
    if (rating.isNotEmpty()) addQueryParameter("age_rating", rating)
}.build()
