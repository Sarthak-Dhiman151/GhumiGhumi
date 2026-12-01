package org.ghumighumi.app

/** A permission dialog can stop the Activity; keep its result until the screen resumes. */
internal class VoicePermissionGate {
    enum class Action { NONE, START, DENIED }
    private var pending = false
    private var startOnResume = false
    fun requested() { pending = true; startOnResume = false }
    fun result(granted: Boolean, resumed: Boolean): Action {
        if (!pending) return Action.NONE
        pending = false
        if (!granted) return Action.DENIED
        if (resumed) return Action.START
        startOnResume = true
        return Action.NONE
    }
    fun resumed(): Action {
        if (!startOnResume) return Action.NONE
        startOnResume = false
        return Action.START
    }
    fun close() { pending = false; startOnResume = false }
}
