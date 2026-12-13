package com.example.mywallet.ui.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mywallet.ui.theme.WalletColors
import kotlin.math.cos
import kotlin.math.sin

internal fun maskedCardNumber(number: String): String = "•••• ${number.takeLast(4)}"

@Composable
internal fun WalletCardTile(
    storeName: String,
    number: String,
    favorite: Boolean,
    favoriteLabel: String,
    style: WalletCardStyle,
    badgeLabel: String,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    isDragging: Boolean = false
) {
    val interaction = remember(isDragging) { MutableInteractionSource() }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(84.dp).shadow(
            elevation = 12.dp,
            shape = RoundedCornerShape(22.dp),
            ambientColor = Color.Black.copy(alpha = 0.06f),
            spotColor = Color.Black.copy(alpha = 0.08f)
        ),
        shape = RoundedCornerShape(22.dp),
        interactionSource = interaction,
        border = BorderStroke(1.dp, Brush.linearGradient(listOf(
            Color(0xFFE2E8F0), Color(0xFFF1F5F9)
        ))),
        colors = CardDefaults.cardColors(containerColor = WalletColors.Surface, contentColor = WalletColors.Text)
    ) {
        Row(
            Modifier.fillMaxSize()
                .drawBehind {
                    drawRect(Brush.radialGradient(
                        colors = listOf(style.start.copy(alpha = 0.08f), style.start.copy(alpha = 0f)),
                        center = Offset(40.dp.toPx(), size.height / 2f),
                        radius = 96.dp.toPx()
                    ))
                }
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(48.dp)
                .shadow(8.dp, RoundedCornerShape(15.dp),
                    ambientColor = style.start.copy(alpha = 0.25f),
                    spotColor = style.start.copy(alpha = 0.25f))
                .clip(RoundedCornerShape(15.dp))
                .background(Brush.linearGradient(listOf(style.start, style.end)))
                .semantics(mergeDescendants = true) { contentDescription = badgeLabel },
                contentAlignment = Alignment.Center) {
                Text(walletStoreInitial(storeName), fontSize = 24.sp,
                    fontWeight = FontWeight.Bold, color = Color.White)
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(storeName, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold,
                    color = WalletColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(maskedCardNumber(number), fontSize = 13.sp, lineHeight = 17.sp,
                    fontFamily = FontFamily.Monospace, color = WalletColors.Muted, maxLines = 1)
            }
            IconToggleButton(
                checked = favorite,
                onCheckedChange = { onToggleFavorite() },
                modifier = Modifier.size(48.dp).semantics { contentDescription = favoriteLabel }
            ) {
                Canvas(Modifier.size(21.dp)) {
                    val path = Path().apply {
                        repeat(10) { point ->
                            val angle = -kotlin.math.PI / 2 + point * kotlin.math.PI / 5
                            val radius = size.minDimension * if (point % 2 == 0) 0.47f else 0.22f
                            val x = center.x + cos(angle).toFloat() * radius
                            val y = center.y + sin(angle).toFloat() * radius
                            if (point == 0) moveTo(x, y) else lineTo(x, y)
                        }
                        close()
                    }
                    if (favorite) drawPath(path, WalletColors.Favorite)
                    else drawPath(path, WalletColors.InactiveStar, style = Stroke(1.5.dp.toPx()))
                }
            }
        }
    }
}
