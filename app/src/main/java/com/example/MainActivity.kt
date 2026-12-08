package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.PreferencesRepository
import com.example.data.ProgramRepository
import com.example.data.SimulatorPrefs
import com.example.ui.SimulatorScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutSafely
import com.example.ui.theme.Sim8051Theme
import com.example.viewmodel.SimulatorViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val prefsRepo = PreferencesRepository(applicationContext)
    setContent {
      val context = LocalContext.current
      val scope = rememberCoroutineScope()
      val credentialManager = remember(context) { CredentialManager.create(context) }
      val prefs by prefsRepo.prefsFlow.collectAsStateWithLifecycle(initialValue = SimulatorPrefs())
      val auth = remember { Firebase.auth }
      val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

      LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
          attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope,
          )
        }
      }

      val view = LocalView.current
      if (!view.isInEditMode) {
        SideEffect {
          val window = (view.context as? Activity)?.window ?: return@SideEffect
          val controller = WindowCompat.getInsetsController(window, view)
          controller.isAppearanceLightStatusBars = !prefs.darkTheme
          controller.isAppearanceLightNavigationBars = !prefs.darkTheme
        }
      }

      Sim8051Theme(darkTheme = prefs.darkTheme) {
        val user = currentUser
        if (user == null) {
          AuthScreen(onAuthSuccess = {})
        } else {
          key(user.uid) {
            val simulatorViewModel: SimulatorViewModel = viewModel(
              key = user.uid,
              factory = viewModelFactory {
                initializer {
                  val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                  }
                  val databaseId = app.getString(R.string.firestore_database_id)
                  val db = FirebaseFirestore.getInstance(databaseId)
                  SimulatorViewModel(
                    prefsRepo = PreferencesRepository(app.applicationContext),
                    programRepo = ProgramRepository(db, Firebase.auth),
                    currentUserId = user.uid,
                  )
                }
              },
            )
            val uiState by simulatorViewModel.uiState.collectAsStateWithLifecycle()

            SimulatorScreen(
              uiState = uiState,
              viewModel = simulatorViewModel,
              userEmail = user.email,
              onSignOut = {
                scope.launch {
                  signOutSafely(credentialManager) {
                    simulatorViewModel.prepareSignOut()
                  }
                }
              },
            )
          }
        }
      }
    }
  }
}
