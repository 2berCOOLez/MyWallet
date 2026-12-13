package com.example.mywallet.code

import org.junit.Assert.*
import org.junit.Test

class PrintedStoreNameTest {
    @Test fun prominentUnknownNameIsSuggestedWithoutCatalog() {
        assertEquals("БУЛОЧНАЯ У ДОМА", PrintedStoreName.suggest(listOf(
            StoreTextLine("БУЛОЧНАЯ У ДОМА", 96f, 90),
            StoreTextLine("КАРТА ПОКУПАТЕЛЯ", 97f, 32),
            StoreTextLine("001234567890", 99f, 25))))
    }

    @Test fun boilerplateContactsAndNumbersDoNotBecomeNames() {
        for (text in listOf("КАРТА ПОКУПАТЕЛЯ", "КЛУБНАЯ КАРТА", "МОЯ СКИДКА", "BONUS CARD",
            "ООО Ромашка", "www.unknown.ru", "8 800 123 45 67", "4601234567890", "Имя Фамилия")) {
            assertNull(text, PrintedStoreName.suggest(listOf(StoreTextLine(text, 99f, 100))))
        }
    }

    @Test fun uncertainSmallOrCompetingHeadingsRequireManualChoice() {
        assertNull(PrintedStoreName.suggest(listOf(StoreTextLine("РОМАШКА", 65f, 100))))
        assertNull(PrintedStoreName.suggest(listOf(StoreTextLine("РОМАШКА", 95f, 50),
            StoreTextLine("ВАСИЛЁК", 95f, 48))))
        assertNull(PrintedStoreName.suggest(listOf(StoreTextLine("РОМАШКА", 95f, 25),
            StoreTextLine("БОНУСНАЯ КАРТА", 95f, 70))))
    }
}
