package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

data class PlayerInput(
    val moveX: Float = 0f, // -1 strafe left, +1 strafe right
    val moveY: Float = 0f, // +1 forward, -1 backward
    val lookDeltaYaw: Float = 0f, // radians delta this frame
    val runPressed: Boolean = false,
    val holdBreathPressed: Boolean = false,
)

interface EngineCallbacks {
    fun onElenaSpeak(line: String, isWhisper: Boolean, trembling: Boolean = false)
    fun onPlayerStep(isConcrete: Boolean, creaky: Boolean, volume: Float)
    fun onElenaStep(isConcrete: Boolean, gain: Float, pan: Float)
    fun onHeartbeat(intensity: Float)
    fun onAlertTriggered()
    fun onPropEffect(kind: PropKind)
    fun onFloorChanged(newFloorIndex: Int, hasSlippers: Boolean, hasCoat: Boolean)
    fun onMirrorClimax()
    fun onCaught()
}

/**
 * Fixed-step game simulation for La Torre Capítulo 1.
 * Handles player physics, line-of-sight stealth, creaky floorboards,
 * microphone sensitivity tiers, Elena's 4-state AI, and floor transitions.
 */
class TowerEngine(private val callbacks: EngineCallbacks) {

    var floor: FloorDefinition = TowerLevels.buildFloor(0)
        private set

    var props: List<FloorProp> = floor.props
        private set

    var playerX = floor.spawnPos.x
        private set
    var playerY = floor.spawnPos.y
        private set
    var playerYaw = floor.spawnYaw
        private set

    var isCrouching = false
        private set
    var isHiding = false
        private set
    var hidingProp: FloorProp? = null
        private set

    var stamina = 1f
        private set
    var isRunning = false
        private set
    var isHoldingBreath = false
        private set

    var hasSlippers = false
        private set
    var hasCoat = false
        private set
    var hasBasementKey = false
        private set
    var basementUnlocked = false
        private set
    var lampDimmed = false
        private set

    // Elena AI
    var elenaX = floor.elenaStart.x
        private set
    var elenaY = floor.elenaStart.y
        private set
    var elenaAngle = PI.toFloat()
        private set
    var elenaState = ElenaAiState.PATRULLA
        private set
    var elenaShadowScale = 1f
        private set
    var elenaWalkPhase = 0f
        private set

    private var patrolIdx = 0
    private var targetX = floor.elenaPatrol.first().x
    private var targetY = floor.elenaPatrol.first().y
    private var stateTimer = 0f
    private var speakCooldown = 0f
    private var elenaStepTimer = 0f
    private var playerStepTimer = 0f
    private var heartbeatTimer = 0f
    private var creakCooldown = 0f
    private var walkBob = 0f
    private var screenShake = 0f
    private var timeSec = 0f

    var subtitle: SubtitleMessage? = null
        private set
    var noiseLevel = 0f
        private set
    var noiseAlertTier = 0
        private set
    var tutorialHint: String? = null
        private set

    private val rng = Random(1337)

    private val suspicionLines = listOf(
        "Hijo, no te preocupes…",
        "¿Mateo? Solo quiero verte…",
        "Sal de ahí, mi vida… no pasa nada.",
        "Sé que estás cerquita…",
    )

    private val alertLines = listOf(
        "¡Hijo, ven con mamá!",
        "¡Te escuché! No corras…",
        "¡Solo quiero abrazarte!",
    )

    private val returnLines = listOf(
        "Parece que solo fue el viento…",
        "Ay… debo estar cansada.",
        "Donde sea que estés, ya aparecerás…",
    )

