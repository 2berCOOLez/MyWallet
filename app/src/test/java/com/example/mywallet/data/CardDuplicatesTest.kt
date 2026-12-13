package com.example.mywallet.data

import com.example.mywallet.code.CardCodeFormat
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardDuplicatesTest {
    private val card = LoyaltyCard(storeName = "Магнит", number = "00123", codeFormat = CardCodeFormat.QR)
    private val cards = listOf(card)

    @Test fun sameStoreNumberAndFormatAreDuplicate() {
        assertTrue(cards.containsDuplicateCard("Магнит", "00123", CardCodeFormat.QR))
        assertTrue(cards.containsDuplicateCard("  мАГНИТ  ", "00123", CardCodeFormat.QR))
    }

    @Test fun anotherFormatStoreOrNumberCanBeAdded() {
        assertFalse(cards.containsDuplicateCard("Магнит", "00123", CardCodeFormat.CODE_128))
        assertFalse(cards.containsDuplicateCard("Лента", "00123", CardCodeFormat.QR))
        assertFalse(cards.containsDuplicateCard("Магнит", "123", CardCodeFormat.QR))
        assertFalse(cards.containsDuplicateCard("Магнит", "00123 ", CardCodeFormat.QR))
        assertFalse(cards.containsDuplicateCard("Магнит", "00123", null))
    }

    @Test fun editingIgnoresItselfButDetectsAnotherCard() {
        assertFalse(cards.containsDuplicateCard("Магнит", "00123", CardCodeFormat.QR, card.id))
        assertTrue((cards + card.copy(id = "another")).containsDuplicateCard(
            "Магнит", "00123", CardCodeFormat.QR, card.id
        ))
    }
}
