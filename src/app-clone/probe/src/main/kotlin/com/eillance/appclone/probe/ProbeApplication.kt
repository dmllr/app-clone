package com.eillance.appclone.probe

import android.app.Application

class ProbeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        created++
    }

    companion object {
        var created = 0
    }
}
