package com.eillance.appclone.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eillance.appclone.BuildConfig
import com.eillance.appclone.R
import com.eillance.appclone.clone.Clone

private enum class Question { LOOK, CLEAR, DELETE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloneMenu(clone: Clone, model: MainViewModel, onDismiss: () -> Unit) {
    var question by rememberSaveable { mutableStateOf<Question?>(null) }
    fun act(action: () -> Unit) {
        onDismiss()
        action()
    }
    when (question) {
        Question.LOOK -> LookSheet(clone, model::icon, onDismiss) { look -> act { model.changeLook(clone, look) } }
        Question.CLEAR -> ConfirmDialog(stringResource(R.string.clear_data_question, clone.name.isolated()), stringResource(R.string.clear_data), onDismiss) {
            act { model.clearData(clone as Clone.InProfile) }
        }
        Question.DELETE -> ConfirmDialog(stringResource(R.string.delete_question, clone.name.isolated()), stringResource(R.string.delete), onDismiss) {
            act { model.delete(clone) }
        }
        null -> ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(Modifier.padding(horizontal = 4.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                    AppIcon(clone.sourcePackage, clone.badge, 60.dp, model::icon)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(clone.name, style = MaterialTheme.typography.titleLarge)
                        KindLabel(clone)
                    }
                }
                when (clone) {
                    is Clone.InProfile -> ProfileActions(clone, model, ::act) { question = it }
                    is Clone.Separate -> SeparateActions(clone, model, ::act) { question = it }
                }
            }
        }
    }
}

@Composable
private fun ProfileActions(clone: Clone.InProfile, model: MainViewModel, act: (() -> Unit) -> Unit, ask: (Question) -> Unit) {
    Group {
        Action(R.drawable.ic_open, stringResource(R.string.open)) { act { model.open(clone) } }
        if (clone.isRunning) Action(R.drawable.ic_stop, stringResource(R.string.stop)) { act { model.stop(clone) } }
    }
    Group { LaunchEntryActions(clone, model, act) }
    Group {
        Action(R.drawable.ic_edit, stringResource(R.string.edit_look)) { ask(Question.LOOK) }
        Action(R.drawable.ic_erase, stringResource(R.string.clear_data)) { ask(Question.CLEAR) }
        Action(R.drawable.ic_delete, stringResource(R.string.delete), destructive = true) { ask(Question.DELETE) }
    }
}

@Composable
private fun SeparateActions(clone: Clone.Separate, model: MainViewModel, act: (() -> Unit) -> Unit, ask: (Question) -> Unit) {
    Group {
        Action(R.drawable.ic_open, stringResource(R.string.open)) { act { model.open(clone) } }
        clone.newVersion?.let { version ->
            Action(R.drawable.ic_update, stringResource(R.string.update, version.isolated())) { act { model.update(clone) } }
        }
    }
    Group {
        Action(R.drawable.ic_edit, stringResource(R.string.edit_look)) { ask(Question.LOOK) }
        // Android asks for confirmation itself.
        Action(R.drawable.ic_delete, stringResource(R.string.uninstall), destructive = true) { act { model.delete(clone) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadySheet(clone: Clone, model: MainViewModel, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppIcon(clone.sourcePackage, clone.badge, 104.dp, model::icon)
            Text(stringResource(R.string.ready_title, clone.name.isolated()), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Button(
                onClick = {
                    onDismiss()
                    model.open(clone)
                },
                Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.open), style = MaterialTheme.typography.titleMedium) }
            if (clone is Clone.InProfile) {
                Group {
                    LaunchEntryActions(clone, model) { action ->
                        onDismiss()
                        action()
                    }
                }
            }
        }
    }
}

@Composable
private fun LaunchEntryActions(clone: Clone.InProfile, model: MainViewModel, act: (() -> Unit) -> Unit) {
    Action(R.drawable.ic_home, stringResource(R.string.add_home)) { act { model.addToHome(clone) } }
    val detail = if (BuildConfig.INSTALLS_APPS) R.string.add_drawer_text else R.string.unavailable_play
    Action(R.drawable.ic_drawer, stringResource(R.string.add_drawer), stringResource(detail), enabled = BuildConfig.INSTALLS_APPS) {
        act { model.addToDrawer(clone) }
    }
}
