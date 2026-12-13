package com.example.mywallet.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Looper
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class WalletRepositoryTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val preferences = instrumentation.targetContext.getSharedPreferences(
        "repository_test_${UUID.randomUUID()}", Context.MODE_PRIVATE
    )
    private val storage = CardStorage(preferences)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @After fun cleanUp() {
        scope.cancel()
        preferences.edit().clear().commit()
    }

    @Test fun loadsOnWorkerAndPreservesDamageRecoveryAndOrders() = runBlocking {
        preferences.edit().putString("cards", "[").commit()
        storage.saveOrder(listOf("saved"), false)
        val ranOnMain = AtomicBoolean(true)
        val repository = WalletRepository({
            ranOnMain.set(Looper.myLooper() == Looper.getMainLooper())
            storage
        }, scope)
        val loaded = withTimeout(5_000) { repository.state.filterNotNull().first() }
        assertFalse(ranOnMain.get())
        assertTrue(loaded.loadResult.hasDamagedData)
        assertTrue(loaded.loadResult.recoveryCopySaved)
        assertEquals(listOf("saved"), loaded.allCardOrder)
        assertEquals("[", preferences.getString("cards_recovery", null))
    }

    @Test fun rapidEditsDeleteUndoAndOrdersPersistTheLatestCompleteSnapshot() = runBlocking {
        val repository = WalletRepository({ storage }, scope)
        withTimeout(5_000) { repository.state.filterNotNull().first() }
        val cards = (0 until 50).map { LoyaltyCard(id = "$it", storeName = "Карта $it", number = "000$it") }
        instrumentation.runOnMainSync {
            cards.forEach(repository::add)
            repeat(30) { repository.edit(cards[0].copy(isFavorite = it % 2 == 0)) }
            repository.delete(cards[0])
            repository.restore(cards[0].copy(isFavorite = true), 0)
            repository.reorder(cards.map { it.id }.reversed(), false)
            repository.reorder(listOf(cards[0].id), true)
        }
        val expected = requireNotNull(repository.state.value)
        assertTrue(expected.cards[0].isFavorite)
        assertEquals(50, expected.cards.size)
        withTimeout(5_000) {
            while (storage.load() != expected.cards || storage.loadOrder(false) != expected.allCardOrder ||
                storage.loadOrder(true) != expected.favoriteCardOrder) delay(10)
        }
        val recreated = WalletRepository({ CardStorage(preferences) }, scope)
        val reloaded = withTimeout(5_000) { recreated.state.filterNotNull().first() }
        assertEquals(expected.cards, reloaded.cards)
        assertEquals(expected.allCardOrder, reloaded.allCardOrder)
        assertEquals(expected.favoriteCardOrder, reloaded.favoriteCardOrder)
    }

    @Test fun failedWriteCanBeRetriedWithoutLosingTheLatestState() = runBlocking {
        val failNextWrite = AtomicBoolean(false)
        val failingPreferences = object : SharedPreferences by preferences {
            override fun edit(): SharedPreferences.Editor {
                val editor = preferences.edit()
                return object : SharedPreferences.Editor by editor {
                    override fun commit(): Boolean {
                        check(!failNextWrite.getAndSet(false)) { "Simulated storage failure" }
                        return editor.commit()
                    }
                }
            }
        }
        val repository = WalletRepository({ CardStorage(failingPreferences) }, scope)
        withTimeout(5_000) { repository.state.filterNotNull().first() }
        val card = LoyaltyCard(id = "first", storeName = "Магазин", number = "00123")
        failNextWrite.set(true)
        instrumentation.runOnMainSync { repository.add(card) }
        withTimeout(5_000) { repository.hasFailure.first { it } }
        assertEquals(listOf(card), repository.state.value?.cards)
        instrumentation.runOnMainSync { repository.retry() }
        withTimeout(5_000) {
            while (repository.hasFailure.value || storage.load() != listOf(card)) delay(10)
        }
    }

    @Test fun undoAfterFailedCommitRestoresPreferencesEvenWhenItMatchesTheOriginalSnapshot() = runBlocking {
        val failNextWrite = AtomicBoolean(false)
        val failingPreferences = object : SharedPreferences by preferences {
            override fun edit(): SharedPreferences.Editor {
                val editor = preferences.edit()
                return object : SharedPreferences.Editor by editor {
                    override fun commit(): Boolean {
                        val committed = editor.commit()
                        return committed && !failNextWrite.getAndSet(false)
                    }
                }
            }
        }
        val repository = WalletRepository({ CardStorage(failingPreferences) }, scope)
        withTimeout(5_000) { repository.state.filterNotNull().first() }
        val card = LoyaltyCard(id = "first", storeName = "Магазин", number = "00123")
        failNextWrite.set(true)
        instrumentation.runOnMainSync { repository.add(card) }
        withTimeout(5_000) { repository.hasFailure.first { it } }
        instrumentation.runOnMainSync { repository.delete(card) }
        withTimeout(5_000) {
            while (repository.hasFailure.value || storage.load().isNotEmpty()) delay(10)
        }
    }
}
