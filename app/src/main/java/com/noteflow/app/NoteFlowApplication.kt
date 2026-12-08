package com.noteflow.app

import android.app.Application
import com.noteflow.app.data.LocalNoteRepository
import com.noteflow.app.data.NoteRepository

class NoteFlowApplication : Application() {
    val repository: NoteRepository by lazy { LocalNoteRepository(this) }
}
