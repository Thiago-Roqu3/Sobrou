package com.sobrou.app

import com.sobrou.app.ui.UnlockGate
import org.junit.Assert.*
import org.junit.Test

class UnlockGateTest {
    @Test fun promptsOncePerVisitAndWaitsForPreferences() {
        val gate = UnlockGate()
        assertFalse(gate.shouldRequest(true, null, false, false))
        assertFalse(gate.shouldRequest(false, true, false, false))
        assertFalse(gate.shouldRequest(true, false, false, false))
        assertFalse(gate.shouldRequest(true, true, true, false))
        assertFalse(gate.shouldRequest(true, true, false, true))
        assertTrue(gate.shouldRequest(true, true, false, false))
        assertFalse(gate.shouldRequest(true, true, false, false))
        gate.stopped(true)
        assertFalse(gate.shouldRequest(true, true, false, false))
        gate.stopped(false)
        assertTrue(gate.shouldRequest(true, true, false, false))
    }
}
