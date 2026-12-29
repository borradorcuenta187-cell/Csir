package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutWithCleanup
import com.example.data.StadiumSave
import com.example.data.UiState
import com.example.engine3d.StadiumGLViewport
import com.example.game.MatchPhase
import com.example.ui.theme.FloodlightGold
import com.example.ui.theme.GlassDark
import com.example.ui.theme.LepraNavyDeep
import com.example.ui.theme.StadiumWhite
import com.example.viewmodel.GameTab
import com.example.viewmodel.StadiumViewModel
import kotlinx.coroutines.delay

@Composable
fun StadiumGameScreen(
    viewModel: StadiumViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val stadiumState by viewModel.stadiumState.collectAsStateWithLifecycle()
    val matches by viewModel.matchesState.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val connectedUserId by viewModel.connectedUserId.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val renderSpec by viewModel.renderSpec.collectAsStateWithLifecycle()
    val cameraPresetTrigger by viewModel.cameraPresetTrigger.collectAsStateWithLifecycle()
    val matchHud by viewModel.matchHud.collectAsStateWithLifecycle()
    val selectedOpponentIndex by viewModel.selectedOpponentIndex.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2600L)
            viewModel.clearToast()
        }
    }

    // System back button returns from sub-tabs or live match to the stadium overview
    BackHandler(enabled = activeTab != GameTab.STADIUM || matchHud.phase != MatchPhase.IDLE) {
        if (matchHud.phase != MatchPhase.IDLE) {
            viewModel.exitMatchToStadium()
        } else {
            viewModel.selectTab(GameTab.STADIUM)
        }
    }

    val save = (stadiumState as? UiState.Success)?.data ?: StadiumSave()
    val isLiveMatch = matchHud.phase == MatchPhase.LIVE ||
        matchHud.phase == MatchPhase.BIG_CHANCE ||
        matchHud.phase == MatchPhase.GOAL_CELEBRATION

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LepraNavyDeep)
    ) {
        // FULL-BLEED REAL-TIME 3D STADIUM VIEWPORT
        StadiumGLViewport(
            spec = renderSpec,
            matchState = viewModel.matchSimulation,
            cameraPresetTrigger = cameraPresetTrigger,
            modifier = Modifier.fillMaxSize()
        )

        // TOP HUD
        if (isLiveMatch) {
            LiveMatchTopScoreboard(
                hud = matchHud,
                onExit = viewModel::exitMatchToStadium,
                onTogglePause = viewModel::toggleMatchPause,
                onCycleSpeed = {
                    val nextSpeed = when (matchHud.speedMultiplier) {
                        1 -> 2
                        2 -> 4
                        else -> 1
                    }
                    viewModel.setMatchSpeed(nextSpeed)
                },
                onToggleMute = viewModel::toggleChantMute,
                onSkipChant = viewModel::skipToNextChant,
                onReigniteFlares = viewModel::triggerBlueFlares,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        } else if (matchHud.phase != MatchPhase.FULL_TIME) {
            TopStadiumHud(
                save = save,
                syncStatus = syncStatus,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

        // BIG CHANCE INTERACTIVE SHOT OVERLAY
        AnimatedVisibility(
            visible = matchHud.phase == MatchPhase.BIG_CHANCE,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            BigChanceShotOverlay(
                timerSeconds = matchHud.bigChanceTimer,
                onShoot = viewModel::takeBigChanceShot
            )
        }

        // ANIMATED "¡GOL!" CELEBRATION BANNER
        AnimatedVisibility(
            visible = matchHud.phase == MatchPhase.GOAL_CELEBRATION,
            enter = scaleIn(
                initialScale = 0.65f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(),
            exit = scaleOut(targetScale = 0.85f) + fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            GoalCelebrationBanner(hud = matchHud)
        }

        // FULL-TIME SUMMARY CARD
        AnimatedVisibility(
            visible = matchHud.phase == MatchPhase.FULL_TIME,
            enter = fadeIn() + slideInVertically { it / 3 },
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            FullTimeSummaryCard(
                hud = matchHud,
                onReturnToStadium = viewModel::exitMatchToStadium,
                onPlayAgain = viewModel::startMatch
            )
        }

        // TRANSIENT FEEDBACK PILL
        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 86.dp, start = 20.dp, end = 20.dp)
        ) {
            toastMessage?.let { msg ->
                Surface(
                    shape = CircleShape,
                    color = GlassDark,
                    border = BorderStroke(1.dp, FloodlightGold.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelLarge,
                        color = StadiumWhite,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // BOTTOM CONTROLS
        if (isLiveMatch) {
            LiveMatchTouchControls(
                hud = matchHud,
                onSelectMentality = viewModel::setMentality,
                onCrowdSurge = viewModel::triggerCrowdSurge,
                onCounterAttack = viewModel::triggerCounterAttack,
                onTacticalPush = viewModel::triggerTacticalPush,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        } else if (matchHud.phase != MatchPhase.FULL_TIME) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                if (activeTab == GameTab.STADIUM) {
                    CameraAndLightingStrip(
                        lightingMode = save.lightingEnum,
                        onSelectPreset = viewModel::triggerCamera,
                        onCycleLighting = viewModel::cycleLightingMode
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                AnimatedVisibility(
                    visible = activeTab == GameTab.UPGRADE,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    UpgradesPanel(
                        save = save,
                        onUpgrade = viewModel::purchaseUpgrade
                    )
                }

                AnimatedVisibility(
                    visible = activeTab == GameTab.MATCH,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    PreMatchBanner(
                        save = save,
                        selectedOpponentIndex = selectedOpponentIndex,
                        onSelectOpponent = viewModel::selectOpponent,
                        onKickoff = viewModel::startMatch
                    )
                }

                AnimatedVisibility(
                    visible = activeTab == GameTab.ECONOMY,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    EconomyAndCloudPanel(
                        save = save,
                        matches = matches,
                        syncStatus = syncStatus,
                        isSignedIn = connectedUserId != null,
                        onTicketPriceChange = viewModel::updateTicketPrice,
                        onSelectSponsor = viewModel::selectSponsor,
                        onManualSave = viewModel::manualCloudSave,
                        onConnectGoogle = {
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = {
                                    viewModel.showToast("¡Nube conectada! Progreso sincronizado.")
                                },
                                onAuthError = { err ->
                                    viewModel.showToast(err)
                                }
                            )
                        },
                        onSignOut = {
                            viewModel.stopCloudListeners()
                            signOutWithCleanup(credentialManager, scope) {
                                viewModel.showToast("Modo local activado.")
                            }
                        }
                    )
                }

                FloatingGameBottomBar(
                    activeTab = activeTab,
                    onSelectTab = viewModel::selectTab
                )
            }
        }
    }
}
