package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.LocalStadiumStorage
import com.example.data.StadiumRepository
import com.example.game.StadiumChantAudioEngine
import com.example.ui.StadiumGameScreen
import com.example.ui.theme.EstadioTheme
import com.example.viewmodel.StadiumViewModel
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
    val viewModel: StadiumViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FirebaseFirestore.getInstance()
                StadiumViewModel(
                    repository = StadiumRepository(db),
                    localStorage = LocalStadiumStorage(app),
                    chantAudio = StadiumChantAudioEngine(app)
                )
            }
        }
    )

    StadiumGameScreen(viewModel = viewModel)
}

