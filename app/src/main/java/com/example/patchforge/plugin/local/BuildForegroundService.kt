package com.example.patchforge.plugin.local

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.patchforge.plugin.BuildPluginResult
import com.example.patchforge.plugin.BuildType
import com.example.patchforge.plugin.toolchain.ToolchainManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

/**
 * Android Foreground Service (`foregroundServiceType="dataSync"`) executing long Gradle/NDK
 * builds with a persistent live notification and one-tap Cancel action.
 */
class BuildForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeBuildJob: Job? = null
    private var activePlugin: LocalOfflineBuildPlugin? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL_BUILD) {
            cancelRunningBuild()
            stopSelf()
            return START_NOT_STICKY
        }

        val projectPath = intent?.getStringExtra(EXTRA_PROJECT_PATH) ?: run {
            stopSelf()
            return START_NOT_STICKY
        }
        val buildTypeName = intent.getStringExtra(EXTRA_BUILD_TYPE) ?: BuildType.DEBUG_APK.name
        val buildType = runCatching { BuildType.valueOf(buildTypeName) }.getOrDefault(BuildType.DEBUG_APK)
        val offlineMode = intent.getBooleanExtra(EXTRA_OFFLINE_MODE, false)

        // Read ephemeral signing credentials passed strictly in-memory via companion holder (never Intent extras)
        val signing = ephemeralSigningCredentials
        ephemeralSigningCredentials = LocalSigningCredentials()

        createNotificationChannel()
        val notification = buildNotification("Preparing ${buildType.label}…")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val toolchainManager = ToolchainManager(File(filesDir, "toolchains"))
        val gradleUserHome = File(filesDir, "gradle_home")
        val plugin = LocalOfflineBuildPlugin(
            toolchainManager = toolchainManager,
            gradleUserHome = gradleUserHome,
            offlineModeProvider = { offlineMode },
            signingCredentialsProvider = { signing }
        )
        activePlugin = plugin

        BuildSessionBus.startSession(
            pluginName = plugin.name,
            initialStage = "Running ${buildType.gradleTask}…"
        ) {
            cancelRunningBuild()
        }

        activeBuildJob?.cancel()
        activeBuildJob = serviceScope.launch {
            val secrets = listOfNotNull(signing.storePassword, signing.keyPassword).filter { it.isNotBlank() }
            val result = try {
                plugin.executeBuild(
                    projectDir = File(projectPath),
                    buildType = buildType,
                    onLog = { line ->
                        BuildSessionBus.appendLog(line, projectPath, secrets)
                        if (line.startsWith("> Task ")) {
                            val stage = line.removePrefix("> Task ").trim()
                            BuildSessionBus.updateStage(stage)
                            updateNotification(stage)
                        }
                    }
                )
            } catch (e: Exception) {
                BuildPluginResult(
                    success = false,
                    summaryMessage = "Build interrupted: ${e.message ?: "Cancelled"}"
                )
            }
            BuildSessionBus.finishSession(result)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun cancelRunningBuild() {
        activePlugin?.cancelActiveProcess()
        activeBuildJob?.cancel()
        BuildSessionBus.appendLog("WARNING: Build cancelled by user.")
        BuildSessionBus.finishSession(
            BuildPluginResult(success = false, summaryMessage = "Build cancelled by user")
        )
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "PatchForge Build Runner",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows live progress for local offline Gradle & NDK builds"
        }
        manager.createNotificationChannel(channel)
    }

    private fun updateNotification(stageText: String) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(stageText))
    }

    private fun buildNotification(stageText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val cancelIntent = Intent(this, BuildForegroundService::class.java).apply {
            action = ACTION_CANCEL_BUILD
        }
        val cancelPending = PendingIntent.getService(
            this,
            1,
            cancelIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("PatchForge Offline Build")
            .setContentText(stageText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(0, "Cancel", cancelPending)
            .build()
    }

    override fun onDestroy() {
        activePlugin?.cancelActiveProcess()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "patchforge_build_runner"
        private const val NOTIFICATION_ID = 4401
        private const val ACTION_CANCEL_BUILD = "com.example.patchforge.CANCEL_BUILD"
        private const val EXTRA_PROJECT_PATH = "extra_project_path"
        private const val EXTRA_BUILD_TYPE = "extra_build_type"
        private const val EXTRA_OFFLINE_MODE = "extra_offline_mode"

        // Kept strictly in process memory for the handoff — never serialized to disk or Intent extras
        @Volatile
        private var ephemeralSigningCredentials: LocalSigningCredentials = LocalSigningCredentials()

        fun startLocalBuild(
            context: Context,
            projectDir: File,
            buildType: BuildType,
            offlineMode: Boolean,
            signingCredentials: LocalSigningCredentials
        ) {
            ephemeralSigningCredentials = signingCredentials
            val intent = Intent(context, BuildForegroundService::class.java).apply {
                putExtra(EXTRA_PROJECT_PATH, projectDir.absolutePath)
                putExtra(EXTRA_BUILD_TYPE, buildType.name)
                putExtra(EXTRA_OFFLINE_MODE, offlineMode)
            }
            context.startForegroundService(intent)
        }
    }
}
