package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.SimulatorScreen
import com.example.ui.theme.Sim8051Theme
import com.example.viewmodel.SimulatorViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: SimulatorViewModel = viewModel()
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      val view = LocalView.current
      if (!view.isInEditMode) {
        SideEffect {
          val window = (view.context as? Activity)?.window ?: return@SideEffect
          val controller = WindowCompat.getInsetsController(window, view)
          controller.isAppearanceLightStatusBars = !uiState.darkTheme
          controller.isAppearanceLightNavigationBars = !uiState.darkTheme
        }
      }

      Sim8051Theme(darkTheme = uiState.darkTheme) {
        SimulatorScreen(
          uiState = uiState,
          viewModel = viewModel,
        )
      }
    }
  }
}
