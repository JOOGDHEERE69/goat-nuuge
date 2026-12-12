package com.xawile.goatnuuge.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumbersTest {
    @Test fun exchanger_allAcceptedForms() {
        for (input in listOf("0657250000", "252657250000", "+252657250000", "657250000", "065 725 0000", "+252-65-725-0000")) {
            assertEquals(input, "657250000", Numbers.normalizeExchanger(input))
        }
    }

    @Test fun exchanger_rejected() {
        for (input in listOf("", "65725000", "6572500001", "000000000", "253657250000", "abc")) {
            assertNull(input, Numbers.normalizeExchanger(input))
        }
    }

    @Test fun amount() {
        assertEquals(22_000L, Numbers.parseAmount("22,000"))
        assertEquals(1L, Numbers.parseAmount("1"))
        assertNull(Numbers.parseAmount("0"))
        assertNull(Numbers.parseAmount(""))
        assertNull(Numbers.parseAmount("1234567890123"))
    }

    @Test fun thousands() {
        assertEquals("0", Numbers.formatThousands(0))
        assertEquals("999", Numbers.formatThousands(999))
        assertEquals("1,000", Numbers.formatThousands(1000))
        assertEquals("22,000", Numbers.formatThousands(22000))
        assertEquals("1,234,567", Numbers.formatThousands(1234567))
    }

    @Test fun code() = assertEquals("*119*657250000*22000#", Numbers.exchangeCode("657250000", 22000))
}
