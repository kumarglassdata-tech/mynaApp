package com.smartglass.ai

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import com.smartglass.ai.core.domain.logging.RuntimeLogger
import com.smartglass.ai.core.domain.runtime.SessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RuntimeConnectionManager @Inject constructor(
    private val logger: RuntimeLogger
) {

    companion object {
        private const val TAG = "RuntimeConnMgr"
    }

    private var boundService: SmartGlassForegroundService? = null
    private val _isBound = MutableStateFlow(false)
    val isBound: StateFlow<Boolean> = _isBound.asStateFlow()

    private val pendingWhenBound = mutableListOf<() -> Unit>()

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as SmartGlassForegroundService.RuntimeBinder
            val s = binder.getService()
            boundService = s
            _isBound.value = true
            logger.i(TAG, "Service bound successfully")
            val pending = pendingWhenBound.toList()
            pendingWhenBound.clear()
            pending.forEach { it.invoke() }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            boundService = null
            _isBound.value = false
            logger.w(TAG, "Service disconnected unexpectedly")
        }
    }

    fun bind(context: Context) {
        logger.d(TAG, "Binding to service...")
        val intent = Intent(context, SmartGlassForegroundService::class.java)
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (e: Exception) {
            logger.e(TAG, "Could not start foreground service", e)
        }
        if (!_isBound.value) {
            context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }
    }

    fun unbind(context: Context) {
        if (_isBound.value) {
            logger.d(TAG, "Unbinding from service...")
            context.unbindService(connection)
            _isBound.value = false
            boundService = null
        }
        pendingWhenBound.clear()
    }

    private fun runWhenBound(block: () -> Unit) {
        val service = boundService
        if (service != null) {
            block()
        } else {
            pendingWhenBound.add(block)
            logger.d(TAG, "Queued action until service is bound (${pendingWhenBound.size} pending)")
        }
    }

    suspend fun awaitBound() {
        if (_isBound.value && boundService != null) return
        isBound.first { it && boundService != null }
    }

    fun startRuntime() = runWhenBound { boundService?.startRuntime() }

    fun stopRuntime() = runWhenBound { boundService?.stopRuntime() }

    fun startDiscovery() = runWhenBound { boundService?.startDiscovery() }

    fun stopDiscovery() = runWhenBound { boundService?.stopDiscovery() }

    fun connectToDevice(address: String) = runWhenBound { boundService?.connectToDevice(address) }

    fun connectToMetaGlasses(preferredName: String = "RB Meta019G"): Boolean {
        return boundService?.connectToMetaGlasses(preferredName) == true
    }

    fun getServiceSessionState(): StateFlow<SessionState>? = boundService?.sessionState
}
