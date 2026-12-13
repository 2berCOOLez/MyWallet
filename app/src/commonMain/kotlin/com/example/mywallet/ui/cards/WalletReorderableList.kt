package com.example.mywallet.ui.cards

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive

private class DragPosition(var index: Int = -1)

@Composable
internal fun <T> WalletReorderableList(
    cards: List<T>,
    cardId: (T) -> String,
    moveUpLabel: String,
    moveDownLabel: String,
    modifier: Modifier = Modifier,
    onReorder: ((List<T>) -> Unit)? = null,
    cardContent: @Composable (T, Boolean) -> Unit
) {
    val listState = rememberLazyListState()
    var orderedCards by remember(cards) { mutableStateOf(cards) }
    var draggedId by remember(cards) { mutableStateOf<String?>(null) }
    var dragTop by remember { mutableFloatStateOf(0f) }
    var dragHeight by remember { mutableFloatStateOf(0f) }
    val dragPosition = remember(cards) { DragPosition() }
    val latestReorder by rememberUpdatedState(onReorder)
    val latestCards by rememberUpdatedState(cards)
    val haptic = LocalHapticFeedback.current
    val edge = with(LocalDensity.current) { 64.dp.toPx() }
    val maxScrollSpeed = with(LocalDensity.current) { 900.dp.toPx() }
    val enabled = onReorder != null && cards.size > 1

    fun moveDraggedCard(id: String) {
        val from = dragPosition.index
        val layout = listState.layoutInfo
        val center = (dragTop + dragHeight / 2).coerceIn(
            layout.viewportStartOffset.toFloat(), layout.viewportEndOffset.toFloat()
        )
        var targetIndex = from
        var nearestDistance = Float.MAX_VALUE
        for (item in layout.visibleItemsInfo) {
            if (item.index >= orderedCards.size) continue
            val distance = kotlin.math.abs(center - (item.offset + item.size / 2f))
            if (distance < nearestDistance) {
                nearestDistance = distance
                targetIndex = item.index
            }
        }
        if (from in orderedCards.indices && cardId(orderedCards[from]) == id && from != targetIndex) {

            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
            orderedCards = orderedCards.toMutableList().apply {
                add(targetIndex, removeAt(from))
            }
            dragPosition.index = targetIndex
        }
    }

    LaunchedEffect(draggedId) {
        val id = draggedId ?: return@LaunchedEffect
        var previousFrame = withFrameNanos { it }
        while (isActive) {
            val frame = withFrameNanos { it }
            val seconds = ((frame - previousFrame) / 1_000_000_000f).coerceAtMost(0.05f)
            previousFrame = frame
            val layout = listState.layoutInfo
            val scroll = when {
                dragTop < layout.viewportStartOffset + edge ->
                    -((layout.viewportStartOffset + edge - dragTop) / edge).coerceIn(0f, 1f)
                dragTop + dragHeight > layout.viewportEndOffset - edge ->
                    ((dragTop + dragHeight - layout.viewportEndOffset + edge) / edge).coerceIn(0f, 1f)
                else -> 0f
            }
            if (scroll != 0f) listState.scrollBy(scroll * maxScrollSpeed * seconds)
            moveDraggedCard(id)
        }
    }

    LazyColumn(
        state = listState,
        userScrollEnabled = draggedId == null,
        modifier = modifier.pointerInput(listState, enabled, cards) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                try {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                    val item = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                        it.index < orderedCards.size && press.position.y >= it.offset &&
                            press.position.y <= it.offset + it.size
                    } ?: return@awaitEachGesture
                    draggedId = item.key as String
                    dragPosition.index = item.index
                    dragTop = item.offset.toFloat()
                    dragHeight = item.size.toFloat()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    while (true) {

                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == press.id }
                        if (change == null) {
                            orderedCards = latestCards
                            draggedId = null
                            break
                        }
                        if (change.changedToUpIgnoreConsumed()) {
                            change.consume()
                            draggedId?.let { moveDraggedCard(it) }
                            if (orderedCards != latestCards) latestReorder?.invoke(orderedCards)
                            draggedId = null
                            break
                        }
                        dragTop += change.positionChange().y
                        change.consume()

                    }
                } catch (cancelled: CancellationException) {
                    draggedId = null
                    orderedCards = latestCards
                    throw cancelled
                }
            }
        },
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 140.dp)
    ) {
        itemsIndexed(orderedCards, key = { _, card -> cardId(card) }, contentType = { _, _ -> "card" }) { position, card ->
            val dragging = draggedId == cardId(card)
            Box(
                Modifier.zIndex(if (dragging) 1f else 0f)
                    .animateItem(placementSpec = if (dragging) null else androidx.compose.animation.core.spring())
                    .graphicsLayer {
                        translationY = if (dragging) {
                            dragTop - (listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == cardId(card) }?.offset ?: dragTop.toInt())
                        } else 0f
                        scaleX = if (dragging) 1.02f else 1f
                        scaleY = if (dragging) 1.02f else 1f
                    }
                    .semantics {
                        if (enabled) {
                            customActions = buildList {
                                fun moveTo(target: Int) {
                                    val moved = orderedCards.toMutableList().apply { add(target, removeAt(position)) }
                                    latestReorder?.invoke(moved)
                                }
                                if (position > 0) add(CustomAccessibilityAction(moveUpLabel) { moveTo(position - 1); true })
                                if (position < orderedCards.lastIndex) add(CustomAccessibilityAction(moveDownLabel) { moveTo(position + 1); true })
                            }
                        }
                    }
            ) {
                cardContent(card, dragging)
            }
        }
    }
}
