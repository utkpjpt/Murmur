package com.noteflow.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.noteflow.app.data.NoteRepository
import com.noteflow.app.model.AppPreferences
import com.noteflow.app.model.Folder
import com.noteflow.app.model.HomeFilter
import com.noteflow.app.model.NoteDocument
import com.noteflow.app.model.NotePage
import com.noteflow.app.model.NoteSource
import com.noteflow.app.model.PaperTemplate
import com.noteflow.app.model.SortOption
import com.noteflow.app.model.SourceKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar

data class HomeUiState(
    val greeting: String = "Hello",
    val searchQuery: String = "",
    val filter: HomeFilter = HomeFilter.ALL,
    val selectedFolderId: String? = null,
    val folders: List<Folder> = emptyList(),
    val notes: List<NoteDocument> = emptyList(),
    val recentNotes: List<NoteDocument> = emptyList(),
    val trashedCount: Int = 0,
    val preferences: AppPreferences = AppPreferences()
)

class HomeViewModel(private val repository: NoteRepository) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val filter = MutableStateFlow(HomeFilter.ALL)
    private val selectedFolderId = MutableStateFlow<String?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        repository.workspace,
        searchQuery,
        filter,
        selectedFolderId
    ) { snapshot, query, activeFilter, folderId ->
        val activeNotes = snapshot.notes.filterNot { it.isTrashed }
        val trashedNotes = snapshot.notes.filter { it.isTrashed }

        val baseList = when (activeFilter) {
            HomeFilter.ALL -> activeNotes
            HomeFilter.PINNED -> activeNotes.filter { it.isPinned }
            HomeFilter.RECENT -> activeNotes.sortedByDescending { it.updatedAt }.take(12)
            HomeFilter.TRASH -> trashedNotes
        }

        val folderFiltered = if (folderId != null && activeFilter != HomeFilter.TRASH) {
            baseList.filter { it.folderId == folderId }
        } else {
            baseList
        }

        val q = query.trim().lowercase()
        val searched = if (q.isEmpty()) {
            folderFiltered
        } else {
            folderFiltered.filter { note ->
                note.title.lowercase().contains(q) ||
                    note.markdownBody.lowercase().contains(q) ||
                    note.tags.any { it.lowercase().contains(q) } ||
                    note.textBlocks.any { it.text.lowercase().contains(q) }
            }
        }

        val sorted = when (snapshot.preferences.sortOption) {
            SortOption.MODIFIED_DESC -> searched.sortedWith(
                compareByDescending<NoteDocument> { it.isPinned }.thenByDescending { it.updatedAt }
            )
            SortOption.CREATED_DESC -> searched.sortedWith(
                compareByDescending<NoteDocument> { it.isPinned }.thenByDescending { it.createdAt }
            )
            SortOption.TITLE_ASC -> searched.sortedWith(
                compareByDescending<NoteDocument> { it.isPinned }.thenBy { it.title.lowercase() }
            )
        }

        HomeUiState(
            greeting = timeGreeting(),
            searchQuery = query,
            filter = activeFilter,
            selectedFolderId = folderId,
            folders = snapshot.folders,
            notes = sorted,
            recentNotes = activeNotes.sortedByDescending { it.updatedAt }.take(4),
            trashedCount = trashedNotes.size,
            preferences = snapshot.preferences
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(greeting = timeGreeting())
    )

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectFilter(newFilter: HomeFilter) {
        filter.value = newFilter
        if (newFilter == HomeFilter.TRASH) {
            selectedFolderId.value = null
        }
    }

    fun selectFolder(folderId: String?) {
        selectedFolderId.value = if (selectedFolderId.value == folderId) null else folderId
        if (filter.value == HomeFilter.TRASH) {
            filter.value = HomeFilter.ALL
        }
    }

    fun createQuickNote(template: PaperTemplate? = null, initialMarkdown: String = ""): NoteDocument =
        repository.createNote(
            folderId = selectedFolderId.value,
            template = template,
            initialMarkdown = initialMarkdown
        )

    fun createImportedNote(
        title: String,
        pages: List<NotePage>,
        source: NoteSource,
        initialMarkdown: String = ""
    ): NoteDocument = repository.createNote(
        title = title,
        folderId = selectedFolderId.value,
        initialMarkdown = initialMarkdown,
        initialPages = pages,
        initialSources = listOf(source)
    )

    fun createFolder(name: String) {
        if (name.isNotBlank()) repository.createFolder(name)
    }

    fun deleteFolder(folderId: String) {
        if (selectedFolderId.value == folderId) selectedFolderId.value = null
        repository.deleteFolder(folderId)
    }

    fun togglePin(noteId: String) = repository.togglePin(noteId)
    fun moveToTrash(noteId: String) = repository.moveToTrash(noteId)
    fun restoreFromTrash(noteId: String) = repository.restoreFromTrash(noteId)
    fun deleteForever(noteId: String) = repository.deleteForever(noteId)
    fun emptyTrash() = repository.emptyTrash()

    fun moveNoteToFolder(noteId: String, folderId: String?) {
        repository.updateNote(noteId) { it.copy(folderId = folderId) }
    }

    fun toggleGridView() {
        repository.updatePreferences { it.copy(gridView = !it.gridView) }
    }

    fun setSortOption(option: SortOption) {
        repository.updatePreferences { it.copy(sortOption = option) }
    }

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        repository.updatePreferences(transform)
    }

    private fun timeGreeting(): String {
        return when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Ready to capture"
        }
    }

    companion object {
        fun factory(repository: NoteRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    HomeViewModel(repository) as T
            }
    }
}
