package com.noteflow.app.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pentagon
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.noteflow.app.engine.PdfImportExport
import com.noteflow.app.model.AppPreferences
import com.noteflow.app.model.NoteDocument
import com.noteflow.app.model.NotePage
import com.noteflow.app.model.PaperTemplate
import com.noteflow.app.model.SourceKind
import com.noteflow.app.model.StudioTab
import com.noteflow.app.model.ToolType
import com.noteflow.app.ui.settings.SettingsSheet

private val InkPalette = listOf(
    0xFF0F172A, // Ink Black
    0xFF2563EB, // Cobalt Blue
    0xFFDC2626, // Crimson Red
    0xFF059669, // Emerald Green
    0xFFD97706, // Amber
    0xFF7C3AED, // Violet
    0xFFFACC15  // Highlighter Yellow
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteStudioScreen(
    state: NoteStudioUiState,
    onBack: () -> Unit,
    onSelectTab: (StudioTab) -> Unit,
    onSelectPage: (Int) -> Unit,
    onAddPage: () -> Unit,
    onSetPageTemplate: (PaperTemplate) -> Unit,
    onSelectTool: (ToolType) -> Unit,
    onSelectColor: (Long) -> Unit,
    onSetStrokeWidth: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onUpdateTitle: (String) -> Unit,
    onUpdateMarkdown: (String) -> Unit,
    onCommitStroke: (List<com.noteflow.app.model.StrokePoint>, Boolean) -> Unit,
    onAddTextBlock: (Float, Float, String) -> Unit,
    onAddSource: (String, SourceKind, String) -> Unit,
    onRemoveSource: (String) -> Unit,
    onGenerateStudyKit: () -> Unit,
    onToggleFlashcardMastered: (String) -> Unit,
    onAskNote: (String) -> Unit,
    onUpdatePreferences: ((AppPreferences) -> AppPreferences) -> Unit,
    onClearStatus: () -> Unit
) {
    val note = state.note
    if (note == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Note not found", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onBack) { Text("Back to Workspace") }
            }
        }
        return
    }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showSettings by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showTemplateMenu by remember { mutableStateOf(false) }
    var pendingTextLocation by remember { mutableStateOf<Pair<Float, Float>?>(null) }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearStatus()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            StudioTopBar(
                title = note.title,
                onTitleChange = onUpdateTitle,
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                stylusOnly = state.preferences.stylusOnlyDrawing,
                onBack = onBack,
                onUndo = onUndo,
                onRedo = onRedo,
                onToggleStylusOnly = {
                    onUpdatePreferences { it.copy(stylusOnlyDrawing = !it.stylusOnlyDrawing) }
                },
                onOpenSettings = { showSettings = true },
                exportMenu = {
                    Box {
                        IconButton(onClick = { showExportMenu = true }) {
                            Icon(Icons.Default.IosShare, contentDescription = "Export")
                        }
                        DropdownMenu(
                            expanded = showExportMenu,
                            onDismissRequest = { showExportMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Export Clean PDF (No Watermark)") },
                                onClick = {
                                    showExportMenu = false
                                    PdfImportExport.exportNoteToPdf(context, note)?.let { uri ->
                                        PdfImportExport.shareExportUri(context, uri, "application/pdf", note.title)
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Export Markdown (.md)") },
                                onClick = {
                                    showExportMenu = false
                                    PdfImportExport.exportNoteToMarkdown(context, note)?.let { uri ->
                                        PdfImportExport.shareExportUri(context, uri, "text/markdown", note.title)
                                    }
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isSplitPane = maxWidth >= 840.dp

            if (isSplitPane) {
                // Seamless Tablet / Desktop Dual-Pane: Canvas left, Notes/Sources/Study right
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1.25f).fillMaxHeight()) {
                        CanvasWorkspacePane(
                            note = note,
                            state = state,
                            showTemplateMenu = showTemplateMenu,
                            onToggleTemplateMenu = { showTemplateMenu = it },
                            onSelectPage = onSelectPage,
                            onAddPage = onAddPage,
                            onSetPageTemplate = onSetPageTemplate,
                            onSelectTool = onSelectTool,
                            onSelectColor = onSelectColor,
                            onSetStrokeWidth = onSetStrokeWidth,
                            onCommitStroke = onCommitStroke,
                            onTapToAddText = { x, y -> pendingTextLocation = x to y }
                        )
                    }
                    Surface(
                        modifier = Modifier.weight(0.95f).fillMaxHeight(),
                        tonalElevation = 1.dp
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            val sideTabs = listOf(StudioTab.NOTES, StudioTab.SOURCES, StudioTab.AI_STUDY)
                            val activeSideTab = if (state.activeTab == StudioTab.CANVAS) StudioTab.NOTES else state.activeTab
                            StudioTabBar(
                                tabs = sideTabs,
                                selected = activeSideTab,
                                onSelect = onSelectTab
                            )
                            SideWorkspaceContent(
                                tab = activeSideTab,
                                note = note,
                                chatHistory = state.chatHistory,
                                onUpdateMarkdown = onUpdateMarkdown,
                                onAddSource = onAddSource,
                                onRemoveSource = onRemoveSource,
                                onGenerateStudyKit = onGenerateStudyKit,
                                onToggleFlashcardMastered = onToggleFlashcardMastered,
                                onAskNote = onAskNote
                            )
                        }
                    }
                }
            } else {
                // Phone Single-Pane with unified top tab strip (zero nested activity hops)
                Column(modifier = Modifier.fillMaxSize()) {
                    StudioTabBar(
                        tabs = StudioTab.entries,
                        selected = state.activeTab,
                        onSelect = onSelectTab
                    )
                    if (state.activeTab == StudioTab.CANVAS) {
                        CanvasWorkspacePane(
                            note = note,
                            state = state,
                            showTemplateMenu = showTemplateMenu,
                            onToggleTemplateMenu = { showTemplateMenu = it },
                            onSelectPage = onSelectPage,
                            onAddPage = onAddPage,
                            onSetPageTemplate = onSetPageTemplate,
                            onSelectTool = onSelectTool,
                            onSelectColor = onSelectColor,
                            onSetStrokeWidth = onSetStrokeWidth,
                            onCommitStroke = onCommitStroke,
                            onTapToAddText = { x, y -> pendingTextLocation = x to y }
                        )
                    } else {
                        SideWorkspaceContent(
                            tab = state.activeTab,
                            note = note,
                            chatHistory = state.chatHistory,
                            onUpdateMarkdown = onUpdateMarkdown,
                            onAddSource = onAddSource,
                            onRemoveSource = onRemoveSource,
                            onGenerateStudyKit = onGenerateStudyKit,
                            onToggleFlashcardMastered = onToggleFlashcardMastered,
                            onAskNote = onAskNote
                        )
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

    val tapLoc = pendingTextLocation
    if (tapLoc != null) {
        var boxText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingTextLocation = null },
            title = { Text("Add Text to Canvas") },
            text = {
                OutlinedTextField(
                    value = boxText,
                    onValueChange = { boxText = it },
                    placeholder = { Text("Type note or label…") },
                    minLines = 2
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddTextBlock(tapLoc.first, tapLoc.second, boxText)
                        pendingTextLocation = null
                    },
                    enabled = boxText.isNotBlank()
                ) {
                    Text("Place")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTextLocation = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StudioTopBar(
    title: String,
    onTitleChange: (String) -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    stylusOnly: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleStylusOnly: () -> Unit,
    onOpenSettings: () -> Unit,
    exportMenu: @Composable () -> Unit
) {
    Surface(tonalElevation = 2.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            BasicTextField(
                value = title,
                onValueChange = onTitleChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
            )
            IconButton(onClick = onUndo, enabled = canUndo) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
            }
            IconButton(onClick = onRedo, enabled = canRedo) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
            }
            IconButton(onClick = onToggleStylusOnly) {
                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = "Stylus-only mode",
                    tint = if (stylusOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            exportMenu()
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Settings")
            }
        }
    }
}

@Composable
private fun StudioTabBar(
    tabs: List<StudioTab>,
    selected: StudioTab,
    onSelect: (StudioTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { tab ->
            FilterChip(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                label = { Text(tab.label) },
                leadingIcon = {
                    val icon = when (tab) {
                        StudioTab.CANVAS -> Icons.Default.Edit
                        StudioTab.NOTES -> Icons.Default.Description
                        StudioTab.SOURCES -> Icons.Default.Add
                        StudioTab.AI_STUDY -> Icons.Default.AutoAwesome
                    }
                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            )
        }
    }
}

@Composable
private fun CanvasWorkspacePane(
    note: NoteDocument,
    state: NoteStudioUiState,
    showTemplateMenu: Boolean,
    onToggleTemplateMenu: (Boolean) -> Unit,
    onSelectPage: (Int) -> Unit,
    onAddPage: () -> Unit,
    onSetPageTemplate: (PaperTemplate) -> Unit,
    onSelectTool: (ToolType) -> Unit,
    onSelectColor: (Long) -> Unit,
    onSetStrokeWidth: (Float) -> Unit,
    onCommitStroke: (List<com.noteflow.app.model.StrokePoint>, Boolean) -> Unit,
    onTapToAddText: (Float, Float) -> Unit
) {
    val activePage = note.pages.getOrElse(state.activePageIndex) {
        NotePage(0, PaperTemplate.RULED)
    }
    val pageStrokes = remember(note.strokes, activePage.index) {
        note.strokes.filter { it.pageIndex == activePage.index }
    }
    val pageTextBlocks = remember(note.textBlocks, activePage.index) {
        note.textBlocks.filter { it.pageIndex == activePage.index }
    }

    var showStrokeSettings by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        InkCanvasBoard(
            page = activePage,
            strokes = pageStrokes,
            textBlocks = pageTextBlocks,
            selectedTool = state.selectedTool,
            selectedColorArgb = state.selectedColorArgb,
            strokeWidth = state.strokeWidth,
            stylusOnlyDrawing = state.preferences.stylusOnlyDrawing,
            darkPaper = state.preferences.darkPaperCanvas,
            onCommitStroke = onCommitStroke,
            onTapToAddText = onTapToAddText
        )

        // Page Switcher + Template Pill (Top Left)
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            shape = RoundedCornerShape(14.dp),
            tonalElevation = 4.dp,
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = { if (state.activePageIndex > 0) onSelectPage(state.activePageIndex - 1) },
                    enabled = state.activePageIndex > 0
                ) { Text("‹") }
                Text(
                    text = "Page ${state.activePageIndex + 1} / ${note.pages.size}",
                    style = MaterialTheme.typography.labelMedium
                )
                TextButton(
                    onClick = {
                        if (state.activePageIndex < note.pages.lastIndex) {
                            onSelectPage(state.activePageIndex + 1)
                        } else {
                            onAddPage()
                        }
                    }
                ) { Text(if (state.activePageIndex < note.pages.lastIndex) "›" else "+") }

                Box {
                    IconButton(onClick = { onToggleTemplateMenu(true) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.GridOn, contentDescription = "Paper template", modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(
                        expanded = showTemplateMenu,
                        onDismissRequest = { onToggleTemplateMenu(false) }
                    ) {
                        PaperTemplate.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.label) },
                                onClick = {
                                    onSetPageTemplate(t)
                                    onToggleTemplateMenu(false)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Inline Stroke Width & Color Popover (above floating toolbar)
        if (showStrokeSettings) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 84.dp, start = 16.dp, end = 16.dp),
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 6.dp,
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InkPalette.forEach { argb ->
                            val selected = state.selectedColorArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 30.dp else 26.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.LightGray,
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectColor(argb) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Size", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(10.dp))
                        Slider(
                            value = state.strokeWidth,
                            onValueChange = onSetStrokeWidth,
                            valueRange = 2f..32f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Seamless Floating Ink Toolbar (Bottom Center)
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(14.dp),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ToolButton(Icons.Default.Edit, "Pen", state.selectedTool == ToolType.PEN) {
                    onSelectTool(ToolType.PEN)
                }
                ToolButton(Icons.Default.Brush, "Calligraphy", state.selectedTool == ToolType.CALLIGRAPHY) {
                    onSelectTool(ToolType.CALLIGRAPHY)
                }
                ToolButton(Icons.Default.FormatColorFill, "Highlight", state.selectedTool == ToolType.HIGHLIGHTER) {
                    onSelectTool(ToolType.HIGHLIGHTER)
                }
                ToolButton(Icons.Default.Pentagon, "Shape", state.selectedTool == ToolType.SHAPE) {
                    onSelectTool(ToolType.SHAPE)
                }
                ToolButton(Icons.Default.TextFields, "Text", state.selectedTool == ToolType.TEXT) {
                    onSelectTool(ToolType.TEXT)
                }
                ToolButton(Icons.Default.CleaningServices, "Eraser", state.selectedTool == ToolType.ERASER) {
                    onSelectTool(ToolType.ERASER)
                }
                ToolButton(Icons.Default.OpenWith, "Pan", state.selectedTool == ToolType.PAN_ZOOM) {
                    onSelectTool(ToolType.PAN_ZOOM)
                }
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(state.selectedColorArgb))
                        .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable { showStrokeSettings = !showStrokeSettings }
                )
            }
        }
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SideWorkspaceContent(
    tab: StudioTab,
    note: NoteDocument,
    chatHistory: List<ChatTurn>,
    onUpdateMarkdown: (String) -> Unit,
    onAddSource: (String, SourceKind, String) -> Unit,
    onRemoveSource: (String) -> Unit,
    onGenerateStudyKit: () -> Unit,
    onToggleFlashcardMastered: (String) -> Unit,
    onAskNote: (String) -> Unit
) {
    when (tab) {
        StudioTab.NOTES -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Text("Structured Notes (Markdown)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note.markdownBody,
                    onValueChange = onUpdateMarkdown,
                    modifier = Modifier.fillMaxSize(),
                    placeholder = {
                        Text("# Heading\n- Term: Definition\nWrite freely—your Study tab builds flashcards from these lines offline.")
                    }
                )
            }
        }

        StudioTab.SOURCES -> {
            var showAddSource by remember { mutableStateOf(false) }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Attached Sources (${note.sources.size})", style = MaterialTheme.typography.titleMedium)
                    FilledTonalButton(onClick = { showAddSource = true }) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Source")
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (note.sources.isEmpty()) {
                    Text(
                        "Attach excerpts, lecture transcripts, or imported PDFs to keep all context in one note.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(note.sources, key = { it.id }) { src ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${src.kind.label} • ${src.title}", fontWeight = FontWeight.SemiBold)
                                        if (src.content.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(src.content, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                    IconButton(onClick = { onRemoveSource(src.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showAddSource) {
                var srcTitle by remember { mutableStateOf("") }
                var srcContent by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showAddSource = false },
                    title = { Text("Add Text / Transcript Source") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = srcTitle,
                                onValueChange = { srcTitle = it },
                                label = { Text("Title") },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = srcContent,
                                onValueChange = { srcContent = it },
                                label = { Text("Content") },
                                minLines = 3
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                onAddSource(srcTitle, SourceKind.TEXT, srcContent)
                                showAddSource = false
                            },
                            enabled = srcTitle.isNotBlank()
                        ) { Text("Add") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddSource = false }) { Text("Cancel") }
                    }
                )
            }
        }

        StudioTab.AI_STUDY -> {
            StudyAssistantPane(
                note = note,
                chatHistory = chatHistory,
                onGenerateStudyKit = onGenerateStudyKit,
                onToggleFlashcardMastered = onToggleFlashcardMastered,
                onAskNote = onAskNote
            )
        }

        StudioTab.CANVAS -> Unit
    }
}

@Composable
private fun StudyAssistantPane(
    note: NoteDocument,
    chatHistory: List<ChatTurn>,
    onGenerateStudyKit: () -> Unit,
    onToggleFlashcardMastered: (String) -> Unit,
    onAskNote: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val selectedQuizAnswers = remember { mutableStateMapOf<String, Int>() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Offline Study Studio", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Instant summary, flashcards & quiz — 100% local, zero credits",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(onClick = onGenerateStudyKit) {
                Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Refresh")
            }
        }

        // Summary card
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Summary", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = note.aiSummary.ifBlank { "Tap Refresh to summarize your notes & sources." },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        // Flashcards
        if (note.flashcards.isNotEmpty()) {
            Text("Flashcards (${note.flashcards.count { it.mastered }}/${note.flashcards.size} mastered)", style = MaterialTheme.typography.titleMedium)
            note.flashcards.forEach { card ->
                var revealed by remember(card.id) { mutableStateOf(false) }
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { revealed = !revealed },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(card.question, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onToggleFlashcardMastered(card.id) }) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Mark mastered",
                                    tint = if (card.mastered) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                        if (revealed) {
                            Spacer(Modifier.height(4.dp))
                            Text(card.answer, color = MaterialTheme.colorScheme.primary)
                        } else {
                            Text(
                                "Tap to reveal answer",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Quiz
        if (note.quiz.isNotEmpty()) {
            Text("Quick Quiz", style = MaterialTheme.typography.titleMedium)
            note.quiz.forEach { q ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(q.prompt, fontWeight = FontWeight.SemiBold)
                        val chosen = selectedQuizAnswers[q.id]
                        q.options.forEachIndexed { idx, opt ->
                            val isSelected = chosen == idx
                            val bg = when {
                                chosen == null -> MaterialTheme.colorScheme.surfaceVariant
                                idx == q.correctIndex -> MaterialTheme.colorScheme.secondaryContainer
                                isSelected -> MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            Surface(
                                onClick = { selectedQuizAnswers[q.id] = idx },
                                shape = RoundedCornerShape(10.dp),
                                color = bg
                            ) {
                                Text(
                                    text = opt,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        if (chosen != null) {
                            Text(
                                q.explanation,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        // Ask Your Note Q&A
        Text("Ask This Note", style = MaterialTheme.typography.titleMedium)
        chatHistory.forEach { turn ->
            Surface(
                color = if (turn.isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = turn.message,
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask a question about this note…") },
                singleLine = true
            )
            IconButton(
                onClick = {
                    onAskNote(query)
                    query = ""
                },
                enabled = query.isNotBlank()
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
    }
}
