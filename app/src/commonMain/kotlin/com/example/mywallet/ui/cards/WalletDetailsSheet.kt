package com.example.mywallet.ui.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mywallet.ui.theme.WalletColors
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("DEPRECATION")
@Composable
internal fun WalletDetailsSheet(
    storeName: String, number: String, editLabel: String, deleteLabel: String, copyLabel: String,
    badgeLabel: String, customColorIndex: Int?,
    favorite: Boolean, favoriteLabel: String, onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit,
    barcode: @Composable (Modifier) -> Unit, modifier: Modifier = Modifier, photos: @Composable () -> Unit = {},
    shareAction: @Composable () -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White, contentColor = WalletColors.Text,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFFCBD5E1)) }) {
        WalletSheetScrollBoundary { boundary ->
            Column(Modifier.testTag("cardDetailsSheet").fillMaxWidth().then(boundary)
                .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                        .background(walletEditorColor(storeName, customColorIndex))
                        .semantics(mergeDescendants = true) { contentDescription = badgeLabel }, contentAlignment = Alignment.Center) {
                        Text(walletStoreInitial(storeName), color = Color.White,
                            fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                    Text(storeName, modifier = Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        color = WalletColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 40.dp) {
                        shareAction()
                        IconToggleButton(checked = favorite, onCheckedChange = { onToggleFavorite() },
                            modifier = Modifier.size(40.dp).background(Color(0xFFF1F5F9), CircleShape)
                                .semantics { contentDescription = favoriteLabel }) {
                            Canvas(Modifier.size(22.dp)) {
                                val star = Path().apply {
                                    repeat(10) { point ->
                                        val angle = -kotlin.math.PI / 2 + point * kotlin.math.PI / 5
                                        val radius = size.minDimension * if (point % 2 == 0) 0.47f else 0.22f
                                        val x = center.x + cos(angle).toFloat() * radius
                                        val y = center.y + sin(angle).toFloat() * radius
                                        if (point == 0) moveTo(x, y) else lineTo(x, y)
                                    }
                                    close()
                                }
                                if (favorite) drawPath(star, Color(0xFFF59E0B))
                                else drawPath(star, Color(0xFF64748B), style = Stroke(1.7.dp.toPx()))
                            }
                        }
                    }
                }
                Surface(Modifier.fillMaxWidth().testTag("cardCodePanel"), shape = RoundedCornerShape(24.dp),
                    color = Color(0xFFF8FAFC), border = BorderStroke(1.dp, Color(0xFFE2E8F0))) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(16.dp),
                            contentAlignment = Alignment.Center) {
                            barcode(Modifier.widthIn(max = 200.dp).fillMaxWidth())
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { clipboard.setText(AnnotatedString(number)) }
                            .semantics { contentDescription = copyLabel }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(number, modifier = Modifier.weight(1f), fontSize = 18.sp, fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.5.sp, color = WalletColors.Text, textAlign = TextAlign.Center,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            WalletDetailsIcon(DetailsIcon.Copy, Modifier.size(18.dp), WalletColors.Secondary)
                        }
                    }
                }
                photos()
                Row(Modifier.fillMaxWidth().testTag("cardDetailsActions"), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    WalletDetailsAction(editLabel, DetailsIcon.Edit, Color(0xFFF1F5F9), WalletColors.Text,
                        Modifier.weight(1f), onEdit)
                    WalletDetailsAction(deleteLabel, DetailsIcon.Delete, Color(0xFFFEF2F2), Color(0xFFEF4444),
                        Modifier.weight(1f), onDelete)
                }
            }
        }
    }
}

private enum class DetailsIcon { Copy, Edit, Delete }

@Composable
private fun WalletDetailsAction(label: String, icon: DetailsIcon, background: Color, foreground: Color,
    modifier: Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.height(50.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = background, contentColor = foreground),
        contentPadding = PaddingValues(horizontal = 10.dp)) {
        WalletDetailsIcon(icon, Modifier.size(18.dp), foreground)
        Spacer(Modifier.width(6.dp))
        Text(label, modifier = Modifier.width(IntrinsicSize.Max), fontSize = 14.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun WalletDetailsIcon(icon: DetailsIcon, modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val stroke = Stroke(1.7.dp.toPx())
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color,
            Offset(size.width * x1, size.height * y1), Offset(size.width * x2, size.height * y2), stroke.width)
        when (icon) {
            DetailsIcon.Copy -> {
                drawRoundRect(color, Offset(size.width * 0.3f, size.height * 0.3f), Size(size.width * 0.6f, size.height * 0.6f),
                    androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()), style = stroke)
                line(0.65f, 0.1f, 0.1f, 0.1f); line(0.1f, 0.1f, 0.1f, 0.65f)
            }
            DetailsIcon.Edit -> {
                val pencil = Path().apply {
                    moveTo(size.width * 0.15f, size.height * 0.65f)
                    lineTo(size.width * 0.65f, size.height * 0.15f)
                    lineTo(size.width * 0.85f, size.height * 0.35f)
                    lineTo(size.width * 0.35f, size.height * 0.85f)
                    lineTo(size.width * 0.1f, size.height * 0.9f); close()
                }
                drawPath(pencil, color, style = stroke)
                line(0.55f, 0.25f, 0.75f, 0.45f)
            }
            DetailsIcon.Delete -> {
                line(0.15f, 0.25f, 0.85f, 0.25f); line(0.4f, 0.12f, 0.6f, 0.12f)
                val bin = Path().apply {
                    moveTo(size.width * 0.25f, size.height * 0.32f)
                    lineTo(size.width * 0.3f, size.height * 0.88f)
                    lineTo(size.width * 0.7f, size.height * 0.88f)
                    lineTo(size.width * 0.75f, size.height * 0.32f)
                }
                drawPath(bin, color, style = stroke)
                line(0.43f, 0.4f, 0.43f, 0.72f); line(0.57f, 0.4f, 0.57f, 0.72f)
            }
        }
    }
}
