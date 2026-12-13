package com.example.mywallet

import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mywallet.data.LoyaltyCard
import com.example.mywallet.ui.cards.CardsScreen
import com.example.mywallet.ui.theme.MyWalletTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

@LargeTest
@RunWith(AndroidJUnit4::class)
class WalletPerformanceTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val cardList = hasScrollToIndexAction() and
        SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    private val cards = List(100) { index ->
        LoyaltyCard(
            id = "performance-card-$index",
            storeName = "Perf card ${index.toString().padStart(3, '0')}",
            number = buildString {
                append("000${index.toString().padStart(3, '0')}|wallet-perf-$index|")
                repeat(24 + (index % 6) * 48) { position ->
                    append(('a'.code + (position + index) % 26).toChar())
                }
            }
        )
    }

    @Test
    fun compareCodeOpeningScrollingAndSearch() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val label = InstrumentationRegistry.getArguments().getString("perfLabel") ?: "unlabeled"
        compose.runOnUiThread {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                compose.activity.setShowWhenLocked(true)
                compose.activity.setTurnScreenOn(true)
            } else {
                @Suppress("DEPRECATION")
                compose.activity.window.addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            }
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        compose.setContent {
            MyWalletTheme { CardsScreen(cards = cards, onAddCard = {}) }
        }
        compose.waitUntil(timeoutMillis = 10_000) {
            runCatching {
                compose.onAllNodes(androidx.compose.ui.test.hasText("Мои карты"))
                    .fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
        compose.onNodeWithText("Мои карты").assertIsDisplayed()

        showCodeAndReturn(cards.lastIndex)
        val probe = FrameProbe(compose.activity.window)
        compose.runOnUiThread { probe.attach() }
        val imageLatencies = linkedMapOf<String, MutableList<Long>>()
        try {
            fun measure(phase: String, action: () -> Unit) {
                compose.waitForIdle()
                probe.begin(phase)
                try {
                    action()
                    compose.waitForIdle()
                    instrumentation.waitForIdleSync()

                    SystemClock.sleep(80)
                } finally {
                    probe.end()
                }
            }

            for (index in 0 until 12) {
                repeat(3) { opening ->

                    scrollToCard(index)
                    val phase = if (opening == 0) "qr_first_open_back" else "qr_reopen_back"
                    measure(phase) {
                        val elapsed = showCodeAndReturn(index, positionFirst = false)
                        imageLatencies.getOrPut(phase) { mutableListOf() }.add(elapsed)
                    }
                }
            }

            scrollToCard(0)
            measure("list_swipe_scroll") {
                repeat(6) {
                    compose.onNode(cardList).performTouchInput {
                        swipeUp(durationMillis = 350)
                    }
                    compose.waitForIdle()
                }
                repeat(6) {
                    compose.onNode(cardList).performTouchInput {
                        swipeDown(durationMillis = 350)
                    }
                    compose.waitForIdle()
                }
            }
            measure("list_index_scroll") {
                for (index in (0..95 step 5) + (95 downTo 0 step 5)) {
                    scrollToCard(index)
                }
            }

            scrollToCard(0)
            compose.onNodeWithContentDescription("Поиск карт").performClick()
            compose.onNodeWithText("Поиск по моим картам").assertIsDisplayed().performImeAction()
            compose.waitForIdle()
            measure("search_query_updates") {
                repeat(3) {
                    for (query in listOf("P", "Pe", "Perf", "Perf card 0", "Perf card 00",
                        "Perf card 005", "missing", "005", "card 09", "PERF CARD", "")) {
                        compose.onNodeWithText("Поиск по моим картам").performTextReplacement(query)
                        compose.onNodeWithText("Поиск по моим картам").assertTextContains(query)
                    }
                }
            }

            val samples = probe.snapshot()

            assertTrue("FrameMetrics must observe rendered app frames", samples.isNotEmpty())
            emit(label, "method", "fixture=100 qr_unique=12 qr_repeats=24 " +
                "main=input+animation+layout_measure+draw total=FrameMetrics.TOTAL_DURATION " +
                "units=ms percentiles=nearest_rank no_fps_threshold=true")
            for ((phase, frames) in samples.groupBy { it.phase }) {
                emit(label, phase, "frames=${frames.size} dropped_reports=${frames.sumOf { it.dropped }} " +
                    statistics("main", frames.map { it.mainNanos }) + " " +
                    statistics("total", frames.map { it.totalNanos }) + " " +
                    statistics("unknown_delay", frames.map { it.unknownDelayNanos }))
            }
            for ((phase, latencies) in imageLatencies) {
                emit(label, "${phase}_latency", "operations=${latencies.size} " +
                    statistics("click_to_image", latencies))
            }
        } finally {
            compose.runOnUiThread { probe.detach() }
            probe.close()
        }
    }

    private fun scrollToCard(index: Int) {
        compose.onNode(cardList).performScrollToIndex(index)
        compose.onNodeWithText(cards[index].storeName).assertIsDisplayed()
    }

    private fun showCodeAndReturn(index: Int, positionFirst: Boolean = true): Long {
        if (positionFirst) scrollToCard(index)
        val card = cards[index]
        val started = SystemClock.elapsedRealtimeNanos()
        compose.onNodeWithText(card.storeName).performClick()
        val imageDescription = "QR, карта ${card.storeName}"
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasContentDescription(imageDescription)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription(imageDescription).assertIsDisplayed()
        val elapsed = SystemClock.elapsedRealtimeNanos() - started
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.onNodeWithText("Мои карты").assertIsDisplayed()
        return elapsed
    }

    private fun statistics(prefix: String, values: List<Long>): String {
        val sorted = values.sorted()
        fun percentile(fraction: Double): String = milliseconds(
            sorted[(ceil(sorted.size * fraction).toInt() - 1).coerceIn(sorted.indices)]
        )
        return "${prefix}_p50=${percentile(0.50)} ${prefix}_p95=${percentile(0.95)} " +
            "${prefix}_p99=${percentile(0.99)} ${prefix}_max=${milliseconds(sorted.last())}"
    }

    private fun milliseconds(nanos: Long): String = String.format(Locale.US, "%.3f", nanos / 1_000_000.0)

    private fun emit(label: String, phase: String, details: String) {
        val line = "WALLET_PERF label=$label phase=$phase $details"
        Log.i("WalletPerformance", line)
        InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply {
            putString("stream", "$line\n")
        })
    }

    private data class FrameSample(
        val phase: String,
        val mainNanos: Long,
        val totalNanos: Long,
        val unknownDelayNanos: Long,
        val dropped: Int
    )

    private class FrameProbe(private val window: Window) {
        private val thread = HandlerThread("WalletPerformanceFrames").apply { start() }
        private val handler = Handler(thread.looper)

        private val samples = mutableListOf<FrameSample>()
        private var phase: String? = null
        private val listener = Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
            phase?.let { current ->
                fun duration(id: Int): Long = metrics.getMetric(id).coerceAtLeast(0L)
                samples.add(FrameSample(
                    phase = current,
                    mainNanos = duration(FrameMetrics.INPUT_HANDLING_DURATION) +
                        duration(FrameMetrics.ANIMATION_DURATION) +
                        duration(FrameMetrics.LAYOUT_MEASURE_DURATION) + duration(FrameMetrics.DRAW_DURATION),
                    totalNanos = duration(FrameMetrics.TOTAL_DURATION),
                    unknownDelayNanos = duration(FrameMetrics.UNKNOWN_DELAY_DURATION),
                    dropped = dropped
                ))
            }
        }

        fun attach() = window.addOnFrameMetricsAvailableListener(listener, handler)
        fun detach() = window.removeOnFrameMetricsAvailableListener(listener)
        fun begin(name: String) = onCallbackThread { phase = name }
        fun end() = onCallbackThread { phase = null }
        fun snapshot(): List<FrameSample> = onCallbackThread { samples.toList() }

        private fun <T> onCallbackThread(action: () -> T): T {
            val task = FutureTask(Callable { action() })
            check(handler.post(task))
            return task.get(5, TimeUnit.SECONDS)
        }

        fun close() {
            thread.quitSafely()
            thread.join(5_000)
        }
    }
}
