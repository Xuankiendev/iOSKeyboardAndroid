package com.ioskeyboard.android.engine

/**
 * Lightweight, accurate Vietnamese Telex processor.
 * Supports:
 * - dd -> đ
 * - aa -> â, aw -> ă, ee -> ê, oo -> ô, ow -> ơ, uw -> ư
 * - Tone marks: s (sắc), f (huyền), r (hỏi), x (ngã), j (nặng), z (clear tone)
 * - Smart tone placement on main vowel (e.g., hòa, tuyết, người)
 */
object TelexEngine {

    private enum class Tone(val index: Int) {
        NONE(0), ACUTE(1), GRAVE(2), HOOK(3), TILDE(4), DOT(5)
    }

    private val VOWEL_TABLE: Map<Char, CharArray> = mapOf(
        'a' to charArrayOf('a', 'á', 'à', 'ả', 'ã', 'ạ'),
        'ă' to charArrayOf('ă', 'ắ', 'ằ', 'ẳ', 'ẵ', 'ặ'),
        'â' to charArrayOf('â', 'ấ', 'ầ', 'ẩ', 'ẫ', 'ậ'),
        'e' to charArrayOf('e', 'é', 'è', 'ẻ', 'ẽ', 'ẹ'),
        'ê' to charArrayOf('ê', 'ế', 'ề', 'ể', 'ễ', 'ệ'),
        'i' to charArrayOf('i', 'í', 'ì', 'ỉ', 'ĩ', 'ị'),
        'o' to charArrayOf('o', 'ó', 'ò', 'ỏ', 'õ', 'ọ'),
        'ô' to charArrayOf('ô', 'ố', 'ồ', 'ổ', 'ỗ', 'ộ'),
        'ơ' to charArrayOf('ơ', 'ớ', 'ờ', 'ở', 'ỡ', 'ợ'),
        'u' to charArrayOf('u', 'ú', 'ù', 'ủ', 'ũ', 'ụ'),
        'ư' to charArrayOf('ư', 'ứ', 'ừ', 'ử', 'ữ', 'ự'),
        'y' to charArrayOf('y', 'ý', 'ỳ', 'ỷ', 'ỹ', 'ỵ')
    )

    private val CHAR_TO_BASE_TONE: Map<Char, Pair<Char, Tone>> = buildMap {
        for ((base, arr) in VOWEL_TABLE) {
            arr.forEachIndexed { idx, ch ->
                val tone = Tone.entries[idx]
                put(ch, base to tone)
                put(ch.uppercaseChar(), base.uppercaseChar() to tone)
            }
        }
    }

    data class TransformResult(
        val deleteCount: Int,
        val replacement: String
    )

    fun processChar(currentWord: String, inputChar: Char): TransformResult? {
        if (currentWord.isEmpty()) return null
        val lower = inputChar.lowercaseChar()
        val lastChar = currentWord.last()
        val lastLower = lastChar.lowercaseChar()

        // 1. dd -> đ
        if (lower == 'd' && lastLower == 'd') {
            val replacement = if (lastChar.isUpperCase()) "Đ" else "đ"
            return TransformResult(deleteCount = 1, replacement = replacement)
        }

        // 2. Vowel doubling: aa -> â, ee -> ê, oo -> ô
        if (lower in listOf('a', 'e', 'o')) {
            val (base, tone) = stripTone(lastChar)
            if (base.lowercaseChar() == lower) {
                val circumflex = when (lower) {
                    'a' -> 'â'
                    'e' -> 'ê'
                    'o' -> 'ô'
                    else -> base
                }
                val cased = if (lastChar.isUpperCase()) circumflex.uppercaseChar() else circumflex
                val toned = applyTone(cased, tone)
                return TransformResult(deleteCount = 1, replacement = toned.toString())
            }
        }

        // 3. 'w' modifier: aw -> ă, ow -> ơ, uw -> ư (or uow -> ươ)
        if (lower == 'w') {
            // Check previous 2 chars for "uo" -> "ươ"
            if (currentWord.length >= 2) {
                val c1 = currentWord[currentWord.length - 2]
                val c2 = currentWord[currentWord.length - 1]
                val (b1, t1) = stripTone(c1)
                val (b2, t2) = stripTone(c2)
                if (b1.lowercaseChar() == 'u' && b2.lowercaseChar() == 'o') {
                    val uHorn = applyTone(if (c1.isUpperCase()) 'Ư' else 'ư', t1)
                    val oHorn = applyTone(if (c2.isUpperCase()) 'Ơ' else 'ơ', t2)
                    return TransformResult(deleteCount = 2, replacement = "$uHorn$oHorn")
                }
            }
            val (base, tone) = stripTone(lastChar)
            val modified = when (base.lowercaseChar()) {
                'a' -> 'ă'
                'o' -> 'ơ'
                'u' -> 'ư'
                else -> null
            }
            if (modified != null) {
                val cased = if (lastChar.isUpperCase()) modified.uppercaseChar() else modified
                return TransformResult(deleteCount = 1, replacement = applyTone(cased, tone).toString())
            }
        }

        // 4. Tone marks: s, f, r, x, j, z
        val targetTone = when (lower) {
            's' -> Tone.ACUTE
            'f' -> Tone.GRAVE
            'r' -> Tone.HOOK
            'x' -> Tone.TILDE
            'j' -> Tone.DOT
            'z' -> Tone.NONE
            else -> null
        } ?: return null

        return applyToneToWord(currentWord, targetTone)
    }

