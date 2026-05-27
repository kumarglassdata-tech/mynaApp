package com.smartglass.ai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import com.smartglass.ai.core.domain.logging.RuntimeLogger
import com.smartglass.ai.core.domain.runtime.AIProvider
import com.smartglass.ai.core.domain.runtime.EngineState
import com.smartglass.ai.core.domain.runtime.GlassesProvider
import com.smartglass.ai.core.domain.runtime.MediaProvider
import com.smartglass.ai.core.domain.runtime.RuntimeHost
import com.smartglass.ai.core.domain.runtime.SessionState
import com.smartglass.ai.engine.realtime.EngineCoordinator
import com.smartglass.ai.engine.realtime.SessionRuntime
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SmartGlassForegroundService : LifecycleService(), RuntimeHost {

    companion object {
        private const val CHANNEL_ID = "smart_glass_runtime_channel"
        private const val NOTIFICATION_ID = 1001
        private const val TAG = "SmartGlassService"
    }

    @Inject
    lateinit var coordinator: EngineCoordinator

    @Inject
    lateinit var aiEngine: AIProvider

    @Inject
    lateinit var mediaEngine: MediaProvider

    @Inject
    lateinit var glassesEngine: GlassesProvider

    @Inject
    lateinit var runtime: SessionRuntime

    @Inject
    lateinit var logger: RuntimeLogger

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val sessionState: StateFlow<SessionState>
        get() = runtime.sessionState

    private val binder = RuntimeBinder()

    inner class RuntimeBinder : Binder() {
        fun getService(): SmartGlassForegroundService = this@SmartGlassForegroundService
    }

    override fun onCreate() {
        super.onCreate()
        logger.i(TAG, "SmartGlassForegroundService created")
        
        mediaEngine.bindToLifecycle(this)

        createNotificationChannel()
        
        // Start foreground immediately to satisfy OS requirements
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID, 
                buildNotification(runtime.sessionState.value),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, buildNotification(runtime.sessionState.value))
        }
        
        observeState()
    }

    private fun observeState() {
        serviceScope.launch {
            runtime.sessionState.collect { state ->
                updateNotification(state)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        logger.i(TAG, "onStartCommand received")
        // We don't auto-start runtime here anymore, it's triggered from UI
        return START_STICKY
    }

    override fun startRuntime() {
        val currentState = runtime.sessionState.value
        if (!currentState.isSessionActive || currentState.isDegraded) {
            logger.i(TAG, "Requesting runtime start...")
            runtime.startRuntime()
        } else {
            logger.d(TAG, "Runtime already active, skipping start request")
        }
    }

    override fun stopRuntime() {
        logger.i(TAG, "Requesting runtime stop...")
        runtime.stopRuntime()
    }

    fun startDiscovery() {
        glassesEngine.startDiscovery()
    }

    fun stopDiscovery() {
        glassesEngine.stopDiscovery()
    }

    fun connectToDevice(address: String) {
        glassesEngine.connectToDevice(address)
    }

    fun connectToMetaGlasses(preferredName: String = "RB Meta019G"): Boolean {
        return glassesEngine.connectToMetaGlasses(preferredName)
    }

    override fun onBind(intent: Intent): IBinder {
        super.onBind(intent)
        logger.d(TAG, "Service bound")
        return binder
    }

    private fun createNotificationChannel() {
        val name = "Smart Glass Runtime"
        val descriptionText = "Monitors the smart glass realtime session"
        val importance = NotificationManager.IMPORTANCE_LOW
        val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
            description = descriptionText
        }
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    private fun updateNotification(state: SessionState) {
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, buildNotification(state))
    }

    private fun buildNotification(state: SessionState): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val contentTitle = if (state.isDegraded) "Session Degraded" else "Smart Glass Active"
        val contentText = when {
            state.aiState is EngineState.Failed -> "AI Engine Failed"
            state.isSessionActive -> "Running: AI, Media, Glasses"
            else -> "Runtime Initializing..."
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(contentTitle)
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.ic_menu_info_details) // Temporary icon
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        stopRuntime()
        logger.i(TAG, "SmartGlassForegroundService destroyed")
        super.onDestroy()
    }
}
