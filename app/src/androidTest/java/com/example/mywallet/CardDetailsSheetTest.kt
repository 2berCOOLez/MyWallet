package com.example.mywallet

import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.Lifecycle
import androidx.test.espresso.Espresso
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mywallet.code.CardCodeFormat
import com.example.mywallet.data.LoyaltyCard
import com.example.mywallet.ui.cards.CardDetailsSheet
import com.example.mywallet.ui.cards.WalletDetailsSheet
import com.example.mywallet.ui.theme.MyWalletTheme
import com.google.zxing.DecodeHintType
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@SdkSuppress(minSdkVersion = 29)
class CardDetailsSheetTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private var card by mutableStateOf(LoyaltyCard(storeName = "Магнит", number = "001234567890"))
    private var open by mutableStateOf(true)
    private var edits = 0
    private var deletes = 0

    private fun showCard(format: CardCodeFormat = CardCodeFormat.QR) {
        card = card.copy(codeFormat = format)
        compose.runOnUiThread {
            compose.activity.window.attributes = compose.activity.window.attributes.apply { screenBrightness = 0.35f }
            compose.activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        val context = compose.activity.withWalletLanguage()
        compose.setContent {
            CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides context.resources.configuration) {
                MyWalletTheme {
                    Text("Главный экран")
                    if (open) CardDetailsSheet(card, onDismiss = { open = false },
                        onToggleFavorite = { card = card.copy(isFavorite = !card.isFavorite) },
                        onEdit = { edits++ }, onDelete = { deletes++ })
                }
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("${format.label}, карта Магнит")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun qrIsReadableAndCopyKeepsLeadingZeros() {
        showCard()
        assertCodeDecodes()
        compose.onNodeWithContentDescription("Поделиться картой").assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithText("Назад").assertDoesNotExist()
        assertSingleLineAction("Изменить")
        assertSingleLineAction("Удалить")
        compose.onNodeWithText("Изменить").performClick()
        compose.onNodeWithText("Удалить").performClick()
        compose.runOnIdle { assertEquals(1, edits); assertEquals(1, deletes) }
        compose.onNodeWithContentDescription("Скопировать номер карты").performClick()
        compose.runOnIdle {
            val clipboard = compose.activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            assertEquals(card.number, clipboard.primaryClip!!.getItemAt(0).text.toString())
        }
    }

    @Test fun linearBarcodeKeepsItsAspectRatioAndRemainsReadable() {
        showCard(CardCodeFormat.CODE_128)
        assertCodeDecodes()
        val bounds = compose.onNodeWithContentDescription("Code 128, карта Магнит").fetchSemanticsNode().boundsInRoot
        assertEquals(3.2f, bounds.width / bounds.height, 0.03f)
    }

    @Test fun favoriteToggleUpdatesSameCardAndBackDismissesSheet() {
        showCard()
        compose.onNodeWithContentDescription("В избранное: Магнит").performClick()
        compose.onNodeWithContentDescription("Убрать из избранного: Магнит").assertIsOn()
        val favoriteBounds = compose.onNodeWithContentDescription("Убрать из избранного: Магнит").fetchSemanticsNode().boundsInRoot
        assertEquals(40f * compose.activity.resources.displayMetrics.density, favoriteBounds.width, 1f)
        assertEquals(favoriteBounds.width, favoriteBounds.height, 1f)
        compose.runOnIdle { assertTrue(card.isFavorite) }
        Espresso.pressBack()
        compose.onNodeWithTag("cardDetailsSheet").assertDoesNotExist()
        compose.runOnIdle { assertFalse(open) }
    }

    @Test fun dialogBrightnessRestoresAfterPauseAndDismiss() {
        showCard()
        var dialog: Window? = null
        compose.runOnIdle {
            dialog = WindowInspector.getGlobalWindowViews().firstNotNullOfOrNull { findDialogWindow(it) }
            assertNotNull("Sheet must own a dialog window", dialog)
            assertEquals(1f, dialog!!.attributes.screenBrightness, 0.001f)
            assertTrue(dialog!!.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0)
            assertEquals(0.35f, compose.activity.window.attributes.screenBrightness, 0.001f)
        }
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.onActivity {
            assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, dialog!!.attributes.screenBrightness, 0.001f)
        }
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.runOnIdle { assertEquals(1f, dialog!!.attributes.screenBrightness, 0.001f) }
        compose.runOnIdle { open = false }
        compose.onNodeWithTag("cardDetailsSheet").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, dialog!!.attributes.screenBrightness, 0.001f)
            assertEquals(0.35f, compose.activity.window.attributes.screenBrightness, 0.001f)
            assertEquals(0, dialog!!.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    @Test fun tappingScrimDismissesSheetWithoutBackButton() {
        showCard()
        val panel = compose.onNode(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.PaneTitle))
            .fetchSemanticsNode().boundsInRoot
        assertTrue(panel.top > 0f)
        compose.onNode(isRoot() and hasAnyDescendant(hasTestTag("cardDetailsSheet"))).performTouchInput {
            click(androidx.compose.ui.geometry.Offset(centerX, panel.top / 2f))
        }
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("cardDetailsSheet")).fetchSemanticsNodes().isEmpty() }
        compose.runOnIdle { assertFalse(open) }
    }

    @Test fun actionsFitNarrowSheetWithoutWrapping() {
        compose.setContent {
            MyWalletTheme {
                WalletDetailsSheet(storeName = "Очень длинное название магазина", number = "001234",
                    editLabel = "Изменить", deleteLabel = "Удалить", copyLabel = "Скопировать номер карты",
                    badgeLabel = "Магазин", customColorIndex = null,
                    favorite = false, favoriteLabel = "Избранное", onToggleFavorite = {},
                    onDismiss = {}, onEdit = {}, onDelete = {}, barcode = { Text("Код", modifier = it) },
                    modifier = Modifier.width(320.dp))
            }
        }
        assertSingleLineAction("Изменить")
        assertSingleLineAction("Удалить")
        val left = compose.onNodeWithText("Изменить").fetchSemanticsNode().boundsInRoot
        val right = compose.onNodeWithText("Удалить").fetchSemanticsNode().boundsInRoot
        assertEquals(left.top, right.top, 1f)
        assertEquals(left.width, right.width, 1f)
    }

    private fun assertSingleLineAction(label: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(label).assertIsDisplayed().performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.single().lineCount)
        assertFalse("[$label] size=${layouts.single().size}, constraints=${layouts.single().layoutInput.constraints}, " +
            "widthOverflow=${layouts.single().didOverflowWidth}, heightOverflow=${layouts.single().didOverflowHeight}, bottom=${layouts.single().getLineBottom(0)}",
            layouts.single().hasVisualOverflow)
    }

    private fun assertCodeDecodes() {
        compose.waitForIdle()

        compose.waitUntil(5_000) { readDisplayedCode() }
    }

    private fun readDisplayedCode(): Boolean {
        val bounds = compose.onNodeWithContentDescription("${card.codeFormat.label}, карта Магнит").fetchSemanticsNode().boundsInWindow
        val screenshot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val code = Bitmap.createBitmap(screenshot, bounds.left.toInt(), bounds.top.toInt(), bounds.width.toInt(), bounds.height.toInt())
        return try {
            val pixels = IntArray(code.width * code.height)
            code.getPixels(pixels, 0, code.width, 0, 0, code.width, code.height)
            val decoded = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(code.width, code.height, pixels))),
                mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(card.codeFormat.barcodeFormat), DecodeHintType.TRY_HARDER to true))
            val matches = decoded.text == card.number && decoded.barcodeFormat == card.codeFormat.barcodeFormat
            if (matches) java.io.File(compose.activity.cacheDir, "wallet-details-${card.codeFormat.name.lowercase()}.png").outputStream().use {
                screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            matches
        } catch (_: com.google.zxing.ReaderException) {
            false
        } finally { code.recycle(); screenshot.recycle() }
    }

    private fun findDialogWindow(view: View): Window? {
        if (view is DialogWindowProvider) return view.window
        if (view is ViewGroup) for (index in 0 until view.childCount) findDialogWindow(view.getChildAt(index))?.let { return it }
        return null
    }
}
