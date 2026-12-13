package com.example.mywallet.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CardOrderTest {
    private val cards = (1..5).map {
        LoyaltyCard(id = "$it", storeName = "Карта $it", number = "000$it", isFavorite = it % 2 == 1)
    }

    @Test fun categoriesHaveIndependentOrdersAndKeepColors() {
        val allOrder = listOf("2", "3", "4", "5", "1")
        val favoriteOrder = listOf("5", "1", "3")
        val all = cards.inCardOrder(allOrder)
        val favorites = cards.searchCards("", true).inCardOrder(favoriteOrder)
        assertEquals(allOrder, all.map { it.id })
        assertEquals(favoriteOrder, favorites.map { it.id })
        assertEquals(cards, cards.inCardOrder(emptyList()))
        assertEquals(cards.associate { it.id to it.colorIndex }, all.associate { it.id to it.colorIndex })
        assertEquals(listOf(cards[4], cards[0], cards[2]), favorites)
    }

    @Test fun staleAndDuplicateIdsDoNotLoseCardsAndNewCardsFollowSavedOrder() {
        assertEquals(listOf(cards[2], cards[0], cards[1], cards[3], cards[4]),
            cards.inCardOrder(listOf("deleted", "3", "3", "1")))
    }
}
