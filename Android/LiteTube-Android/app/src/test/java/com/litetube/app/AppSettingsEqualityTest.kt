package com.litetube.app

import com.litetube.app.data.prefs.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Every field of AppSettings must take part in equality, or StateFlow silently drops changes. */
class AppSettingsEqualityTest {
    @Test fun extrasFieldsTakePartInEquality() {
        val a = AppSettings()
        val b = AppSettings().apply { sbUserId = "abc" }
        assertNotEquals(a, b)
        assertEquals(a, AppSettings())
    }

    @Test fun constructorParametersTakePartInEquality() {
        val a = AppSettings()
        assertNotEquals(a, a.copy(theme = "made-up-theme"))
    }

    @Test fun extrasRoundTripThroughCopy() {
        val a = AppSettings()
        val b = a.copy(extras = a.extras.copy(sbUserId = "id", dlQuality = 1080))
        assertEquals("id", b.sbUserId)
        assertEquals(1080, b.dlQuality)
        assertNotEquals(a, b)
    }
}
