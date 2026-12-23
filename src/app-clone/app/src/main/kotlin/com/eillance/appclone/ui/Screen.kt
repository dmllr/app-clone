package com.eillance.appclone.ui

sealed interface Screen {
    data object Home : Screen
    data object Picker : Screen
    data class Create(val app: InstalledApp, val draft: Draft) : Screen
}

enum class Mode { PROFILE, SEPARATE }
