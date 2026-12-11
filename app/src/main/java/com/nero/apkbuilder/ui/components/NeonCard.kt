package com.nero.apkbuilder.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nero.apkbuilder.ui.theme.NeroBorder
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import com.nero.apkbuilder.ui.theme.NeroPurple
import com.nero.apkbuilder.ui.theme.NeroSurface
import com.nero.apkbuilder.ui.theme.NeroSurfaceElevated

/**
 * A premium dark card with a faint neon blue/purple gradient border glow, used throughout
 * the app for list items, panels and dialogs.
 */
@Composable
fun NeonCard(
    modifier: Modifier = Modifier,
    glowColor: Color = NeroNeonBlue,
    cornerRadius: Int = 18,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius.dp)
    Box(
        modifier = modifier
            .shadow(elevation = 10.dp, shape = shape, ambientColor = glowColor.copy(alpha = 0.25f), spotColor = glowColor.copy(alpha = 0.35f))
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(NeroSurfaceElevated, NeroSurface)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(glowColor.copy(alpha = 0.55f), NeroPurple.copy(alpha = 0.25f), NeroBorder)),
                shape = shape
            )
    ) {
        content()
    }
}
