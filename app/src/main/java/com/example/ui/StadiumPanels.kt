package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Grass
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Stadium
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CameraPreset
import com.example.data.CloudSyncStatus
import com.example.data.LightingMode
import com.example.data.MatchRecord
import com.example.data.StadiumEconomy
import com.example.data.StadiumSave
import com.example.data.UpgradeCategory
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CloudCyan
import com.example.ui.theme.FloodlightGold
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassDark
import com.example.ui.theme.LepraBlueBright
import com.example.ui.theme.LepraNavySurface
import com.example.ui.theme.LepraNavySurfaceHigh
import com.example.ui.theme.PitchEmerald
import com.example.ui.theme.StadiumSilver
import com.example.ui.theme.StadiumWhite
import com.example.ui.theme.SunsetAmber
import com.example.viewmodel.GameTab
import kotlin.math.roundToInt

@Composable
fun TopStadiumHud(
    save: StadiumSave,
    syncStatus: CloudSyncStatus,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Budget badge
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GlassDark,
                border = BorderStroke(1.dp, FloodlightGold.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = "Presupuesto",
                        tint = FloodlightGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = StadiumEconomy.formatMoney(save.budget),
                        style = MaterialTheme.typography.labelMedium,
                        color = StadiumWhite
                    )
                }
            }

            // Capacity & rating pill
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GlassDark,
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = "Capacidad",
                            tint = CloudCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = StadiumEconomy.formatNumber(StadiumEconomy.capacity(save)),
                            style = MaterialTheme.typography.labelMedium,
                            color = StadiumWhite
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Valoración del equipo",
                            tint = PitchEmerald,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${StadiumEconomy.squadRating(save)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = StadiumWhite
                        )
                    }
                }
            }

            // Cloud Auto-Save indicator
            CloudSyncPill(syncStatus = syncStatus)
        }
    }
}

