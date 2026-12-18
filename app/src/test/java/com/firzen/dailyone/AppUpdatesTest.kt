package com.firzen.dailyone

import org.junit.Assert.*
import org.junit.Test

class AppUpdatesTest {
    @Test fun comparesNumericVersions() {
        assertTrue(newerVersion("v0.10.0", "0.9.4"))
        assertTrue(newerVersion("1.0", "0.9.4"))
        assertFalse(newerVersion("v0.9.4", "0.9.4"))
        assertFalse(newerVersion("0.9.4.0", "0.9.4"))
        assertFalse(newerVersion("0.9.3", "0.9.4"))
        assertFalse(newerVersion("1.0-beta", "0.9.4"))
        assertFalse(newerVersion("invalid", "0.9.4"))
    }
}
