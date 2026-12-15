package com.sweep.cleaner.ui

import androidx.compose.foundation.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.sweep.cleaner.data.TrashItem
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sweep.cleaner.data.ClutterCategory
import com.sweep.cleaner.data.ClutterFile
import com.sweep.cleaner.viewmodel.CleanerUiState
import com.sweep.cleaner.viewmodel.CleanerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SweepApp(
    viewModel: CleanerViewModel,
    hasStoragePermission: Boolean,
    onRequestPermission: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var currentTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(hasStoragePermission) {
        if (hasStoragePermission) viewModel.scanNow()
    }

    val host = remember { SnackbarHostState() }
    LaunchedEffect(state.notice) {
        state.notice?.let {
            host.showSnackbar(it)
            viewModel.dismiss()
        }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(host) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = when (currentTab) {
                                0 -> "Sweep"
                                1 -> "Review files"
                                2 -> "Cleanup Rules"
                                else -> "Sweep Trash"
                            },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 19.sp
                        )
                    }
                },
                actions = {
                    TextButton(enabled = hasStoragePermission && !state.isScanning, onClick = { viewModel.scanNow() }) {
                        Text("Scan")
                    }
                }
            )
        },
        bottomBar = {
            if (hasStoragePermission) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    icon = { Icon(Icons.Outlined.Storage, null) },
                    label = { Text("Overview") }
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.Outlined.Layers, null) },
                    label = { Text("Review") }
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.Outlined.Tune, null) },
                    label = { Text("Rules") }
                )
                NavigationBarItem(
                    selected = currentTab == 3,
                    onClick = { currentTab = 3 },
                    icon = { Icon(Icons.Outlined.DeleteOutline, null) },
                    label = { Text("Trash") }
                )
            }
        }
    ) { padding ->
        if (!hasStoragePermission) {
            PermissionGate(
                modifier = Modifier.padding(padding).fillMaxSize(),
                onGrant = onRequestPermission
            )
        } else {
            Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                if (state.isScanning) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Text("Checking storage…", Modifier.padding(16.dp))
                    }
                } else when (currentTab) {
                    0 -> OverviewScreen(
                        state = state,
                        onOpenCategory = { cat ->
                            viewModel.setFilter(cat)
                            currentTab = 1
                        }
                    )
                    1 -> ReviewScreen(state = state, viewModel = viewModel)
                    2 -> RulesScreen(state = state, viewModel = viewModel)
                    3 -> TrashScreen(state = state, viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun PermissionGate(modifier: Modifier, onGrant: () -> Unit) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start
    ) {
        Text("All files access needed", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Sweep needs broad storage access to review Downloads, Documents, screenshots and WhatsApp images and documents. Scans run locally. Only files you select and confirm move to Trash.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onGrant, shape = RoundedCornerShape(12.dp)) {
            Text("Grant All Files Access")
        }
    }
}