    fun loadFloor(
        floorIndex: Int,
        keepSlippers: Boolean,
        keepCoat: Boolean,
        resetInventory: Boolean = false,
    ) {
        floor = TowerLevels.buildFloor(floorIndex.coerceIn(0, 2))
        props = floor.props.map { p ->
            when {
                !resetInventory && p.kind == PropKind.ITEM_SLIPPERS && keepSlippers ->
                    p.copy(collected = true)
                !resetInventory && p.kind == PropKind.ITEM_COAT && keepCoat ->
                    p.copy(collected = true)
                else -> p
            }
        }
        playerX = floor.spawnPos.x
        playerY = floor.spawnPos.y
        playerYaw = floor.spawnYaw
        isCrouching = false
        isHiding = false
        hidingProp = null
        stamina = 1f
        isRunning = false
        isHoldingBreath = false

        hasSlippers = !resetInventory && keepSlippers
        hasCoat = !resetInventory && keepCoat
        if (floorIndex < 2) {
            hasBasementKey = false
            basementUnlocked = false
        } else {
            hasBasementKey = true
            basementUnlocked = true
        }
        lampDimmed = false

        elenaX = floor.elenaStart.x
        elenaY = floor.elenaStart.y
        elenaAngle = atan2(playerY - elenaY, playerX - elenaX)
        elenaState = ElenaAiState.PATRULLA
        elenaShadowScale = if (floorIndex == 2) 1.35f else 1f
        patrolIdx = 1 % floor.elenaPatrol.size
        targetX = floor.elenaPatrol[patrolIdx].x
        targetY = floor.elenaPatrol[patrolIdx].y
        stateTimer = 0f
        speakCooldown = 1.8f
        elenaStepTimer = 0.5f
        playerStepTimer = 0.3f
        heartbeatTimer = 0.6f
        creakCooldown = 0f
        screenShake = 0f
        noiseLevel = 0f
        noiseAlertTier = 0

        tutorialHint = when (floorIndex) {
            0 -> "Usa el joystick para moverte. Escóndete bajo la cama o el clóset si ella se acerca."
            1 -> "Las tablas gastadas crujen. Busca la llave del sótano y evita la luz directa."
            else -> "El sótano. Llega al espejo al fondo para que vea su reflejo."
        }
    }

    fun toggleCrouchOrHide() {
        if (isHiding) {
            exitHideSpot()
            return
        }
        val nearHide = findNearestProp(maxDist = 1.55f) { it.isHideSpot }
        if (nearHide != null) {
            enterHideSpot(nearHide)
        } else {
            isCrouching = !isCrouching
            callbacks.onPropEffect(PropKind.BED_HIDE)
        }
    }

    fun interact() {
        if (isHiding) {
            exitHideSpot()
            return
        }
        val prop = findNearestProp(maxDist = 1.75f) { !it.collected } ?: return
        when (prop.kind) {
            PropKind.BED_HIDE,
            PropKind.CLOSET_HIDE,
            PropKind.STAIRS_HIDE,
            PropKind.TABLE_HIDE,
            PropKind.CABINET_HIDE,
            PropKind.WASHER_HIDE -> enterHideSpot(prop)

            PropKind.ITEM_SLIPPERS -> {
                markCollected(prop.id)
                hasSlippers = true
                callbacks.onPropEffect(prop.kind)
                showSubtitle("Mateo", "Pantuflas suaves… ahora haré menos ruido.", 3.2f, true)
            }

            PropKind.ITEM_COAT -> {
                markCollected(prop.id)
                hasCoat = true
                callbacks.onPropEffect(prop.kind)
                showSubtitle("Mateo", "Abrigo oscuro… me oculta mejor en las sombras.", 3.2f, true)
            }

            PropKind.ITEM_KEY -> {
                markCollected(prop.id)
                hasBasementKey = true
                callbacks.onPropEffect(prop.kind)
                showSubtitle("Mateo", "Encontré la llave del sótano.", 3.0f, true)
                tutorialHint = "Abre la puerta del sótano y baja las escaleras."
            }

            PropKind.LIGHT_SWITCH -> {
                lampDimmed = !lampDimmed
                callbacks.onPropEffect(prop.kind)
                // Clicking switch creates mild distraction noise at the switch position
                if (hypot(elenaX - prop.x, elenaY - prop.y) < 8.5f && elenaState != ElenaAiState.ALERTA) {
                    elenaState = ElenaAiState.SOSPECHA
                    targetX = prop.x
                    targetY = prop.y
                    stateTimer = 5.5f
                    if (speakCooldown <= 0f) {
                        triggerElenaSpeech(suspicionLines.random(rng), trembling = false)
                    }
                }
                showSubtitle(
                    "Mateo",
                    if (lampDimmed) "Apagué el pasillo… quizá se distraiga." else "Encendí el pasillo.",
                    2.6f,
                    true,
                )
            }

            PropKind.BASEMENT_DOOR -> {
                if (basementUnlocked) {
                    showSubtitle("Mateo", "La puerta ya está abierta.", 1.8f, true)
                } else if (hasBasementKey) {
                    basementUnlocked = true
                    markCollected(prop.id)
                    callbacks.onPropEffect(prop.kind)
                    showSubtitle("Mateo", "Abierta… ahora baja con cuidado.", 2.6f, true)
                    // Unlocking makes a faint click sound Elena might hear
                    alertElenaAtNoise(playerX, playerY, tier = 1)
                } else {
                    callbacks.onPropEffect(PropKind.LIGHT_SWITCH)
                    showSubtitle("Mateo", "Está cerrada con llave. Necesito la llave del sótano.", 3.0f, true)
                }
            }

            PropKind.STAIRS_DOWN -> {
                if (floor.index == 0) {
                    callbacks.onPropEffect(PropKind.BASEMENT_DOOR)
                    loadFloor(1, hasSlippers, hasCoat)
                    callbacks.onFloorChanged(1, hasSlippers, hasCoat)
                } else if (floor.index == 1) {
                    if (basementUnlocked) {
                        callbacks.onPropEffect(PropKind.BASEMENT_DOOR)
                        loadFloor(2, hasSlippers, hasCoat)
                        callbacks.onFloorChanged(2, hasSlippers, hasCoat)
                    } else {
                        showSubtitle("Mateo", "Primero abre la puerta del sótano.", 2.5f, true)
                    }
                }
            }

            PropKind.MIRROR_GOAL -> {
                callbacks.onMirrorClimax()
            }
        }
    }

