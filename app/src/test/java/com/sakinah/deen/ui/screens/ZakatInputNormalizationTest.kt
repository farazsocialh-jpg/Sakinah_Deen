package com.sakinah.deen.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class ZakatInputNormalizationTest {

    @Test
    fun typingIntoDefaultZeroFieldDoesNotKeepLeadingZeroes() {
        assertEquals("10000", stripLeadingZeros("010000"))
        assertEquals("1", stripLeadingZeros("01"))
        assertEquals("10000", stripLeadingZeros("00010000"))
    }

    @Test
    fun emptyAndSingleZeroStayClean() {
        assertEquals("", stripLeadingZeros(""))
        assertEquals("0", stripLeadingZeros("0"))
        assertEquals("0", stripLeadingZeros("000"))
    }

    @Test
    fun decimalsAndSignsArePreserved() {
        assertEquals("0.5", stripLeadingZeros("000.5"))
        assertEquals("12.30", stripLeadingZeros("012.30"))
        assertEquals("-0.5", stripLeadingZeros("-00.5"))
    }
}
