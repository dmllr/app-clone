package com.eillance.appclone.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eillance.appclone.R
import com.eillance.appclone.clone.Clone

/** Changes the name and badge of a clone that exists. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LookSheet(clone: Clone, icons: IconSource, onDismiss: () -> Unit, onSave: (Look) -> Unit) {
    val initial = Look(clone.name, clone.badge)
    var look by rememberSaveable(stateSaver = saver(initial)) { mutableStateOf(initial) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LookFields(clone.sourcePackage, look, icons) { look = it }
            if (clone is Clone.Separate) {
                Text(
                    stringResource(R.string.edit_look_separate),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button({ onSave(look) }, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = look.isChanged) {
                Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private fun saver(initial: Look): Saver<Look, Any> = listSaver(
    save = { listOf(it.color, it.typedBadge, it.typedName) },
    restore = { (color, badge, name) -> initial.copy(color = color as Int, typedBadge = badge as String, typedName = name as String?) },
)
