package com.eillance.appclone.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
            ) { Text(stringResource(R.string.create), Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleMedium) }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Look(screen.app, draft, icons, onEdit)
            Text(stringResource(R.string.mode_title), Modifier.padding(start = 4.dp, top = 12.dp), style = MaterialTheme.typography.titleMedium)
            Column(Modifier.selectableGroup(), Arrangement.spacedBy(10.dp)) {
                ModeCard(
                    R.string.kind_profile, listOf(R.string.mode_profile_pro_ready, R.string.mode_profile_pro_updates), listOf(R.string.mode_profile_con_background),
                    draft.mode == Mode.PROFILE, { onEdit(draft.copy(mode = Mode.PROFILE)) },
                ) { GoogleSwitch(draft.hideGoogleServices) { onEdit(draft.copy(hideGoogleServices = it)) } }
                ModeCard(
                    R.string.kind_separate, listOf(R.string.mode_separate_pro_background),
                    listOf(R.string.mode_separate_con_space, R.string.mode_separate_con_signature),
                    draft.mode == Mode.SEPARATE, { onEdit(draft.copy(mode = Mode.SEPARATE)) },
                ) { TextButton(onHelp, Modifier.padding(start = 42.dp, bottom = 6.dp)) { Text(stringResource(R.string.guide_open)) } }
            }
        }
        work?.let { WorkDialog(it) }
    }
}

/** The clone as a launcher will show it, and what the user can change about that. */
@Composable
private fun Look(app: InstalledApp, draft: Draft, icons: IconSource, onEdit: (Draft) -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            AppIcon(app.packageName, draft.badge, 88.dp, icons)
            OutlinedTextField(
                draft.typedName ?: draft.proposedName, onValueChange = { onEdit(draft.copy(typedName = it)) }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.clone_name)) }, placeholder = { Text(draft.proposedName) }, singleLine = true,
            )
            BadgeText(draft, onEdit)
            ColorChoice(draft.color) { onEdit(draft.copy(color = it)) }
        }
    }
}

@Composable
private fun BadgeText(draft: Draft, onEdit: (Draft) -> Unit) {
    val title = stringResource(R.string.badge)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            draft.typedBadge, onValueChange = { onEdit(draft.withBadge(it)) },
            Modifier.width(72.dp).semantics { contentDescription = title },
            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center), singleLine = true,
            placeholder = { Text(draft.number.toString(), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.badge_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ColorChoice(selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup()) {
        for ((color, name) in BadgeColors.all.zip(COLOR_NAMES)) {
            val description = stringResource(name)
            Box(
                Modifier.weight(1f).height(48.dp).clip(CircleShape)
                    .selectable(color == selected, role = Role.RadioButton) { onSelect(color) }
                    .semantics { contentDescription = description },
                Alignment.Center,
            ) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(Color(color)), Alignment.Center) {
                    if (color == selected) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = Color.White)
                }
            }
        }
    }
}

/** In the order of [BadgeColors.all]. */
private val COLOR_NAMES = listOf(
    R.string.color_red, R.string.color_orange, R.string.color_green, R.string.color_teal, R.string.color_blue, R.string.color_purple, R.string.color_gray,
)

/** [extra] shows only while the mode is [selected]. */
@Composable
private fun ModeCard(
    title: Int, pros: List<Int>, cons: List<Int>, selected: Boolean, onSelect: () -> Unit, extra: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) colors.secondaryContainer else colors.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant),
    ) {
        Column(Modifier.animateContentSize()) {
            Row(Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onSelect).padding(16.dp)) {
                RadioButton(selected, onClick = null)
                Column(Modifier.padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                    pros.forEach { Trait(R.drawable.ic_check, colors.primary, it) }
                    cons.forEach { Trait(R.drawable.ic_minus, colors.onSurfaceVariant, it) }
                }
            }
            if (selected) extra()
        }
    }
}

@Composable
private fun Trait(icon: Int, tint: Color, text: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(painterResource(icon), contentDescription = null, Modifier.padding(top = 1.dp).size(18.dp), tint = tint)
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
