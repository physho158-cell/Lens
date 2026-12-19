package com.myanmar.voiceai

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * Optional, narrowly-scoped service used only for the system Home and Back actions.
 * It deliberately does not retrieve the active window or inspect screen contents.
 */
class VoiceAgentAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: VoiceAgentAccessibilityService? = null
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun goHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    fun goBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
}
