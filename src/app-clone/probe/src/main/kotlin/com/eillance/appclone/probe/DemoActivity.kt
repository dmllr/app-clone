package com.eillance.appclone.probe

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Starts and stops each [DemoFeature]. The videos for Google Play show it in a profile. */
class DemoActivity : Activity() {
    private val buttons = HashMap<DemoFeature, Button>()
    private lateinit var status: TextView

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val space = (24 * resources.displayMetrics.density).toInt()
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(space, space, space, space)
        }
        status = TextView(this).apply { textSize = 22f; gravity = Gravity.CENTER; setPadding(0, 0, 0, space) }
        column.addView(status)
        for (feature in DemoFeature.entries) {
            val button = Button(this).apply { textSize = 18f; isAllCaps = false; setOnClickListener { toggle(feature) } }
            buttons[feature] = button
            column.addView(button, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        setContentView(column)
    }

    override fun onStart() {
        super.onStart()
        DemoService.onChange = ::show
        show()
    }

    override fun onStop() {
        DemoService.onChange = null
        super.onStop()
    }

    private fun show() {
        val state = DemoService.state
        status.text = state?.run { "${feature.running}\n$progress" } ?: "Nothing is running\n"
        for ((feature, button) in buttons) button.text = if (feature == state?.feature) "Stop" else feature.start
    }

    private fun toggle(feature: DemoFeature) {
        val missing = listOfNotNull(feature.permission, Manifest.permission.POST_NOTIFICATIONS.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU })
            .filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        when {
            DemoService.state?.feature == feature -> stopService(Intent(this, DemoService::class.java))
            missing.isEmpty() -> startForegroundService(DemoService.intent(this, feature))
            else -> requestPermissions(missing.toTypedArray(), feature.ordinal)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, results: IntArray) {
        val feature = DemoFeature.entries[requestCode]
        if (feature.permission == null || checkSelfPermission(feature.permission) == PackageManager.PERMISSION_GRANTED) {
            startForegroundService(DemoService.intent(this, feature))
        }
    }
}
