package com.example.mywallet.ui.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mywallet.ui.theme.WalletColors

@Composable
internal fun WalletPrimaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(
            containerColor = WalletColors.Text, contentColor = Color.White,
            disabledContainerColor = Color(0xFFE2E8F0), disabledContentColor = WalletColors.Secondary), content = content)
}

@Composable
internal fun WalletSecondaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFFF1F5F9), contentColor = WalletColors.Text,
            disabledContainerColor = Color(0xFFF1F5F9), disabledContentColor = WalletColors.Secondary), content = content)
}

@Composable
internal fun WalletTextField(
    value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, label: @Composable (() -> Unit)? = null, singleLine: Boolean = true,
    supportingText: @Composable (() -> Unit)? = null, trailingIcon: @Composable (() -> Unit)? = null,
    isError: Boolean = false
) {
    TextField(value = value, onValueChange = onValueChange, modifier = modifier.fillMaxWidth(),
        enabled = enabled, label = label, singleLine = singleLine, supportingText = supportingText,
        trailingIcon = trailingIcon, isError = isError, shape = RoundedCornerShape(14.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color(0xFFF1F5F9), unfocusedContainerColor = Color(0xFFF1F5F9),
            disabledContainerColor = Color(0xFFF1F5F9), errorContainerColor = Color(0xFFF1F5F9),
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent, errorIndicatorColor = Color.Transparent,
            focusedTextColor = WalletColors.Text, unfocusedTextColor = WalletColors.Text,
            cursorColor = WalletColors.Text, focusedLabelColor = WalletColors.Secondary,
            unfocusedLabelColor = WalletColors.Secondary))
}

@Composable
internal fun WalletBackButton(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    IconButton(onClick = onClick, enabled = enabled,
        modifier = Modifier.size(48.dp).semantics { contentDescription = label }.background(Color(0xFFF1F5F9), CircleShape)) {
        androidx.compose.foundation.Canvas(Modifier.size(24.dp)) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(size.width * 0.6f, size.height * 0.2f)
                lineTo(size.width * 0.3f, size.height * 0.5f)
                lineTo(size.width * 0.6f, size.height * 0.8f)
            }
            drawPath(path, WalletColors.Text, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WalletFlowSheet(
    onDismissRequest: () -> Unit, title: @Composable () -> Unit,
    modifier: Modifier = Modifier, scrollable: Boolean = true, dismissEnabled: Boolean = true,
    backLabel: String? = null, onBack: (() -> Unit)? = null, backEnabled: Boolean = true,
    footer: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit
) {
    val latestDismissEnabled by rememberUpdatedState(dismissEnabled)
    BoxWithConstraints(Modifier.fillMaxSize()) {

        val contentHeight = maxHeight * 0.95f
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
                confirmValueChange = { latestDismissEnabled || it != SheetValue.Hidden }),
            containerColor = Color.White,
            contentColor = WalletColors.Text,
            dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFFCBD5E1)) }
        ) {
            Column(modifier.fillMaxWidth().height(contentHeight).imePadding().padding(horizontal = 24.dp)) {
                Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (onBack != null && backLabel != null) WalletBackButton(backLabel, onBack, backEnabled)
                    ProvideTextStyle(MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)) { title() }
                }
                WalletSheetScrollBoundary { boundary ->
                    Column(Modifier.weight(1f).fillMaxWidth().then(boundary).then(
                        if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                        verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
                }
                Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 16.dp)) { footer() }
            }
        }
    }
}

@Composable
internal fun WalletFlowDialog(
    onDismissRequest: () -> Unit, title: @Composable () -> Unit,
    text: @Composable () -> Unit, confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null
) {
    WalletFlowSheet(onDismissRequest, title, footer = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            dismissButton?.invoke()
            confirmButton()
        }
    }) { text() }
}