    private fun enterHideSpot(prop: FloorProp) {
        isHiding = true
        isCrouching = true
        hidingProp = prop
        // Face out toward the center of the room so Mateo can watch Elena's feet pass by
        val dirX = playerX - prop.x
        val dirY = playerY - prop.y
        if (hypot(dirX, dirY) > 0.05f) {
            playerYaw = atan2(dirY, dirX)
        }
        callbacks.onPropEffect(prop.kind)
        if (floor.index == 0) {
            tutorialHint = "Mantén el silencio o pulsa Aire para aguantar la respiración."
        }
    }

    private fun exitHideSpot() {
        isHiding = false
        hidingProp = null
        isCrouching = true
        callbacks.onPropEffect(PropKind.BED_HIDE)
    }

    fun step(
        dtRaw: Float,
        input: PlayerInput,
        rawMicLevel: Float,
        micEnabled: Boolean,
        micSensitivity: Float,
    ) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        timeSec += dt
        if (speakCooldown > 0f) speakCooldown -= dt
        if (creakCooldown > 0f) creakCooldown -= dt
        if (screenShake > 0f) screenShake = (screenShake - dt * 2.5f).coerceAtLeast(0f)

        // Update subtitle timer
        subtitle = subtitle?.let {
            val next = it.remainingSec - dt
            if (next <= 0f) null else it.copy(remainingSec = next)
        }

        // Camera yaw
        if (!isHiding) {
            playerYaw += input.lookDeltaYaw
        } else {
            // Subtle peek turn inside hiding spot
            playerYaw += input.lookDeltaYaw * 0.4f
        }

        // Breathing & Stamina
        isHoldingBreath = input.holdBreathPressed && stamina > 0.06f
        val moveMag = hypot(input.moveX, input.moveY).coerceIn(0f, 1f)
        isRunning = !isHiding && !isCrouching && input.runPressed && moveMag > 0.25f && stamina > 0.08f

        when {
            isHoldingBreath -> stamina = (stamina - dt * 0.22f).coerceAtLeast(0f)
            isRunning -> stamina = (stamina - dt * 0.24f).coerceAtLeast(0f)
            else -> stamina = (stamina + dt * 0.16f).coerceAtMost(1f)
        }

