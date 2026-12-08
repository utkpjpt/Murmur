package com.example.murmur.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.murmur.MainActivity
import com.example.murmur.MurmurApplication
import com.example.murmur.R
import com.example.murmur.capture.CaptureActivity
import com.example.murmur.work.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

object WidgetRefresher {
  fun refreshAll(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    val micIds = manager.getAppWidgetIds(ComponentName(context, MurmurMicWidgetProvider::class.java))
    if (micIds.isNotEmpty()) {
      MurmurMicWidgetProvider.updateWidgets(context, manager, micIds)
    }

    val recentIds = manager.getAppWidgetIds(ComponentName(context, MurmurRecentWidgetProvider::class.java))
    if (recentIds.isNotEmpty()) {
      MurmurRecentWidgetProvider.updateWidgets(context, manager, recentIds)
    }

    val checklistIds = manager.getAppWidgetIds(ComponentName(context, MurmurChecklistWidgetProvider::class.java))
    if (checklistIds.isNotEmpty()) {
      MurmurChecklistWidgetProvider.updateWidgets(context, manager, checklistIds)
      @Suppress("DEPRECATION")
      manager.notifyAppWidgetViewDataChanged(checklistIds, R.id.widget_checklist_list)
    }
  }
}

private fun buildCapturePendingIntent(context: Context, requestCode: Int): PendingIntent {
  val intent = Intent(context, CaptureActivity::class.java).apply {
    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
  }
  return PendingIntent.getActivity(
    context,
    requestCode,
    intent,
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
  )
}

/** 1x1 Orb Mic Widget */
class MurmurMicWidgetProvider : AppWidgetProvider() {
  override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
    updateWidgets(context, appWidgetManager, appWidgetIds)
  }

  companion object {
    fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
      val capturePi = buildCapturePendingIntent(context, 3001)
      for (id in ids) {
        val views = RemoteViews(context.packageName, R.layout.widget_mic_1x1).apply {
          setOnClickPendingIntent(R.id.widget_mic_orb, capturePi)
        }
        manager.updateAppWidget(id, views)
      }
    }
  }
}

/** 4x1 Mic + Most Recent Note Widget */
class MurmurRecentWidgetProvider : AppWidgetProvider() {
  override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
    updateWidgets(context, appWidgetManager, appWidgetIds)
  }

  companion object {
    fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
      val app = context.applicationContext as? MurmurApplication
      val latestNote = runCatching {
        app?.let { runBlocking(Dispatchers.IO) { it.container.noteRepository.getAllNotes().firstOrNull { !it.isArchived } } }
      }.getOrNull()

      val capturePi = buildCapturePendingIntent(context, 3002)
      val openIntent = Intent(context, MainActivity::class.java).apply {
        if (latestNote != null) putExtra(NotificationHelper.EXTRA_NOTE_ID, latestNote.id)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
      val openPi = PendingIntent.getActivity(
        context,
        3003,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      for (id in ids) {
        val views = RemoteViews(context.packageName, R.layout.widget_recent_4x1).apply {
          setTextViewText(R.id.widget_recent_title, latestNote?.title ?: "Murmur")
          setTextViewText(
            R.id.widget_recent_preview,
            latestNote?.previewText?.ifBlank { "Tap mic to capture a thought" }
              ?: "Press the mic to say something.",
          )
          setOnClickPendingIntent(R.id.widget_recent_mic, capturePi)
          setOnClickPendingIntent(R.id.widget_recent_body, openPi)
        }
        manager.updateAppWidget(id, views)
      }
    }
  }
}

