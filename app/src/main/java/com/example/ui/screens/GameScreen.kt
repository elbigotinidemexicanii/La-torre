package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.DoNotStep
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.South
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.GameUiState
import com.example.ui.renderer.FirstPersonWorldCanvas
import kotlin.math.hypot

@Composable
fun GameScreen(
    uiState: GameUiState,
    onJoystickChange: (Float, Float) -> Unit,
    onLookDrag: (Float) -> Unit,
    onRunHeld: (Boolean) -> Unit,
    onBreathHeld: (Boolean) -> Unit,
    onCrouchOrHide: () -> Unit,
    onInteract: () -> Unit,
    onPause: () -> Unit,
    onOpenOptions: () -> Unit,
    onRestartFloor: () -> Unit,
    onReturnMenu: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Live 3D Raycast World Canvas
        FirstPersonWorldCanvas(
            world = uiState.world,
            modifier = Modifier.fillMaxSize(),
        )

        // 2. Touch camera look zone across the upper/middle right area
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onLookDrag(dragAmount.x)
                    }
                }
        )

        // 3. Landscape HUD overlay inside safe drawing area
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            // Top-left: Floor name, concise objective, and collected gear badges
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.56f))
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        val floorName = when (uiState.floorIndex) {
                            0 -> stringResource(R.string.floor_2_name)
                            1 -> stringResource(R.string.floor_1_name)
                            else -> stringResource(R.string.floor_basement_name)
                        }
                        Text(
                            text = floorName.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    // Compact collected item icons
                    if (uiState.hasSlippers) {
                        GearBadge(Icons.Rounded.DoNotStep, stringResource(R.string.cd_item_slippers))
                    }
                    if (uiState.hasCoat) {
                        GearBadge(Icons.Rounded.Checkroom, stringResource(R.string.cd_item_coat))
                    }
                    if (uiState.hasBasementKey) {
                        GearBadge(Icons.Rounded.Key, stringResource(R.string.cd_item_key))
                    }
                }

                val objText = when {
                    uiState.floorIndex == 0 -> stringResource(R.string.obj_floor_2)
                    uiState.floorIndex == 1 && !uiState.hasBasementKey -> stringResource(R.string.obj_floor_1_key)
                    uiState.floorIndex == 1 -> stringResource(R.string.obj_floor_1_door)
                    else -> stringResource(R.string.obj_basement)
                }
                Text(
                    text = objText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.42f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }

            // Top-right: Vertical tower indicator, noise/mic meter, stamina bar, and Pause button
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Noise & Mic level pill
                val meterColor = when (uiState.noiseAlertTier) {
                    2 -> MaterialTheme.colorScheme.error
                    1 -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.56f))
                        .border(1.dp, meterColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (uiState.settings.micEnabled && uiState.micPermissionGranted) {
                            Icons.Rounded.Mic
                        } else {
                            Icons.Rounded.MicOff
                        },
                        contentDescription = stringResource(R.string.cd_mic_level),
                        tint = meterColor,
                        modifier = Modifier.size(16.dp),
                    )
                    LinearProgressIndicator(
                        progress = { uiState.noiseLevel.coerceIn(0.03f, 1f) },
                        modifier = Modifier
                            .width(48.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = meterColor,
                        trackColor = Color.White.copy(alpha = 0.14f),
                    )
                }

                // Compact vertical tower floor dots (Piso 2 / Piso 1 / Sótano)
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(horizontal = 5.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    for (f in 0..2) {
                        Box(
                            modifier = Modifier
                                .size(width = 10.dp, height = 5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (f == uiState.floorIndex) MaterialTheme.colorScheme.primary
                                    else Color.White.copy(alpha = 0.22f)
                                )
                        )
                    }
                }

                IconButton(
                    onClick = onPause,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f))
                        .testTag("pause_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = stringResource(R.string.cd_pause),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Center contextual interact prompt + subtle subtitles
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnimatedVisibility(
                    visible = uiState.nearbyPropLabel != null && !uiState.isPaused && !uiState.isCaught,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    uiState.nearbyPropLabel?.let { label ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (uiState.nearbyIsHide) Icons.Rounded.VisibilityOff else Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }

                // Breath / Stamina bar (only prominent when draining/recovering)
                if (uiState.stamina < 0.98f || uiState.isHoldingBreath || uiState.isRunning) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Air,
                            contentDescription = null,
                            tint = if (uiState.isHoldingBreath) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        LinearProgressIndicator(
                            progress = { uiState.stamina.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .width(120.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = if (uiState.stamina < 0.28f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                            trackColor = Color.White.copy(alpha = 0.16f),
                        )
                    }
                }

                // Spoken dialogue subtitles (Elena's false sweet whispers / Mateo thoughts)
                AnimatedVisibility(
                    visible = uiState.subtitle != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    uiState.subtitle?.let { sub ->
                        Text(
                            text = if (sub.speaker == "Elena") "«${sub.text}»" else sub.text,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontStyle = if (sub.isWhisper) FontStyle.Italic else FontStyle.Normal,
                            ),
                            color = if (sub.speaker == "Elena") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .widthIn(max = 420.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // Bottom-Left: Ergonomic translucent Virtual Analog Joystick
            VirtualJoystick(
                onMove = onJoystickChange,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 8.dp, bottom = 6.dp),
            )

            // Bottom-Right: Ergonomic translucent action cluster (>= 48.dp touch targets!)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HoldActionButton(
                        label = stringResource(R.string.btn_run),
                        icon = Icons.AutoMirrored.Rounded.DirectionsRun,
                        active = uiState.isRunning,
                        onPressChange = onRunHeld,
                        testTag = "btn_run",
                    )
                    HoldActionButton(
                        label = stringResource(R.string.btn_hold_breath),
                        icon = Icons.Rounded.Air,
                        active = uiState.isHoldingBreath,
                        accent = MaterialTheme.colorScheme.secondary,
                        onPressChange = onBreathHeld,
                        testTag = "btn_hold_breath",
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TapActionButton(
                        label = when {
                            uiState.isHiding -> stringResource(R.string.btn_exit_hide)
                            uiState.nearbyIsHide -> stringResource(R.string.btn_hide)
                            uiState.isCrouching -> stringResource(R.string.btn_stand)
                            else -> stringResource(R.string.btn_crouch)
                        },
                        icon = if (uiState.isHiding || uiState.nearbyIsHide) Icons.Rounded.VisibilityOff else Icons.Rounded.South,
                        highlighted = uiState.isHiding || uiState.isCrouching,
                        onClick = onCrouchOrHide,
                        testTag = "btn_crouch_hide",
                    )
                    TapActionButton(
                        label = stringResource(R.string.btn_interact),
                        icon = Icons.Rounded.TouchApp,
                        highlighted = uiState.nearbyPropLabel != null,
                        onClick = onInteract,
                        testTag = "btn_interact",
                    )
                }
            }
        }

        // 4. Pause Overlay
        if (uiState.isPaused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .width(300.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.pause_title).uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onPause,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_resume"),
                    ) {
                        Text(stringResource(R.string.btn_resume).uppercase())
                    }
                    OutlinedButton(
                        onClick = onOpenOptions,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_pause_options"),
                    ) {
                        Text(stringResource(R.string.menu_options).uppercase(), color = MaterialTheme.colorScheme.onSurface)
                    }
                    OutlinedButton(
                        onClick = onRestartFloor,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_restart_floor"),
                    ) {
                        Text(stringResource(R.string.btn_restart_floor).uppercase(), color = MaterialTheme.colorScheme.onSurface)
                    }
                    OutlinedButton(
                        onClick = onReturnMenu,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_pause_menu"),
                    ) {
                        Text(stringResource(R.string.btn_main_menu).uppercase(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // 5. Caught Overlay (psychological tension, zero gore)
        if (uiState.isCaught) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF140808).copy(alpha = 0.90f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.caught_title).uppercase(),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = stringResource(R.string.caught_subtitle),
                        style = MaterialTheme.typography.titleLarge.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = onRestartFloor,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.height(48.dp).testTag("caught_retry_button"),
                        ) {
                            Text(stringResource(R.string.btn_restart_floor).uppercase())
                        }
                        OutlinedButton(
                            onClick = onReturnMenu,
                            modifier = Modifier.height(48.dp).testTag("caught_menu_button"),
                        ) {
                            Text(stringResource(R.string.btn_main_menu).uppercase(), color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GearBadge(icon: ImageVector, contentDescription: String) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.56f))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    val sizeDp = 122.dp
    val ringColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f)
    val knobColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)

    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.28f))
            .border(1.5.dp, ringColor, CircleShape)
            .pointerInput(Unit) {
                val maxRadius = size.width * 0.36f
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val center = Offset(size.width / 2f, size.height / 2f)
                    fun emit(pos: Offset) {
                        val delta = pos - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > maxRadius && dist > 0f) {
                            delta * (maxRadius / dist)
                        } else {
                            delta
                        }
                        knob = clamped
                        val nx = (clamped.x / maxRadius).coerceIn(-1f, 1f)
                        val ny = (-clamped.y / maxRadius).coerceIn(-1f, 1f) // screen up = forward (+1)
                        onMove(nx, ny)
                    }
                    emit(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val pointer = event.changes.firstOrNull { it.id == down.id }
                        if (pointer == null || !pointer.pressed) {
                            break
                        }
                        pointer.consume()
                        emit(pointer.position)
                    }
                    knob = Offset.Zero
                    onMove(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(knobColor, radius = size.width * 0.20f, center = c + knob)
            drawCircle(Color.White.copy(alpha = 0.16f), radius = size.width * 0.20f, center = c + knob)
        }
    }
}

@Composable
private fun HoldActionButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onPressChange: (Boolean) -> Unit,
    testTag: String,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val bg = if (active) accent.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.44f)
    val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
    val border = if (active) accent else Color.White.copy(alpha = 0.28f)

    Box(
        modifier = Modifier
            .size(width = 72.dp, height = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    onPressChange(true)
                    while (true) {
                        val event = awaitPointerEvent()
                        val pointer = event.changes.firstOrNull { it.id == down.id }
                        if (pointer == null || !pointer.pressed) break
                        pointer.consume()
                    }
                    onPressChange(false)
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(19.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
        }
    }
}

@Composable
private fun TapActionButton(
    label: String,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bg = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.88f) else Color.Black.copy(alpha = 0.48f)
    val fg = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
    val border = if (highlighted) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.28f)

    Surface(
        onClick = onClick,
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .size(width = 72.dp, height = 56.dp)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .testTag(testTag),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(19.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
        }
    }
}
