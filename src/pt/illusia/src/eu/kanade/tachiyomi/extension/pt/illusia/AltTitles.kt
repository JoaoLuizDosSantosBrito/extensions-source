package eu.kanade.tachiyomi.extension.pt.illusia

import keiyoushi.source.model.MangasPage
import keiyoushi.source.model.SManga
import java.text.Normalizer

private const val MAX_MATCHES = 3
private const val MIN_QUERY_LENGTH = 3

/** A novel known by [names] the site doesn't have; [title] is the one it is listed under. */
internal class AltTitle(val url: String, val title: String, names: List<String>) {
    private val names = names.map(::searchable)

    /** Lower is closer: the whole name, its start, the start of a later word. */
    fun rank(query: String): Int? = names.mapNotNull {
        when {
            it == query -> 0
            it.startsWith(query) -> 1
            " $query" in it -> 2
            else -> null
        }
    }.minOrNull()
}

/** The site only searches titles and descriptions in Portuguese, this finds the novels by their other names. */
internal fun findByAltTitle(query: String): List<AltTitle> {
    val searched = searchable(query)
    if (searched.length < MIN_QUERY_LENGTH) return emptyList()

    return altTitles.mapNotNull { novel -> novel.rank(searched)?.let { it to novel } }
        .sortedBy { it.first }
        .take(MAX_MATCHES)
        .map { it.second }
}

/** Puts the novels [found] by another name first, looking up by [search] the ones the site's results don't have. */
internal suspend fun MangasPage.withAltTitles(
    found: List<AltTitle>,
    search: suspend (title: String) -> List<SManga>,
): MangasPage {
    if (found.isEmpty()) return this

    val known = mangas.associateBy { it.url }.toMutableMap()
    val first = found.map { novel ->
        if (novel.url !in known) search(novel.title).forEach { known.putIfAbsent(it.url, it) }
        known[novel.url] ?: SManga(url = novel.url, title = novel.title)
    }
    return copy(mangas = (first + mangas).distinctBy { it.url })
}

private val marksRegex = Regex("""[\p{M}'’]""")
private val separatorsRegex = Regex("""[^\p{L}\p{N}]+""")

