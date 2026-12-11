package com.nero.apkbuilder.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import com.nero.apkbuilder.ui.theme.NeroPurple
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var alpha: Float,
    var radius: Float,
    val color: Color
)

/**
 * Custom Canvas particle system used on the intro screen. Animates [particleCount] particles
 * with simple velocity + fading alpha, wrapping around the screen edges. No external assets —
 * everything is drawn procedurally every frame via withFrameMillis.
 */
@Composable
fun ParticleCanvas(
    modifier: Modifier = Modifier,
    particleCount: Int = 90,
    speedMultiplier: Float = 1f
) {
    var sizePx by remember { mutableStateOf(Offset.Zero) }
    val particles = remember {
        mutableListOf<Particle>()
    }
    var tick by remember { mutableStateOf(0L) }

    LaunchedEffect(sizePx) {
        if (sizePx == Offset.Zero) return@LaunchedEffect
        if (particles.isEmpty()) {
            repeat(particleCount) {
                particles += Particle(
                    x = Random.nextFloat() * sizePx.x,
                    y = Random.nextFloat() * sizePx.y,
                    vx = (Random.nextFloat() - 0.5f) * 0.6f,
                    vy = (Random.nextFloat() - 0.5f) * 0.6f,
                    alpha = Random.nextFloat() * 0.6f + 0.2f,
                    radius = Random.nextFloat() * 2.5f + 0.8f,
                    color = if (Random.nextBoolean()) NeroNeonBlue else NeroPurple
                )
            }
        }
        while (true) {
            withFrameMillisCompat()
            for (p in particles) {
                p.x += p.vx * speedMultiplier
                p.y += p.vy * speedMultiplier
                p.alpha += (Random.nextFloat() - 0.5f) * 0.02f
                if (p.alpha < 0.15f) p.alpha = 0.15f
                if (p.alpha > 0.9f) p.alpha = 0.9f
                if (p.x < 0f) p.x = sizePx.x
                if (p.x > sizePx.x) p.x = 0f
                if (p.y < 0f) p.y = sizePx.y
                if (p.y > sizePx.y) p.y = 0f
            }
            tick++
        }
    }

    Canvas(modifier = modifier) {
        if (sizePx.x != size.width || sizePx.y != size.height) {
            sizePx = Offset(size.width, size.height)
        }
        drawParticles(particles)
        // Reference tick so recomposition is tied to animation progress.
        @Suppress("UNUSED_EXPRESSION") tick
    }
}

private fun DrawScope.drawParticles(particles: List<Particle>) {
    for (p in particles) {
        drawCircle(
            color = p.color.copy(alpha = p.alpha),
            radius = p.radius * 3f,
            center = Offset(p.x, p.y),
            alpha = 0.25f
        )
        drawCircle(
            color = p.color.copy(alpha = p.alpha),
            radius = p.radius,
            center = Offset(p.x, p.y)
        )
    }
}

private suspend fun withFrameMillisCompat() {
    androidx.compose.runtime.withFrameMillis { }
}
