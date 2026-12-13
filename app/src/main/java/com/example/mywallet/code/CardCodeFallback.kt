package com.example.mywallet.code

import android.graphics.Bitmap
import android.media.Image
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.GenericMultipleBarcodeReader

internal object CardCodeFallback {
    fun scan(bitmap: Bitmap): List<ScannedCardCode> {
        val pixels = IntArray(bitmap.width * minOf(bitmap.height, 64))
        val luminance = ByteArray(bitmap.width * bitmap.height)
        for (top in 0 until bitmap.height step 64) {
            val rows = minOf(64, bitmap.height - top)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, top, bitmap.width, rows)
            for (index in 0 until bitmap.width * rows) {
                val color = pixels[index]
                luminance[top * bitmap.width + index] = (((color shr 16 and 255) +
                    (color shr 8 and 255) * 2 + (color and 255)) / 4).toByte()
            }
        }
        return scan(luminance, bitmap.width, bitmap.height)
    }

    fun scan(image: Image): List<ScannedCardCode> {
        val plane = image.planes[0]
        val buffer = plane.buffer.duplicate()
        val base = buffer.position()
        val luminance = ByteArray(image.width * image.height)
        for (y in 0 until image.height) {
            val row = base + y * plane.rowStride
            for (x in 0 until image.width) {
                luminance[y * image.width + x] = buffer.get(row + x * plane.pixelStride)
            }
        }
        return scan(luminance, image.width, image.height)
    }

    private fun scan(bytes: ByteArray, originalWidth: Int, originalHeight: Int): List<ScannedCardCode> {
        var luminance = bytes
        var width = originalWidth
        var height = originalHeight
        var rotationBuffer: ByteArray? = null
        val reader = MultiFormatReader()
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.CHARACTER_SET to "UTF-8",
            DecodeHintType.RETURN_CODABAR_START_END to true,
            DecodeHintType.POSSIBLE_FORMATS to CardCodeFormat.entries.map { it.barcodeFormat }
        )
        val multi = GenericMultipleBarcodeReader(reader)
        fun decode(source: LuminanceSource): List<ScannedCardCode> {
            for (binary in listOf(BinaryBitmap(HybridBinarizer(source)), BinaryBitmap(GlobalHistogramBinarizer(source)))) {
                try {
                    val codes = multi.decodeMultiple(binary, hints).mapNotNull { result ->
                        CardCodeFormat.entries.firstOrNull { it.barcodeFormat == result.barcodeFormat }
                            ?.let { ScannedCardCode(result.text, it) }
                    }.distinct()
                    if (codes.isNotEmpty()) return codes
                } catch (_: NotFoundException) {

                } finally { reader.reset() }
            }
            return emptyList()
        }
        repeat(4) { orientation ->
            val source = PlanarYUVLuminanceSource(luminance, width, height, 0, 0, width, height, false)
            val codes = decode(source).ifEmpty { decode(source.invert()) }
            if (codes.isNotEmpty()) return codes
            if (orientation == 3) return emptyList()
            val next = rotationBuffer ?: ByteArray(luminance.size)
            for (y in 0 until height) for (x in 0 until width) {
                next[(width - 1 - x) * height + y] = luminance[y * width + x]
            }
            rotationBuffer = luminance
            luminance = next
            val previousWidth = width
            width = height
            height = previousWidth
        }
        return emptyList()
    }
}
