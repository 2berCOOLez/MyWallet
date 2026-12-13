package com.example.mywallet.ui.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mywallet.ui.theme.WalletColors

@Composable
internal fun WalletHome(
    title: String,
    addLabel: String,
    allLabel: String,
    favoritesLabel: String,
    cardCount: Int,
    favoriteCount: Int,
    favoritesOnly: Boolean,
    onAdd: () -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    searchPlaceholder: String,
    searchLabel: String,
    clearSearchLabel: String,
    onSelectFavorites: (Boolean) -> Unit,
    searchIcon: @Composable () -> Unit,
    snackbar: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val focusManager = LocalFocusManager.current
    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = WalletColors.Background,
        snackbarHost = { Box(Modifier.padding(bottom = 94.dp)) { snackbar() } }
    ) { padding ->
        Box(Modifier.fillMaxSize().background(Color.White)) {
            Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()).padding(horizontal = 24.dp)) {
                Text(title, modifier = Modifier.padding(top = 24.dp), fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold, color = WalletColors.Text, letterSpacing = (-0.5).sp)
                Spacer(Modifier.height(12.dp))
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                        .background(Color(0xFFF1F5F9), RoundedCornerShape(14.dp))
                        .semantics { contentDescription = searchLabel },
                    singleLine = true,
                    textStyle = TextStyle(color = WalletColors.Text, fontSize = 15.sp),
                    cursorBrush = SolidColor(WalletColors.Text),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    decorationBox = { innerTextField ->
                        Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { searchIcon() }
                            Spacer(Modifier.width(10.dp))
                            Box(Modifier.weight(1f)) {
                                if (query.isEmpty()) Text(searchPlaceholder, fontSize = 15.sp, color = WalletColors.Secondary)
                                innerTextField()
                            }
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") },
                                    modifier = Modifier.size(40.dp).semantics { contentDescription = clearSearchLabel }) {
                                    Text("×", fontSize = 24.sp, color = WalletColors.Secondary)
                                }
                            }
                        }
                    }
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false, true).forEach { favoriteTab ->
                        val selected = favoritesOnly == favoriteTab
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectFavorites(favoriteTab) },
                            modifier = Modifier.wrapContentWidth(),
                            shape = CircleShape,
                            border = null,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color(0xFFF1F5F9),
                                labelColor = WalletColors.Secondary,
                                selectedContainerColor = WalletColors.Text,
                                selectedLabelColor = Color.White
                            ),
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (favoriteTab) favoritesLabel else allLabel, fontWeight = FontWeight.Medium)
                                    Text((if (favoriteTab) favoriteCount else cardCount).toString(), fontSize = 12.sp)
                                }
                            }
                        )
                    }
                }
                content()
            }

            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(WalletColors.Background.copy(alpha = 0f), WalletColors.Background)))
                    .navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 36.dp, bottom = 16.dp)
            ) {
                Button(
                    onClick = onAdd,
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                        .shadow(10.dp, RoundedCornerShape(16.dp),
                            ambientColor = Color.Black.copy(alpha = 0.06f),
                            spotColor = Color.Black.copy(alpha = 0.08f)),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WalletColors.Text, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 20.dp)
                ) {
                    Text(addLabel, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
