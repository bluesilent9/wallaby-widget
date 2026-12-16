package com.guberdev.codexusage

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeResourcesTest {
    @Test
    fun `home widget label is plain Codex above the ring`() {
        val layout = File("src/main/res/layout/codex_usage_widget.xml").readText()
        val strings = File("src/main/res/values/strings.xml").readText()
        val label = layout.indexOf("android:text=\"@string/widget_heading\"")
        assertTrue(label >= 0 && label < layout.indexOf("@+id/widget_track"))
        assertTrue(strings.contains("<string name=\"widget_heading\">Codex</string>"))
    }

    @Test
    fun `app provides native night theme resources`() {
        val nightStyle = File("src/main/res/values-night/styles.xml").readText()
        assertTrue(nightStyle.contains("Theme.Material.NoActionBar"))
        assertTrue(nightStyle.contains("name=\"AppTheme\""))
    }
}
