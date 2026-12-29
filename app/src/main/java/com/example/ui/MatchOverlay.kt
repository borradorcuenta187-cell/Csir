package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.StadiumEconomy
import com.example.data.StadiumSave
import com.example.game.MatchHudState
import com.example.game.MatchMentality
import com.example.game.MatchPhase
import com.example.game.ShotAim
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CloudCyan
import com.example.ui.theme.FloodlightGold
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassDark
import com.example.ui.theme.LepraBlueBright
import com.example.ui.theme.LepraNavySurface
import com.example.ui.theme.PitchEmerald
import com.example.ui.theme.StadiumSilver
import com.example.ui.theme.StadiumWhite
import kotlin.math.ceil

@Composable
fun PreMatchBanner(
    save: StadiumSave,
    selectedOpponentIndex: Int,
    onSelectOpponent: (Int) -> Unit,
    onKickoff: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rivals = StadiumEconomy.opponents
    val safeIndex = selectedOpponentIndex.coerceIn(0, rivals.lastIndex)
    val opponent = rivals[safeIndex]

    Surface(
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = GlassDark,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "ELEGÍ EL RIVAL MENDOCINO",
                style = MaterialTheme.typography.labelSmall,
                color = FloodlightGold,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rivals.forEachIndexed { idx, club ->
                    val selected = idx == safeIndex
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) LepraBlueBright else LepraNavySurface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) FloodlightGold else GlassBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clickable { onSelectOpponent(idx) }
                            .testTag("rival_chip_${club.shortCode.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(club.primaryColor))
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = club.shortCode,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) StadiumWhite else StadiumSilver,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ClubBadge("CSIR", StadiumEconomy.squadRating(save), LepraBlueBright)
                Text(
                    text = "VS",
                    style = MaterialTheme.typography.headlineLarge,
                    color = FloodlightGold
                )
                ClubBadge(opponent.shortCode, opponent.rating, Color(opponent.primaryColor))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${opponent.name} · Tribuna llena de azul (${StadiumEconomy.formatNumber(StadiumEconomy.capacity(save))})\nBengalas azules 15 seg · 9 audios de cancha",
                style = MaterialTheme.typography.bodyMedium,
                color = StadiumSilver,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onKickoff,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PitchEmerald,
                    contentColor = Color(0xFF042211)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("kickoff_button")
            ) {
                Icon(Icons.Rounded.SportsSoccer, null, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "JUGAR PARTIDO",
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }
    }
}

@Composable
private fun ClubBadge(code: String, rating: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.28f))
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = code,
                style = MaterialTheme.typography.headlineMedium,
                color = StadiumWhite
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "VAL $rating",
            style = MaterialTheme.typography.labelSmall,
            color = StadiumSilver
        )
    }
}

