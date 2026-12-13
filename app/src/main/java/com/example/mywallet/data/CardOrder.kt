package com.example.mywallet.data

fun List<LoyaltyCard>.inCardOrder(orderedIds: List<String>): List<LoyaltyCard> {
    if (size < 2 || orderedIds.isEmpty()) return this
    val positions = HashMap<String, Int>(orderedIds.size)
    orderedIds.forEachIndexed { index, id -> positions.putIfAbsent(id, index) }
    return sortedBy { positions[it.id] ?: Int.MAX_VALUE }
}
