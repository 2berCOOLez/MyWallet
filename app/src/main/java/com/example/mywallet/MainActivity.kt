package com.example.mywallet

import android.content.Context
import androidx.compose.ui.res.stringResource
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.mywallet.data.WalletRepository
import com.example.mywallet.ui.cards.CardsScreen
import com.example.mywallet.ui.theme.MyWalletTheme

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withWalletLanguage())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )
        val repository = WalletRepository.get(applicationContext)
        setContent {
            MyWalletTheme {
                val state by repository.state.collectAsState()
                val hasFailure by repository.hasFailure.collectAsState()
                val wallet = state
                if (wallet == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (hasFailure) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(R.string.load_cards_failed))
                                TextButton(onClick = repository::retry) { Text(stringResource(R.string.retry)) }
                            }
                        } else CircularProgressIndicator()
                    }
                    return@MyWalletTheme
                }
                val loaded = wallet.loadResult
                var showLoadWarning by rememberSaveable { mutableStateOf(loaded.hasDamagedData) }
                CardsScreen(
                    cards = wallet.cards,
                    onAddCard = repository::add,
                    onEditCard = repository::edit,
                    onDeleteCard = repository::delete,
                    allCardOrder = wallet.allCardOrder,
                    favoriteCardOrder = wallet.favoriteCardOrder,
                    onReorderCards = repository::reorder,
                    onRestoreCard = repository::restore
                )
                if (hasFailure) {
                    AlertDialog(
                        onDismissRequest = {},
                        title = { Text(stringResource(R.string.save_failed)) },
                        text = { Text(stringResource(R.string.save_failed_message)) },
                        confirmButton = {
                            TextButton(onClick = repository::retry) { Text(stringResource(R.string.retry)) }
                        }
                    )
                }
                if (showLoadWarning) {
                    AlertDialog(
                        onDismissRequest = { showLoadWarning = false },
                        title = { Text(stringResource(R.string.saved_data_error)) },
                        text = {
                            Text(buildString {
                                append(if (loaded.cards.isEmpty()) {
                                    stringResource(R.string.saved_data_unreadable)
                                } else {
                                    stringResource(R.string.saved_data_partial)
                                })
                                if (loaded.recoveryCopySaved) {
                                    append(stringResource(R.string.recovery_saved))
                                } else {
                                    append(stringResource(R.string.recovery_failed))
                                }
                            })
                        },
                        confirmButton = {
                            TextButton(onClick = { showLoadWarning = false }) { Text(stringResource(R.string.got_it)) }
                        }
                    )
                }
            }
        }
    }
}
