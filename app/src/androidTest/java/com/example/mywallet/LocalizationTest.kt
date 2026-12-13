package com.example.mywallet

import android.content.res.Configuration
import android.os.LocaleList
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalizationTest {
    private fun resourcesFor(languageTag: String) =
        InstrumentationRegistry.getInstrumentation().targetContext.let { context ->
            val configuration = Configuration(context.resources.configuration).apply {
                setLocales(LocaleList.forLanguageTags(languageTag))
            }
            context.createConfigurationContext(configuration).withWalletLanguage().resources
        }

    @Test
    fun russianSystemUsesRussianIncludingRegionalVariants() {
        for (language in listOf("ru", "ru-RU", "ru-BY", "ru-RU,en-US", "de-DE,ru-RU")) {
            val resources = resourcesFor(language)
            assertEquals(language, "Мои карты", resources.getString(R.string.my_cards))
            assertEquals(language, "Сканирование карты", resources.getString(R.string.scanner_title))
            assertEquals(language, "Добавление карты", resources.getString(R.string.card_editor_title))
            assertEquals(language, "Скопировать номер карты", resources.getString(R.string.copy_card_number))
            assertEquals(language, "Карта «Магазин» удалена", resources.getString(R.string.card_deleted, "Магазин"))
        }
    }

    @Test
    fun englishAndUnsupportedLanguagesUseEnglishWalletInterface() {
        for (language in listOf("en", "en-GB", "de", "fr", "es", "zh-CN", "ar", "uk", "ja", "en-US,ru-RU", "de-DE,en-GB,ru-RU")) {
            val resources = resourcesFor(language)
            assertEquals(language, "My cards", resources.getString(R.string.my_cards))
            assertEquals(language, "Scan card", resources.getString(R.string.scanner_title))
            assertEquals(language, "Add card", resources.getString(R.string.card_editor_title))
            assertEquals(language, "Copy card number", resources.getString(R.string.copy_card_number))
            assertEquals(language, "Card “Store” deleted", resources.getString(R.string.card_deleted, "Store"))
        }
    }

    @Test
    fun unsupportedRtlLanguageFallsBackToEnglishLayout() {
        val resources = resourcesFor("ar")
        assertEquals("en", resources.configuration.locales[0].language)
        assertEquals(android.view.View.LAYOUT_DIRECTION_LTR, resources.configuration.layoutDirection)
    }
}