@Composable
fun LiveMatchTopScoreboard(
    hud: MatchHudState,
    onExit: () -> Unit,
    onTogglePause: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleMute: () -> Unit,
    onSkipChant: () -> Unit,
    onReigniteFlares: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = GlassDark,
            border = BorderStroke(1.dp, GlassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onExit)
                        .testTag("match_exit_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Salir del partido",
                        tint = StadiumSilver,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Live score
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "CSIR",
                        style = MaterialTheme.typography.titleMedium,
                        color = CloudCyan
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LepraBlueBright.copy(alpha = 0.25f)
                    ) {
                        Text(
                            text = "${hud.homeScore} - ${hud.awayScore}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = StadiumWhite,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = hud.opponent.shortCode,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(hud.opponent.primaryColor)
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (hud.phase == MatchPhase.GOAL_CELEBRATION) FloodlightGold else PitchEmerald.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = "${hud.minute}'",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hud.phase == MatchPhase.GOAL_CELEBRATION) Color.Black else PitchEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = LepraNavySurface,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onCycleSpeed)
                            .testTag("match_speed_button")
                    ) {
                        Text(
                            text = "${hud.speedMultiplier}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = FloodlightGold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onTogglePause)
                            .testTag("match_pause_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (hud.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (hud.isPaused) "Reanudar" else "Pausar",
                            tint = StadiumWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Commentary ticker + possession bar
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = GlassDark,
            border = BorderStroke(
                1.dp,
                if (hud.phase == MatchPhase.GOAL_CELEBRATION) FloodlightGold else GlassBorder
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
                Text(
                    text = hud.commentary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hud.phase == MatchPhase.GOAL_CELEBRATION) FloodlightGold else StadiumWhite,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(5.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${hud.possessionHome}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = CloudCyan
                    )
                    LinearProgressIndicator(
                        progress = { hud.possessionHome / 100f },
                        color = LepraBlueBright,
                        trackColor = Color(hud.opponent.primaryColor).copy(alpha = 0.65f),
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(CircleShape)
                    )
                    Text(
                        text = "${100 - hud.possessionHome}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = StadiumSilver
                    )
                }
            }
        }

        // Live Stadium Chant Ticker + Blue Smoke Flare Countdown Pill
        if (hud.chantTitle.isNotEmpty() || hud.flareRemainingSeconds > 0f) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hud.chantTitle.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = LepraNavySurface.copy(alpha = 0.9f),
                        border = BorderStroke(
                            1.dp,
                            if (hud.beatPulse > 0.55f) CloudCyan else LepraBlueBright.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onSkipChant)
                            .testTag("chant_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Animated bombo pulse equalizer bars
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.height(18.dp)
                            ) {
                                val p = hud.beatPulse.coerceIn(0.18f, 1f)
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height((6 + 10 * p).dp)
                                        .clip(CircleShape)
                                        .background(CloudCyan)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height((8 + 10 * p).dp)
                                        .clip(CircleShape)
                                        .background(FloodlightGold)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height((5 + 11 * p).dp)
                                        .clip(CircleShape)
                                        .background(LepraBlueBright)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = FloodlightGold,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = hud.chantTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FloodlightGold,
                                        maxLines = 1
                                    )
                                    if (hud.chantRepLabel.isNotEmpty()) {
                                        Text(
                                            text = "(${hud.chantRepLabel})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CloudCyan
                                        )
                                    }
                                }
                                Text(
                                    text = hud.chantLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StadiumWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onToggleMute)
                                    .testTag("match_mute_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (hud.chantMuted) {
                                        Icons.AutoMirrored.Rounded.VolumeOff
                                    } else {
                                        Icons.AutoMirrored.Rounded.VolumeUp
                                    },
                                    contentDescription = if (hud.chantMuted) "Activar sonido" else "Silenciar",
                                    tint = if (hud.chantMuted) StadiumSilver else CloudCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Blue Smoke Flares countdown / re-ignite chip
                val secs = ceil(hud.flareRemainingSeconds).toInt()
                val flareActive = secs > 0
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (flareActive) LepraBlueBright.copy(alpha = 0.85f) else GlassDark,
                    border = BorderStroke(
                        1.dp,
                        if (flareActive) CloudCyan else GlassBorder
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onReigniteFlares)
                        .testTag("flare_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Air,
                            contentDescription = "Bengalas azules",
                            tint = if (flareActive) StadiumWhite else CloudCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (flareActive) "${secs}s" else "Humo",
                            style = MaterialTheme.typography.labelMedium,
                            color = StadiumWhite
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BigChanceShotOverlay(
    timerSeconds: Float,
    onShoot: (ShotAim) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = GlassDark,
        border = BorderStroke(2.dp, FloodlightGold),
        modifier = modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "¡OPORTUNIDAD DE GOL!",
                style = MaterialTheme.typography.headlineMedium,
                color = FloodlightGold
            )
            Text(
                text = "Elegí hacia dónde patear (${ceil(timerSeconds).toInt()}s)",
                style = MaterialTheme.typography.bodyMedium,
                color = StadiumWhite
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShotAim.entries.forEach { aim ->
                    Button(
                        onClick = { onShoot(aim) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PitchEmerald,
                            contentColor = Color(0xFF042211)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("shot_${aim.name.lowercase()}")
                    ) {
                        Text(
                            text = aim.labelEs,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GoalCelebrationBanner(
    hud: MatchHudState,
    modifier: Modifier = Modifier
) {
    val isHome = hud.lastGoalHome
    val accentColor = if (isHome) FloodlightGold else AlertCrimson
    val bgColor = if (isHome) LepraNavySurface.copy(alpha = 0.94f) else GlassDark
    val subtitle = if (isHome) {
        "CSIR 1913 · ¡Bengalas azules en la popular!"
    } else {
        hud.opponent.name
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = bgColor,
        border = BorderStroke(2.5.dp, accentColor),
        modifier = modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth()
            .testTag("goal_celebration_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isHome) "¡GOOOOOL!" else "¡GOL!",
                style = MaterialTheme.typography.displayLarge,
                color = accentColor,
                fontWeight = FontWeight.Black
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "CSIR  ${hud.homeScore}  -  ${hud.awayScore}  ${hud.opponent.shortCode}",
                style = MaterialTheme.typography.headlineLarge,
                color = StadiumWhite
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = CircleShape,
                color = if (isHome) LepraBlueBright.copy(alpha = 0.35f) else AlertCrimson.copy(alpha = 0.25f)
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isHome) CloudCyan else StadiumSilver,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun LiveMatchTouchControls(
    hud: MatchHudState,
    onSelectMentality: (MatchMentality) -> Unit,
    onCrowdSurge: () -> Unit,
    onCounterAttack: () -> Unit,
    onTacticalPush: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = GlassDark,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Mentality segmented pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MatchMentality.entries.forEach { m ->
                    val selected = hud.mentality == m
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) LepraBlueBright else LepraNavySurface,
                        border = BorderStroke(1.dp, if (selected) CloudCyan else GlassBorder),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(44.dp)
                            .clickable { onSelectMentality(m) }
                            .testTag("mentality_${m.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = m.labelEs,
                                style = MaterialTheme.typography.labelLarge,
                                color = StadiumWhite
                            )
                        }
                    }
                }
            }

            // Direct touch boosts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BoostButton(
                    icon = Icons.Rounded.Campaign,
                    label = "Alentar",
                    cooldown = hud.crowdSurgeCooldown,
                    tint = FloodlightGold,
                    tag = "boost_crowd_button",
                    onClick = onCrowdSurge,
                    modifier = Modifier.weight(1f)
                )
                BoostButton(
                    icon = Icons.Rounded.Bolt,
                    label = "Contra",
                    cooldown = hud.counterCooldown,
                    tint = PitchEmerald,
                    tag = "boost_counter_button",
                    onClick = onCounterAttack,
                    modifier = Modifier.weight(1f)
                )
                BoostButton(
                    icon = Icons.Rounded.SwapHoriz,
                    label = "Presión",
                    cooldown = hud.pushCooldown,
                    tint = CloudCyan,
                    tag = "boost_push_button",
                    onClick = onTacticalPush,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BoostButton(
    icon: ImageVector,
    label: String,
    cooldown: Float,
    tint: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ready = cooldown <= 0f
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (ready) tint.copy(alpha = 0.22f) else LepraNavySurface.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, if (ready) tint else GlassBorder),
        modifier = modifier
            .height(52.dp)
            .clickable(enabled = ready, onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (ready) tint else StadiumSilver,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (ready) label else "${ceil(cooldown).toInt()}s",
                style = MaterialTheme.typography.labelLarge,
                color = if (ready) StadiumWhite else StadiumSilver
            )
        }
    }
}

@Composable
fun FullTimeSummaryCard(
    hud: MatchHudState,
    onReturnToStadium: () -> Unit,
    onPlayAgain: () -> Unit,
    modifier: Modifier = Modifier
) {
    val won = hud.homeScore > hud.awayScore
    val headlineColor = when {
        won -> PitchEmerald
        hud.homeScore == hud.awayScore -> FloodlightGold
        else -> AlertCrimson
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = GlassDark,
        border = BorderStroke(1.5.dp, headlineColor.copy(alpha = 0.7f)),
        modifier = modifier
            .padding(horizontal = 18.dp)
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "FINAL DEL PARTIDO",
                style = MaterialTheme.typography.labelSmall,
                color = headlineColor,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "CSIR ${hud.homeScore}  -  ${hud.awayScore} ${hud.opponent.shortCode}",
                style = MaterialTheme.typography.displayLarge,
                color = StadiumWhite
            )
            Text(
                text = hud.commentary,
                style = MaterialTheme.typography.bodyMedium,
                color = StadiumSilver,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SummaryStat("Asistencia", StadiumEconomy.formatNumber(hud.attendance), CloudCyan)
                SummaryStat("Posesión", "${hud.possessionHome}%", StadiumWhite)
                SummaryStat("Tiros", "${hud.homeShots}", FloodlightGold)
            }

            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LepraNavySurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SummaryMoneyRow("Ingresos totales", StadiumEconomy.formatMoney(hud.revenue), PitchEmerald)
                    SummaryMoneyRow("Gastos estadio", "-${StadiumEconomy.formatMoney(hud.expenses)}", AlertCrimson)
                    SummaryMoneyRow("Balance neto", StadiumEconomy.formatMoney(hud.netProfit), FloodlightGold)
                }
            }

            if (hud.summarySaved) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CloudDone, null, tint = PitchEmerald, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Progreso guardado automáticamente",
                        style = MaterialTheme.typography.labelSmall,
                        color = PitchEmerald
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onReturnToStadium,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("return_stadium_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, modifier = Modifier.size(18.dp), tint = StadiumWhite)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Estadio", color = StadiumWhite)
                }
                Button(
                    onClick = onPlayAgain,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = Color(0xFF042211)),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("play_again_button")
                ) {
                    Text("Otro partido", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = StadiumSilver)
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = color)
    }
}

@Composable
private fun SummaryMoneyRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = StadiumSilver)
        Text(text = value, style = MaterialTheme.typography.labelMedium, color = color)
    }
}
