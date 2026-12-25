package com.eillance.appclone.probe

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets

/** Reports where its content begins. With the extra [STAY] it waits for the back key and reports how that arrived. */
class WindowActivity : Activity() {
    private var wasBackPressed = false
    private val stays get() = intent.getBooleanExtra(STAY, false)

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val content = View(this)
        setContentView(content)
        content.post {
            val location = IntArray(2).also(content::getLocationOnScreen)
            val statusBar = window.decorView.rootWindowInsets.getInsets(WindowInsets.Type.statusBars()).top
            Signals.send("window", "${location[1]} $statusBar")
            if (!stays) finish()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && stays) report("waiting-for-back.txt", "yes")
    }

    @Deprecated("From target 36 on, Android 16 calls it no more")
    override fun onBackPressed() {
        wasBackPressed = true
        finish()
    }

    override fun onDestroy() {
        if (stays) {
            val expected = Build.VERSION.SDK_INT < 36 || applicationInfo.targetSdkVersion < 36
            report("back.txt", "${if (wasBackPressed == expected) "OK" else "FAIL"} onBackPressed=$wasBackPressed")
        }
        super.onDestroy()
    }

    companion object {
        const val STAY = "stay"
    }
}
