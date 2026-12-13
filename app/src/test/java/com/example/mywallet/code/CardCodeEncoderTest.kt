package com.example.mywallet.code

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CardCodeEncoderTest {
    @Test
    fun lightweightValidationUsesTheSameFormatRestrictionsAsRendering() {
        val valid = mapOf(
            CardCodeFormat.QR to "  Карта №00123 ",
            CardCodeFormat.CODE_128 to "001234567890",
            CardCodeFormat.EAN_13 to "5901234123457",
            CardCodeFormat.EAN_8 to "96385074",
            CardCodeFormat.UPC_A to "042100005264",
            CardCodeFormat.UPC_E to "04252614",
            CardCodeFormat.CODE_39 to "00123",
            CardCodeFormat.CODE_93 to "00123",
            CardCodeFormat.ITF to "001234",
            CardCodeFormat.CODABAR to "A00123B"
        )
        valid.forEach { (format, value) -> CardCodeEncoder.validate(value, format) }
        val invalid = listOf(
            " " to CardCodeFormat.QR,
            "123" to CardCodeFormat.EAN_13,
            "5901234123458" to CardCodeFormat.EAN_13,
            "Карта" to CardCodeFormat.CODE_39,
            "123" to CardCodeFormat.ITF
        )
        invalid.forEach { (value, format) ->
            assertThrows(IllegalArgumentException::class.java) { CardCodeEncoder.validate(value, format) }
            assertThrows(IllegalArgumentException::class.java) { CardCodeEncoder.encode(value, format) }
        }
    }

    private fun decoded(value: String, format: CardCodeFormat): String {
        val matrix = CardCodeEncoder.encode(value, format)
        val pixels = IntArray(matrix.width * matrix.height) { index ->
            if (matrix[index % matrix.width, index / matrix.width]) 0xFF000000.toInt()
            else 0xFFFFFFFF.toInt()
        }
        val bitmap = BinaryBitmap(HybridBinarizer(
            RGBLuminanceSource(matrix.width, matrix.height, pixels)
        ))
        val result = MultiFormatReader().decode(bitmap, mapOf(
            DecodeHintType.POSSIBLE_FORMATS to listOf(format.barcodeFormat),
            DecodeHintType.RETURN_CODABAR_START_END to true
        ))
        assertEquals(format.barcodeFormat, result.barcodeFormat)
        return result.text
    }

    @Test
    fun qrPreservesLeadingZerosAndSpaces() {
        val number = "0012 3456 7890"
        assertEquals(number, decoded(number, CardCodeFormat.QR))
    }

    @Test
    fun qrPreservesUtf8Content() {
        val value = "Карта №00123"
        assertEquals(value, decoded(value, CardCodeFormat.QR))
    }

    @Test
    fun code128PreservesLeadingZeros() {
        val number = "001234567890"
        assertEquals(number, decoded(number, CardCodeFormat.CODE_128))
    }

    @Test
    fun ean13CanBeReadBack() {
        val number = "5901234123457"
        assertEquals(number, decoded(number, CardCodeFormat.EAN_13))
    }

    @Test
    fun invalidEanChecksumIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            CardCodeEncoder.encode("5901234123458", CardCodeFormat.EAN_13)
        }
    }

    @Test
    fun incompleteEanIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            CardCodeEncoder.encode("123", CardCodeFormat.EAN_13)
        }
    }

    @Test
    fun additionalScannedBarcodeFormatsCanBeDisplayedWithoutChangingTheirValue() {
        val values = mapOf(
            CardCodeFormat.EAN_8 to "96385074",
            CardCodeFormat.UPC_A to "042100005264",
            CardCodeFormat.UPC_E to "04252614",
            CardCodeFormat.CODE_39 to "00123",
            CardCodeFormat.CODE_93 to "00123",
            CardCodeFormat.ITF to "001234",
            CardCodeFormat.CODABAR to "A00123B"
        )
        values.forEach { (format, value) -> assertEquals(value, decoded(value, format)) }
    }

    @Test
    fun qrPreservesWhitespaceAroundScannedContent() {
        val value = " 00123 "
        assertEquals(value, decoded(value, CardCodeFormat.QR))
    }
    @Test fun qrUsesMostOfItsImageWhileKeepingAQuietZone() {
        val matrix = CardCodeEncoder.encode("001234567890", CardCodeFormat.QR)
        val bounds = matrix.enclosingRectangle
        assertTrue(bounds[0] > 0 && bounds[1] > 0)
        assertTrue(bounds[2] > matrix.width * 0.6f)
        assertTrue(bounds[3] > matrix.height * 0.6f)
    }

}
