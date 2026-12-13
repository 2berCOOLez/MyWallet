package com.example.mywallet.data

import java.util.Locale

private fun String.searchKey(): String = lowercase(Locale.ROOT)
    .replace('ё', 'е')
    .filter { it.isLetterOrDigit() }

private fun String.matchesWalletSearch(query: String, normalizedQuery: String): Boolean =
    contains(query, ignoreCase = true) ||
        (normalizedQuery.isNotEmpty() && searchKey().contains(normalizedQuery))

fun String.matchesWalletSearch(query: String): Boolean = matchesWalletSearch(query, query.searchKey())

fun List<LoyaltyCard>.searchCards(query: String, favoritesOnly: Boolean = false): List<LoyaltyCard> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return if (favoritesOnly) filter { it.isFavorite } else this

    val normalizedQuery = trimmed.searchKey()
    return filter { card ->
        (!favoritesOnly || card.isFavorite) &&
            (card.storeName.matchesWalletSearch(trimmed, normalizedQuery) ||
                card.number.matchesWalletSearch(trimmed, normalizedQuery))
    }
}
