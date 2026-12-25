package io.github.walterfr.jotmd.core

/** Emoji de um código `:nome:` (sem os dois-pontos), ou null. */
fun emojiForShortcode(name: String): String? = EMOJI[name]

/** Sugestões de códigos `:nome:` -> emoji que começam com (ou contêm) [prefix]. */
fun emojiSuggestions(prefix: String, limit: Int = 8): List<Pair<String, String>> {
    if (limit <= 0) return emptyList()
    val q = prefix.trim().lowercase()
    val starts = ArrayList<Pair<String, String>>()
    val contains = ArrayList<Pair<String, String>>()
    for ((k, v) in EMOJI) {
        if (q.isEmpty() || k.startsWith(q)) {
            starts += k to v
        } else if (k.contains(q)) {
            contains += k to v
        }
        if (starts.size >= limit) break
    }
    return if (starts.size >= limit) starts.take(limit) else (starts + contains).take(limit)
}

private val SHORTCODE = Regex(""":([a-z0-9_+-]+):""")

/**
 * Trechos `:nome:` conhecidos em [source]: faixa (inclui os `:`) → emoji.
 *
 * Fora de código/destino de link (via [Scan]). Antes do `:` de abertura só vale começo,
 * espaço ou pontuação que não seja `:` — assim `http://a:b:c` e `10:30:45` ficam de fora —,
 * com exceção do `:` que fecha o emoji anterior (`:a::b:` são dois).
 */
fun emojiShortcodeSpansIn(source: String): List<Pair<IntRange, String>> {
    val scan = Scan(source, frontMatterOf(source))
    val body = scan.body
    val out = ArrayList<Pair<IntRange, String>>()
    var from = 0
    var lastEnd = -2
    while (true) {
        val m = SHORTCODE.find(body, from) ?: break
        val start = m.range.first
        val prev = if (start == 0) null else body[start - 1]
        val emoji = emojiForShortcode(m.groupValues[1])
        val boundary = prev == null || start == lastEnd + 1 || (prev != ':' && !prev.isLetterOrDigit())
        if (emoji != null && boundary && !scan.skipped(start)) {
            out += m.range to emoji
            lastEnd = m.range.last
            from = m.range.last + 1
        } else {
            // O `:` de fechamento pode abrir o próximo código.
            from = start + 1
        }
    }
    return out
}

