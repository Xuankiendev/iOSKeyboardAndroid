package com.ioskeyboard.android.model

enum class KeyboardMode {
    ALPHA,
    SYMBOLS_1,
    SYMBOLS_2
}

enum class ShiftState {
    OFF,
    SINGLE,
    CAPS_LOCK
}

enum class KeyType {
    CHAR,
    SHIFT,
    BACKSPACE,
    MODE_SYMBOLS,
    MODE_ALPHA,
    MODE_SYMBOLS_2,
    EMOJI_OR_GLOBE,
    SPACE,
    RETURN
}

data class KeySpec(
    val label: String,
    val output: String = label,
    val type: KeyType = KeyType.CHAR,
    val weight: Float = 1f,
    val accents: List<String> = emptyList()
)

object IosLayouts {

    val ACCENT_MAP: Map<String, List<String>> = mapOf(
        "a" to listOf("a", "á", "à", "ả", "ã", "ạ", "ă", "â", "ä", "å", "æ"),
        "e" to listOf("e", "é", "è", "ẻ", "ẽ", "ẹ", "ê", "ë", "ē"),
        "i" to listOf("i", "í", "ì", "ỉ", "ĩ", "ị", "î", "ï", "ī"),
        "o" to listOf("o", "ó", "ò", "ỏ", "õ", "ọ", "ô", "ơ", "ö", "ø", "œ"),
        "u" to listOf("u", "ú", "ù", "ủ", "ũ", "ụ", "ư", "û", "ü", "ū"),
        "y" to listOf("y", "ý", "ỳ", "ỷ", "ỹ", "ỵ", "ÿ"),
        "d" to listOf("d", "đ", "ð"),
        "c" to listOf("c", "ç", "ć", "č"),
        "n" to listOf("n", "ñ", "ń"),
        "s" to listOf("s", "ß", "ś", "š"),
        "z" to listOf("z", "ž", "ź", "ż"),
        "0" to listOf("0", "°"),
        "-" to listOf("-", "–", "—", "•"),
        "/" to listOf("/", "\\"),
        "$" to listOf("$", "₫", "€", "£", "¥", "₩", "¢"),
        "&" to listOf("&", "§"),
        "\"" to listOf("\"", "«", "»", "„", "“", "”"),
        "." to listOf(".", "…"),
        "?" to listOf("?", "¿"),
        "!" to listOf("!", "¡"),
        "'" to listOf("'", "‘", "’", "`"),
        "%" to listOf("%", "‰")
    )

    private fun charKey(ch: String, weight: Float = 1f): KeySpec {
        return KeySpec(
            label = ch,
            output = ch,
            type = KeyType.CHAR,
            weight = weight,
            accents = ACCENT_MAP[ch] ?: emptyList()
        )
    }

    fun alphaRows(returnLabel: String): List<List<KeySpec>> = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p").map { charKey(it) },
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l").map { charKey(it) },
        buildList {
            add(KeySpec(label = "", type = KeyType.SHIFT, weight = 1.42f))
            listOf("z", "x", "c", "v", "b", "n", "m").forEach { add(charKey(it)) }
            add(KeySpec(label = "", type = KeyType.BACKSPACE, weight = 1.42f))
        },
        listOf(
            KeySpec(label = "123", type = KeyType.MODE_SYMBOLS, weight = 1.32f),
            KeySpec(label = "", type = KeyType.EMOJI_OR_GLOBE, weight = 1.15f),
            KeySpec(label = "space", output = " ", type = KeyType.SPACE, weight = 4.9f),
            KeySpec(label = returnLabel, output = "\n", type = KeyType.RETURN, weight = 2.63f)
        )
    )

    fun symbols1Rows(returnLabel: String): List<List<KeySpec>> = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { charKey(it) },
        listOf("-", "/", ":", ";", "(", ")", "$", "&", "@", "\"").map { charKey(it) },
        buildList {
            add(KeySpec(label = "#+=", type = KeyType.MODE_SYMBOLS_2, weight = 1.42f))
            listOf(".", ",", "?", "!", "'").forEach { add(charKey(it, weight = 1.4f)) }
            add(KeySpec(label = "", type = KeyType.BACKSPACE, weight = 1.42f))
        },
        listOf(
            KeySpec(label = "ABC", type = KeyType.MODE_ALPHA, weight = 1.32f),
            KeySpec(label = "", type = KeyType.EMOJI_OR_GLOBE, weight = 1.15f),
            KeySpec(label = "space", output = " ", type = KeyType.SPACE, weight = 4.9f),
            KeySpec(label = returnLabel, output = "\n", type = KeyType.RETURN, weight = 2.63f)
        )
    )

    fun symbols2Rows(returnLabel: String): List<List<KeySpec>> = listOf(
        listOf("[", "]", "{", "}", "#", "%", "^", "*", "+", "=").map { charKey(it) },
        listOf("_", "\\", "|", "~", "<", ">", "€", "£", "¥", "•").map { charKey(it) },
        buildList {
            add(KeySpec(label = "123", type = KeyType.MODE_SYMBOLS, weight = 1.42f))
            listOf(".", ",", "?", "!", "'").forEach { add(charKey(it, weight = 1.4f)) }
            add(KeySpec(label = "", type = KeyType.BACKSPACE, weight = 1.42f))
        },
        listOf(
            KeySpec(label = "ABC", type = KeyType.MODE_ALPHA, weight = 1.32f),
            KeySpec(label = "", type = KeyType.EMOJI_OR_GLOBE, weight = 1.15f),
            KeySpec(label = "space", output = " ", type = KeyType.SPACE, weight = 4.9f),
            KeySpec(label = returnLabel, output = "\n", type = KeyType.RETURN, weight = 2.63f)
        )
    )
}
