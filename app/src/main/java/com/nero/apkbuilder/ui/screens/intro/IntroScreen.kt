package com.nero.apkbuilder.ui.screens.intro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nero.apkbuilder.ui.components.ParticleCanvas
import com.nero.apkbuilder.ui.theme.NeroBlack
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import com.nero.apkbuilder.ui.theme.NeroPurple
import kotlin.math.min

/**
 * Epic cinematic intro: a dense, fast procedural particle field behind expanding neon shockwave
 * rings, a scale/fade "big bang" entrance for the NERO wordmark, a rotating glow halo, and a
 * staggered tagline reveal — all drawn/animated, no external assets. Auto-advances to the next
 * screen (storage setup / auth / home), or can be tapped to skip.
 */
@Composable
fun IntroScreen(
    onFinished: () -> Unit,
    viewModel: IntroViewModel = viewModel()
) {
    val ready by viewModel.readyToProceed.collectAsStateWithLifecycle()

    // One-shot "big bang" entrance: wordmark bursts in from nothing, overshooting slightly.
    val entrance = remember { Animatable(0f) }
    var taglineVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, animationSpec = tween(900, easing = EaseOutCubic))
        taglineVisible = true
    }

    val infiniteTransition = rememberInfiniteTransition(label = "intro")
    val rotation by infiniteTransition.animateFloat(
        initialValue = -3f, targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(2200), repeatMode = RepeatMode.Reverse),
        label = "rotation"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.97f, targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(1400), repeatMode = RepeatMode.Reverse),
        label = "pulse"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100), repeatMode = RepeatMode.Reverse),
        label = "glow"
    )
    val haloRotation by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing)),
        label = "halo"
    )
    // Continuously-respawning shockwave rings, 0f..1f progress each cycle.
    val shock1 by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing)),
        label = "shock1"
    )
    val shock2 by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, delayMillis = 1100, easing = LinearEasing)),
        label = "shock2"
    )

    LaunchedEffect(ready) {
        if (ready) onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NeroBlack)
            .clickable { viewModel.skip() },
        contentAlignment = Alignment.Center
    ) {
        // Dense, fast-moving starfield — far more particles than a normal splash for a bigger feel.
        ParticleCanvas(modifier = Modifier.fillMaxSize(), particleCount = 260, speedMultiplier = 1.6f)

        // Expanding neon shockwave rings radiating from center, looping.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxRadius = min(size.width, size.height) * 0.65f
            drawShockRing(shock1, maxRadius, NeroNeonBlue)
            drawShockRing(shock2, maxRadius, NeroPurple)
        }

        // Slowly rotating halo ring behind the wordmark.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = haloRotation }
        ) {
            val radius = min(size.width, size.height) * 0.22f
            drawCircle(
                brush = Brush.sweepGradient(listOf(NeroNeonBlue, NeroPurple, NeroNeonBlue)),
                radius = radius,
                center = Offset(size.width / 2f, size.height / 2f),
                style = Stroke(width = 3.dp.toPx())
            )
        }

        val wordmarkScale = entrance.value * pulse
        val wordmarkAlpha = entrance.value

        Text(
            text = "NERO",
            style = TextStyle(
                fontSize = 96.sp,
                fontWeight = FontWeight.Black,
                brush = Brush.horizontalGradient(listOf(NeroNeonBlue, NeroPurple)),
                letterSpacing = 10.sp
            ),
            modifier = Modifier
                .graphicsLayer {
                    rotationZ = rotation
                    scaleX = wordmarkScale
                    scaleY = wordmarkScale
                    alpha = wordmarkAlpha
                }
                .blur((10 * glowAlpha).dp)
        )

        Text(
            text = "NERO",
            style = TextStyle(
                fontSize = 96.sp,
                fontWeight = FontWeight.Black,
                brush = Brush.horizontalGradient(listOf(NeroNeonBlue, NeroPurple)),
                letterSpacing = 10.sp
            ),
            modifier = Modifier.graphicsLayer {
                rotationZ = rotation
                scaleX = wordmarkScale
                scaleY = wordmarkScale
                alpha = wordmarkAlpha
            }
        )

        AnimatedVisibility(
            visible = taglineVisible,
            enter = fadeIn(tween(600)) + slideInVertically(tween(600)) { it / 2 },
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp)
        ) {
            Text(
                text = "BUILD. PUSH. SHIP.",
                color = NeroNeonBlue.copy(alpha = 0.9f),
                style = TextStyle(fontSize = 16.sp, letterSpacing = 8.sp, fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawShockRing(
    progress: Float,
    maxRadius: Float,
    color: androidx.compose.ui.graphics.Color
) {
    if (progress <= 0f) return
    val radius = maxRadius * progress
    val alpha = (1f - progress).coerceIn(0f, 1f) * 0.8f
    drawCircle(
        color = color.copy(alpha = alpha),
        radius = radius,
        center = Offset(size.width / 2f, size.height / 2f),
        style = Stroke(width = (4.dp.toPx() * (1f - progress * 0.5f)))
    )
}
