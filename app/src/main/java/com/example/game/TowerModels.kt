package com.example.game

import com.example.data.GameSettings

enum class SceneScreen {
    DISCLAIMER,
    MAIN_MENU,
    PLAYING,
    MIRROR_CLIMAX,
    EPILOGUE,
    CLIFFHANGER,
}

enum class ElenaAiState {
    PATRULLA,
    SOSPECHA,
    ALERTA,
    RETORNO,
}

enum class PropKind {
    BED_HIDE,
    CLOSET_HIDE,
    STAIRS_HIDE,
    TABLE_HIDE,
    CABINET_HIDE,
    WASHER_HIDE,
    ITEM_SLIPPERS,
    ITEM_COAT,
    ITEM_KEY,
    LIGHT_SWITCH,
    STAIRS_DOWN,
    BASEMENT_DOOR,
    MIRROR_GOAL,
}

data class Vec2(val x: Float, val y: Float)

data class FloorProp(
    val id: String,
    val kind: PropKind,
    val x: Float,
    val y: Float,
    val label: String,
    val collected: Boolean = false,
    val active: Boolean = false,
) {
    val isHideSpot: Boolean
        get() = kind == PropKind.BED_HIDE ||
            kind == PropKind.CLOSET_HIDE ||
            kind == PropKind.STAIRS_HIDE ||
            kind == PropKind.TABLE_HIDE ||
            kind == PropKind.CABINET_HIDE ||
            kind == PropKind.WASHER_HIDE
}

data class CeilingLamp(
    val x: Float,
    val y: Float,
    val flickerSeed: Float,
    val baseIntensity: Float = 1f,
    val enabled: Boolean = true,
)

data class FloorDefinition(
    val index: Int, // 0 = Piso 2 (Dormitorios), 1 = Piso 1 (Sala/Cocina), 2 = Sótano
    val isConcrete: Boolean,
    val width: Int,
    val height: Int,
    // Row-major grid: '#' = wall, '.' = floor, 'C' = creaky plank floor, 'D' = basement locked door wall
    val rows: List<String>,
    val spawnPos: Vec2,
    val spawnYaw: Float,
    val elenaStart: Vec2,
    val elenaPatrol: List<Vec2>,
    val props: List<FloorProp>,
    val lamps: List<CeilingLamp>,
    val wallBaseTint: Int,
) {
    fun tileAt(gx: Int, gy: Int): Char {
        if (gx < 0 || gy < 0 || gy >= height || gx >= width) return '#'
        return rows[gy][gx]
    }

    fun isSolid(gx: Int, gy: Int, basementUnlocked: Boolean): Boolean {
        val ch = tileAt(gx, gy)
        return ch == '#' || (ch == 'D' && !basementUnlocked)
    }

    fun isCreaky(wx: Float, wy: Float): Boolean {
        return tileAt(wx.toInt(), wy.toInt()) == 'C'
    }
}

data class SubtitleMessage(
    val speaker: String,
    val text: String,
    val remainingSec: Float,
    val isWhisper: Boolean = false,
)

data class WorldRenderSnapshot(
    val floorIndex: Int = 0,
    val floor: FloorDefinition = TowerLevels.buildFloor(0),
    val playerX: Float = 2.5f,
    val playerY: Float = 2.5f,
    val playerYaw: Float = 0f,
    val walkBob: Float = 0f,
    val isCrouching: Boolean = false,
    val isHiding: Boolean = false,
    val hidingKind: PropKind? = null,
    val elenaX: Float = 9.5f,
    val elenaY: Float = 5.5f,
    val elenaAngle: Float = 0f,
    val elenaState: ElenaAiState = ElenaAiState.PATRULLA,
    val elenaDist: Float = 8f,
    val elenaWalkPhase: Float = 0f,
    val elenaShadowScale: Float = 1f,
    val elenaCalm: Boolean = false,
    val basementUnlocked: Boolean = false,
    val lampDimmed: Boolean = false,
    val timeSec: Float = 0f,
    val screenShake: Float = 0f,
)

data class GameUiState(
    val screen: SceneScreen = SceneScreen.DISCLAIMER,
    val settings: GameSettings = GameSettings(),
    val showOptions: Boolean = false,
    val isPaused: Boolean = false,
    val isCaught: Boolean = false,
    val micPermissionGranted: Boolean = false,
    val micLevel: Float = 0f, // 0..1 smoothed normalized
    val noiseLevel: Float = 0f, // 0..1 combined player + mic noise
    val noiseAlertTier: Int = 0, // 0 silent, 1 suspicion, 2 alert
    val stamina: Float = 1f, // 0..1
    val isHoldingBreath: Boolean = false,
    val isRunning: Boolean = false,
    val isCrouching: Boolean = false,
    val isHiding: Boolean = false,
    val hasSlippers: Boolean = false,
    val hasCoat: Boolean = false,
    val hasBasementKey: Boolean = false,
    val basementUnlocked: Boolean = false,
    val nearbyPropLabel: String? = null,
    val nearbyPropKind: PropKind? = null,
    val nearbyIsHide: Boolean = false,
    val subtitle: SubtitleMessage? = null,
    val tutorialHint: String? = null,
    val floorIndex: Int = 0,
    val vignetteTension: Float = 0f,
    val cinematicProgress: Float = 0f, // 0..1 driven by ViewModel
    val cinematicPhase: Int = 0,
    val world: WorldRenderSnapshot = WorldRenderSnapshot(),
)
