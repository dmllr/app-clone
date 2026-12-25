package com.eillance.appclone.engine.guest

import android.content.Context
import android.content.res.Configuration
import android.graphics.Insets
import android.graphics.Rect
import android.os.Build
import android.view.WindowInsets
import android.view.WindowManager
import com.eillance.appclone.engine.reflect.call
import com.eillance.appclone.engine.reflect.read

/**
 * The size of the screen the way the guest's target SDK expects it. Before 35 a configuration leaves out the system bars,
 * and its app bounds, from which display metrics come, the navigation bar; from 35 on both cover the whole window. The
 * system server decides by the host's target (`INSETS_DECOUPLED_CONFIGURATION_ENFORCED`).
 */
internal class GuestScreen(private val host: Context, targetSdk: Int) {
    private class Bars(val all: Insets, val navigation: Insets)

    private val leavesOutBars = targetSdk < Build.VERSION_CODES.VANILLA_ICE_CREAM

    /** By the bounds of the display, which differ between its orientations. */
    private val knownBars = HashMap<Rect, Bars>()

    val isActive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
        leavesOutBars != (host.applicationInfo.targetSdkVersion < Build.VERSION_CODES.VANILLA_ICE_CREAM)

    /** Starts from the bounds of the window, which are the same for all targets, so it may see a configuration twice. */
    fun translate(configuration: Configuration) {
        if (!isActive) return
        val window = checkNotNull(configuration.read("windowConfiguration"))
        val bounds = window.call("getBounds") as Rect
        if (bounds.isEmpty) return
        val display = window.call("getMaxBounds") as Rect
        val bars = if (leavesOutBars) bars(configuration, display).also { synchronized(knownBars) { knownBars[Rect(display)] = it } } else null
        if (window.call("getAppBounds") != null) window.call("setAppBounds", bounds.without(bars?.navigation, display))
        resize(configuration, bounds.without(bars?.all, display))
    }

    /** Whether [configuration] needs no translation. Asks nothing of the system, because it runs for every message. */
    fun isTranslated(configuration: Configuration): Boolean {
        if (!isActive) return true
        val window = checkNotNull(configuration.read("windowConfiguration"))
        val bounds = window.call("getBounds") as Rect
        val appBounds = window.call("getAppBounds") as Rect?
        if (bounds.isEmpty || appBounds == null) return true
        val display = window.call("getMaxBounds") as Rect
        val bars = if (leavesOutBars) synchronized(knownBars) { knownBars[display] } ?: return false else null
        return appBounds == bounds.without(bars?.navigation, display)
    }

    private fun resize(configuration: Configuration, area: Rect) {
        // A change of a single activity can leave out what it does not change.
        if (configuration.screenWidthDp == Configuration.SCREEN_WIDTH_DP_UNDEFINED) return
        val densityDpi = configuration.densityDpi.takeIf { it != Configuration.DENSITY_DPI_UNDEFINED } ?: host.resources.configuration.densityDpi
        fun dp(pixels: Int) = (pixels * BASELINE_DPI / densityDpi + 0.5f).toInt()
        configuration.screenWidthDp = dp(area.width())
        configuration.screenHeightDp = dp(area.height())
        configuration.orientation =
            if (configuration.screenWidthDp <= configuration.screenHeightDp) Configuration.ORIENTATION_PORTRAIT else Configuration.ORIENTATION_LANDSCAPE
    }

    /**
     * While the display turns, and for a while after, the system still has the navigation bar where it was, which can be
     * outside of the new bounds. It is then found in the old ones, and taken to be at the bottom.
     */
    private fun bars(configuration: Configuration, display: Rect): Bars {
        val insets = insets(configuration, display)
        val navigation = insets.navigationBar.takeIf { it != Insets.NONE }
            ?: insets(configuration, Rect(display.top, display.left, display.bottom, display.right)).navigationBar
                .let { Insets.of(0, 0, 0, maxOf(it.left, it.right, it.bottom)) }
        val always = Insets.max(insets.getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout()), navigation)
        return Bars(Insets.max(insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()), always), always)
    }

    private val WindowInsets.navigationBar get() = getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())

    /** What the system's bars would cover of a display with these [bounds]. */
    private fun insets(configuration: Configuration, bounds: Rect): WindowInsets {
        val turned = Configuration(configuration).apply { checkNotNull(read("windowConfiguration")).call("setMaxBounds", bounds) }
        return host.createConfigurationContext(turned).getSystemService(WindowManager::class.java).maximumWindowMetrics.windowInsets
    }

    /** The part of a window that bars at the edges of the [display] leave. */
    private fun Rect.without(bars: Insets?, display: Rect): Rect {
        val free = Rect(this)
        if (bars != null) {
            free.intersect(display.left + bars.left, display.top + bars.top, display.right - bars.right, display.bottom - bars.bottom)
        }
        return free
    }

    private companion object {
        const val BASELINE_DPI = 160f
    }
}