private fun searchable(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
    .replace(marksRegex, "")
    .replace(separatorsRegex, " ")
    .trim()
    .lowercase()

// url|title on the site|other names
private val altTitles by lazy {
    ALT_TITLES.trim().lines().map { line ->
        val fields = line.split('|')
        AltTitle(fields[0], fields[1], fields.drop(2))
    }
}

private const val ALT_TITLES = """
a-empregada-secreta-do-conde|A Empregada Secreta do Conde|The Count's Secret Maid
a-segunda-vinda-da-gula|A Segunda Vinda da Gula|The Second Coming of Gluttony
aa-apostolo-astral|Apóstolo Astral|Astral Apostle
abe-o-mago|Abel, o Mago|Abe the Wizard
alem-do-tempo|Além do Tempo|Beyond the Timescape|Outside of Time
ame-academia-dos-magos-de-elite|Academia dos Magos de Elite|Elite Mages' Academy
avalon-dos-cinco-elementos|Avalon dos Cinco Elementos|Avalon of Five Elements
avm-a-vila-e-uma-marionete|A Vilã é uma Marionete|The Villainess Is a Marionette
brasas-do-mar-profundo|Brasas do Mar Profundo|Deep Sea Embers
bruxo-do-mundo-dos-magos|Bruxo do Mundo dos Magos|Warlock of the Magus World
ccf-cuidado-com-o-frango|Cuidado com o Frango|Beware of Chicken
cdi-circulo-da-inevitabilidade|Círculo da Inevitabilidade|Circle of Inevitability|Lord of the Mysteries 2|LOTM 2
ddc-debaixo-do-carvalho|Debaixo do Carvalho|Under the Oak Tree
demm-deus-da-espada-em-um-mundo-de-magia|Deus da Espada em um Mundo de Magia|Sword God in a World of Magic
destino-alternativo|Criador de Finais|Ending Maker
dez-dias-ate-o-fim|Dez Dias Até o Fim|Ten Day Ultimatum|Shi Ri Zhong Yan
djp-deixe-me-jogar-em-paz|Deixe-me Jogar em Paz|Let Me Game in Peace
dragoes-sequestrados|Dragões Sequestrados|Kidnapped Dragons
ds-destino-subvertido|Destino Subvertido|Overthrowing Fate
ea-era-dos-adeptos|Era dos Adeptos|Age of Adepts
eds-escravo-das-sombras|Escravo das Sombras|Shadow Slave
edv-epico-dragao-vampiro|Épico do Dragão Vampiro|Epic of the Vampire Dragon
emgi-escolha-me-gacha-infinito|Escolha-me! Gacha Infinito|Pick Me Up, Infinite Gacha
eoo-exaltem-o-orc|Exaltem o Orc!|Praise the Orc!
eu-vou-superar-o-mc|Eu Vou Superar o MC|I Will Surpass the MC
evp-eu-sou-o-vilao-predestinado|Eu Sou o Vilão Predestinado|I Am the Fated Villain
fds-feiticeiro-de-sangue|Feiticeiro de Sangue|Blood Warlock
fui-jogado-em-uma-historia-de-fantasmas-e-ainda-tenho-que-trabalhar|Fui Jogado em uma História de Fantasmas e Ainda Tenho que Trabalhar|Got Dropped into a Ghost Story, Still Gotta Work
gladiador-cosmico|Gladiador Cósmico|Swallowed Star
grimgar-de-fantasia-e-cinzas|Grimgar de Fantasia e Cinzas|Grimgar of Fantasy and Ash|Hai to Gensou no Grimgar
guia-de-sobrevivencia-do-extra-da-academia|Guia de Sobrevivência do Extra da Academia|The Extra's Academy Survival Guide
jv-julietta-vista-se|Julietta Vista-se|Julietta's Dress Up
ldm-lorde-dos-misterios|Lorde dos Mistérios|Lord of the Mysteries|Lord of Mysteries|LOTM|Guimi Zhi Zhu
lenda-dos-herois-galacticos|Lenda dos Heróis Galácticos|Legend of the Galactic Heroes|Ginga Eiyuu Densetsu|LOGH
mae-da-aprendizagem|Mãe da Aprendizagem|Mother of Learning
maldita-reencarnacao|Maldita Reencarnação|Damn Reincarnation
mck-mestre-cacador-k|Mestre Caçador K|Master Hunter K
mdp-medico-da-peste|Médico da Peste|Plague Doctor
me-poupe-grande-senhor|Me Poupe, Grande Senhor!|Spare Me, Great Lord!
meu-avatar-esta-se-tornando-o-chefe-final|Meu Avatar Está se Tornando o Chefe Final|My Avatar Is Becoming the Final Boss
mia-mana-infinita-no-apocalipse|Mana Infinita no Apocalipse|Infinite Mana in the Apocalypse
mo-o-mundo-online|O Mundo Online|The World Online
mos-mate-o-sol|Mate o Sol|Kill the Sun
mrm-o-mundo-esta-repleto-de-monstros|O Mundo Está Repleto de Monstros, e Eu Estou Curtindo Esta Vida|The World Is Full of Monsters, Therefore I Want to Live as I Wish|Monster ga Afureru Sekai ni Natta node
ms-magus-supremo|Magus Supremo|Supreme Magus
msd-meu-sistema-de-dragao|Meu Sistema de Dragão|My Dragon System
necromante-eu-sou-um-desastre|Necromante! Eu Sou Um Desastre|Necromancer: I Am a Disaster
ned-nascimento-da-espada-demoniaca|Nascimento da Espada Demoníaca|Birth of the Demonic Sword
npde-o-nobre-preguicoso-domina-a-espada|O Nobre Preguiçoso Domina a Espada|The Lazy Lord Masters the Sword|The Lazy Prince Becomes a Genius
nv1-esqueleto-nv1|Esqueleto Nível 1|Level 1 Skeleton
o-conto-de-fadas-da-madrasta|O Conto de Fadas da Madrasta|A Stepmother's Marchen|The Fantasie of a Stepmother
o-legado-do-espelho|O Legado do Espelho|The Mirror Legacy
o-lixo-da-familia-do-conde|O Lixo da Família do Conde|Trash of the Count's Family|Lout of the Count's Family
o-mundo-apos-a-queda|O Mundo Após a Queda|The World After the Fall
o-regressor-e-a-santa-cega|O Regressor e a Santa Cega|The Regressor and the Blind Saint
o-sistema-de-linhagem|O Sistema de Linhagem|The Bloodline System
o-sistema-do-ultimo-desejo|O Sistema do Último Desejo|The Last Wish System
o-toque-mecanico|O Toque Mecânico|The Mech Touch
o-unico-fazendeiro-da-torre|O Único Fazendeiro da Torre|Solo Farming in the Tower
overgeared|Overgeared|Temppal
paragon-da-destruicao|Paragon da Destruição|Paragon of Destruction
pdm-paraiso-dos-monstros|Paraíso dos Monstros|Monster Paradise
ponto-de-vista-do-leitor-onisciente|Ponto de Vista do Leitor Onisciente|Omniscient Reader's Viewpoint|ORV
portao-de-deus|Portão de Deus|Gate of God
qmc-pai-eu-nao-quero-me-casar|Pai, Eu Não Quero Me Casar|Father, I Don't Want This Marriage
quem-matou-o-heroi|Quem Matou o Herói?|Who Killed the Hero?|Dare ga Yuusha wo Koroshita ka
raio-o-unico-caminho|Raio: O Único Caminho|Lightning Is the Only Way
rc-o-retorno-da-cavaleira|O Retorno da Cavaleira|Return of the Female Knight
rdp-rei-demonio-personalizado|Rei Demônio Personalizado|Custom Made Demon King
reencarnado-com-o-sistema-mais-forte|Reencarnado Com O Sistema Mais Forte|Reincarnated With the Strongest System
registros-da-guerra-de-highserk|Registros da Guerra de Highserk|Highserk Senki
reverendo-da-insanidade|Reverendo da Insanidade|Reverend Insanity|Gu Zhen Ren
rml-reino-dos-mitos-e-lendas|Reino dos Mitos e Lendas|Realm of Myths and Legends
rmv-eu-reencarnei-em-uma-maquina-de-vendas|Eu Reencarnei em Uma Máquina de Vendas|Reborn as a Vending Machine, I Now Wander the Dungeon|Jidou Hanbaiki ni Umarekawatta Ore wa Meikyuu wo Samayou
rvp-regressor-da-vida-passada|Regressor da Vida Passada|Past Life Regressor
simulador-de-imortalidade|Simulador da Imortalidade|My Longevity Simulation|Immortality Simulator
sistema-de-alta-tecnologia-do-genio|Sistema de Alta Tecnologia do Gênio|Scholar's Advanced Technological System
sobrevivendo-no-jogo-como-um-barbaro|Sobrevivendo no Jogo como um Bárbaro|Surviving the Game as a Barbarian
sun-eu-sou-o-unico-necromante|Eu Sou o Único Necromante|I Am the Only Necromancer|The Lone Necromancer
tda-trono-do-deus-arcanista|Trono do Deus Arcanista|Throne of Magical Arcana
tlm-o-lendario-mecanico|O Lendário Mecânico|The Legendary Mechanic
traicao-da-dignidade|Traição da Dignidade|Betrayal of Dignity
ttd-o-tutorial-e-tao-dificil|O Tutorial É Tão Difícil|The Tutorial Is Too Hard
um-conto-de-cultivo-do-regressor|Um Conto de Cultivo do Regressor|A Regressor's Tale of Cultivation
vqv-o-vilao-quer-viver|A Vontade de Sobreviver de um Vilão|The Villain Wants to Live
vs-a-saga-de-valhalla|A Saga de Valhalla|Valhalla Saga
vsm-nesta-vida-eu-serei-a-matriarca|Nesta Vida Eu Serei A Matriarca|I Shall Master This Family|I'll Be the Matriarch in This Life
"""
