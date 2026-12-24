package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.SubtitleMessage
import com.example.ui.renderer.CliffhangerLeoCanvas
import com.example.ui.renderer.EpilogueDoorCanvas
import com.example.ui.renderer.MirrorClimaxCanvas

@Composable
fun MirrorClimaxScreen(
    progress: Float,
    phase: Int,
    subtitle: SubtitleMessage?,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        MirrorClimaxCanvas(
            progress = progress,
            phase = phase,
            modifier = Modifier.fillMaxSize(),
        )
        CinematicSubtitle(
            subtitle = subtitle,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 28.dp),
        )
    }
}

@Composable
fun EpilogueScreen(
    progress: Float,
    phase: Int,
    subtitle: SubtitleMessage?,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        EpilogueDoorCanvas(
            progress = progress,
            phase = phase,
            modifier = Modifier.fillMaxSize(),
        )

        // Crisp clean "Ya llegué" caption on screen when Martín appears in doorway!
        if (phase >= 3) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = 34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.epilogue_arrive),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        } else {
            CinematicSubtitle(
                subtitle = subtitle,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = 28.dp),
            )
        }
    }
}

@Composable
fun CliffhangerScreen(
    progress: Float,
    phase: Int,
    subtitle: SubtitleMessage?,
    onReplay: () -> Unit,
    onMainMenu: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        CliffhangerLeoCanvas(
            progress = progress,
            phase = phase,
            modifier = Modifier.fillMaxSize(),
        )

        if (phase < 2) {
            CinematicSubtitle(
                subtitle = subtitle,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = 28.dp),
            )
        }

        // End credits card on black fade-out
        AnimatedVisibility(
            visible = phase >= 2 && progress > 0.78f,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.app_name).uppercase(),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.credits_end).uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.credits_continue),
                    style = MaterialTheme.typography.titleLarge.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.credits_sub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onReplay,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.height(48.dp).testTag("credits_replay_button"),
                    ) {
                        Text(stringResource(R.string.btn_replay).uppercase())
                    }
                    OutlinedButton(
                        onClick = onMainMenu,
                        modifier = Modifier.height(48.dp).testTag("credits_menu_button"),
                    ) {
                        Text(stringResource(R.string.btn_main_menu).uppercase(), color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun CinematicSubtitle(
    subtitle: SubtitleMessage?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = subtitle != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        subtitle?.let { sub ->
            Text(
                text = "«${sub.text}»",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontStyle = if (sub.isWhisper) FontStyle.Italic else FontStyle.Normal,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
    }
}
