package com.example.mywallet.ui.cards

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.mywallet.R
import com.example.mywallet.code.CardCodeEncoder
import com.example.mywallet.data.LoyaltyCard
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun CardShareButton(card: LoyaltyCard) {
    val context = LocalContext.current
    val shareLabel = stringResource(R.string.share_card)
    val scope = rememberCoroutineScope()
    var preparing by remember { mutableStateOf(false) }
    IconButton(
        enabled = !preparing,
        onClick = {
            preparing = true
            scope.launch {
                try {
                    val send = withContext(Dispatchers.IO) { createCardShareIntent(context, card) }
                    context.startActivity(Intent.createChooser(send, shareLabel))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    Toast.makeText(context, R.string.share_card_failed, Toast.LENGTH_SHORT).show()
                } finally {
                    preparing = false
                }
            }
        },
        modifier = Modifier.size(40.dp).background(Color(0xFFF1F5F9), CircleShape)
    ) {
        Icon(painterResource(R.drawable.ic_share), shareLabel,
            modifier = Modifier.size(22.dp), tint = Color(0xFF64748B))
    }
}

// Call off the main thread: generate a lossless, scannable image with the encoder's quiet zone.
internal fun createCardShareIntent(context: Context, card: LoyaltyCard): Intent {
    val directory = File(context.cacheDir, "shared_codes")
    check(directory.isDirectory || directory.mkdirs())
    // Keep recent files available to receiving apps; discard abandoned exports after a day.
    val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
    directory.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
    val matrix = CardCodeEncoder.encode(card.number, card.codeFormat)
    val pixels = IntArray(matrix.width * matrix.height) { index ->
        if (matrix[index % matrix.width, index / matrix.width]) AndroidColor.BLACK else AndroidColor.WHITE
    }
    val bitmap = Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    val file = File.createTempFile("card-", ".png", directory)
    try {
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    } catch (error: Exception) {
        file.delete()
        throw error
    } finally {
        bitmap.recycle()
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.cardphotos", file)
    return Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, card.storeName)
        putExtra(Intent.EXTRA_TEXT, "${card.storeName}\n${card.number}")
        clipData = ClipData.newUri(context.contentResolver, card.storeName, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
