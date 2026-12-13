package com.example.util

import java.text.BreakIterator
import java.text.Normalizer
import java.util.Locale

enum class EmojiCategory(val id: String, val title: String) {
    RECENTS("recents", "Recientes"),
    SMILEYS_AND_PEOPLE("smileys_people", "Caras y personas"),
    ANIMALS_AND_NATURE("animals_nature", "Animales y naturaleza"),
    FOOD_AND_DRINK("food_drink", "Comida y bebida"),
    ACTIVITIES("activities", "Actividades"),
    TRAVEL_AND_PLACES("travel_places", "Viajes y lugares"),
    OBJECTS("objects", "Objetos"),
    SYMBOLS("symbols", "Símbolos"),
    FLAGS("flags", "Banderas")
}

data class EmojiCatalogItem(
    val emoji: String,
    val keywords: String,
    val category: EmojiCategory
)

data class EmojiCategorySection(
    val category: EmojiCategory,
    val items: List<EmojiCatalogItem>
)

/**
 * Full categorized Unicode emoji catalog modeled after Telegram's emoji picker,
 * with bilingual Spanish/English search tags and grapheme-safe backspace editing.
 */
object EmojiCatalog {

    val DefaultRecentEmojis: List<String> = listOf(
        "😂", "❤️", "🤣", "😍", "👍", "🙏", "🔥", "🎉",
        "🥰", "😭", "😎", "👏", "✨", "💯", "🥳", "😘"
    )

    private fun group(
        category: EmojiCategory,
        tags: String,
        vararg emojis: String
    ): List<EmojiCatalogItem> {
        val combinedTags = normalizeForSearch("$tags ${category.title}")
        return emojis.map { EmojiCatalogItem(emoji = it, keywords = combinedTags, category = category) }
    }

