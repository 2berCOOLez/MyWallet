package com.example.mywallet.code

import com.example.mywallet.data.StoreCatalog

internal data class StoreLabelScore(val label: String, val confidence: Float)

internal fun selectStorePrediction(scores: List<StoreLabelScore>): String? {
    val ranked = scores.filter { it.confidence.isFinite() && it.confidence in 0f..1f }
        .sortedByDescending { it.confidence }
    val first = ranked.firstOrNull() ?: return null
    if (first.label !in StoreCatalog || first.confidence < 0.90f) return null
    val next = ranked.getOrNull(1)?.confidence ?: 0f
    return first.label.takeIf { first.confidence - next >= 0.15f }
}
