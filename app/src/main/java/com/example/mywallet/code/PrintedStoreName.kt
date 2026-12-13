package com.example.mywallet.code

internal data class StoreTextLine(val text: String, val confidence: Float, val height: Int)

internal object PrintedStoreName {
    private val genericWords = setOf(
        "карта", "карту", "карты", "картой", "покупателя", "покупателю", "клиента", "клиент", "клуб", "клубная",
        "клуба", "бонусная", "бонусы", "бонусов", "скидка", "скидки", "дисконтная", "подарочная", "накопительная",
        "участника", "программа", "лояльности", "правила", "условия", "обслуживания", "телефон", "горячая", "линия",
        "номер", "владелец", "действует", "действия", "срок", "служба", "поддержки", "спасибо", "покупки",
        "предъявите", "кассе", "подпись", "фамилия", "имя", "отчество", "рублей", "начисление", "баллы", "баллов",
        "www", "http", "https", "ru", "com", "ооо", "ао", "пао", "инн", "огрн",
        "card", "club", "loyalty", "bonus", "discount", "gift", "customer", "member", "membership", "number", "name"
    ).map(::normalizedStoreText).toSet()

    private fun plausible(line: StoreTextLine): Boolean {
        val text = line.text.trim()
        if (!line.confidence.isFinite() || line.confidence < 85f || line.height <= 0) return false
        if (text.length !in 3..48 || text.count { it.isLetter() } < 3 || text.any { it.isDigit() }) return false
        if (text.any { it in "@/:\\" }) return false
        val words = normalizedStoreText(text).split(' ')
        return words.size in 1..4 && words.none { it in genericWords } && text.none { it in ".,;!?" }
    }

    fun suggest(lines: List<StoreTextLine>): String? {
        val candidates = lines.filter(::plausible).sortedByDescending { it.height }
        val best = candidates.firstOrNull() ?: return null

        if (candidates.any { normalizedStoreText(it.text) != normalizedStoreText(best.text) &&
                it.height >= best.height * 0.75f }) return null

        val otherHeight = lines.filter { normalizedStoreText(it.text) != normalizedStoreText(best.text) }
            .maxOfOrNull { it.height } ?: 0
        if (otherHeight > 0 && best.height < otherHeight * 1.25f) return null
        return best.text.trim().replace(Regex("\\s+"), " ")
    }
}
