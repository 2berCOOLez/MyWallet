package com.example.mywallet.data

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.WorkerThread
import com.example.mywallet.code.CardCodeFormat
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.UUID

data class LoyaltyCard(
    val id: String = UUID.randomUUID().toString(),
    val storeName: String,
    val number: String,
    val codeFormat: CardCodeFormat = CardCodeFormat.QR,
    val photoUri: String? = null,
    val isFavorite: Boolean = false,
    val colorIndex: Int = Math.floorMod(id.hashCode(), 4),
    val backPhotoUri: String? = null,
    val customColorIndex: Int? = null
)

data class CardLoadResult(
    val cards: List<LoyaltyCard>,
    val hasDamagedData: Boolean = false,
    val recoveryCopySaved: Boolean = false
)

class CardStorage internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(
        context.getSharedPreferences("wallet_cards", Context.MODE_PRIVATE)
    )

    fun load(): List<LoyaltyCard> = loadWithStatus().cards

    fun loadWithStatus(): CardLoadResult {

        val raw = try {
            preferences.getString("cards", null)
        } catch (_: ClassCastException) {
            preferences.all["cards"]
        } ?: return CardLoadResult(emptyList())
        val items = try {
            if (raw is String) JSONArray(raw) else null
        } catch (_: JSONException) {
            null
        }
        if (items == null) return damagedResult(emptyList(), raw)

        var damaged = false
        val ids = HashSet<String>(items.length())
        val cards = ArrayList<LoyaltyCard>(items.length())
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index)
            val storeName = item?.opt("storeName") as? String
            val number = item?.opt("number") as? String
            if (item == null || storeName.isNullOrBlank() || number.isNullOrBlank()) {
                damaged = true
                continue
            }

            val format = if (!item.has("codeFormat")) CardCodeFormat.QR else {
                CardCodeFormat.entries.firstOrNull { it.name == item.opt("codeFormat") }
            }
            if (format == null) {
                damaged = true
                continue
            }
            val storedId = item.opt("id") as? String
            val id = if (storedId.isNullOrBlank() || storedId in ids) {
                damaged = true
                UUID.randomUUID().toString()
            } else storedId
            ids.add(id)
            val storedPhoto = item.opt("photoUri")
            val photoUri = (storedPhoto as? String)?.takeIf { it.isNotBlank() }
            if (storedPhoto != null && storedPhoto != JSONObject.NULL && storedPhoto !is String) {
                damaged = true
            }
            val storedBackPhoto = item.opt("backPhotoUri")
            val backPhotoUri = (storedBackPhoto as? String)?.takeIf { it.isNotBlank() }
            if (storedBackPhoto != null && storedBackPhoto != JSONObject.NULL && storedBackPhoto !is String) {
                damaged = true
            }
            val storedFavorite = item.opt("isFavorite")
            if (item.has("isFavorite") && storedFavorite !is Boolean) damaged = true
            cards.add(
                LoyaltyCard(
                    id, storeName, number, format, photoUri, storedFavorite as? Boolean ?: false,
                    (item.opt("colorIndex") as? Int)?.takeIf { it >= 0 } ?: (index % 4), backPhotoUri,
                    (item.opt("customColorIndex") as? Int)?.takeIf { it in 0..5 }
                )
            )
        }

        return if (damaged) damagedResult(cards, raw) else CardLoadResult(cards)
    }

    private fun damagedResult(cards: List<LoyaltyCard>, raw: Any): CardLoadResult {

        val copySaved = try {
            if (preferences.contains("cards_recovery")) true else {
                preferences.edit().putString("cards_recovery", raw.toString()).commit()
            }
        } catch (_: Exception) {
            false
        }
        return CardLoadResult(cards, hasDamagedData = true, recoveryCopySaved = copySaved)
    }

    fun loadOrder(favoritesOnly: Boolean): List<String> {
        val raw = try {
            preferences.getString(orderKey(favoritesOnly), null)
        } catch (_: ClassCastException) {
            null
        } ?: return emptyList()
        return try {
            val items = JSONArray(raw)
            val ids = LinkedHashSet<String>(items.length())
            for (index in 0 until items.length()) (items.opt(index) as? String)?.let(ids::add)
            ids.toList()
        } catch (_: JSONException) {
            emptyList()
        }
    }

    fun saveOrder(orderedIds: List<String>, favoritesOnly: Boolean) {
        preferences.edit().putString(orderKey(favoritesOnly), JSONArray(orderedIds).toString()).apply()
    }

    private fun orderKey(favoritesOnly: Boolean) = if (favoritesOnly) "favorite_card_order" else "all_card_order"

    fun save(cards: List<LoyaltyCard>) {
        preferences.edit().putString("cards", serializeCards(cards)).apply()
    }

    @WorkerThread
    internal fun saveSnapshot(
        cards: List<LoyaltyCard>?,
        allCardOrder: List<String>?,
        favoriteCardOrder: List<String>?
    ) {
        if (cards == null && allCardOrder == null && favoriteCardOrder == null) return
        val editor = preferences.edit()
        cards?.let { editor.putString("cards", serializeCards(it)) }
        allCardOrder?.let { editor.putString(orderKey(false), JSONArray(it).toString()) }
        favoriteCardOrder?.let { editor.putString(orderKey(true), JSONArray(it).toString()) }
        check(editor.commit()) { "Не удалось сохранить карты" }
    }

    private fun serializeCards(cards: List<LoyaltyCard>): String {
        val items = JSONArray()
        cards.forEach { card ->
            items.put(JSONObject().apply {
                put("id", card.id)
                put("storeName", card.storeName)
                put("number", card.number)
                put("codeFormat", card.codeFormat.name)
                put("isFavorite", card.isFavorite)
                put("colorIndex", card.colorIndex)
                card.customColorIndex?.let { put("customColorIndex", it) }
                card.photoUri?.let { put("photoUri", it) }
                card.backPhotoUri?.let { put("backPhotoUri", it) }
            })
        }
        return items.toString()
    }
}
