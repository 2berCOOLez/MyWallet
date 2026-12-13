package com.example.mywallet.code

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoreRecognitionTest {
    @Test fun acceptsStrongKnownPrediction() {
        assertEquals("Лента", selectStorePrediction(listOf(
            StoreLabelScore("Магнит", 0.02f), StoreLabelScore("Лента", 0.97f)
        )))
    }

    @Test fun unknownWinnerIsNotReplacedByKnownRunnerUp() {
        assertNull(selectStorePrediction(listOf(
            StoreLabelScore("unknown", 0.99f), StoreLabelScore("Лента", 0.95f)
        )))
        assertNull(selectStorePrediction(listOf(StoreLabelScore("Неизвестная сеть", 0.99f))))
    }

    @Test fun uncertainOrAmbiguousPredictionsStayManual() {
        assertNull(selectStorePrediction(emptyList()))
        assertNull(selectStorePrediction(listOf(StoreLabelScore("Лента", 0.85f))))
        assertNull(selectStorePrediction(listOf(
            StoreLabelScore("Лента", 0.95f), StoreLabelScore("Магнит", 0.9f)
        )))
        assertNull(selectStorePrediction(listOf(StoreLabelScore("Лента", Float.NaN))))
    }
}
