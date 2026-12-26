package com.eillance.appclone.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall) },
                actions = {
                    IconButton(onClick = model::openPrivacyPolicy) { Icon(painterResource(R.drawable.ic_shield), stringResource(R.string.privacy_policy)) }
                },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = {
            // The empty screen has a button of its own.
            if (!state.clones.isNullOrEmpty()) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.new_clone)) },
                    // The button hides its text from accessibility services in favour of this.
                    icon = { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.new_clone)) },
                    onClick = model::pick,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val clones = state.clones ?: return@Scaffold
        if (clones.isEmpty()) {
            EmptyHome(onCreate = model::pick, Modifier.padding(padding))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 96.dp,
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
            AppIcon(clone.sourcePackage, clone.badge, 60.dp, icons)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(clone.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    KindLabel(clone)
                    CloneStatus(clone)
                }
            }
            IconButton(onClick = onMenu) { Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more, clone.name.isolated())) }
        }
    }
}

@Composable
fun KindLabel(clone: Clone) {
    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(
            stringResource(if (clone is Clone.InProfile) R.string.kind_profile else R.string.kind_separate),
            Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelMedium,
        )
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
private fun EmptyHome(onCreate: () -> Unit, modifier: Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 24.dp),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Twins()
        Spacer(Modifier.height(32.dp))
        Text(stringResource(R.string.home_empty_title), textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.home_empty_text), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        Button(onCreate, contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp)) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null)
            Text(stringResource(R.string.new_clone), Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** An app and its clone, which carries a badge. */
@Composable
private fun Twins() {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(width = 172.dp, height = 132.dp)) {
        Surface(Modifier.size(100.dp), MaterialTheme.shapes.large, colors.primaryContainer) {}
        Surface(
            Modifier.size(108.dp).align(Alignment.BottomEnd), MaterialTheme.shapes.large, colors.primary, border = BorderStroke(4.dp, colors.surface),
        ) {
            Box(Modifier.padding(18.dp), Alignment.BottomEnd) {
                Surface(Modifier.size(36.dp), CircleShape, colors.onPrimary) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.padding(6.dp), tint = colors.primary)
                }
            }
        }
    }
}
