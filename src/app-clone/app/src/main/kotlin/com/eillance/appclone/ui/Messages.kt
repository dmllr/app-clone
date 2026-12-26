package com.eillance.appclone.ui

import android.content.Context
import android.text.BidiFormatter
import com.eillance.appclone.R
import com.eillance.appclone.clone.CloneException
import com.eillance.appclone.engine.host.ProfileLauncher

/** Keeps a name in one piece, brackets and numbers included, inside a sentence that runs in the other direction. */
fun String.isolated(): String = BidiFormatter.getInstance().unicodeWrap(this)

fun ProfileLauncher.Obstacle.message(context: Context, name: String): String = when (this) {
    ProfileLauncher.Obstacle.NOT_INSTALLED -> context.getString(R.string.error_obstacle_missing)
    ProfileLauncher.Obstacle.NO_LAUNCHER_ACTIVITY -> context.getString(R.string.error_obstacle_launcher)
    ProfileLauncher.Obstacle.ONLY_32_BIT -> context.getString(R.string.error_obstacle_32, name.isolated())
    ProfileLauncher.Obstacle.REFUSES_CONTAINERS -> context.getString(R.string.error_obstacle_refuses, name.isolated())
}

fun CloneException.message(context: Context, name: String): String = when (this) {
    is CloneException.Blocked -> obstacle.message(context, name)
    is CloneException.Cancelled -> context.getString(R.string.error_cancelled)
    is CloneException.Refused -> context.getString(R.string.error_install, reason.isolated())
    is CloneException.Storage -> context.getString(R.string.error_storage, detail.isolated())
    is CloneException.Unsupported -> context.getString(R.string.error_format, detail.isolated())
}
