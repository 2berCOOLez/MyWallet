package com.example.mywallet.ui.cards

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mywallet.ui.theme.WalletColors

internal data class WalletFormatOption(val id: String, val label: String)

@Composable
internal fun WalletCardEditor(
    storeName: String, number: String, onNumberChange: (String) -> Unit,
    title: String, namePlaceholder: String, numberLabel: String, backLabel: String, saveLabel: String,
    chooseStoreLabel: String, scanLabel: String, autoColorLabel: String, colorLabels: List<String>,
    selectedColor: Int?, onSelectColor: (Int?) -> Unit, badgeLabel: String,
    formatTitle: String, formats: List<WalletFormatOption>, selectedFormat: String,
    moreLabel: String, onSelectFormat: (String) -> Unit,
    canSave: Boolean, error: String?, onSave: () -> Unit, onBack: () -> Unit, onDismiss: () -> Unit,
    onChooseStore: () -> Unit, onScan: () -> Unit
) {
    var showMore by remember { mutableStateOf(false) }
    val badgeColor by animateColorAsState(walletEditorColor(storeName, selectedColor), label = "storeBadgeColor")
    val focusManager = LocalFocusManager.current
    WalletFlowSheet(onDismissRequest = onDismiss, title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        scrollable = false, backLabel = backLabel, onBack = onBack) {
        BoxWithConstraints(Modifier.fillMaxSize().testTag("cardEditorContent")) {

            val constrained = maxHeight < if (error == null) 510.dp else 550.dp
            Column(Modifier.fillMaxWidth().then(if (constrained) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(92.dp).clip(RoundedCornerShape(24.dp)).background(badgeColor)
                    .testTag("liveStoreBadge").semantics(mergeDescendants = true) { contentDescription = badgeLabel },
                    contentAlignment = Alignment.Center) {
                    Text(walletStoreInitial(storeName.ifBlank { namePlaceholder }), color = Color.White,
                        fontWeight = FontWeight.Bold, fontSize = 38.sp)
                }
                Spacer(Modifier.height(16.dp))
                Text(storeName.ifBlank { namePlaceholder }, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, color = if (storeName.isBlank()) Color(0xFF94A3B8) else WalletColors.Text,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().testTag("selectedStoreName")
                        .clickable(role = Role.Button, onClick = onChooseStore)
                        .semantics { contentDescription = chooseStoreLabel })
                Spacer(Modifier.height(24.dp))
                BasicTextField(value = number, onValueChange = onNumberChange,
                    modifier = Modifier.fillMaxWidth().height(52.dp).background(Color(0xFFF1F5F9), RoundedCornerShape(14.dp))
                        .semantics { contentDescription = numberLabel }, singleLine = true,
                    textStyle = TextStyle(fontSize = 16.sp, color = WalletColors.Text), cursorBrush = SolidColor(WalletColors.Text),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    decorationBox = { innerTextField ->
                        Row(Modifier.fillMaxSize().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                if (number.isEmpty()) Text(numberLabel, color = WalletColors.Secondary, fontSize = 16.sp)
                                innerTextField()
                            }
                            IconButton(onClick = onScan, modifier = Modifier.semantics { contentDescription = scanLabel }) {
                                WalletEditorIcon(scanner = true)
                            }
                        }
                    })
                Spacer(Modifier.height(20.dp))
                WalletColorPicker(automaticLabel = autoColorLabel, colorLabels = colorLabels,
                    selectedIndex = selectedColor, onSelect = onSelectColor)
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth().semantics { contentDescription = formatTitle }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    formats.take(3).forEach { format ->
                        WalletFormatChip(format.label, selectedFormat == format.id,
                            Modifier.weight(1f), onClick = { onSelectFormat(format.id) })
                    }
                    Box(Modifier.weight(1f)) {
                        WalletFormatChip(moreLabel, formats.drop(3).any { it.id == selectedFormat },
                            Modifier.fillMaxWidth(), onClick = { showMore = true })
                        DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }, containerColor = Color.White) {
                            formats.drop(3).forEach { format ->
                                DropdownMenuItem(text = {
                                    Text(format.label, fontWeight = if (selectedFormat == format.id) FontWeight.Bold else FontWeight.Normal)
                                }, onClick = { onSelectFormat(format.id); showMore = false })
                            }
                        }
                    }
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, maxLines = 2,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                }
                Spacer(Modifier.height(28.dp))
                WalletPrimaryButton(onClick = onSave, enabled = canSave) { Text(saveLabel) }
            }
        }
    }
}

@Composable
private fun WalletFormatChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(selected = selected, onClick = onClick, modifier = modifier.height(36.dp),
        shape = RoundedCornerShape(12.dp), color = if (selected) WalletColors.Text else Color(0xFFF1F5F9),
        contentColor = if (selected) Color.White else WalletColors.Text) {
        Box(Modifier.padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
private fun WalletEditorIcon(scanner: Boolean) {
    Canvas(Modifier.size(24.dp)) {
        val stroke = Stroke(1.7.dp.toPx())
        val color = WalletColors.Text
        fun box(x: Float, y: Float, width: Float, height: Float) =
            drawRect(color, Offset(size.width * x, size.height * y), Size(size.width * width, size.height * height), style = stroke)
        if (scanner) {
            val arm = size.width * 0.22f
            val inset = size.width * 0.06f
            for (right in listOf(false, true)) for (bottom in listOf(false, true)) {
                val x = if (right) size.width - inset else inset
                val y = if (bottom) size.height - inset else inset
                drawLine(color, Offset(x, y), Offset(x + if (right) -arm else arm, y), stroke.width)
                drawLine(color, Offset(x, y), Offset(x, y + if (bottom) -arm else arm), stroke.width)
            }
            box(0.27f, 0.27f, 0.14f, 0.14f)
            box(0.59f, 0.27f, 0.14f, 0.14f)
            box(0.27f, 0.59f, 0.14f, 0.14f)
            box(0.59f, 0.59f, 0.14f, 0.14f)
        } else {
            box(0.15f, 0.35f, 0.7f, 0.5f)
            drawLine(color, Offset(size.width * 0.1f, size.height * 0.35f), Offset(size.width * 0.9f, size.height * 0.35f), stroke.width)
            drawLine(color, Offset(size.width * 0.15f, size.height * 0.15f), Offset(size.width * 0.85f, size.height * 0.15f), stroke.width)
            box(0.35f, 0.57f, 0.18f, 0.28f)
        }
    }
}
