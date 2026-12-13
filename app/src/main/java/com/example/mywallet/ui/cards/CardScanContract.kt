package com.example.mywallet.ui.cards

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract

internal data class CardScanResult(
    val value: String? = null,
    val formatName: String? = null,
    val selectGallery: Boolean = false,
    val manualEntry: Boolean = false,
    val permissionDenied: Boolean = false
)

internal class CardScanContract(private val allowGallery: Boolean = true) : ActivityResultContract<Unit, CardScanResult>() {
    override fun createIntent(context: Context, input: Unit) = Intent(context, CardScannerActivity::class.java)
        .putExtra(CardScannerActivity.ALLOW_GALLERY, allowGallery)

    override fun parseResult(resultCode: Int, intent: Intent?) = CardScanResult(
        value = intent?.getStringExtra("SCAN_RESULT").takeIf { resultCode == Activity.RESULT_OK },
        formatName = intent?.getStringExtra("SCAN_RESULT_FORMAT"),
        selectGallery = intent?.getBooleanExtra(CardScannerActivity.SELECT_GALLERY, false) == true,
        manualEntry = intent?.getBooleanExtra(CardScannerActivity.MANUAL_ENTRY, false) == true,
        permissionDenied = intent?.getBooleanExtra("MISSING_CAMERA_PERMISSION", false) == true
    )
}
