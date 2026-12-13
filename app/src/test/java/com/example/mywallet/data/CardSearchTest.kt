package com.example.mywallet.data

import org.junit.Assert.*
import org.junit.Test

class CardSearchTest {
    private val first = LoyaltyCard(storeName = "Пятёрочка", number = "0012 3456", isFavorite = true)
    private val second = LoyaltyCard(storeName = "М.Видео", number = "00987")
    private val cards = listOf(first, second)

    @Test fun searchFindsAddedCardsByStoreOrNumber() {
        assertEquals(listOf(first), cards.searchCards("  ПЯТЕРО  "))
        assertEquals(listOf(first), cards.searchCards("001234"))
        assertEquals(listOf(second), cards.searchCards("м видео"))
        assertEquals(listOf(second), cards.searchCards("0987"))
        assertEquals(emptyList<LoyaltyCard>(), cards.searchCards("Лента"))
        assertEquals(emptyList<LoyaltyCard>(), cards.searchCards("!!!"))
    }

    @Test fun favoritesAndQueryCombineWithoutChangingStoredOrder() {
        assertEquals(cards, cards.searchCards("  "))
        assertEquals(listOf(first), cards.searchCards("", favoritesOnly = true))
        assertEquals(emptyList<LoyaltyCard>(), cards.searchCards("Видео", favoritesOnly = true))
        assertEquals(listOf(first), cards.searchCards("0012", favoritesOnly = true))
        assertEquals(listOf(second), cards.searchCards("Видео"))
    }

    @Test fun storeSearchIgnoresTypographyAndCase() {
        assertTrue("Л’Этуаль".matchesWalletSearch("лэтуаль"))
        assertTrue("О’КЕЙ".matchesWalletSearch("о'кей"))
        assertTrue("Перекрёсток".matchesWalletSearch("ПЕРЕКРЕСТОК"))
    }
}
