package com.example.mywallet.ui.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mywallet.ui.theme.WalletColors

@Composable
internal fun WalletCameraScreen(
    step: String, heading: String, instructions: String, backLabel: String,
    manualLabel: String, torchLabel: String, torchAvailable: Boolean,
    controlsEnabled: Boolean, onBack: () -> Unit, onManual: () -> Unit, onTorch: () -> Unit,
    preview: @Composable BoxScope.() -> Unit,
    primaryLabel: String? = null, primaryEnabled: Boolean = true, onPrimary: () -> Unit = {},
    processing: Boolean = false, error: String? = null, retryLabel: String? = null, onRetry: () -> Unit = {},
    galleryLabel: String? = null, onGallery: () -> Unit = {}, status: String? = null
) {
    Column(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding()
        .padding(horizontal = 24.dp).padding(top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WalletBackButton(backLabel, onBack)
            Text(step, fontWeight = FontWeight.SemiBold, color = WalletColors.Text)
        }
        Text(heading, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = WalletColors.Text)
        Text(instructions, fontSize = 14.sp, color = WalletColors.Secondary)
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFF0F172A))) {
            preview()
            WalletCameraGuide(Modifier.matchParentSize())
            if (status != null) Text(status, modifier = Modifier.align(Alignment.BottomCenter)
                .padding(16.dp).background(Color(0xFF0F172A).copy(alpha = 0.75f), RoundedCornerShape(14.dp)).padding(12.dp),
                color = Color.White, fontSize = 13.sp)
            if (processing) Box(Modifier.matchParentSize().background(Color.White), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = WalletColors.Text)
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
        if (primaryLabel != null) WalletPrimaryButton(onClick = onPrimary, enabled = controlsEnabled && primaryEnabled) { Text(primaryLabel) }
        if (retryLabel != null) WalletSecondaryButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text(retryLabel) }
        if (torchAvailable) WalletSecondaryButton(onClick = onTorch, enabled = controlsEnabled,
            modifier = Modifier.fillMaxWidth()) { Text(torchLabel) }
        if (galleryLabel != null) WalletSecondaryButton(onClick = onGallery, enabled = controlsEnabled,
            modifier = Modifier.fillMaxWidth()) { Text(galleryLabel) }
        WalletSecondaryButton(onClick = onManual, enabled = controlsEnabled,
            modifier = Modifier.fillMaxWidth()) { Text(manualLabel) }
    }
}

@Composable
private fun WalletCameraGuide(modifier: Modifier) {
    Canvas(modifier) {
        val width = size.width * 0.82f
        val height = minOf(width * 0.63f, size.height * 0.6f)
        val left = (size.width - width) / 2f
        val top = (size.height - height) / 2f
        val right = left + width
        val bottom = top + height
        val radius = minOf(16.dp.toPx(), height / 4f)
        val arm = minOf(32.dp.toPx(), height / 3f)
        val mask = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(androidx.compose.ui.geometry.Rect(Offset.Zero, size))
            addRoundRect(androidx.compose.ui.geometry.RoundRect(left, top, right, bottom,
                androidx.compose.ui.geometry.CornerRadius(radius)))
        }
        drawPath(mask, Color.Black.copy(alpha = 0.38f))
        val corners = Path().apply {
            moveTo(left, top + arm); lineTo(left, top + radius)
            quadraticTo(left, top, left + radius, top); lineTo(left + arm, top)
            moveTo(right - arm, top); lineTo(right - radius, top)
            quadraticTo(right, top, right, top + radius); lineTo(right, top + arm)
            moveTo(right, bottom - arm); lineTo(right, bottom - radius)
            quadraticTo(right, bottom, right - radius, bottom); lineTo(right - arm, bottom)
            moveTo(left + arm, bottom); lineTo(left + radius, bottom)
            quadraticTo(left, bottom, left, bottom - radius); lineTo(left, bottom - arm)
        }
        drawPath(corners, Color.Black.copy(alpha = 0.15f), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(corners, Color.White, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
