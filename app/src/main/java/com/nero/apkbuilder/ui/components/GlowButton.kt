package com.nero.apkbuilder.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nero.apkbuilder.ui.theme.NeroBlack
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import com.nero.apkbuilder.ui.theme.NeroPurpleDeep

/** Primary call-to-action button with a neon gradient and a subtle press-scale animation. */
@Composable
fun GlowButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, animationSpec = tween(120), label = "btnScale")
    val alpha by animateFloatAsState(if (enabled) 1f else 0.4f, label = "btnAlpha")

    val shape = RoundedCornerShape(14.dp)
    Text(
        text = text,
        color = NeroBlack,
        modifier = modifier
            .scale(scale)
            .shadow(if (enabled) 14.dp else 0.dp, shape, ambientColor = NeroNeonBlue, spotColor = NeroPurpleDeep)
            .clip(shape)
            .background(
                Brush.horizontalGradient(listOf(NeroNeonBlue.copy(alpha = alpha), NeroPurpleDeep.copy(alpha = alpha)))
            )
            .clickable(enabled = enabled, interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        style = androidx.compose.material3.MaterialTheme.typography.labelLarge
    )
}
