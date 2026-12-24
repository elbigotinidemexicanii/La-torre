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
import com.example.game.ElenaAiState
import com.example.game.FloorProp
import com.example.game.PropKind
import com.example.game.WorldRenderSnapshot
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Hardware-accelerated 3D raycast interior renderer for La Torre.
 * Projects textured walls, peeling plaster, wainscoting, basement concrete,
 * warm flickering hanging bulbs, dust motes, interactive furniture/items,
 * Elena in her rose dress & apron, and her towering monstrous clawed shadow.
 */
@Composable
fun FirstPersonWorldCanvas(
    world: WorldRenderSnapshot,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val t = world.timeSec
        val floorDef = world.floor
        val isConcrete = floorDef.isConcrete

        // Vertical eye offset: lower when crouching or hiding!
        val baseHorizon = h * when {
            world.isHiding -> 0.62f
            world.isCrouching -> 0.56f
            else -> 0.49f
        }
        val bobY = sin(world.walkBob) * (if (world.isCrouching) 4f else 9f)
        val shakeX = if (world.screenShake > 0f) sin(t * 47f) * world.screenShake * 14f else 0f
        val shakeY = if (world.screenShake > 0f) cos(t * 53f) * world.screenShake * 10f else 0f
        val horizon = baseHorizon + bobY + shakeY

        // 1. Ceiling & Floor vertical gradients
        val ceilTop = if (isConcrete) Color(0xFF0A0C0C) else Color(0xFF0F0D0A)
        val ceilBot = if (isConcrete) Color(0xFF1E2221) else Color(0xFF282218)
        drawRect(
            brush = Brush.verticalGradient(listOf(ceilTop, ceilBot), 0f, horizon),
            topLeft = Offset.Zero,
            size = Size(w, horizon.coerceAtLeast(1f)),
        )

        val floorTop = if (isConcrete) Color(0xFF181A1A) else Color(0xFF1A140E)
        val floorBot = if (isConcrete) Color(0xFF2D3130) else Color(0xFF3A2C1D)
        drawRect(
            brush = Brush.verticalGradient(listOf(floorTop, floorBot), horizon, h),
            topLeft = Offset(0f, horizon),
            size = Size(w, (h - horizon).coerceAtLeast(1f)),
        )

        // Subtle perspective wood floorboards / concrete joints
        drawPerspectiveFloorLines(w, h, horizon, world.playerYaw, isConcrete)

        // Compute dynamic global flicker from nearest enabled lamp
        val flickerMul = computeLampFlicker(world)

        // 2. Raycast walls with depth buffer
        val numCols = 112
        val colWidth = w / numCols
        val fov = 1.12f // ~64 degrees crisp horror framing
        val depthBuffer = FloatArray(numCols) { 99f }

        val dirX = cos(world.playerYaw)
        val dirY = sin(world.playerYaw)
        val planeX = -dirY * (fov * 0.56f)
        val planeY = dirX * (fov * 0.56f)

        for (i in 0 until numCols) {
            val cameraX = 2f * i / numCols - 1f
            val rayDirX = dirX + planeX * cameraX
            val rayDirY = dirY + planeY * cameraX

            var mapX = world.playerX.toInt()
            var mapY = world.playerY.toInt()

            val deltaDistX = if (rayDirX == 0f) 1e30f else abs(1f / rayDirX)
            val deltaDistY = if (rayDirY == 0f) 1e30f else abs(1f / rayDirY)

            val stepX: Int
            var sideDistX: Float
            if (rayDirX < 0f) {
                stepX = -1
                sideDistX = (world.playerX - mapX) * deltaDistX
            } else {
                stepX = 1
                sideDistX = (mapX + 1f - world.playerX) * deltaDistX
            }

            val stepY: Int
            var sideDistY: Float
            if (rayDirY < 0f) {
                stepY = -1
                sideDistY = (world.playerY - mapY) * deltaDistY
            } else {
                stepY = 1
                sideDistY = (mapY + 1f - world.playerY) * deltaDistY
            }

            var hit = false
            var side = 0
            var hitChar = '#'
            var iter = 0
            while (!hit && iter < 28) {
                iter++
                if (sideDistX < sideDistY) {
                    sideDistX += deltaDistX
                    mapX += stepX
                    side = 0
                } else {
                    sideDistY += deltaDistY
                    mapY += stepY
                    side = 1
                }
                val ch = floorDef.tileAt(mapX, mapY)
                if (ch == '#' || (ch == 'D' && !world.basementUnlocked)) {
                    hit = true
                    hitChar = ch
                }
            }

            val perpWallDist = (if (side == 0) sideDistX - deltaDistX else sideDistY - deltaDistY)
                .coerceAtLeast(0.15f)
            depthBuffer[i] = perpWallDist

            val wallX = if (side == 0) {
                world.playerY + perpWallDist * rayDirY
            } else {
                world.playerX + perpWallDist * rayDirX
            }
            val u = wallX - kotlin.math.floor(wallX)

            val lineHeight = (h / perpWallDist) * 1.15f
            val wallTop = (horizon - lineHeight * 0.56f)
            val wallBottom = (horizon + lineHeight * 0.44f)

            // Distance + side + lamp lighting
            val fog = (1f - perpWallDist / (if (isConcrete) 9.8f else 11.8f)).coerceIn(0.08f, 1f)
            val sideShade = if (side == 1) 0.72f else 1f
            val hitWorldX = world.playerX + rayDirX * perpWallDist
            val hitWorldY = world.playerY + rayDirY * perpWallDist
            val lampLight = sampleLampLight(hitWorldX, hitWorldY, world)
            val brightness = (fog * sideShade * (0.38f + lampLight * 0.92f) * flickerMul)
                .coerceIn(0.06f, 1.25f)

            val baseWall = when {
                hitChar == 'D' -> Color(0xFF423121) // Heavy wooden locked basement door
                isConcrete -> Color(0xFF393E3C)
                else -> Color(floorDef.wallBaseTint)
            }
            val litWall = lerp(Color(0xFF0A0907), baseWall, brightness.coerceAtMost(1f))
                .let {
                    if (lampLight > 0.25f && !isConcrete) {
                        lerp(it, Color(0xFFD9A351), (lampLight * 0.22f * fog).coerceAtMost(0.28f))
                    } else it
                }

            val xPos = i * colWidth + shakeX
            val drawW = colWidth + 1.4f
            drawRect(
                color = litWall,
                topLeft = Offset(xPos, wallTop),
                size = Size(drawW, (wallBottom - wallTop).coerceAtLeast(1f)),
            )

            // Architectural trim: wooden wainscoting / baseboard / cracks / wallpaper stripes
            if (hitChar == 'D') {
                // Locked basement door vertical planks + iron horizontal latch bar
                val plankDark = (u * 5f).toInt() % 2 == 0
                if (plankDark) {
                    drawRect(
                        color = Color.Black.copy(alpha = 0.20f),
                        topLeft = Offset(xPos, wallTop),
                        size = Size(drawW, wallBottom - wallTop),
                    )
                }
                val barY = wallTop + (wallBottom - wallTop) * 0.48f
                drawRect(
                    color = Color(0xFF231F1A),
                    topLeft = Offset(xPos, barY),
                    size = Size(drawW, lineHeight * 0.06f),
                )
            } else if (!isConcrete) {
                // Subtle aged wallpaper vertical stripe
                if ((u * 8f).toInt() % 2 == 0) {
                    drawRect(
                        color = Color(0xFF1D1A13).copy(alpha = 0.18f * fog),
                        topLeft = Offset(xPos, wallTop),
                        size = Size(drawW, (wallBottom - wallTop) * 0.62f),
                    )
                }
                // Lower wooden wainscoting panel
                val wainscotTop = wallTop + (wallBottom - wallTop) * 0.62f
                drawRect(
                    color = lerp(Color(0xFF0A0806), Color(0xFF2D2218), brightness * 0.85f),
                    topLeft = Offset(xPos, wainscotTop),
                    size = Size(drawW, wallBottom - wainscotTop),
                )
                // Chair rail trim
                drawRect(
                    color = lerp(Color(0xFF0A0806), Color(0xFF4D3B26), brightness * 0.9f),
                    topLeft = Offset(xPos, wainscotTop - 2f),
                    size = Size(drawW, (lineHeight * 0.03f).coerceAtLeast(2f)),
                )
            } else {
                // Basement concrete block seams & moisture streaks
                if (u < 0.06f || abs(u - 0.5f) < 0.025f) {
                    drawRect(
                        color = Color.Black.copy(alpha = 0.28f * fog),
                        topLeft = Offset(xPos, wallTop),
                        size = Size(drawW, wallBottom - wallTop),
                    )
                }
                // Upper rusted pipe hint
                val pipeY = wallTop + (wallBottom - wallTop) * 0.14f
                drawRect(
                    color = Color(0xFF1E1A16).copy(alpha = 0.65f * fog),
                    topLeft = Offset(xPos, pipeY),
                    size = Size(drawW, (lineHeight * 0.045f).coerceAtLeast(2f)),
                )
            }

            // Wall seam shadow near tile edges for crisp depth perception
            if (u < 0.045f || u > 0.955f) {
                drawRect(
                    color = Color.Black.copy(alpha = 0.34f),
                    topLeft = Offset(xPos, wallTop),
                    size = Size(drawW, wallBottom - wallTop),
                )
            }
        }

        // 3. Collect and depth-sort all visible sprites (props + hanging bulbs + Elena!)
        data class RenderEntity(val depth: Float, val draw: DrawScope.() -> Unit)
        val entities = mutableListOf<RenderEntity>()

        // Inverse camera matrix for sprite projection
        val invDet = 1f / (planeX * dirY - dirX * planeY)

        // Hanging tungsten ceiling bulbs
        for (lamp in floorDef.lamps) {
            if (world.lampDimmed && floorDef.index == 1 && lamp.x in 5f..10f) continue
            val sx = lamp.x - world.playerX
            val sy = lamp.y - world.playerY
            val tX = invDet * (dirY * sx - dirX * sy)
            val tY = invDet * (-planeY * sx + planeX * sy)
            if (tY > 0.35f && tY < 13f) {
                val screenX = (w / 2f) * (1f + tX / tY) + shakeX
                val bulbSize = (h / tY) * 0.24f
                val bulbY = horizon - (h / tY) * 0.42f
                entities.add(RenderEntity(tY + 0.08f) {
                    val lampFlick = (0.78f + 0.22f * sin(t * 9f + lamp.flickerSeed * 7f) *
                        sin(t * 17f + lamp.flickerSeed)).coerceIn(0.45f, 1.1f)
                    val sway = sin(t * 0.9f + lamp.flickerSeed) * (bulbSize * 0.08f)
                    // Wire
                    drawLine(
                        color = Color(0xFF14110E),
                        start = Offset(screenX, (bulbY - bulbSize * 1.6f).coerceAtLeast(0f)),
                        end = Offset(screenX + sway, bulbY),
                        strokeWidth = 2f,
                    )
                    // Warm amber halo
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFE6A8).copy(alpha = 0.72f * lampFlick),
                                Color(0xFFD99F3F).copy(alpha = 0.28f * lampFlick),
                                Color.Transparent,
                            ),
                            center = Offset(screenX + sway, bulbY),
                            radius = bulbSize * 2.8f,
                        ),
                        radius = bulbSize * 2.8f,
                        center = Offset(screenX + sway, bulbY),
                    )
                    // Glass bulb filament
                    drawCircle(
                        color = Color(0xFFFFF2C8).copy(alpha = 0.92f * lampFlick),
                        radius = (bulbSize * 0.17f).coerceIn(2.5f, 12f),
                        center = Offset(screenX + sway, bulbY),
                    )
                })
            }
        }

        // World Props (hide spots, items, stairs, door, mirror)
        for (prop in floorDef.props) {
            if (prop.collected && prop.kind != PropKind.BASEMENT_DOOR) continue
            if (prop.kind == PropKind.BASEMENT_DOOR && world.basementUnlocked) continue
            val sx = prop.x - world.playerX
            val sy = prop.y - world.playerY
            val tX = invDet * (dirY * sx - dirX * sy)
            val tY = invDet * (-planeY * sx + planeX * sy)
            if (tY > 0.28f && tY < 12f) {
                val screenX = (w / 2f) * (1f + tX / tY) + shakeX
                val colIdx = ((screenX / w) * numCols).toInt().coerceIn(0, numCols - 1)
                if (tY < depthBuffer[colIdx] + 0.35f) {
                    val scaleH = (h / tY) * 1.05f
                    val fog = (1f - tY / 12f).coerceIn(0.15f, 1f)
                    entities.add(RenderEntity(tY) {
                        drawWorldProp(prop, screenX, horizon, scaleH, fog, t)
                    })
                }
            }
        }

        // Elena + Her Towering Monstrous Shadow!
        run {
            val sx = world.elenaX - world.playerX
            val sy = world.elenaY - world.playerY
            val tX = invDet * (dirY * sx - dirX * sy)
            val tY = invDet * (-planeY * sx + planeX * sy)
            if (tY > 0.22f && tY < 13f) {
                val screenX = (w / 2f) * (1f + tX / tY) + shakeX
                val colIdx = ((screenX / w) * numCols).toInt().coerceIn(0, numCols - 1)
                if (tY < depthBuffer[colIdx] + 0.4f) {
                    val elenaH = (h / tY) * 1.08f
                    val fog = (1f - tY / 13f).coerceIn(0.18f, 1f)
                    entities.add(RenderEntity(tY - 0.04f) {
                        drawElenaAndShadow(
                            centerX = screenX,
                            horizonY = horizon,
                            elenaHeight = elenaH,
                            fog = fog,
                            shadowScale = world.elenaShadowScale,
                            walkPhase = world.elenaWalkPhase,
                            state = world.elenaState,
                            calm = world.elenaCalm,
                            timeSec = t,
                        )
                    })
                }
            }
        }

        // Painter's algorithm: farthest first
        entities.sortByDescending { it.depth }
        for (e in entities) {
            e.draw(this)
        }

        // 4. Floating ambient dust motes
        drawDustMotes(w, h, t)

        // 5. Hiding Spot Foreground Framing (under bed, closet louvers, stair posts, table, washer!)
        if (world.isHiding) {
            drawHidingOverlay(w, h, world.hidingKind)
        }

        // 6. Warm/cool atmospheric depth overlay during alert
        if (world.elenaState == ElenaAiState.ALERTA) {
            val pulse = 0.5f + 0.5f * sin(t * 10f)
            drawRect(
                color = Color(0xFF5A1616).copy(alpha = 0.08f + pulse * 0.10f),
                topLeft = Offset.Zero,
                size = Size(w, h),
            )
        }
    }
}

