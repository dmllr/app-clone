package com.eillance.appclone.ui

import android.content.Context
import com.eillance.appclone.R
import com.eillance.appclone.clone.CloneException
import com.eillance.appclone.engine.host.ProfileLauncher

fun ProfileLauncher.Obstacle.message(context: Context, name: String): String = when (this) {
    ProfileLauncher.Obstacle.NOT_INSTALLED -> context.getString(R.string.error_obstacle_missing)
    ProfileLauncher.Obstacle.NO_LAUNCHER_ACTIVITY -> context.getString(R.string.error_obstacle_launcher)
    ProfileLauncher.Obstacle.ONLY_32_BIT -> context.getString(R.string.error_obstacle_32, name)
}

fun CloneException.message(context: Context, name: String): String = when (this) {
    is CloneException.Blocked -> obstacle.message(context, name)
    is CloneException.Cancelled -> context.getString(R.string.error_cancelled)
    is CloneException.Refused -> context.getString(R.string.error_install, reason)
    is CloneException.Storage -> context.getString(R.string.error_storage, detail)
    is CloneException.Unsupported -> context.getString(R.string.error_format, detail)
}
