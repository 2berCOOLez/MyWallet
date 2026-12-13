package com.example.mywallet

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.camera.view.PreviewView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mywallet.data.CardPhotoStorage
import com.example.mywallet.ui.cards.CardCaptureActivity
import com.example.mywallet.ui.cards.CardCaptureContract
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class CardCaptureActivityTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun grantCamera() {
        ParcelFileDescriptor.AutoCloseInputStream(InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("pm grant ${context.packageName} ${Manifest.permission.CAMERA}")).use { it.readBytes() }
    }
    private fun awaitPreview(scenario: ActivityScenario<CardCaptureActivity>) {
        compose.waitForIdle()
        val started = CountDownLatch(1)
        scenario.onActivity { activity ->
            activity.findViewById<PreviewView>(R.id.capture_camera_preview).previewStreamState.observe(activity) {
                if (it == PreviewView.StreamState.STREAMING) started.countDown()
            }
        }
        assertTrue("Camera must open without a store picker", started.await(15, TimeUnit.SECONDS))
    }
    private fun awaitBackStep(scenario: ActivityScenario<CardCaptureActivity>) {
        compose.waitUntil(15_000) {
            compose.onAllNodes(hasText(context.withWalletLanguage().getString(R.string.capture_step_back)))
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun capturesBothSidesAndKeepsFrontAfterRecreation() {
        grantCamera()
        ActivityScenario.launchActivityForResult<CardCaptureActivity>(Intent(context, CardCaptureActivity::class.java)).use { scenario ->
            awaitPreview(scenario)
            compose.onNodeWithText(context.withWalletLanguage().getString(R.string.capture_take_front)).performClick()
            awaitBackStep(scenario)
            scenario.recreate()
            awaitPreview(scenario)
            awaitBackStep(scenario)
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            awaitPreview(scenario)
            compose.onNodeWithText(context.withWalletLanguage().getString(R.string.capture_take_back)).performClick()
            val result = scenario.result
            assertEquals(Activity.RESULT_OK, result.resultCode)
            val draft = requireNotNull(CardCaptureContract().parseResult(result.resultCode, result.resultData))
            try {
                assertNotNull(draft.frontPhotoUri)
                assertNotNull(draft.backPhotoUri)
                assertNotEquals(draft.frontPhotoUri, draft.backPhotoUri)
                for (uri in listOfNotNull(draft.frontPhotoUri, draft.backPhotoUri)) {
                    val bitmap = requireNotNull(CardPhotoStorage.load(context, Uri.parse(uri)))
                    assertTrue(bitmap.width > 0)
                    bitmap.recycle()
                }
            } finally { CardPhotoStorage.discardDraft(context, listOfNotNull(draft.frontPhotoUri, draft.backPhotoUri)) }
        }
    }

    @Test fun cancellingAfterFrontDoesNotLeaveDraftPhotos() {
        grantCamera()
        val directory = File(context.filesDir, "card_photos")
        val before = directory.listFiles().orEmpty().map { it.name }.toSet()
        ActivityScenario.launchActivityForResult<CardCaptureActivity>(Intent(context, CardCaptureActivity::class.java)).use { scenario ->
            awaitPreview(scenario)
            compose.onNodeWithText(context.withWalletLanguage().getString(R.string.capture_take_front)).performClick()
            awaitBackStep(scenario)
            compose.onNodeWithContentDescription(context.withWalletLanguage().getString(R.string.scanner_back)).performClick()
            compose.onNodeWithContentDescription(context.withWalletLanguage().getString(R.string.scanner_back)).performClick()
            assertEquals(Activity.RESULT_CANCELED, scenario.result.resultCode)
        }
        val deadline = System.currentTimeMillis() + 5_000
        do {
            if (directory.listFiles().orEmpty().all { it.name in before }) return
            Thread.sleep(100)
        } while (System.currentTimeMillis() < deadline)
        fail("Cancelled captures must be deleted")
    }
}
