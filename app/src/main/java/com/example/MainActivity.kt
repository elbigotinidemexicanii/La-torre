package com.example

import android.Manifest
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.SceneScreen
import com.example.game.TowerViewModel
import com.example.ui.renderer.VisualPostProcessContainer
import com.example.ui.screens.CliffhangerScreen
import com.example.ui.screens.DisclaimerScreen
import com.example.ui.screens.EpilogueScreen
import com.example.ui.screens.GameScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MirrorClimaxScreen
import com.example.ui.screens.OptionsOverlay
import com.example.ui.theme.LaTorreTheme
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    private val viewModel: TowerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        setContent {
            LaTorreTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                val micPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                    onResult = { granted ->
                        viewModel.onMicPermissionResult(granted)
                    },
                )

                // Back button handling across screens and overlays
                BackHandler(
                    enabled = uiState.showOptions ||
                        uiState.screen == SceneScreen.PLAYING ||
                        uiState.screen == SceneScreen.MIRROR_CLIMAX ||
                        uiState.screen == SceneScreen.EPILOGUE ||
                        uiState.screen == SceneScreen.CLIFFHANGER
                ) {
                    when {
                        uiState.showOptions -> viewModel.setOptionsVisible(false)
                        uiState.screen == SceneScreen.PLAYING -> viewModel.togglePause()
                        else -> viewModel.returnToMenu()
                    }
                }

                VisualPostProcessContainer(
                    settings = uiState.settings,
                    vignetteTension = if (uiState.screen == SceneScreen.PLAYING) uiState.vignetteTension else 0.14f,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (uiState.screen) {
                            SceneScreen.DISCLAIMER -> {
                                DisclaimerScreen(
                                    micPermissionGranted = uiState.micPermissionGranted,
                                    micLevel = uiState.micLevel,
                                    onRequestMic = {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    onDisableMicAndContinue = {
                                        viewModel.toggleMic(false)
                                        viewModel.finishDisclaimer()
                                    },
                                    onContinue = { viewModel.finishDisclaimer() },
                                )
                            }

                            SceneScreen.MAIN_MENU -> {
                                MainMenuScreen(
                                    hasCheckpoint = uiState.settings.checkpointFloor >= 0,
                                    checkpointFloor = uiState.settings.checkpointFloor,
                                    onPlay = { viewModel.startNewGame() },
                                    onContinue = { viewModel.continueFromCheckpoint() },
                                    onOptions = { viewModel.setOptionsVisible(true) },
                                    onExit = { finish() },
                                )
                            }

                            SceneScreen.PLAYING -> {
                                GameScreen(
                                    uiState = uiState,
                                    onJoystickChange = { x, y ->
                                        viewModel.joyX = x
                                        viewModel.joyY = y
                                    },
                                    onLookDrag = { dx -> viewModel.addTouchLookDelta(dx) },
                                    onRunHeld = { viewModel.runButtonHeld = it },
                                    onBreathHeld = { viewModel.breathButtonHeld = it },
                                    onCrouchOrHide = { viewModel.triggerCrouchOrHide() },
                                    onInteract = { viewModel.triggerInteract() },
                                    onPause = { viewModel.togglePause() },
                                    onOpenOptions = { viewModel.setOptionsVisible(true) },
                                    onRestartFloor = { viewModel.retryCurrentFloor() },
                                    onReturnMenu = { viewModel.returnToMenu() },
                                )
                            }

                            SceneScreen.MIRROR_CLIMAX -> {
                                MirrorClimaxScreen(
                                    progress = uiState.cinematicProgress,
                                    phase = uiState.cinematicPhase,
                                    subtitle = uiState.subtitle,
                                )
                            }

                            SceneScreen.EPILOGUE -> {
                                EpilogueScreen(
                                    progress = uiState.cinematicProgress,
                                    phase = uiState.cinematicPhase,
                                    subtitle = uiState.subtitle,
                                )
                            }

                            SceneScreen.CLIFFHANGER -> {
                                CliffhangerScreen(
                                    progress = uiState.cinematicProgress,
                                    phase = uiState.cinematicPhase,
                                    subtitle = uiState.subtitle,
                                    onReplay = { viewModel.startNewGame() },
                                    onMainMenu = { viewModel.returnToMenu() },
                                )
                            }
                        }

                        if (uiState.showOptions) {
                            OptionsOverlay(
                                settings = uiState.settings,
                                micPermissionGranted = uiState.micPermissionGranted,
                                onRequestMic = {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onToggleMic = { viewModel.toggleMic(it) },
                                onMicSensitivity = { viewModel.setMicSensitivity(it) },
                                onVolume = { viewModel.setVolume(it) },
                                onToggleHaptics = { viewModel.toggleHaptics(it) },
                                onAspectRatio = { viewModel.setAspectRatio(it) },
                                onVisualFilter = { viewModel.setVisualFilter(it) },
                                onToggleVhs = { viewModel.toggleVhs(it) },
                                onToggleGrain = { viewModel.toggleGrain(it) },
                                onClose = { viewModel.setOptionsVisible(false) },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && viewModel.handleKeyEvent(event)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && viewModel.handleKeyEvent(event)) return true
        return super.onKeyUp(keyCode, event)
    }

    override fun onGenericMotionEvent(event: MotionEvent?): Boolean {
        if (event != null &&
            (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
            event.action == MotionEvent.ACTION_MOVE
        ) {
            val dead = 0.14f
            val lx = event.getAxisValue(MotionEvent.AXIS_X)
            val ly = -event.getAxisValue(MotionEvent.AXIS_Y)
            val rx = event.getAxisValue(MotionEvent.AXIS_Z)
            viewModel.keyMoveX = if (abs(lx) > dead) lx else 0f
            viewModel.keyMoveY = if (abs(ly) > dead) ly else 0f
            viewModel.gamepadLookX = if (abs(rx) > dead) rx else 0f
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onPause() {
        super.onPause()
        viewModel.onPauseLifecycle()
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        viewModel.onResumeLifecycle()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
