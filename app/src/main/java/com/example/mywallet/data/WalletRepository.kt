package com.example.mywallet.data

import android.content.Context
import androidx.annotation.MainThread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class WalletState(
    val cards: List<LoyaltyCard>,
    val allCardOrder: List<String>,
    val favoriteCardOrder: List<String>,
    val loadResult: CardLoadResult
)

internal class WalletRepository(
    storageFactory: () -> CardStorage,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val mutableState = MutableStateFlow<WalletState?>(null)
    val state = mutableState.asStateFlow()
    private val mutableFailure = MutableStateFlow(false)
    val hasFailure = mutableFailure.asStateFlow()
    private val loadRetries = Channel<Unit>(Channel.CONFLATED)

    private val writes = Channel<WalletState>(Channel.CONFLATED)

    init {
        scope.launch {
            var loadedStorage: CardStorage? = null
            var initial: WalletState? = null
            while (loadedStorage == null) {
                try {
                    val candidate = storageFactory()
                    val loaded = candidate.loadWithStatus()
                    initial = WalletState(
                        loaded.cards, candidate.loadOrder(false), candidate.loadOrder(true), loaded
                    )
                    mutableState.value = initial
                    loadedStorage = candidate
                    mutableFailure.value = false
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    mutableFailure.value = true
                    loadRetries.receive()
                }
            }
            val storage = requireNotNull(loadedStorage)
            var saved = requireNotNull(initial)
            var needsFullWrite = false
            for (updated in writes) {
                try {
                    storage.saveSnapshot(
                        updated.cards.takeIf { needsFullWrite || it != saved.cards },
                        updated.allCardOrder.takeIf { needsFullWrite || it != saved.allCardOrder },
                        updated.favoriteCardOrder.takeIf { needsFullWrite || it != saved.favoriteCardOrder }
                    )
                    saved = updated
                    needsFullWrite = false
                    mutableFailure.value = false
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {

                    needsFullWrite = true
                    mutableFailure.value = true
                }
            }
        }
    }

    @MainThread
    fun retry() {
        val current = mutableState.value
        if (current == null) loadRetries.trySend(Unit) else writes.trySend(current)
    }

    @MainThread
    fun add(card: LoyaltyCard) = update { it.copy(cards = it.cards + card) }

    @MainThread
    fun edit(card: LoyaltyCard) = update { current ->
        current.copy(cards = current.cards.map { if (it.id == card.id) card else it })
    }

    @MainThread
    fun delete(card: LoyaltyCard) = update { current ->
        current.copy(cards = current.cards.filterNot { it.id == card.id })
    }

    @MainThread
    fun restore(card: LoyaltyCard, index: Int) = update { current ->
        if (current.cards.any { it.id == card.id }) current else {
            current.copy(cards = current.cards.toMutableList().apply {
                add(index.coerceIn(0, size), card)
            })
        }
    }

    @MainThread
    fun reorder(ids: List<String>, favoritesOnly: Boolean) = update { current ->
        if (favoritesOnly) current.copy(favoriteCardOrder = ids.toList())
        else current.copy(allCardOrder = ids.toList())
    }

    private inline fun update(transform: (WalletState) -> WalletState) {
        val current = mutableState.value ?: return
        val updated = transform(current)
        if (current != updated) {
            mutableState.value = updated
            check(writes.trySend(updated).isSuccess)
        }
    }

    companion object {
        @Volatile private var instance: WalletRepository? = null

        fun get(context: Context): WalletRepository = instance ?: synchronized(this) {
            instance ?: context.applicationContext.let { appContext ->
                WalletRepository({ CardStorage(appContext) }).also { instance = it }
            }
        }
    }
}