private fun computeLampFlicker(world: WorldRenderSnapshot): Float {
    val t = world.timeSec
    return if (world.floorIndex == 2) {
        // Basement single bare bulb flickers ominously
        val base = 0.85f + 0.15f * sin(t * 13f) * sin(t * 5.3f)
        val dip = if (sin(t * 2.1f) > 0.91f) 0.48f else 1f
        (base * dip).coerceIn(0.4f, 1.05f)
    } else {
        (0.92f + 0.08f * sin(t * 6.5f) * cos(t * 2.9f)).coerceIn(0.82f, 1.04f)
    }
}

private fun sampleLampLight(x: Float, y: Float, world: WorldRenderSnapshot): Float {
    var total = 0f
    for (lamp in world.floor.lamps) {
        if (world.lampDimmed && world.floorIndex == 1 && lamp.x in 5f..10f) continue
        val d = hypot(x - lamp.x, y - lamp.y)
        val contrib = (1f - d / 5.4f).coerceIn(0f, 1f)
        total += contrib * contrib * lamp.baseIntensity
    }
    return total.coerceIn(0f, 1.25f)
}

private fun DrawScope.drawPerspectiveFloorLines(
    w: Float,
    h: Float,
    horizon: Float,
    yaw: Float,
    isConcrete: Boolean,
) {
    val lineColor = if (isConcrete) Color.Black.copy(alpha = 0.16f) else Color(0xFF0E0905).copy(alpha = 0.28f)
    val count = if (isConcrete) 6 else 11
    val offsetShift = (yaw * 1.4f) % 1f
    for (i in -count..count) {
        val u = (i + offsetShift) / count.toFloat()
        val topX = w * 0.5f + u * w * 0.12f
        val botX = w * 0.5f + u * w * 1.05f
        drawLine(lineColor, Offset(topX, horizon), Offset(botX, h), strokeWidth = 1.6f)
    }
    // Horizontal plank / slab seams
    for (j in 1..4) {
        val p = (j / 5f).let { it * it }
        val y = horizon + (h - horizon) * p
        drawLine(lineColor.copy(alpha = lineColor.alpha * 0.7f), Offset(0f, y), Offset(w, y), strokeWidth = 1.2f)
    }
}

