package com.example.mywallet.ui.cards

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.mywallet.R
import com.example.mywallet.data.LoyaltyCard

@Composable
internal fun CardAddFlow(
    draft: CardCaptureResult,
    cards: List<LoyaltyCard>,
    onDismiss: () -> Unit,
    onSave: (LoyaltyCard) -> Unit
) {
    var stage by rememberSaveable { mutableStateOf(if (draft.storeName != null && !draft.manualEntry) "confirm" else "picker") }
    var chosenStore by rememberSaveable { mutableStateOf("") }
    var confirmedRecognition by rememberSaveable { mutableStateOf(false) }
    val dismiss = onDismiss
    fun selectStore(store: String, recognized: Boolean) {
        chosenStore = store
        confirmedRecognition = recognized
        stage = "details"
    }
    when (stage) {
        "confirm" -> WalletFlowDialog(
            onDismissRequest = dismiss,
            title = { Text(stringResource(R.string.confirm_card_store, draft.storeName.orEmpty())) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        draft.frontPhotoUri?.let { CardSideImage(it, stringResource(R.string.card_front), Modifier.weight(1f).height(110.dp), 480) }
                        draft.backPhotoUri?.let { CardSideImage(it, stringResource(R.string.card_back), Modifier.weight(1f).height(110.dp), 480) }
                    }
                    Text(stringResource(R.string.confirm_card_store_hint))
                }
            },
            confirmButton = { WalletPrimaryButton(onClick = { selectStore(requireNotNull(draft.storeName), recognized = true) }) { Text(stringResource(R.string.yes)) } },
            dismissButton = { WalletSecondaryButton(onClick = { confirmedRecognition = false; stage = "picker" }) {
                Text(stringResource(R.string.no))
            } }
        )
        "picker" -> StorePickerDialog(
            message = if (draft.storeName == null && !draft.manualEntry) stringResource(R.string.capture_store_unknown) else null,
            onDismiss = {
                if (draft.storeName != null && !draft.manualEntry) stage = "confirm" else onDismiss()
            },
            onSelect = { selectStore(it, recognized = false) }
        )
        "details" -> AddCardDialog(
            initialStore = chosenStore,
            cards = cards,
            initialNumber = draft.codes.singleOrNull()?.value.orEmpty(),
            initialFormat = draft.codes.singleOrNull()?.format,
            initialCodes = draft.codes.takeIf { it.size > 1 }.orEmpty(),
            onDismiss = onDismiss,
            onBack = { stage = if (confirmedRecognition) "confirm" else "picker" },
            onSave = onSave
        )
    }
}
