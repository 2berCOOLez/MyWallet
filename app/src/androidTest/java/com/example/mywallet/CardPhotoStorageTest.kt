package com.example.mywallet

import android.graphics.Bitmap
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mywallet.data.CardPhotoStorage
import com.example.mywallet.data.CardStorage
import com.example.mywallet.data.LoyaltyCard
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CardPhotoStorageTest {
    @Test fun photoCopySurvivesSourceDeletionAndCardReload() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val storage = CardStorage(context)
        val originalCards = storage.load()
        val source = File.createTempFile("photo", ".png", context.cacheDir)
        var imported: File? = null
        try {
            val bitmap = Bitmap.createBitmap(1600, 800, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.RED)
            source.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            val photoUri = CardPhotoStorage.import(context, Uri.fromFile(source))
            imported = File(requireNotNull(Uri.parse(photoUri).path))
            source.delete()
            val card = LoyaltyCard(storeName = "Другой", number = "00123", photoUri = photoUri)
            storage.save(listOf(card))
            assertEquals(card, CardStorage(context).load().single())
            val restored = requireNotNull(CardPhotoStorage.load(context, Uri.parse(photoUri)))
            assertTrue(restored.width <= 768)
            assertEquals(2, restored.width / restored.height)
            assertTrue(android.graphics.Color.red(restored.getPixel(0, 0)) > 240)
            restored.recycle()
            storage.save(listOf(card.copy(photoUri = null)))
            assertNull(storage.load().single().photoUri)
        } finally {
            storage.save(originalCards)
            source.delete()
            imported?.delete()
        }
    }
}