private fun DrawScope.drawWorldProp(
    prop: FloorProp,
    cx: Float,
    horizon: Float,
    scaleH: Float,
    fog: Float,
    t: Float,
) {
    val floorY = horizon + scaleH * 0.44f
    val alpha = (0.35f + fog * 0.65f).coerceIn(0.2f, 1f)

    when (prop.kind) {
        PropKind.BED_HIDE -> {
            val bw = scaleH * 0.76f
            val bh = scaleH * 0.34f
            // Dark space underneath bed
            drawRect(Color(0xFF080706).copy(alpha = alpha), Offset(cx - bw / 2, floorY - bh * 0.55f), Size(bw, bh * 0.55f))
            // Wooden frame & blanket
            drawRect(Color(0xFF3E2A1A).copy(alpha = alpha), Offset(cx - bw / 2, floorY - bh), Size(bw, bh * 0.48f))
            drawRect(Color(0xFF4A5866).copy(alpha = alpha), Offset(cx - bw * 0.46f, floorY - bh * 1.04f), Size(bw * 0.92f, bh * 0.36f))
            // Headboard posts
            drawRect(Color(0xFF2B1C11).copy(alpha = alpha), Offset(cx - bw / 2, floorY - bh * 1.48f), Size(bw * 0.09f, bh * 1.48f))
            drawRect(Color(0xFF2B1C11).copy(alpha = alpha), Offset(cx + bw * 0.41f, floorY - bh * 1.48f), Size(bw * 0.09f, bh * 1.48f))
        }

        PropKind.CLOSET_HIDE, PropKind.CABINET_HIDE -> {
            val cw = scaleH * 0.54f
            val ch = scaleH * 0.88f
            val top = floorY - ch
            drawRect(Color(0xFF2E2216).copy(alpha = alpha), Offset(cx - cw / 2, top), Size(cw, ch))
            drawRect(Color(0xFF1A130C).copy(alpha = alpha), Offset(cx - cw * 0.42f, top + ch * 0.06f), Size(cw * 0.38f, ch * 0.88f))
            drawRect(Color(0xFF1A130C).copy(alpha = alpha), Offset(cx + cw * 0.04f, top + ch * 0.06f), Size(cw * 0.38f, ch * 0.88f))
            // Subtle warm brass door knobs
            drawCircle(Color(0xFFC89B49).copy(alpha = alpha), radius = (cw * 0.035f).coerceAtLeast(2f), center = Offset(cx - cw * 0.08f, top + ch * 0.52f))
            drawCircle(Color(0xFFC89B49).copy(alpha = alpha), radius = (cw * 0.035f).coerceAtLeast(2f), center = Offset(cx + cw * 0.08f, top + ch * 0.52f))
        }

        PropKind.STAIRS_HIDE -> {
            // Wooden staircase frame matching the reference image!
            val sw = scaleH * 0.78f
            val sh = scaleH * 0.78f
            val top = floorY - sh
            val wood = Color(0xFF422E1C).copy(alpha = alpha)
            val darkWood = Color(0xFF1F160E).copy(alpha = alpha)
            drawRect(Color(0xFF0A0806).copy(alpha = alpha * 0.9f), Offset(cx - sw / 2, floorY - sh * 0.58f), Size(sw, sh * 0.58f))
            // Diagonal stair stringer
            val path = Path().apply {
                moveTo(cx - sw / 2, floorY - sh * 0.48f)
                lineTo(cx + sw / 2, top)
                lineTo(cx + sw / 2, top + sh * 0.16f)
                lineTo(cx - sw / 2, floorY - sh * 0.34f)
                close()
            }
            drawPath(path, wood)
            // Support posts
            drawRect(darkWood, Offset(cx - sw * 0.46f, floorY - sh * 0.48f), Size(sw * 0.08f, sh * 0.48f))
            drawRect(darkWood, Offset(cx + sw * 0.38f, top + sh * 0.12f), Size(sw * 0.08f, sh * 0.88f))
        }

        PropKind.TABLE_HIDE -> {
            val tw = scaleH * 0.82f
            val th = scaleH * 0.38f
            drawRect(Color(0xFF0C0907).copy(alpha = alpha * 0.82f), Offset(cx - tw * 0.42f, floorY - th), Size(tw * 0.84f, th))
            drawRect(Color(0xFF4E3722).copy(alpha = alpha), Offset(cx - tw / 2, floorY - th * 1.12f), Size(tw, th * 0.18f))
            drawRect(Color(0xFF2D1F13).copy(alpha = alpha), Offset(cx - tw * 0.46f, floorY - th), Size(tw * 0.07f, th))
            drawRect(Color(0xFF2D1F13).copy(alpha = alpha), Offset(cx + tw * 0.39f, floorY - th), Size(tw * 0.07f, th))
        }

        PropKind.WASHER_HIDE -> {
            val ww = scaleH * 0.56f
            val wh = scaleH * 0.58f
            val top = floorY - wh
            drawRect(Color(0xFF7D8280).copy(alpha = alpha * 0.9f), Offset(cx - ww / 2, top), Size(ww, wh))
            drawRect(Color(0xFF232626).copy(alpha = alpha), Offset(cx - ww / 2, top), Size(ww, wh * 0.16f))
            drawCircle(Color(0xFF141819).copy(alpha = alpha), radius = ww * 0.28f, center = Offset(cx, top + wh * 0.58f))
            drawCircle(Color(0xFF4B5254).copy(alpha = alpha), radius = ww * 0.28f, center = Offset(cx, top + wh * 0.58f), style = Stroke(width = (ww * 0.05f).coerceAtLeast(2f)))
        }

        PropKind.ITEM_KEY -> {
            val bob = sin(t * 3.2f) * (scaleH * 0.025f)
            val gy = floorY - scaleH * 0.24f + bob
            val glowR = (scaleH * 0.26f).coerceAtLeast(14f)
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFFFE082).copy(alpha = 0.7f * alpha), Color.Transparent), Offset(cx, gy), glowR),
                radius = glowR,
                center = Offset(cx, gy),
            )
            // Brass key silhouette
            drawCircle(Color(0xFFF2C265).copy(alpha = alpha), radius = (scaleH * 0.055f).coerceAtLeast(4f), center = Offset(cx - scaleH * 0.06f, gy), style = Stroke(width = (scaleH * 0.022f).coerceAtLeast(2f)))
            drawLine(Color(0xFFF2C265).copy(alpha = alpha), Offset(cx - scaleH * 0.01f, gy), Offset(cx + scaleH * 0.10f, gy), strokeWidth = (scaleH * 0.024f).coerceAtLeast(2.5f))
            drawLine(Color(0xFFF2C265).copy(alpha = alpha), Offset(cx + scaleH * 0.07f, gy), Offset(cx + scaleH * 0.07f, gy + scaleH * 0.045f), strokeWidth = (scaleH * 0.02f).coerceAtLeast(2f))
        }

        PropKind.ITEM_SLIPPERS -> {
            val gy = floorY - scaleH * 0.08f
            val r = (scaleH * 0.16f).coerceAtLeast(10f)
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFF9AC0E0).copy(alpha = 0.45f * alpha), Color.Transparent), Offset(cx, gy), r),
                radius = r,
                center = Offset(cx, gy),
            )
            drawOval(Color(0xFF5D768E).copy(alpha = alpha), Offset(cx - scaleH * 0.12f, gy - scaleH * 0.04f), Size(scaleH * 0.11f, scaleH * 0.07f))
            drawOval(Color(0xFF5D768E).copy(alpha = alpha), Offset(cx + scaleH * 0.02f, gy - scaleH * 0.03f), Size(scaleH * 0.11f, scaleH * 0.07f))
        }

        PropKind.ITEM_COAT -> {
            val gy = floorY - scaleH * 0.34f
            val r = (scaleH * 0.22f).coerceAtLeast(12f)
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFD9B87A).copy(alpha = 0.35f * alpha), Color.Transparent), Offset(cx, gy), r),
                radius = r,
                center = Offset(cx, gy),
            )
            val path = Path().apply {
                moveTo(cx - scaleH * 0.10f, gy - scaleH * 0.14f)
                lineTo(cx + scaleH * 0.10f, gy - scaleH * 0.14f)
                lineTo(cx + scaleH * 0.15f, gy + scaleH * 0.18f)
                lineTo(cx - scaleH * 0.15f, gy + scaleH * 0.18f)
                close()
            }
            drawPath(path, Color(0xFF28303B).copy(alpha = alpha))
        }

        PropKind.LIGHT_SWITCH -> {
            val sw = (scaleH * 0.08f).coerceAtLeast(6f)
            val sh = (scaleH * 0.12f).coerceAtLeast(9f)
            val sy = horizon - scaleH * 0.04f
            drawRect(Color(0xFFD9CCA8).copy(alpha = alpha), Offset(cx - sw / 2, sy - sh / 2), Size(sw, sh))
            drawRect(Color(0xFF423A2A).copy(alpha = alpha), Offset(cx - sw * 0.22f, sy - sh * 0.22f), Size(sw * 0.44f, sh * 0.44f))
        }

        PropKind.STAIRS_DOWN -> {
            val sw = scaleH * 0.62f
            val sh = scaleH * 0.42f
            val top = floorY - sh
            // Glowing warm exit sign frame leading down to next floor
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFF2C265).copy(alpha = 0.36f * alpha), Color.Transparent),
                    center = Offset(cx, top + sh * 0.35f),
                    radius = scaleH * 0.48f,
                ),
                radius = scaleH * 0.48f,
                center = Offset(cx, top + sh * 0.35f),
            )
            for (step in 0..4) {
                val frac = step / 5f
                val stepW = sw * (1f - frac * 0.38f)
                val stepY = floorY - step * (sh * 0.18f)
                drawRect(
                    color = lerp(Color(0xFF3E2D1E), Color(0xFF0A0806), frac).copy(alpha = alpha),
                    topLeft = Offset(cx - stepW / 2, stepY - sh * 0.15f),
                    size = Size(stepW, sh * 0.14f),
                )
            }
        }

        PropKind.BASEMENT_DOOR -> {
            val glow = (scaleH * 0.08f).coerceAtLeast(5f)
            val cy = horizon
            drawCircle(Color(0xFFF2C265).copy(alpha = 0.85f * alpha), radius = glow * 0.6f, center = Offset(cx, cy))
            drawRect(Color(0xFF1F1B17).copy(alpha = alpha), Offset(cx - glow, cy - glow * 0.2f), Size(glow * 2f, glow * 1.5f))
        }

        PropKind.MIRROR_GOAL -> {
            val mw = scaleH * 0.56f
            val mh = scaleH * 0.86f
            val top = floorY - mh
            val pulse = 0.8f + 0.2f * sin(t * 2.2f)
            // Eerie luminous aura around the basement mirror
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFDCEBFF).copy(alpha = 0.55f * pulse), Color(0xFF7D95B5).copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(cx, top + mh * 0.48f),
                    radius = mh * 0.95f,
                ),
                radius = mh * 0.95f,
                center = Offset(cx, top + mh * 0.48f),
            )
            // Ornate wooden frame
            drawRoundRect(Color(0xFF4A3826).copy(alpha = alpha), Offset(cx - mw / 2, top), Size(mw, mh), CornerRadius(mw * 0.42f, mw * 0.14f))
            // Reflective glass interior
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFE7F0FC).copy(alpha = 0.92f), Color(0xFF8CA0B5).copy(alpha = 0.8f), Color(0xFF36424E).copy(alpha = 0.92f)),
                    startY = top,
                    endY = top + mh,
                ),
                topLeft = Offset(cx - mw * 0.42f, top + mh * 0.06f),
                size = Size(mw * 0.84f, mh * 0.88f),
                cornerRadius = CornerRadius(mw * 0.36f, mw * 0.12f),
            )
        }
    }
}