/** 2x2 Pinned Checklist Widget with tappable checkboxes */
class MurmurChecklistWidgetProvider : AppWidgetProvider() {
  override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
    updateWidgets(context, appWidgetManager, appWidgetIds)
  }

  companion object {
    const val ACTION_TOGGLE_ITEM = "com.example.murmur.WIDGET_TOGGLE_CHECKLIST_ITEM"
    const val EXTRA_LINE_INDEX = "extra_line_index"

    fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
      val app = context.applicationContext as? MurmurApplication
      val checklistNote = runCatching {
        app?.let {
          runBlocking(Dispatchers.IO) {
            val all = it.container.noteRepository.getAllNotes().filter { n -> !n.isArchived && n.checklistProgress.hasItems }
            all.firstOrNull { n -> n.isPinned } ?: all.firstOrNull()
          }
        }
      }.getOrNull()

      val capturePi = buildCapturePendingIntent(context, 3004)
      val openIntent = Intent(context, MainActivity::class.java).apply {
        if (checklistNote != null) putExtra(NotificationHelper.EXTRA_NOTE_ID, checklistNote.id)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
      val openPi = PendingIntent.getActivity(
        context,
        3005,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      val toggleTemplateIntent = Intent(context, ChecklistWidgetToggleReceiver::class.java).apply {
        action = ACTION_TOGGLE_ITEM
      }
      val toggleTemplatePi = PendingIntent.getBroadcast(
        context,
        3006,
        toggleTemplateIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
      )

      for (id in ids) {
        val adapterIntent = Intent(context, MurmurChecklistWidgetService::class.java).apply {
          putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
          data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
        }
        val views = RemoteViews(context.packageName, R.layout.widget_checklist_2x2).apply {
          setTextViewText(R.id.widget_checklist_title, checklistNote?.title ?: "No checklist yet")
          @Suppress("DEPRECATION")
          setRemoteAdapter(R.id.widget_checklist_list, adapterIntent)
          setEmptyView(R.id.widget_checklist_list, R.id.widget_checklist_empty)
          setPendingIntentTemplate(R.id.widget_checklist_list, toggleTemplatePi)
          setOnClickPendingIntent(R.id.widget_checklist_mic, capturePi)
          setOnClickPendingIntent(R.id.widget_checklist_title, openPi)
        }
        manager.updateAppWidget(id, views)
      }
    }
  }
}

class MurmurChecklistWidgetService : RemoteViewsService() {
  override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
    return ChecklistRemoteViewsFactory(applicationContext)
  }
}

private data class ChecklistRowItem(
  val noteId: String,
  val lineIndex: Int,
  val text: String,
  val checked: Boolean,
)

private class ChecklistRemoteViewsFactory(
  private val context: Context,
) : RemoteViewsService.RemoteViewsFactory {
  private var items: List<ChecklistRowItem> = emptyList()

  override fun onCreate() = Unit

  override fun onDataSetChanged() {
    val app = context.applicationContext as? MurmurApplication ?: return
    val note = runBlocking(Dispatchers.IO) {
      val all = app.container.noteRepository.getAllNotes().filter { !it.isArchived && it.checklistProgress.hasItems }
      all.firstOrNull { it.isPinned } ?: all.firstOrNull()
    }
    if (note == null) {
      items = emptyList()
      return
    }
    items = note.displayContent.lines().mapIndexedNotNull { idx, rawLine ->
      val t = rawLine.trimStart()
      when {
        t.startsWith("- [x] ", ignoreCase = true) -> ChecklistRowItem(note.id, idx, t.drop(6), true)
        t.startsWith("- [ ] ") -> ChecklistRowItem(note.id, idx, t.drop(6), false)
        else -> null
      }
    }
  }

  override fun onDestroy() = Unit
  override fun getCount(): Int = items.size

  override fun getViewAt(position: Int): RemoteViews {
    val row = items.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.widget_checklist_item)
    val fillIn = Intent().apply {
      putExtra(NotificationHelper.EXTRA_NOTE_ID, row.noteId)
      putExtra(MurmurChecklistWidgetProvider.EXTRA_LINE_INDEX, row.lineIndex)
    }
    return RemoteViews(context.packageName, R.layout.widget_checklist_item).apply {
      setTextViewText(R.id.widget_item_check, if (row.checked) "☑" else "☐")
      setTextViewText(R.id.widget_item_text, row.text)
      setOnClickFillInIntent(R.id.widget_item_root, fillIn)
    }
  }

  override fun getLoadingView(): RemoteViews? = null
  override fun getViewTypeCount(): Int = 1
  override fun getItemId(position: Int): Long = position.toLong()
  override fun hasStableIds(): Boolean = false
}

class ChecklistWidgetToggleReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != MurmurChecklistWidgetProvider.ACTION_TOGGLE_ITEM) return
    val noteId = intent.getStringExtra(NotificationHelper.EXTRA_NOTE_ID) ?: return
    val lineIndex = intent.getIntExtra(MurmurChecklistWidgetProvider.EXTRA_LINE_INDEX, -1)
    if (lineIndex < 0) return

    val app = context.applicationContext as? MurmurApplication ?: return
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        app.container.noteRepository.toggleChecklistLine(noteId, lineIndex)
      } finally {
        pending.finish()
      }
    }
  }
}
