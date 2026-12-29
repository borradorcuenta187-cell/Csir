package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.data.LocalStadiumStorage
import com.example.data.StadiumRepository
import com.example.game.StadiumChantAudioEngine
import com.example.ui.StadiumGameScreen
import com.example.ui.theme.EstadioTheme
import com.example.viewmodel.StadiumViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EstadioTheme {
                AppEntry()
            }
        }
    }
}

@Composable
fun AppEntry() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val viewModel: StadiumViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                StadiumViewModel(
                    repository = StadiumRepository(db),
                    localStorage = LocalStadiumStorage(app),
                    chantAudio = StadiumChantAudioEngine(app)
                )
            }
        }
    )

    // Attach optional cloud sync ONLY when a Google account is signed in
    LaunchedEffect(currentUser?.uid) {
        viewModel.onAuthUserChanged(currentUser?.uid)
    }

    StadiumGameScreen(viewModel = viewModel)
}
