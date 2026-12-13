package com.example.mywallet.ui.cards

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.mywallet.R
import com.example.mywallet.data.LoyaltyCard

@Composable
internal fun WalletCardList(
    cards: List<LoyaltyCard>,
    onOpenCard: (LoyaltyCard) -> Unit,
    onToggleFavorite: (LoyaltyCard) -> Unit,
    modifier: Modifier = Modifier,
    onReorder: ((List<LoyaltyCard>) -> Unit)? = null
) {
    WalletReorderableList(
        cards = cards,
        cardId = { it.id },
        moveUpLabel = stringResource(R.string.move_up),
        moveDownLabel = stringResource(R.string.move_down),
        modifier = modifier,
        onReorder = onReorder
    ) { card, dragging ->
        WalletCardTile(
            storeName = card.storeName,
            number = card.number,
            favorite = card.isFavorite,
            favoriteLabel = stringResource(if (card.isFavorite) R.string.remove_favorite else R.string.add_favorite, card.storeName),
            style = walletCardStyle(card.storeName, card.customColorIndex, card.colorIndex),
            badgeLabel = stringResource(R.string.store_badge_description, card.storeName),
            onClick = { onOpenCard(card) },
            onToggleFavorite = { onToggleFavorite(card) },
            isDragging = dragging
        )
    }
}
