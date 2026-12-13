package com.example.mywallet.ui.cards

import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mywallet.R
import com.example.mywallet.data.LoyaltyCard
import com.example.mywallet.data.searchCards

@Composable
internal fun CardSearchScreen(
    cards: List<LoyaltyCard>,
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    onOpenCard: (LoyaltyCard) -> Unit,
    onToggleFavorite: (LoyaltyCard) -> Unit
) {
    val results = remember(cards, query) { cards.searchCards(query) }
    BackHandler(onBack = onBack)
    Scaffold(
        modifier = Modifier.imePadding(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 24.dp)) {
            CardSearchHeader(query, onQueryChange, onBack)
            Text(
                if (query.isBlank()) stringResource(R.string.all_added_cards) else stringResource(R.string.cards_found, results.size),
                modifier = Modifier.padding(top = 12.dp, bottom = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (results.isEmpty()) {
                Column(
                    Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (cards.isEmpty()) {
                        Box(
                            Modifier.size(80.dp).background(
                                MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(24.dp)
                            ), contentAlignment = Alignment.Center
                        ) { Text("+", fontSize = 36.sp, color = MaterialTheme.colorScheme.primary) }
                    }
                    Text(
                        if (cards.isEmpty()) stringResource(R.string.no_added_cards) else stringResource(R.string.cards_not_found),
                        modifier = Modifier.padding(top = if (cards.isEmpty()) 20.dp else 0.dp),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        if (cards.isEmpty()) stringResource(R.string.scan_or_enter)
                        else stringResource(R.string.try_another_query),
                        modifier = Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                WalletCardList(
                    cards = results,
                    modifier = Modifier.weight(1f),
                    onOpenCard = onOpenCard,
                    onToggleFavorite = onToggleFavorite
                )
            }
        }
    }
}

@Composable
private fun CardSearchHeader(query: String, onQueryChange: (String) -> Unit, onBack: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.close_search))
        }
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
            label = { Text(stringResource(R.string.search_my_cards)) },
            placeholder = {
                Text(stringResource(R.string.store_or_number), fontSize = 13.sp, maxLines = 1)
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            trailingIcon = {
                if (query.isNotEmpty()) {
                    TextButton(onClick = { onQueryChange("") }) { Text(stringResource(R.string.clear)) }
                }
            }
        )
    }
}
