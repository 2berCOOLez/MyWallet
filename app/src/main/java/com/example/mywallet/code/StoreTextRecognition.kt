package com.example.mywallet.code

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.annotation.WorkerThread
import com.googlecode.tesseract.android.TessBaseAPI
import com.example.mywallet.data.StoreBrands
import com.googlecode.tesseract.android.TessBaseAPI.PageIteratorLevel
import java.io.File

internal object StoreTextRecognition {
    private val recognitionLock = Any()

    @WorkerThread
    fun recognize(context: Context, original: Bitmap): String? = synchronized(recognitionLock) {
        try {
            val dataPath = prepareModels(context)
            val tess = TessBaseAPI()
            try {
                check(tess.init(dataPath, "rus+eng", TessBaseAPI.OEM_LSTM_ONLY,
                    mapOf("user_words_file" to File(dataPath, "store-words.txt").absolutePath))) { "Could not initialize store OCR" }
                tess.pageSegMode = TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT
                val scale = minOf(1f, 1600f / maxOf(original.width, original.height))
                val resized = if (scale < 1f) Bitmap.createScaledBitmap(original,
                    (original.width * scale).toInt().coerceAtLeast(1),
                    (original.height * scale).toInt().coerceAtLeast(1), true) else original
                try {
                    var printedName: String? = null

                    for (language in listOf("rus+eng", "eng")) {
                        if (language == "eng") {
                            check(tess.init(dataPath, language, TessBaseAPI.OEM_LSTM_ONLY,
                                mapOf("user_words_file" to File(dataPath, "store-words.txt").absolutePath)))
                            tess.pageSegMode = TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT
                        }
                        for (degrees in listOf(0f, 180f, 90f, 270f)) {
                            val input = if (degrees == 0f) resized else Bitmap.createBitmap(resized, 0, 0,
                                resized.width, resized.height, Matrix().apply { postRotate(degrees) }, true)
                            try {
                                tess.setImage(input)
                                tess.getUTF8Text()
                                val matches = StoreTextMatcher.candidates(confidentWords(tess))

                                if (matches.size > 1) return@synchronized null
                                matches.singleOrNull()?.let { return@synchronized it }

                                if (printedName == null) printedName = PrintedStoreName.suggest(textLines(tess))
                            } finally {
                                tess.clear()
                                if (input !== resized) input.recycle()
                            }
                        }
                    }
                    printedName
                } finally {
                    if (resized !== original) resized.recycle()
                }
            } finally { tess.recycle() }
        } catch (_: Exception) {
            Log.w("StoreTextRecognition", "Store OCR unavailable")
            null
        } catch (_: LinkageError) {
            Log.w("StoreTextRecognition", "Store OCR native library unavailable")
            null
        }
    }

    private fun confidentWords(tess: TessBaseAPI): String {
        val iterator = tess.resultIterator ?: return ""
        try {
            iterator.begin()
            val output = StringBuilder()
            var word = ""
            var wordConfidence = 0f
            val letters = mutableListOf<Float>()
            fun finishWord() {
                if (word.isNotEmpty()) {

                    output.append(if (isConfidentStoreWord(word, wordConfidence, letters)) word else "unreadableword")
                    output.append(' ')
                }
            }
            do {
                if (iterator.isAtBeginningOf(PageIteratorLevel.RIL_WORD)) {
                    finishWord()
                    word = iterator.getUTF8Text(PageIteratorLevel.RIL_WORD)?.trim().orEmpty()
                    wordConfidence = iterator.confidence(PageIteratorLevel.RIL_WORD)
                    letters.clear()
                }
                val symbol = iterator.getUTF8Text(PageIteratorLevel.RIL_SYMBOL).orEmpty()
                if (symbol.any { it.isLetterOrDigit() }) letters += iterator.confidence(PageIteratorLevel.RIL_SYMBOL)
            } while (iterator.next(PageIteratorLevel.RIL_SYMBOL))
            finishWord()
            return output.toString()
        } finally { iterator.delete() }
    }

    private fun textLines(tess: TessBaseAPI): List<StoreTextLine> {
        val iterator = tess.resultIterator ?: return emptyList()
        try {
            iterator.begin()
            return buildList {
                do {
                    val text = iterator.getUTF8Text(PageIteratorLevel.RIL_TEXTLINE)?.trim().orEmpty()
                    val box = iterator.getBoundingRect(PageIteratorLevel.RIL_TEXTLINE)
                    if (text.isNotEmpty()) add(StoreTextLine(text,
                        iterator.confidence(PageIteratorLevel.RIL_TEXTLINE), box.height()))
                } while (iterator.next(PageIteratorLevel.RIL_TEXTLINE))
            }
        } finally { iterator.delete() }
    }

    private fun prepareModels(context: Context): String {
        val root = File(context.noBackupFilesDir, "store_ocr_4_1_0")
        val directory = File(root, "tessdata").apply { check(isDirectory || mkdirs()) }
        for (language in listOf("rus", "eng")) {
            val target = File(directory, "$language.traineddata")
            if (target.isFile && target.length() > 0) continue
            val temporary = File.createTempFile("$language-", ".tmp", directory)
            try {
                context.assets.open("ocr/$language.traineddata").use { input ->
                    temporary.outputStream().use { input.copyTo(it) }
                }
                check(temporary.renameTo(target)) { "Could not install store OCR model" }
            } finally { temporary.delete() }
        }
        val vocabulary = File(root, "store-words.txt")

        val words = StoreBrands.flatMap { it.recognitionNames }.flatMap { name ->
            (listOf(name) + name.split(Regex("[^\\p{L}\\p{N}’']+")))
                .flatMap { listOf(it, it.uppercase(java.util.Locale.ROOT), it.replace('ё', 'е')) }

        }.map { it.replace('’', '\'') }.filter { it.isNotBlank() }.distinct()
        vocabulary.writeText(words.joinToString("\n", postfix = "\n"))
        return root.absolutePath
    }
}
