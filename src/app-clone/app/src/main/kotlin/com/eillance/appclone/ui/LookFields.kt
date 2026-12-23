package com.eillance.appclone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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

/** The clone as a launcher will show it, and what the user can change about that. */
@Composable
fun LookFields(sourcePackage: String, look: Look, icons: IconSource, modifier: Modifier = Modifier, onEdit: (Look) -> Unit) {
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        AppIcon(sourcePackage, look.badge, 88.dp, icons)
        OutlinedTextField(
            look.typedName ?: look.proposedName, onValueChange = { onEdit(look.copy(typedName = it)) }, Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.clone_name)) }, placeholder = { Text(look.proposedName) }, singleLine = true,
        )
        BadgeText(look.typedBadge, placeholder = look.initialBadge.text) { onEdit(look.withBadge(it)) }
        BadgeColor(look.color) { onEdit(look.copy(color = it)) }
    }
}

/** [placeholder] is the badge that applies while [text] is empty. */
@Composable
private fun BadgeText(text: String, placeholder: String, onChange: (String) -> Unit) {
    val title = stringResource(R.string.badge)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            text, onChange,
            Modifier.width(72.dp).semantics { contentDescription = title },
            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center), singleLine = true,
            placeholder = { Text(placeholder, Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.badge_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BadgeColor(selected: Int, onSelect: (Int) -> Unit) {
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
