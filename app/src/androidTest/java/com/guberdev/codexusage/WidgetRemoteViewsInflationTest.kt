package com.guberdev.codexusage

import android.widget.RemoteViews
import android.widget.TextView
import android.graphics.Color
import org.junit.Assert.assertTrue
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WidgetRemoteViewsInflationTest {
    @Test
    fun testWidgetRemoteViewsInflateOnBackgroundThread() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val remoteViews = RemoteViews(context.packageName, R.layout.codex_usage_widget)
        val inflatedView = AtomicReference<android.view.View?>()
        val failure = AtomicReference<Throwable?>()
        val inflater = Thread {
            try {
                inflatedView.set(remoteViews.apply(context, null))
            } catch (error: Throwable) {
                failure.set(error)
            }
        }

        inflater.start()
        inflater.join(10_000)

        assertFalse("RemoteViews inflation timed out", inflater.isAlive)
        assertNull("RemoteViews failed to inflate: ${failure.get()}", failure.get())
        assertNotNull(inflatedView.get())
        val widget = inflatedView.get()!!
        val title = widget.findViewById<TextView>(R.id.widget_title)
        val ring = widget.findViewById<android.view.View>(R.id.widget_track)
        val spec = android.view.View.MeasureSpec.makeMeasureSpec(300, android.view.View.MeasureSpec.EXACTLY)
        widget.measure(spec, spec)
        widget.layout(0, 0, 300, 300)
        assertEquals("Codex", title.text.toString())
        assertTrue(title.bottom <= (ring.parent as android.view.View).top)
    }
    @Test
    fun testGradientIsFixedAndReverseStartsRed() {
        val forward = ReserveRing.bitmap(ReserveDisplay("+2", 50, RingMode.BANKED, "test"))
        val reverse = ReserveRing.bitmap(ReserveDisplay("-50%", -50, RingMode.RESERVE, "test"))
        // Both arcs start at 12 o’clock but use opposite sides of the seam.
        val green = forward.getPixel(172, 23)
        val red = reverse.getPixel(140, 23)
        assertTrue(Color.green(green) > Color.red(green))
        assertTrue(Color.red(red) > Color.green(red))
        // The reverse arc does not paint the right side of the track.
        assertTrue(Color.alpha(forward.getPixel(290, 156)) > Color.alpha(reverse.getPixel(290, 156)))
    }
}
