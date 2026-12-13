package com.example.mywallet.ui.cards

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.mywallet.R
import com.example.mywallet.data.CardPhotoStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun CardSideImage(uri: String, description: String, modifier: Modifier, maxSize: Int = 1600) {
    val context = LocalContext.current
    val bitmap by key(uri, maxSize) {
        produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, context) {
            value = withContext(Dispatchers.IO) {
                try {
                    CardPhotoStorage.loadThumbnail(context, Uri.parse(uri), maxSize)?.asImageBitmap()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) { null }
            }
        }
    }
    Box(modifier.clip(RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(bitmap!!, description, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        else Text(stringResource(R.string.photo_unavailable), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun CardPhotoViewer(front: String?, back: String?, onDismiss: () -> Unit) {
    var showBack by rememberSaveable { mutableStateOf(front == null) }
    val uri = if (showBack) back else front
    WalletFlowDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.card_photos)) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (front != null) FilterChip(selected = !showBack, onClick = { showBack = false },
                        label = { Text(stringResource(R.string.card_front)) })
                    if (back != null) FilterChip(selected = showBack, onClick = { showBack = true },
                        label = { Text(stringResource(R.string.card_back)) })
                }
                if (uri != null) CardSideImage(uri,
                    stringResource(if (showBack) R.string.card_back else R.string.card_front),
                    Modifier.fillMaxWidth().height(240.dp))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.got_it)) } }
    )
}
