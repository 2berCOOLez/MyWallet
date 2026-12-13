package com.example.mywallet

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.example.mywallet.code.CardCodeEncoder
import com.example.mywallet.code.CardCodeFormat
import com.example.mywallet.code.CardPhotoScanner
import com.example.mywallet.code.ScannedCardCode
import com.example.mywallet.data.LoyaltyCard
import com.example.mywallet.ui.cards.*
import com.example.mywallet.ui.theme.MyWalletTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class CardScanningTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private var saved: LoyaltyCard? = null
    private var launches = 0
    private val code = ScannedCardCode(" 001234 ", CardCodeFormat.QR)
    private val draft = CardCaptureResult("file:///front.jpg", "file:///back.jpg", "Магнит", listOf(code))

    private fun show(result: CardCaptureResult?, cards: List<LoyaltyCard> = emptyList(), restore: StateRestorationTester? = null,
        cancelled: Boolean = false) {
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I,
                options: ActivityOptionsCompat?) {
                assertTrue("Add must launch the two-side camera", contract is CardCaptureContract)
                assertEquals(CardCaptureActivity::class.java.name, contract.createIntent(compose.activity, input).component?.className)
                launches++
                if (result != null || cancelled) dispatchResult(requestCode,
                    if (cancelled) Activity.RESULT_CANCELED else Activity.RESULT_OK, result?.toIntent())
            }
        }
        val owner = object : ActivityResultRegistryOwner { override val activityResultRegistry = registry }
        val content: @androidx.compose.runtime.Composable () -> Unit = {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                MyWalletTheme { CardsScreen(cards, onAddCard = { saved = it }) }
            }
        }
        if (restore != null) restore.setContent(content) else compose.setContent(content)
        compose.onNodeWithText("+  Добавить карту").performClick()
    }

    private fun saveForm() {
        try {
            compose.waitUntil(5_000) { compose.onAllNodes(hasText("Сохранить") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        } catch (error: Throwable) {
            val screenshot = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            val context = ApplicationProvider.getApplicationContext<android.content.Context>()
            try { File(context.getExternalFilesDir(null), "capture-test-failure.png").outputStream().use {
                screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
            } } finally { screenshot.recycle() }
            throw AssertionError(compose.onAllNodes(isRoot()).printToString(), error)
        }
        compose.onNodeWithText("Сохранить").performClick()
    }

    @Test fun addOpensCameraImmediatelyWithoutStorePickerOrForm() {
        show(null)
        assertEquals(1, launches)
        compose.onNodeWithText("Поиск магазина").assertDoesNotExist()
        compose.onNodeWithText("Номер карты").assertDoesNotExist()
        assertNull(saved)
    }

    @Test fun recognizedStoreIsAlwaysConfirmedBeforeAdding() {
        show(draft)
        compose.onNodeWithText("Это карта магазина «Магнит», верно?").assertIsDisplayed()
        assertNull(saved)
        compose.onNodeWithText("Да").performClick()
        compose.waitUntil(5_000) { saved != null }
        assertEquals("Магнит", saved?.storeName)
        assertEquals(code.value, saved?.number)
        assertEquals(code.format, saved?.codeFormat)
        assertEquals(draft.frontPhotoUri, saved?.photoUri)
        assertEquals(draft.backPhotoUri, saved?.backPhotoUri)
        compose.onNodeWithText("Сохранить").assertDoesNotExist()
    }

    @Test fun printedNameOutsideCatalogIsConfirmedAndSavedAsCardName() {
        show(draft.copy(storeName = "РОМАШКА"))
        compose.onNodeWithText("Да").performClick()
        compose.waitUntil(5_000) { saved != null }
        assertEquals("РОМАШКА", saved?.storeName)
        assertEquals(code.value, saved?.number)
        assertEquals(draft.frontPhotoUri, saved?.photoUri)
    }

    @Test fun noOpensStoreListAndSelectedStoreReplacesPrediction() {
        show(draft)
        compose.onNodeWithText("Нет").performClick()
        compose.onNodeWithText("Поиск магазина").performTextReplacement("Перекрёсток")
        compose.onNode(hasText("Перекрёсток") and !hasSetTextAction()).performClick()
        compose.waitUntil(5_000) { saved != null }
        assertEquals("Перекрёсток", saved?.storeName)
        assertEquals(code.value, saved?.number)
    }

    @Test fun noAllowsOtherStoreWithoutRepeatingRejectedSuggestion() {
        show(draft)
        compose.onNodeWithText("Нет").performClick()
        compose.onNodeWithText("Поиск магазина").performTextReplacement("Неизвестный")
        compose.onNodeWithText("Другой магазин").performClick()
        compose.onNodeWithText("Название магазина").performScrollTo().performTextReplacement("Мой магазин")
        compose.onNodeWithText("На фото другой магазин").assertDoesNotExist()
        saveForm()
        assertEquals("Мой магазин", saved?.storeName)
        assertEquals(code.value, saved?.number)
        assertEquals(draft.backPhotoUri, saved?.backPhotoUri)
    }

    @Test fun unknownStoreGoesDirectlyToListIncludingOtherStore() {
        show(draft.copy(storeName = null))
        compose.onNodeWithText("Не удалось уверенно определить", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Да").assertDoesNotExist()
        compose.onNodeWithText("Поиск магазина").performTextReplacement("Лента")
        compose.onNode(hasText("Лента") and !hasSetTextAction()).performClick()
        compose.waitUntil(5_000) { saved != null }
        assertEquals("Лента", saved?.storeName)
    }

    @Test fun cancellationNeverAddsCardOrShowsPicker() {
        show(null, cancelled = true)
        compose.onNodeWithText("+  Добавить карту").assertIsDisplayed()
        compose.onNodeWithText("Поиск магазина").assertDoesNotExist()
        assertNull(saved)
    }

    @Test fun unreadableCodeOpensFormAfterYesWithoutInventingNumber() {
        show(draft.copy(codes = emptyList()))
        compose.onNodeWithText("Да").performClick()
        compose.onNodeWithText("Номер карты").performScrollTo().assertTextContains("")
        compose.onNodeWithText("Сохранить").assertIsNotEnabled()
        compose.onNodeWithText("Номер карты").performTextReplacement("000456")
        compose.onNodeWithText("Code 128").performScrollTo().performClick()
        saveForm()
        assertEquals("000456", saved?.number)
        assertEquals("Магнит", saved?.storeName)
    }

    @Test fun multipleCodesRequireChoiceAfterStoreConfirmation() {
        val other = ScannedCardCode("009999", CardCodeFormat.CODE_128)
        show(draft.copy(codes = listOf(code, other)))
        compose.onNodeWithText("Выбери код карты").assertDoesNotExist()
        compose.onNodeWithText("Да").performClick()
        compose.onNodeWithText("Code 128: 009999").performClick()
        saveForm()
        assertEquals("009999", saved?.number)
        assertEquals(CardCodeFormat.CODE_128, saved?.codeFormat)
    }

    @Test fun duplicateDoesNotBypassExistingConfirmation() {
        show(draft, listOf(LoyaltyCard(storeName = "Магнит", number = code.value, codeFormat = code.format)))
        compose.onNodeWithText("Да").performClick()
        compose.onNodeWithText("Номер карты").performScrollTo().assertIsDisplayed()
        assertNull(saved)
        saveForm()
        compose.onNodeWithText("Такая карта уже есть").assertIsDisplayed()
        compose.onNodeWithText("Добавить ещё одну").performClick()
        assertEquals(code.value, saved?.number)
    }

    @Test fun pendingConfirmationSurvivesActivityStateRestoration() {
        val restoration = StateRestorationTester(compose)
        show(draft, restore = restoration)
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Это карта магазина «Магнит», верно?").assertIsDisplayed()
        assertEquals(1, launches)
        compose.onNodeWithText("Да").performClick()
        compose.waitUntil(5_000) { saved != null }
        assertEquals(draft.backPhotoUri, saved?.backPhotoUri)
    }

    private fun photo(format: CardCodeFormat, value: String): File {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val matrix = CardCodeEncoder.encode(value, format)
        val bitmap = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(IntArray(matrix.width * matrix.height) {
            if (matrix[it % matrix.width, it / matrix.width]) Color.BLACK else Color.WHITE
        }, 0, matrix.width, 0, 0, matrix.width, matrix.height)
        return File.createTempFile("scan-test", ".png", context.cacheDir).also { file ->
            try { file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            finally { bitmap.recycle() }
        }
    }

    @Test fun decoderPreservesNumbersAndAllSupportedFormats() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val values = mapOf(CardCodeFormat.QR to "  Карта №00123 ", CardCodeFormat.CODE_128 to "001234567890",
            CardCodeFormat.EAN_13 to "5901234123457", CardCodeFormat.EAN_8 to "96385074", CardCodeFormat.UPC_A to "042100005264",
            CardCodeFormat.UPC_E to "04252614", CardCodeFormat.CODE_39 to "00123", CardCodeFormat.CODE_93 to "00123",
            CardCodeFormat.ITF to "001234", CardCodeFormat.CODABAR to "A00123B")
        values.forEach { (format, value) ->
            val file = photo(format, value)
            try { assertEquals(ScannedCardCode(value, format), CardPhotoScanner.scan(context, Uri.fromFile(file))) }
            finally { file.delete() }
        }
    }
}
