package com.example.mywallet

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.example.mywallet.code.CardCodeFormat
import com.example.mywallet.data.inCardOrder
import com.example.mywallet.data.LoyaltyCard
import com.example.mywallet.ui.cards.CardsScreen
import com.example.mywallet.ui.theme.MyWalletTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CardActionsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val original = listOf(
        LoyaltyCard(storeName = "Первая", number = "00123"),
        LoyaltyCard(storeName = "Вторая", number = "00456"),
        LoyaltyCard(storeName = "Третья", number = "00789")
    )
    private var cards by mutableStateOf(original)
    private var allOrder by mutableStateOf(emptyList<String>())
    private var favoriteOrder by mutableStateOf(emptyList<String>())

    @Test fun darkThemeKeepsNeutralBackgroundAndBrandedCards() {
        cards = listOf(
            LoyaltyCard(storeName = "Магнит", number = "001234", isFavorite = true),
            LoyaltyCard(storeName = "Лента", number = "005678"),
            LoyaltyCard(storeName = "ВкусВилл", number = "009876"),
            LoyaltyCard(storeName = "Пятёрочка", number = "005432")
        )
        showCards(darkTheme = true)
        val pixels = compose.onNode(isRoot()).captureToImage().toPixelMap()
        assertEquals(Color.White, pixels[pixels.width / 2, pixels.height * 2 / 3])
        savePreview("wallet-dark.png")
    }

    private fun savePreview(name: String) {
        val image = compose.onNode(isRoot()).captureToImage().asAndroidBitmap()
        java.io.File(compose.activity.cacheDir, name).outputStream().use {
            image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun listMasksNumbersAndOpensDetailsInSheet() {
        showCards()
        compose.onNodeWithText("00123").assertDoesNotExist()
        compose.onNodeWithText("Бонусная карта").assertDoesNotExist()
        compose.onNodeWithText("МОЙ КОШЕЛЁК").assertDoesNotExist()
        val pixels = compose.onNode(isRoot()).captureToImage().toPixelMap()
        assertEquals(Color.White, pixels[pixels.width / 2, pixels.height * 2 / 3])
        savePreview("wallet-premium-list.png")
        val first = compose.onNodeWithText("Первая").fetchSemanticsNode().boundsInRoot
        val second = compose.onNodeWithText("Вторая").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue(first.bottom < second.top)
        assertEquals(first.left, second.left, 1f)
        compose.onNodeWithText("•••• 0123").assertIsDisplayed()
        compose.onNodeWithText("Первая").performClick()
        assertCodeDisplayed("QR, карта Первая")
        compose.onNodeWithText("00123").assertIsDisplayed()
        compose.onNodeWithText("Изменить").assertIsDisplayed()
        compose.onNodeWithText("Удалить").assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithText("00123").assertDoesNotExist()
    }

    @Test fun editingCanOverrideAutomaticBrandColor() {
        showCards()
        openMenu("Первая")
        compose.onNodeWithText("Изменить").performClick()
        compose.onNodeWithContentDescription("Фиолетовый").performClick()
        saveCard()
        compose.runOnIdle { assertEquals(2, cards.first().customColorIndex) }
        openMenu("Первая")
        compose.onNodeWithText("Изменить").performClick()
        compose.onNodeWithContentDescription("Авто").performClick()
        saveCard()
        compose.runOnIdle { assertEquals(null, cards.first().customColorIndex) }
    }

    @Test fun storeBadgeUsesBrandInitialInsteadOfUserPhoto() {
        val photo = java.io.File.createTempFile("logo-priority", ".png", compose.activity.cacheDir)
        val bitmap = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.MAGENTA)
        try {
            photo.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            cards = listOf(LoyaltyCard(storeName = "Магнит", number = "00123", photoUri = photo.toURI().toString()))
            showCards()
            compose.onNodeWithText("М", useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithContentDescription("Фото карты Магнит", useUnmergedTree = true).assertDoesNotExist()
        } finally { bitmap.recycle(); photo.delete() }
    }

    private fun openMenu(name: String) {
        compose.onNodeWithText(name).performClick()
    }

    private fun chooseStore(name: String) {
        compose.onNodeWithContentDescription("Выбор магазина").performClick()
        compose.onNodeWithText("Поиск магазина").performTextReplacement(name)
        if (name.trim() in com.example.mywallet.data.StoreCatalog) {
            compose.onNode(hasText(name.trim()) and androidx.compose.ui.test.hasClickAction() and !androidx.compose.ui.test.hasSetTextAction()).performClick()
        } else compose.onNodeWithText("Другой магазин").performClick()
    }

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

    private fun showCards(darkTheme: Boolean = true) {
        compose.runOnUiThread {
            compose.activity.setShowWhenLocked(true)
            compose.activity.setTurnScreenOn(true)
            compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        val captureOwner = manualCaptureOwner()
        val walletContext = compose.activity.withWalletLanguage()
        compose.setContent {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides captureOwner,
                androidx.compose.ui.platform.LocalContext provides walletContext,
                androidx.compose.ui.platform.LocalConfiguration provides walletContext.resources.configuration
            ) { MyWalletTheme(darkTheme = darkTheme) {
                CardsScreen(
                    cards = cards,
                    onAddCard = { cards = cards + it },
                    allCardOrder = allOrder,
                    favoriteCardOrder = favoriteOrder,
                    onReorderCards = { ids, favoritesOnly ->
                        if (favoritesOnly) favoriteOrder = ids else allOrder = ids
                    },
                    onEditCard = { edited -> cards = cards.map { if (it.id == edited.id) edited else it } },
                    onDeleteCard = { deleted -> cards = cards.filterNot { it.id == deleted.id } },
                    onRestoreCard = { restored, index ->
                        cards = cards.toMutableList().apply { add(index, restored) }
                    }
                )
            }
        } }
        compose.waitUntil(timeoutMillis = 5_000) {
            try {
                compose.onAllNodes(isRoot()).fetchSemanticsNodes().isNotEmpty()
            } catch (_: IllegalStateException) {
                false
            }
        }
    }

    private fun dragCardTo(source: String, target: String) {
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        val sourceBounds = compose.onNodeWithText(source).fetchSemanticsNode().boundsInRoot
        val targetBounds = compose.onNodeWithText(target).fetchSemanticsNode().boundsInRoot
        compose.onNodeWithText(source).performTouchInput {
            down(center)
            repeat(40) { moveBy(Offset.Zero, delayMillis = 16) }
            repeat(20) {
                moveBy(Offset((targetBounds.center.x - sourceBounds.center.x) / 20, (targetBounds.center.y - sourceBounds.center.y) / 20), delayMillis = 16)
            }
            advanceEventTime(100)
            up()
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
    }

    @Test fun swipesSwitchCategoriesAndStayInSyncWithTabs() {
        cards = original.mapIndexed { index, card -> card.copy(isFavorite = index == 0) }
        showCards()
        compose.onNodeWithTag("cardPages").performTouchInput { swipeLeft() }
        compose.onNodeWithText("Избранные").assertIsSelected()
        compose.onNodeWithText("Первая").assertIsDisplayed()
        compose.onNodeWithText("Вторая").assertDoesNotExist()
        compose.onNodeWithTag("cardPages").performTouchInput { swipeRight() }
        compose.onNodeWithText("Все карты").assertIsSelected()
        compose.onNodeWithText("Вторая").assertIsDisplayed()
        compose.onNodeWithText("Избранные").performClick()
        compose.onNodeWithTag("cardPages").performTouchInput { swipeRight() }
        compose.onNodeWithText("Все карты").assertIsSelected()
        compose.onNodeWithText("Вторая").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(emptyList<String>(), allOrder)
            assertEquals(emptyList<String>(), favoriteOrder)
        }
    }

    @Test fun swipesWorkWhenFavoritesOrWalletAreEmpty() {
        showCards()
        compose.onNodeWithTag("cardPages").performTouchInput { swipeLeft() }
        compose.onNodeWithText("В избранном пока нет карт").assertIsDisplayed()
        compose.onNodeWithTag("cardPages").performTouchInput { swipeRight() }
        compose.onNodeWithText("Вторая").assertIsDisplayed()
        compose.runOnIdle { cards = emptyList() }
        compose.onNodeWithTag("cardPages").performTouchInput { swipeLeft() }
        compose.onNodeWithText("Избранные").assertIsSelected()
        compose.onNodeWithText("Здесь будут твои карты").assertIsDisplayed()
        compose.onNodeWithTag("cardPages").performTouchInput { swipeRight() }
        compose.onNodeWithText("Все карты").assertIsSelected()
    }

    @Test fun longPressMovesCardsDownAndUp() {
        showCards()
        val imageBefore = compose.onNodeWithText("Первая").captureToImage().toPixelMap()
        val colorBefore = imageBefore[imageBefore.width / 2, imageBefore.height - 15]
        dragCardTo("Первая", "Вторая")
        val imageAfter = compose.onNodeWithText("Первая").captureToImage().toPixelMap()
        assertEquals(colorBefore, imageAfter[imageAfter.width / 2, imageAfter.height - 15])
        compose.runOnIdle { assertEquals(listOf(original[1], original[0], original[2]), cards.inCardOrder(allOrder)) }
        dragCardTo("Первая", "Вторая")
        compose.runOnIdle { assertEquals(original, cards.inCardOrder(allOrder)) }
        compose.onNodeWithText("Первая").performClick()
        assertCodeDisplayed("QR, карта Первая")
    }

    @Test fun longPressChangesOnlySelectedCategory() {
        cards = original.mapIndexed { index, card -> card.copy(isFavorite = index != 1) }
        val before = cards
        showCards()
        compose.onNodeWithText("Избранные").performClick()
        dragCardTo("Первая", "Третья")
        compose.runOnIdle {
            assertEquals(before, cards)
            assertEquals(listOf(before[2].id, before[0].id), favoriteOrder)
            assertEquals(emptyList<String>(), allOrder)
        }
        compose.onNodeWithText("Все карты").performClick()
        compose.onNodeWithText("Вторая").assertIsDisplayed()
        dragCardTo("Первая", "Вторая")
        compose.runOnIdle {
            assertEquals(listOf(before[1].id, before[0].id, before[2].id), allOrder)
            assertEquals(listOf(before[2].id, before[0].id), favoriteOrder)
        }
        compose.onNodeWithText("Избранные").performClick()
        val first = compose.onNodeWithText("Третья").fetchSemanticsNode().boundsInRoot.top
        val second = compose.onNodeWithText("Первая").fetchSemanticsNode().boundsInRoot.top
        val firstLeft = compose.onNodeWithText("Третья").fetchSemanticsNode().boundsInRoot.left
        val secondLeft = compose.onNodeWithText("Первая").fetchSemanticsNode().boundsInRoot.left
        org.junit.Assert.assertTrue(first < second || (first == second && firstLeft < secondLeft))
    }

    @Test fun deletionCanBeUndoneAtOriginalPosition() {
        showCards()
        openMenu("Вторая")
        compose.onNodeWithText("Удалить").performClick()
        compose.onNodeWithText("Вторая").assertDoesNotExist()
        compose.onNodeWithText("Карта «Вторая» удалена").assertIsDisplayed()
        compose.onNodeWithText("Отменить").performClick()
        compose.runOnIdle { assertEquals(original, cards) }
    }

    @Test fun searchFiltersAddedCardsAndCanBeCleared() {
        showCards()
        compose.onNodeWithText("Найти карту...").assertIsDisplayed()
        compose.onNodeWithText("Мои карты").assertIsDisplayed()
        compose.onNodeWithText("+  Добавить карту").assertIsDisplayed()
        compose.onNodeWithContentDescription("Поиск карт").performTextReplacement("вТоРаЯ")
        compose.onNodeWithText("Вторая").assertIsDisplayed()
        compose.onNodeWithText("Первая").assertDoesNotExist()
        compose.onNodeWithContentDescription("Поиск карт").performTextReplacement("00789")
        compose.onNodeWithText("Третья").assertIsDisplayed()
        compose.onNodeWithContentDescription("Поиск карт").performTextReplacement("Нет такой карты")
        compose.onNodeWithText("Карты не найдены").assertIsDisplayed()
        compose.onNodeWithContentDescription("Сбросить").performClick()
        compose.onNodeWithText("Первая").assertIsDisplayed()
        compose.onNodeWithText("Найти карту...").assertIsDisplayed()
    }

    @Test fun inlineSearchKeepsQueryAfterOpeningCardAndRespectsFavorites() {
        cards = original.mapIndexed { index, card -> card.copy(isFavorite = index == 0) }
        showCards()
        compose.onNodeWithText("Избранные").performClick()
        compose.onNodeWithContentDescription("Поиск карт").performTextReplacement("00456")
        compose.onNodeWithText("Карты не найдены").assertIsDisplayed()
        compose.onNodeWithText("Вторая").assertDoesNotExist()
        compose.onNodeWithText("Все карты").performClick()
        compose.onNodeWithText("Вторая").performClick()
        compose.onNodeWithTag("cardDetailsSheet").assertIsDisplayed()
        compose.onNode(hasText("Вторая") and hasAnyAncestor(hasTestTag("cardDetailsSheet"))).assertIsDisplayed()
        val headerTop = compose.onNodeWithTag("cardDetailsSheet").fetchSemanticsNode().boundsInRoot.top
        val density = compose.activity.resources.displayMetrics.density
        compose.onNode(isRoot() and androidx.compose.ui.test.hasAnyDescendant(hasTestTag("cardDetailsSheet"))).performTouchInput {
            swipe(Offset(centerX, headerTop - 24f * density), Offset(centerX, height - 1f), durationMillis = 350)
        }
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("cardDetailsSheet")).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithContentDescription("Поиск карт").assertTextContains("00456")
        compose.onNodeWithText("Вторая").assertIsDisplayed()
        compose.onNodeWithContentDescription("Сбросить").performClick()
        compose.onNodeWithText("Избранные").performClick()
        compose.onNodeWithText("Первая").assertIsDisplayed()
        compose.onNodeWithText("Вторая").assertDoesNotExist()
    }

    @Test fun systemBackClearsInlineSearchWithoutChangingCards() {
        showCards()
        compose.onNodeWithContentDescription("Поиск карт").performTextReplacement("Нет карты")
        compose.onNodeWithText("Карты не найдены").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Мои карты").assertIsDisplayed()
        compose.onNodeWithText("Найти карту...").assertIsDisplayed()
        compose.onNodeWithText("Первая").assertIsDisplayed()
        compose.runOnIdle { assertEquals(original, cards) }
    }

    @Test fun searchInEmptyWalletKeepsAddCardAvailable() {
        cards = emptyList()
        showCards()
        compose.onNodeWithContentDescription("Поиск карт").performTextReplacement("Магнит")
        compose.onNodeWithText("+  Добавить карту").assertIsDisplayed()
        compose.onNodeWithContentDescription("Сбросить").performClick()
        compose.onNodeWithText("Найти карту...").assertIsDisplayed()
    }

    @Test fun favoritesFilterAndCodeScreenToggleUseSameCard() {
        showCards()
        compose.onNodeWithContentDescription("В избранное: Первая").performClick()
        compose.runOnIdle { assertEquals(original[0].copy(isFavorite = true), cards[0]) }
        compose.onNodeWithText("Избранные").performClick()
        compose.onNodeWithText("Вторая").assertDoesNotExist()
        compose.onNodeWithText("Первая").performClick()
        compose.onNode(hasContentDescription("Убрать из избранного: Первая") and hasAnyAncestor(hasTestTag("cardDetailsSheet"))).performClick()
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithText("В избранном пока нет карт").assertIsDisplayed()
        compose.onNodeWithText("Все карты").performClick()
        compose.onNodeWithText("Первая").assertIsDisplayed()
        compose.runOnIdle { assertEquals(original, cards) }
    }

    @Test fun undoAfterSearchRestoresOriginalPositionAndFavorite() {
        cards = original.mapIndexed { index, card -> card.copy(isFavorite = index == 1) }
        val before = cards
        showCards()
        compose.onNodeWithContentDescription("Поиск карт").performTextReplacement("00456")
        openMenu("Вторая")
        compose.onNodeWithText("Удалить").performClick()
        compose.onNodeWithText("Отменить").performClick()
        compose.runOnIdle { assertEquals(before, cards) }
    }

    @Test fun storeSearchAcceptsYoAndCase() {
        showCards()
        compose.onNodeWithText("+  Добавить карту").performClick()
        compose.onNodeWithText("Поиск магазина").performTextReplacement("ПЯТЕРОЧКА")
        compose.onNodeWithText("Пятёрочка").assertIsDisplayed()
        compose.onNodeWithText("Магнит").assertDoesNotExist()
        compose.onNodeWithText("Пятёрочка").performClick()
        compose.onNodeWithContentDescription("Сканировать код").assertIsDisplayed()
    }

    @Test fun editingPreservesIdentityAndOpensUpdatedCode() {
        showCards()
        openMenu("Вторая")
        compose.onNodeWithText("Изменить").performClick()
        compose.onNodeWithContentDescription("Номер карты").performTextReplacement("000987")
        chooseStore("Изменённая")
        compose.onNodeWithText("Code 128").performClick()
        saveCard()
        compose.runOnIdle {
            assertEquals(original[1].copy(storeName = "Изменённая", number = "000987", codeFormat = CardCodeFormat.CODE_128), cards[1])
            assertEquals(original[0], cards[0])
            assertEquals(original[2], cards[2])
        }
        compose.onNodeWithText("Изменённая").performClick()
        assertCodeDisplayed("Code 128, карта Изменённая")
    }

    @Test fun invalidEditCannotBeSavedAndCancelKeepsOriginal() {
        showCards()
        openMenu("Вторая")
        compose.onNodeWithText("Изменить").performClick()
        compose.onNodeWithText("EAN-13").performClick()
        compose.onNodeWithText("Сохранить").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.runOnIdle { assertEquals(original, cards) }
    }

    @Test fun manualEntryIsAvailableAfterChoosingStoreAndPreservesCardNumber() {
        showCards()
        compose.onNodeWithText("+  Добавить карту").performClick()
        compose.onNodeWithText("Поиск магазина").performTextReplacement("Тестовый неизвестный")
        compose.onNodeWithText("Другой магазин").performClick()
        compose.onNodeWithContentDescription("Сканировать код").assertIsDisplayed()
        compose.onNodeWithTag("front_photo").assertDoesNotExist()
        compose.onNodeWithText("Сохранить").assertIsNotEnabled()
        chooseStore("Новая")
        compose.onNodeWithContentDescription("Номер карты").performTextReplacement("001234")
        compose.onNodeWithText("Code 128").performClick()
        saveCard()
        compose.runOnIdle {
            assertEquals("001234", cards.last().number)
            assertEquals(CardCodeFormat.CODE_128, cards.last().codeFormat)
            assertEquals("Новая", cards.last().storeName)
        }
    }
    @Test fun editingKeepsExistingPhotoWithoutPhotoControls() {
        cards = listOf(original.first().copy(photoUri = "file:///missing-photo.jpg"))
        val withPhoto = cards.first()
        showCards()
        openMenu("Первая")
        compose.onNodeWithText("Изменить").performClick()
        compose.onNodeWithText("Удалить фото").assertDoesNotExist()
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.runOnIdle { assertEquals(withPhoto, cards.first()) }
        openMenu("Первая")
        compose.onNodeWithText("Изменить").performClick()
        compose.onNodeWithContentDescription("Номер карты").performTextReplacement("000987")
        saveCard()
        compose.runOnIdle { assertEquals(withPhoto.copy(number = "000987"), cards.first()) }
    }

    private fun enterDuplicateCard() {
        compose.onNodeWithText("+  Добавить карту").performClick()
        compose.onNodeWithText("Поиск магазина").performTextReplacement("Тестовый неизвестный")
        compose.onNodeWithText("Другой магазин").performClick()
        chooseStore("  первая  ")
        compose.onNodeWithContentDescription("Номер карты").performTextReplacement("00123")
        compose.onNodeWithText("QR").performClick()
    }

    @Test fun duplicateAdditionRequiresConfirmationAndCanBeCancelled() {
        showCards()
        enterDuplicateCard()
        saveCard()
        compose.onNodeWithText("Такая карта уже есть").assertIsDisplayed()
        compose.runOnIdle { assertEquals(original, cards) }
        compose.onNodeWithText("Вернуться к карте").performClick()
        compose.onNodeWithText("Такая карта уже есть").assertDoesNotExist()
        compose.runOnIdle { assertEquals(original, cards) }
        saveCard()
        compose.onNodeWithText("Добавить ещё одну").performClick()
        compose.runOnIdle {
            assertEquals(original.size + 1, cards.size)
            assertEquals("00123", cards.last().number)
            assertEquals(CardCodeFormat.QR, cards.last().codeFormat)
        }
    }

    @Test fun sameStoreAndNumberWithAnotherFormatSaveWithoutWarning() {
        showCards()
        enterDuplicateCard()
        compose.onNodeWithText("Code 128").performClick()
        saveCard()
        compose.onNodeWithText("Такая карта уже есть").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(original.size + 1, cards.size)
            assertEquals(CardCodeFormat.CODE_128, cards.last().codeFormat)
        }
    }

    @Test fun editingToMatchAnotherCardRequiresConfirmation() {
        showCards()
        openMenu("Вторая")
        compose.onNodeWithText("Изменить").performClick()
        chooseStore("Первая")
        compose.onNodeWithContentDescription("Номер карты").performTextReplacement("00123")
        saveCard()
        compose.onNodeWithText("Такая карта уже есть").assertIsDisplayed()
        compose.runOnIdle { assertEquals(original, cards) }
        compose.onNodeWithText("Сохранить всё равно").performClick()
        compose.runOnIdle {
            assertEquals(original.size, cards.size)
            assertEquals(original[1].copy(storeName = "Первая", number = "00123"), cards[1])
        }
    }

}
