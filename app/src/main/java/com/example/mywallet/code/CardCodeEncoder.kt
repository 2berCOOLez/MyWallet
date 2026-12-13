package com.example.mywallet.code

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix

enum class CardCodeFormat(val label: String, val barcodeFormat: BarcodeFormat) {
    QR("QR", BarcodeFormat.QR_CODE),
    CODE_128("Code 128", BarcodeFormat.CODE_128),
    EAN_13("EAN-13", BarcodeFormat.EAN_13),
    EAN_8("EAN-8", BarcodeFormat.EAN_8),
    UPC_A("UPC-A", BarcodeFormat.UPC_A),
    UPC_E("UPC-E", BarcodeFormat.UPC_E),
    CODE_39("Code 39", BarcodeFormat.CODE_39),
    CODE_93("Code 93", BarcodeFormat.CODE_93),
    ITF("ITF", BarcodeFormat.ITF),
    CODABAR("Codabar", BarcodeFormat.CODABAR)
}

object CardCodeEncoder {
    private val hints = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 16)

    private val qrHints = hints + (EncodeHintType.MARGIN to 4)

    fun validate(value: String, format: CardCodeFormat) {
        encode(value, format, 1, 1)
    }

    fun encode(value: String, format: CardCodeFormat): BitMatrix =
        encode(value, format, 768, if (format == CardCodeFormat.QR) 768 else 240)

    private fun encode(value: String, format: CardCodeFormat, width: Int, height: Int): BitMatrix {
        require(value.isNotBlank()) { "Введите номер карты" }
        if (format == CardCodeFormat.EAN_13) {
            require(value.length == 13 && value.all { it in '0'..'9' }) {
                "Для EAN-13 нужны ровно 13 цифр без пробелов"
            }
        }
        return MultiFormatWriter().encode(
            value, format.barcodeFormat, width, height, if (format == CardCodeFormat.QR) qrHints else hints
        )
    }
}
