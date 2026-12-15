package com.example.mywallet

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mywallet.code.CardCodeFormat
import com.example.mywallet.data.LoyaltyCard
import com.example.mywallet.ui.cards.createCardShareIntent
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.*
import org.junit.Test

class CardSharingTest {
    @Suppress("DEPRECATION")
    @Test fun exportedImageDecodesAndHasTemporaryReadPermission() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        for (format in listOf(CardCodeFormat.QR, CardCodeFormat.CODE_128)) {
            val card = LoyaltyCard(storeName = "Магнит", number = "001234567890", codeFormat = format)
            val intent = createCardShareIntent(context, card)
            assertEquals(Intent.ACTION_SEND, intent.action)
            assertEquals("image/png", intent.type)
            assertEquals("Магнит\n001234567890", intent.getStringExtra(Intent.EXTRA_TEXT))
            assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            val uri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)!!
            assertEquals("content", uri.scheme)
            assertEquals(uri, intent.clipData!!.getItemAt(0).uri)
            val bitmap = context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) }!!
            try {
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                val decoded = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(
                    RGBLuminanceSource(bitmap.width, bitmap.height, pixels))))
                assertEquals(card.number, decoded.text)
                assertEquals(format.barcodeFormat, decoded.barcodeFormat)
            } finally {
                bitmap.recycle()
            }
        }
    }
}
