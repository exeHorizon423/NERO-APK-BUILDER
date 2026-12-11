package com.nero.apkbuilder.ui.screens.intro

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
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

/**
 * Cinematic intro: a procedurally animated particle field (Canvas) behind a rotating/scaling
 * "NERO" wordmark with a neon glow (graphicsLayer + blur), auto-advancing to StorageSetup.
 */
@Composable
fun IntroScreen(
    onFinished: () -> Unit,
    viewModel: IntroViewModel = viewModel()
) {
    val ready by viewModel.readyToProceed.collectAsStateWithLifecycle()

    val infiniteTransition = rememberInfiniteTransition(label = "intro")
    val rotation by infiniteTransition.animateFloat(
        initialValue = -4f, targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(2200), repeatMode = RepeatMode.Reverse),
        label = "rotation"
    )
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.96f, targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(1800), repeatMode = RepeatMode.Reverse),
        label = "scale"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f, targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(1500), repeatMode = RepeatMode.Reverse),
        label = "glow"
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
        ParticleCanvas(modifier = Modifier.fillMaxSize(), particleCount = 110)

        Text(
            text = "NERO",
            style = TextStyle(
                fontSize = 64.sp,
                fontWeight = FontWeight.Black,
                brush = Brush.horizontalGradient(listOf(NeroNeonBlue, NeroPurple)),
                letterSpacing = 8.sp
            ),
            modifier = Modifier
                .graphicsLayer {
                    rotationZ = rotation
                    scaleX = scale
                    scaleY = scale
                }
                .blur((6 * glowAlpha).dp)
        )

        Text(
            text = "NERO",
            style = TextStyle(
                fontSize = 64.sp,
                fontWeight = FontWeight.Black,
                brush = Brush.horizontalGradient(listOf(NeroNeonBlue, NeroPurple)),
                letterSpacing = 8.sp
            ),
            modifier = Modifier.graphicsLayer {
                rotationZ = rotation
                scaleX = scale
                scaleY = scale
            }
        )

        Text(
            text = "APK BUILDER",
            color = NeroNeonBlue.copy(alpha = 0.8f),
            style = TextStyle(fontSize = 14.sp, letterSpacing = 6.sp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 64.dp)
        )
    }
}
