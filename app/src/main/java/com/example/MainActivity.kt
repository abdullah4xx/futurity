package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.HomeScreen
import com.example.ui.state.FutureMeViewModel
import com.example.ui.theme.FutureMeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            FutureMeApp()
        }
    }
}

@Composable
fun FutureMeApp(viewModel: FutureMeViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    FutureMeTheme(
        language = state.preferences.language,
        reducedMotion = state.preferences.reducedMotion
    ) {
        HomeScreen(
            onSettingsClick = {},
            onSendMessage = {}
        )
    }
}
