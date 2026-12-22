package com.eillance.appclone.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eillance.appclone.R
import com.eillance.appclone.clone.Clone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(state: UiState, model: MainViewModel, snackbar: SnackbarHostState) {
    var menuKey by rememberSaveable { mutableStateOf<String?>(null) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = { LargeTopAppBar(title = { Text(stringResource(R.string.app_name)) }, scrollBehavior = scroll) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text(stringResource(R.string.new_clone)) },
                // The button hides its text from accessibility services in favour of this.
                icon = { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.new_clone)) },
                onClick = model::pick,
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val clones = state.clones ?: return@Scaffold
        if (clones.isEmpty()) {
            EmptyHome(Modifier.padding(padding))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(clones, key = { it.key }) { clone ->
                    CloneCard(clone, model::icon, onOpen = { model.open(clone) }, onMenu = { menuKey = clone.key }, Modifier.animateItem())
                }
            }
        }
        clones.firstOrNull { it.key == menuKey }?.let { CloneMenu(it, model, onDismiss = { menuKey = null }) }
        state.ready?.let { ReadySheet(it, model, onDismiss = model::dismissReady) }
        state.work?.let { WorkDialog(it) }
    }
}

@Composable
private fun CloneCard(clone: Clone, icons: IconSource, onOpen: () -> Unit, onMenu: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(Modifier.padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(clone.sourcePackage, clone.badge, 56.dp, icons)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(clone.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(if (clone is Clone.InProfile) R.string.kind_profile else R.string.kind_separate),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CloneStatus(clone)
                }
            }
            IconButton(onClick = onMenu) { Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more, clone.name)) }
        }
    }
}

@Composable
private fun CloneStatus(clone: Clone) {
    val text = when {
        clone is Clone.InProfile && clone.isRunning -> R.string.running
        clone is Clone.Separate && clone.newVersion != null -> R.string.update_available
        else -> return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(Modifier.size(7.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primary) {}
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun EmptyHome(modifier: Modifier) {
    Box(modifier.fillMaxSize().padding(horizontal = 40.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primary) {
                Icon(
                    painterResource(R.drawable.ic_launcher_monochrome), contentDescription = null,
                    Modifier.size(112.dp), tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.home_empty_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.home_empty_text), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(96.dp))
        }
    }
}
