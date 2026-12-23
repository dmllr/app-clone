package com.eillance.appclone.ui

/** What the user has chosen for a clone that does not exist yet. */
data class Draft(val look: Look, val mode: Mode = Mode.PROFILE, val hideGoogleServices: Boolean = true)