@Composable
private fun CloudSyncPill(syncStatus: CloudSyncStatus) {
    val (icon, tint, label) = when (syncStatus) {
        CloudSyncStatus.LocalOnly -> Triple(Icons.Rounded.CloudDone, StadiumSilver, "Local")
        CloudSyncStatus.Synced -> Triple(Icons.Rounded.CloudDone, PitchEmerald, "Nube")
        CloudSyncStatus.Saving -> Triple(Icons.Rounded.CloudUpload, CloudCyan, "...")
        CloudSyncStatus.Pending -> Triple(Icons.Rounded.CloudUpload, FloodlightGold, "Sync")
        is CloudSyncStatus.Error -> Triple(Icons.Rounded.CloudOff, AlertCrimson, "Error")
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = GlassDark,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "Estado de guardado en la nube",
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun CameraAndLightingStrip(
    lightingMode: LightingMode,
    onSelectPreset: (CameraPreset) -> Unit,
    onCycleLighting: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CameraPreset.entries.forEach { preset ->
            Surface(
                shape = CircleShape,
                color = GlassDark,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onSelectPreset(preset) }
                    .testTag("camera_${preset.name.lowercase()}")
            ) {
                Text(
                    text = preset.labelEs,
                    style = MaterialTheme.typography.labelLarge,
                    color = StadiumWhite,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        val (lightIcon, lightTint) = when (lightingMode) {
            LightingMode.DAY -> Icons.Rounded.LightMode to FloodlightGold
            LightingMode.SUNSET -> Icons.Rounded.WbTwilight to SunsetAmber
            LightingMode.NIGHT -> Icons.Rounded.NightsStay to CloudCyan
        }
        Surface(
            shape = CircleShape,
            color = GlassDark,
            border = BorderStroke(1.dp, lightTint.copy(alpha = 0.7f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable(onClick = onCycleLighting)
                .testTag("lighting_toggle_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = lightIcon,
                    contentDescription = "Cambiar iluminación",
                    tint = lightTint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = lightingMode.labelEs,
                    style = MaterialTheme.typography.labelLarge,
                    color = StadiumWhite
                )
            }
        }
    }
}

@Composable
fun FloatingGameBottomBar(
    activeTab: GameTab,
    onSelectTab: (GameTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = GlassDark,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val items = listOf(
                Triple(GameTab.STADIUM, Icons.Rounded.Stadium, "nav_stadium"),
                Triple(GameTab.UPGRADE, Icons.Rounded.Construction, "nav_upgrade"),
                Triple(GameTab.MATCH, Icons.Rounded.SportsSoccer, "nav_match"),
                Triple(GameTab.ECONOMY, Icons.Rounded.Payments, "nav_economy")
            )
            items.forEach { (tab, icon, tag) ->
                val selected = activeTab == tab
                val bg = when {
                    selected && tab == GameTab.MATCH -> PitchEmerald
                    selected -> LepraBlueBright
                    else -> Color.Transparent
                }
                val fg = when {
                    selected && tab == GameTab.MATCH -> Color(0xFF052312)
                    selected -> StadiumWhite
                    else -> StadiumSilver
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(bg)
                        .clickable { onSelectTab(tab) }
                        .testTag(tag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.labelEs,
                            tint = fg,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = tab.labelEs,
                            style = MaterialTheme.typography.labelSmall,
                            color = fg,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UpgradesPanel(
    save: StadiumSave,
    onUpgrade: (UpgradeCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = GlassDark,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MEJORAS DEL ESTADIO",
                    style = MaterialTheme.typography.headlineMedium,
                    color = StadiumWhite
                )
                Text(
                    text = "Prestigio ${StadiumEconomy.prestige(save)}/100",
                    style = MaterialTheme.typography.labelMedium,
                    color = FloodlightGold
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(UpgradeCategory.entries.filter { it != UpgradeCategory.STANDS }) { category ->
                    val detail = StadiumEconomy.upgradeDetail(save, category)
                    val maxed = detail.level >= category.maxLevel
                    val affordable = save.budget >= detail.cost
                    val icon = when (category) {
                        UpgradeCategory.STANDS -> Icons.Rounded.Stadium
                        UpgradeCategory.PITCH -> Icons.Rounded.Grass
                        UpgradeCategory.LIGHTS -> Icons.Rounded.Lightbulb
                        UpgradeCategory.TRAINING -> Icons.Rounded.FitnessCenter
                        UpgradeCategory.COMMERCIAL -> Icons.Rounded.Storefront
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = LepraNavySurface,
                        border = BorderStroke(
                            1.dp,
                            when {
                                maxed -> PitchEmerald.copy(alpha = 0.65f)
                                affordable -> LepraBlueBright.copy(alpha = 0.65f)
                                else -> GlassBorder
                            }
                        ),
                        modifier = Modifier.width(238.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(LepraBlueBright.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(icon, category.titleEs, tint = CloudCyan, modifier = Modifier.size(19.dp))
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = category.shortEs,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = StadiumWhite
                                    )
                                }
                                Text(
                                    text = "Nv ${detail.level}/${category.maxLevel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FloodlightGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { detail.level.toFloat() / category.maxLevel.toFloat() },
                                color = if (maxed) PitchEmerald else LepraBlueBright,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = detail.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = StadiumWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = detail.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = StadiumSilver,
                                maxLines = 2,
                                minLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = detail.impactLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = PitchEmerald,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { onUpgrade(category) },
                                enabled = !maxed,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (affordable) LepraBlueBright else LepraNavySurfaceHigh,
                                    contentColor = StadiumWhite,
                                    disabledContainerColor = PitchEmerald.copy(alpha = 0.2f),
                                    disabledContentColor = PitchEmerald
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("upgrade_${category.name.lowercase()}_button")
                            ) {
                                Text(
                                    text = if (maxed) "MÁXIMO" else "Mejorar · ${StadiumEconomy.formatMoney(detail.cost)}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun EconomyAndCloudPanel(
    save: StadiumSave,
    matches: List<MatchRecord>,
    syncStatus: CloudSyncStatus,
    isSignedIn: Boolean,
    onTicketPriceChange: (Int) -> Unit,
    onSelectSponsor: (Int) -> Unit,
    onManualSave: () -> Unit,
    onConnectGoogle: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prestige = StadiumEconomy.prestige(save)
    val estAttendance = StadiumEconomy.estimatedAttendance(save)
    val estRatePct = (StadiumEconomy.estimatedAttendanceRate(save) * 100).roundToInt()
    val estRevenue = StadiumEconomy.estimatedMatchRevenue(save)
    val maintenance = StadiumEconomy.maintenanceCost(save)

    Surface(
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = GlassDark,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ECONOMÍA Y CLUB",
                            style = MaterialTheme.typography.headlineMedium,
                            color = StadiumWhite
                        )
                        Text(
                            text = StadiumEconomy.leagueName(save.leagueTier),
                            style = MaterialTheme.typography.bodyMedium,
                            color = FloodlightGold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LepraNavySurface,
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        Text(
                            text = "Moral ${save.fanHappiness}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = PitchEmerald,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Projected matchday balance + demand curve
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = LepraNavySurface,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Precio de entrada: $${save.ticketPrice}",
                                style = MaterialTheme.typography.titleMedium,
                                color = StadiumWhite
                            )
                            Text(
                                text = "Óptimo ~$${StadiumEconomy.optimalTicketPrice(save)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = FloodlightGold
                            )
                        }
                        Slider(
                            value = save.ticketPrice.toFloat(),
                            onValueChange = { onTicketPriceChange(it.roundToInt()) },
                            valueRange = 8f..85f,
                            colors = SliderDefaults.colors(
                                thumbColor = FloodlightGold,
                                activeTrackColor = LepraBlueBright
                            ),
                            modifier = Modifier.testTag("ticket_price_slider")
                        )
                        DemandCurveChart(
                            save = save,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            EconomyMiniStat("Asistencia", "${StadiumEconomy.formatNumber(estAttendance)} ($estRatePct%)", CloudCyan)
                            EconomyMiniStat("Ingreso est.", StadiumEconomy.formatMoney(estRevenue), PitchEmerald)
                            EconomyMiniStat("Gastos", StadiumEconomy.formatMoney(maintenance), AlertCrimson)
                        }
                    }
                }
            }

            // Sponsors
            item {
                Text(
                    text = "Patrocinadores",
                    style = MaterialTheme.typography.titleMedium,
                    color = StadiumWhite
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StadiumEconomy.sponsors.filter { it.tier > 0 }.forEach { offer ->
                        val active = save.sponsorTier.toInt() == offer.tier
                        val unlocked = prestige >= offer.requiredPrestige
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) Color(offer.colorHex).copy(alpha = 0.2f) else LepraNavySurface,
                            border = BorderStroke(
                                1.dp,
                                if (active) Color(offer.colorHex) else GlassBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable(enabled = unlocked) { onSelectSponsor(offer.tier) }
                                .testTag("sponsor_tier_${offer.tier}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = offer.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (unlocked) StadiumWhite else StadiumSilver.copy(alpha = 0.6f)
                                    )
                                    Text(
                                        text = if (unlocked) "+${StadiumEconomy.formatMoney(offer.perMatchBonus)} por partido"
                                        else "Requiere prestigio ${offer.requiredPrestige}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (unlocked) Color(offer.colorHex) else StadiumSilver.copy(alpha = 0.6f)
                                    )
                                }
                                Text(
                                    text = if (active) "ACTIVO" else if (unlocked) "ELEGIR" else "BLOQ.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) PitchEmerald else StadiumSilver,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Recent match history
            item {
                Text(
                    text = "Historial reciente (${save.matchesWon}/${save.matchesPlayed} PG)",
                    style = MaterialTheme.typography.titleMedium,
                    color = StadiumWhite
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (matches.isEmpty()) {
                    Text(
                        text = "Aún no disputaste partidos. Tocá Jugar para debutar en el Gargantini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StadiumSilver
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        matches.take(5).forEach { m ->
                            val won = m.homeScore > m.awayScore
                            val draw = m.homeScore == m.awayScore
                            val badgeCol = when {
                                won -> PitchEmerald
                                draw -> FloodlightGold
                                else -> AlertCrimson
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = LepraNavySurface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "CSIR ${m.homeScore} - ${m.awayScore} ${m.opponentName}",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = StadiumWhite,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = StadiumEconomy.formatMoney(m.netProfit),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = badgeCol
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Optional cloud save & account actions
            item {
                if (!isSignedIn) {
                    Button(
                        onClick = onConnectGoogle,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LepraBlueBright),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("optional_google_sync_button")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Respaldar en la nube (Google opcional)",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onManualSave,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LepraBlueBright),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("manual_cloud_save_button")
                        ) {
                            Icon(Icons.Rounded.CloudDone, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (syncStatus == CloudSyncStatus.Saving) "Guardando..." else "Guardar nube",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Desconectar nube",
                                tint = StadiumSilver,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EconomyMiniStat(label: String, value: String, color: Color) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = StadiumSilver)
        Text(text = value, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
private fun DemandCurveChart(save: StadiumSave, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val samples = 18
        var maxRev = 1.0
        val pts = (0..samples).map { i ->
            val p = 8 + (i * (85 - 8) / samples)
            val tmp = save.copy(ticketPrice = p.toLong())
            val rev = StadiumEconomy.estimatedMatchRevenue(tmp).toDouble()
            if (rev > maxRev) maxRev = rev
            p to rev
        }
        val path = Path()
        pts.forEachIndexed { idx, (_, rev) ->
            val x = (idx.toFloat() / samples) * w
            val y = h - ((rev / maxRev).toFloat() * (h - 10f)) - 4f
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = CloudCyan, style = Stroke(width = 3.5f, cap = StrokeCap.Round))

        val curIdx = ((save.ticketPrice.toFloat() - 8f) / (85f - 8f)).coerceIn(0f, 1f)
        val curX = curIdx * w
        val curRev = StadiumEconomy.estimatedMatchRevenue(save).toDouble()
        val curY = h - ((curRev / maxRev).toFloat() * (h - 10f)) - 4f
        drawCircle(color = FloodlightGold, radius = 7f, center = Offset(curX, curY))
    }
}
