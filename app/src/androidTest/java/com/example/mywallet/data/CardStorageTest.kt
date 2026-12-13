package com.example.mywallet.data

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mywallet.code.CardCodeFormat
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.UUID

class CardStorageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = context.getSharedPreferences(
        "card_storage_test_${UUID.randomUUID()}", Context.MODE_PRIVATE
    )
    private val storage = CardStorage(preferences)

    @Before fun setUp() {
        preferences.edit().clear().commit()
    }

    @After fun tearDown() {
        preferences.edit().clear().commit()
    }

    private fun card(id: String = "first") = JSONObject().apply {
        put("id", id)
        put("storeName", "Магазин")
        put("number", "001234")
        put("codeFormat", "CODE_128")
    }

    private fun seed(raw: String) {
        assertTrue(preferences.edit().putString("cards", raw).commit())
    }

    @Test fun emptyStorageAndValidRoundTripDoNotShowWarning() {
        assertEquals(CardLoadResult(emptyList()), storage.loadWithStatus())
        val cards = listOf(LoyaltyCard(
            storeName = "Магазин", number = "001234", codeFormat = CardCodeFormat.CODE_128,
            photoUri = "file:///photo.jpg", backPhotoUri = "file:///back.jpg", isFavorite = true
        ))
        storage.save(cards)
        assertEquals(CardLoadResult(cards), storage.loadWithStatus())
        assertFalse(preferences.contains("cards_recovery"))
    }

    @Test fun manualPaletteSurvivesReloadAndCanReturnToAutomatic() {
        val original = LoyaltyCard(storeName = "Магнит", number = "001234", customColorIndex = 2)
        storage.save(listOf(original))
        assertEquals(original, CardStorage(preferences).load().single())
        storage.save(listOf(original.copy(customColorIndex = null)))
        assertNull(CardStorage(preferences).load().single().customColorIndex)
        seed(JSONArray().put(card()).toString())
        assertNull(storage.load().single().customColorIndex)
    }

    @Test fun independentOrdersAndCardColorsSurviveReload() {
        val cards = (1..4).map {
            LoyaltyCard(id = "$it", storeName = "Карта $it", number = "000$it", isFavorite = it % 2 == 1,
                colorIndex = it % 4)
        }
        storage.save(cards)
        storage.saveOrder(listOf("4", "3", "2", "1"), false)
        storage.saveOrder(listOf("3", "1"), true)
        val reloaded = CardStorage(preferences)
        assertEquals(cards, reloaded.load())
        assertEquals(listOf("4", "3", "2", "1"), reloaded.loadOrder(false))
        assertEquals(listOf("3", "1"), reloaded.loadOrder(true))
        reloaded.saveOrder(listOf("1", "3"), true)
        assertEquals(listOf("4", "3", "2", "1"), storage.loadOrder(false))
    }

    @Test fun damagedOrderValuesAreIgnoredAndDuplicateIdsKeepTheirFirstPosition() {
        preferences.edit().putInt("all_card_order", 42).commit()
        assertEquals(emptyList<String>(), storage.loadOrder(false))
        preferences.edit().putString("all_card_order", "[").commit()
        assertEquals(emptyList<String>(), storage.loadOrder(false))
        preferences.edit().putString("all_card_order", "[\"3\",42,\"1\",\"3\",null,\"2\"]").commit()
        assertEquals(listOf("3", "1", "2"), storage.loadOrder(false))
    }

    @Test fun legacyColorsKeepTheirOriginalPaletteWhenACardIsDeleted() {
        seed(JSONArray().put(card()).put(card("second")).put(card("third")).toString())
        val loaded = storage.load()
        assertEquals(listOf(0, 1, 2), loaded.map { it.colorIndex })
        storage.save(loaded.drop(1))
        assertEquals(listOf(1, 2), storage.load().map { it.colorIndex })
    }

    @Test fun malformedJsonAndWrongRootDoNotCrashOrRewriteSource() {
        for (raw in listOf("[{", "", "null", "{}")) {
            seed(raw)
            val result = storage.loadWithStatus()
            assertTrue(result.cards.isEmpty())
            assertTrue(result.hasDamagedData)
            assertTrue(result.recoveryCopySaved)
            assertEquals(raw, preferences.getString("cards", null))
        }
    }

    @Test fun legacyCardsLoadWithoutFavoritesAndToggleSurvivesReload() {
        seed(JSONArray().put(card()).toString())
        val result = storage.loadWithStatus()
        assertFalse(result.hasDamagedData)
        assertFalse(result.cards.single().isFavorite)
        storage.save(result.cards.map { it.copy(isFavorite = true) })
        assertTrue(storage.load().single().isFavorite)
        storage.save(storage.load().map { it.copy(isFavorite = false) })
        assertFalse(storage.load().single().isFavorite)
    }

    @Test fun invalidFavoriteFlagDoesNotDiscardCard() {
        seed(JSONArray().put(card().put("isFavorite", "true")).toString())
        val result = storage.loadWithStatus()
        assertEquals(1, result.cards.size)
        assertFalse(result.cards.single().isFavorite)
        assertTrue(result.hasDamagedData)
    }

    @Test fun wrongPreferenceTypeDoesNotCrash() {
        preferences.edit().putInt("cards", 42).commit()
        val result = storage.loadWithStatus()
        assertTrue(result.cards.isEmpty())
        assertTrue(result.hasDamagedData)
        assertTrue(result.recoveryCopySaved)
        assertEquals(42, preferences.getInt("cards", 0))
    }

    @Test fun invalidEntriesDoNotHideHealthyCards() {
        seed(JSONArray().apply {
            put(card())
            put(JSONObject.NULL)
            put("broken")
            put(card("bad-number").put("number", 1234))
            put(card("bad-name").put("storeName", JSONObject.NULL))
            put(card("missing-number").apply { remove("number") })
            put(card("blank-number").put("number", " "))
            put(card("last"))
        }.toString())
        val result = storage.loadWithStatus()
        assertEquals(listOf("first", "last"), result.cards.map { it.id })
        assertEquals(listOf("001234", "001234"), result.cards.map { it.number })
        assertTrue(result.hasDamagedData)
    }

    @Test fun duplicateAndMissingIdsAreRepairedWithoutLosingCards() {
        seed(JSONArray().put(card()).put(card()).put(card().apply { remove("id") })
            .put(card().put("id", " ")).toString())
        val result = storage.loadWithStatus()
        assertEquals(4, result.cards.size)
        assertEquals(4, result.cards.map { it.id }.toSet().size)
        assertEquals("first", result.cards.first().id)
        assertTrue(result.cards.all { it.id.isNotBlank() })
        assertTrue(result.hasDamagedData)
    }

    @Test fun legacyMissingFormatStillLoadsButUnknownFormatsAreNotGuessed() {
        seed(JSONArray().put(card().apply { remove("codeFormat") })
            .put(card("unknown").put("codeFormat", "UNKNOWN"))
            .put(card("wrong-type").put("codeFormat", 42)).toString())
        val result = storage.loadWithStatus()
        assertEquals(CardCodeFormat.QR, result.cards.single().codeFormat)
        assertTrue(result.hasDamagedData)
        seed(JSONArray().put(card().apply { remove("codeFormat") }).toString())
        assertFalse(storage.loadWithStatus().hasDamagedData)
    }

    @Test fun invalidOptionalPhotoDoesNotDiscardCardOrTurnNullIntoUri() {
        seed(JSONArray().put(card().put("photoUri", JSONObject.NULL))
            .put(card("second").put("photoUri", 42)).toString())
        val result = storage.loadWithStatus()
        assertEquals(2, result.cards.size)
        assertTrue(result.cards.all { it.photoUri == null })
        assertTrue(result.hasDamagedData)
    }

    @Test fun legacyPhotoStaysOnFrontAndInvalidBackPhotoDoesNotLoseCard() {
        seed(JSONArray().put(card().put("photoUri", "file:///front.jpg")).toString())
        val legacy = storage.loadWithStatus()
        assertFalse(legacy.hasDamagedData)
        assertEquals("file:///front.jpg", legacy.cards.single().photoUri)
        assertNull(legacy.cards.single().backPhotoUri)
        seed(JSONArray().put(card().put("backPhotoUri", 42)).toString())
        val damaged = storage.loadWithStatus()
        assertEquals(1, damaged.cards.size)
        assertTrue(damaged.hasDamagedData)
        assertNull(damaged.cards.single().backPhotoUri)
    }

    @Test fun damagedSourceRemainsAvailableAfterSavingAndReloading() {
        val raw = JSONArray().put(card()).put("broken").toString()
        seed(raw)
        val result = storage.loadWithStatus()
        assertEquals(raw, preferences.getString("cards_recovery", null))
        storage.save(result.cards)
        assertEquals(CardLoadResult(result.cards), storage.loadWithStatus())
        assertEquals(raw, preferences.getString("cards_recovery", null))
        seed("[")
        storage.loadWithStatus()
        assertEquals(raw, preferences.getString("cards_recovery", null))
    }
}
