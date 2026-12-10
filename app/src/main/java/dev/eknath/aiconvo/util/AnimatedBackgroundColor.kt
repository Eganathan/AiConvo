package dev.eknath.aiconvo.util

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape

/**
 * A slowly drifting gradient built from the current theme's container colours, so it follows
 * dark mode and wallpaper colours and always keeps readable contrast with on-surface text.
 */
@Composable
fun Modifier.animatedGradientBackground(shape: Shape = RectangleShape): Modifier {
    val scheme = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "ai_convo_background")
    val spec = infiniteRepeatable<androidx.compose.ui.graphics.Color>(
        animation = tween(durationMillis = 8000, easing = LinearEasing),
        repeatMode = RepeatMode.Reverse,
    )

    val c1 by transition.animateColor(scheme.primaryContainer, scheme.tertiaryContainer, spec, "c1")
    val c2 by transition.animateColor(scheme.secondaryContainer, scheme.primaryContainer, spec, "c2")
    val c3 by transition.animateColor(scheme.tertiaryContainer, scheme.secondaryContainer, spec, "c3")

    return this.background(
        shape = shape,
        brush = Brush.linearGradient(
            colors = listOf(c1, c2, c3),
            start = Offset.Zero,
            end = Offset.Infinite,
        )
    )
}