        // Player movement (only when not hiding)
        var moveNoise = 0f
        if (!isHiding && moveMag > 0.06f) {
            val baseSpeed = when {
                isRunning -> 3.45f
                isCrouching -> 1.15f
                else -> 2.15f
            }
            val forwardX = cos(playerYaw)
            val forwardY = sin(playerYaw)
            val rightX = -sin(playerYaw)
            val rightY = cos(playerYaw)

            val vx = (forwardX * input.moveY + rightX * input.moveX) * baseSpeed * dt
            val vy = (forwardY * input.moveY + rightY * input.moveX) * baseSpeed * dt

            val radius = 0.24f
            val nextX = playerX + vx
            if (!collides(nextX, playerY, radius)) {
                playerX = nextX
            }
            val nextY = playerY + vy
            if (!collides(playerX, nextY, radius)) {
                playerY = nextY
            }

            walkBob += dt * when {
                isRunning -> 14f
                isCrouching -> 6f
                else -> 9.5f
            }

            val slipperFactor = if (hasSlippers) 0.55f else 1f
            moveNoise = when {
                isRunning -> 0.85f * slipperFactor
                isCrouching -> 0.08f * slipperFactor
                else -> 0.30f * slipperFactor
            }

            val onCreaky = floor.isCreaky(playerX, playerY)
            if (onCreaky && !isCrouching && !hasSlippers) {
                moveNoise = (moveNoise + 0.45f).coerceAtMost(1f)
            }

            playerStepTimer -= dt
            if (playerStepTimer <= 0f) {
                val creaked = onCreaky && !isCrouching && creakCooldown <= 0f
                if (creaked) creakCooldown = 1.4f
                callbacks.onPlayerStep(floor.isConcrete, creaked, (moveNoise + 0.2f).coerceIn(0.2f, 0.9f))
                playerStepTimer = when {
                    isRunning -> 0.28f
                    isCrouching -> 0.62f
                    else -> 0.43f
                }
            }
        } else {
            walkBob = 0f
            // Gasping softly if stamina hits zero while holding breath
            if (stamina <= 0.02f && input.holdBreathPressed) {
                moveNoise = 0.38f
            }
        }

        // Microphone input detection
        val effMic = if (micEnabled) {
            val scaled = rawMicLevel * (0.45f + micSensitivity * 1.15f)
            // Holding breath muffles soft breathing, though loud bumps still slip through
            if (isHoldingBreath) (scaled * 0.35f).coerceAtMost(0.55f) else scaled
        } else {
            0f
        }

        noiseLevel = maxOf(moveNoise, effMic).coerceIn(0f, 1f)
        noiseAlertTier = when {
            noiseLevel >= 0.68f -> 2
            noiseLevel >= 0.34f -> 1
            else -> 0
        }

        // Update Elena AI
        updateElena(dt)