// Tabela escrita à mão com os códigos mais comuns no estilo GitHub.
private val EMOJI: Map<String, String> = mapOf(
    // Rostos
    "smile" to "😄", "smiley" to "😃", "grinning" to "😀", "grin" to "😁", "laughing" to "😆",
    "satisfied" to "😆", "sweat_smile" to "😅", "joy" to "😂", "rofl" to "🤣", "relaxed" to "☺️",
    "blush" to "😊", "innocent" to "😇", "slightly_smiling_face" to "🙂", "upside_down_face" to "🙃",
    "wink" to "😉", "relieved" to "😌", "heart_eyes" to "😍", "smiling_face_with_three_hearts" to "🥰",
    "kissing_heart" to "😘", "kissing" to "😗", "yum" to "😋", "stuck_out_tongue" to "😛",
    "stuck_out_tongue_winking_eye" to "😜", "stuck_out_tongue_closed_eyes" to "😝", "zany_face" to "🤪",
    "money_mouth_face" to "🤑", "hugs" to "🤗", "thinking" to "🤔", "shushing_face" to "🤫",
    "zipper_mouth_face" to "🤐", "raised_eyebrow" to "🤨", "neutral_face" to "😐",
    "expressionless" to "😑", "no_mouth" to "😶", "smirk" to "😏", "unamused" to "😒",
    "roll_eyes" to "🙄", "grimacing" to "😬", "lying_face" to "🤥", "pensive" to "😔",
    "sleepy" to "😪", "drooling_face" to "🤤", "sleeping" to "😴", "mask" to "😷",
    "face_with_thermometer" to "🤒", "nauseated_face" to "🤢", "vomiting_face" to "🤮",
    "sneezing_face" to "🤧", "hot_face" to "🥵", "cold_face" to "🥶", "dizzy_face" to "😵",
    "exploding_head" to "🤯", "cowboy_hat_face" to "🤠", "partying_face" to "🥳",
    "sunglasses" to "😎", "nerd_face" to "🤓", "monocle_face" to "🧐", "confused" to "😕",
    "worried" to "😟", "slightly_frowning_face" to "🙁", "frowning_face" to "☹️",
    "open_mouth" to "😮", "hushed" to "😯", "astonished" to "😲", "flushed" to "😳",
    "pleading_face" to "🥺", "fearful" to "😨", "cold_sweat" to "😰", "disappointed_relieved" to "😥",
    "cry" to "😢", "sob" to "😭", "scream" to "😱", "confounded" to "😖", "persevere" to "😣",
    "disappointed" to "😞", "sweat" to "😓", "weary" to "😩", "tired_face" to "😫",
    "yawning_face" to "🥱", "triumph" to "😤", "rage" to "😡", "angry" to "😠",
    "cursing_face" to "🤬", "smiling_imp" to "😈", "imp" to "👿", "skull" to "💀",
    "poop" to "💩", "hankey" to "💩", "clown_face" to "🤡", "ghost" to "👻", "alien" to "👽",
    "robot" to "🤖", "see_no_evil" to "🙈", "hear_no_evil" to "🙉", "speak_no_evil" to "🙊",
    // Gestos e pessoas
    "+1" to "👍", "thumbsup" to "👍", "-1" to "👎", "thumbsdown" to "👎", "ok_hand" to "👌",
    "wave" to "👋", "raised_hand" to "✋", "hand" to "✋", "v" to "✌️", "crossed_fingers" to "🤞",
    "love_you_gesture" to "🤟", "metal" to "🤘", "call_me_hand" to "🤙", "point_left" to "👈",
    "point_right" to "👉", "point_up" to "☝️", "point_up_2" to "👆", "point_down" to "👇",
    "fist" to "✊", "facepunch" to "👊", "punch" to "👊", "clap" to "👏", "raised_hands" to "🙌",
    "open_hands" to "👐", "handshake" to "🤝", "pray" to "🙏", "writing_hand" to "✍️",
    "muscle" to "💪", "eyes" to "👀", "eye" to "👁️", "brain" to "🧠", "tongue" to "👅",
    "lips" to "👄", "baby" to "👶", "boy" to "👦", "girl" to "👧", "man" to "👨", "woman" to "👩",
    "older_man" to "👴", "older_woman" to "👵", "bow" to "🙇", "facepalm" to "🤦", "shrug" to "🤷",
    "runner" to "🏃", "running" to "🏃", "dancer" to "💃", "family" to "👪",
    // Corações e símbolos
    "heart" to "❤️", "orange_heart" to "🧡", "yellow_heart" to "💛", "green_heart" to "💚",
    "blue_heart" to "💙", "purple_heart" to "💜", "black_heart" to "🖤", "white_heart" to "🤍",
    "broken_heart" to "💔", "two_hearts" to "💕", "sparkling_heart" to "💖", "heartpulse" to "💗",
    "heartbeat" to "💓", "revolving_hearts" to "💞", "cupid" to "💘", "gift_heart" to "💝",
    "100" to "💯", "anger" to "💢", "boom" to "💥", "collision" to "💥", "dizzy" to "💫",
    "sweat_drops" to "💦", "dash" to "💨", "speech_balloon" to "💬", "thought_balloon" to "💭",
    "zzz" to "💤", "fire" to "🔥", "sparkles" to "✨", "star" to "⭐", "star2" to "🌟",
    "zap" to "⚡", "tada" to "🎉", "confetti_ball" to "🎊", "white_check_mark" to "✅",
    "heavy_check_mark" to "✔️", "ballot_box_with_check" to "☑️", "x" to "❌",
    "negative_squared_cross_mark" to "❎", "heavy_multiplication_x" to "✖️", "warning" to "⚠️",
    "no_entry" to "⛔", "no_entry_sign" to "🚫", "stop_sign" to "🛑", "question" to "❓",
    "grey_question" to "❔", "exclamation" to "❗", "heavy_exclamation_mark" to "❗",
    "grey_exclamation" to "❕", "bangbang" to "‼️", "interrobang" to "⁉️", "heavy_plus_sign" to "➕",
    "heavy_minus_sign" to "➖", "heavy_division_sign" to "➗", "infinity" to "♾️",
    "recycle" to "♻️", "copyright" to "©️", "registered" to "®️", "tm" to "™️",
    "arrow_right" to "➡️", "arrow_left" to "⬅️", "arrow_up" to "⬆️", "arrow_down" to "⬇️",
    "arrows_counterclockwise" to "🔄", "repeat" to "🔁", "new" to "🆕", "free" to "🆓",
    "up" to "🆙", "cool" to "🆒", "ok" to "🆗", "sos" to "🆘", "red_circle" to "🔴",
    "orange_circle" to "🟠", "yellow_circle" to "🟡", "green_circle" to "🟢",
    "large_blue_circle" to "🔵", "blue_circle" to "🔵", "purple_circle" to "🟣",
    "black_circle" to "⚫", "white_circle" to "⚪", "small_red_triangle" to "🔺",
    "small_red_triangle_down" to "🔻", "large_orange_diamond" to "🔶", "large_blue_diamond" to "🔷",
    "checkered_flag" to "🏁", "triangular_flag_on_post" to "🚩", "white_flag" to "🏳️",
    "black_flag" to "🏴", "pushpin" to "📌", "round_pushpin" to "📍", "bell" to "🔔",
    "no_bell" to "🔕", "loudspeaker" to "📢", "mega" to "📣", "mute" to "🔇", "sound" to "🔉",
    // Natureza e animais
    "dog" to "🐶", "cat" to "🐱", "mouse" to "🐭", "hamster" to "🐹", "rabbit" to "🐰",
    "fox_face" to "🦊", "bear" to "🐻", "panda_face" to "🐼", "koala" to "🐨", "tiger" to "🐯",
    "lion" to "🦁", "cow" to "🐮", "pig" to "🐷", "frog" to "🐸", "monkey_face" to "🐵",
    "monkey" to "🐒", "chicken" to "🐔", "penguin" to "🐧", "bird" to "🐦", "baby_chick" to "🐤",
    "owl" to "🦉", "eagle" to "🦅", "duck" to "🦆", "wolf" to "🐺", "horse" to "🐴",
    "unicorn" to "🦄", "bee" to "🐝", "honeybee" to "🐝", "bug" to "🐛", "butterfly" to "🦋",
    "snail" to "🐌", "beetle" to "🐞", "lady_beetle" to "🐞", "ant" to "🐜", "spider" to "🕷️",
    "turtle" to "🐢", "snake" to "🐍", "dragon" to "🐉", "t-rex" to "🦖", "octopus" to "🐙",
    "crab" to "🦀", "fish" to "🐟", "tropical_fish" to "🐠", "dolphin" to "🐬", "whale" to "🐳",
    "shark" to "🦈", "elephant" to "🐘", "giraffe" to "🦒", "camel" to "🐫", "sloth" to "🦥",
    "feet" to "🐾", "paw_prints" to "🐾", "cactus" to "🌵", "christmas_tree" to "🎄",
    "evergreen_tree" to "🌲", "deciduous_tree" to "🌳", "palm_tree" to "🌴", "seedling" to "🌱",
    "herb" to "🌿", "four_leaf_clover" to "🍀", "fallen_leaf" to "🍂", "leaves" to "🍃",
    "mushroom" to "🍄", "rose" to "🌹", "tulip" to "🌷", "sunflower" to "🌻", "cherry_blossom" to "🌸",
    "bouquet" to "💐", "sunny" to "☀️", "partly_sunny" to "⛅", "cloud" to "☁️",
    "cloud_with_rain" to "🌧️", "umbrella" to "☔", "snowflake" to "❄️", "snowman" to "⛄",
    "rainbow" to "🌈", "ocean" to "🌊", "droplet" to "💧", "earth_americas" to "🌎",
    "earth_africa" to "🌍", "earth_asia" to "🌏", "globe_with_meridians" to "🌐",
    "full_moon" to "🌕", "new_moon" to "🌑", "crescent_moon" to "🌙", "sun_with_face" to "🌞",
    "volcano" to "🌋",
    // Comida e bebida
    "apple" to "🍎", "green_apple" to "🍏", "pear" to "🍐", "tangerine" to "🍊", "lemon" to "🍋",
    "banana" to "🍌", "watermelon" to "🍉", "grapes" to "🍇", "strawberry" to "🍓",
    "cherries" to "🍒", "peach" to "🍑", "mango" to "🥭", "pineapple" to "🍍", "coconut" to "🥥",
    "kiwi_fruit" to "🥝", "avocado" to "🥑", "tomato" to "🍅", "eggplant" to "🍆",
    "carrot" to "🥕", "corn" to "🌽", "hot_pepper" to "🌶️", "broccoli" to "🥦",
    "potato" to "🥔", "bread" to "🍞", "croissant" to "🥐", "cheese" to "🧀", "egg" to "🥚",
    "bacon" to "🥓", "hamburger" to "🍔", "fries" to "🍟", "pizza" to "🍕", "hotdog" to "🌭",
    "sandwich" to "🥪", "taco" to "🌮", "burrito" to "🌯", "popcorn" to "🍿", "rice" to "🍚",
    "spaghetti" to "🍝", "sushi" to "🍣", "ramen" to "🍜", "ice_cream" to "🍨",
    "icecream" to "🍦", "doughnut" to "🍩", "cookie" to "🍪", "cake" to "🍰",
    "birthday" to "🎂", "chocolate_bar" to "🍫", "candy" to "🍬", "lollipop" to "🍭",
    "honey_pot" to "🍯", "coffee" to "☕", "tea" to "🍵", "milk_glass" to "🥛", "beer" to "🍺",
    "beers" to "🍻", "wine_glass" to "🍷", "cocktail" to "🍸", "tropical_drink" to "🍹",
    "champagne" to "🍾", "clinking_glasses" to "🥂", "cup_with_straw" to "🥤",
    // Atividades, viagem e lugares
    "soccer" to "⚽", "basketball" to "🏀", "football" to "🏈", "baseball" to "⚾",
    "tennis" to "🎾", "volleyball" to "🏐", "trophy" to "🏆", "medal_sports" to "🏅",
    "1st_place_medal" to "🥇", "2nd_place_medal" to "🥈", "3rd_place_medal" to "🥉",
    "dart" to "🎯", "video_game" to "🎮", "game_die" to "🎲", "jigsaw" to "🧩",
    "chess_pawn" to "♟️", "art" to "🎨", "performing_arts" to "🎭", "musical_note" to "🎵",
    "notes" to "🎶", "microphone" to "🎤", "headphones" to "🎧", "guitar" to "🎸",
    "musical_keyboard" to "🎹", "movie_camera" to "🎥", "clapper" to "🎬", "tickets" to "🎟️",
    "gift" to "🎁", "balloon" to "🎈", "ribbon" to "🎀", "crown" to "👑", "gem" to "💎",
    "ring" to "💍", "car" to "🚗", "red_car" to "🚗", "taxi" to "🚕", "bus" to "🚌",
    "truck" to "🚚", "bike" to "🚲", "train" to "🚆", "airplane" to "✈️", "rocket" to "🚀",
    "ship" to "🚢", "boat" to "⛵", "anchor" to "⚓", "construction" to "🚧", "fuelpump" to "⛽",
    "house" to "🏠", "house_with_garden" to "🏡", "office" to "🏢", "hospital" to "🏥",
    "school" to "🏫", "church" to "⛪", "tent" to "⛺", "mountain" to "⛰️", "beach_umbrella" to "🏖️",
    "world_map" to "🗺️", "statue_of_liberty" to "🗽", "moyai" to "🗿",
    // Objetos
    "watch" to "⌚", "iphone" to "📱", "computer" to "💻", "keyboard" to "⌨️",
    "desktop_computer" to "🖥️", "printer" to "🖨️", "computer_mouse" to "🖱️", "cd" to "💿",
    "floppy_disk" to "💾", "camera" to "📷", "camera_flash" to "📸", "tv" to "📺",
    "radio" to "📻", "telephone" to "☎️", "phone" to "☎️", "battery" to "🔋",
    "electric_plug" to "🔌", "bulb" to "💡", "flashlight" to "🔦", "candle" to "🕯️",
    "moneybag" to "💰", "dollar" to "💵", "euro" to "💶", "credit_card" to "💳", "chart" to "💹",
    "chart_with_upwards_trend" to "📈", "chart_with_downwards_trend" to "📉", "bar_chart" to "📊",
    "email" to "📧", "envelope" to "✉️", "inbox_tray" to "📥", "outbox_tray" to "📤",
    "package" to "📦", "mailbox" to "📫", "pencil2" to "✏️", "black_nib" to "✒️",
    "pen" to "🖊️", "paintbrush" to "🖌️", "crayon" to "🖍️", "memo" to "📝", "pencil" to "📝",
    "briefcase" to "💼", "file_folder" to "📁", "open_file_folder" to "📂", "page_facing_up" to "📄",
    "page_with_curl" to "📃", "bookmark_tabs" to "📑", "date" to "📅", "calendar" to "📆",
    "spiral_calendar" to "🗓️", "card_index" to "📇", "clipboard" to "📋", "paperclip" to "📎",
    "paperclips" to "🖇️", "straight_ruler" to "📏", "triangular_ruler" to "📐",
    "scissors" to "✂️", "wastebasket" to "🗑️", "lock" to "🔒", "unlock" to "🔓",
    "lock_with_ink_pen" to "🔏", "closed_lock_with_key" to "🔐", "key" to "🔑", "old_key" to "🗝️",
    "hammer" to "🔨", "wrench" to "🔧", "nut_and_bolt" to "🔩", "gear" to "⚙️",
    "hammer_and_wrench" to "🛠️", "toolbox" to "🧰", "magnet" to "🧲", "link" to "🔗",
    "chains" to "⛓️", "mag" to "🔍", "mag_right" to "🔎", "microscope" to "🔬",
    "telescope" to "🔭", "satellite" to "📡", "syringe" to "💉", "pill" to "💊", "dna" to "🧬",
    "test_tube" to "🧪", "book" to "📖", "open_book" to "📖", "books" to "📚",
    "closed_book" to "📕", "green_book" to "📗", "blue_book" to "📘", "orange_book" to "📙",
    "notebook" to "📓", "ledger" to "📒", "newspaper" to "📰", "bookmark" to "🔖",
    "label" to "🏷️", "hourglass" to "⌛", "hourglass_flowing_sand" to "⏳", "alarm_clock" to "⏰",
    "stopwatch" to "⏱️", "timer_clock" to "⏲️", "clock" to "🕐", "door" to "🚪", "bed" to "🛏️",
    "couch_and_lamp" to "🛋️", "toilet" to "🚽", "shower" to "🚿", "shopping_cart" to "🛒",
    "money_with_wings" to "💸", "bomb" to "💣", "shield" to "🛡️", "crystal_ball" to "🔮",
    "pushpin_round" to "📍", "thread" to "🧵", "sponge" to "🧽", "broom" to "🧹",
    "eyeglasses" to "👓", "dark_sunglasses" to "🕶️", "necktie" to "👔", "shirt" to "👕",
    "tshirt" to "👕", "jeans" to "👖", "dress" to "👗", "tophat" to "🎩", "mortar_board" to "🎓",
    "school_satchel" to "🎒", "umbrella_closed" to "🌂",
    // Bandeiras
    "brazil" to "🇧🇷", "portugal" to "🇵🇹", "us" to "🇺🇸", "uk" to "🇬🇧", "gb" to "🇬🇧",
    "fr" to "🇫🇷", "de" to "🇩🇪", "es" to "🇪🇸", "it" to "🇮🇹", "jp" to "🇯🇵", "cn" to "🇨🇳",
    "kr" to "🇰🇷", "ru" to "🇷🇺", "argentina" to "🇦🇷", "mexico" to "🇲🇽", "canada" to "🇨🇦",
    "india" to "🇮🇳", "eu" to "🇪🇺", "rainbow_flag" to "🏳️‍🌈",
)