/**
 * Renders Elena faithfully to the attached reference artwork:
 * messy tied dark hair, pale weary face, muted rose floral dress, cream apron,
 * house slippers — AND her massive monstrous clawed shadow projected behind & above her.
 */
private fun DrawScope.drawElenaAndShadow(
    centerX: Float,
    horizonY: Float,
    elenaHeight: Float,
    fog: Float,
    shadowScale: Float,
    walkPhase: Float,
    state: ElenaAiState,
    calm: Boolean,
    timeSec: Float,
) {
    val footY = horizonY + elenaHeight * 0.44f
    val headY = footY - elenaHeight * 0.90f
    val bodyW = elenaHeight * 0.28f
    val sway = sin(walkPhase) * (elenaHeight * 0.025f)

    // 1. MONSTROUS SHADOW rising behind and arching over Elena!
    if (!calm) {
        val sH = elenaHeight * 1.48f * shadowScale
        val sW = elenaHeight * 0.82f * shadowScale
        val sCx = centerX - sway * 2f - elenaHeight * 0.08f
        val sBase = footY - elenaHeight * 0.28f
        val sTop = (sBase - sH).coerceAtLeast(-elenaHeight * 0.6f)
        val clawWave = sin(timeSec * (if (state == ElenaAiState.ALERTA) 8.5f else 2.2f)) * (sW * 0.05f)
        val shadowAlpha = (when (state) {
            ElenaAiState.ALERTA -> 0.86f
            ElenaAiState.SOSPECHA -> 0.72f
            else -> 0.56f
        } * (0.4f + fog * 0.6f)).coerceIn(0.25f, 0.9f)
        val shadowColor = Color(0xFF060605).copy(alpha = shadowAlpha)

        val shadowPath = Path().apply {
            // Left lower flank -> waist -> hunched ribcage -> wide reaching clawed arms
            moveTo(sCx - sW * 0.18f, sBase)
            lineTo(sCx - sW * 0.24f, sBase - sH * 0.42f)
            // Left reaching monstrous arm
            lineTo(sCx - sW * 0.56f, sTop + sH * 0.48f + clawWave)
            lineTo(sCx - sW * 0.72f, sTop + sH * 0.56f + clawWave)
            // Left claws
            lineTo(sCx - sW * 0.62f, sTop + sH * 0.54f + clawWave)
            lineTo(sCx - sW * 0.70f, sTop + sH * 0.63f + clawWave)
            lineTo(sCx - sW * 0.58f, sTop + sH * 0.58f + clawWave)
            lineTo(sCx - sW * 0.62f, sTop + sH * 0.66f + clawWave)
            lineTo(sCx - sW * 0.48f, sTop + sH * 0.56f + clawWave)
            // Left shoulder to wild shadowy hair/head
            lineTo(sCx - sW * 0.24f, sTop + sH * 0.26f)
            lineTo(sCx - sW * 0.19f, sTop + sH * 0.10f)
            quadraticTo(sCx, sTop - sH * 0.06f, sCx + sW * 0.21f, sTop + sH * 0.12f)
            // Right shoulder & reaching clawed arm
            lineTo(sCx + sW * 0.29f, sTop + sH * 0.26f)
            lineTo(sCx + sW * 0.56f, sTop + sH * 0.40f - clawWave)
            lineTo(sCx + sW * 0.74f, sTop + sH * 0.46f - clawWave)
            // Right claws
            lineTo(sCx + sW * 0.64f, sTop + sH * 0.48f - clawWave)
            lineTo(sCx + sW * 0.72f, sTop + sH * 0.55f - clawWave)
            lineTo(sCx + sW * 0.60f, sTop + sH * 0.52f - clawWave)
            lineTo(sCx + sW * 0.65f, sTop + sH * 0.59f - clawWave)
            lineTo(sCx + sW * 0.48f, sTop + sH * 0.49f - clawWave)
            // Right flank down
            lineTo(sCx + sW * 0.23f, sBase - sH * 0.40f)
            lineTo(sCx + sW * 0.19f, sBase)
            close()
        }
        drawPath(shadowPath, shadowColor)
    }

    // 2. Ground cast shadow under slippers
    drawOval(
        color = Color.Black.copy(alpha = 0.52f * fog),
        topLeft = Offset(centerX - bodyW * 0.85f, footY - elenaHeight * 0.03f),
        size = Size(bodyW * 1.7f, elenaHeight * 0.08f),
    )

    val a = (0.36f + fog * 0.64f).coerceIn(0.24f, 1f)
    val skin = Color(0xFFCBB49D).copy(alpha = a)
    val hair = Color(0xFF231D18).copy(alpha = a)
    val dressRose = Color(0xFF8C6964).copy(alpha = a)
    val apronCream = Color(0xFFD2C7AF).copy(alpha = a)
    val slipper = Color(0xFF3A312A).copy(alpha = a)

    // Legs & house slippers with walk stride
    val stepL = sin(walkPhase) * elenaHeight * 0.035f
    drawRect(skin, Offset(centerX - bodyW * 0.26f, footY - elenaHeight * 0.24f + stepL), Size(bodyW * 0.18f, elenaHeight * 0.22f))
    drawRect(skin, Offset(centerX + bodyW * 0.08f, footY - elenaHeight * 0.24f - stepL), Size(bodyW * 0.18f, elenaHeight * 0.22f))
    drawOval(slipper, Offset(centerX - bodyW * 0.31f, footY - elenaHeight * 0.045f + stepL), Size(bodyW * 0.26f, elenaHeight * 0.055f))
    drawOval(slipper, Offset(centerX + bodyW * 0.05f, footY - elenaHeight * 0.045f - stepL), Size(bodyW * 0.26f, elenaHeight * 0.055f))

    // Vintage floral house dress
    val dressPath = Path().apply {
        moveTo(centerX - bodyW * 0.42f + sway, headY + elenaHeight * 0.20f)
        lineTo(centerX + bodyW * 0.42f + sway, headY + elenaHeight * 0.20f)
        lineTo(centerX + bodyW * 0.62f, footY - elenaHeight * 0.18f)
        lineTo(centerX - bodyW * 0.62f, footY - elenaHeight * 0.18f)
        close()
    }
    drawPath(dressPath, dressRose)

    // Cream apron over the dress
    val apronPath = Path().apply {
        moveTo(centerX - bodyW * 0.24f + sway, headY + elenaHeight * 0.22f)
        lineTo(centerX + bodyW * 0.24f + sway, headY + elenaHeight * 0.22f)
        lineTo(centerX + bodyW * 0.36f, footY - elenaHeight * 0.26f)
        lineTo(centerX - bodyW * 0.36f, footY - elenaHeight * 0.26f)
        close()
    }
    drawPath(apronPath, apronCream)
    // Apron waist tie line
    drawLine(
        color = Color(0xFFAA9D86).copy(alpha = a),
        start = Offset(centerX - bodyW * 0.36f + sway * 0.6f, headY + elenaHeight * 0.40f),
        end = Offset(centerX + bodyW * 0.36f + sway * 0.6f, headY + elenaHeight * 0.40f),
        strokeWidth = (elenaHeight * 0.015f).coerceAtLeast(1.5f),
    )

    // Arms at her sides
    drawLine(
        color = skin,
        start = Offset(centerX - bodyW * 0.44f + sway, headY + elenaHeight * 0.24f),
        end = Offset(centerX - bodyW * 0.56f + sway * 0.4f, headY + elenaHeight * 0.56f),
        strokeWidth = (bodyW * 0.16f).coerceAtLeast(3f),
        cap = StrokeCap.Round,
    )
    drawLine(
        color = skin,
        start = Offset(centerX + bodyW * 0.44f + sway, headY + elenaHeight * 0.24f),
        end = Offset(centerX + bodyW * 0.56f + sway * 0.4f, headY + elenaHeight * 0.56f),
        strokeWidth = (bodyW * 0.16f).coerceAtLeast(3f),
        cap = StrokeCap.Round,
    )

    // Head & loosely tied messy dark hair
    val headCx = centerX + sway
    val headR = (elenaHeight * 0.088f).coerceAtLeast(5f)
    drawCircle(hair, radius = headR * 1.18f, center = Offset(headCx, headY + headR * 0.32f))
    drawCircle(skin, radius = headR * 0.92f, center = Offset(headCx, headY + headR * 0.42f))
    // Soft hair parting across forehead
    drawOval(hair, Offset(headCx - headR * 1.05f, headY - headR * 0.55f), Size(headR * 2.1f, headR * 0.95f))

    // Eyes: weary human eyes (never cartoony glowing monsters!)
    val eyeR = (headR * 0.12f).coerceAtLeast(1.5f)
    val eyeY = headY + headR * 0.36f
    drawCircle(Color(0xFF1A1614).copy(alpha = a), radius = eyeR, center = Offset(headCx - headR * 0.32f, eyeY))
    drawCircle(Color(0xFF1A1614).copy(alpha = a), radius = eyeR, center = Offset(headCx + headR * 0.32f, eyeY))
}