@Composable
private fun OverviewScreen(state: CleanerUiState, onOpenCategory: (ClutterCategory?) -> Unit) {
    val totalReclaimable = state.files.sumOf { it.sizeBytes }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("${formatBytes(state.overview.freeBytes)} free of ${formatBytes(state.overview.totalBytes)}")
                    LinearProgressIndicator(
                        progress = { state.overview.usedBytes.toFloat() / state.overview.totalBytes.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)
                    )
                    Text("FOR REVIEW", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(formatBytes(totalReclaimable), fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                    Text("${state.files.size} suggestions · Nothing selected automatically", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onOpenCategory(null) },
                        shape = RoundedCornerShape(12.dp),
                        enabled = state.files.isNotEmpty()
                    ) {
                        Text("Review all")
                    }
                }
            }
        }

        val categories = listOf(
            Triple(ClutterCategory.APK, "Installed app packages", state.files.filter { it.category == ClutterCategory.APK }),
            Triple(ClutterCategory.PDF, "Older or duplicate PDFs", state.files.filter { it.category == ClutterCategory.PDF }),
            Triple(ClutterCategory.PHOTO, "Screenshots & duplicate images", state.files.filter { it.category == ClutterCategory.PHOTO }),
            Triple(ClutterCategory.DUPLICATE, "Duplicates in the groups above", state.files.filter { it.isDuplicate })
        )

        items(categories) { (cat, title, list) ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().clickable { onOpenCategory(cat) }
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, fontWeight = FontWeight.Medium)
                        Text("${list.size} files", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(formatBytes(list.sumOf { it.sizeBytes }), fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

private fun byType(files: List<ClutterFile>) = files.groupBy {
    when (val type = it.file.extension.uppercase()) {
        "APK" -> "APK installers"
        "PDF" -> "PDF documents"
        "JPG", "JPEG" -> "JPEG images"
        else -> "$type images"
    }
}.toSortedMap()

@Composable
private fun TypeHeader(title: String, files: List<ClutterFile>, selection: Set<String>? = null,
                       onSelect: (Boolean) -> Unit = {}) {
    val count = selection?.let { ids -> files.count { it.id in ids } }
    val size = remember(files) { formatBytes(files.sumOf { it.sizeBytes }) }
    Column {
        HorizontalDivider(Modifier.padding(vertical = 6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(if (count == null) "${files.size} selected · $size"
                     else "$count of ${files.size} selected · $size total",
                     style = MaterialTheme.typography.bodySmall)
            }
            if (count != null) {
                TextButton(onClick = { onSelect(count != files.size) }) {
                    Text(if (count == files.size) "Clear" else "Select group")
                }
            }
        }
    }
}

@Composable
private fun ReviewScreen(state: CleanerUiState, viewModel: CleanerViewModel) {
    val visible = remember(state.files, state.activeFilter) {
        when (state.activeFilter) {
            null -> state.files
            ClutterCategory.DUPLICATE -> state.files.filter { it.isDuplicate }
            else -> state.files.filter { it.category == state.activeFilter }
        }
    }
    val groups = remember(visible) { byType(visible) }
    var pending by remember { mutableStateOf<List<ClutterFile>>(emptyList()) }
    if (pending.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { pending = emptyList() },
            title = { Text("Move ${pending.size} to Trash?") },
            text = {
                LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { Text("You can restore these files. Space is freed only after permanent deletion.") }
                    byType(pending).forEach { (title, files) ->
                        item { TypeHeader(title, files) }
                        items(files) { Text("${it.folderDisplay}/${it.name} · ${formatBytes(it.sizeBytes)}") }
                    }
                }
            },
            confirmButton = { Button(onClick = {
                viewModel.trashSelected(pending)
                pending = emptyList()
            }) { Text("Move to Trash") } },
            dismissButton = { TextButton(onClick = { pending = emptyList() }) { Text("Cancel") } }
        )
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf<ClutterCategory?>(null) + ClutterCategory.values().toList()).forEach { category ->
                FilterChip(selected = category == state.activeFilter,
                    onClick = { if (category != state.activeFilter) viewModel.setFilter(category) },
                    label = { Text(category?.label ?: "All") })
            }
        }
        if (visible.isNotEmpty()) {
            val all = visible.all { it.id in state.selectedIds }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("${visible.size} files in this view", Modifier.weight(1f))
                OutlinedButton(onClick = { viewModel.selectGroup(visible, !all) }) {
                    Text(if (all) "Clear all" else "Select all")
                }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { Text(if (visible.isEmpty()) "No suggestions here. Try another filter or scan again."
                else "Tap files to select. Changing filters or rescanning clears your selection.") }
            groups.forEach { (title, files) ->
                item(key = title) {
                    TypeHeader(title, files, state.selectedIds) { viewModel.selectGroup(files, it) }
                }
                items(files, key = { it.id }) { file ->
                    FileRow(file, file.id in state.selectedIds) { viewModel.toggleSelection(file.id) }
                }
            }
        }
        if (state.selectedIds.isNotEmpty()) {
            val selectedBytes = state.files.filter { it.id in state.selectedIds }.sumOf { it.sizeBytes }
            Surface(
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("${state.selectedIds.size} selected", color = MaterialTheme.colorScheme.surface, fontWeight = FontWeight.SemiBold)
                        Text(formatBytes(selectedBytes), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f), fontSize = 12.sp)
                    }
                    Button(onClick = { pending = visible.filter { it.id in state.selectedIds } }, shape = RoundedCornerShape(10.dp)) {
                        Text("Review")
                    }
                }
            }
        }
    }
}

