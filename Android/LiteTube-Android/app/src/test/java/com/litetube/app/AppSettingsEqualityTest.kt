package com.litetube.app

import com.litetube.app.data.prefs.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** AppSettings has 339 fields; equality must cover every one or StateFlow silently drops changes. */
class AppSettingsEqualityTest {
    @Test fun bodyPropertiesTakePartInEquality() {
        val a = AppSettings()
        val b = AppSettings().apply { sbUserId = "abc" }
        assertNotEquals(a, b)
        assertEquals(a, AppSettings())
    }

    @Test fun constructorParametersTakePartInEquality() {
        val a = AppSettings()
        assertNotEquals(a, a.copy(theme = "made-up-theme"))
    }

    @Test fun everyFieldIsCompared() {
        val declared = AppSettings::class.java.declaredFields
            .filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) && !it.name.endsWith("\$delegate") }
        val delegate = AppSettings::class.java.getDeclaredField("equalityFields\$delegate").apply { isAccessible = true }
        val compared = (delegate.get(AppSettings()) as Lazy<*>).value as List<*>
        assertEquals(declared.size, compared.size)
    }
}
