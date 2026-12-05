package com.ioskeyboard.android.engine

/**
 * Fast offline QuickType word suggestion engine for English & Vietnamese.
 * Returns up to 3 suggestions for the iOS 3-column suggestion strip.
 */
object SuggestionEngine {

    private val COMMON_EN = listOf(
        "the", "to", "and", "a", "in", "is", "it", "you", "that", "he",
        "was", "for", "on", "are", "with", "as", "I", "his", "they", "be",
        "at", "one", "have", "this", "from", "or", "had", "by", "not", "word",
        "but", "what", "some", "we", "can", "out", "other", "were", "all", "there",
        "when", "up", "use", "your", "how", "said", "an", "each", "she", "which",
        "do", "their", "time", "if", "will", "way", "about", "many", "then", "them",
        "would", "like", "so", "these", "her", "long", "make", "thing", "see", "him",
        "two", "has", "look", "more", "day", "could", "go", "come", "did", "my",
        "no", "most", "people", "over", "know", "than", "call", "first", "who", "may",
        "down", "been", "now", "find", "any", "new", "work", "part", "take", "get",
        "place", "made", "live", "where", "after", "back", "little", "only", "good", "very",
        "just", "great", "think", "help", "low", "much", "before", "right", "too", "mean",
        "same", "tell", "follow", "want", "show", "also", "around", "small", "put", "home",
        "hello", "hey", "hi", "thanks", "thank", "please", "sorry", "yes", "yeah", "okay",
        "ok", "sure", "love", "happy", "today", "tomorrow", "tonight", "morning", "night",
        "awesome", "nice", "cool", "bro", "friend", "app", "phone", "iphone", "android",
        "keyboard", "message", "send", "going", "doing", "really", "actually", "because"
    )

    private val COMMON_VI = listOf(
        "anh", "em", "bạn", "mình", "tôi", "không", "có", "được", "là", "của",
        "và", "cho", "với", "này", "đó", "như", "thì", "mà", "nhưng", "vì",
        "nên", "nếu", "khi", "lúc", "nào", "đâu", "gì", "sao", "ai", "rồi",
        "đang", "sẽ", "đã", "cũng", "rất", "quá", "lắm", "luôn", "thôi", "nha",
        "nhé", "ạ", "ơi", "vậy", "thế", "chưa", "biết", "làm", "đi", "về",
        "đến", "lên", "xuống", "ra", "vào", "xem", "nghe", "nói", "hỏi", "trả",
        "lời", "nhắn", "gửi", "gọi", "yêu", "thích", "ghét", "vui", "buồn", "đẹp",
        "ngon", "tốt", "hay", "chào", "cảm", "ơn", "xin", "lỗi", "chúc", "ngủ",
        "sáng", "trưa", "chiều", "tối", "hôm", "nay", "mai", "qua", "tuần", "tháng",
        "năm", "tiền", "nhà", "xe", "máy", "điện", "thoại", "bàn", "phím", "việc"
    )

    private val DEFAULT_IDLE = listOf("I", "The", "Hey")
    private val DEFAULT_IDLE_VI = listOf("Chào", "Không", "Được")

    fun suggest(prefix: String, vietnameseMode: Boolean): List<String> {
        if (prefix.isBlank()) {
            return if (vietnameseMode) DEFAULT_IDLE_VI else DEFAULT_IDLE
        }

        val lower = prefix.lowercase()
        val pool = if (vietnameseMode) COMMON_VI + COMMON_EN else COMMON_EN + COMMON_VI
        val matches = pool
            .asSequence()
            .filter { it.lowercase().startsWith(lower) && it.lowercase() != lower }
            .distinct()
            .take(2)
            .toMutableList()

        val result = mutableListOf<String>()
        result.add("\"$prefix\"")
        val isCapitalized = prefix.firstOrNull()?.isUpperCase() == true
        for (m in matches) {
            val formatted = if (isCapitalized && m.isNotEmpty()) {
                m.replaceFirstChar { it.uppercaseChar() }
            } else {
                m
            }
            result.add(formatted)
        }
        while (result.size < 3) {
            result.add("")
        }
        return result.take(3)
    }
}
