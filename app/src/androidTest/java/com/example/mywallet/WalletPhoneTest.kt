package com.example.mywallet

import android.content.Context
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mywallet.data.CardStorage
import com.example.mywallet.data.LoyaltyCard
import com.example.mywallet.ui.cards.CardsScreen
import com.example.mywallet.ui.theme.MyWalletTheme
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.util.UUID

@RunWith(Parameterized::class)
class WalletPhoneTest(
    private val store: String,
    private val number: String,
    private val storeQuery: String
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{index}: {0}")
        fun fixtures(): List<Array<String>> = listOf(
            arrayOf("Пятёрочка", "001234567890", "ПЯТЕРОЧКА"),
            arrayOf("Перекрёсток", "000987654321", "перекресток"),
            arrayOf("М.Видео", "AB-001-23", "м видео"),
            arrayOf("Л’Этуаль", "0000 1234", "лэтуаль"),
            arrayOf("О’КЕЙ", "RU-000567", "о'кей")
        )
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val initial by lazy { listOf(
        LoyaltyCard(id = "primary", storeName = store, number = number),
        LoyaltyCard(id = "spare", storeName = "Запасная карта", number = "987654000")
    ) }
    private var cards by mutableStateOf(emptyList<LoyaltyCard>())

    private val preferences = InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("phone_test_${UUID.randomUUID()}", Context.MODE_PRIVATE)
    private val storage = CardStorage(preferences)

    private fun save(updated: List<LoyaltyCard>) {
        storage.save(updated)
        cards = updated
    }

    @Before fun showWallet() {
        compose.runOnUiThread {
            compose.activity.setShowWhenLocked(true)
            compose.activity.setTurnScreenOn(true)
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            save(initial)
        }
        val captureOwner = manualCaptureOwner()
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides captureOwner) { MyWalletTheme {
                CardsScreen(
                    cards = cards,
                    onAddCard = { save(cards + it) },
                    onEditCard = { updated -> save(cards.map { if (it.id == updated.id) updated else it }) },
                    onDeleteCard = { deleted -> save(cards.filterNot { it.id == deleted.id }) },
                    onRestoreCard = { restored, index ->
                        save(cards.toMutableList().apply { add(index.coerceIn(0, size), restored) })
                    }
                )
            }
        } }

        compose.waitUntil(timeoutMillis = 10_000) {
            runCatching {
                compose.onAllNodesWithText("Мои карты").fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
    }

    @After fun cleanUp() { preferences.edit().clear().commit() }

    private fun query(text: String) {
        if (compose.onAllNodesWithContentDescription("Поиск карт").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithContentDescription("Поиск карт").performClick()
        }
        compose.onNodeWithText("Поиск по моим картам").performTextReplacement(text)
    }
    private fun favorite() {
        compose.onNodeWithContentDescription("В избранное: $store").performClick()
    }
    private fun menu() {
        compose.onNodeWithContentDescription("Действия с картой $store").performClick()
    }
    private fun edit() {
        menu()
        compose.onNodeWithText("Редактировать").performClick()
    }
    private fun picker() { compose.onNodeWithText("+  Добавить карту").performClick() }
    private fun manualEntry() {
        picker()
        compose.onNodeWithText("Поиск магазина").performTextReplacement("Неизвестный магазин")
        compose.onNodeWithText("Другой магазин").performClick()
    }
    private fun assertOriginal() { compose.runOnIdle { assertEquals(initial, storage.load()) } }

    private fun saveCard() {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Сохранить") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Сохранить").performClick()
    }

    private fun assertCodeDisplayed(description: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription(description).assertIsDisplayed()
    }

    @Test fun searchByStoreNormalizesTypography() {
        query(storeQuery)
        compose.onNodeWithText(store).assertIsDisplayed()
        compose.onNodeWithText("Запасная карта").assertDoesNotExist()
        compose.onNodeWithText(store).performClick()
        compose.onNodeWithText(number).assertIsDisplayed()
    }

    @Test fun searchByNumberIgnoresPrintedSeparators() {
        query(number.filter { it.isLetterOrDigit() })
        compose.onNodeWithText(store).assertIsDisplayed()
        compose.onNodeWithText("Запасная карта").assertDoesNotExist()
        compose.onNodeWithText(store).performClick()
        assertCodeDisplayed("QR, карта $store")
    }

    @Test fun searchTrimsSurroundingSpaces() {
        query("   $storeQuery   ")
        compose.onNodeWithText(store).assertIsDisplayed()
        compose.onNodeWithText("Запасная карта").assertDoesNotExist()
        assertOriginal()
    }

    @Test fun missingSearchCanBeCleared() {
        query("Нет такой карты 99999999")
        compose.onNodeWithText("Карты не найдены").assertIsDisplayed()
        compose.onNodeWithText("Сбросить").performClick()
        compose.onNodeWithText(store).assertIsDisplayed()
        assertOriginal()
    }

    @Test fun changingSearchOpensCorrectCard() {
        query(storeQuery)
        query("987654000")
        compose.onNodeWithText(store).assertDoesNotExist()
        compose.onNodeWithText("Запасная карта").performClick()
        assertCodeDisplayed("QR, карта Запасная карта")
        compose.onNodeWithText("987654000").assertIsDisplayed()
    }

    @Test fun favoritePersistsAndCanBeRemoved() {
        favorite()
        compose.runOnIdle { assertTrue(CardStorage(preferences).load().first().isFavorite) }
        compose.onNodeWithContentDescription("Убрать из избранного: $store").performClick()
        assertOriginal()
    }

    @Test fun favoritesFilterHidesOtherCards() {
        favorite()
        compose.onNodeWithText("Избранные").performClick()
        compose.onNodeWithText(store).assertIsDisplayed()
        compose.onNodeWithText("Запасная карта").assertDoesNotExist()
        compose.onNodeWithText("Все карты").performClick()
        compose.runOnIdle { assertEquals(2, storage.load().size) }
    }

    @Test fun removingLastFavoriteShowsEmptyState() {
        favorite()
        compose.onNodeWithText("Избранные").performClick()
        compose.onNodeWithContentDescription("Убрать из избранного: $store").performClick()
        compose.onNodeWithText("В избранном пока нет карт").assertIsDisplayed()
        compose.onNodeWithText("Все карты").performClick()
        compose.onNodeWithText(store).assertIsDisplayed()
        assertOriginal()
    }

    @Test fun favoriteCanBeChangedOnCodeScreen() {
        compose.onNodeWithText(store).performClick()
        favorite()
        assertCodeDisplayed("QR, карта $store")
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.onNodeWithText("Избранные").performClick()
        compose.onNodeWithText(store).assertIsDisplayed()
        compose.runOnIdle { assertTrue(storage.load().first().isFavorite) }
    }

    @Test fun searchIncludesAllAddedCardsWhenOpenedFromFavorites() {
        favorite()
        compose.onNodeWithText("Избранные").performClick()
        query("987654000")
        compose.onNodeWithText("Запасная карта").assertIsDisplayed()
        query(storeQuery)
        compose.onNodeWithText(store).assertIsDisplayed()
        compose.onNodeWithText(store).performClick()
        compose.onNodeWithText(number).assertIsDisplayed()
    }

    @Test fun editingNumberPreservesFavoriteAndIdentity() {
        favorite()
        edit()
        compose.onNodeWithText("Номер карты").performTextReplacement("000111222")
        saveCard()
        compose.runOnIdle {
            assertEquals(initial[0].copy(number = "000111222", isFavorite = true), storage.load()[0])
            assertEquals(initial[1], storage.load()[1])
        }
        compose.onNodeWithText(store).performClick()
        compose.onNodeWithText("000111222").assertIsDisplayed()
    }

    @Test fun renamingUpdatesSearchAndCodeTitle() {
        edit()
        compose.onNodeWithText("Название магазина").performTextReplacement("Новое имя")
        saveCard()
        query("Новое имя")
        compose.onNode(hasText("Новое имя") and !hasSetTextAction()).performClick()
        assertCodeDisplayed("QR, карта Новое имя")
        compose.runOnIdle { assertEquals(initial[0].copy(storeName = "Новое имя"), storage.load()[0]) }
    }

    @Test fun cancellingEditKeepsSavedData() {
        edit()
        compose.onNodeWithText("Номер карты").performTextReplacement("999999")
        compose.onNodeWithText("Название магазина").performTextReplacement("Не сохранять")
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText(store).assertIsDisplayed()
        assertOriginal()
    }

    @Test fun invalidEanCannotBeSaved() {
        edit()
        compose.onNodeWithText("Номер карты").performTextReplacement("123")
        compose.onNodeWithText("EAN-13").performClick()
        compose.onNodeWithText("Сохранить").assertIsNotEnabled()
        compose.onNodeWithText("Отмена").performClick()
        assertOriginal()
    }

    @Test fun deletingSearchResultCanBeUndone() {
        query(storeQuery)
        menu()
        compose.onNodeWithText("Удалить").performClick()
        compose.onNodeWithText("Карты не найдены").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(initial[1]), storage.load()) }
        compose.onNodeWithText("Отменить").performClick()
        compose.onNodeWithText(store).assertIsDisplayed()
        assertOriginal()
    }

    @Test fun undoRestoresFavoriteInFilteredList() {
        favorite()
        compose.onNodeWithText("Избранные").performClick()
        menu()
        compose.onNodeWithText("Удалить").performClick()
        compose.onNodeWithText("В избранном пока нет карт").assertIsDisplayed()
        compose.onNodeWithText("Отменить").performClick()
        compose.onNodeWithText(store).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(listOf(initial[0].copy(isFavorite = true), initial[1]), storage.load())
        }
    }

    @Test fun storePickerSearchFindsCatalogStore() {
        picker()
        compose.onNodeWithText("Поиск магазина").performTextReplacement(storeQuery)
        val storeInPicker = compose.onNode(hasText(store) and hasAnyAncestor(isDialog()))
        storeInPicker.assertIsDisplayed()
        storeInPicker.performClick()
        compose.onNodeWithText("Сканировать код").assertIsDisplayed()
        compose.onNodeWithText("Номер карты").assertIsDisplayed()
        assertOriginal()
    }

    @Test fun missingStoreKeepsCustomStoreOptionAvailable() {
        picker()
        compose.onNodeWithText("Поиск магазина").performTextReplacement("Неизвестный магазин")
        compose.onNodeWithText("Магазин не найден").assertIsDisplayed()
        compose.onNodeWithText("Другой магазин").performClick()
        compose.onNodeWithText("Название магазина").assertIsDisplayed()
        compose.onNodeWithText("Сохранить").assertIsNotEnabled()
        assertOriginal()
    }

    @Test fun manualAdditionPreservesExactNumber() {
        manualEntry()
        compose.onNodeWithText("Название магазина").performTextReplacement("Новая карта")
        compose.onNodeWithText("Номер карты").performTextReplacement(number)
        compose.onNodeWithText("QR").performClick()
        saveCard()
        query("Новая карта")
        compose.onNode(hasText("Новая карта") and !hasSetTextAction()).performClick()
        compose.onNodeWithText(number).assertIsDisplayed()
        compose.runOnIdle {
            val saved = CardStorage(preferences).load()
            assertEquals(3, saved.size)
            assertEquals(number, saved.last().number)
            assertFalse(saved.last().isFavorite)
            assertEquals(initial, saved.take(2))
        }
    }

    @Test fun duplicateAdditionRequiresExplicitConfirmation() {
        manualEntry()
        compose.onNodeWithText("Название магазина").performTextReplacement(store)
        compose.onNodeWithText("Номер карты").performTextReplacement(number)
        compose.onNodeWithText("QR").performClick()
        saveCard()
        compose.onNodeWithText("Такая карта уже есть").assertIsDisplayed()
        assertOriginal()
        compose.onNodeWithText("Добавить ещё одну").performClick()
        compose.runOnIdle {
            val saved = storage.load()
            assertEquals(3, saved.size)
            assertEquals(number, saved.last().number)
            assertNotEquals(initial[0].id, saved.last().id)
        }
    }
}
