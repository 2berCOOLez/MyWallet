package com.example.mywallet.data

import com.example.mywallet.code.CardCodeFormat

fun List<LoyaltyCard>.containsDuplicateCard(
    storeName: String,
    number: String,
    codeFormat: CardCodeFormat?,
    excludingId: String? = null
): Boolean {
    val trimmedStoreName = storeName.trim()
    if (trimmedStoreName.isEmpty() || number.isBlank() || codeFormat == null) return false
    return any {
        it.id != excludingId &&
            it.storeName.trim().equals(trimmedStoreName, ignoreCase = true) &&
            it.number == number &&
            it.codeFormat == codeFormat
    }
}
