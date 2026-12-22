package com.eillance.appclone.ui

sealed interface Screen {
    data object Home : Screen
    data object Picker : Screen
    data class Create(val app: InstalledApp, val draft: Draft) : Screen
}

enum class Mode { PROFILE, SEPARATE }

/** What the user has chosen for a clone that does not exist yet. */
data class Draft(
    val name: String,
    val number: Int,
    val color: Int,
    val mode: Mode = Mode.PROFILE,
    val hideGoogleServices: Boolean = true,
)
