package com.example.mywallet.code

import org.junit.Assert.*
import org.junit.Test

class CardSidesRecognitionTest {
    private val code = ScannedCardCode(" 001234 ", CardCodeFormat.QR)

    @Test fun combinesLogoAndCodeFromDifferentSidesWithoutChangingValue() {
        assertEquals(CardPhotoRecognition(listOf(code), "Магнит"), combineCardSides(
            CardPhotoRecognition(emptyList(), "Магнит"), CardPhotoRecognition(listOf(code), null)))
    }
    @Test fun conflictingStoresAreNotGuessedAndRepeatedCodesAreDeduplicated() {
        val result = combineCardSides(CardPhotoRecognition(listOf(code), "Магнит"), CardPhotoRecognition(listOf(code), "Лента"))
        assertNull(result.storeName)
        assertEquals(listOf(code), result.codes)
    }
    @Test fun failedOrUnknownSideDoesNotLoseOtherResults() {
        assertEquals(CardPhotoRecognition(listOf(code), "Лента"), combineCardSides(null, CardPhotoRecognition(listOf(code), "Лента")))
        assertEquals(CardPhotoRecognition(emptyList(), null), combineCardSides(null, null))
    }
    @Test fun differentCodesRemainAvailableForUserChoice() {
        val other = ScannedCardCode("001234", CardCodeFormat.CODE_128)
        assertEquals(listOf(code, other), combineCardSides(CardPhotoRecognition(listOf(code), null), CardPhotoRecognition(listOf(other), null)).codes)
    }
}
