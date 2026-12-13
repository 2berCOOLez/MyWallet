package com.example.mywallet.code

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.WorkerThread
import com.example.mywallet.data.CardPhotoStorage
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.LocalModel
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.custom.CustomImageLabelerOptions

data class CardPhotoRecognition(val codes: List<ScannedCardCode>, val storeName: String?)

object CardPhotoScanner {
    const val STORE_MODEL_ASSET = "models/store_classifier.tflite"

    @WorkerThread
    fun scan(context: Context, uri: Uri): ScannedCardCode? = process(context, uri, detectStore = false).codes.singleOrNull()

    @WorkerThread
    fun recognize(context: Context, uri: Uri): CardPhotoRecognition = process(context, uri, detectStore = true)

    private fun process(context: Context, uri: Uri, detectStore: Boolean): CardPhotoRecognition {
        val bitmap = requireNotNull(CardPhotoStorage.load(context, uri, maxSize = 2560)) {
            "Не удалось открыть фото"
        }
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val codes = MlKitCardCodes.newScanner().use { scanner ->
                MlKitCardCodes.read(Tasks.await(scanner.process(image))).ifEmpty { CardCodeFallback.scan(bitmap) }
            }
            val store = if (detectStore) StoreTextRecognition.recognize(context, bitmap)
                ?: recognizeStore(context, image) else null
            return CardPhotoRecognition(codes, store)
        } finally {

            bitmap.recycle()
        }
    }

    private fun recognizeStore(context: Context, image: InputImage): String? = try {
        val available = context.assets.list("models")?.contains("store_classifier.tflite") == true
        if (!available) null else {
            val model = LocalModel.Builder().setAssetFilePath(STORE_MODEL_ASSET).build()
            val options = CustomImageLabelerOptions.Builder(model)
                .setConfidenceThreshold(0f).setMaxResultCount(3).build()
            ImageLabeling.getClient(options).use { labeler ->
                val labels = Tasks.await(labeler.process(image))
                selectStorePrediction(labels.map { StoreLabelScore(it.text, it.confidence) })
            }
        }
    } catch (_: Exception) {

        Log.w("CardPhotoScanner", "Store model unavailable")
        null
    }
}
