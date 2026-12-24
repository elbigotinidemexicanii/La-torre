package com.example.game

import android.app.Application
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.HapticsManager
import com.example.audio.MicMonitor
import com.example.audio.SoundEngine
import com.example.data.AspectRatioMode
import com.example.data.GameSettings
import com.example.data.SettingsRepository
import com.example.data.VisualFilterMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TowerViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepo = SettingsRepository(application)
    val soundEngine = SoundEngine(application)
    val micMonitor = MicMonitor(application)
    val haptics = HapticsManager(application)

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    // Live input state updated smoothly from Touch, Keyboard, or Gamepad
    @Volatile var joyX = 0f
    @Volatile var joyY = 0f
    @Volatile var keyMoveX = 0f
    @Volatile var keyMoveY = 0f
    @Volatile var touchLookDelta = 0f
    @Volatile var gamepadLookX = 0f
    @Volatile var runButtonHeld = false
    @Volatile var runKeyHeld = false
    @Volatile var breathButtonHeld = false
    @Volatile var breathKeyHeld = false

    private var gameLoopJob: Job? = null
    private var cinematicJob: Job? = null

    private val engine = TowerEngine(
        object : EngineCallbacks {
            override fun onElenaSpeak(line: String, isWhisper: Boolean, trembling: Boolean) {
                soundEngine.speakElena(line, trembling)
            }

            override fun onPlayerStep(isConcrete: Boolean, creaky: Boolean, volume: Float) {
                soundEngine.playFootstep(isConcrete, gain = volume * 0.6f, pan = 0f)
                if (creaky) {
                    soundEngine.playFloorCreak(gain = 0.75f, pan = 0f)
                }
            }

            override fun onElenaStep(isConcrete: Boolean, gain: Float, pan: Float) {
                soundEngine.playFootstep(isConcrete, gain = gain, pan = pan)
            }

            override fun onHeartbeat(intensity: Float) {
                soundEngine.playHeartbeat(gain = intensity * 0.85f)
                haptics.heartbeat(intensity)
            }

            override fun onAlertTriggered() {
                haptics.alertPulse()
            }

            override fun onPropEffect(kind: PropKind) {
                when (kind) {
                    PropKind.ITEM_KEY, PropKind.ITEM_SLIPPERS, PropKind.ITEM_COAT -> {
                        soundEngine.playKeyChime()
                        haptics.subtleTick()
                    }
                    PropKind.LIGHT_SWITCH -> {
                        soundEngine.playSwitchClick()
                        haptics.subtleTick()
                    }
                    PropKind.BASEMENT_DOOR -> {
                        soundEngine.playDoorOpen()
                        haptics.subtleTick()
                    }
                    else -> {
                        soundEngine.playHideRustle()
                        haptics.subtleTick()
                    }
                }
            }

            override fun onFloorChanged(newFloorIndex: Int, hasSlippers: Boolean, hasCoat: Boolean) {
                settingsRepo.saveCheckpoint(newFloorIndex, hasSlippers, hasCoat)
                _uiState.update {
                    it.copy(
                        settings = it.settings.copy(
                            checkpointFloor = newFloorIndex,
                            hasSlippersCheckpoint = hasSlippers,
                            hasCoatCheckpoint = hasCoat,
                        )
                    )
                }
            }

            override fun onMirrorClimax() {
                startMirrorClimax()
            }

            override fun onCaught() {
                haptics.alertPulse()
                soundEngine.speakElena("Hijo… ¿por qué te escondes de mí?", trembling = false)
                _uiState.update { it.copy(isCaught = true) }
            }
        }
    )

    init {
        val loaded = settingsRepo.load()
        val hasPerm = micMonitor.hasPermission()
        soundEngine.volume = loaded.masterVolume
        haptics.enabled = loaded.hapticsEnabled
        _uiState.update {
            it.copy(
                settings = loaded,
                micPermissionGranted = hasPerm,
                screen = SceneScreen.DISCLAIMER,
            )
        }
        if (hasPerm && loaded.micEnabled) {
            micMonitor.start()
        }
        soundEngine.startAmbient()
        startGameLoop()
    }

    fun onMicPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(micPermissionGranted = granted) }
        if (granted && _uiState.value.settings.micEnabled) {
            micMonitor.start()
        } else {
            micMonitor.stop()
        }
    }

    fun finishDisclaimer() {
        _uiState.update { it.copy(screen = SceneScreen.MAIN_MENU) }
    }

    fun startNewGame() {
        cinematicJob?.cancel()
        engine.loadFloor(0, keepSlippers = false, keepCoat = false, resetInventory = true)
        settingsRepo.saveCheckpoint(0, false, false)
        _uiState.update {
            it.copy(
                screen = SceneScreen.PLAYING,
                isPaused = false,
                isCaught = false,
                showOptions = false,
                settings = it.settings.copy(
                    checkpointFloor = 0,
                    hasSlippersCheckpoint = false,
                    hasCoatCheckpoint = false,
                ),
            )
        }
    }

    fun continueFromCheckpoint() {
        val s = _uiState.value.settings
        val startFloor = s.checkpointFloor.coerceIn(0, 2)
        cinematicJob?.cancel()
        engine.loadFloor(
            startFloor,
            keepSlippers = s.hasSlippersCheckpoint,
            keepCoat = s.hasCoatCheckpoint,
        )
        _uiState.update {
            it.copy(
                screen = SceneScreen.PLAYING,
                isPaused = false,
                isCaught = false,
                showOptions = false,
            )
        }
    }

    fun retryCurrentFloor() {
        val floorIdx = engine.floor.index
        engine.loadFloor(
            floorIdx,
            keepSlippers = engine.hasSlippers,
            keepCoat = engine.hasCoat,
        )
        _uiState.update { it.copy(isCaught = false, isPaused = false) }
    }

    fun returnToMenu() {
        cinematicJob?.cancel()
        soundEngine.setTension(0.1f)
        _uiState.update {
            it.copy(
                screen = SceneScreen.MAIN_MENU,
                isPaused = false,
                isCaught = false,
                showOptions = false,
                subtitle = null,
            )
        }
    }

    fun togglePause() {
        if (_uiState.value.screen != SceneScreen.PLAYING || _uiState.value.isCaught) return
        _uiState.update { it.copy(isPaused = !it.isPaused) }
    }

    fun setOptionsVisible(visible: Boolean) {
        _uiState.update { it.copy(showOptions = visible) }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val updated = transform(_uiState.value.settings)
        settingsRepo.save(updated)
        soundEngine.volume = updated.masterVolume
        haptics.enabled = updated.hapticsEnabled
        if (updated.micEnabled && _uiState.value.micPermissionGranted) {
            micMonitor.start()
        } else {
            micMonitor.stop()
        }
        _uiState.update { it.copy(settings = updated) }
    }

    fun toggleMic(enabled: Boolean) = updateSettings { it.copy(micEnabled = enabled) }
    fun setMicSensitivity(v: Float) = updateSettings { it.copy(micSensitivity = v.coerceIn(0.1f, 1f)) }
    fun setVolume(v: Float) = updateSettings { it.copy(masterVolume = v.coerceIn(0f, 1f)) }
    fun toggleHaptics(enabled: Boolean) = updateSettings { it.copy(hapticsEnabled = enabled) }
    fun setAspectRatio(mode: AspectRatioMode) = updateSettings { it.copy(aspectRatio = mode) }
    fun setVisualFilter(mode: VisualFilterMode) = updateSettings { it.copy(visualFilter = mode) }
    fun toggleVhs(enabled: Boolean) = updateSettings { it.copy(vhsEffect = enabled) }
    fun toggleGrain(enabled: Boolean) = updateSettings { it.copy(filmGrain = enabled) }

    fun triggerInteract() {
        if (_uiState.value.screen != SceneScreen.PLAYING || _uiState.value.isPaused || _uiState.value.isCaught) return
        engine.interact()
    }

    fun triggerCrouchOrHide() {
        if (_uiState.value.screen != SceneScreen.PLAYING || _uiState.value.isPaused || _uiState.value.isCaught) return
        engine.toggleCrouchOrHide()
    }

    fun addTouchLookDelta(dxPixels: Float) {
        touchLookDelta += dxPixels * 0.0052f
    }

    fun handleKeyEvent(event: KeyEvent): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        val up = event.action == KeyEvent.ACTION_UP
        if (!down && !up) return false

        return when (event.keyCode) {
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> {
                keyMoveY = if (down) 1f else if (keyMoveY > 0f) 0f else keyMoveY
                true
            }
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> {
                keyMoveY = if (down) -1f else if (keyMoveY < 0f) 0f else keyMoveY
                true
            }
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> {
                keyMoveX = if (down) -1f else if (keyMoveX < 0f) 0f else keyMoveX
                true
            }
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                keyMoveX = if (down) 1f else if (keyMoveX > 0f) 0f else keyMoveX
                true
            }
            KeyEvent.KEYCODE_Q -> {
                gamepadLookX = if (down) -0.8f else 0f
                true
            }
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT,
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_THUMBL -> {
                runKeyHeld = down
                true
            }
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_R1 -> {
                breathKeyHeld = down
                true
            }
            KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_BUTTON_B -> {
                if (down && event.repeatCount == 0) triggerCrouchOrHide()
                true
            }
            KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A -> {
                if (down && event.repeatCount == 0) triggerInteract()
                true
            }
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_START -> {
                if (down && event.repeatCount == 0) togglePause()
                true
            }
            else -> false
        }
    }

    private fun startGameLoop() {
        gameLoopJob?.cancel()
        gameLoopJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (true) {
                val now = System.nanoTime()
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
                lastNs = now

                val state = _uiState.value
                val micRaw = micMonitor.rawLevel
                val micUi = if (state.settings.micEnabled && state.micPermissionGranted) {
                    (micRaw * (0.45f + state.settings.micSensitivity * 1.15f)).coerceIn(0f, 1f)
                } else 0f

                if (state.screen == SceneScreen.PLAYING && !state.isPaused && !state.isCaught && !state.showOptions) {
                    val look = touchLookDelta + gamepadLookX * dt * 2.4f
                    touchLookDelta = 0f

                    val input = PlayerInput(
                        moveX = (joyX + keyMoveX).coerceIn(-1f, 1f),
                        moveY = (joyY + keyMoveY).coerceIn(-1f, 1f),
                        lookDeltaYaw = look,
                        runPressed = runButtonHeld || runKeyHeld,
                        holdBreathPressed = breathButtonHeld || breathKeyHeld,
                    )
                    engine.step(
                        dtRaw = dt,
                        input = input,
                        rawMicLevel = micRaw,
                        micEnabled = state.settings.micEnabled && state.micPermissionGranted,
                        micSensitivity = state.settings.micSensitivity,
                    )

                    val snap = engine.snapshot()
                    val near = engine.getNearbyInteractable()
                    val proxTension = (1f - snap.elenaDist / 7.5f).coerceIn(0f, 1f)
                    val breathTension = if (engine.isHoldingBreath) (1f - engine.stamina) * 0.65f else 0f
                    val totalTension = maxOf(
                        proxTension * if (snap.elenaState == ElenaAiState.ALERTA) 1f else 0.72f,
                        breathTension,
                    )
                    soundEngine.setTension(totalTension)

                    _uiState.update {
                        it.copy(
                            micLevel = micUi,
                            noiseLevel = engine.noiseLevel,
                            noiseAlertTier = engine.noiseAlertTier,
                            stamina = engine.stamina,
                            isHoldingBreath = engine.isHoldingBreath,
                            isRunning = engine.isRunning,
                            isCrouching = engine.isCrouching,
                            isHiding = engine.isHiding,
                            hasSlippers = engine.hasSlippers,
                            hasCoat = engine.hasCoat,
                            hasBasementKey = engine.hasBasementKey,
                            basementUnlocked = engine.basementUnlocked,
                            nearbyPropLabel = near?.let { prop ->
                                if (engine.isHiding) "Salir del escondite" else prop.label
                            },
                            nearbyPropKind = near?.kind,
                            nearbyIsHide = near?.isHideSpot == true || engine.isHiding,
                            subtitle = engine.subtitle,
                            tutorialHint = engine.tutorialHint,
                            floorIndex = engine.floor.index,
                            vignetteTension = totalTension,
                            world = snap,
                        )
                    }
                } else {
                    // Keep mic level live during disclaimer calibration
                    _uiState.update { it.copy(micLevel = micUi) }
                }

                delay(16L) // ~60 fps fixed-step simulation
            }
        }
    }

    private fun startMirrorClimax() {
        cinematicJob?.cancel()
        soundEngine.setTension(0.25f)
        _uiState.update {
            it.copy(
                screen = SceneScreen.MIRROR_CLIMAX,
                cinematicProgress = 0f,
                cinematicPhase = 0,
                subtitle = SubtitleMessage("Mateo", "Mira el espejo… por favor.", 3.5f, true),
            )
        }
        cinematicJob = viewModelScope.launch {
            val steps = 260
            for (i in 0..steps) {
                val p = i.toFloat() / steps
                if (i == 95) {
                    soundEngine.playMirrorCalm()
                    haptics.subtleTick()
                    _uiState.update {
                        it.copy(
                            cinematicPhase = 1,
                            subtitle = SubtitleMessage("Elena", "Dios mío… ¿qué estoy haciendo?", 4.0f, true),
                        )
                    }
                    soundEngine.speakElena("Dios mío… ¿qué estoy haciendo?", trembling = true)
                }
                if (i == 195) {
                    _uiState.update {
                        it.copy(
                            cinematicPhase = 2,
                            subtitle = SubtitleMessage("Elena", "Perdóname, hijo…", 3.5f, true),
                        )
                    }
                    soundEngine.speakElena("Perdóname, hijo…", trembling = true)
                }
                _uiState.update { it.copy(cinematicProgress = p) }
                delay(32L)
            }
            startEpilogue()
        }
    }

    private fun startEpilogue() {
        cinematicJob?.cancel()
        soundEngine.setTension(0.05f)
        _uiState.update {
            it.copy(
                screen = SceneScreen.EPILOGUE,
                cinematicProgress = 0f,
                cinematicPhase = 0,
                subtitle = SubtitleMessage("Elena", "Ya pasó… ya estoy contigo.", 3.0f, false),
            )
        }
        cinematicJob = viewModelScope.launch {
            val total = 340
            for (i in 0..total) {
                val p = i.toFloat() / total
                if (i == 75 || i == 96 || i == 117) {
                    soundEngine.playDoorKnock()
                    haptics.knockThud()
                }
                if (i == 135) {
                    _uiState.update {
                        it.copy(
                            cinematicPhase = 1,
                            subtitle = SubtitleMessage("Elena", "Voy a ver quién toca, espérame aquí.", 3.6f, false),
                        )
                    }
                    soundEngine.speakElena("Voy a ver quién toca, espérame aquí.", trembling = false)
                }
                if (i == 220) {
                    soundEngine.playDoorOpen()
                    _uiState.update {
                        it.copy(
                            cinematicPhase = 2,
                            subtitle = null,
                        )
                    }
                }
                if (i == 265) {
                    _uiState.update {
                        it.copy(
                            cinematicPhase = 3,
                            subtitle = SubtitleMessage("Martín", "Ya llegué", 3.5f, false),
                        )
                    }
                    soundEngine.speakMartin("Ya llegué")
                }
                _uiState.update { it.copy(cinematicProgress = p) }
                delay(34L)
            }
            startCliffhanger()
        }
    }

    private fun startCliffhanger() {
        cinematicJob?.cancel()
        soundEngine.setTension(0.8f)
        _uiState.update {
            it.copy(
                screen = SceneScreen.CLIFFHANGER,
                cinematicProgress = 0f,
                cinematicPhase = 0,
                subtitle = null,
            )
        }
        cinematicJob = viewModelScope.launch {
            val total = 280
            for (i in 0..total) {
                val p = i.toFloat() / total
                if (i == 35) {
                    soundEngine.playFurnitureScrape(gain = 0.85f, pan = -0.35f)
                    haptics.knockThud()
                }
                if (i == 85) {
                    soundEngine.playFurnitureScrape(gain = 0.95f, pan = 0.35f)
                    haptics.alertPulse()
                }
                if (i == 118) {
                    _uiState.update {
                        it.copy(
                            cinematicPhase = 1,
                            subtitle = SubtitleMessage("Elena", "Hijo, escóndete", 3.2f, true),
                        )
                    }
                    soundEngine.speakElena("Hijo, escóndete", trembling = true)
                }
                if (i == 195) {
                    soundEngine.setTension(0.15f)
                    _uiState.update {
                        it.copy(
                            cinematicPhase = 2,
                            subtitle = null,
                        )
                    }
                }
                _uiState.update { it.copy(cinematicProgress = p) }
                delay(36L)
            }
        }
    }

    fun onPauseLifecycle() {
        micMonitor.stop()
        soundEngine.stopAmbient()
    }

    fun onResumeLifecycle() {
        val s = _uiState.value.settings
        soundEngine.startAmbient()
        if (s.micEnabled && _uiState.value.micPermissionGranted) {
            micMonitor.start()
        }
    }

    override fun onCleared() {
        super.onCleared()
        gameLoopJob?.cancel()
        cinematicJob?.cancel()
        micMonitor.stop()
        soundEngine.release()
    }
}
