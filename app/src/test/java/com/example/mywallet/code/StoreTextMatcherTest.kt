package com.example.mywallet.code

import com.example.mywallet.data.StoreCatalog
import com.example.mywallet.data.StoreBrands
import org.junit.Assert.*
import org.junit.Test

class StoreTextMatcherTest {
    @Test fun catalogHasAtLeast100DistinctStoresAndRecognizableWebsites() {
        assertTrue(StoreCatalog.size >= 100)
        assertEquals(StoreCatalog.size, StoreCatalog.toSet().size)
        StoreBrands.forEach { brand ->
            val parent = StoreBrands.first { it.domain == brand.domain }
            assertEquals(brand.domain, parent.name, StoreTextMatcher.match("https://www.${brand.domain}/"))
        }
        assertEquals("Пятёрочка", StoreTextMatcher.match("  ПЯТЕРОЧКА  "))
        assertNull(StoreTextMatcher.match("Мой магазин"))
    }

    @Test fun moreSpecificBrandsWinWithoutHidingIndependentBrands() {
        assertEquals("Магнит Косметик", StoreTextMatcher.match("МАГНИТ КОСМЕТИК"))
        assertEquals("Kari KIDS", StoreTextMatcher.match("KARI KIDS"))
        assertNull(StoreTextMatcher.match("KARI KIDS и ЛЕНТА"))
        assertNull(StoreTextMatcher.match("МАГНИТ и МАГНИТ КОСМЕТИК"))
    }

    @Test fun punctuationDoesNotRejectClearlyReadLongBrandNames() {
        assertTrue(isConfidentStoreWord("Л'ЭТУАЛЬ", 0f, List(7) { 96f }))
        assertFalse(isConfidentStoreWord("Л'ЭТУАЛЬ", 0f, listOf(96f, 95f, 40f, 95f, 95f, 95f, 95f)))
        assertFalse(isConfidentStoreWord("ЛЕНТА", 20f, List(5) { 96f }))
        assertFalse(isConfidentStoreWord("Пятерочка", 30f, List(9) { 65f }))
    }

    @Test fun recognizesEveryCatalogNameIncludingPunctuationAndLineBreaks() {
        StoreCatalog.forEach { name ->
            assertEquals(name, name, StoreTextMatcher.match("Карта покупателя\n${name.uppercase()}\nНомер 001234"))
        }
        assertEquals("Детский мир", StoreTextMatcher.match("ДЕТСКИЙ\nМИР"))
        assertEquals("Лента", StoreTextMatcher.match("ЛEНТA"))
        assertEquals("Л’Этуаль", StoreTextMatcher.match("Л'ЭТУАЛЬ"))
    }

    @Test fun websiteAndLatinNamesResolveToCatalogStores() {
        val examples = mapOf(
            "https://www.5ka.ru/" to "Пятёрочка",
            "www.perekrestok.ru" to "Перекрёсток",
            "www.magnit.ru" to "Магнит",
            "lenta.com" to "Лента",
            "AUCHAN" to "АШАН",
            "O'KEY" to "О’КЕЙ",
            "DIXY" to "ДИКСИ",
            "METRO" to "METRO",
            "vkusvill.ru" to "ВкусВилл",
            "detmir.ru" to "Детский мир",
            "sportmaster.ru" to "Спортмастер",
            "lemanapro.ru" to "Лемана ПРО",
            "www.mvideo.ru" to "М.Видео",
            "eldorado.ru" to "Эльдорадо",
            "letuAL.ru" to "Л’Этуаль",
            "goldapple.ru" to "Золотое Яблоко",
            "rivegauche.ru" to "РИВ ГОШ",
            "podrygka.ru" to "Подружка",
            "globus.ru" to "Глобус"
        )
        examples.forEach { (text, store) -> assertEquals(text, store, StoreTextMatcher.match(text)) }
    }

    @Test fun unknownCardsAndNumberPrefixesAreNeverAssignedAStore() {
        for (text in listOf("", "МОЯ СКИДКА 001234", "4601234567890", "X5 CLUB",
            "магнитный ленточка метрополитен глобусы", "golden apple pie", "детский сад", "золотое кольцо")) {
            assertNull(text, StoreTextMatcher.match(text))
        }
    }

    @Test fun multipleBrandsRequireManualChoice() {
        assertNull(StoreTextMatcher.match("Пятёрочка и Перекрёсток\nX5 CLUB"))
        assertNull(StoreTextMatcher.match("Лента\nМагнит"))
        assertEquals("Магнит", StoreTextMatcher.match("МАГНИТ www.magnit.ru"))
    }
}
