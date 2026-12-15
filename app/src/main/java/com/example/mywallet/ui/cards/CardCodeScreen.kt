package com.example.mywallet.ui.cards

import androidx.compose.ui.res.stringResource
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import com.example.mywallet.R
import com.example.mywallet.code.CardCodeFormat
import com.example.mywallet.data.LoyaltyCard
import com.example.mywallet.ui.theme.MyWalletTheme

@Composable
internal fun CardCodeScreen(
    card: LoyaltyCard,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    ScannerScreenBrightness()
    var showPhotos by rememberSaveable(card.id) { mutableStateOf(false) }
    if (showPhotos) CardPhotoViewer(card.photoUri, card.backPhotoUri, onDismiss = { showPhotos = false })

    Column(
        Modifier.fillMaxSize().background(Color.White).safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.scanner_back),
                    tint = Color.Black
                )
            }
            Text(
                card.storeName,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                style = MaterialTheme.typography.titleLarge,
                color = Color.Black,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            FavoriteCardButton(card, onToggleFavorite)
            CardShareButton(card)
        }
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            val aspectRatio = if (card.codeFormat == CardCodeFormat.QR) 1f else 3.2f
            val codeWidth = minOf(maxWidth, maxHeight * aspectRatio)
            CardCodeImage(card, Modifier.width(codeWidth))
        }
        if (card.photoUri != null || card.backPhotoUri != null) {
            androidx.compose.material3.TextButton(onClick = { showPhotos = true }) {
                Text(stringResource(R.string.view_card_photos))
            }
        }
        Text(
            card.number,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
            style = MaterialTheme.typography.titleMedium,
            color = Color.Black,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ScannerScreenBrightness() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window ?: view.context.findActivity()?.window
        val lifecycle = view.findViewTreeLifecycleOwner()?.lifecycle
        if (window == null || lifecycle == null) {
            onDispose { }
        } else {
            val previousBrightness = window.attributes.screenBrightness
            val previouslyKeptAwake = window.attributes.flags and
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0
            fun setScanning(active: Boolean) {
                window.attributes = window.attributes.apply {
                    screenBrightness = if (active) 1f else previousBrightness
                }
                if (active) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else if (!previouslyKeptAwake) {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
            val observer = LifecycleEventObserver { _, _ ->
                setScanning(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
            }
            lifecycle.addObserver(observer)
            setScanning(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
            onDispose {
                lifecycle.removeObserver(observer)
                setScanning(false)
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(showBackground = true, showSystemUi = true, locale = "ru")
@Composable
private fun CardCodeScreenPreview() {
    MyWalletTheme {
        CardCodeScreen(
            card = LoyaltyCard(storeName = "Пятёрочка", number = "001234567890"),
            onBack = {}
        )
    }
}
