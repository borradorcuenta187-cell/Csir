package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CameraPreset
import com.example.data.CloudSyncStatus
import com.example.data.LightingMode
import com.example.data.LocalStadiumStorage
import com.example.data.MatchRecord
import com.example.data.StadiumEconomy
import com.example.data.StadiumRepository
import com.example.data.StadiumSave
import com.example.data.UiState
import com.example.data.UpgradeCategory
import com.example.engine3d.StadiumRenderSpec
import com.example.game.MatchHudState
import com.example.game.MatchMentality
import com.example.game.MatchPhase
import com.example.game.MatchSimulationState
import com.example.game.ShotAim
import com.example.game.StadiumChantAudioEngine
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class GameTab(val labelEs: String) {
    STADIUM("Estadio"),
    UPGRADE("Mejorar"),
    MATCH("Jugar"),
    ECONOMY("Economía")
}

class StadiumViewModel(
    private val repository: StadiumRepository,
    private val localStorage: LocalStadiumStorage,
    private val chantAudio: StadiumChantAudioEngine
) : ViewModel() {

    val matchSimulation = MatchSimulationState()

    private val _stadiumData = MutableStateFlow(localStorage.loadStadium())
    val stadiumState: StateFlow<UiState<StadiumSave>> = _stadiumData
        .map<StadiumSave, UiState<StadiumSave>> { UiState.Success(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(_stadiumData.value)
        )

    private val _matchesState = MutableStateFlow(localStorage.loadMatches())
    val matchesState: StateFlow<List<MatchRecord>> = _matchesState.asStateFlow()

    private val _syncStatus = MutableStateFlow<CloudSyncStatus>(CloudSyncStatus.LocalOnly)
    val syncStatus: StateFlow<CloudSyncStatus> = _syncStatus.asStateFlow()

    private val _connectedUserId = MutableStateFlow<String?>(null)
    val connectedUserId: StateFlow<String?> = _connectedUserId.asStateFlow()

    private val _activeTab = MutableStateFlow(GameTab.STADIUM)
    val activeTab: StateFlow<GameTab> = _activeTab.asStateFlow()

    private val _cameraPresetTrigger = MutableStateFlow(CameraPreset.HERO to 0)
    val cameraPresetTrigger: StateFlow<Pair<CameraPreset, Int>> = _cameraPresetTrigger.asStateFlow()

    private val _matchHud = MutableStateFlow(MatchHudState())
    val matchHud: StateFlow<MatchHudState> = _matchHud.asStateFlow()

    private val _selectedOpponentIndex = MutableStateFlow(0)
    val selectedOpponentIndex: StateFlow<Int> = _selectedOpponentIndex.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var saveJob: Job? = null
    private var matchPollJob: Job? = null
    private var stadiumListenerJob: Job? = null
    private var matchesListenerJob: Job? = null
    private var hasRecordedCurrentMatch = false

    private var lastCelebratedGoal = false

    val renderSpec: StateFlow<StadiumRenderSpec> = combine(_stadiumData, _activeTab, _matchHud) { save, tab, hud ->
        val matchDay = tab == GameTab.MATCH || hud.phase != MatchPhase.IDLE
        StadiumRenderSpec(
            standsLevel = save.standsLevel.toInt().coerceIn(1, 5),
            pitchLevel = save.pitchLevel.toInt().coerceIn(1, 4),
            lightsLevel = save.lightsLevel.toInt().coerceIn(1, 4),
            trainingLevel = save.trainingLevel.toInt().coerceIn(1, 4),
            commercialLevel = save.commercialLevel.toInt().coerceIn(1, 4),
            lightingMode = save.lightingEnum,
            crowdFillRatio = if (matchDay) 1.0f else StadiumEconomy.estimatedAttendanceRate(save),
            isMatchDay = matchDay
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = StadiumRenderSpec()
    )

    init {
        startMatchHudPolling()
    }

    /**
     * Attaches optional Firestore cloud sync ONLY when a Google user is signed in.
     * While signed out, zero Firestore queries run and everything persists locally automatically.
     */
    fun onAuthUserChanged(userId: String?) {
        val cleanUid = userId?.takeIf { it.isNotBlank() }
        if (_connectedUserId.value == cleanUid) return

        stopCloudListeners()
        _connectedUserId.value = cleanUid

        if (cleanUid == null) {
            _syncStatus.value = CloudSyncStatus.LocalOnly
            return
        }

        _syncStatus.value = CloudSyncStatus.Saving
        viewModelScope.launch {
            repository.ensureInitialStadium(cleanUid, localSeed = _stadiumData.value)
                .onSuccess { syncedSave ->
                    _stadiumData.value = syncedSave
                    localStorage.saveStadium(syncedSave)
                    _syncStatus.value = CloudSyncStatus.Synced
                    startCloudListeners(cleanUid)
                }
                .onFailure { err ->
                    _syncStatus.value = CloudSyncStatus.Error(err.localizedMessage ?: "Sin conexión")
                }
        }
    }

    private fun startCloudListeners(userId: String) {
        stadiumListenerJob = viewModelScope.launch {
            repository.observeStadium(userId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing stadium", firestoreError ?: error)
                    _syncStatus.value = CloudSyncStatus.Error("Sin conexión")
                }
                .collect { remote ->
                    if (remote != null) {
                        _stadiumData.value = remote
                        localStorage.saveStadium(remote)
                        _syncStatus.value = CloudSyncStatus.Synced
                    }
                }
        }

        matchesListenerJob = viewModelScope.launch {
            repository.observeMatches(userId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing matches", firestoreError ?: error)
                }
                .collect { remoteMatches ->
                    _matchesState.value = remoteMatches
                    localStorage.saveMatches(remoteMatches)
                }
        }
    }

    fun stopCloudListeners() {
        saveJob?.cancel()
        saveJob = null
        stadiumListenerJob?.cancel()
        stadiumListenerJob = null
        matchesListenerJob?.cancel()
        matchesListenerJob = null
    }

    fun selectTab(tab: GameTab) {
        _activeTab.value = tab
        when {
            tab == GameTab.STADIUM || tab == GameTab.UPGRADE -> triggerCamera(CameraPreset.HERO)
            tab == GameTab.MATCH && _matchHud.value.phase == MatchPhase.IDLE -> triggerCamera(CameraPreset.FROM_STANDS)
        }
    }

    fun triggerCamera(preset: CameraPreset) {
        val nextSeq = _cameraPresetTrigger.value.second + 1
        _cameraPresetTrigger.value = preset to nextSeq
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun cycleLightingMode() {
        val next = when (_stadiumData.value.lightingEnum) {
            LightingMode.DAY -> LightingMode.SUNSET
            LightingMode.SUNSET -> LightingMode.NIGHT
            LightingMode.NIGHT -> LightingMode.DAY
        }
        applyAndAutoSave(_stadiumData.value.copy(lightingMode = next.name), immediate = false)
    }

    fun selectOpponent(index: Int) {
        _selectedOpponentIndex.value = index.coerceIn(0, StadiumEconomy.opponents.lastIndex)
    }

    fun purchaseUpgrade(category: UpgradeCategory) {
        if (category == UpgradeCategory.STANDS) return
        val save = _stadiumData.value
        val level = save.levelFor(category)
        if (level >= category.maxLevel) {
            _toastMessage.value = "${category.titleEs} ya está al nivel máximo."
            return
        }
        val cost = StadiumEconomy.upgradeCost(category, level)
        if (save.budget < cost) {
            _toastMessage.value = "Fondos insuficientes. Jugá un partido para recaudar ${StadiumEconomy.formatMoney(cost - save.budget)} más."
            return
        }
        val newLevel = level + 1
        val happinessGain = if (category == UpgradeCategory.STANDS || category == UpgradeCategory.PITCH) 5L else 3L
        val updated = save
            .withLevel(category, newLevel)
            .copy(
                budget = (save.budget - cost).coerceAtLeast(0L),
                fanHappiness = (save.fanHappiness + happinessGain).coerceAtMost(100L)
            )
        val prestige = StadiumEconomy.prestige(updated)
        val promotedTier = when {
            prestige >= 82 -> 5L
            prestige >= 62 -> 4L
            prestige >= 44 -> 3L
            prestige >= 26 -> 2L
            else -> 1L
        }.coerceAtLeast(updated.leagueTier)
        val finalSave = updated.copy(leagueTier = promotedTier)

        when (category) {
            UpgradeCategory.TRAINING -> triggerCamera(CameraPreset.TRAINING)
            UpgradeCategory.PITCH -> triggerCamera(CameraPreset.PITCH)
            UpgradeCategory.STANDS -> triggerCamera(CameraPreset.NORTH_STAND)
            else -> triggerCamera(CameraPreset.HERO)
        }
        matchSimulation.crowdBounce = 0.85f
        applyAndAutoSave(finalSave, immediate = true)
        _toastMessage.value = "¡${category.shortEs} mejorado a Nivel $newLevel!"
    }

    fun updateTicketPrice(price: Int) {
        val clamped = price.coerceIn(5, 200).toLong()
        if (clamped == _stadiumData.value.ticketPrice) return
        applyAndAutoSave(_stadiumData.value.copy(ticketPrice = clamped), immediate = false)
    }

    fun selectSponsor(tier: Int) {
        val save = _stadiumData.value
        val offer = StadiumEconomy.sponsors.firstOrNull { it.tier == tier } ?: return
        val prestige = StadiumEconomy.prestige(save)
        if (prestige < offer.requiredPrestige) {
            _toastMessage.value = "Necesitás ${offer.requiredPrestige} de prestigio para ${offer.name}."
            return
        }
        applyAndAutoSave(save.copy(sponsorTier = tier.toLong()), immediate = true)
        _toastMessage.value = "Patrocinador actualizado: ${offer.name}"
    }

    fun manualCloudSave() {
        val uid = _connectedUserId.value
        val save = _stadiumData.value
        localStorage.saveStadium(save)
        if (uid == null) {
            _toastMessage.value = "Progreso guardado localmente en tu dispositivo."
            return
        }
        saveJob?.cancel()
        viewModelScope.launch {
            _syncStatus.value = CloudSyncStatus.Saving
            repository.saveStadium(uid, save)
                .onSuccess {
                    _syncStatus.value = CloudSyncStatus.Synced
                    _toastMessage.value = "Estadio guardado en la nube."
                }
                .onFailure { err ->
                    _syncStatus.value = CloudSyncStatus.Error(err.localizedMessage ?: "Error al guardar")
                    _toastMessage.value = "No se pudo sincronizar ahora; guardado local ok."
                }
        }
    }

    private fun applyAndAutoSave(updated: StadiumSave, immediate: Boolean) {
        _stadiumData.value = updated
        // Always persist locally immediately so progress is never lost
        localStorage.saveStadium(updated)

        val uid = _connectedUserId.value ?: run {
            _syncStatus.value = CloudSyncStatus.LocalOnly
            return
        }
        _syncStatus.value = if (immediate) CloudSyncStatus.Saving else CloudSyncStatus.Pending
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            if (!immediate) delay(650L)
            _syncStatus.value = CloudSyncStatus.Saving
            repository.saveStadium(uid, updated)
                .onSuccess { _syncStatus.value = CloudSyncStatus.Synced }
                .onFailure { err ->
                    _syncStatus.value = CloudSyncStatus.Error(err.localizedMessage ?: "Error de red")
                }
        }
    }

    // --- MATCH CONTROLS ---

    fun startMatch() {
        hasRecordedCurrentMatch = false
        lastCelebratedGoal = false
        val save = _stadiumData.value
        val opponent = StadiumEconomy.opponents[_selectedOpponentIndex.value.coerceIn(0, StadiumEconomy.opponents.lastIndex)]
        _activeTab.value = GameTab.MATCH
        triggerCamera(CameraPreset.FROM_STANDS)
        matchSimulation.startMatch(save, opponent)
        chantAudio.start()
        _matchHud.value = mergeChantHud(matchSimulation.hud)
    }

    fun exitMatchToStadium() {
        chantAudio.stop()
        matchSimulation.stopMatch()
        _matchHud.value = matchSimulation.hud
        _activeTab.value = GameTab.STADIUM
        triggerCamera(CameraPreset.HERO)
    }

    fun setMentality(mentality: MatchMentality) {
        matchSimulation.setMentality(mentality)
        _matchHud.value = mergeChantHud(matchSimulation.hud)
    }

    fun setMatchSpeed(speed: Int) {
        matchSimulation.setSpeed(speed)
        _matchHud.value = mergeChantHud(matchSimulation.hud)
    }

    fun toggleMatchPause() {
        matchSimulation.togglePause()
        chantAudio.setPaused(matchSimulation.hud.isPaused)
        _matchHud.value = mergeChantHud(matchSimulation.hud)
    }

    fun toggleChantMute() {
        chantAudio.toggleMute()
        _matchHud.value = mergeChantHud(matchSimulation.hud)
    }

    fun skipToNextChant() {
        chantAudio.skipToNextChant()
        _matchHud.value = mergeChantHud(matchSimulation.hud)
    }

    fun triggerBlueFlares() {
        matchSimulation.igniteBlueFlares()
        _matchHud.value = mergeChantHud(matchSimulation.hud)
    }

    fun triggerCrowdSurge() {
        matchSimulation.triggerCrowdSurge()
        _matchHud.value = mergeChantHud(matchSimulation.hud)
    }

    fun triggerCounterAttack() {
        matchSimulation.triggerCounterAttack()
        _matchHud.value = mergeChantHud(matchSimulation.hud)
    }

    fun triggerTacticalPush() {
        matchSimulation.triggerTacticalPush()
        _matchHud.value = mergeChantHud(matchSimulation.hud)
    }

    fun takeBigChanceShot(aim: ShotAim) {
        matchSimulation.takeBigChanceShot(aim)
        _matchHud.value = mergeChantHud(matchSimulation.hud)
    }

    private fun mergeChantHud(base: MatchHudState): MatchHudState {
        val cs = chantAudio.currentStatus()
        return base.copy(
            chantTitle = cs.title,
            chantRepLabel = cs.repLabel,
            chantLine = cs.currentLine,
            chantMuted = cs.isMuted,
            beatPulse = cs.beatPulse
        )
    }

    private fun startMatchHudPolling() {
        matchPollJob?.cancel()
        matchPollJob = viewModelScope.launch {
            while (true) {
                delay(90L)
                val hud = matchSimulation.hud
                if (hud.phase != MatchPhase.IDLE || _matchHud.value.phase != MatchPhase.IDLE) {
                    val merged = mergeChantHud(hud)
                    _matchHud.value = merged

                    // Play the trimmed 0:12-0:16 goal sound ONLY when CSIR scores
                    val celebrating = hud.phase == MatchPhase.GOAL_CELEBRATION
                    if (celebrating && !lastCelebratedGoal && hud.lastGoalHome) {
                        chantAudio.triggerCsirGoalAudio()
                    }
                    lastCelebratedGoal = celebrating

                    // Sync blue crowd jumping subtly with the bombo beat!
                    if (merged.beatPulse > 0.72f && !hud.isPaused && hud.phase == MatchPhase.LIVE) {
                        matchSimulation.crowdBounce = maxOf(matchSimulation.crowdBounce, 0.55f)
                    }

                    if (hud.phase == MatchPhase.FULL_TIME && !hasRecordedCurrentMatch) {
                        hasRecordedCurrentMatch = true
                        persistMatchOutcome(merged)
                    }
                }
            }
        }
    }

    private fun persistMatchOutcome(hud: MatchHudState) {
        val save = _stadiumData.value
        val won = hud.homeScore > hud.awayScore
        val updatedSave = save.copy(
            budget = (save.budget + hud.netProfit).coerceIn(0L, 1_000_000_000L),
            fanHappiness = (save.fanHappiness + hud.happinessDelta).coerceIn(10L, 100L),
            matchesPlayed = save.matchesPlayed + 1L,
            matchesWon = save.matchesWon + (if (won) 1L else 0L),
            goalsFor = save.goalsFor + hud.homeScore.toLong(),
            goalsAgainst = save.goalsAgainst + hud.awayScore.toLong()
        )
        val record = MatchRecord(
            id = UUID.randomUUID().toString(),
            userId = _connectedUserId.value ?: "",
            opponentName = hud.opponent.name,
            homeScore = hud.homeScore.toLong(),
            awayScore = hud.awayScore.toLong(),
            attendance = hud.attendance.toLong(),
            revenue = hud.revenue,
            expenses = hud.expenses,
            netProfit = hud.netProfit,
            possession = hud.possessionHome.toLong(),
            shots = hud.homeShots.toLong(),
            lightingMode = save.lightingEnum.name,
            createdAt = Timestamp.now()
        )

        // Persist locally immediately
        _stadiumData.value = updatedSave
        val newMatches = (listOf(record) + _matchesState.value).take(25)
        _matchesState.value = newMatches
        localStorage.saveStadium(updatedSave)
        localStorage.saveMatches(newMatches)

        val uid = _connectedUserId.value
        if (uid == null) {
            _matchHud.value = _matchHud.value.copy(summarySaved = true)
            return
        }

        _syncStatus.value = CloudSyncStatus.Saving
        viewModelScope.launch {
            repository.recordMatchAndSaveStadium(uid, updatedSave, record)
                .onSuccess {
                    _syncStatus.value = CloudSyncStatus.Synced
                    _matchHud.value = _matchHud.value.copy(summarySaved = true)
                }
                .onFailure { err ->
                    _syncStatus.value = CloudSyncStatus.Error(err.localizedMessage ?: "Error al guardar partido")
                    _matchHud.value = _matchHud.value.copy(summarySaved = true)
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        chantAudio.release()
        stopCloudListeners()
        matchPollJob?.cancel()
    }

    companion object {
        private const val TAG = "StadiumVM"
    }
}
