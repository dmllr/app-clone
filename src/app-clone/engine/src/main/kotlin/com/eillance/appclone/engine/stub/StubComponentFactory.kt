package com.eillance.appclone.engine.stub

import android.app.Activity
import android.app.AppComponentFactory
import android.app.Service
import android.content.ContentProvider
import android.content.Intent

/** Stubs exist in the manifest only; this gives each of them its class. */
class StubComponentFactory : AppComponentFactory() {

    /** Guests replace stub activities before this runs. One that arrives here has lost its guest. */
    override fun instantiateActivity(loader: ClassLoader, className: String, intent: Intent?): Activity =
        if (StubNames.slotOfClass(className) != null) LostActivity() else super.instantiateActivity(loader, className, intent)

    override fun instantiateService(loader: ClassLoader, className: String, intent: Intent?): Service = when {
        StubNames.isService(className) -> StubService()
        StubNames.isJob(className) -> StubJobService()
        else -> super.instantiateService(loader, className, intent)
    }

    override fun instantiateProvider(loader: ClassLoader, className: String): ContentProvider =
        if (StubNames.isProvider(className)) StubProvider() else super.instantiateProvider(loader, className)
}
