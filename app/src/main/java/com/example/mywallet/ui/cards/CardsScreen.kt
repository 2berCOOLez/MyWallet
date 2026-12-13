package com.example.mywallet.ui.cards

import com.example.mywallet.R
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mywallet.data.CardPhotoStorage
import com.example.mywallet.data.LoyaltyCard
import com.example.mywallet.data.containsDuplicateCard
import com.example.mywallet.data.StoreCatalog
import com.example.mywallet.data.inCardOrder
import com.example.mywallet.data.matchesWalletSearch
import com.example.mywallet.data.searchCards
import com.example.mywallet.code.CardCodeEncoder
import com.example.mywallet.code.CardCodeFormat
import com.example.mywallet.code.ScannedCardCode
import com.example.mywallet.ui.theme.MyWalletTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val StoreIconShape = RoundedCornerShape(14.dp)
private val StoreIconSize = 44.dp

@Composable
fun CardsScreen(
    cards: List<LoyaltyCard>,
    onAddCard: (LoyaltyCard) -> Unit,
    onEditCard: (LoyaltyCard) -> Unit = {},
    onDeleteCard: (LoyaltyCard) -> Unit = {},
    onRestoreCard: (LoyaltyCard, Int) -> Unit = { _, _ -> },
    onReorderCards: (List<String>, Boolean) -> Unit = { _, _ -> },
    allCardOrder: List<String> = emptyList(),
    favoriteCardOrder: List<String> = emptyList()
) {
    var cardQuery by rememberSaveable { mutableStateOf("") }
    val pagerState = rememberPagerState(pageCount = { 2 })
    val favoritesOnly = pagerState.currentPage == 1
    var pendingAdd by rememberSaveable { mutableStateOf<CardCaptureResult?>(null) }
    val context = LocalContext.current
    val resources = LocalResources.current
    val captureCard = rememberLauncherForActivityResult(CardCaptureContract()) { result -> pendingAdd = result }
    var selectedCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingCardId by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var deletionJob by remember { mutableStateOf<Job?>(null) }
    val selectedCard = remember(cards, selectedCardId) {
        selectedCardId?.let { id -> cards.firstOrNull { it.id == id } }
    }
    val favoriteCount = remember(cards) { cards.count { it.isFavorite } }

    val deleteCard: (LoyaltyCard) -> Unit = { card ->
        val index = cards.indexOfFirst { it.id == card.id }
        deletionJob?.cancel()
        onDeleteCard(card)
        deletionJob = scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = resources.getString(R.string.card_deleted, card.storeName),
                actionLabel = resources.getString(R.string.undo),
                withDismissAction = true,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) onRestoreCard(card, index)
        }
    }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val openCard: (LoyaltyCard) -> Unit = { keyboard?.hide(); focusManager.clearFocus(); selectedCardId = it.id }
    val editCard: (LoyaltyCard) -> Unit = { editingCardId = it.id }
    val toggleFavorite: (LoyaltyCard) -> Unit = { onEditCard(it.copy(isFavorite = !it.isFavorite)) }

    BackHandler(enabled = cardQuery.isNotEmpty() && selectedCardId == null && editingCardId == null && pendingAdd == null) {
        cardQuery = ""
        focusManager.clearFocus()
    }
    WalletHome(
        title = stringResource(R.string.my_cards),
        addLabel = stringResource(R.string.add_card),
        allLabel = stringResource(R.string.all_cards),
        favoritesLabel = stringResource(R.string.favorites),
        cardCount = cards.size,
        favoriteCount = favoriteCount,
        favoritesOnly = favoritesOnly,
        onAdd = { captureCard.launch(Unit) },
        query = cardQuery,
        onQueryChange = { cardQuery = it },
        searchPlaceholder = stringResource(R.string.find_card_placeholder),
        searchLabel = stringResource(R.string.search_cards),
        clearSearchLabel = stringResource(R.string.clear),
        onSelectFavorites = { favorites -> scope.launch { pagerState.animateScrollToPage(if (favorites) 1 else 0) } },
        searchIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        snackbar = { SnackbarHost(snackbarHostState) }
    ) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 24.dp,
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("cardPages"),
            verticalAlignment = Alignment.Top
        ) { page ->
            val pageFavoritesOnly = page == 1
            val visibleCards = remember(cards, cardQuery, pageFavoritesOnly, allCardOrder, favoriteCardOrder) {
                cards.searchCards(cardQuery, favoritesOnly = pageFavoritesOnly)
                    .inCardOrder(if (pageFavoritesOnly) favoriteCardOrder else allCardOrder)
            }
            if (cards.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(80.dp).background(
                            MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(24.dp)
                        ), contentAlignment = Alignment.Center
                    ) { Text("+", fontSize = 36.sp, color = MaterialTheme.colorScheme.primary) }
                    Text(
                        stringResource(R.string.empty_cards), modifier = Modifier.padding(top = 20.dp),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        stringResource(R.string.scan_or_enter), modifier = Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else if (visibleCards.isEmpty()) {
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(stringResource(if (cardQuery.isNotBlank()) R.string.cards_not_found else R.string.empty_favorites), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(if (cardQuery.isNotBlank()) R.string.try_another_query else R.string.favorites_hint),
                        modifier = Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                key(pageFavoritesOnly) {
                    WalletCardList(
                        cards = visibleCards,
                        modifier = Modifier.fillMaxSize(),
                        onOpenCard = openCard,
                        onToggleFavorite = toggleFavorite,
                        onReorder = if (cardQuery.isBlank()) {
                            { reordered -> onReorderCards(reordered.map { it.id }, pageFavoritesOnly) }
                        } else null
                    )
                }
            }
        }
    }
    selectedCard?.let { card ->
        CardDetailsSheet(
            card = card,
            onDismiss = { selectedCardId = null },
            onToggleFavorite = { toggleFavorite(card) },
            onEdit = { selectedCardId = null; editCard(card) },
            onDelete = { selectedCardId = null; deleteCard(card) }
        )
    }
    val editingCard = remember(cards, editingCardId) {
        editingCardId?.let { id -> cards.firstOrNull { it.id == id } }
    }
    editingCard?.let { card ->
        AddCardDialog(
            initialStore = card.storeName,
            cards = cards,
            existingCard = card,
            onDismiss = { editingCardId = null },
            onBack = { editingCardId = null },
            onSave = {
                onEditCard(it)
                editingCardId = null
            }
        )
    }
    pendingAdd?.let { draft ->
        CardAddFlow(
            draft = draft,
            cards = cards,
            onDismiss = {
                pendingAdd = null
                scope.launch(Dispatchers.IO) {
                    CardPhotoStorage.discardDraft(context, listOfNotNull(draft.frontPhotoUri, draft.backPhotoUri))
                }
            },
            onSave = { card ->
                onAddCard(card)
                pendingAdd = null
                scope.launch(Dispatchers.IO) {
                    CardPhotoStorage.discardDraft(context, listOfNotNull(draft.frontPhotoUri, draft.backPhotoUri))
                }
            }
        )
    }
}

