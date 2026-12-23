package com.eillance.appclone.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember

/** Chooses the screen. Screens get state and callbacks only. */
@Composable
fun AppCloneUi(model: MainViewModel) {
    val state by model.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            model.messageShown()
        }
    }
    BackHandler(enabled = state.screen != Screen.Home) { if (state.work == null) model.back() }

    AnimatedContent(
        targetState = state.screen,
        contentKey = { it::class },
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "screen",
    ) { screen ->
        when (screen) {
            Screen.Home -> HomeScreen(state, model, snackbar)
            Screen.Picker -> PickerScreen(state.apps, model::icon, onChoose = model::choose, onBack = model::back)
            is Screen.Create -> CreateScreen(
                screen, state.work, model::icon, snackbar, onEdit = model::edit, onCreate = model::create, onHelp = model::openGuide, onBack = model::back,
            )
        }
    }
    state.guide?.let { InstallGuideSheet(it, onContinue = model::continueFromGuide, onDismiss = model::dismissGuide) }
}
