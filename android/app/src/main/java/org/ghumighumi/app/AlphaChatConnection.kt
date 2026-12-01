package org.ghumighumi.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Bound only while the preview is visible; prompts are delivered via the local binder. */
internal class AlphaChatConnection(context: Context) {
    private val context = context.applicationContext
    private val intent = Intent(context, AlphaChatService::class.java)
    private var bound = false
    var service: AlphaChatService? by mutableStateOf(null)
        private set
    var failed by mutableStateOf(false)
        private set
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (bound) service = (binder as? AlphaChatService.LocalBinder)?.service
        }
        override fun onServiceDisconnected(name: ComponentName?) { service = null; failed = true }
        override fun onBindingDied(name: ComponentName?) { service = null; failed = true }
        override fun onNullBinding(name: ComponentName?) { service = null; failed = true }
    }
    fun connect() {
        if (bound || !BuildConfig.DEBUG) return
        failed = false
        try {
            context.startForegroundService(intent)
            bound = context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
            if (!bound) { failed = true; context.stopService(intent) }
        } catch (_: Exception) { failed = true; context.stopService(intent) }
    }
    fun disconnect() {
        service?.cancel(AlphaChatState.state.value.id)
        if (bound) { context.unbindService(connection); bound = false }
        service = null
        context.stopService(intent)
    }
}
