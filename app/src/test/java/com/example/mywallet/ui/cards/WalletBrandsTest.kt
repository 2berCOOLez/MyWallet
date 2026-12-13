package com.example.mywallet.ui.cards

import androidx.compose.ui.graphics.Color
import org.junit.Assert.*
import org.junit.Test

class WalletBrandsTest {
    @Test fun requestedBrandsAreRecognizedInsideSelectedStoreNames() {
        val cases = mapOf("ПЯТЕРОЧКА № 3" to "pyaterochka", "Магнит у дома" to "magnit", "Гипер Лента" to "lenta",
            "Перекрёсток рядом" to "perekrestok", "Ozon Premium" to "ozon", "Wildberries пункт выдачи" to "wildberries",
            "Спортмастер клуб" to "sportmaster", "Здравсити аптека" to "zdravcity", "citilink магазин" to "citilink",
            "Красное&Белое" to "krasnoe_beloe", "Красное и Белое" to "krasnoe_beloe",
            "Вкус Вилл" to "vkusvill", "Детский мир клуб" to "detmir")
        cases.forEach { (name, id) -> assertEquals(name, id, walletBrandForName(name)?.id) }
    }

    @Test fun specificBrandWinsOverItsParent() {
        assertEquals("magnit_cosmetic", walletBrandForName("Магнит Косметик рядом")?.id)
        assertEquals("magnit_cosmetic", walletBrandForName("Magnit Cosmetic")?.id)
    }

    @Test fun unknownAndEmptyNamesUseNeutralColor() {
        for (name in listOf("", "  ", "Моя кофейня")) {
            assertNull(walletBrandForName(name))
            assertEquals(Color(0xFF334155), walletEditorColor(name, null))
        }
        assertEquals(Color(0xFF334155), walletEditorColor("Моя кофейня", 999))
    }

    @Test fun manualColorStaysSelectedUntilAutomaticIsRestored() {
        assertEquals(WalletPalette[1].start, walletEditorColor("Магнит", 1))
        assertEquals(WalletPalette[1].start, walletEditorColor("Лента", 1))
        assertEquals(walletBrandForName("Лента")?.color, walletEditorColor("Лента", null))
        assertEquals(walletBrandForName("Озон")?.color, walletEditorColor("OZON", null))
    }
}
