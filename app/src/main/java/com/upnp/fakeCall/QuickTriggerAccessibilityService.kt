package com.upnp.fakeCall

import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class QuickTriggerAccessibilityService : AccessibilityService() {

    private var buttonCallback: AccessibilityButtonController.AccessibilityButtonCallback? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val callback = object : AccessibilityButtonController.AccessibilityButtonCallback() {
            override fun onClicked(controller: AccessibilityButtonController) {
                scheduleQuickTrigger()
            }
        }
        buttonCallback = callback
        accessibilityButtonController?.registerAccessibilityButtonCallback(callback)
    }

    override fun onDestroy() {
        val callback = buttonCallback
        if (callback != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            accessibilityButtonController?.unregisterAccessibilityButtonCallback(callback)
        }
        buttonCallback = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally empty: this service is only a shortcut entry point.
    }

    override fun onInterrupt() = Unit

    private fun scheduleQuickTrigger() {
        val defaults = QuickTriggerManager.loadDefaults(this)
        val defaultPresetSlot = QuickTriggerManager.loadDefaultPresetSlot(this)
        val defaultPreset = defaultPresetSlot?.let { QuickTriggerManager.getPresetBySlot(this, it) }
        val result = QuickTriggerManager.executeFromDefaults(this)
        val displayDelay = defaultPreset?.delaySeconds ?: defaults.delaySeconds
        val message = when (result) {
            QuickTriggerExecution.IMMEDIATE -> getString(R.string.toast_triggering_now)
            QuickTriggerExecution.SCHEDULED -> getString(R.string.toast_scheduled_in, displayDelay)
            QuickTriggerExecution.FAILED -> getString(R.string.toast_call_scheduling_failed)
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
