package com.example.mywallet.ui.cards

import androidx.compose.ui.graphics.Color

internal data class WalletBrand(
    val id: String,
    val name: String,
    val color: Color,
    val aliases: List<String>
)

private fun brand(id: String, name: String, color: Long, vararg aliases: String) =
    WalletBrand(id, name, Color(color), listOf(name) + aliases)

internal val WalletBrands = listOf(
    brand("magnit_cosmetic", "Магнит Косметик", 0xFFE6007E, "магнит косметика", "magnit cosmetic", "magnitcosmetic"),
    brand("pyaterochka", "Пятёрочка", 0xFFEB2316, "пятерочка", "pyaterochka", "5ka"),
    brand("magnit", "Магнит", 0xFFE61E2A, "magnit"),
    brand("lenta", "Лента", 0xFF003B95, "lenta"),
    brand("perekrestok", "Перекрёсток", 0xFF008F43, "перекресток", "perekrestok"),
    brand("ozon", "Озон", 0xFF005BFF, "ozon"),
    brand("wildberries", "Wildberries", 0xFFA73AFD, "вайлдберриз", "вайлдберис", "wildberries"),
    brand("sportmaster", "Спортмастер", 0xFF0067B1, "sportmaster"),
    brand("zdravcity", "Здравсити", 0xFF00A6A6, "zdravcity", "zdravsiti"),
    brand("citilink", "Ситилинк", 0xFFFF6900, "citilink"),
    brand("krasnoe_beloe", "Красное & Белое", 0xFFD71920, "красное белое", "красное и белое", "krasnoe beloe", "krasnoeibeloe"),
    brand("vkusvill", "ВкусВилл", 0xFF20B25D, "вкус вилл", "vkusvill"),
    brand("detmir", "Детский мир", 0xFF0075D5, "detmir", "detskiy mir", "detskiimir"),
    brand("auchan", "АШАН", 0xFFE21B25, "auchan"),
    brand("metro", "METRO", 0xFF003B7E, "метро", "metro"),
    brand("dixy", "ДИКСИ", 0xFFF58220, "dixy"),
    brand("dns", "DNS", 0xFFFC8507, "днс"),
    brand("mvideo", "М.Видео", 0xFFE31235, "м видео", "mvideo", "m video"),
    brand("eldorado", "Эльдорадо", 0xFF75B72A, "eldorado"),
    brand("letual", "Л’Этуаль", 0xFF0D2C6C, "лэтуаль", "летуаль", "letual", "letoile"),
    brand("goldapple", "Золотое Яблоко", 0xFF343E2C, "goldapple", "gold apple"),
    brand("podruzhka", "Подружка", 0xFFE5007D, "podrygka", "podruzhka"),
    brand("fixprice", "Fix Price", 0xFF006BB6, "фикс прайс", "fixprice"),
    brand("chizhik", "Чижик", 0xFFFFB900, "chizhik"),
    brand("lemana", "Лемана ПРО", 0xFF119B61, "lemanapro", "леруа мерлен", "leroymerlin"),
    brand("okey", "О’КЕЙ", 0xFFE21B25, "окей", "о кей", "okey"),
    brand("globus", "Глобус", 0xFFF58220, "globus"),
    brand("rigla", "Ригла", 0xFF009B7B, "rigla"),
    brand("gorzdrav", "Горздрав", 0xFF009A69, "gorzdrav"),
    brand("april", "Апрель", 0xFF10A7A7, "аптека апрель", "apteka april"),
    brand("bristol", "Бристоль", 0xFFAD152D, "bristol"),
    brand("sunlight", "SUNLIGHT", 0xFFE30613, "санлайт"),
    brand("sokolov", "SOKOLOV", 0xFF334155, "соколов")
)

private fun String.brandKey(): String = lowercase().replace('ё', 'е').filter { it.isLetterOrDigit() }

private val BrandAliases = WalletBrands.flatMap { brand -> brand.aliases.map { it.brandKey() to brand } }
    .sortedByDescending { it.first.length }

internal fun walletBrandForName(storeName: String): WalletBrand? {
    val key = storeName.brandKey()
    return if (key.isEmpty()) null else BrandAliases.firstOrNull { (alias, _) -> key.contains(alias) }?.second
}

internal fun walletEditorColor(storeName: String, customColorIndex: Int?): Color =
    customColorIndex?.let { WalletPalette.getOrNull(it)?.start }
        ?: walletBrandForName(storeName)?.color ?: Color(0xFF334155)

internal fun walletStoreInitial(storeName: String): String =
    storeName.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
