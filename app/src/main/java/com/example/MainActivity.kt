package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.data.LocalStadiumStorage
import com.example.data.StadiumRepository
import com.example.game.StadiumChantAudioEngine
import com.example.ui.StadiumGameScreen
import com.example.ui.theme.EstadioTheme
import com.example.viewmodel.StadiumViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (FirebaseApp.getApps(this).isEmpty()) {
            val initialized = FirebaseApp.initializeApp(this)
            if (initialized == null) {
                val fallbackOptions = FirebaseOptions.Builder()
                    .setApplicationId("1:000000000000:android:0000000000000000")
                    .setApiKey("AIzaSyDummyKeyForLocalOfflineMode123456")
                    .setProjectId("estadio-csir-local")
                    .build()
                FirebaseApp.initializeApp(this, fallbackOptions)
            }
        }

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
    val context = LocalContext.current.applicationContext
    val viewModel = remember {
        val db = FirebaseFirestore.getInstance()
        val storage = LocalStadiumStorage(context)
        val audio = StadiumChantAudioEngine(context)
        StadiumViewModel(
            repository = StadiumRepository(db),
            localStorage = storage,
            chantAudio = audio
        )
    }

    StadiumGameScreen(viewModel = viewModel)
}