@Composable
internal fun FavoriteCardButton(card: LoyaltyCard, onClick: () -> Unit) {
    IconToggleButton(checked = card.isFavorite, onCheckedChange = { onClick() }) {
        Icon(
            painterResource(if (card.isFavorite) com.example.mywallet.R.drawable.ic_star
                else com.example.mywallet.R.drawable.ic_star_outline),
            contentDescription = if (card.isFavorite) stringResource(R.string.remove_favorite, card.storeName)
                else stringResource(R.string.add_favorite, card.storeName),
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
internal fun StoreBadge(storeName: String) {
    Box(
        Modifier.size(StoreIconSize).background(walletEditorColor(storeName, null), StoreIconShape)
            .semantics(mergeDescendants = true) {
                contentDescription = storeName
            },
        contentAlignment = Alignment.Center
    ) {
        Text(walletStoreInitial(storeName), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
    }
}

@Composable
internal fun StorePickerDialog(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    message: String? = null
) {
    var query by rememberSaveable { mutableStateOf("") }
    val resources = LocalResources.current
    val stores = remember(query) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) StoreCatalog else StoreCatalog.filter { it.matchesWalletSearch(trimmedQuery) }
    }
    WalletFlowSheet(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_store)) },
        scrollable = false,
        footer = { WalletSecondaryButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.cancel)) } }
    ) {
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        WalletTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.search_store)) }, singleLine = true,
            trailingIcon = {
                if (query.isNotEmpty()) {
                    TextButton(onClick = { query = "" }) { Text(stringResource(R.string.clear)) }
                }
            }
        )
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(stores, key = { it }) { store ->
                TextButton(
                    onClick = { onSelect(store) }, modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    StoreBadge(store)
                    Spacer(Modifier.width(12.dp))
                    Text(store, modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurface)
                }
            }
            if (stores.isEmpty()) {
                item { Text(stringResource(R.string.store_not_found), modifier = Modifier.padding(12.dp)) }
            }
            item {
                TextButton(
                    onClick = { onSelect(query.trim().ifBlank { resources.getString(R.string.other_store) }) }, modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Box(
                        Modifier.size(StoreIconSize)
                            .background(Color(0xFFF0F0F0), StoreIconShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+", fontSize = 28.sp, color = Color(0xFFAAAAAA))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.other_store), modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
internal fun AddCardDialog(
    initialStore: String,
    cards: List<LoyaltyCard>,
    existingCard: LoyaltyCard? = null,
    initialNumber: String = "",
    initialFormat: CardCodeFormat? = null,
    initialCodes: List<ScannedCardCode> = emptyList(),
    onDismiss: () -> Unit,
    onBack: () -> Unit,
    onSave: (LoyaltyCard) -> Unit
) {
    var storeName by rememberSaveable(existingCard?.id, initialStore) { mutableStateOf(initialStore) }
    var number by rememberSaveable(existingCard?.id, initialNumber) { mutableStateOf(existingCard?.number ?: initialNumber) }
    var format by rememberSaveable(existingCard?.id) { mutableStateOf(existingCard?.codeFormat ?: initialFormat ?: CardCodeFormat.QR) }
    var customColorIndex by rememberSaveable(existingCard?.id) { mutableStateOf(existingCard?.customColorIndex) }
    var showStorePicker by rememberSaveable { mutableStateOf(false) }
    var detectedCodes by remember(existingCard?.id, initialStore) { mutableStateOf(initialCodes) }
    var scannerError by remember { mutableStateOf<String?>(null) }
    val resources = LocalResources.current
    val scanner = rememberLauncherForActivityResult(CardScanContract(allowGallery = false)) { result ->
        if (result.value != null) {
            val scannedFormat = CardCodeFormat.entries.firstOrNull { it.barcodeFormat.name == result.formatName }
            if (scannedFormat != null) {
                number = result.value
                format = scannedFormat
                scannerError = null
            } else scannerError = resources.getString(R.string.scanner_read_failed)
        } else if (result.permissionDenied) scannerError = resources.getString(R.string.camera_permission_denied)
    }
    val validationState = remember(number, format) { mutableStateOf<Boolean?>(null) }
    val validation = validationState.value
    LaunchedEffect(validationState) {
        validationState.value = withContext(Dispatchers.Default) {
            runCatching { CardCodeEncoder.validate(number, format) }.isSuccess
        }
    }
    val duplicateState = remember(cards, storeName, number, format, existingCard?.id) { mutableStateOf<Boolean?>(null) }
    val isDuplicate = duplicateState.value
    LaunchedEffect(duplicateState) {
        duplicateState.value = withContext(Dispatchers.Default) {
            cards.containsDuplicateCard(storeName, number, format, existingCard?.id)
        }
    }
    var confirmDuplicate by remember(storeName, number, format) { mutableStateOf(false) }
    val fallbackColorIndex = existingCard?.colorIndex ?: 0
    val saveCard: () -> Unit = {

        onSave(existingCard?.copy(storeName = storeName.trim(), number = number, codeFormat = format,
            customColorIndex = customColorIndex)
            ?: LoyaltyCard(storeName = storeName.trim(), number = number, codeFormat = format,
                customColorIndex = customColorIndex, colorIndex = fallbackColorIndex))
    }
    val brand = remember(storeName) { walletBrandForName(storeName) }
    WalletCardEditor(
        storeName = storeName, number = number,
        onNumberChange = { number = it; scannerError = null },
        title = stringResource(R.string.card_editor_title), namePlaceholder = stringResource(R.string.card_name_placeholder),
        numberLabel = stringResource(R.string.card_number), backLabel = stringResource(R.string.scanner_back),
        saveLabel = stringResource(R.string.save), chooseStoreLabel = stringResource(R.string.choose_store),
        scanLabel = stringResource(R.string.scan_code),
        autoColorLabel = stringResource(R.string.card_color_automatic),
        colorLabels = listOf(R.string.color_red, R.string.color_blue, R.string.color_purple,
            R.string.color_green, R.string.color_orange, R.string.color_graphite).map { stringResource(it) },
        selectedColor = customColorIndex, onSelectColor = { customColorIndex = it },
        badgeLabel = stringResource(R.string.store_badge_description, brand?.name ?: storeName),
        formatTitle = stringResource(R.string.code_format),
        formats = CardCodeFormat.entries.map { WalletFormatOption(it.name, it.label) },
        selectedFormat = format.name, moreLabel = stringResource(R.string.more_formats),
        onSelectFormat = { id -> format = CardCodeFormat.valueOf(id) },
        canSave = storeName.isNotBlank() && number.isNotBlank() && validation == true && isDuplicate != null,
        error = if (number.isNotBlank() && validation == false) {
            stringResource(if (format == CardCodeFormat.EAN_13) R.string.ean13_invalid else R.string.code_invalid)
        } else scannerError,
        onSave = { if (isDuplicate == true) confirmDuplicate = true else saveCard() },
        onBack = onBack, onDismiss = onDismiss, onChooseStore = { showStorePicker = true }, onScan = { scanner.launch(Unit) }
    )
    if (showStorePicker) StorePickerDialog(onDismiss = { showStorePicker = false }, onSelect = {
        storeName = it
        showStorePicker = false
    })
    if (detectedCodes.isNotEmpty()) {
        WalletFlowDialog(
            onDismissRequest = { detectedCodes = emptyList() },
            title = { Text(stringResource(R.string.choose_detected_code)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.check_detected_code))
                    detectedCodes.forEach { code ->
                        TextButton(onClick = {
                            number = code.value
                            format = code.format
                            detectedCodes = emptyList()
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text("${code.format.label}: ${code.value}")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { detectedCodes = emptyList() }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (confirmDuplicate) {
        WalletFlowDialog(
            onDismissRequest = { confirmDuplicate = false },
            title = { Text(stringResource(R.string.duplicate_title)) },
            text = {
                Text(stringResource(R.string.duplicate_message, storeName.trim()) +
                    if (existingCard == null) stringResource(R.string.duplicate_add_question) else stringResource(R.string.duplicate_save_question))
            },
            confirmButton = {
                TextButton(onClick = { confirmDuplicate = false; saveCard() }) {
                    Text(if (existingCard == null) stringResource(R.string.duplicate_add) else stringResource(R.string.duplicate_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDuplicate = false }) { Text(stringResource(R.string.back_to_card)) }
            }
        )
    }
}

@Preview(showBackground = true, locale = "ru")
@Composable
private fun EmptyCardsScreenPreview() {
    MyWalletTheme { CardsScreen(cards = emptyList(), onAddCard = {}) }
}

@Preview(name = "Light Glass", showBackground = true, locale = "ru")
@Composable
private fun PopulatedCardsScreenPreview() {
    MyWalletTheme {
        CardsScreen(
            cards = listOf(
                LoyaltyCard(id = "magnit", storeName = "Магнит", number = "001234", isFavorite = true),
                LoyaltyCard(id = "lenta", storeName = "Лента", number = "005678"),
                LoyaltyCard(id = "vkusvill", storeName = "ВкусВилл", number = "009876"),
                LoyaltyCard(id = "pyaterochka", storeName = "Пятёрочка", number = "005432")
            ),
            onAddCard = {}
        )
    }
}