        // Heartbeat audio + haptics scaled by Elena proximity & state
        val distToElena = hypot(elenaX - playerX, elenaY - playerY)
        val fearRange = if (elenaState == ElenaAiState.ALERTA) 8.5f else 5.8f
        val tension = (1f - distToElena / fearRange).coerceIn(0f, 1f)
        if (tension > 0.22f) {
            heartbeatTimer -= dt
            if (heartbeatTimer <= 0f) {
                val intensity = (tension * if (elenaState == ElenaAiState.ALERTA) 1f else 0.78f)
                    .coerceIn(0.2f, 1f)
                callbacks.onHeartbeat(intensity)
                heartbeatTimer = (1.15f - tension * 0.68f).coerceIn(0.38f, 1.15f)
            }
        } else {
            heartbeatTimer = 0.45f
        }
    }

    private fun updateElena(dt: Float) {
        val dist = hypot(playerX - elenaX, playerY - elenaY)
        val hasLos = hasLineOfSight(elenaX, elenaY, playerX, playerY)
        val sightRange = (if (hasCoat) 4.6f else 6.6f) * (if (lampDimmed) 0.72f else 1f)
        val seesPlayer = !isHiding && dist < sightRange && hasLos

        // Audio detection based on tier & distance
        if (noiseAlertTier == 2 && dist < 9.5f) {
            alertElenaAtNoise(playerX, playerY, tier = 2)
        } else if (noiseAlertTier == 1 && dist < 6.8f && elenaState != ElenaAiState.ALERTA) {
            alertElenaAtNoise(playerX, playerY, tier = 1)
        }

        if (seesPlayer && dist < sightRange * 0.85f) {
            val prev = elenaState
            elenaState = ElenaAiState.ALERTA
            targetX = playerX
            targetY = playerY
            stateTimer = 4.5f
            if (prev != ElenaAiState.ALERTA) {
                callbacks.onAlertTriggered()
                if (speakCooldown <= 0f) {
                    triggerElenaSpeech(alertLines.random(rng), trembling = false)
                }
            }
        }

        // State movement speed & target logic
        val speed = when (elenaState) {
            ElenaAiState.PATRULLA -> if (floor.index == 2) 1.32f else 1.12f
            ElenaAiState.SOSPECHA -> 0.92f // Creeps slowly toward hiding spot — terrifying!
            ElenaAiState.ALERTA -> 2.38f
            ElenaAiState.RETORNO -> 1.18f
        }

        when (elenaState) {
            ElenaAiState.PATRULLA -> {
                val wpDist = hypot(targetX - elenaX, targetY - elenaY)
                if (wpDist < 0.35f) {
                    patrolIdx = (patrolIdx + 1) % floor.elenaPatrol.size
                    val next = floor.elenaPatrol[patrolIdx]
                    targetX = next.x
                    targetY = next.y
                }
            }

            ElenaAiState.SOSPECHA -> {
                stateTimer -= dt
                if (hypot(targetX - elenaX, targetY - elenaY) < 0.55f || stateTimer <= 0f) {
                    elenaState = ElenaAiState.RETORNO
                    stateTimer = 3.2f
                    if (speakCooldown <= 0f) {
                        triggerElenaSpeech(returnLines.random(rng), trembling = false)
                    }
                }
            }

            ElenaAiState.ALERTA -> {
                stateTimer -= dt
                if (seesPlayer) {
                    targetX = playerX
                    targetY = playerY
                    stateTimer = 4.0f
                }
                if (stateTimer <= 0f || hypot(targetX - elenaX, targetY - elenaY) < 0.45f) {
                    elenaState = ElenaAiState.SOSPECHA
                    stateTimer = 3.5f
                }
            }

            ElenaAiState.RETORNO -> {
                stateTimer -= dt
                val wp = floor.elenaPatrol[patrolIdx]
                targetX = wp.x
                targetY = wp.y
                if (stateTimer <= 0f || hypot(targetX - elenaX, targetY - elenaY) < 0.5f) {
                    elenaState = ElenaAiState.PATRULLA
                }
            }
        }

        // Smoothly steer toward target with wall avoidance sliding
        val dx = targetX - elenaX
        val dy = targetY - elenaY
        val d = hypot(dx, dy)
        if (d > 0.08f) {
            val desiredAngle = atan2(dy, dx)
            elenaAngle = lerpAngle(elenaAngle, desiredAngle, (dt * 4.2f).coerceAtMost(1f))
            val stepX = (dx / d) * speed * dt
            val stepY = (dy / d) * speed * dt
            if (!collides(elenaX + stepX, elenaY, 0.25f)) {
                elenaX += stepX
            }
            if (!collides(elenaX, elenaY + stepY, 0.25f)) {
                elenaY += stepY
            }
            elenaWalkPhase += dt * speed * 4.6f

            // Directional footsteps
            elenaStepTimer -= dt
            if (elenaStepTimer <= 0f) {
                val gain = (1f - dist / 10.5f).coerceIn(0f, 1f) * if (elenaState == ElenaAiState.ALERTA) 1f else 0.72f
                if (gain > 0.08f) {
                    val relAngle = normalizeAngle(atan2(elenaY - playerY, elenaX - playerX) - playerYaw)
                    val pan = sin(relAngle).coerceIn(-1f, 1f)
                    callbacks.onElenaStep(floor.isConcrete, gain, pan)
                }
                elenaStepTimer = (0.76f / (speed * 0.8f)).coerceIn(0.28f, 0.85f)
            }
        }

        // Shadow grows monstrously when suspicious or chasing
        val targetShadow = when (elenaState) {
            ElenaAiState.PATRULLA -> if (floor.index == 2) 1.35f else 1.0f
            ElenaAiState.SOSPECHA -> 1.48f
            ElenaAiState.ALERTA -> 1.95f
            ElenaAiState.RETORNO -> 1.12f
        }
        elenaShadowScale += (targetShadow - elenaShadowScale) * (dt * 3f).coerceAtMost(1f)

        if (elenaState == ElenaAiState.ALERTA && dist < 4.5f) {
            screenShake = (1f - dist / 4.5f) * 0.55f
        }

        // Catch check: if Mateo is exposed and Elena reaches him (OR screams loud inside hide spot right next to her)
        val caughtExposed = !isHiding && dist < 0.72f
        val caughtLoudHide = isHiding && dist < 0.95f && noiseAlertTier == 2
        if (caughtExposed || caughtLoudHide) {
            callbacks.onCaught()
        }
    }

    private fun alertElenaAtNoise(x: Float, y: Float, tier: Int) {
        targetX = x
        targetY = y
        if (tier >= 2) {
            val prev = elenaState
            elenaState = ElenaAiState.ALERTA
            stateTimer = 5.0f
            if (prev != ElenaAiState.ALERTA) {
                callbacks.onAlertTriggered()
                if (speakCooldown <= 0f) {
                    triggerElenaSpeech(alertLines.random(rng), trembling = false)
                }
            }
        } else if (elenaState == ElenaAiState.PATRULLA || elenaState == ElenaAiState.RETORNO) {
            elenaState = ElenaAiState.SOSPECHA
            stateTimer = 6.2f
            if (speakCooldown <= 0f) {
                triggerElenaSpeech(suspicionLines.random(rng), trembling = false)
            }
        }
    }

    private fun triggerElenaSpeech(line: String, trembling: Boolean) {
        speakCooldown = 6.5f
        showSubtitle("Elena", line, 3.8f, isWhisper = true)
        callbacks.onElenaSpeak(line, true, trembling)
    }

    private fun showSubtitle(speaker: String, text: String, durationSec: Float, isWhisper: Boolean) {
        subtitle = SubtitleMessage(speaker, text, durationSec, isWhisper)
    }

    private fun markCollected(id: String) {
        props = props.map { if (it.id == id) it.copy(collected = true) else it }
    }

    fun getNearbyInteractable(): FloorProp? {
        if (isHiding) return hidingProp
        return findNearestProp(maxDist = 1.75f) { !it.collected }
    }

    private fun findNearestProp(maxDist: Float, filter: (FloorProp) -> Boolean): FloorProp? {
        var best: FloorProp? = null
        var bestDist = maxDist
        for (p in props) {
            if (!filter(p)) continue
            val d = hypot(p.x - playerX, p.y - playerY)
            if (d < bestDist) {
                bestDist = d
                best = p
            }
        }
        return best
    }

    private fun collides(x: Float, y: Float, radius: Float): Boolean {
        val corners = arrayOf(
            x - radius to y - radius,
            x + radius to y - radius,
            x - radius to y + radius,
            x + radius to y + radius,
        )
        for ((cx, cy) in corners) {
            if (floor.isSolid(cx.toInt(), cy.toInt(), basementUnlocked)) return true
        }
        return false
    }

    private fun hasLineOfSight(x0: Float, y0: Float, x1: Float, y1: Float): Boolean {
        val dist = hypot(x1 - x0, y1 - y0)
        val steps = (dist * 5f).toInt().coerceAtLeast(1)
        for (i in 1 until steps) {
            val u = i.toFloat() / steps
            val sx = x0 + (x1 - x0) * u
            val sy = y0 + (y1 - y0) * u
            if (floor.isSolid(sx.toInt(), sy.toInt(), basementUnlocked)) return false
        }
        return true
    }

    fun snapshot(): WorldRenderSnapshot {
        val dist = hypot(elenaX - playerX, elenaY - playerY)
        return WorldRenderSnapshot(
            floorIndex = floor.index,
            floor = floor.copy(props = props),
            playerX = playerX,
            playerY = playerY,
            playerYaw = playerYaw,
            walkBob = walkBob,
            isCrouching = isCrouching,
            isHiding = isHiding,
            hidingKind = hidingProp?.kind,
            elenaX = elenaX,
            elenaY = elenaY,
            elenaAngle = elenaAngle,
            elenaState = elenaState,
            elenaDist = dist,
            elenaWalkPhase = elenaWalkPhase,
            elenaShadowScale = elenaShadowScale,
            elenaCalm = false,
            basementUnlocked = basementUnlocked,
            lampDimmed = lampDimmed,
            timeSec = timeSec,
            screenShake = screenShake,
        )
    }

    companion object {
        fun normalizeAngle(rad: Float): Float {
            var a = rad
            val twoPi = (PI * 2.0).toFloat()
            while (a > PI.toFloat()) a -= twoPi
            while (a < -PI.toFloat()) a += twoPi
            return a
        }

        fun lerpAngle(from: Float, to: Float, t: Float): Float {
            val diff = normalizeAngle(to - from)
            return from + diff * t
        }
    }
}
