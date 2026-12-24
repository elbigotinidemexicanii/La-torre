package com.example.ui.renderer

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Climax sequence in the Sótano: Elena approaches Mateo in front of the glowing mirror,
 * sees her reflection in shame, and the monstrous shadow dissolves away into dust motes.
 */
@Composable
fun MirrorClimaxCanvas(
    progress: Float,
    phase: Int,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val t = progress * 8.5f

        val bgTop = lerp(Color(0xFF0E1011), Color(0xFF282622), (progress * 1.4f).coerceIn(0f, 1f))
        val bgBot = lerp(Color(0xFF1E2221), Color(0xFF3E352A), (progress * 1.4f).coerceIn(0f, 1f))
        drawRect(Brush.verticalGradient(listOf(bgTop, bgBot)))

        val cx = w * 0.5f
        val mirrorW = h * 0.44f
        val mirrorH = h * 0.72f
        val mirrorTop = h * 0.11f

        // Mirror aura brightening as shadow dissolves
        val auraAlpha = (0.35f + progress * 0.45f).coerceIn(0f, 0.85f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFFF4DC).copy(alpha = auraAlpha), Color(0xFF9EB4CC).copy(alpha = auraAlpha * 0.4f), Color.Transparent),
                center = Offset(cx, mirrorTop + mirrorH * 0.45f),
                radius = mirrorH * 1.1f,
            ),
            radius = mirrorH * 1.1f,
            center = Offset(cx, mirrorTop + mirrorH * 0.45f),
        )

        // Mirror wooden frame & reflective glass
        drawRoundRect(Color(0xFF473624), Offset(cx - mirrorW / 2, mirrorTop), Size(mirrorW, mirrorH), CornerRadius(mirrorW * 0.42f, mirrorW * 0.18f))
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFEAF2FC), Color(0xFFAABCCF), Color(0xFF53606E)),
                mirrorTop,
                mirrorTop + mirrorH,
            ),
            topLeft = Offset(cx - mirrorW * 0.43f, mirrorTop + mirrorH * 0.05f),
            size = Size(mirrorW * 0.86f, mirrorH * 0.90f),
            cornerRadius = CornerRadius(mirrorW * 0.36f, mirrorW * 0.14f),
        )

        // Elena's monstrous shadow peeling off & dissolving in Phase 1..2
        val shadowFade = when (phase) {
            0 -> 0.82f
            1 -> (0.82f * (1f - ((progress - 0.36f) / 0.36f).coerceIn(0f, 1f)))
            else -> 0f
        }
        if (shadowFade > 0.02f) {
            val lift = (1f - shadowFade) * h * 0.25f
            val sx = cx
            val sy = h * 0.62f - lift
            val sW = mirrorW * (1.25f + (1f - shadowFade) * 0.4f)
            val sH = mirrorH * (0.98f + (1f - shadowFade) * 0.2f)
            val path = Path().apply {
                moveTo(sx - sW * 0.2f, sy + sH * 0.25f)
                lineTo(sx - sW * 0.56f, sy - sH * 0.18f)
                lineTo(sx - sW * 0.35f, sy - sH * 0.28f)
                lineTo(sx - sW * 0.14f, sy - sH * 0.62f)
                lineTo(sx + sW * 0.14f, sy - sH * 0.62f)
                lineTo(sx + sW * 0.35f, sy - sH * 0.28f)
                lineTo(sx + sW * 0.56f, sy - sH * 0.18f)
                lineTo(sx + sW * 0.2f, sy + sH * 0.25f)
                close()
            }
            drawPath(path, Color(0xFF0A0A09).copy(alpha = shadowFade))

            // Dissolving dark dust particles drifting upward
            if (phase >= 1) {
                for (i in 0 until 32) {
                    val ang = i * 0.72f + t
                    val dist = ((progress - 0.32f) * 2.1f).coerceIn(0f, 1f) * h * (0.12f + (i % 5) * 0.05f)
                    val px = cx + cos(ang) * dist
                    val py = h * 0.45f - dist * 0.85f + sin(i * 1.9f) * 22f
                    drawCircle(
                        color = Color(0xFF141310).copy(alpha = shadowFade * 0.8f),
                        radius = 3f + (i % 4) * 2.5f,
                        center = Offset(px, py),
                    )
                }
            }
        }

        // Reflection inside the mirror: normal tired Elena looking back
        drawHumanSilhouette(cx, mirrorTop + mirrorH * 0.88f, mirrorH * 0.62f, Color(0xFF6B5652), Color(0xFFD2C7AF), 0.78f)
        // Smaller silhouette of Mateo standing beside her
        drawHumanSilhouette(cx + mirrorW * 0.20f, mirrorTop + mirrorH * 0.88f, mirrorH * 0.34f, Color(0xFF6B859C), Color(0xFF475766), 0.72f)
    }
}