    private val smileysAndPeopleItems: List<EmojiCatalogItem> = buildList {
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "cara feliz sonrisa risa alegria jajaja笑 smile happy laugh grin",
            "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂", "🙂", "🙃", "🫠", "😉", "😊", "😇"
        ))
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "amor corazon beso enamorado carino te amo love heart kiss blush",
            "🥰", "😍", "🤩", "😘", "😗", "☺️", "😚", "😙", "🥲"
        ))
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "lengua loco broma guiño dinero rico sabor tongue wink goofy yum money",
            "😋", "😛", "😜", "🤪", "😝", "🤑"
        ))
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "abrazo pensativo duda silencio secreto shh hug thinking suspicious",
            "🤗", "🤭", "🫢", "🫣", "🤫", "🤔", "🫡"
        ))
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "serio neutral aburrido ojo sospecha mentira zzz neutral expressionless eye roll",
            "🤐", "🤨", "😐", "😑", "😶", "🫥", "😶‍🌫️", "😏", "😒", "🙄", "😬", "😮‍💨", "🤥"
        ))
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "alivio sueno dormir cansado enfermo fiebre frio calor mareado sleepy sick tired",
            "😌", "😔", "😪", "🤤", "😴", "😷", "🤒", "🤕", "🤢", "🤮", "🤧", "🥵", "🥶", "🥴", "😵", "😵‍💫", "🤯"
        ))
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "vaquero fiesta lentes cool inteligente nerd monoculo cowboy party sunglasses nerd",
            "🤠", "🥳", "🥸", "😎", "🤓", "🧐"
        ))
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "triste llanto llorar miedo asustado sorpresa preocupado sad cry fear shock worried",
            "😕", "🫤", "😟", "🙁", "☹️", "😮", "😯", "😲", "😳", "🥺", "🥹", "😦", "😧", "😨", "😰", "😥", "😢", "😭", "😱", "😖", "😣", "😞", "😓", "😩", "😫", "🥱"
        ))
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "enojo enojado furia groseria diablo payaso fantasma calavera robot alien angry devil ghost skull robot",
            "😤", "😡", "😠", "🤬", "😈", "👿", "💀", "☠️", "💩", "🤡", "👹", "👺", "👻", "👽", "👾", "🤖"
        ))
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "gato sonrisa miau mono silencio secreto cat monkey hear no evil see speak",
            "😺", "😸", "😹", "😻", "😼", "😽", "🙀", "😿", "😾", "🙈", "🙉", "🙊"
        ))
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "labios beso boca lengua ojo oreja nariz cerebro corazon anatomical kiss lips eye",
            "💋", "💌", "💘", "💝", "💖", "💗", "💓", "💞", "💕", "💟", "❣️", "💔", "❤️‍🔥", "❤️‍🩹", "❤️", "🩷", "🧡", "💛", "💚", "💙", "🩵", "💜", "🤎", "🖤", "🩶", "🤍"
        ))
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "mano saludo hola alto cinco palma aplauso pulgar arriba abajo ok paz amor te quiero hand wave clap thumbs up ok peace",
            "👋", "🤚", "🖐️", "✋", "🖖", "🫱", "🫲", "🫳", "🫴", "👌", "🤌", "🤏", "✌️", "🤞", "🫰", "🤟", "🤘", "🤙", "👈", "👉", "👆", "🖕", "👇", "☝️", "🫵", "👍", "👎", "✊", "👊", "🤛", "🤜", "👏", "🙌", "🫶", "👐", "🤲", "🤝", "🙏", "✍️", "💅", "🤳", "💪", "🦾", "🦿", "🦵", "🦶", "👂", "🦻", "👃", "🧠", "🫀", "🫁", "🦷", "🦴", "👀", "👁️", "👅", "👄", "🫦"
        ))
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "bebe nino nina persona mujer hombre abuelo abuela familia pareja baby child person woman man elderly",
            "👶", "🧒", "👦", "👧", "🧑", "👱", "👨", "🧔", "👩", "🧓", "👴", "👵", "🙍", "🙎", "🙅", "🙆", "💁", "🙋", "🧏", "🙇", "🤦", "🤷"
        ))
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "doctor policia bombero estudiante maestro cocinero trabajador artista superhero familia trabajo job profession",
            "👮", "🕵️", "💂", "🥷", "👷", "🫅", "🤴", "👸", "👳", "👲", "🧕", "🤵", "👰", "🤰", "🤱", "👼", "🎅", "🤶", "🦸", "🦹", "🧙", "🧚", "🧛", "🧜", "🧝", "🧞", "🧟", "🧌"
        ))
        addAll(group(
            EmojiCategory.SMILEYS_AND_PEOPLE,
            "corte masaje caminar correr bailar fiesta pareja familia beso abrazo walk run dance family couple",
            "💆", "💇", "🚶", "🧍", "🧎", "🏃", "💃", "🕺", "🕴️", "👯", "🧖", "🧗", "🤺", "🏇", "⛷️", "🏂", "🏌️", "🏄", "🚣", "🏊", "⛹️", "🏋️", "🚴", "🚵", "🤸", "🤼", "🤽", "🤾", "🤹", "🧘", "🛀", "🛌", "👭", "👫", "👬", "💏", "💑", "👨‍👩‍👧", "👨‍👩‍👧‍👦", "👨‍👩‍👦‍👦", "👨‍👩‍👧‍👧", "🗣️", "👤", "👥", "🫂", "👣"
        ))
    }.distinctBy { it.emoji }

    private val animalsAndNatureItems: List<EmojiCatalogItem> = buildList {
        addAll(group(
            EmojiCategory.ANIMALS_AND_NATURE,
            "perro cachorro gato leon tigre mono zorro oso panda vaca cerdo animal dog cat lion tiger bear cow pig",
            "🐶", "🐱", "🐭", "🐹", "🐰", "🦊", "🐻", "🐼", "🐻‍❄️", "🐨", "🐯", "🦁", "🐮", "🐷", "🐽", "🐸", "🐵"
        ))
        addAll(group(
            EmojiCategory.ANIMALS_AND_NATURE,
            "gallina pollo pato aguila buho pajaro pinguino flamenco loro bird chicken duck owl penguin",
            "🐔", "🐧", "🐦", "🐤", "🐣", "🐥", "🦆", "🦅", "🦉", "🦇", "🐺", "🐗", "🐴", "🦄", "🐝", "🪱", "🐛", "🦋", "🐌", "🐞", "🐜", "🪰", "🪲", "🪳", "🦟", "🦗", "🕷️", "🕸️", "🦂", "🐢", "🐍", "🦎", "🦖", "🦕"
        ))
        addAll(group(
            EmojiCategory.ANIMALS_AND_NATURE,
            "pez ballena delfin tiburon pulpo cangrejo mariposa animales granja selva fish whale dolphin shark octopus crab",
            "🐙", "🦑", "🦐", "🦞", "🦀", "🐡", "🐠", "🐟", "🐬", "🐳", "🐋", "🦈", "🐊", "🐅", "🐆", "🦓", "🦍", "🦧", "🦣", "🐘", "🦛", "🦏", "🐪", "🐫", "🦒", "🦘", "🦬", "🐃", "🐂", "🐄", "🐎", "🐖", "🐏", "🐑", "🦙", "🐐", "🦌", "🐕", "🐩", "🦮", "🐕‍🦺", "🐈", "🐈‍⬛", "🪶", "🐓", "🦃", "🦤", "🦚", "🦜", "🦢", "🦩", "🕊️", "🐇", "🦝", "🦨", "🦡", "🦫", "🦦", "🦥", "🐁", "🐀", "🐿️", "🦔", "🐾"
        ))
        addAll(group(
            EmojiCategory.ANIMALS_AND_NATURE,
            "arbol planta flor rosa girasol tulipan hoja cactus trebol naturaleza tree flower rose sunflower plant",
            "💐", "🌸", "💮", "🪷", "🏵️", "🌹", "🥀", "🌺", "🌻", "🌼", "🌷", "🌱", "🪴", "🌲", "🌳", "🌴", "🌵", "🌾", "🌿", "☘️", "🍀", "🍁", "🍂", "🍃", "🪹", "🪺", "🍄"
        ))
        addAll(group(
            EmojiCategory.ANIMALS_AND_NATURE,
            "mundo tierra luna sol estrella nube lluvia rayo nieve fuego arcoiris clima earth moon sun star rain snow fire",
            "🌍", "🌎", "🌏", "🌐", "🌑", "🌒", "🌓", "🌔", "🌕", "🌖", "🌗", "🌘", "🌙", "🌚", "🌛", "🌜", "☀️", "🌝", "🌞", "🪐", "⭐", "🌟", "🌠", "🌌", "☁️", "⛅", "⛈️", "🌤️", "🌥️", "🌦️", "🌧️", "🌨️", "🌩️", "🌪️", "🌫️", "🌬️", "🌀", "🌈", "🌂", "☂️", "☔", "⛱️", "⚡", "❄️", "☃️", "⛄", "☄️", "🔥", "💧", "🌊"
        ))
    }.distinctBy { it.emoji }

    private val foodAndDrinkItems: List<EmojiCatalogItem> = buildList {
        addAll(group(
            EmojiCategory.FOOD_AND_DRINK,
            "fruta manzana pera naranja limon platano sandia uvas fresa mango pina fruit apple banana mango",
            "🍇", "🍈", "🍉", "🍊", "🍋", "🍌", "🍍", "🥭", "🍎", "🍏", "🍐", "🍑", "🍒", "🍓", "🫐", "🥝", "🍅", "🫒", "🥥"
        ))
        addAll(group(
            EmojiCategory.FOOD_AND_DRINK,
            "verdura aguacate papa zanahoria maiz chile elote cebolla ajo ensalada vegetable avocado corn chili salad",
            "🥑", "🍆", "🥔", "🥕", "🌽", "🌶️", "🫑", "🥒", "🥬", "🥦", "🧄", "🧅", "🥜", "🫘", "🌰", "🥗"
        ))
        addAll(group(
            EmojiCategory.FOOD_AND_DRINK,
            "pan queso carne pollo tocino huevo desayuno bread cheese meat chicken egg breakfast",
            "🍞", "🥐", "🥖", "🫓", "🥨", "🥯", "🥞", "🧇", "🧀", "🍖", "🍗", "🥩", "🥓", "🥚", "🍳", "🧈", "🧂", "🥫"
        ))
        addAll(group(
            EmojiCategory.FOOD_AND_DRINK,
            "pizza hamburguesa papas taco burrito tamal hotdog sandwich sopa comida rapida fast food",
            "🍔", "🍟", "🍕", "🌭", "🥪", "🌮", "🌯", "🫔", "🥙", "🧆", "🥘", "🍲", "🫕", "🥣", "🍿"
        ))
        addAll(group(
            EmojiCategory.FOOD_AND_DRINK,
            "comida arroz sushi pasta ramen sopa postre pastel helado chocolate galleta donut dulce food sushi cake icecream",
            "🍱", "🍘", "🍙", "🍚", "🍛", "🍜", "🍝", "🍠", "🍢", "🍣", "🍤", "🍥", "🥮", "🍡", "🥟", "🥠", "🥡", "🦀", "🍦", "🍧", "🍨", "🍩", "🍪", "🎂", "🍰", "🧁", "🥧", "🍫", "🍬", "🍭", "🍮", "🍯"
        ))
        addAll(group(
            EmojiCategory.FOOD_AND_DRINK,
            "bebida leche cafe te cerveza vino copa jugo agua refresco cubiertos drink coffee tea beer wine water",
            "🍼", "🥛", "☕", "🫖", "🍵", "🍶", "🍾", "🍷", "🍸", "🍹", "🍺", "🍻", "🥂", "🥃", "🫗", "🥤", "🧋", "🧃", "🧉", "🧊", "🥢", "🍽️", "🍴", "🥄", "🔪", "🫙"
        ))
    }.distinctBy { it.emoji }

    private val activitiesItems: List<EmojiCatalogItem> = buildList {
        addAll(group(
            EmojiCategory.ACTIVITIES,
            "fiesta celebracion globo confeti regalo navidad cumpleanos party balloon gift confetti birthday",
            "🎃", "🎄", "🎆", "🎇", "🧨", "✨", "🎈", "🎉", "🎊", "🎋", "🎍", "🎎", "🎏", "🎐", "🎑", "🧧", "🎀", "🎁", "🎗️", "🎟️", "🎫"
        ))
        addAll(group(
            EmojiCategory.ACTIVITIES,
            "deporte futbol baloncesto beisbol tenis voleibol trofeo medalla premio sport soccer basketball medal trophy",
            "🎖️", "🏆", "🏅", "🥇", "🥈", "🥉", "⚽", "⚾", "🥎", "🏀", "🏐", "🏈", "🏉", "🎾", "🥏", "🎳", "🏏", "🏑", "🏒", "🥍", "🏓", "🏸", "🥊", "🥋", "🥅", "⛳", "⛸️", "🎣", "🤿", "🎽", "🎿", "🛷", "🥌"
        ))
        addAll(group(
            EmojiCategory.ACTIVITIES,
            "juego videojuego ajedrez dado arte pintura musica guitarra piano microfono teatro cine game music guitar art",
            "🎯", "🪀", "🪁", "🎱", "🔮", "🪄", "🎮", "🕹️", "🎰", "🎲", "🧩", "🧸", "🪅", "🪩", "🪆", "♠️", "♥️", "♦️", "♣️", "♟️", "🃏", "🀄", "🎴", "🎭", "🖼️", "🎨", "🧵", "🪡", "🧶", "🪢"
        ))
        addAll(group(
            EmojiCategory.ACTIVITIES,
            "musica cancion instrumento bateria trompeta violin karaoke audifonos music song drum trumpet",
            "🎼", "🎵", "🎶", "🎙️", "🎚️", "🎛️", "🎤", "🎧", "📻", "🎷", "🪗", "🎸", "🎹", "🎺", "🎻", "🪕", "🥁", "🪘"
        ))
    }.distinctBy { it.emoji }

    private val travelAndPlacesItems: List<EmojiCatalogItem> = buildList {
        addAll(group(
            EmojiCategory.TRAVEL_AND_PLACES,
            "mapa brujula montana playa isla desierto ciudad casa hogar edificio iglesia escuela map mountain beach house home building",
            "🗺️", "🧭", "🏔️", "⛰️", "🌋", "🗻", "🏕️", "🏖️", "🏜️", "🏝️", "🏞️", "🏟️", "🏛️", "🏗️", "🧱", "🪨", "🪵", "🛖", "🏘️", "🏚️", "🏠", "🏡", "🏢", "🏣", "🏤", "🏥", "🏦", "🏨", "🏩", "🏪", "🏫", "🏬", "🏭", "🏯", "🏰", "💒", "🗼", "🗽", "⛪", "🕌", "🛕", "🕍", "⛩️", "🕋"
        ))
        addAll(group(
            EmojiCategory.TRAVEL_AND_PLACES,
            "carro coche auto autobus tren metro taxi camion bici moto avion barco cohete car bus train bike plane ship rocket",
            "⛲", "⛺", "🌁", "🌃", "🏙️", "🌄", "🌅", "🌆", "🌇", "🌉", "♨️", "🎠", "🛝", "🎡", "🎢", "💈", "🎪", "🚂", "🚃", "🚄", "🚅", "🚆", "🚇", "🚈", "🚉", "🚊", "🚝", "🚞", "🚋", "🚌", "🚍", "🚎", "🚐", "🚑", "🚒", "🚓", "🚔", "🚕", "🚖", "🚗", "🚘", "🚙", "🛻", "🚚", "🚛", "🚜", "🏎️", "🏍️", "🛵", "🦽", "🦼", "🛺", "🚲", "🛴", "🛹", "🛼", "🚏", "🛣️", "🛤️", "🛢️", "⛽", "🛞", "🚨", "🚥", "🚦", "🛑", "🚧", "⚓", "🛟", "⛵", "🛶", "🚤", "🛳️", "⛴️", "🛥️", "🚢", "✈️", "🛩️", "🛫", "🛬", "🪂", "💺", "🚁", "🚟", "🚠", "🚡", "🛰️", "🚀", "🛸"
        ))
        addAll(group(
            EmojiCategory.TRAVEL_AND_PLACES,
            "reloj tiempo campana maleta viaje equipaje clock watch luggage bell",
            "🛎️", "🧳", "⌛", "⏳", "⌚", "⏰", "⏱️", "⏲️", "🕰️"
        ))
    }.distinctBy { it.emoji }

    private val objectsItems: List<EmojiCatalogItem> = buildList {
        addAll(group(
            EmojiCategory.OBJECTS,
            "ropa camisa pantalon vestido zapato bolsa sombrero lentes corona joya anillo clothing shirt dress shoes bag hat glasses crown ring",
            "👓", "🕶️", "🥽", "🥼", "🦺", "👔", "👕", "👖", "🧣", "🧤", "🧥", "🧦", "👗", "👘", "🥻", "🩱", "🩲", "🩳", "👙", "👚", "👛", "👜", "👝", "🛍️", "🎒", "🩴", "👞", "👟", "🥾", "🥿", "👠", "👡", "🩰", "👢", "👑", "👒", "🎩", "🎓", "🧢", "🪖", "⛑️", "📿", "💄", "💍", "💎"
        ))
        addAll(group(
            EmojiCategory.OBJECTS,
            "telefono celular computadora laptop camara foto video tele luz foco bateria phone computer camera tv light battery",
            "🔇", "🔈", "🔉", "🔊", "📢", "📣", "📯", "🔔", "🔕", "📱", "📲", "☎️", "📞", "📟", "📠", "🔋", "🪫", "🔌", "💻", "🖥️", "🖨️", "⌨️", "🖱️", "🖲️", "💽", "💾", "💿", "📀", "🧮", "🎥", "🎞️", "📽️", "🎬", "📺", "📷", "📸", "📹", "📼", "🔍", "🔎", "🕯️", "💡", "🔦", "🏮", "🪔"
        ))
        addAll(group(
            EmojiCategory.OBJECTS,
            "libro cuaderno lapiz pluma carta correo dinero billete moneda tarjeta llave candado herramienta book pen mail money key lock",
            "📔", "📕", "📖", "📗", "📘", "📙", "📚", "📓", "📒", "📃", "📜", "📄", "📰", "🗞️", "📑", "🔖", "🏷️", "💰", "🪙", "💴", "💵", "💶", "💷", "💸", "💳", "🧾", "💹", "✉️", "📧", "📨", "📩", "📤", "📥", "📦", "📫", "📪", "📬", "📭", "📮", "🗳️", "✏️", "✒️", "🖋️", "🖊️", "🖌️", "🖍️", "📝", "💼", "📁", "📂", "🗂️", "📅", "📆", "🗒️", "🗓️", "📇", "📈", "📉", "📊", "📋", "📌", "📍", "📎", "🖇️", "📏", "📐", "✂️", "🗃️", "🗄️", "🗑️"
        ))
        addAll(group(
            EmojiCategory.OBJECTS,
            "llave candado martillo medicina pastilla jeringa cama sillon regalo compras carrito key tool medicine bed cart",
            "🔒", "🔓", "🔏", "🔐", "🔑", "🗝️", "🔨", "🪓", "⛏️", "⚒️", "🛠️", "🗡️", "⚔️", "🔫", "🪃", "🏹", "🛡️", "🪚", "🔧", "🪛", "🔩", "⚙️", "🗜️", "⚖️", "🦯", "🔗", "⛓️", "🪝", "🧰", "🧲", "🪜", "⚗️", "🧪", "🧫", "🧬", "🔬", "🔭", "📡", "💉", "🩸", "💊", "🩹", "🩻", "🩺", "🚪", "🛗", "🪞", "🪟", "🛏️", "🛋️", "🪑", "🚽", "🪠", "🚿", "🛁", "🪤", "🪒", "🧴", "🧷", "🧹", "🧺", "🧻", "🪣", "🧼", "🫧", "🪥", "🧽", "🧯", "🛒"
        ))
    }.distinctBy { it.emoji }

    private val symbolsItems: List<EmojiCatalogItem> = buildList {
        addAll(group(
            EmojiCategory.SYMBOLS,
            "alerta peligro prohibido check correcto palomita cruz ok pregunta exclamacion warning check cross ok question",
            "🏧", "🚮", "🚰", "♿", "🚹", "🚺", "🚻", "🚼", "🚾", "🛂", "🛃", "🛄", "🛅", "⚠️", "🚸", "⛔", "🚫", "🚳", "🚭", "🚯", "🚱", "🚷", "📵", "🔞", "☢️", "☣️"
        ))
        addAll(group(
            EmojiCategory.SYMBOLS,
            "flecha arriba abajo derecha izquierda volver repetir infinito flechas arrow up down right left",
            "⬆️", "↗️", "➡️", "↘️", "⬇️", "↙️", "⬅️", "↖️", "↕️", "↔️", "↩️", "↪️", "⤴️", "⤵️", "🔃", "🔄", "🔙", "🔚", "🔛", "🔜", "🔝"
        ))
        addAll(group(
            EmojiCategory.SYMBOLS,
            "religion paz estrella zodiaco play pausa numero boton circulo cuadrado check ok star zodiac play number check",
            "🛐", "⚛️", "🕉️", "✡️", "☸️", "☯️", "✝️", "☦️", "☪️", "☮️", "🕎", "🔯", "♈", "♉", "♊", "♋", "♌", "♍", "♎", "♏", "♐", "♑", "♒", "♓", "⛎", "🔀", "🔁", "🔂", "▶️", "⏩", "⏭️", "⏯️", "◀️", "⏪", "⏮️", "🔼", "⏫", "🔽", "⏬", "⏸️", "⏹️", "⏺️", "⏏️", "🎦", "🔅", "🔆", "📶", "📳", "📴"
        ))
        addAll(group(
            EmojiCategory.SYMBOLS,
            "cien 100 dinero signo simbolo check palomita cruz circulo color corazon check mark cross circle square",
            "♀️", "♂️", "⚧️", "✖️", "➕", "➖", "➗", "🟰", "♾️", "‼️", "⁉️", "❓", "❔", "❕", "❗", "〰️", "💱", "💲", "⚕️", "♻️", "⚜️", "🔱", "📛", "🔰", "⭕", "✅", "☑️", "✔️", "❌", "❎", "➰", "➿", "〽️", "✳️", "✴️", "❇️", "©️", "®️", "™️", "#️⃣", "*️⃣", "0️⃣", "1️⃣", "2️⃣", "3️⃣", "4️⃣", "5️⃣", "6️⃣", "7️⃣", "8️⃣", "9️⃣", "🔟", "💯", "🔠", "🔡", "🔢", "🔣", "🔤", "🅰️", "🆎", "🅱️", "🆑", "🆒", "🆓", "ℹ️", "🆔", "Ⓜ️", "🆕", "🆖", "🅾️", "🆗", "🅿️", "🆘", "🆙", "🆚", "🔴", "🟠", "🟡", "🟢", "🔵", "🟣", "🟤", "⚫", "⚪", "🟥", "🟧", "🟨", "🟩", "🟦", "🟪", "🟫", "⬛", "⬜", "◼️", "◻️", "◾", "◽", "▪️", "▫️", "🔶", "🔷", "🔸", "🔹", "🔺", "🔻", "💠", "🔘", "🔳", "🔲"
        ))
        addAll(group(
            EmojiCategory.SYMBOLS,
            "reloj hora minuto relojes clock time",
            "🕛", "🕧", "🕐", "🕜", "🕑", "🕝", "🕒", "🕞", "🕓", "🕟", "🕔", "🕠", "🕕", "🕡", "🕖", "🕢", "🕗", "🕣", "🕘", "🕤", "🕙", "🕥", "🕚", "🕦"
        ))
    }.distinctBy { it.emoji }

    private val flagsItems: List<EmojiCatalogItem> = buildList {
        addAll(group(EmojiCategory.FLAGS, "bandera arcoiris orgullo pirata meta cuadros flag rainbow pirate", "🏁", "🚩", "🎌", "🏴", "🏳️", "🏳️‍🌈", "🏳️‍⚧️", "🏴‍☠️"))
        val countryFlags = listOf(
            "🇲🇽" to "mexico mexicano bandera",
            "🇺🇸" to "estados unidos usa eeuu america",
            "🇪🇸" to "espana espanol spain",
            "🇨🇴" to "colombia colombiano",
            "🇦🇷" to "argentina argentino",
            "🇨🇱" to "chile chileno",
            "🇵🇪" to "peru peruano",
            "🇻🇪" to "venezuela venezolano",
            "🇪🇨" to "ecuador ecuatoriano",
            "🇬🇹" to "guatemala",
            "🇸🇻" to "el salvador",
            "🇭🇳" to "honduras",
            "🇳🇮" to "nicaragua",
            "🇨🇷" to "costa rica",
            "🇵🇦" to "panama",
            "🇨🇺" to "cuba",
            "🇩🇴" to "republica dominicana",
            "🇵🇷" to "puerto rico",
            "🇧🇴" to "bolivia",
            "🇵🇾" to "paraguay",
            "🇺🇾" to "uruguay",
            "🇧🇷" to "brasil brazil",
            "🇨🇦" to "canada",
            "🇬🇧" to "reino unido inglaterra uk",
            "🇫🇷" to "francia france",
            "🇮🇹" to "italia italy",
            "🇩🇪" to "alemania germany",
            "🇵🇹" to "portugal",
            "🇳🇱" to "paises bajos holanda",
            "🇧🇪" to "belgica",
            "🇨🇭" to "suiza",
            "🇦🇹" to "austria",
            "🇸🇪" to "suecia",
            "🇳🇴" to "noruega",
            "🇩🇰" to "dinamarca",
            "🇫🇮" to "finlandia",
            "🇮🇪" to "irlanda",
            "🇵🇱" to "polonia",
            "🇺🇦" to "ucrania",
            "🇷🇺" to "rusia",
            "🇬🇷" to "grecia",
            "🇹🇷" to "turquia",
            "🇯🇵" to "japon japan",
            "🇰🇷" to "corea del sur korea",
            "🇨🇳" to "china",
            "🇹🇼" to "taiwan",
            "🇮🇳" to "india",
            "🇵🇭" to "filipinas",
            "🇻🇳" to "vietnam",
            "🇹🇭" to "tailandia",
            "🇮🇩" to "indonesia",
            "🇦🇺" to "australia",
            "🇳🇿" to "nueva zelanda",
            "🇪🇬" to "egipto",
            "🇲🇦" to "marruecos",
            "🇿🇦" to "sudafrica",
            "🇳🇬" to "nigeria",
            "🇮🇱" to "israel",
            "🇸🇦" to "arabia saudita",
            "🇦🇪" to "emiratos arabes dubai"
        )
        countryFlags.forEach { (flag, nameTags) ->
            add(
                EmojiCatalogItem(
                    emoji = flag,
                    keywords = normalizeForSearch("bandera pais flag $nameTags"),
                    category = EmojiCategory.FLAGS
                )
            )
        }
    }.distinctBy { it.emoji }

    val sections: List<EmojiCategorySection> = listOf(
        EmojiCategorySection(EmojiCategory.SMILEYS_AND_PEOPLE, smileysAndPeopleItems),
        EmojiCategorySection(EmojiCategory.ANIMALS_AND_NATURE, animalsAndNatureItems),
        EmojiCategorySection(EmojiCategory.FOOD_AND_DRINK, foodAndDrinkItems),
        EmojiCategorySection(EmojiCategory.ACTIVITIES, activitiesItems),
        EmojiCategorySection(EmojiCategory.TRAVEL_AND_PLACES, travelAndPlacesItems),
        EmojiCategorySection(EmojiCategory.OBJECTS, objectsItems),
        EmojiCategorySection(EmojiCategory.SYMBOLS, symbolsItems),
        EmojiCategorySection(EmojiCategory.FLAGS, flagsItems)
    )

    val allItems: List<EmojiCatalogItem> = sections.flatMap { it.items }.distinctBy { it.emoji }

    val totalCount: Int = allItems.size

    fun search(query: String): List<EmojiCatalogItem> {
        val normalized = normalizeForSearch(query)
        if (normalized.isBlank()) return emptyList()
        val tokens = normalized.split(' ').filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()
        return allItems.filter { item ->
            tokens.all { token ->
                item.emoji.contains(token) || item.keywords.contains(token)
            }
        }
    }

    internal fun normalizeForSearch(raw: String): String {
        val decomposed = Normalizer.normalize(raw.lowercase(Locale.US), Normalizer.Form.NFD)
        val sb = StringBuilder(decomposed.length)
        for (ch in decomposed) {
            if (Character.getType(ch) != Character.NON_SPACING_MARK.toInt()) {
                sb.append(ch)
            }
        }
        return sb.toString().trim()
    }

    /**
     * Deletes the selected range or the single Unicode grapheme cluster immediately before the cursor,
     * ensuring multi-codepoint emojis (ZWJ families, flags, VS16 hearts, skin tones) are removed intact.
     */
    fun deleteGraphemeBeforeCursor(
        text: String,
        selectionStart: Int,
        selectionEnd: Int
    ): Pair<String, Int> {
        if (text.isEmpty()) return "" to 0
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(start, text.length)
        if (start != end) {
            return text.removeRange(start, end) to start
        }
        if (start == 0) return text to 0

        val iterator = BreakIterator.getCharacterInstance(Locale.US)
        iterator.setText(text)
        val prevBoundary = iterator.preceding(start)
        val deleteFrom = if (prevBoundary != BreakIterator.DONE && prevBoundary in 0 until start) {
            prevBoundary
        } else {
            val cp = Character.codePointBefore(text, start)
            (start - Character.charCount(cp)).coerceAtLeast(0)
        }
        return text.removeRange(deleteFrom, start) to deleteFrom
    }
}
