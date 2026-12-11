package com.nero.apkbuilder.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.nero.apkbuilder.MainActivity
import com.nero.apkbuilder.NeroApplication
import com.nero.apkbuilder.R
import com.nero.apkbuilder.di.ServiceLocator
import com.nero.apkbuilder.domain.BuildPollState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps polling a GitHub Actions run even if the user backgrounds the
 * app or switches away from the Console screen, surfacing live progress as a notification.
 * The Console screen binds to it to observe the same [BuildPollState] flow in-process.
 */
class BuildMonitorService : Service() {

    private val binder = LocalBinder()
    private var pollingJob: Job? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow<BuildPollState?>(null)
    val state: StateFlow<BuildPollState?> = _state.asStateFlow()

    inner class LocalBinder : Binder() {
        fun getService(): BuildMonitorService = this@BuildMonitorService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val owner = intent?.getStringExtra(EXTRA_OWNER)
        val repo = intent?.getStringExtra(EXTRA_REPO)
        val runId = intent?.getLongExtra(EXTRA_RUN_ID, -1L) ?: -1L

        startForeground(NOTIFICATION_ID, buildNotification("Starting build monitor…"))

        if (owner != null && repo != null && runId > 0) {
            startPolling(owner, repo, runId)
        }
        return START_STICKY
    }

    private fun startPolling(owner: String, repo: String, runId: Long) {
        pollingJob?.cancel()
        pollingJob = serviceScope.launch {
            try {
                ServiceLocator.pollBuildUseCase.poll(owner, repo, runId).collect { pollState ->
                    _state.value = pollState
                    updateNotification(pollState)
                    if (pollState.run.status == "completed") {
                        stopForegroundCompat()
                        stopSelf()
                    }
                }
            } catch (t: Throwable) {
                updateNotificationText("Build monitor error: ${t.message}")
                stopForegroundCompat()
                stopSelf()
            }
        }
    }

    private fun updateNotification(pollState: BuildPollState) {
        val statusText = when (pollState.run.status) {
            "queued" -> "Queued…"
            "in_progress" -> "Building… ${pollState.elapsedSeconds}s elapsed"
            "completed" -> "Completed: ${pollState.run.conclusion ?: "unknown"} in ${pollState.elapsedSeconds}s"
            else -> pollState.run.status ?: "Unknown status"
        }
        updateNotificationText(statusText)
    }

    private fun updateNotificationText(text: String) {
        val notification = buildNotification(text)
        val manager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(contentText: String): Notification {
        val tapIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, tapIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, NeroApplication.CHANNEL_BUILD_MONITOR)
            .setContentTitle("NERO APK Builder")
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onDestroy() {
        pollingJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 4201
        const val EXTRA_OWNER = "extra_owner"
        const val EXTRA_REPO = "extra_repo"
        const val EXTRA_RUN_ID = "extra_run_id"

        fun start(context: Context, owner: String, repo: String, runId: Long) {
            val intent = Intent(context, BuildMonitorService::class.java).apply {
                putExtra(EXTRA_OWNER, owner)
                putExtra(EXTRA_REPO, repo)
                putExtra(EXTRA_RUN_ID, runId)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BuildMonitorService::class.java))
        }
    }
}
