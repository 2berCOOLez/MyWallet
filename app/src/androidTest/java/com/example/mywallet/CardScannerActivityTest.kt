package com.example.mywallet

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.ParcelFileDescriptor
import androidx.camera.view.PreviewView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import org.junit.Rule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mywallet.ui.cards.CardScannerActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class CardScannerActivityTest {
    @get:Rule val compose = createEmptyComposeRule()
    @Test fun cameraRestartsAfterPausingAndManualButtonReturnsToEntryForm() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        ParcelFileDescriptor.AutoCloseInputStream(
            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(
                "pm grant ${context.packageName} ${Manifest.permission.CAMERA}")
        ).use { it.readBytes() }
        val intent = Intent(context, CardScannerActivity::class.java)
        ActivityScenario.launchActivityForResult<CardScannerActivity>(intent).use { scenario ->
            awaitPreview(scenario)
            repeat(3) {
                scenario.moveToState(Lifecycle.State.CREATED)
                scenario.moveToState(Lifecycle.State.RESUMED)
                awaitPreview(scenario)
            }
            compose.onNodeWithText(context.withWalletLanguage().getString(R.string.scanner_manual)).assertIsDisplayed()
            compose.onNodeWithText(context.withWalletLanguage().getString(R.string.scanner_gallery)).assertIsDisplayed()
            compose.onNodeWithText(context.withWalletLanguage().getString(R.string.scanner_manual)).performClick()
            assertEquals(Activity.RESULT_CANCELED, scenario.result.resultCode)
            assertTrue(scenario.result.resultData.getBooleanExtra(CardScannerActivity.MANUAL_ENTRY, false))
        }
    }

    private fun awaitPreview(scenario: ActivityScenario<CardScannerActivity>) {
        compose.waitForIdle()
        val started = CountDownLatch(1)
        scenario.onActivity { activity ->
            val preview = activity.findViewById<PreviewView>(R.id.scanner_camera_preview)
            preview.previewStreamState.observe(activity) { state ->
                if (state == PreviewView.StreamState.STREAMING) started.countDown()
            }
        }
        assertTrue("CameraX preview must start", started.await(15, TimeUnit.SECONDS))
    }
}
