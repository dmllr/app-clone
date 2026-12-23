package com.eillance.appclone.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eillance.appclone.R

/**
 * Explains the questions of Android and Play Protect, before an installation or after it [wasStopped].
 * [onContinue] installs; without it the guide is only read.
 */
data class InstallGuide(val needsPermission: Boolean, val wasStopped: Boolean, val onContinue: (() -> Unit)?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstallGuideSheet(guide: InstallGuide, onContinue: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(if (guide.wasStopped) R.string.guide_stopped_title else R.string.guide_title), style = MaterialTheme.typography.headlineSmall)
                    Text(
                        stringResource(if (guide.wasStopped) R.string.guide_stopped_text else R.string.guide_text),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (guide.needsPermission) Step(R.drawable.ic_settings, R.string.guide_source_title, R.string.guide_source_text, R.string.guide_source_action)
                Step(R.drawable.ic_shield, R.string.guide_scan_title, R.string.guide_scan_text, R.string.guide_scan_action)
                Step(R.drawable.ic_warning, R.string.guide_unsafe_title, R.string.guide_unsafe_text, R.string.guide_unsafe_action)
                Text(stringResource(R.string.guide_harmful), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (guide.onContinue != null) TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
                Button(onContinue) {
                    Text(
                        stringResource(
                            when {
                                guide.onContinue == null -> R.string.guide_close
                                guide.wasStopped -> R.string.guide_retry
                                else -> R.string.guide_continue
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun Step(@DrawableRes icon: Int, @StringRes title: Int, @StringRes text: Int, @StringRes action: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(Modifier.size(40.dp), CircleShape, MaterialTheme.colorScheme.secondaryContainer) {
            Box(contentAlignment = Alignment.Center) { Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp)) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(action), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}
