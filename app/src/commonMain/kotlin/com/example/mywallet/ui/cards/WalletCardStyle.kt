package com.example.mywallet.ui.cards

import androidx.compose.ui.graphics.Color

internal data class WalletCardStyle(val start: Color, val end: Color)

internal val WalletPalette = listOf(
    WalletCardStyle(Color(0xFFFF526B), Color(0xFFC9182B)),
    WalletCardStyle(Color(0xFF5795FF), Color(0xFF173A88)),
    WalletCardStyle(Color(0xFFB18AFF), Color(0xFF48257F)),
    WalletCardStyle(Color(0xFF48D6A0), Color(0xFF084D42)),
    WalletCardStyle(Color(0xFFFFA35C), Color(0xFF843412)),
    WalletCardStyle(Color(0xFFADB8CA), Color(0xFF181A1F))
)

internal fun walletCardStyle(storeName: String, customColorIndex: Int?, fallbackIndex: Int): WalletCardStyle {
    customColorIndex?.let { WalletPalette.getOrNull(it)?.let { color -> return color } }
    val name = storeName.lowercase().replace('ё', 'е').filter { it.isLetterOrDigit() }
    val brand = when {
        name.startsWith("магнит") || name.startsWith("magnit") || name in listOf("пятерочка", "pyaterochka", "5ka", "ашан", "auchan", "мвидео", "mvideo", "окей", "okey", "sunlight") -> 0
        name in listOf("лента", "lenta", "metro", "метро", "спортмастер", "sportmaster", "детскиймир", "detmir", "ривгош", "rivegauche") -> 1
        name in listOf("лэтуаль", "летуаль", "letual", "letoile", "подружка", "podrygka") -> 2
        name in listOf("перекресток", "perekrestok", "вкусвилл", "vkusvill", "леманапро", "lemanapro", "эльдорадо", "eldorado", "азбукавкуса") -> 3
        name in listOf("дикси", "dixy", "dns", "днс", "глобус", "globus", "чижик", "chizhik") -> 4
        name in listOf("золотоеяблоко", "goldapple", "sokolov", "соколов") -> 5
        else -> null
    }
    return WalletPalette[brand ?: ((fallbackIndex % WalletPalette.size) + WalletPalette.size) % WalletPalette.size]
}
