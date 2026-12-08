package com.noteflow.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.noteflow.app.model.Folder
import com.noteflow.app.model.HomeFilter
import com.noteflow.app.model.NoteDocument
import com.noteflow.app.model.PaperTemplate
import com.noteflow.app.model.SortOption
import com.noteflow.app.model.StudioTab
import com.noteflow.app.ui.settings.SettingsSheet
import com.noteflow.app.ui.theme.NoteFlowTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (HomeFilter) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onOpenNote: (String, StudioTab) -> Unit,
    onCreateCanvas: () -> Unit,
    onCreateTextNote: () -> Unit,
    onImportDocument: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onMoveToTrash: (String) -> Unit,
    onRestoreFromTrash: (String) -> Unit,
    onDeleteForever: (String) -> Unit,
    onEmptyTrash: () -> Unit,
    onMoveNoteToFolder: (String, String?) -> Unit,
    onToggleGridView: () -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onUpdatePreferences: ((com.noteflow.app.model.AppPreferences) -> com.noteflow.app.model.AppPreferences) -> Unit
) {
    var showSettings by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp

        Scaffold(
            bottomBar = {
                if (!isWide) {
                    NavigationBar {
                        HomeFilter.entries.forEach { f ->
                            NavigationBarItem(
                                selected = state.filter == f,
                                onClick = { onSelectFilter(f) },
                                icon = { FilterIcon(f, state.trashedCount) },
                                label = { Text(f.label) }
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (state.filter != HomeFilter.TRASH) {
                    FloatingActionButton(
                        onClick = onCreateCanvas,
                        containerColor = MaterialTheme.colorScheme.primary
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "New Canvas")
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWide) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(Modifier.height(12.dp))
                        HomeFilter.entries.forEach { f ->
                            NavigationRailItem(
                                selected = state.filter == f,
                                onClick = { onSelectFilter(f) },
                                icon = { FilterIcon(f, state.trashedCount) },
                                label = { Text(f.label) }
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    // Header row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.greeting,
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text(
                                text = "${state.notes.size} note(s) • Offline & ready",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onToggleGridView) {
                                Icon(
                                    imageVector = if (state.preferences.gridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                    contentDescription = "Toggle layout"
                                )
                            }
                            Box {
                                IconButton(onClick = { sortMenuOpen = true }) {
                                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort")
                                }
                                DropdownMenu(
                                    expanded = sortMenuOpen,
                                    onDismissRequest = { sortMenuOpen = false }
                                ) {
                                    SortOption.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.label) },
                                            onClick = {
                                                onSelectSort(option)
                                                sortMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                            if (!isWide) {
                                IconButton(onClick = { showSettings = true }) {
                                    Icon(Icons.Default.Settings, contentDescription = "Settings")
                                }
                            }
                        }
                    }

                    // Search Bar
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        placeholder = { Text("Search notes, tags, or handwriting labels…") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )

                    Spacer(Modifier.height(12.dp))

                    // Seamless 1-Tap Quick Create Strip
                    if (state.filter != HomeFilter.TRASH) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickCreateButton(
                                icon = Icons.Default.Draw,
                                label = "Blank Canvas",
                                onClick = onCreateCanvas
                            )
                            QuickCreateButton(
                                icon = Icons.AutoMirrored.Filled.NoteAdd,
                                label = "Quick Text Note",
                                onClick = onCreateTextNote
                            )
                            QuickCreateButton(
                                icon = Icons.Default.PictureAsPdf,
                                label = "Import PDF / File",
                                onClick = onImportDocument
                            )
                            QuickCreateButton(
                                icon = Icons.Default.CreateNewFolder,
                                label = "New Folder",
                                onClick = { showNewFolderDialog = true }
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                    } else if (state.notes.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Items in Bin stay locally until deleted forever.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = onEmptyTrash) {
                                Text("Empty Bin", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    // Folder chips
                    if (state.folders.isNotEmpty() && state.filter != HomeFilter.TRASH) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = state.selectedFolderId == null,
                                    onClick = { onSelectFolder(null) },
                                    label = { Text("All Folders") }
                                )
                            }
                            items(state.folders, key = { it.id }) { folder ->
                                var folderMenu by remember { mutableStateOf(false) }
                                Box {
                                    FilterChip(
                                        selected = state.selectedFolderId == folder.id,
                                        onClick = { onSelectFolder(folder.id) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Folder,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = Color(folder.colorArgb)
                                            )
                                        },
                                        label = { Text(folder.name) }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    // Notes List or Grid
                    if (state.notes.isEmpty()) {
                        EmptyNotesState(
                            isTrash = state.filter == HomeFilter.TRASH,
                            onCreateCanvas = onCreateCanvas,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp)
                        )
                    } else if (state.preferences.gridView) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 230.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(state.notes, key = { it.id }) { note ->
                                NoteCard(
                                    note = note,
                                    folders = state.folders,
                                    isTrash = state.filter == HomeFilter.TRASH,
                                    onOpen = { onOpenNote(note.id, StudioTab.CANVAS) },
                                    onTogglePin = { onTogglePin(note.id) },
                                    onMoveToTrash = { onMoveToTrash(note.id) },
                                    onRestore = { onRestoreFromTrash(note.id) },
                                    onDeleteForever = { onDeleteForever(note.id) },
                                    onMoveToFolder = { fid -> onMoveNoteToFolder(note.id, fid) }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(state.notes, key = { it.id }) { note ->
                                NoteCard(
                                    note = note,
                                    folders = state.folders,
                                    isTrash = state.filter == HomeFilter.TRASH,
                                    onOpen = { onOpenNote(note.id, StudioTab.CANVAS) },
                                    onTogglePin = { onTogglePin(note.id) },
                                    onMoveToTrash = { onMoveToTrash(note.id) },
                                    onRestore = { onRestoreFromTrash(note.id) },
                                    onDeleteForever = { onDeleteForever(note.id) },
                                    onMoveToFolder = { fid -> onMoveNoteToFolder(note.id, fid) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            preferences = state.preferences,
            onUpdatePreferences = onUpdatePreferences,
            onDismiss = { showSettings = false }
        )
    }

    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create Folder") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    placeholder = { Text("Folder name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreateFolder(folderName)
                        showNewFolderDialog = false
                    },
                    enabled = folderName.isNotBlank()
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FilterIcon(filter: HomeFilter, trashedCount: Int) {
    when (filter) {
        HomeFilter.ALL -> Icon(Icons.Default.Description, contentDescription = null)
        HomeFilter.PINNED -> Icon(Icons.Default.PushPin, contentDescription = null)
        HomeFilter.RECENT -> Icon(Icons.Default.History, contentDescription = null)
        HomeFilter.TRASH -> {
            if (trashedCount > 0) {
                Box {
                    Icon(Icons.Default.Delete, contentDescription = null)
                    Badge(modifier = Modifier.align(Alignment.TopEnd)) {
                        Text(trashedCount.toString())
                    }
                }
            } else {
                Icon(Icons.Default.Delete, contentDescription = null)
            }
        }
    }
}

@Composable
private fun QuickCreateButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
private fun NoteCard(
    note: NoteDocument,
    folders: List<Folder>,
    isTrash: Boolean,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveToTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
    onMoveToFolder: (String?) -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val dateLabel = remember(note.updatedAt) {
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(note.updatedAt))
    }
    val folderName = remember(note.folderId, folders) {
        folders.firstOrNull { it.id == note.folderId }?.name
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isTrash, onClick = onOpen),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${note.pages.firstOrNull()?.template?.label ?: "Note"} • ${note.pages.size}p",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isTrash) {
                        IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = if (note.isPinned) "Unpin" else "Pin",
                                tint = if (note.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (isTrash) {
                                DropdownMenuItem(
                                    text = { Text("Restore") },
                                    leadingIcon = { Icon(Icons.Default.RestoreFromTrash, null) },
                                    onClick = {
                                        menuOpen = false
                                        onRestore()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Forever") },
                                    leadingIcon = { Icon(Icons.Default.DeleteForever, null) },
                                    onClick = {
                                        menuOpen = false
                                        onDeleteForever()
                                    }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text(if (note.isPinned) "Unpin" else "Pin to top") },
                                    onClick = {
                                        menuOpen = false
                                        onTogglePin()
                                    }
                                )
                                folders.forEach { folder ->
                                    DropdownMenuItem(
                                        text = { Text("Move to ${folder.name}") },
                                        onClick = {
                                            menuOpen = false
                                            onMoveToFolder(folder.id)
                                        }
                                    )
                                }
                                if (note.folderId != null) {
                                    DropdownMenuItem(
                                        text = { Text("Remove from folder") },
                                        onClick = {
                                            menuOpen = false
                                            onMoveToFolder(null)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Move to Bin") },
                                    leadingIcon = { Icon(Icons.Default.Delete, null) },
                                    onClick = {
                                        menuOpen = false
                                        onMoveToTrash()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = note.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val snippet = note.markdownBody
                .lines()
                .firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                ?.removePrefix("- ")
                ?.trim()
                .orEmpty()

            if (snippet.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = snippet,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = listOfNotNull(folderName, dateLabel).joinToString(" • "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (note.strokes.isNotEmpty() || note.sources.isNotEmpty()) {
                    Text(
                        text = "${note.strokes.size} strokes",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyNotesState(
    isTrash: Boolean,
    onCreateCanvas: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isTrash) Icons.Default.Delete else Icons.Default.Draw,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (isTrash) "Bin is empty" else "Start your next idea",
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isTrash) {
                "Notes moved to Bin appear here before permanent removal."
            } else {
                "Tap Blank Canvas or import a PDF—everything stays fast and local."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!isTrash) {
            Spacer(Modifier.height(16.dp))
            AssistChip(
                onClick = onCreateCanvas,
                label = { Text("Create Blank Canvas") },
                leadingIcon = { Icon(Icons.Default.Add, null) }
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Composable
private fun HomeScreenPreview() {
    NoteFlowTheme {
        HomeScreen(
            state = HomeUiState(
                greeting = "Good afternoon",
                folders = listOf(Folder(name = "Biology"), Folder(name = "Design")),
                notes = listOf(
                    NoteDocument(
                        title = "Welcome to NoteFlow",
                        markdownBody = "# Welcome\nZero accounts, seamless local canvas & AI study tools.",
                        isPinned = true
                    ),
                    NoteDocument(
                        title = "Lecture 04: Thermodynamics",
                        markdownBody = "Entropy increases in isolated systems."
                    )
                )
            ),
            onSearchChange = {},
            onSelectFilter = {},
            onSelectFolder = {},
            onOpenNote = { _, _ -> },
            onCreateCanvas = {},
            onCreateTextNote = {},
            onImportDocument = {},
            onCreateFolder = {},
            onDeleteFolder = {},
            onTogglePin = {},
            onMoveToTrash = {},
            onRestoreFromTrash = {},
            onDeleteForever = {},
            onEmptyTrash = {},
            onMoveNoteToFolder = { _, _ -> },
            onToggleGridView = {},
            onSelectSort = {},
            onUpdatePreferences = {}
        )
    }
}