@Composable
private fun FileRow(file: ClutterFile, checked: Boolean, onToggle: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().clickable { onToggle() }
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(file.name, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Text("${file.folderDisplay} · ${file.reason}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Text(formatBytes(file.sizeBytes), fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun RulesScreen(state: CleanerUiState, viewModel: CleanerViewModel) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("These settings only change suggestions. PDFs last modified at least 30 days ago are always reviewed. Settings reset on restart.")
        RuleSwitch("Installed APK installers", state.rules.flagInstalledApks) { v ->
            viewModel.updateRules { it.copy(flagInstalledApks = v) }
        }
        RuleSwitch("Compare PDFs up to 50 MB and images up to 25 MB", state.rules.flagDuplicates) { v ->
            viewModel.updateRules { it.copy(flagDuplicates = v) }
        }
        RuleSwitch("Old screenshots (14d+)", state.rules.flagScreenshots) { v ->
            viewModel.updateRules { it.copy(flagScreenshots = v) }
        }
    }
}

@Composable
private fun RuleSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}

@Composable
private fun TrashScreen(state: CleanerUiState, viewModel: CleanerViewModel) {
    var batch by remember { mutableStateOf<List<TrashItem>>(emptyList()) }
    if (batch.isNotEmpty()) {
        val summary = remember(batch) {
            batch.groupingBy { it.file.extension.uppercase().ifBlank { "Other" } }
                .eachCount().toSortedMap().entries.joinToString(" · ") { "${it.value} ${it.key}" }
        }
        AlertDialog(
            onDismissRequest = { batch = emptyList() },
            title = { Text("Empty Trash?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Permanently delete ${batch.size} ${if (batch.size == 1) "file" else "files"} (${formatBytes(batch.sumOf { it.size })})?")
                    Text(summary)
                    Text("You cannot restore these files after deletion.", fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.emptyTrash(batch)
                    batch = emptyList()
                }, colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )) { Text("Delete all forever") }
            },
            dismissButton = { TextButton(onClick = { batch = emptyList() }) { Text("Cancel") } }
        )
    }
    var pending by remember { mutableStateOf<TrashItem?>(null) }
    pending?.let { item ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Delete permanently?") },
            text = { Text("This cannot be undone.\n\n${item.original.path}\n${formatBytes(item.size)}",
                Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = {
                viewModel.resolve(item, false)
                pending = null
            }) { Text("Delete forever", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } }
        )
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(if (state.trashedFiles.isEmpty()) "Trash is empty."
                else "${formatBytes(state.trashedFiles.sumOf { it.size })} in Trash · Files stay here until you restore or delete them.")
        }
        if (state.trashedFiles.isNotEmpty()) {
            item {
                OutlinedButton(onClick = { batch = state.trashedFiles.toList() },
                    modifier = Modifier.fillMaxWidth()) {
                    Text("Empty Trash (${state.trashedFiles.size})", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        items(state.trashedFiles, key = { it.file.path }) { item ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(item.file.name, fontWeight = FontWeight.SemiBold)
                    Text("${formatBytes(item.size)} · ${item.original.parent}", style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { viewModel.resolve(item, true) }) { Text("Restore") }
                        TextButton(onClick = { pending = item }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    if (bytes < 1048576) return String.format("%.1f KB", bytes / 1024.0)
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) String.format("%.2f GB", mb / 1024.0) else String.format("%.1f MB", mb)
}