/**
 * Epilogue scene: Warm calm house -> 3 knocks at door -> Elena walks to open front door ->
 * Blinding bright peaceful street & city silhouette -> pitch-black silhouette of Martín ("Ya llegué").
 */
@Composable
fun EpilogueDoorCanvas(
    progress: Float,
    phase: Int,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Interior dimmed warm walls
        drawRect(Brush.verticalGradient(listOf(Color(0xFF1B1611), Color(0xFF31261A))))
        // Floorboards
        drawRect(Color(0xFF221A12), Offset(0f, h * 0.74f), Size(w, h * 0.26f))

        val doorW = w * 0.30f
        val doorH = h * 0.72f
        val doorLeft = w * 0.5f - doorW / 2f
        val doorTop = h * 0.08f

        if (phase < 2) {
            // Phase 0..1: Closed wooden front door with warm knock subtle tremor
            val knockJitter = if (progress in 0.21f..0.38f) sin(progress * 260f) * 4f else 0f
            drawRect(Color(0xFF120E0A), Offset(doorLeft - 10f, doorTop - 10f), Size(doorW + 20f, doorH + 12f))
            drawRect(Color(0xFF3C2B1D), Offset(doorLeft + knockJitter, doorTop), Size(doorW, doorH))
            drawRect(Color(0xFF2A1D13), Offset(doorLeft + doorW * 0.14f + knockJitter, doorTop + doorH * 0.08f), Size(doorW * 0.72f, doorH * 0.36f))
            drawRect(Color(0xFF2A1D13), Offset(doorLeft + doorW * 0.14f + knockJitter, doorTop + doorH * 0.52f), Size(doorW * 0.72f, doorH * 0.38f))
            drawCircle(Color(0xFFC89B49), radius = 9f, center = Offset(doorLeft + doorW * 0.84f + knockJitter, doorTop + doorH * 0.52f))

            if (phase == 0) {
                // Elena holding Mateo tenderly in foreground
                drawHumanSilhouette(w * 0.34f, h * 0.96f, h * 0.58f, Color(0xFF8C6964), Color(0xFFD2C7AF), 0.95f)
                drawHumanSilhouette(w * 0.39f, h * 0.72f, h * 0.28f, Color(0xFF6B859C), Color(0xFF4C5E70), 0.95f)
            } else {
                // Camera shifts behind Elena walking slowly toward the door
                val walkT = ((progress - 0.39f) / 0.25f).coerceIn(0f, 1f)
                val ey = lerpFloat(h * 0.96f, h * 0.82f, walkT)
                val eh = lerpFloat(h * 0.62f, h * 0.48f, walkT)
                drawHumanSilhouette(w * 0.50f, ey, eh, Color(0xFF6B4F4B), Color(0xFFB5A992), 0.92f)
            }
        } else {
            // Phase 2..3: Door swings WIDE OPEN to bright serene city daylight!
            val openT = ((progress - 0.65f) / 0.16f).coerceIn(0f, 1f)
            val brightW = doorW * openT.coerceAtLeast(0.12f)
            // Peaceful sky & sunlit street spilling into the dark room
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFFDF3DA), Color(0xFFF2D69B), Color(0xFFDFC191)),
                    doorTop,
                    doorTop + doorH,
                ),
                topLeft = Offset(doorLeft, doorTop),
                size = Size(brightW, doorH),
            )
            // Distant calm city skyline silhouette in bright daylight
            val cityBase = doorTop + doorH * 0.72f
            val cityColor = Color(0xFFD7BC94)
            drawRect(cityColor, Offset(doorLeft, cityBase - 60f), Size(brightW * 0.22f, 60f))
            drawRect(cityColor, Offset(doorLeft + brightW * 0.22f, cityBase - 95f), Size(brightW * 0.18f, 95f))
            drawRect(cityColor, Offset(doorLeft + brightW * 0.42f, cityBase - 72f), Size(brightW * 0.25f, 72f))
            drawRect(cityColor, Offset(doorLeft + brightW * 0.68f, cityBase - 110f), Size(brightW * 0.32f, 110f))

            // Light rays spilling dramatically onto interior floorboards
            val rayPath = Path().apply {
                moveTo(doorLeft, doorTop + doorH)
                lineTo(doorLeft + brightW, doorTop + doorH)
                lineTo(w * 0.5f + doorW * 1.15f, h)
                lineTo(w * 0.5f - doorW * 1.15f, h)
                close()
            }
            drawPath(rayPath, Color(0xFFFFEAB5).copy(alpha = 0.28f * openT))

            // Martín's COMPLETELY PITCH-BLACK silhouette standing in the blinding doorway!
            if (openT > 0.22f) {
                val mx = doorLeft + brightW * 0.52f
                val mBase = doorTop + doorH * 0.98f
                val mH = doorH * 0.78f
                val black = Color(0xFF050505)
                // Head
                drawCircle(black, radius = mH * 0.088f, center = Offset(mx, mBase - mH * 0.89f))
                // Broad shoulders & tall coat silhouette
                val body = Path().apply {
                    moveTo(mx - mH * 0.20f, mBase - mH * 0.77f)
                    lineTo(mx + mH * 0.20f, mBase - mH * 0.77f)
                    lineTo(mx + mH * 0.24f, mBase - mH * 0.38f)
                    lineTo(mx + mH * 0.15f, mBase - mH * 0.38f)
                    lineTo(mx + mH * 0.16f, mBase)
                    lineTo(mx + mH * 0.03f, mBase)
                    lineTo(mx + mH * 0.02f, mBase - mH * 0.34f)
                    lineTo(mx - mH * 0.02f, mBase - mH * 0.34f)
                    lineTo(mx - mH * 0.03f, mBase)
                    lineTo(mx - mH * 0.16f, mBase)
                    lineTo(mx - mH * 0.15f, mBase - mH * 0.38f)
                    lineTo(mx - mH * 0.24f, mBase - mH * 0.38f)
                    close()
                }
                drawPath(body, black)
            }

            // Wooden door slab swung open to the left
            drawRect(Color(0xFF281C12), Offset(doorLeft - doorW * 0.24f, doorTop), Size(doorW * 0.24f, doorH))
        }
    }
}

