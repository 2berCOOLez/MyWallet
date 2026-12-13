package com.example.mywallet.ui.cards

import org.junit.Assert.assertEquals
import org.junit.Test

class WalletCardStyleTest {
    @Test fun listShowsOnlyLastFourCharactersAndPreservesLeadingZeros() {
        assertEquals("•••• 8991", maskedCardNumber("12345678991"))
        assertEquals("•••• 0001", maskedCardNumber("00450001"))
        assertEquals("•••• 123", maskedCardNumber("123"))
    }

    @Test fun brandRecognitionIgnoresCaseSpacingAndYo() {
        assertEquals(walletCardStyle("Пятёрочка", null, 0), walletCardStyle(" ПЯТЕРОЧКА ", null, 3))
        assertEquals(WalletPalette[0], walletCardStyle("Магнит", null, 2))
        assertEquals(WalletPalette[0], walletCardStyle("Magnit", null, 4))
    }

    @Test fun manualColorOverridesBrandAndAutomaticRestoresBrand() {
        assertEquals(WalletPalette[2], walletCardStyle("Магнит", 2, 1))
        assertEquals(WalletPalette[0], walletCardStyle("Магнит", null, 1))
    }

    @Test fun invalidOrMissingColorFallsBackWithoutCrashing() {
        assertEquals(WalletPalette[3], walletCardStyle("Незнакомый магазин", 99, 3))
        assertEquals(WalletPalette.last(), walletCardStyle("Незнакомый магазин", null, -1))
    }
}
