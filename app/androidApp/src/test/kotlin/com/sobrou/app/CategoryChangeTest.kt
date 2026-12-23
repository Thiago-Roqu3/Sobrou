package com.sobrou.app

import com.sobrou.app.ui.summary.changePercent
import org.junit.Assert.*
import org.junit.Test

class CategoryChangeTest {
    @Test fun changes() {
        assertEquals("25", changePercent(250, 200))
        assertEquals("16", changePercent(420, 500))
        assertEquals("33,3", changePercent(2, 3))
        assertEquals("66,7", changePercent(1, 3))
    }

    @Test fun specialCases() {
        assertNull(changePercent(25, 0))
        assertEquals("100", changePercent(0, 12))
        assertEquals("0", changePercent(12, 12))
    }

    @Test fun preciseAtLimits() {
        assertEquals("< 0,1", changePercent(Long.MAX_VALUE, Long.MAX_VALUE - 1))
        assertEquals("922337203685477580600", changePercent(Long.MAX_VALUE, 1))
    }
}
