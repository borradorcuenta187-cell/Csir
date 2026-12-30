package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val context = LocalContext.current.applicationContext
    val initResult = remember {
        runCatching {
            val db = FirebaseFirestore.getInstance()
            val storage = LocalStadiumStorage(context)
            val audio = StadiumChantAudioEngine(context)
            StadiumViewModel(
                repository = StadiumRepository(db),
                localStorage = storage,
                chantAudio = audio
            )
        }
    }

    initResult.fold(
        onSuccess = { vm ->
            StadiumGameScreen(viewModel = vm)
        },
        onFailure = { err ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "FALLO EN INIT:\n\n${err.stackTraceToString()}",
                    color = Color.White,
                    fontSize = 12.sp
                )
            }
        }
    )
}

