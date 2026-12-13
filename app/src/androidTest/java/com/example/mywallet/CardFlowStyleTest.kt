package com.example.mywallet

import android.app.Activity
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.mywallet.code.CardCodeFormat
import com.example.mywallet.data.LoyaltyCard
import com.example.mywallet.ui.cards.AddCardDialog
import com.example.mywallet.ui.cards.StorePickerDialog
import com.example.mywallet.ui.theme.MyWalletTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class CardFlowStyleTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun formKeepsSaveVisibleAndStoresColorFromSingleRow() {
        var saved: LoyaltyCard? = null
        val context = compose.activity.withWalletLanguage()
        compose.setContent {
            CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides context.resources.configuration,
                LocalActivityResultRegistryOwner provides compose.activity) {
                MyWalletTheme {
                    AddCardDialog(initialStore = "Магнит", cards = emptyList(), initialNumber = "123456",
                        initialFormat = CardCodeFormat.QR, onDismiss = {}, onBack = {}, onSave = { saved = it })
                }
            }
        }
        compose.onNodeWithText("Сохранить").assertIsDisplayed()
        val colors = listOf("Авто", "Красный", "Синий", "Фиолетовый", "Зелёный", "Оранжевый")
        val centers = colors.map { compose.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot.center.y }
        centers.forEach { assertEquals(centers.first(), it, 1f) }
        compose.onNodeWithContentDescription("Оранжевый").performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Номер карты").performTextReplacement("")
        compose.onNodeWithText("Сохранить").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithContentDescription("Номер карты").performTextReplacement("765432")
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Сохранить") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Сохранить").performClick()
        compose.runOnIdle {
            assertEquals("765432", saved?.number)
            assertEquals(4, saved?.customColorIndex)
        }
    }

    @Test fun storeSheetSearchFiltersAndSelectsStore() {
        var selected: String? = null
        val context = compose.activity.withWalletLanguage()
        compose.setContent {
            CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides context.resources.configuration) {
                MyWalletTheme { StorePickerDialog(onDismiss = {}, onSelect = { selected = it }) }
            }
        }
        compose.onNodeWithText("Поиск магазина").performTextReplacement("ПЯТЕРОЧКА")
        compose.onNodeWithText("Пятёрочка").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("Пятёрочка", selected) }
    }
    @Test fun pullingStoreListPastTopKeepsSheetAnchored() {
        val context = compose.activity.withWalletLanguage()
        compose.setContent {
            CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides context.resources.configuration) {
                MyWalletTheme { StorePickerDialog(onDismiss = {}, onSelect = {}) }
            }
        }
        val header = compose.onNodeWithText("Выбор магазина")
        val top = header.fetchSemanticsNode().boundsInRoot.top
        val list = compose.onNode(hasScrollToIndexAction())
        list.performTouchInput {
            down(center)
            repeat(8) { moveBy(androidx.compose.ui.geometry.Offset(0f, height * 0.035f)) }
        }
        try {
            assertEquals("Dragging past the list boundary must not move the sheet header",
                top, header.fetchSemanticsNode().boundsInRoot.top, 1f)
        } finally { list.performTouchInput { up() } }
        header.assertIsDisplayed()
        compose.onNodeWithText("Отмена").assertIsDisplayed()
    }

    @Test fun repeatedFlingsPastBothStoreListEndsKeepSheetAnchored() {
        val context = compose.activity.withWalletLanguage()
        compose.setContent {
            CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides context.resources.configuration) {
                MyWalletTheme { StorePickerDialog(onDismiss = {}, onSelect = {}) }
            }
        }
        val header = compose.onNodeWithText("Выбор магазина")
        val top = header.fetchSemanticsNode().boundsInRoot.top
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(com.example.mywallet.data.StoreCatalog.size)
        repeat(4) {
            list.performTouchInput { swipeUp(durationMillis = 120) }
            assertEquals(top, header.fetchSemanticsNode().boundsInRoot.top, 1f)
        }
        compose.onNodeWithText("Другой магазин").assertIsDisplayed()
        list.performScrollToIndex(0)
        repeat(4) {
            list.performTouchInput { swipeDown(durationMillis = 120) }
            assertEquals(top, header.fetchSemanticsNode().boundsInRoot.top, 1f)
        }
        compose.onNodeWithText("Пятёрочка").assertIsDisplayed()
        compose.onNodeWithText("Отмена").assertIsDisplayed()
    }

    @Test fun compactFormHasNoScrollableBodyAndKeepsActionsVisible() {
        showEditor()
        compose.onNodeWithTag("cardEditorContent").assert(!hasScrollAction())
        compose.onNodeWithTag("selectedStoreName").assertIsDisplayed().assert(!hasSetTextAction())
        compose.onNodeWithText("Добавление карты").assertIsDisplayed()
        val logo = compose.onNodeWithTag("liveStoreBadge").fetchSemanticsNode().boundsInRoot
        val name = compose.onNodeWithTag("selectedStoreName").fetchSemanticsNode().boundsInRoot
        val number = compose.onNodeWithContentDescription("Номер карты").fetchSemanticsNode().boundsInRoot
        assertEquals(logo.center.x, name.center.x, 1f)
        assertTrue(number.top > name.bottom)
        assertEquals(92f * compose.activity.resources.displayMetrics.density, logo.width, 1f)
        compose.onNodeWithContentDescription("Номер карты").assertIsDisplayed()
        listOf("QR", "Code 128", "EAN-13", "Ещё", "Сохранить").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        compose.onNodeWithTag("front_photo").assertDoesNotExist()
        compose.onNodeWithText("Фото карты").assertDoesNotExist()
        compose.onNodeWithText("Удалить фото").assertDoesNotExist()
        compose.onNodeWithText("Сканировать код").assertDoesNotExist()
        compose.onNodeWithContentDescription("Сканировать код").assertIsDisplayed()
        compose.onNodeWithContentDescription("Выбор магазина").assertIsDisplayed()
    }

    @Test fun selectedStoreUpdatesCenteredBadgeAndKeepsManualColorUntilAuto() {
        showEditor()
        compose.onNodeWithTag("selectedStoreName").assertTextContains("Магнит").assert(!hasSetTextAction())
        chooseStore("Лента")
        compose.onNodeWithTag("selectedStoreName").assertTextContains("Лента")
        compose.onNodeWithTag("liveStoreBadge").assertContentDescriptionEquals("Значок магазина Лента")
        compose.onNode(hasText("Л") and hasAnyAncestor(hasTestTag("liveStoreBadge")), useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Синий").performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Авто").assertIsNotSelected()
        chooseStore("Магнит")
        compose.onNodeWithContentDescription("Синий").assertIsSelected()
        compose.onNodeWithTag("liveStoreBadge").assertContentDescriptionEquals("Значок магазина Магнит")
        compose.onNodeWithContentDescription("Авто").performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Синий").assertIsNotSelected()
    }

    @Test fun customStoreNameIsChosenInCatalogAndUsesInitialFallback() {
        showEditor()
        chooseStore("Моя кофейня")
        compose.onNodeWithTag("selectedStoreName").assertTextContains("Моя кофейня").assert(!hasSetTextAction())
        compose.onNodeWithTag("liveStoreBadge").assertContentDescriptionEquals("Значок магазина Моя кофейня")
        compose.onNode(hasText("М") and hasAnyAncestor(hasTestTag("liveStoreBadge")), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun inlineScannerUpdatesNumberAndFormatWithoutAttachingPhotos() {
        var saved: LoyaltyCard? = null
        val owner = resultOwner { intent ->
            assertFalse(intent.getBooleanExtra(com.example.mywallet.ui.cards.CardScannerActivity.ALLOW_GALLERY, true))
            Intent().putExtra("SCAN_RESULT", "001234").putExtra("SCAN_RESULT_FORMAT", "CODE_128")
        }
        showEditor(owner = owner, onSave = { saved = it })
        compose.onNodeWithContentDescription("Сканировать код").performClick()
        compose.onNodeWithContentDescription("Номер карты").assertTextContains("001234")
        compose.onNodeWithText("Code 128").assertIsSelected()
        save()
        compose.runOnIdle {
            assertEquals("001234", saved?.number)
            assertEquals(CardCodeFormat.CODE_128, saved?.codeFormat)
            assertNull(saved?.photoUri)
            assertNull(saved?.backPhotoUri)
        }
    }

    @Test fun moreFormatsAndDefaultQrCanBeSaved() {
        var saved: LoyaltyCard? = null
        showEditor(onSave = { saved = it })
        compose.onNodeWithText("QR").assertIsSelected()
        compose.onNodeWithContentDescription("Номер карты").performTextReplacement("96385074")
        compose.onNodeWithText("Ещё").performClick()
        compose.onNodeWithText("EAN-8").performClick()
        compose.onNodeWithText("Ещё").assertIsSelected()
        save()
        compose.runOnIdle { assertEquals(CardCodeFormat.EAN_8, saved?.codeFormat) }
    }

    @Test fun editingPreservesExistingAttachmentsWithoutPhotoControls() {
        val existing = LoyaltyCard(storeName = "Магнит", number = "123456", photoUri = "file:///old-front.jpg",
            backPhotoUri = "file:///old-back.jpg", customColorIndex = 5)
        var saved: LoyaltyCard? = null
        showEditor(existing = existing, onSave = { saved = it })
        compose.onNodeWithContentDescription("Графитовый").assertIsSelected()
        compose.onNodeWithText("Фото карты").assertDoesNotExist()
        compose.onNodeWithText("Удалить фото").assertDoesNotExist()
        compose.onNodeWithContentDescription("Номер карты").performTextReplacement("000987")
        save()
        compose.runOnIdle { assertEquals(existing.copy(number = "000987"), saved) }
    }

    @Test fun capturedDraftPhotosAreDiscardedAfterSavingCodeOnlyCard() {
        val context = compose.activity.withWalletLanguage()
        val directory = java.io.File(context.filesDir, "card_photos").apply { mkdirs() }
        val front = java.io.File.createTempFile("compact-front-", ".jpg", directory)
        val back = java.io.File.createTempFile("compact-back-", ".jpg", directory)
        val draft = com.example.mywallet.ui.cards.CardCaptureResult(
            android.net.Uri.fromFile(front).toString(), android.net.Uri.fromFile(back).toString(), manualEntry = true)
        var saved: LoyaltyCard? = null
        try {
            val owner = resultOwner { draft.toIntent() }
            compose.setContent {
                CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides context.resources.configuration,
                    LocalActivityResultRegistryOwner provides owner) {
                    MyWalletTheme { com.example.mywallet.ui.cards.CardsScreen(cards = emptyList(), onAddCard = { saved = it }) }
                }
            }
            compose.onNodeWithText("+  Добавить карту").performClick()
            compose.onNodeWithText("Поиск магазина").performTextReplacement("магни")
            compose.onNodeWithText("Магнит").performClick()
            compose.onNodeWithContentDescription("Номер карты").performTextReplacement("001234")
            save()
            compose.waitUntil(5_000) { !front.exists() && !back.exists() }
            compose.runOnIdle {
                assertNotNull(saved)
                assertNull(saved?.photoUri)
                assertNull(saved?.backPhotoUri)
            }
        } finally { front.delete(); back.delete() }
    }

    private fun chooseStore(name: String) {
        compose.onNodeWithContentDescription("Выбор магазина").performClick()
        compose.onNodeWithText("Поиск магазина").performTextReplacement(name)
        if (name in com.example.mywallet.data.StoreCatalog) {
            compose.onNode(hasText(name) and hasClickAction() and !hasSetTextAction()).performClick()
        } else compose.onNodeWithText("Другой магазин").performClick()
    }

    private fun save() {
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Сохранить") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Сохранить").performClick()
    }

    private fun showEditor(existing: LoyaltyCard? = null, owner: ActivityResultRegistryOwner? = null, onSave: (LoyaltyCard) -> Unit = {}) {
        val context = compose.activity.withWalletLanguage()
        compose.setContent {
            val registryOwner = owner ?: LocalActivityResultRegistryOwner.current!!
            CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides context.resources.configuration,
                LocalActivityResultRegistryOwner provides registryOwner) {
                MyWalletTheme { AddCardDialog(initialStore = existing?.storeName ?: "Магнит", cards = emptyList(),
                    existingCard = existing, onDismiss = {}, onBack = {}, onSave = onSave) }
            }
        }
    }

    private fun resultOwner(result: (Intent) -> Intent): ActivityResultRegistryOwner = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                dispatchResult(requestCode, Activity.RESULT_OK, result(contract.createIntent(compose.activity, input)))
            }
        }
    }
}
