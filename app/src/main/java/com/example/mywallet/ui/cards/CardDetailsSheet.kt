package com.example.mywallet.ui.cards

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.mywallet.R
import com.example.mywallet.data.LoyaltyCard

@Composable
internal fun CardDetailsSheet(
    card: LoyaltyCard,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var showPhotos by rememberSaveable(card.id) { mutableStateOf(false) }
    WalletDetailsSheet(
        storeName = card.storeName,
        number = card.number,
        editLabel = stringResource(R.string.edit_card_action),
        deleteLabel = stringResource(R.string.delete),
        copyLabel = stringResource(R.string.copy_card_number),
        badgeLabel = stringResource(R.string.store_badge_description, card.storeName),
        customColorIndex = card.customColorIndex,
        favorite = card.isFavorite,
        favoriteLabel = stringResource(if (card.isFavorite) R.string.remove_favorite else R.string.add_favorite, card.storeName),
        onToggleFavorite = onToggleFavorite,
        onDismiss = onDismiss,
        onEdit = onEdit,
        onDelete = onDelete,
        shareAction = { CardShareButton(card) },
        barcode = { modifier ->
            ScannerScreenBrightness()
            CardCodeImage(card, modifier)
        },
        photos = {
            if (card.photoUri != null || card.backPhotoUri != null) {
                WalletSecondaryButton(onClick = { showPhotos = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.view_card_photos)) }
            }
        }
    )
    if (showPhotos) CardPhotoViewer(card.photoUri, card.backPhotoUri, onDismiss = { showPhotos = false })
}
