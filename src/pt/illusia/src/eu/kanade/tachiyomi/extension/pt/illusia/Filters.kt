package eu.kanade.tachiyomi.extension.pt.illusia

import eu.kanade.tachiyomi.source.model.Filter

internal abstract class SelectFilter(
    name: String,
    private val options: List<Pair<String, String>>,
) : Filter.Select<String>(name, options.map { it.first }.toTypedArray()) {
    val selected get() = options[state].second
}

internal class OrderFilter :
    SelectFilter(
        "Ordenar por",
        listOf(
            "Padrão" to "",
            "Atualização" to "modified",
            "Publicação" to "date",
            "Título" to "title",
            "Mais comentadas" to "comment_count",
            "Relevância" to "relevance",
        ),
    )

internal class GenreFilter : SelectFilter("Gênero", genres)

internal class NationalityFilter : SelectFilter("Nacionalidade", nationalities)

internal class StatusFilter :
    SelectFilter(
        "Status",
        listOf(
            "Todos" to "",
            "Ativa" to "Ongoing",
            "Concluída" to "Completed",
            "Conto" to "Oneshot",
            "Hiato" to "Hiatus",
            "Cancelada" to "Canceled",
        ),
    )

internal class RatingFilter :
    SelectFilter(
        "Classificação",
        listOf(
            "Todas" to "",
            "Livre" to "Everyone",
            "Adolescente" to "Teen",
            "Adulto" to "Mature",
            "Explícito" to "Adult",
        ),
    )

private val nationalities = listOf(
    "Todas" to "",
    "Brasileira" to "1831",
    "Chinesa" to "1828",
    "Coreana" to "1829",
    "Japonesa" to "1988",
    "Moçambicana" to "2626",
    "Ocidental" to "1827",
    "Original" to "2053",
    "Tradução" to "2054",
)

private val genres = listOf(
    "Todos" to "",
    "Ação" to "1241",
    "Alta Fantasia" to "1233",
    "Apocalíptico" to "1245",
    "Aventura" to "1242",
    "Baixa Fantasia" to "1234",
    "Biopunk" to "1218",
    "Ciência" to "2227",
    "Comédia" to "1249",
    "Coming-of-age" to "3359",
    "Culinária" to "3308",
    "Cyberpunk" to "1220",
    "Drama" to "1252",
    "Espacial" to "1229",
    "Esportes" to "1280",
    "Fantasia Sombria" to "1288",
    "Fantasia Urbana" to "1235",
    "Fantasia" to "1232",
    "Ficção Científica" to "1216",
    "Filosófico" to "1275",
    "GameLit" to "1213",
    "Gótico" to "1255",
    "Harém" to "1256",
    "Histórico" to "1257",
    "Horror Cósmico" to "2176",
    "Horror" to "1258",
    "Isekai" to "1231",
    "LitRPG" to "1214",
    "Militar" to "1271",
    "Mistério" to "1273",
    "Não-Humano" to "1274",
    "Pós-Apocalíptico" to "1246",
    "Psicológico" to "1276",
    "Romance" to "1277",
    "Sobrenatural" to "1282",
    "Steampunk" to "1225",
    "Suspense" to "1284",
    "Terror" to "2280",
    "Thriller Institucional" to "3365",
    "Tragédia" to "1285",
    "Vida Cotidiana" to "1569",
    "Vida Escolar" to "1279",
    "Xianxia" to "1227",
    "Xuanhuan" to "2584",
)
