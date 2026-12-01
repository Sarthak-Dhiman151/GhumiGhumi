package org.ghumighumi.app

import org.junit.Assert.assertEquals
import org.junit.Test

class VoicePermissionGateTest {
    @Test fun permissionResultWhileStoppedStartsOnceOnResume() {
        val gate = VoicePermissionGate(); gate.requested()
        assertEquals(VoicePermissionGate.Action.NONE, gate.result(true, resumed = false))
        assertEquals(VoicePermissionGate.Action.START, gate.resumed())
        assertEquals(VoicePermissionGate.Action.NONE, gate.resumed())
    }
    @Test fun denialAndLateResultsAfterCloseDoNotStart() {
        val gate = VoicePermissionGate(); gate.requested()
        assertEquals(VoicePermissionGate.Action.DENIED, gate.result(false, resumed = true))
        gate.requested(); gate.close()
        assertEquals(VoicePermissionGate.Action.NONE, gate.result(true, resumed = true))
        assertEquals(VoicePermissionGate.Action.NONE, gate.resumed())
    }
}
