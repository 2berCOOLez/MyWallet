package com.example.mywallet.data

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mywallet.code.CardCodeEncoder
import com.example.mywallet.code.CardCodeFormat
import com.example.mywallet.code.CardPhotoScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class CardPhotoPerformanceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun concurrentThumbnailsShareOneBitmapAndCachedPhotoSurvivesSourceDeletion() {
        val source = File.createTempFile("thumbnail-cache", ".png", context.cacheDir)
        val executor = Executors.newFixedThreadPool(4)
        try {
            val bitmap = Bitmap.createBitmap(1600, 800, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(Color.RED)
                source.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } finally {
                bitmap.recycle()
            }
            val uri = Uri.fromFile(source)
            val start = CountDownLatch(1)
            val requests = (1..4).map {
                executor.submit<Bitmap> {
                    check(start.await(5, TimeUnit.SECONDS))
                    requireNotNull(CardPhotoStorage.loadThumbnail(context, uri, 96))
                }
            }
            start.countDown()
            val thumbnails = requests.map { it.get(10, TimeUnit.SECONDS) }
            val first = thumbnails.first()
            thumbnails.forEach { assertSame(first, it) }
            assertTrue(first.width <= 96)
            assertEquals(2, first.width / first.height)
            assertFalse(first.isRecycled)
            val larger = requireNotNull(CardPhotoStorage.loadThumbnail(context, uri, 192))
            assertNotSame(first, larger)
            assertTrue(larger.width > first.width)
            assertTrue(source.delete())
            assertSame(first, CardPhotoStorage.loadThumbnail(context, uri, 96))
        } finally {
            executor.shutdownNow()
            source.delete()
        }
    }

    @Test fun stripLuminancePreservesColoredAndInvertedCodesAtEveryOrientation() {
        for (format in listOf(CardCodeFormat.QR, CardCodeFormat.CODE_128)) {
            val value = if (format == CardCodeFormat.QR) " 001234 " else "001234"
            val matrix = CardCodeEncoder.encode(value, format)
            val original = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            val source = File.createTempFile("strip-scan", ".png", context.cacheDir)
            try {
                for (inverted in listOf(false, true)) {
                    val ink = if (inverted) Color.rgb(255, 255, 224) else Color.rgb(0, 0, 80)
                    val background = if (inverted) Color.rgb(0, 0, 80) else Color.rgb(255, 255, 224)
                    original.setPixels(IntArray(matrix.width * matrix.height) { index ->
                        if (matrix[index % matrix.width, index / matrix.width]) ink else background
                    }, 0, matrix.width, 0, 0, matrix.width, matrix.height)
                    for (degrees in listOf(0f, 90f, 180f, 270f)) {
                        val rotated = Bitmap.createBitmap(original, 0, 0, original.width, original.height,
                            Matrix().apply { postRotate(degrees) }, true)
                        try {
                            source.outputStream().use { rotated.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            val result = CardPhotoScanner.scan(context, Uri.fromFile(source))
                            assertEquals("$format, inverted=$inverted, degrees=$degrees", value, result?.value)
                            assertEquals(format.barcodeFormat, result?.format?.barcodeFormat)
                        } finally {
                            if (rotated !== original) rotated.recycle()
                        }
                    }
                }
            } finally {
                original.recycle()
                source.delete()
            }
        }
    }
}