/**
 * Chapter 2 Cliffhanger: Perspective of Leo (the baby) peering through wooden crib bars
 * while furniture shakes/scrapes outside and Elena cries "Hijo, escóndete", fading to black.
 */
@Composable
fun CliffhangerLeoCanvas(
    progress: Float,
    phase: Int,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Room dimly lit, shaking subtly during furniture scrapes
        val shake = if (phase == 0 && progress in 0.12f..0.46f) sin(progress * 280f) * 8f else 0f
        drawRect(Brush.verticalGradient(listOf(Color(0xFF14110E), Color(0xFF261F17))))

        // Flickering hallway doorway crack with sweeping dark father silhouette
        val flicker = 0.55f + 0.45f * sin(progress * 45f)
        drawRect(
            color = Color(0xFFD99F3F).copy(alpha = 0.38f * flicker),
            topLeft = Offset(w * 0.44f + shake, h * 0.16f),
            size = Size(w * 0.14f, h * 0.62f),
        )

        // Heavy dark shadow sweeping rapidly past the bedroom door
        val shadowX = w * (0.28f + ((progress * 1.4f) % 1f) * 0.42f)
        drawRect(
            color = Color(0xFF060505).copy(alpha = 0.85f),
            topLeft = Offset(shadowX + shake, h * 0.18f),
            size = Size(w * 0.16f, h * 0.60f),
        )

        // Wooden crib bars in extreme foreground (Baby Leo POV!)
        val barCount = 7
        val barSpacing = w / (barCount + 1)
        val barColor = Color(0xFF1E140B)
        for (i in 1..barCount) {
            val bx = i * barSpacing + shake * 0.25f
            drawRect(barColor, Offset(bx - 16f, 0f), Size(32f, h))
            drawRect(Color(0xFF3E2B1A).copy(alpha = 0.4f), Offset(bx - 16f, 0f), Size(6f, h))
        }
        // Bottom crib rail
        drawRect(Color(0xFF150E08), Offset(0f, h * 0.84f), Size(w, h * 0.16f))

        // Fade smoothly to total black in phase 2 ("Capítulo 1 · Fin / Continuará…")
        val fadeBlack = if (phase >= 2) ((progress - 0.68f) / 0.16f).coerceIn(0f, 1f) else 0f
        if (fadeBlack > 0f) {
            drawRect(Color.Black.copy(alpha = fadeBlack))
        }
    }
}

private fun DrawScope.drawHumanSilhouette(
    cx: Float,
    footY: Float,
    height: Float,
    bodyColor: Color,
    accentColor: Color,
    alpha: Float,
) {
    val headR = height * 0.10f
    val headY = footY - height * 0.88f
    drawCircle(bodyColor.copy(alpha = alpha), radius = headR, center = Offset(cx, headY))
    val torso = Path().apply {
        moveTo(cx - height * 0.16f, headY + headR * 1.1f)
        lineTo(cx + height * 0.16f, headY + headR * 1.1f)
        lineTo(cx + height * 0.24f, footY)
        lineTo(cx - height * 0.24f, footY)
        close()
    }
    drawPath(torso, bodyColor.copy(alpha = alpha))
    drawRect(
        color = accentColor.copy(alpha = alpha * 0.85f),
        topLeft = Offset(cx - height * 0.11f, headY + headR * 1.4f),
        size = Size(height * 0.22f, height * 0.42f),
    )
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t
