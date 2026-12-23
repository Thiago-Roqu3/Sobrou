package com.sobrou.app

import com.sobrou.app.util.DateFormatter
import com.sobrou.app.util.MoneyFormatter
import kotlin.test.*

class FormatterTest {
    @Test fun bankInput() {
        val amounts =
            listOf("", "2", "25", "259", "2590").map {
                MoneyFormatter.format(assertNotNull(MoneyFormatter.parseDigits(it)))
            }
        assertEquals(listOf("R$ 0,00", "R$ 0,02", "R$ 0,25", "R$ 2,59", "R$ 25,90"), amounts)
        assertEquals(1L, MoneyFormatter.parseDigits("00001"))
    }

    @Test fun invalidInput() {
        for (text in listOf("-1", "25,90", "1e3", "9223372036854775808")) {
            assertNull(MoneyFormatter.parseDigits(text))
        }
    }

    @Test fun currency() {
        assertEquals("R$ 1.250,00", MoneyFormatter.format(125000))
        assertEquals("-R$ 0,01", MoneyFormatter.format(-1))
        assertEquals("-R$ 92.233.720.368.547.758,08", MoneyFormatter.format(Long.MIN_VALUE))
        assertEquals("R$ 92.233.720.368.547.758,07", MoneyFormatter.format(Long.MAX_VALUE))
    }

    @Test fun dates() {
        assertEquals("01/01/1970", DateFormatter.format(0))
        assertEquals("29/02/2028", DateFormatter.format(assertNotNull(DateFormatter.parse("29/02/2028"))))
        assertNull(DateFormatter.parse("29/02/2027"))
        assertNull(DateFormatter.parse("31/04/2027"))
    }
}
