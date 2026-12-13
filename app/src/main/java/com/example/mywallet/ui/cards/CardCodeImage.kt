package com.example.mywallet.ui.cards

import com.example.mywallet.R
import androidx.compose.ui.res.stringResource
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.example.mywallet.code.CardCodeEncoder
import com.example.mywallet.code.CardCodeFormat
import com.example.mywallet.data.LoyaltyCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

@Composable
internal fun CardCodeImage(card: LoyaltyCard, modifier: Modifier = Modifier) {
    val code = remember(card.number, card.codeFormat) { CardCodeImageKey(card.number, card.codeFormat) }

    val imageState by key(code) {
        produceState<CardCodeImageState>(
            CardCodeImageCache.get(code)?.let { CardCodeImageState.Ready(it) } ?: CardCodeImageState.Loading
        ) {
            if (value !is CardCodeImageState.Ready) {
                value = withContext(Dispatchers.Default) {
                    try {
                        CardCodeImageState.Ready(CardCodeImageCache.load(code))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        CardCodeImageState.Failed
                    }
                }
            }
        }
    }
    val imageModifier = modifier.fillMaxWidth().aspectRatio(
        if (card.codeFormat == CardCodeFormat.QR) 1f else 3.2f
    ).background(Color.White)
    when (val state = imageState) {
        is CardCodeImageState.Ready -> Image(
            bitmap = state.image,
            contentDescription = stringResource(R.string.code_description, card.codeFormat.label, card.storeName),
            modifier = imageModifier,
            filterQuality = FilterQuality.None
        )
        CardCodeImageState.Loading -> Box(imageModifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(32.dp))
        }
        CardCodeImageState.Failed -> Text(
            stringResource(R.string.code_failed),
            color = MaterialTheme.colorScheme.error
        )
    }
}

private data class CardCodeImageKey(val number: String, val format: CardCodeFormat)

private sealed interface CardCodeImageState {
    data object Loading : CardCodeImageState
    data object Failed : CardCodeImageState
    data class Ready(val image: ImageBitmap) : CardCodeImageState
}

private object CardCodeImageCache {

    private val images = object : LruCache<CardCodeImageKey, ImageBitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: CardCodeImageKey, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun get(code: CardCodeImageKey): ImageBitmap? = images.get(code)

    suspend fun load(code: CardCodeImageKey): ImageBitmap {
        get(code)?.let { return it }
        val matrix = CardCodeEncoder.encode(code.number, code.format)
        val pixels = IntArray(matrix.width * matrix.height)
        val context = currentCoroutineContext()
        for (y in 0 until matrix.height) {
            context.ensureActive()
            val rowOffset = y * matrix.width
            for (x in 0 until matrix.width) {
                pixels[rowOffset + x] = if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
        bitmap.prepareToDraw()
        return bitmap.asImageBitmap().also { images.put(code, it) }
    }
}
