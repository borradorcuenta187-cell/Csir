package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Club2027
import com.example.data.Liga2027Data

@Composable
fun Liga2027FloatingControls(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var selectedClub by remember { mutableStateOf(Liga2027UiHelper.defaultClub()) }
    var showHub by remember { mutableStateOf(false) }
    var showBanderazo by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 14.dp, end = 12.dp)
        ) {
            Button(
                onClick = { showHub = !showHub },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xCC102A43))
            ) {
                Text("LPF 2027", color = Color.White, fontSize = 12.sp)
            }
            Button(
                onClick = {
                    showHub = false
                    showBanderazo = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xCC0D47A1))
            ) {
                Text("Organizar banderazo", color = Color.White, fontSize = 12.sp)
            }
        }

        if (showHub) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 460.dp)
                    .background(Color(0xEE0B192C), RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = "Liga Profesional 2027 · 30 clubes y canchas",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    text = "Ascenso Primera Nacional · Libertadores 2027 · Copa Argentina 2027 · Público neutral en todas las canchas visitantes",
                    color = Color(0xFF90CAF9),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(Liga2027Data.clubs, key = { it.id }) { club: Club2027 ->
                        val crestId = remember(club.id) {
                            Liga2027UiHelper.resolveCrestResId(context, club)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (club.id == selectedClub.id) Color(0xFF1565C0) else Color(0xFF14273E),
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedClub = club }
                                .padding(8.dp)
                        ) {
                            if (crestId != 0) {
                                Image(
                                    painter = painterResource(id = crestId),
                                    contentDescription = club.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(club.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                val extra = buildString {
                                    append(club.stadiumName)
                                    append(" · 2 hinchadas")
                                    if (club.libertadores2027Stage != null) {
                                        append(" · Lib. 2027 (${club.libertadores2027Stage})")
                                    }
                                }
                                Text(extra, color = Color(0xFFBBDEFB), fontSize = 11.sp)
                            }
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 10.dp)
                ) {
                    Button(
                        onClick = {
                            showHub = false
                            showBanderazo = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D47A1)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Banderazo ${selectedClub.shortName}", color = Color.White, fontSize = 12.sp)
                    }
                    Button(
                        onClick = { showHub = false },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334E68))
                    ) {
                        Text("Cerrar", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }

        if (showBanderazo) {
            BanderazoOverlay(
                club = selectedClub,
                onFinish = { showBanderazo = false }
            )
        }
    }
}
