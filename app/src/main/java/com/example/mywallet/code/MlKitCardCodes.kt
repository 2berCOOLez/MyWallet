package com.example.mywallet.code

import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode

data class ScannedCardCode(val value: String, val format: CardCodeFormat) : java.io.Serializable

object MlKitCardCodes {
    fun newScanner() = BarcodeScanning.getClient(BarcodeScannerOptions.Builder().setBarcodeFormats(
        Barcode.FORMAT_QR_CODE, Barcode.FORMAT_CODE_128, Barcode.FORMAT_EAN_13,
        Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E,
        Barcode.FORMAT_CODE_39, Barcode.FORMAT_CODE_93, Barcode.FORMAT_ITF, Barcode.FORMAT_CODABAR
    ).build())

    fun read(barcodes: List<Barcode>): List<ScannedCardCode> = barcodes.mapNotNull { barcode ->
        val value = barcode.rawValue?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val format = when (barcode.format) {
            Barcode.FORMAT_QR_CODE -> CardCodeFormat.QR
            Barcode.FORMAT_CODE_128 -> CardCodeFormat.CODE_128
            Barcode.FORMAT_EAN_13 -> CardCodeFormat.EAN_13
            Barcode.FORMAT_EAN_8 -> CardCodeFormat.EAN_8
            Barcode.FORMAT_UPC_A -> CardCodeFormat.UPC_A
            Barcode.FORMAT_UPC_E -> CardCodeFormat.UPC_E
            Barcode.FORMAT_CODE_39 -> CardCodeFormat.CODE_39
            Barcode.FORMAT_CODE_93 -> CardCodeFormat.CODE_93
            Barcode.FORMAT_ITF -> CardCodeFormat.ITF
            Barcode.FORMAT_CODABAR -> CardCodeFormat.CODABAR
            else -> return@mapNotNull null
        }

        ScannedCardCode(value, format)
    }.distinct()
}
