package org.ghumighumi.app

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display

/** A best-effort window hint, not an FPS guarantee. Do not switch physical resolution. */
internal class DisplayRefreshController(private val activity: Activity) : DisplayManager.DisplayListener {
    private val manager = activity.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private var registered = false

    @Suppress("DEPRECATION")
    private fun currentDisplay(): Display = activity.window.decorView.display ?: activity.windowManager.defaultDisplay

    fun resume() {
        if (!registered) {
            manager.registerDisplayListener(this, Handler(Looper.getMainLooper()))
            registered = true
        }
        updateRequest()
    }
    fun pause() {
        if (registered) {
            manager.unregisterDisplayListener(this)
            registered = false
        }
        applyRequest(0f)
    }
    override fun onDisplayAdded(displayId: Int) = Unit
    override fun onDisplayRemoved(displayId: Int) = Unit
    override fun onDisplayChanged(displayId: Int) {
        if (registered && currentDisplay().displayId == displayId) updateRequest()
    }
    private fun updateRequest() {
        val display = currentDisplay()
        val active = display.mode
        val rates = display.supportedModes.asSequence()
            .filter { it.physicalWidth == active.physicalWidth && it.physicalHeight == active.physicalHeight }
            .map { it.refreshRate }.asIterable()
        applyRequest(preferredSixtyHz(rates))
    }
    private fun applyRequest(rate: Float) {
        val attrs = activity.window.attributes
        if (attrs.preferredRefreshRate != rate) {
            attrs.preferredRefreshRate = rate
            activity.window.attributes = attrs
        }
    }
}
