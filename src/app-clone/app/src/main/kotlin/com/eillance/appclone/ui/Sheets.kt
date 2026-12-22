package com.eillance.appclone.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eillance.appclone.R
import com.eillance.appclone.clone.Clone

private enum class Question { RENAME, CLEAR, DELETE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloneMenu(clone: Clone, model: MainViewModel, onDismiss: () -> Unit) {
    var question by remember { mutableStateOf<Question?>(null) }
    fun act(action: () -> Unit) {
        onDismiss()
        action()
    }
    when (question) {
        Question.RENAME -> RenameDialog(clone.name, onDismiss) { name -> act { model.rename(clone as Clone.InProfile, name) } }
        Question.CLEAR -> ConfirmDialog(stringResource(R.string.clear_data_question, clone.name), stringResource(R.string.clear_data), onDismiss) {
            act { model.clearData(clone as Clone.InProfile) }
        }
        Question.DELETE -> ConfirmDialog(stringResource(R.string.delete_question, clone.name), stringResource(R.string.delete), onDismiss) {
            act { model.delete(clone) }
        }
        null -> ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(clone.sourcePackage, clone.badge, 48.dp, model::icon)
                Text(clone.name, Modifier.padding(start = 16.dp), style = MaterialTheme.typography.titleLarge)
            }
            Column(Modifier.padding(bottom = 16.dp)) {
                Action(R.drawable.ic_open, stringResource(R.string.open)) { act { model.open(clone) } }
                when (clone) {
                    is Clone.InProfile -> {
                        LaunchEntryActions(clone, model, ::act)
                        if (clone.isRunning) Action(R.drawable.ic_stop, stringResource(R.string.stop)) { act { model.stop(clone) } }
                        Action(R.drawable.ic_edit, stringResource(R.string.rename)) { question = Question.RENAME }
                        Action(R.drawable.ic_clear, stringResource(R.string.clear_data)) { question = Question.CLEAR }
                        Action(R.drawable.ic_clear, stringResource(R.string.delete), destructive = true) { question = Question.DELETE }
                    }
                    is Clone.Separate -> {
                        clone.newVersion?.let { version ->
                            Action(R.drawable.ic_update, stringResource(R.string.update, version)) { act { model.update(clone) } }
                        }
                        // Android asks for confirmation itself.
                        Action(R.drawable.ic_clear, stringResource(R.string.uninstall), destructive = true) { act { model.delete(clone) } }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadySheet(clone: Clone, model: MainViewModel, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppIcon(clone.sourcePackage, clone.badge, 88.dp, model::icon)
            Text(stringResource(R.string.ready_title, clone.name), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Button(
                onClick = {
                    onDismiss()
                    model.open(clone)
                },
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            ) { Text(stringResource(R.string.open)) }
            if (clone is Clone.InProfile) {
                Column {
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
    Action(R.drawable.ic_drawer, stringResource(R.string.add_drawer), stringResource(R.string.add_drawer_text)) { act { model.addToDrawer(clone) } }
}

@Composable
private fun Action(@DrawableRes icon: Int, text: String, detail: String? = null, destructive: Boolean = false, onClick: () -> Unit) {
    val color: Color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(24.dp), tint = color)
        Column {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = color)
            detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
