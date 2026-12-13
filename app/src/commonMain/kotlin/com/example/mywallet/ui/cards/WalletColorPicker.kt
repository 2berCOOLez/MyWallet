package com.example.mywallet.ui.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun WalletColorPicker(
    automaticLabel: String,
    colorLabels: List<String>,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit
) {
    Row(Modifier.fillMaxWidth().selectableGroup(),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        androidx.compose.material3.Surface(selected = selectedIndex == null, onClick = { onSelect(null) },
            modifier = Modifier.height(36.dp).widthIn(min = 60.dp).semantics { contentDescription = automaticLabel },
            shape = CircleShape, color = if (selectedIndex == null) Color(0xFF0F172A) else Color(0xFFF1F5F9),
            contentColor = if (selectedIndex == null) Color.White else Color(0xFF0F172A)) {
            Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                Text(automaticLabel, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }

        WalletPalette.indices.filter { it != if (selectedIndex == 5) 4 else 5 }.forEach { index ->
            val style = WalletPalette[index]
            Box(Modifier.size(36.dp)
                .background(Brush.linearGradient(listOf(style.start, style.end)), CircleShape)
                .selectable(selected = selectedIndex == index, role = Role.RadioButton, onClick = { onSelect(index) })
                .semantics { contentDescription = colorLabels[index] }, contentAlignment = Alignment.Center) {
                if (selectedIndex == index) Canvas(Modifier.size(20.dp)) {
                    val check = Path().apply {
                        moveTo(size.width * 0.18f, size.height * 0.5f)
                        lineTo(size.width * 0.4f, size.height * 0.72f)
                        lineTo(size.width * 0.82f, size.height * 0.26f)
                    }
                    drawPath(check, Color.White, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}
