package eu.kanade.tachiyomi.extension.pt.novelsbr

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
5-centimetros-por-segundo|5 Centímetros por Segundo|5 Centimeters per Second|Byousoku 5 Centimeter
86--eighty-six|86: Eighty Six|86 Eighty-Six
86-oitenta-e-seis|86 ―Oitenta e Seis―|86 Eighty-Six
a-academia-do-lorde-demonio--o-retorno-desqualificado-para-dominar-o-mundo-|A Academia do Lorde Demônio ~ O Retorno Desqualificado para Dominar o Mundo ~|The Misfit of Demon King Academy|Maou Gakuin no Futekigousha
a-anja-vizinha-que-me-mima-demais-web-novel|A Anja Vizinha Que Me Mima Demais (Web Novel)|The Angel Next Door Spoils Me Rotten|Otonari no Tenshi-sama
a-ascensao-do-heroi-do-escudo|A Ascensão do Herói do Escudo|The Rising of the Shield Hero|Tate no Yuusha no Nariagari
a-caixa-vazia-e-a-zerezima-maria|A Caixa Vazia e a Zerézima Maria|The Empty Box and Zeroth Maria|Utsuro no Hako to Zero no Maria
a-classe-da-elite|A Classe da Elite|Classroom of the Elite|Youkoso Jitsuryoku Shijou Shugi no Kyoushitsu e|COTE
a-danca-das-laminas-das-elementalistas|A Dança das Lâminas das Elementalistas|Blade Dance of the Elementalers|Seirei Tsukai no Blade Dance
a-detetive-ja-esta-morta|A Detetive já está Morta|The Detective Is Already Dead|Tantei wa Mou, Shindeiru
a-empregada-secreta-do-conde|A Empregada Secreta do Conde|The Count's Secret Maid
a-era-desolada|A Era Desolada|The Desolate Era|Mang Huang Ji
a-executora-e-seu-estilo-de-vida|A Executora e seu Estilo de Vida|The Executioner and Her Way of Life|Shokei Shoujo no Virgin Road
a-garota-pet-do-sakurasou|A Garota Pet do Sakurasou|The Pet Girl of Sakurasou|Sakurasou no Pet na Kanojo
a-garota-que-comeu-a-morte|A Garota que Comeu a Morte|The Girl Who Ate a Death God|Shinigami wo Tabeta Shoujo
a-gyaru-sentada-atras-de-mim-gosta-de-mim-talvez-nao-haja-esperanca-para-mim-mais-|A Gyaru Sentada Atrás de Mim Gosta de Mim, Talvez Não Haja Esperança para mim mais.|The Babe at My Back Has Her Eye on Me. I'm Done For.|Ushiro no Seki no Gyaru ni Sukarete Shimatta
a-historia-de-como-uma-linda-aluna-transferida-que-mora-ao-lado-comecou-a-visitar-minha-casa-depois-que-eu-ajudei-uma-garotinha-perdida|A História de Como Uma Linda Aluna Transferida Que Mora ao Lado Começou a Visitar Minha Casa Depois Que Eu Ajudei Uma Garotinha Perdida|The Story of How a Beautiful Foreign Student Who Lives Next Door Started to Visit My House After I Helped a Lost Little Girl|Otonari Asobi
a-historia-de-quando-eu-reencarnei-como-um-slime|A História de Quando eu Reencarnei como um Slime|That Time I Got Reincarnated as a Slime|Tensei Shitara Slime Datta Ken|Tensura
a-imperatriz-abandonada|A Imperatriz Abandonada|The Abandoned Empress
a-lenda-da-lamina-do-norte|A Lenda da Lâmina do Norte|Legend of the Northern Blade
a-machinedoll-inigualavel|A Machine-Doll Inigualável|Unbreakable Machine-Doll|Machine-Doll wa Kizutsukanai
a-minha-carinhosa-vizinha-russa-alyasan|A Minha Carinhosa Vizinha Russa Alya-san|Alya Sometimes Hides Her Feelings in Russian|Tokidoki Bosotto Russia-go de Dereru Tonari no Alya-san|Roshidere
a-saga-de-tanya-a-maligna|A Saga de Tanya, a Maligna|The Saga of Tanya the Evil|Youjo Senki
a-saga-de-valhalla|A Saga de Valhalla|Valhalla Saga
a-segunda-vinda-da-gula|A Segunda Vinda da Gula|The Second Coming of Gluttony
a-senpai-coelhinha|A Senpai Coelhinha|Rascal Does Not Dream of Bunny Girl Senpai|Seishun Buta Yarou wa Bunny Girl Senpai no Yume wo Minai
a-shocking-terrifying-short-story|Uma Pequena História Apavorante e Chocante|A Shocking, Terrifying Short Story
a-vila-inverte-a-ampulheta|A Vilã Inverte a Ampulheta|The Villainess Turns the Hourglass|The Villainess Reverses the Hourglass
a-vinda-do-heroi-de-nivel-maximo|A Vinda do Herói de Nível Máximo|The Max Level Hero Strikes Back
a-vinganca-do-curandeiro-agora-e-a-minha-vez-de-foder-com-voces|A Vingança do Curandeiro: Agora é a Minha Vez de Foder com Vocês|Redo of Healer|Kaifuku Jutsushi no Yarinaoshi
a-will-eternal|Uma Vontade Eterna|A Will Eternal|Yi Nian Yong Heng
a-world-worth-protecting|Um Mundo que Vale a Pena Proteger|A World Worth Protecting
abe-o-mago|Abe, o Mago|Abe the Wizard
abyss-domination|Dominação do Abismo|Abyss Domination
academia-dos-magos-de-elite|Academia dos Magos de Elite|Elite Mages' Academy
advent-of-the-archmage|Advento do Arquimago|Advent of the Archmage
advento-das-tres-calamidades|Advento das Três Calamidades|Advent of the Three Calamities
alem-do-tempo|Além do Tempo|Beyond the Timescape|Outside of Time
alya-as-vezes-esconde-seus-sentimentos-em-russo|Alya ás Vezes Esconde seus Sentimentos em Russo|Alya Sometimes Hides Her Feelings in Russian|Tokidoki Bosotto Russia-go de Dereru Tonari no Alya-san|Roshidere
amigo-de-infancia-da-zenite|Amigo de Infância da Zênite|Childhood Friend of the Zenith
amor-chunibyo--outros-delirios|Amor, Chunibyo & Outros Delírios!|Love, Chunibyo & Other Delusions|Chuunibyou demo Koi ga Shitai
ancient-godly-monarch|Monarca Divino Ancestral|Ancient Godly Monarch
antimagic-academy-the-35th-test-platoon|O 35º Pelotão Experimental da Academia Anti-Magia|Anti-Magic Academy: The 35th Test Platoon|Taimadou Gakuen 35 Shiken Shoutai
apostolo-astral|Apóstolo Astral|Astral Apostle
aquela-pessoa-mais-tarde|Aquela Pessoa. Mais Tarde…|That Person. Later on...|Sono Mono. Nochi ni
arifureta-do-comum-ao-mais-forte-do-mundo|Arifureta: Do Comum ao Mais Forte do Mundo|Arifureta: From Commonplace to World's Strongest|Arifureta Shokugyou de Sekai Saikyou
ascendance-of-a-bookworm|Ascensão de uma Viciada em Livros|Ascendance of a Bookworm|Honzuki no Gekokujou
avalon-dos-cinco-elementos|Avalon dos Cinco Elementos|Avalon of Five Elements
avatar-do-rei|Avatar do Rei|The King's Avatar|Quan Zhi Gao Shou
battle-through-the-heavens|Batalha Através dos Céus|Battle Through the Heavens|Doupo Cangqiong|BTTH
battle-through-the-heavens--the-legend-of-yao-lao|Batalha Através dos Céus - A Lenda de Yao Lao|Battle Through the Heavens: The Legend of Yao Lao|BTTH
beauty-and-the-bodyguard|A Beldade e o Guarda-Costas|Beauty and the Bodyguard
berserker-da-gula|Berserker da Gula|Berserk of Gluttony|Boushoku no Berserk
black-tech-internet-cafe-system|Sistema de Cybercafé de Tecnologia Sombria|Black Tech Internet Cafe System
bofuri--eu-nao-quero-me-machucar-entao-eu-vou-maximizar-minha-defesa|Bofuri: Eu Não Quero me Machucar, Então Eu Vou Maximizar minha Defesa|I Don't Want to Get Hurt, so I'll Max Out My Defense|Itai no wa Iya nano de Bougyoryoku ni Kyokufuri Shitai to Omoimasu
bofuri--fortaleci-tanto-a-defesa-que-acabei-virando-overpower-webnovel|Bofuri: Fortaleci Tanto a Defesa que Acabei Virando Overpower! (Webnovel)|I Don't Want to Get Hurt, so I'll Max Out My Defense|Itai no wa Iya nano de Bougyoryoku ni Kyokufuri Shitai to Omoimasu
bofuri-fortaleci-tanto-a-defesa-que-acabei-virando-overpower|Bofuri: Fortaleci Tanto a Defesa que Acabei Virando Overpower!|I Don't Want to Get Hurt, so I'll Max Out My Defense|Itai no wa Iya nano de Bougyoryoku ni Kyokufuri Shitai to Omoimasu
brasas-do-mar-profundo|Brasas do Mar Profundo|Deep Sea Embers
bringing-the-farm-to-live-in-another-world|Trazendo a Fazenda para Viver em Outro Mundo|Bringing the Farm to Live in Another World
bruxo-inumano|Bruxo Inumano|Inhuman Warlock
bungou-stray-dogs-a-historia-nao-contada-da-fundacao-da-agencia-de-detetives|Bungou Stray Dogs: A História Não Contada da Fundação da Agência de Detetives|Bungo Stray Dogs: The Untold Origins of the Detective Agency
bungou-stray-dogs-beast|Bungou Stray Dogs: BEAST|Bungo Stray Dogs: Beast
bungou-stray-dogs-dazai-e-chuuya-quinze-anos|Bungou Stray Dogs: Dazai e Chuuya, Quinze Anos|Bungo Stray Dogs: Dazai, Chuuya, Age Fifteen
bungou-stray-dogs-exame-de-admissao-do-osamu-dazai|Bungou Stray Dogs: Exame de Admissão do Osamu Dazai|Bungo Stray Dogs: Osamu Dazai's Entrance Exam
bungou-stray-dogs-gaiden-ayatsuji-yukito-vs-kyougoku-natsuhiko|Bungou Stray Dogs Gaiden: Ayatsuji Yukito VS Kyougoku Natsuhiko|Bungo Stray Dogs: Another Story: Yukito Ayatsuji vs. Natsuhiko Kyogoku
bungou-stray-dogs-osamu-dazai-e-a-era-das-trevas|Bungou Stray Dogs: Osamu Dazai e a Era das Trevas|Bungo Stray Dogs: Osamu Dazai and the Dark Era
caminho-das-escolhas|Caminho das Escolhas|Way of Choices|Ze Tian Ji|Fighter of the Destiny
caminho-para-o-cultivo-duplo|Caminho para o Cultivo Duplo|Dual Cultivation
charm-of-soul-pets|Encanto dos Animais Espirituais|Charm of Soul Pets
cheat-do-crescimento|Cheat do Crescimento|I Became Able to Do Anything With My Growth Cheat, but I Can't Seem to Get Out of Being Jobless|Seichou Cheat de Nandemo Dekiru you ni Natta ga
chitose-esta-dentro-da-garrafa-de-ramune|Chitose está dentro da Garrafa de Ramune|Chitose Is in the Ramune Bottle|Chitose-kun wa Ramune Bin no Naka
chrysalis|Crisálida|Chrysalis
chuunibyou-demo-koi-ga-shitai|Quero me Apaixonar Mesmo Tendo Chuunibyou!|Love, Chunibyo & Other Delusions|Chuunibyou demo Koi ga Shitai
circulo-da-inevitabilidade|Círculo da Inevitabilidade|Circle of Inevitability|Lord of the Mysteries 2|LOTM 2
class-de-2-banme-ni-kawaii-onnanoko-to-tomodachi-ni-natta|Class de 2 Banme ni Kawaii Onnanoko To Tomodachi Ni Natta|I Became Friends with the Second Cutest Girl in My Class
classic-club-series|Série "Clube de Clássicos"|Classic Literature Club|Koten-bu|Hyouka
classroom-of-the-elite|Classroom of The Elite|Classroom of the Elite|Youkoso Jitsuryoku Shijou Shugi no Kyoushitsu e|COTE
clube-de-genios|Clube de Gênios|Genius Club
clube-de-troca-trafford|Clube de Troca Trafford|Trafford's Trading Club
coiling-dragon|Despertar do Dragão|Coiling Dragon|Panlong
commanding-wind-and-cloud|Comandando Vento e Nuvem|Commanding Wind and Cloud
como-nao-invocar-um-rei-demonio|Como NÃO Invocar um Rei Demônio|How Not to Summon a Demon Lord|Isekai Maou to Shoukan Shoujo no Dorei Majutsu
contra-os-deuses|Contra os Deuses|Against the Gods|Ni Tian Xie Shen|ATG
convocando-a-espada-sagrada|Convocando a Espada Sagrada|Summoning the Holy Sword
coral-da-lua|Coral da Lua|Tsuki no Sango
criador-de-customizacao-de-mundo|Criador de Customização de Mundo|World Customize Creator
criador-de-finais|Criador de Finais|Ending Maker
cuidado-com-o-frango|Cuidado com o Frango|Beware of Chicken
cult-of-sacred-runes|Culto das Runas Sagradas|Cult of the Sacred Runes
dao-do-imortal-bizarro|Dao do Imortal Bizarro|Dao of the Bizarre Immortal|Dao Gui Yi Xian
dead-on-mars|Morto em Marte|Dead on Mars
debaixo-do-carvalho|Debaixo do Carvalho|Under the Oak Tree
deixeme-jogar-em-paz|Deixe-me Jogar em Paz|Let Me Game in Peace
demons-virtue|A Virtude do Demônio|Demon's Virtue
desafiando-os-nove-ceus|Desafiando os Nove Céus|Transcending the Nine Heavens
despertar-do-nobre-preguicoso|Despertar do Nobre Preguiçoso|The Lazy Lord Masters the Sword|The Lazy Prince Becomes a Genius
destino-subvertido|Destino Subvertido|Overthrowing Fate
deus-da-espada-em-um-mundo-de-magia|Deus da Espada em um Mundo de Magia|Sword God in a World of Magic
deus-do-crime|Deus do Crime|God of Crime
deus-marcial-asura|Deus Marcial Asura|Martial God Asura|MGA
deus-marcial-do-espaco|Deus Marcial do Espaço|Martial God Space
diarios-de-uma-apotecaria|Diários de uma Apotecária|The Apothecary Diaries|Kusuriya no Hitorigoto
divindade-contra-o-sistema-divino|Divindade: Contra o Sistema Divino|Divinity: Against the Godly System
doulou-dalu-ii|Doulou Dalu II|Soul Land II|Douluo Dalu II|Unrivaled Tang Sect
douluo-dalu|Douluo Dalu|Soul Land
dragoes-sequestrados|Dragões Sequestrados|Kidnapped Dragons
dragon-prince-yuan|Venerável Yuan|Dragon Prince Yuan|Yuan Zun
dual-cultivation|Cultivo Duplo|Dual Cultivation
dungeon-ni-deai-o-motomeru-no-wa-machigatteiru-darou-ka|É Errado Esperar por Encontros na Masmorra?|Is It Wrong to Try to Pick Up Girls in a Dungeon?|Dungeon ni Deai wo Motomeru no wa Machigatteiru Darou ka|DanMachi
dungeon-ni-deai-o-motomeru-no-wa-machigatteiru-darou-ka-gaiden--sword-oratoria|É Errado Esperar por Encontros na Masmorra? - Oratória da Espada|Is It Wrong to Try to Pick Up Girls in a Dungeon? On the Side: Sword Oratoria|DanMachi Gaiden
e-dai-que-sou-uma-aranha|E daí que sou uma Aranha?|So I'm a Spider, So What?|Kumo Desu ga, Nani ka?
end-of-the-magic-era|O Fim da Era da Magia|End of the Magic Era
endless-path-infinite-cosmos|Caminho Interminável: Cosmo Infinito|Endless Path: Infinite Cosmos
epico-do-dragao-vampiro|Épico do Dragão Vampiro|Epic of the Vampire Dragon
era-dos-adeptos|Era dos Adeptos|Age of Adepts
escolhame-gacha-infinito|Escolha-me! Gacha Infinito|Pick Me Up, Infinite Gacha
escravo-das-sombras|Escravo das Sombras|Shadow Slave
especialista-de-atualizacao-em-outro-mundo|Especialista de Atualização em Outro Mundo|Upgrade Specialist in Another World
esqueleto-nivel-1|Esqueleto Nível 1|Level 1 Skeleton
estou-sendo-criada-por-viloes|Estou Sendo Criada por Vilões|I'm Being Raised by Villains
estrela-celestial|Estrela Celestial|Heavenly Star
eu-mimei-a-kuuderella-vizinha-e-vou-dar-a-ela-a-chave-da-minha-casa-|Eu Mimei a Kuuderella Vizinha, E Vou Dar a Ela a Chave da Minha Casa.|I Spoiled Quderella Next Door and I'm Going to Give Her a Key to My House
eu-realmente-nao-sou-o-lacaio-do-deus-demonio|Eu Realmente não sou o Lacaio do Deus Demônio|I'm Really Not the Demon God's Lackey
eu-reencarnei-em-uma-maquina-de-vendas|Eu Reencarnei em Uma Máquina de Vendas|Reborn as a Vending Machine, I Now Wander the Dungeon|Jidou Hanbaiki ni Umarekawatta Ore wa Meikyuu wo Samayou
eu-selarei-os-ceus|Eu Selarei os Céus|I Shall Seal the Heavens|ISSTH
eu-sou-o-unico-necromante|Eu Sou o Único Necromante|I Am the Only Necromancer|The Lone Necromancer
eu-sou-o-vilao-predestinado|Eu Sou o Vilão Predestinado|I Am the Fated Villain
eu-vou-superar-o-mc|Eu Vou Superar o MC|I Will Surpass the MC
evil-emperors-wild-consort|Concubina Feroz do Imperador Maligno|Evil Emperor's Wild Consort
exaltem-o-orc|Exaltem o Orc!|Praise the Orc!
feiticeiro-de-sangue|Feiticeiro de Sangue|Blood Warlock
full-marks-hidden-marriage-pick-up-a-son-get-a-free-husband|Nota Máxima Em Um Casamento Escondido: Pegue Um Filho e Consiga Um Marido De Graça|Full Marks Hidden Marriage: Pick Up a Son, Get a Free Husband
ganhei-uma-nova-habilidade-toda-vez-que-fui-exilado-e-apos-100-mundos-diferentes-me-tornei-imbativel|Ganhei uma Nova Habilidade Toda Vez que Fui Exilado, e Após 100 Mundos Diferentes, Me Tornei Imbativel|I Got a New Skill Every Time I Was Exiled, and After 100 Different Worlds, I Was Unmatched|Tsuihou sareru Tabi ni Skill wo Te ni Ireta Ore ga
genio-do-teletransporte-da-academia-de-magia|Gênio do Teletransporte da Academia de Magia|Magic Academy's Genius Blinker
gimai-seikatsu|Gimai Seikatsu|Days with My Stepsister
god-of-slaughter|Deus do Massacre|God of Slaughter
godly-model-creator|Criador do Modelo Divino|Godly Model Creator
grancrest-senki|Grancrest Senki|Record of Grancrest War
grimgar-de-fantasia-e-cinzas|Grimgar de Fantasia e Cinzas|Grimgar of Fantasy and Ash|Hai to Gensou no Grimgar
guia-de-sobrevivencia-do-extra-da-academia|Guia de Sobrevivência do Extra da Academia|The Extra's Academy Survival Guide
haganai-eu-tenho-poucos-amigos|Haganai: Eu Tenho Poucos Amigos!|I Don't Have Many Friends|Boku wa Tomodachi ga Sukunai
hitsugi-no-chaika|Chaika -A Princesa do Caixão|Chaika: The Coffin Princess|Hitsugi no Chaika
imortal-renegado|Imortal Renegado|Renegade Immortal|Xian Ni
imperador-primordial|Imperador Primordial|Emperor's Domination
imperial-god-emperor|Imperador Divino Imponente|Imperial God Emperor
infinite-competitive-dungeon-society|Sociedade Competitiva de Masmorras Infinitas|Infinite Competitive Dungeon Society|ICDS
jovens-sao-problema-ate-em-outro-mundo|Jovens são Problema até em Outro Mundo!|Problem Children Are Coming from Another World, Aren't They?|Mondaiji-tachi ga Isekai kara Kuru Sou Desu yo?
keyboard-immortal|Teclado Imortal|Keyboard Immortal
kimi-no-suizou-wo-tabetai|Quero Comer seu Pâncreas|I Want to Eat Your Pancreas|Kimi no Suizou wo Tabetai
king-of-gods|Rei dos Deuses|King of Gods
kono-subarashii-sekai-ni-shukufuku-wo|Abençoado Seja este Mundo Maravilhoso!|KonoSuba: God's Blessing on This Wonderful World!|Kono Subarashii Sekai ni Shukufuku wo
kono-subarashii-sekai-ni-shukufuku-wo--spin-offs|Abençoado Seja Este Mundo Maravilhoso! Spin Off|KonoSuba: God's Blessing on This Wonderful World! Spin-off|Kono Subarashii Sekai ni Shukufuku wo
leitor-onisciente|Leitor Onisciente|Omniscient Reader's Viewpoint|ORV
lenda-dos-herois-galacticos|Lenda dos Heróis Galácticos|Legend of the Galactic Heroes|Ginga Eiyuu Densetsu|LOGH
lendario-escultor-do-luar|Lendário Escultor do Luar|The Legendary Moonlight Sculptor|LMS
library-of-heavens-path|Biblioteca do Caminho Celestial|Library of Heaven's Path
life-hunter|Caçador de Vidas|Life Hunter
limitless-sword-god|Deus das Espadas Ilimitadas|Limitless Sword God
loja-de-bestas-astrais|Loja de Bestas Astrais|Astral Pet Store
lorde-dos-misterios|Lorde dos Mistérios|Lord of the Mysteries|Lord of Mysteries|LOTM|Guimi Zhi Zhu
madan-no-ou-to-vanadis|O Rei dos Projéteis Mágicos e Vanadis|Lord Marksman and Vanadis|Madan no Ou to Vanadis
mae-da-aprendizagem|Mãe da Aprendizagem|Mother of Learning
magus-supremo|Magus Supremo|Supreme Magus
mahouka-koukou-no-rettousei|O Estudante Inferior da Escola de Magia|The Irregular at Magic High School|Mahouka Koukou no Rettousei
maldita-reencarnacao|Maldita Reencarnação|Damn Reincarnation
mana-infinita-no-apocalipse|Mana Infinita no Apocalipse|Infinite Mana in the Apocalypse
marca-do-dragao-do-deus-da-guerra|Marca do Dragão do Deus da Guerra|Dragon-Marked War God
marcha-mortal-aventuras-em-um-mundo-paralelo|Marcha Mortal: Aventuras em um Mundo Paralelo|Death March to the Parallel World Rhapsody|Death March Kara Hajimaru Isekai Kyousoukyoku
marcha-mortal-rumo-a-aventuras-no-mundo-paralelo|Marcha Mortal: Rumo a Aventuras no Mundo Paralelo|Death March to the Parallel World Rhapsody|Death March Kara Hajimaru Isekai Kyousoukyoku
martial-world|Mundo Marcial|Martial World
mate-o-sol|Mate o Sol|Kill the Sun
me-deixa-jogar-porra|Me Deixa Jogar, Porra|Let Me Game in Peace
me-tornei-uma-espada-ao-reencarnar|Me Tornei uma Espada ao Reencarnar|Reincarnated as a Sword|Tensei Shitara Ken Deshita
medico-da-peste|Médico da Peste|Plague Doctor
mestre-cacador-k|Mestre Caçador K|Master Hunter K
mestre-das-palavras-douradas|Mestre das Palavras Douradas|Konjiki no Wordmaster|Konjiki no Moji Tsukai
meu-sistema-de-dragao|Meu Sistema de Dragão|My Dragon System
minha-meiairma-e-minha-ex|Minha Meia-irmã é Minha Ex|My Stepmom's Daughter Is My Ex|Mamahaha no Tsurego ga Motokano Datta
minha-simulacao-de-longevidade|Minha Simulação de Longevidade|My Longevity Simulation
minhas-tres-esposas-sao-lindas-vampiras|Minhas Três Esposas São Lindas Vampiras|My Three Wives Are Beautiful Vampires
monarca-do-mal-de-outro-mundo|Monarca do Mal de Outro Mundo|Otherworldly Evil Monarch
monarch-of-evernight|Monarca da Noite Eterna|Monarch of Evernight
mundo-marcial-verdadeiro|Mundo Marcial Verdadeiro|True Martial World
mushoku-tensei-reencarnacao-do-desempregado|Mushoku Tensei: Reencarnação do Desempregado|Mushoku Tensei: Jobless Reincarnation
mushoku-tensei-se-reencarnar-viva-plenamente|Mushoku Tensei: Se Reencarnar, Viva Plenamente!|Mushoku Tensei: Jobless Reincarnation
mutacao-da-joia-celestial|Mutação da Jóia Celestial|Heavenly Jewel Change
my-house-of-horrors|Minha Casa dos Horrores|My House of Horrors
my-vampire-system|Meu Sistema Vampiro|My Vampire System
nano-maquina|Nano Máquina|Nano Machine
nascimento-da-espada-demoniaca|Nascimento da Espada Demoníaca|Birth of the Demonic Sword
necromante-da-estacao-de-seul|Necromante da Estação de Seul|Seoul Station's Necromancer
nesta-vida-eu-serei-a-matriarca|Nesta Vida Eu Serei A Matriarca|I Shall Master This Family|I'll Be the Matriarch in This Life
never-die-extra|Nunca Morra, Figurante|Never Die Extra
o-anjo-da-porta-ao-lado-me-mima-demais|O Anjo da Porta ao Lado Me Mima Demais|The Angel Next Door Spoils Me Rotten|Otonari no Tenshi-sama
o-anjo-da-porta-do-lado-me-mima-demais|O Anjo da Porta do Lado me Mima Demais|The Angel Next Door Spoils Me Rotten|Otonari no Tenshi-sama
o-conto-de-fadas-da-madrasta|O Conto de Fadas da Madrasta|A Stepmother's Marchen|The Fantasie of a Stepmother
o-dilema-de-um-arquidemonio--como-amar-sua-noiva-elfa|O Dilema de Um Arquidemônio: Como Amar sua Noiva Elfa|An Archdemon's Dilemma: How to Love Your Elf Bride|Maou no Ore ga Dorei Elf wo Yome ni Shitanda ga
o-grande-governante|O Grande Governante|The Great Ruler|Da Zhu Zai
o-lendario-mecanico|O Lendário Mecânico|The Legendary Mechanic
o-lixo-da-familia-do-conde|O Lixo da Família do Conde|Trash of the Count's Family|Lout of the Count's Family
o-mago-de-agua|O Mago de Água|The Water Magician|Mizu Zokusei no Mahoutsukai
o-mago-devorador-de-livros|O Mago Devorador de Livros|The Book Eating Magician
o-maior-mago-da-terra|O Maior Mago da Terra|Earth's Greatest Magus
o-melhor-assassino-do-mundo-reencarna-em-outro-mundo-como-um-aristocrata-|O Melhor Assassino do Mundo Reencarna em Outro Mundo como um Aristocrata.|The World's Finest Assassin Gets Reincarnated in Another World as an Aristocrat|Sekai Saikou no Ansatsusha
o-mundo-online|O Mundo Online|The World Online
o-mundo-posapocalipse|O Mundo Pós-Apocalipse|The World After the Fall
o-nobre-preguicoso-domina-a-espada|O Nobre Preguiçoso Domina a Espada|The Lazy Lord Masters the Sword|The Lazy Prince Becomes a Genius
o-novo-portal|O Novo Portal|The New Gate
o-ponto-de-vista-do-autor|O Ponto de Vista do Autor|The Author's POV
o-regressor-e-a-santa-cega|O Regressor e a Santa Cega|The Regressor and the Blind Saint
o-rei-da-caverna--bora-ficar-fortao-minerando-|O Rei da Caverna ~ Bora Ficar Fortão Minerando? ~|The Cave King Will Live a Paradise Life|Doukutsuou kara Hajimeru Rakuen Life
o-retorno-da-cavaleira|O Retorno da Cavaleira|Return of the Female Knight
o-retorno-da-gula|O Retorno da Gula|The Second Coming of Gluttony
o-retorno-do-heroi--maou-junte-se-a-mim-em-minha-vinganca-|O Retorno do Herói ~ Maou, Junte-se a mim em Minha Vingança ~|The Hero Laughs While Walking the Path of Vengeance a Second Time|Nidome no Yuusha
o-sistema-de-linhagem|O Sistema de Linhagem|The Bloodline System
o-sistema-do-ultimo-desejo|O Sistema do Ultimo Desejo|The Last Wish System
o-toque-mecanico|O Toque Mecânico|The Mech Touch
o-tutorial-e-tao-dificil|O Tutorial É Tão Difícil|The Tutorial Is Too Hard
o-unico-fazendeiro-da-torre|O Único Fazendeiro da Torre|Solo Farming in the Tower
o-vilao-quer-viver|O Vilão Quer Viver|The Villain Wants to Live
oda-nobuna-no-yabou|A Ambição de Oda Nobunaga|The Ambition of Oda Nobuna|Oda Nobuna no Yabou
orc-eroica|Orc Eroica|Orc Eroica|Orc Eiyuu Monogatari
ore-no-kanojo-to-osananajimi-ga-shuraba-sugiru|Minha Namorada e Amiga de Infância Brigam Demais|Oreshura|Ore no Kanojo to Osananajimi ga Shuraba Sugiru
os-npcs-desse-jogo-sao-humanos-so-pode-ser|Os NPCs Desse Jogo São Humanos, Só Pode Ser!|The NPCs in This Village Sim Game Must Be Real!|Murazukuri Game no NPC
os-piores-aventureiros-salvarao-o-mundo|Os Piores Aventureiros Salvarão o Mundo|Apparently, Disillusioned Adventurers Will Save the World|Ningen Fushin no Boukensha-tachi ga Sekai wo Sukuu you desu
otomege-fodeu-entrei-num-joguinho-pra-meninas|Otomege: Fodeu! Entrei num Joguinho pra Meninas!|Trapped in a Dating Sim: The World of Otome Games Is Tough for Mobs|Otome Game Sekai wa Mob ni Kibishii Sekai desu|Mobuseka
pai-eu-nao-quero-me-casar|Pai, Eu Não Quero Me Casar|Father, I Don't Want This Marriage
para-meu-pai-e-a-pessoa-em-suas-memorias|Para Meu Pai e à Pessoa em suas Memórias|Chichi to Tsuioku no Dareka ni
paragon-da-destruicao|Paragon da Destruição|Paragon of Destruction
paraiso-dos-monstros|Paraíso dos Monstros|Monster Paradise
pare-fogo-amigo|Pare, Fogo Amigo!|Stop, Friendly Fire!
personagem-de-baixo-nivel-tomozakikun|Personagem de Baixo Nível Tomozaki-kun|Bottom-Tier Character Tomozaki|Jaku-Chara Tomozaki-kun
pinaculo-marcial|Pináculo Marcial|Martial Peak
ponto-de-vista-do-leitor-onisciente|Ponto de Vista do Leitor Onisciente|Omniscient Reader's Viewpoint|ORV
portao-de-deus|Portão de Deus|Gate of God
posso-ser-recepcionista-da-guilda-mas-vou-solar-qualquer-chefe-para-bater-o-ponto|Posso ser recepcionista da guilda, mas vou solar qualquer chefe para bater o ponto!|I May Be a Guild Receptionist, but I'll Solo Any Boss to Clock Out on Time|Guild no Uketsukejou desu ga
princesinha-na-floresta-feerica|Princesinha na Floresta Feérica|Little Princess in Fairy Forest
principe-profano-da-dominacao|Príncipe Profano da Dominação|Profane Prince of Domination
pursuit-of-the-truth|Busca pela Verdade|Pursuit of the Truth
raio--o-unico-caminho|Raio: O Único Caminho|Lightning Is the Only Way
rakudai-kishi-no-cavalry|O Conto Heróico do Cavaleiro Fracassado|Chivalry of a Failed Knight|Rakudai Kishi no Cavalry
rebirth-of-the-thief-who-roamed-the-world|Renascimento do Ladrão que Percorreu o Mundo|Rebirth of the Thief Who Roamed the World
red-storm|Tempestade Vermelha|Red Storm
reencarnado-com-o-sistema-mais-forte|Reencarnado Com O Sistema Mais Forte|Reincarnated With the Strongest System
reencarnei-com-o-sistema-mais-forte|Reencarnei com o Sistema mais Forte|Reincarnated With the Strongest System
regresso-do-guardiao-lendario|Regresso do Guardião Lendário|Rebirth of the Legendary Guardian
regressor-da-vida-passada|Regressor da Vida Passada|Past Life Regressor
rei-demonio-personalizado|Rei Demônio Personalizado|Custom Made Demon King
rei-do-campo-de-batalha|Rei do Campo de Batalha|King of the Battlefield
rei-dos-mascotes|Rei dos Mascotes|Pet King
reincarnation-of-the-strongest-sword-god|Reencarnação do Mais Forte Deus da Espada|Reincarnation of the Strongest Sword God|RSSG
retorno-da-seita-do-monte-hua|Retorno da Seita do Monte Hua|Return of the Mount Hua Sect|Return of the Blossoming Blade
reverend-insanity|Reverendo Insanidade|Reverend Insanity
revolucao-do-rei-demonio-realista|Revolução do Rei Demônio Realista|Realist Maou ni Yoru Seiiki Naki Isekai Kaikaku
risou-no-himo-seikatsu|A Vida Ideal de um Parasita|The Ideal Sponger Life|Risou no Himo Seikatsu
rokka-no-yuusha|O Herói das Seis Flores|Rokka: Braves of the Six Flowers|Rokka no Yuusha
rokujouma-no-shinryakusha|Invasores de Rokujouma!?|Invaders of the Rokujouma!?|Rokujouma no Shinryakusha
sabikui-bisco|Sabikui Bisco|Rust-Eater Bisco
saenai-heroine-no-sodatekata|Como Criar uma Namorada Chata|Saekano: How to Raise a Boring Girlfriend|Saenai Heroine no Sodatekata
setes|Setes|Sevens
seu-nome|Seu nome.|Your Name|Kimi no Na wa
shen-yin-wang-zuo|O Trono Divino Selado|Throne of Seal|Sealed Divine Throne|Shen Yin Wang Zuo
shinmai-maou-no-testament|Testamento da Nova Irmãzinha do Rei Demônio|The Testament of Sister New Devil|Shinmai Maou no Testament
shuumatsu-nani-shitemasu-ka-isogashii-desu-ka-sukutte-moratte-ii-desu-ka|O que Você está Fazendo no Fim? Você está Ocupado? Você Poderia nos Salvar?|WorldEnd: What Do You Do at the End of the World? Are You Busy? Will You Save Us?|Shuumatsu Nani Shitemasu ka|SukaSuka
shuumatsu-nani-shitemasuka-mou-ichido-dake-aemasuka|O que Você está Fazendo no Fim? Podemos nos Encontrar apenas mais uma vez?|WorldEnd2|Shuumatsu Nani Shitemasu ka|SukaMoka
simulador-de-cidade-os-npcs-nao-estao-estranhos|Simulador de Cidade: Os NPCs não estão estranhos?|The NPCs in This Village Sim Game Must Be Real!|Murazukuri Game no NPC
sistema-de-alta-tecnologia-do-genio|Sistema de Alta Tecnologia do Gênio|Scholar's Advanced Technological System
sistema-de-evolucao-alienigena|Sistema de Evolução Alienígena|Alien Evolution System
sistema-de-linhagem-sanguinea|Sistema de Linhagem Sanguínea|The Bloodline System
sistema-de-tecnologia-avancada-do-estudioso|Sistema de Tecnologia Avançada do Estudioso|Scholar's Advanced Technological System
sistema-divino-do-harem-supremo|Sistema Divino do Harém Supremo|Supreme Harem God System
soberano-dos-tres-reinos|Soberano dos Três Reinos|Sovereign of the Three Realms
soberbo-deus-da-alquimia|Soberbo Deus da Alquimia|World Defying Dan God
sobrevivendo-no-jogo-como-um-barbaro|Sobrevivendo no Jogo como um Bárbaro|Surviving the Game as a Barbarian
star-martial-god-technique|Técnica do Deus Marcial da Estrela|Star Martial God Technique
super-detective-in-the-fictional-world|Super Detetive no Mundo Ficcional|Super Detective in the Fictional World
super-gene|Super Gene|Super God Gene
super-gene---evolucao|Super Gene Ⅱ: Evolução|Super God Gene II
sword-art-online-progressive|Sword Art Online Progressive|SAO Progressive
tales-of-demons-and-gods|Contos de Demônios e Deuses|Tales of Demons and Gods
taming-master|Mestre Domador|Taming Master
terror-infinito|Terror Infinito|Terror Infinity
the-day-we-conquered-the-dragon-castle|O Dia que Conquistamos o Castelo do Dragão|The Day We Conquered the Dragon Castle
the-first-ascended-after-the-founding-of-new-china|O Primeiro a Ascender Depois da Fundação da Nova China|The First Ascended After the Founding of New China
the-great-demon-system|O Grande Sistema Demoníaco|The Great Demon System
the-lords-empire|O Império do Lorde|The Lord's Empire
the-only-thing-i-can-upgrade-is-strength|A Única Coisa que Posso Melhorar é a Força|The Only Thing I Can Upgrade Is Strength
the-runesmith|Ferreiro Rúnico|The Runesmith
the-strongest-gene|O Gene Mais Forte|The Strongest Gene
the-worlds-finest-assassin-gets-reincarnated-in-another-world-as-an-aristocrat|The World's Finest Assassin Gets Reincarnated in Another World as an Aristocrat|The World's Finest Assassin Gets Reincarnated in Another World as an Aristocrat|Sekai Saikou no Ansatsusha
three-days-of-happiness|Três Dias de Felicidade|Three Days of Happiness|Mikkakan no Koufuku
to-aru-majutsu-no-index|Catálogo Proibido de uma Certa Magia Negra|A Certain Magical Index|Toaru Majutsu no Index
todas-essas-protagonistas-perdedoras|Todas Essas Protagonistas Perdedoras!|Too Many Losing Heroines!|Make Heroine ga Oosugiru|Makeine
tou-no-kanri-o-shite-miyou|Vamos Gerenciar uma Torre|Let's Manage the Tower|Tou no Kanri wo Shite Miyou
traicao-da-dignidade|Traição da dignidade|Betrayal of Dignity
transformacoes-estelares|Transformações Estelares|Stellar Transformations|Xing Chen Bian
trigo-e-loba|Trigo e Loba|Spice and Wolf|Ookami to Koushinryou
trono-do-deus-arcanista|Trono do Deus Arcanista|Throne of Magical Arcana
um-conto-de-cultivo-do-regressor|Um Conto de Cultivo do Regressor|A Regressor's Tale of Cultivation
um-lich-entediado|Um Lich Entediado|A Bored Lich
um-namoro-yuri-em-100-dias-impossivel|Um Namoro Yuri Em 100 Dias? Impossível!|Onna Doushi toka Arienai Desho
um-ryuuou-nunca-tem-folga|Um Ryuuou Nunca tem Folga!|The Ryuo's Work Is Never Done!|Ryuuou no Oshigoto
uma-jornada-ao-outro-mundo-sob-o-luar|Uma Jornada ao Outro Mundo sob o Luar|Tsukimichi: Moonlit Fantasy|Tsuki ga Michibiku Isekai Douchuu
upando-com-as-divindades|Upando com as Divindades|Leveling With the Gods
upando-comendo|Upando Comendo|Leveling Up, by Only Eating!
upgrade-specialist-in-another-world|Especialista de Melhorias em Outro Mundo|Upgrade Specialist in Another World
viajante-do-amanhecer|Viajante do Amanhecer|The Dawn Traveler
virtual-world-peerless-white-emperor|Mundo Virtual: Imperador Branco Inigualável|Virtual World: Peerless White Emperor
vivendo-neste-mundo-com-cortar--colar|Vivendo Neste Mundo com Cortar & Colar|Living in This World With Cut & Paste|Cut & Paste de Kono Sekai wo Ikite Iku
voce-e-a-minha-gloria|Você é a Minha Glória|You Are My Glory
war-sovereign-soaring-the-heavens|Soberano da Guerra Ascendendo aos Céus|War Sovereign Soaring the Heavens
warlock-apprentice|Aprendiz de Mago|Warlock Apprentice
womanizing-mage|O Mago Mulherengo|Womanizing Mage
world-development-system|Sistema de Desenvolvimento Mundial|World Development System
world-domination-system|Sistema de Dominação Mundial|World Domination System
world-of-immortals|Mundo de Imortais|World of Immortals
wu-dong-qian-kun|Universo Marcial|Martial Universe|Wu Dong Qian Kun
yahari-ore-no-seishun-love-comedy-wa-machigatteiru|Como eu Esperava, Minha Comédia Romântica Juvenil está Errada|My Youth Romantic Comedy Is Wrong, as I Expected|Yahari Ore no Seishun Love Comedy wa Machigatteiru|Oregairu
yumemiru|Yumemiru|Yumemiru Danshi wa Genjitsushugisha
zhan-long|Matador de Dragões|Zhan Long
zhu-xian|Dinastia de Jade|Jade Dynasty|Zhu Xian
esquecido-por-deus|Esquecido Por Deus|Everyone Else is a Returnee
a-esposa-excentrica-nao-e-tao-malvada|A Esposa Excêntrica Não é Tão Malvada|Perfect Secret Love: The Bad New Wife Is a Little Sweet
nascimento-de-um-demonio|Nascimento de um Demônio|Demon's Diary
mortal-imortal|Mortal Imortal|A Record of a Mortal's Journey to Immortality|RMJI
deus-das-artes-marciais|Deus das Artes Marciais|Peerless Martial God
inigualavel-deus-marcial|Inigualável Deus Marcial|Peerless Martial God
a-ascensao-do-deusrei|A Ascensão do Deus-Rei|World Domination System
gladiador-cosmico|Gladiador Cósmico|Swallowed Star
"""
