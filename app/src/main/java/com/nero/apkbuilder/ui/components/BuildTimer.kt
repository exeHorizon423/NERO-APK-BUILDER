package com.nero.apkbuilder.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import kotlinx.coroutines.delay

/**
 * Chronometer-like elapsed-time display. [baseElapsedSeconds] is the real elapsed time last
 * reported by the Actions API (computed from run_started_at / updated_at — see
 * PollBuildUseCase.parseGitHubInstant). While [isRunning] is true this ticks up locally once per
 * second purely for smooth UI between poll intervals; it never invents progress beyond what the
 * API already reported, and snaps back to the authoritative value on every new poll tick.
 */
@Composable
fun BuildTimer(
    baseElapsedSeconds: Long,
    isRunning: Boolean,
    modifier: Modifier = Modifier
) {
    var displaySeconds by remember(baseElapsedSeconds, isRunning) { mutableLongStateOf(baseElapsedSeconds) }

    LaunchedEffect(baseElapsedSeconds, isRunning) {
        displaySeconds = baseElapsedSeconds
        if (isRunning) {
            while (true) {
                delay(1000L)
                displaySeconds += 1
            }
        }
    }

    Text(
        text = formatDuration(displaySeconds),
        color = NeroNeonBlue,
        style = MaterialTheme.typography.titleMedium,
        modifier = modifier
    )
}

fun formatDuration(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
