package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun MainMenuScreen(
    hasCheckpoint: Boolean,
    checkpointFloor: Int,
    onPlay: () -> Unit,
    onContinue: () -> Unit,
    onOptions: () -> Unit,
    onExit: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "bulbFlicker")
    val flicker by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "flicker",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A08)),
    ) {
        // User's reference artwork placed on the right-center with dramatic dark atmospheric blend
        Image(
            painter = painterResource(id = R.drawable.la_torre_ref),
            contentDescription = stringResource(R.string.cd_menu_art),
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.76f * flicker),
        )

        // Asymmetric dark scrim so title & buttons stay crisp on left while Mateo, Elena & Shadow shine right!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xFF090907).copy(alpha = 0.96f),
                        0.38f to Color(0xFF0D0C09).copy(alpha = 0.84f),
                        0.68f to Color(0xFF0D0C09).copy(alpha = 0.25f),
                        1.0f to Color(0xFF090907).copy(alpha = 0.55f),
                    )
                )
        )

        // Vertical soft shadow top & bottom
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.52f),
                        0.2f to Color.Transparent,
                        0.82f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.72f),
                    )
                )
        )

        // Left-aligned minimal horror menu
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 36.dp, top = 28.dp, bottom = 28.dp, end = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.chapter_one).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                )
                Text(
                    text = stringResource(R.string.app_name).uppercase(),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.menu_tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.width(248.dp),
            ) {
                MenuActionRow(
                    label = stringResource(R.string.menu_play),
                    icon = Icons.Rounded.PlayArrow,
                    primary = true,
                    testTag = "menu_play_button",
                    onClick = onPlay,
                )

                if (hasCheckpoint && checkpointFloor in 0..2) {
                    val floorTag = when (checkpointFloor) {
                        0 -> "Piso 2"
                        1 -> "Piso 1"
                        else -> "Sótano"
                    }
                    MenuActionRow(
                        label = "${stringResource(R.string.menu_continue)} · $floorTag",
                        icon = Icons.Rounded.Restore,
                        primary = false,
                        testTag = "menu_continue_button",
                        onClick = onContinue,
                    )
                }

                MenuActionRow(
                    label = stringResource(R.string.menu_options),
                    icon = Icons.Rounded.Tune,
                    primary = false,
                    testTag = "menu_options_button",
                    onClick = onOptions,
                )

                MenuActionRow(
                    label = stringResource(R.string.menu_exit),
                    icon = Icons.AutoMirrored.Rounded.ExitToApp,
                    primary = false,
                    testTag = "menu_exit_button",
                    onClick = onExit,
                )
            }
        }
    }
}

@Composable
private fun MenuActionRow(
    label: String,
    icon: ImageVector,
    primary: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val bg = if (primary) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)
    } else {
        Color.Black.copy(alpha = 0.48f)
    }
    val fg = if (primary) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onBackground
    }
    val borderColor = if (primary) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = bg,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = fg,
            )
        }
    }
}
