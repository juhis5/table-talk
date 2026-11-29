package app.tabletalk.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.tabletalk.table.TableViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val viewModel = viewModel { TableViewModel(AndroidDeviceName(applicationContext.contentResolver)) }
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            TableTalkTheme {
                TableScreen(state, onJoin = viewModel::join, onLeave = viewModel::leave)
            }
        }
    }
}