private fun DrawScope.drawDustMotes(w: Float, h: Float, t: Float) {
    val moteColor = Color(0xFFF2D69B)
    for (i in 0 until 24) {
        val fx = ((i * 197.3f + t * (9f + (i % 5) * 3f)) % 1000f) / 1000f
        val fy = ((i * 311.7f + sin(t * 0.6f + i) * 35f) % 1000f) / 1000f
        val r = 1.2f + (i % 3) * 0.9f
        val a = 0.08f + 0.12f * (0.5f + 0.5f * sin(t * 1.4f + i * 2.1f))
        drawCircle(moteColor.copy(alpha = a), radius = r, center = Offset(fx * w, fy * h))
    }
}

private fun DrawScope.drawHidingOverlay(w: Float, h: Float, kind: PropKind?) {
    val dark = Color(0xFF060504)
    when (kind) {
        PropKind.CLOSET_HIDE, PropKind.CABINET_HIDE -> {
            // Slatted closet louver doors leaving narrow horizontal slits
            drawRect(dark, Offset(0f, 0f), Size(w * 0.24f, h))
            drawRect(dark, Offset(w * 0.76f, 0f), Size(w * 0.24f, h))
            val slats = 7
            val slatH = h / slats
            for (s in 0 until slats) {
                if (s != 2 && s != 4) {
                    drawRect(dark.copy(alpha = 0.94f), Offset(0f, s * slatH), Size(w, slatH * 0.84f))
                } else {
                    drawRect(dark.copy(alpha = 0.6f), Offset(0f, s * slatH), Size(w, slatH * 0.34f))
                }
            }
        }

        PropKind.STAIRS_HIDE -> {
            // Wooden staircase frame & vertical support post framing left/top just like reference!
            drawRect(Color(0xFF1A120A), Offset(0f, 0f), Size(w, h * 0.18f))
            drawRect(Color(0xFF1A120A), Offset(0f, 0f), Size(w * 0.11f, h))
            drawRect(Color(0xFF1A120A), Offset(w * 0.86f, 0f), Size(w * 0.14f, h))
            val beam = Path().apply {
                moveTo(0f, h * 0.18f)
                lineTo(w, h * 0.06f)
                lineTo(w, 0f)
                lineTo(0f, 0f)
                close()
            }
            drawPath(beam, Color(0xFF281C11))
        }

        else -> {
            // Under bed / table / washer low edge vignette
            drawRect(dark.copy(alpha = 0.96f), Offset(0f, 0f), Size(w, h * 0.28f))
            drawRect(dark.copy(alpha = 0.85f), Offset(0f, h * 0.88f), Size(w, h * 0.12f))
            drawRect(dark.copy(alpha = 0.90f), Offset(0f, 0f), Size(w * 0.10f, h))
            drawRect(dark.copy(alpha = 0.90f), Offset(w * 0.90f, 0f), Size(w * 0.10f, h))
        }
    }
}