    private fun applyToneToWord(word: String, newTone: Tone): TransformResult? {
        // Find all vowel indices in the word
        val vowelIndices = mutableListOf<Int>()
        for (i in word.indices) {
            if (isVowel(word[i])) {
                vowelIndices.add(i)
            }
        }
        if (vowelIndices.isEmpty()) return null

        // Check if word already has a tone on any vowel
        var existingToneIndex = -1
        var existingTone = Tone.NONE
        for (idx in vowelIndices) {
            val (_, tone) = stripTone(word[idx])
            if (tone != Tone.NONE) {
                existingToneIndex = idx
                existingTone = tone
                break
            }
        }

        // If pressing 'z' and there's no tone, do nothing
        if (newTone == Tone.NONE && existingTone == Tone.NONE) return null

        // Determine target vowel index for the tone
        val targetIdx = chooseToneVowelIndex(word, vowelIndices)

        val sb = StringBuilder(word)
        // Clear existing tone if any
        if (existingToneIndex != -1) {
            val (base, _) = stripTone(sb[existingToneIndex])
            sb.setCharAt(existingToneIndex, base)
        }
        // Apply new tone (if different from existing, or if replacing)
        if (newTone != Tone.NONE) {
            val (base, _) = stripTone(sb[targetIdx])
            sb.setCharAt(targetIdx, applyTone(base, newTone))
        }

        val updated = sb.toString()
        if (updated == word) return null
        return TransformResult(deleteCount = word.length, replacement = updated)
    }

    private fun chooseToneVowelIndex(word: String, vowelIndices: List<Int>): Int {
        if (vowelIndices.size == 1) return vowelIndices[0]

        // Ignore 'u' in "qu" and 'i' in "gi" when followed by another vowel
        val filtered = vowelIndices.toMutableList()
        if (filtered.size >= 2) {
            val first = filtered[0]
            if (first > 0) {
                val prev = word[first - 1].lowercaseChar()
                val curr = stripTone(word[first]).first.lowercaseChar()
                if ((prev == 'q' && curr == 'u') || (prev == 'g' && curr == 'i')) {
                    filtered.removeAt(0)
                }
            }
        }
        if (filtered.size == 1) return filtered[0]

        // Prefer vowel with circumflex/horn/breve (â, ă, ê, ô, ơ, ư)
        for (idx in filtered) {
            val base = stripTone(word[idx]).first.lowercaseChar()
            if (base in charArrayOf('â', 'ă', 'ê', 'ô', 'ơ', 'ư')) {
                return idx
            }
        }

        // If 2 vowels and ends with a consonant, put tone on second vowel; otherwise first
        val lastVowelIdx = filtered.last()
        val endsWithConsonant = lastVowelIdx < word.length - 1
        return if (filtered.size == 2 && !endsWithConsonant) {
            filtered[0]
        } else if (filtered.size >= 2) {
            filtered[1]
        } else {
            filtered[0]
        }
    }

    private fun isVowel(ch: Char): Boolean = CHAR_TO_BASE_TONE.containsKey(ch)

    private fun stripTone(ch: Char): Pair<Char, Tone> =
        CHAR_TO_BASE_TONE[ch] ?: (ch to Tone.NONE)

    private fun applyTone(baseChar: Char, tone: Tone): Char {
        val isUpper = baseChar.isUpperCase()
        val arr = VOWEL_TABLE[baseChar.lowercaseChar()] ?: return baseChar
        val result = arr[tone.index]
        return if (isUpper) result.uppercaseChar() else result
    }
}
