package com.example.mywallet.ui.cards

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.example.mywallet.code.CardCodeFormat
import com.example.mywallet.code.ScannedCardCode
import java.io.Serializable

internal data class CardCaptureResult(
    val frontPhotoUri: String? = null,
    val backPhotoUri: String? = null,
    val storeName: String? = null,
    val codes: List<ScannedCardCode> = emptyList(),
    val manualEntry: Boolean = false
) : Serializable {
    fun toIntent() = Intent().apply {
        putExtra("front_photo", frontPhotoUri)
        putExtra("back_photo", backPhotoUri)
        putExtra("store_name", storeName)
        putStringArrayListExtra("code_values", ArrayList(codes.map { it.value }))
        putStringArrayListExtra("code_formats", ArrayList(codes.map { it.format.name }))
        putExtra("manual_entry", manualEntry)
    }
}

internal class CardCaptureContract : ActivityResultContract<Unit, CardCaptureResult?>() {
    override fun createIntent(context: Context, input: Unit) = Intent(context, CardCaptureActivity::class.java)

    override fun parseResult(resultCode: Int, intent: Intent?): CardCaptureResult? {
        if (resultCode != Activity.RESULT_OK || intent == null) return null
        val values = intent.getStringArrayListExtra("code_values").orEmpty()
        val formats = intent.getStringArrayListExtra("code_formats").orEmpty()
        return CardCaptureResult(
            frontPhotoUri = intent.getStringExtra("front_photo"),
            backPhotoUri = intent.getStringExtra("back_photo"),
            storeName = intent.getStringExtra("store_name"),
            codes = values.mapIndexedNotNull { index, value ->
                CardCodeFormat.entries.firstOrNull { it.name == formats.getOrNull(index) }
                    ?.let { ScannedCardCode(value, it) }
            }.distinct(),
            manualEntry = intent.getBooleanExtra("manual_entry", false)
        )
    }
}
