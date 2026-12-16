package com.sleeppause.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class UtilTest {
    @Test
    fun formatsZero() {
        assertEquals("00:00", formatDuration(0L))
    }

    @Test
    fun formatsNegativeAsZero() {
        assertEquals("00:00", formatDuration(-5_000L))
    }

    @Test
    fun formatsMinutesAndSeconds() {
        assertEquals("01:30", formatDuration(90_000L))
        assertEquals("59:59", formatDuration(3_599_000L))
    }

    @Test
    fun formatsHours() {
        assertEquals("1:00:05", formatDuration(3_605_000L))
    }
}
