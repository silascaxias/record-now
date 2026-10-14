package com.silas.screenrecorder.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeModeTest {

    @Test
    fun `following the system uses whatever the system is`() {
        assertEquals(true, ThemeMode.System.isDark(systemIsDark = true))
        assertEquals(false, ThemeMode.System.isDark(systemIsDark = false))
    }

    @Test
    fun `an explicit choice ignores the system`() {
        assertEquals(false, ThemeMode.Light.isDark(systemIsDark = true))
        assertEquals(true, ThemeMode.Dark.isDark(systemIsDark = false))
    }
}
