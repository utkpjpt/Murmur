package com.noteflow.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.noteflow.app.engine.PdfImportExport
import com.noteflow.app.model.NotePage
import com.noteflow.app.model.NoteSource
import com.noteflow.app.model.PaperTemplate
import com.noteflow.app.model.SourceKind
import com.noteflow.app.model.StudioTab
import com.noteflow.app.ui.home.HomeScreen
import com.noteflow.app.ui.home.HomeViewModel
import com.noteflow.app.ui.studio.NoteStudioScreen
import com.noteflow.app.ui.studio.NoteStudioViewModel
import com.noteflow.app.ui.theme.NoteFlowTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val incomingUri = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        incomingUri.value = extractIncomingUri(intent)

        val repository = (application as NoteFlowApplication).repository

        setContent {
            NoteFlowTheme {
                val navController = rememberNavController()
                val scope = rememberCoroutineScope()
                val homeVm: HomeViewModel = viewModel(factory = HomeViewModel.factory(repository))
                val homeState by homeVm.uiState.collectAsState()

                suspend fun importUriAndOpen(uri: Uri) {
                    val mime = contentResolver.getType(uri).orEmpty()
                    val createdId = withContext(Dispatchers.IO) {
                        when {
                            mime.contains("pdf") -> {
                                val copied = PdfImportExport.copyImportToInternalStorage(this@MainActivity, uri, "pdf")
                                val count = if (copied != null) PdfImportExport.getPdfPageCount(copied) else 0
                                val pages = if (copied != null && count > 0) {
                                    (0 until count).map { idx ->
                                        NotePage(
                                            index = idx,
                                            template = PaperTemplate.BLANK,
                                            pdfSourceUri = copied.absolutePath,
                                            pdfPageIndex = idx
                                        )
                                    }
                                } else {
                                    listOf(NotePage(0, PaperTemplate.BLANK))
                                }
                                val src = NoteSource(
                                    title = copied?.name ?: "Imported PDF",
                                    kind = SourceKind.PDF,
                                    fileUri = copied?.absolutePath
                                )
                                homeVm.createImportedNote(
                                    title = copied?.nameWithoutExtension ?: "Imported PDF",
                                    pages = pages,
                                    source = src
                                ).id
                            }

                            mime.startsWith("text/") -> {
                                val text = runCatching {
                                    contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                                }.getOrNull().orEmpty()
                                val firstLine = text.lines().firstOrNull { it.isNotBlank() }?.trimStart('#', ' ')?.take(40)
                                val src = NoteSource(
                                    title = firstLine ?: "Imported Text",
                                    kind = SourceKind.TEXT,
                                    content = text
                                )
                                homeVm.createImportedNote(
                                    title = firstLine ?: "Imported Document",
                                    pages = listOf(NotePage(0, PaperTemplate.RULED)),
                                    source = src,
                                    initialMarkdown = text
                                ).id
                            }

                            else -> {
                                val copied = PdfImportExport.copyImportToInternalStorage(this@MainActivity, uri, "file")
                                val src = NoteSource(
                                    title = copied?.name ?: "Imported File",
                                    kind = SourceKind.IMAGE,
                                    fileUri = copied?.absolutePath
                                )
                                homeVm.createImportedNote(
                                    title = copied?.nameWithoutExtension ?: "Imported File",
                                    pages = listOf(NotePage(0, PaperTemplate.BLANK)),
                                    source = src
                                ).id
                            }
                        }
                    }
                    navController.navigate("studio/$createdId/${StudioTab.CANVAS.name}")
                }

                val pendingUri by incomingUri
                LaunchedEffect(pendingUri) {
                    val uri = pendingUri ?: return@LaunchedEffect
                    incomingUri.value = null
                    importUriAndOpen(uri)
                }

                val docPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        scope.launch { importUriAndOpen(uri) }
                    }
                }

                // Direct launch into Home Workspace — zero login walls!
                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        HomeScreen(
                            state = homeState,
                            onSearchChange = homeVm::setSearchQuery,
                            onSelectFilter = homeVm::selectFilter,
                            onSelectFolder = homeVm::selectFolder,
                            onOpenNote = { id, tab ->
                                navController.navigate("studio/$id/${tab.name}")
                            },
                            onCreateCanvas = {
                                val created = homeVm.createQuickNote()
                                navController.navigate("studio/${created.id}/${StudioTab.CANVAS.name}")
                            },
                            onCreateTextNote = {
                                val created = homeVm.createQuickNote(template = PaperTemplate.RULED)
                                navController.navigate("studio/${created.id}/${StudioTab.NOTES.name}")
                            },
                            onImportDocument = {
                                docPicker.launch(arrayOf("application/pdf", "text/plain", "text/markdown", "image/*"))
                            },
                            onCreateFolder = homeVm::createFolder,
                            onDeleteFolder = homeVm::deleteFolder,
                            onTogglePin = homeVm::togglePin,
                            onMoveToTrash = homeVm::moveToTrash,
                            onRestoreFromTrash = homeVm::restoreFromTrash,
                            onDeleteForever = homeVm::deleteForever,
                            onEmptyTrash = homeVm::emptyTrash,
                            onMoveNoteToFolder = homeVm::moveNoteToFolder,
                            onToggleGridView = homeVm::toggleGridView,
                            onSelectSort = homeVm::setSortOption,
                            onUpdatePreferences = homeVm::updatePreferences
                        )
                    }

                    composable(
                        route = "studio/{noteId}/{tab}",
                        arguments = listOf(
                            navArgument("noteId") { type = NavType.StringType },
                            navArgument("tab") { type = NavType.StringType }
                        )
                    ) { entry ->
                        val noteId = entry.arguments?.getString("noteId").orEmpty()
                        val tabName = entry.arguments?.getString("tab") ?: StudioTab.CANVAS.name
                        val initialTab = runCatching { StudioTab.valueOf(tabName) }.getOrDefault(StudioTab.CANVAS)
                        val studioVm: NoteStudioViewModel = viewModel(
                            key = noteId,
                            factory = NoteStudioViewModel.factory(repository, noteId, initialTab)
                        )
                        val studioState by studioVm.uiState.collectAsState()

                        NoteStudioScreen(
                            state = studioState,
                            onBack = { navController.popBackStack() },
                            onSelectTab = studioVm::selectTab,
                            onSelectPage = studioVm::selectPage,
                            onAddPage = studioVm::addPage,
                            onSetPageTemplate = studioVm::setCurrentPageTemplate,
                            onSelectTool = studioVm::selectTool,
                            onSelectColor = studioVm::selectColor,
                            onSetStrokeWidth = studioVm::setStrokeWidth,
                            onUndo = studioVm::undo,
                            onRedo = studioVm::redo,
                            onUpdateTitle = studioVm::updateTitle,
                            onUpdateMarkdown = studioVm::updateMarkdownBody,
                            onCommitStroke = studioVm::commitStroke,
                            onAddTextBlock = studioVm::addTextBlock,
                            onAddSource = studioVm::addSource,
                            onRemoveSource = studioVm::removeSource,
                            onGenerateStudyKit = studioVm::generateStudyKit,
                            onToggleFlashcardMastered = studioVm::toggleFlashcardMastered,
                            onAskNote = studioVm::askNote,
                            onUpdatePreferences = studioVm::updatePreferences,
                            onClearStatus = studioVm::clearStatus
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        incomingUri.value = extractIncomingUri(intent)
    }

    private fun extractIncomingUri(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
            else -> null
        }
    }
}
