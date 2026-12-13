package com.example.mywallet

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.mywallet.code.CardCodeEncoder
import com.example.mywallet.code.CardCodeFormat
import com.example.mywallet.code.CardPhotoScanner
import com.example.mywallet.code.StoreTextRecognition
import com.example.mywallet.data.StoreCatalog
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class StoreTextRecognitionTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun card(vararg lines: String): Bitmap {
        val bitmap = Bitmap.createBitmap(1400, 800, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textSize = 82f
        }
        Canvas(bitmap).apply {
            lines.forEachIndexed { index, text ->
                paint.textSize = 82f
                if (paint.measureText(text) > 1240f) paint.textSize *= 1240f / paint.measureText(text)
                drawText(text, 80f, 180f + index * 140f, paint)
            }
        }
        return bitmap
    }

    @Test fun bundledRussianAndLatinModelsRecognizeCatalogNames() {
        val failures = mutableListOf<String>()
        for (store in StoreCatalog) {
            val bitmap = card(store.uppercase(), "КАРТА ПОКУПАТЕЛЯ")
            try {
                val result = StoreTextRecognition.recognize(context, bitmap)
                if (result != store) {
                    val tess = com.googlecode.tesseract.android.TessBaseAPI()
                    try {
                        tess.init(File(context.noBackupFilesDir, "store_ocr_4_1_0").absolutePath,
                            "rus+eng", com.googlecode.tesseract.android.TessBaseAPI.OEM_LSTM_ONLY,
                            mapOf("user_words_file" to File(context.noBackupFilesDir, "store_ocr_4_1_0/store-words.txt").absolutePath))
                        tess.pageSegMode = com.googlecode.tesseract.android.TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT
                        tess.setImage(bitmap)
                        failures += "$store -> $result; OCR=${tess.getUTF8Text()}; confidences=${tess.wordConfidences().joinToString()}"
                    } finally { tess.recycle() }
                }
            } finally { bitmap.recycle() }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun unknownBrandIsReadFromProminentHeading() {
        val bitmap = Bitmap.createBitmap(1400, 800, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textSize = 100f
        }
        Canvas(bitmap).apply {
            drawText("РОМАШКА", 80f, 180f, paint)
            paint.textSize = 36f
            drawText("КАРТА ПОКУПАТЕЛЯ", 80f, 320f, paint)
            drawText("001234567890", 80f, 500f, paint)
        }
        try { assertEquals("РОМАШКА", StoreTextRecognition.recognize(context, bitmap)) }
        finally { bitmap.recycle() }
    }

    @Test fun rotatedPhotoAndPrintedWebsiteAreRecognized() {
        val bitmap = card("CLUB CARD", "www.5ka.ru")
        try {
            for (degrees in listOf(0f, 90f, 180f, 270f)) {
                val rotated = if (degrees == 0f) bitmap else Bitmap.createBitmap(bitmap, 0, 0,
                    bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
                try {
                    assertEquals("rotation=$degrees", "Пятёрочка", StoreTextRecognition.recognize(context, rotated))
                } finally { if (rotated !== bitmap) rotated.recycle() }
            }
        } finally { bitmap.recycle() }
    }

    @Test fun barcodeAndStoreAreDetectedIndependentlyFromSamePhoto() {
        val bitmap = card("МАГНИТ", "КАРТА ПОКУПАТЕЛЯ")
        val code = CardCodeEncoder.encode("0001234567", CardCodeFormat.CODE_128)
        val pixels = IntArray(code.width * code.height) { if (code[it % code.width, it / code.width]) Color.BLACK else Color.WHITE }
        bitmap.setPixels(pixels, 0, code.width, 140, 480, code.width, code.height)
        val file = File.createTempFile("named-card", ".png", context.cacheDir)
        try {
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val result = CardPhotoScanner.recognize(context, Uri.fromFile(file))
            assertEquals("Магнит", result.storeName)
            assertEquals("0001234567", result.codes.single().value)
            assertEquals(CardCodeFormat.CODE_128, result.codes.single().format)
        } finally { bitmap.recycle(); file.delete() }
    }

    @Test fun unknownAndAmbiguousCardsStayUnassigned() {
        for (lines in listOf(arrayOf("МОЯ СКИДКА", "4601234567890"), arrayOf("ЛЕНТА", "МАГНИТ"))) {
            val bitmap = card(*lines)
            try { assertNull(StoreTextRecognition.recognize(context, bitmap)) }
            finally { bitmap.recycle() }
        }
    }
}
