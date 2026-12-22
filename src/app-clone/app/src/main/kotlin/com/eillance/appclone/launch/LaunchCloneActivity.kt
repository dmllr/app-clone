package com.eillance.appclone.launch

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.eillance.appclone.R
import com.eillance.appclone.engine.Profile
import com.eillance.appclone.engine.ProfileStore
import com.eillance.appclone.engine.host.ProfileLauncher
import com.eillance.appclone.ui.message

/** Opens a profile for a home screen shortcut or a drawer app. */
class LaunchCloneActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val profile = intent.getStringExtra(EXTRA_PROFILE)?.toIntOrNull()?.let(ProfileStore(this)::find)
        if (profile == null || profile.token != intent.getStringExtra(EXTRA_TOKEN)) {
            Toast.makeText(this, R.string.error_profile_gone, Toast.LENGTH_LONG).show()
        } else {
            ProfileLauncher(this).launch(profile)?.let { Toast.makeText(this, it.message(this, profile.name), Toast.LENGTH_LONG).show() }
        }
        finish()
    }

    companion object {
        private const val ACTION = "com.eillance.appclone.LAUNCH"
        private const val EXTRA_PROFILE = "appclone.profile"
        private const val EXTRA_TOKEN = "appclone.token"

        fun intent(context: Context, profile: Profile): Intent = Intent(ACTION).setClass(context, LaunchCloneActivity::class.java)
            .putExtra(EXTRA_PROFILE, profile.id.toString())
            .putExtra(EXTRA_TOKEN, profile.token)
    }
}
