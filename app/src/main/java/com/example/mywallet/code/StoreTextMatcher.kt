package com.example.mywallet.code

import com.example.mywallet.data.StoreBrands
import java.text.Normalizer
import java.util.Locale

internal fun isConfidentStoreWord(text: String, wordConfidence: Float, letterConfidences: List<Float>): Boolean {
    if (wordConfidence >= 70f) return true

    return text.count { it.isLetterOrDigit() } >= 6 && letterConfidences.size >= 6 &&
        letterConfidences.all { it.isFinite() && it >= 60f } && letterConfidences.average() >= 90.0
}

internal fun normalizedStoreText(value: String): String {
    val text = Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase(Locale.ROOT).replace('ё', 'е').replace('é', 'e')
    val lookalikes = mapOf('a' to 'а', 'b' to 'в', 'c' to 'с', 'e' to 'е', 'h' to 'н',
        'k' to 'к', 'm' to 'м', 'o' to 'о', 'p' to 'р', 't' to 'т', 'x' to 'х', 'y' to 'у')
    return text.map { lookalikes[it] ?: it }.joinToString("")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
}

internal object StoreTextMatcher {
    private data class Hit(val store: String, val start: Int, val end: Int)
    private val names = StoreBrands.associate { brand ->

        val domain = brand.domain.takeIf { value -> StoreBrands.first { it.domain == value } == brand }
        brand.name to (listOfNotNull(brand.name, domain) + brand.aliases)
            .map(::normalizedStoreText).distinct()
    }

    fun candidates(text: String): Set<String> {
        val source = " ${normalizedStoreText(text)} "
        val hits = names.flatMap { (store, aliases) ->
            aliases.flatMap { alias ->
                val needle = " $alias "
                buildList {
                    var start = source.indexOf(needle)
                    while (start >= 0) {
                        add(Hit(store, start, start + needle.length))
                        start = source.indexOf(needle, start + 1)
                    }
                }
            }
        }
        return hits.filter { hit -> hits.none { other ->
            other.store != hit.store && other.start <= hit.start && other.end >= hit.end &&
                (other.start < hit.start || other.end > hit.end)
        } }.map { it.store }.toSet()
    }

    fun match(text: String): String? = candidates(text).singleOrNull()
}
