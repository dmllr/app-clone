package com.eillance.appclone.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eillance.appclone.R
import com.eillance.appclone.clone.BadgeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateScreen(
    screen: Screen.Create, work: Work?, icons: IconSource, snackbar: SnackbarHostState,
    onEdit: (Draft) -> Unit, onCreate: () -> Unit, onHelp: () -> Unit, onBack: () -> Unit,
) {
    val draft = screen.draft
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.create_title)) }, navigationIcon = { BackButton(onBack) }) },
        bottomBar = {
            Button(
                onCreate, Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
                enabled = work == null,
            ) { Text(stringResource(R.string.create), Modifier.padding(vertical = 6.dp)) }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(screen.app.packageName, draft.badge, 72.dp, icons)
                OutlinedTextField(
                    draft.typedName ?: draft.proposedName, onValueChange = { onEdit(draft.copy(typedName = it)) }, Modifier.weight(1f),
                    label = { Text(stringResource(R.string.clone_name)) }, placeholder = { Text(draft.proposedName) }, singleLine = true,
                )
            }
            BadgeChoice(draft, onEdit)
            Text(stringResource(R.string.mode_title), style = MaterialTheme.typography.titleMedium)
            ModeCard(R.string.kind_profile, R.string.mode_profile_text, draft.mode == Mode.PROFILE, { onEdit(draft.copy(mode = Mode.PROFILE)) }) {
                if (draft.mode == Mode.PROFILE) GoogleSwitch(draft.hideGoogleServices) { onEdit(draft.copy(hideGoogleServices = it)) }
            }
            ModeCard(R.string.kind_separate, R.string.mode_separate_text, draft.mode == Mode.SEPARATE, { onEdit(draft.copy(mode = Mode.SEPARATE)) }) {
                if (draft.mode == Mode.SEPARATE) {
                    TextButton(onHelp, Modifier.padding(start = 42.dp, bottom = 8.dp)) { Text(stringResource(R.string.guide_open)) }
                }
            }
        }
        work?.let { WorkDialog(it) }
    }
}

@Composable
private fun BadgeChoice(draft: Draft, onEdit: (Draft) -> Unit) {
    val title = stringResource(R.string.badge)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                draft.typedBadge, onValueChange = { onEdit(draft.withBadge(it)) },
                Modifier.width(72.dp).semantics { contentDescription = title },
                textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center), singleLine = true,
                placeholder = { Text(draft.number.toString(), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
            )
            Text(stringResource(R.string.badge_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ColorChoice(draft.color) { onEdit(draft.copy(color = it)) }
    }
}

@Composable
private fun ColorChoice(selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (color in BadgeColors.all) {
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(Color(color)).clickable { onSelect(color) },
                contentAlignment = Alignment.Center,
            ) {
                if (color == selected) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = Color.White)
            }
        }
    }
}

@Composable
private fun ModeCard(title: Int, text: Int, selected: Boolean, onSelect: () -> Unit, extra: @Composable () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) colors.secondaryContainer else colors.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant),
    ) {
        Column {
            Row(Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onSelect).padding(16.dp)) {
                RadioButton(selected, onClick = null)
                Column(Modifier.padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            extra()
        }
    }
}

@Composable
private fun GoogleSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(start = 54.dp, end = 16.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.hide_google), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.hide_google_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onCheckedChange = null)
    }
}
