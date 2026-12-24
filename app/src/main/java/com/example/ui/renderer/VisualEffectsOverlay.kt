package com.example.ui.renderer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import com.example.data.AspectRatioMode
import com.example.data.GameSettings
import com.example.data.VisualFilterMode
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

/**
 * Wraps the game viewport with configurable Aspect Ratio (16:9 / 4:3 retro TV),
 * true ColorMatrix Visual Filter (Normal / Blanco y Negro / Sepia), VHS scanlines,
 * Film Grain, and pulsing heartbeat / breath-holding vignette.
 */
@Composable
fun VisualPostProcessContainer(
    settings: GameSettings,
    vignetteTension: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(settings.filmGrain, settings.vhsEffect) {
        if (settings.filmGrain || settings.vhsEffect) {
            while (true) {
                delay(90L)
                tick++
            }
        }
    }

    val filterPaint = remember(settings.visualFilter) {
        when (settings.visualFilter) {
            VisualFilterMode.NORMAL -> null
            VisualFilterMode.BLACK_AND_WHITE -> Paint().apply {
                colorFilter = ColorFilter.colorMatrix(
                    ColorMatrix().apply { setToSaturation(0f) }
                )
            }
            VisualFilterMode.SEPIA -> Paint().apply {
                colorFilter = ColorFilter.colorMatrix(
                    ColorMatrix(
                        floatArrayOf(
                            0.393f, 0.769f, 0.189f, 0f, 0f,
                            0.349f, 0.686f, 0.168f, 0f, 0f,
                            0.272f, 0.534f, 0.131f, 0f, -8f,
                            0f, 0f, 0f, 1f, 0f,
                        )
                    )
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        val ratioModifier = when (settings.aspectRatio) {
            AspectRatioMode.RATIO_16_9 -> Modifier.fillMaxSize()
            AspectRatioMode.RATIO_4_3 -> Modifier
                .fillMaxHeight()
                .aspectRatio(4f / 3f, matchHeightConstraintsFirst = true)
        }

        Box(
            modifier = ratioModifier.drawWithContent {
                val paint = filterPaint
                if (paint != null) {
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(Rect(Offset.Zero, size), paint)
                        drawContent()
                        canvas.restore()
                    }
                } else {
                    drawContent()
                }
            }
        ) {
            content()

            // Vignette + pulsing tension borders
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val pulse = 0.5f + 0.5f * sin(tick * 0.9f)
                val edgeAlpha = (0.48f + vignetteTension * (0.34f + pulse * 0.12f)).coerceIn(0.45f, 0.92f)
                val edgeColor = if (vignetteTension > 0.6f) {
                    Color(0xFF280B0B).copy(alpha = edgeAlpha)
                } else {
                    Color.Black.copy(alpha = edgeAlpha)
                }
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Transparent, edgeColor),
                        center = Offset(w / 2f, h / 2f),
                        radius = (w.coerceAtLeast(h)) * 0.68f,
                    ),
                    size = Size(w, h),
                )

                // Film grain speckles
                if (settings.filmGrain) {
                    val rng = Random(tick * 997L + 13L)
                    val grainCount = 110
                    for (i in 0 until grainCount) {
                        val gx = rng.nextFloat() * w
                        val gy = rng.nextFloat() * h
                        val isLight = rng.nextBoolean()
                        drawCircle(
                            color = (if (isLight) Color.White else Color.Black).copy(alpha = 0.055f),
                            radius = 1.4f,
                            center = Offset(gx, gy),
                        )
                    }
                }

                // VHS scanlines & light tracking static
                if (settings.vhsEffect) {
                    val lineStep = 6f
                    var y = 0f
                    while (y < h) {
                        drawLine(
                            color = Color.Black.copy(alpha = 0.14f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.6f,
                        )
                        y += lineStep
                    }
                    // Moving subtle VHS tracking band
                    val bandY = ((tick * 19f) % (h + 120f)) - 60f
                    drawRect(
                        color = Color.White.copy(alpha = 0.045f),
                        topLeft = Offset(0f, bandY),
                        size = Size(w, 26f),
                    )
                }

                // Subtle CRT curved bezel shadow in 4:3 Retro mode
                if (settings.aspectRatio == AspectRatioMode.RATIO_4_3) {
                    drawRect(
                        color = Color(0xFF1A1610).copy(alpha = 0.55f),
                        topLeft = Offset.Zero,
                        size = Size(4f, h),
                    )
                    drawRect(
                        color = Color(0xFF1A1610).copy(alpha = 0.55f),
                        topLeft = Offset(w - 4f, 0f),
                        size = Size(4f, h),
                    )
                }
            }
        }
    }
}
