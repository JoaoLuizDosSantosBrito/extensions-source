package eu.kanade.tachiyomi.extension.pt.novelsbr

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
abstract class NovelsBR :
    KeiSource(),
    ConfigurableSource {

    private val preferences by getPreferencesLazy()

    // Covers are static files under /s3/, only the pages count towards the site's limit of 100 per minute.
    override fun OkHttpClient.Builder.configureClient() = addInterceptor(TextPageInterceptor)
        .rateLimit(1) { it.pathSegments.first() != "s3" }

    override suspend fun getPopularMangaList(page: Int): MangasPage = getSearchMangaList(page, "", FilterList())

    override suspend fun getLatestMangaList(page: Int): MangasPage = client.get(baseUrl, Fetch.DOCUMENT).asJsoup().parseLatest()

    override suspend fun getSearchMangaList(page: Int, query: String, filters: FilterList): MangasPage {
        val category = filters.firstInstanceOrNull<CategoryFilter>()?.selected.orEmpty()
        val nationality = filters.firstInstanceOrNull<NationalityFilter>()?.selected.orEmpty()
        val result = search(page, query, category, nationality)
        if (page > 1 || category.isNotEmpty() || nationality.isNotEmpty()) return result

        return result.withAltTitles(findByAltTitle(query)) { title -> search(1, title).mangas }
    }

    private suspend fun search(page: Int, query: String, category: String = "", nationality: String = ""): MangasPage {
        val url = "$baseUrl/novels".toHttpUrl().newBuilder()
            .addQueryParameter("simplifiedField", query)
            .addQueryParameter("categoryId", category)
            .addQueryParameter("nationality", nationality)
            .addQueryParameter("page", (page - 1).toString())
            .build()

        return client.get(url, Fetch.DOCUMENT).asJsoup().parseNovelList()
    }

    override suspend fun getMangaByUrl(url: HttpUrl): SManga? {
        if (url.host != baseUrl.toHttpUrl().host || url.pathSegments[0] != "novels") return null
        val slug = url.pathSegments.getOrNull(1)?.ifEmpty { null } ?: return null

        return getMangaUpdate(SManga(url = slug, title = ""), emptyList(), fetchDetails = true, fetchChapters = false).manga()
    }

    override fun getMangaUrl(manga: SManga): String = "$baseUrl/novels/${manga.url}"

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        val document = client.get(getMangaUrl(manga), Fetch.DOCUMENT).asJsoup()

        return SMangaUpdate(document.parseNovelDetails(manga.url), document.parseChapterList())
    }

    override fun getChapterUrl(chapter: SChapter): String = "$baseUrl/novels/${chapter.url}"

    override suspend fun getPageList(chapter: SChapter): List<Page> {
        val document = client.get(getChapterUrl(chapter), Fetch.DOCUMENT).asJsoup()
        val paragraphs = document.parseParagraphs()
        if (paragraphs.isEmpty()) return emptyList()

        return createTextPages(document.parseChapterTitle(), paragraphs, preferences.textStyle())
            .mapIndexed { index, page -> Page(index, imageUrl = page.toUrl()) }
    }

    override fun getFilterList(data: JsonElement?): FilterList = FilterList(CategoryFilter(), NationalityFilter())

    override fun setupPreferenceScreen(screen: PreferenceScreen) = screen.addTextStylePreferences()
}
