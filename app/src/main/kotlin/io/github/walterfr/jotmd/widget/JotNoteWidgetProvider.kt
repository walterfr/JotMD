package io.github.walterfr.jotmd.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Binder
import android.provider.DocumentsContract
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.TypedValue
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.core.content.ContextCompat
import io.github.walterfr.jotmd.FileSession
import io.github.walterfr.jotmd.MainActivity
import io.github.walterfr.jotmd.PREF_INSERT_FINAL_NEWLINE
import io.github.walterfr.jotmd.PREF_ROOT
import io.github.walterfr.jotmd.R
import io.github.walterfr.jotmd.core.dailyNoteFilename
import io.github.walterfr.jotmd.listMarkdownTree
import java.util.concurrent.Executors

const val PREF_WIDGET_URI = "widget_uri"
const val PREF_WIDGET_TITLE = "widget_title"
const val PREF_WIDGET_DAILY_MODE = "widget_daily_mode"

const val ACTION_TOGGLE_TASK = "io.github.walterfr.jotmd.widget.ACTION_TOGGLE_TASK"
const val ACTION_REFRESH = "io.github.walterfr.jotmd.widget.ACTION_REFRESH"

const val EXTRA_BLOCK_INDEX = "block_index"
const val EXTRA_ITEM_INDEX = "item_index"
const val EXTRA_URI = "uri"

private const val PREFS_NAME = "jotmd"
private const val ACTION_OPEN_NOTE = "io.github.walterfr.jotmd.widget.ACTION_OPEN_NOTE"
private const val BASE_TEXT_FLAGS = Paint.ANTI_ALIAS_FLAG

private val widgetExecutor = Executors.newSingleThreadExecutor()

/** Atualiza o layout e a lista de todas as instâncias do widget do JotMD. */
fun updateAllJotWidgets(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    val ids = manager.getAppWidgetIds(ComponentName(context, JotNoteWidgetProvider::class.java))
    if (ids.isEmpty()) return
    for (id in ids) {
        updateWidget(context, manager, id)
    }
    manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
}

class JotNoteWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
        appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.widget_list)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH -> updateAllJotWidgets(context)
            ACTION_TOGGLE_TASK -> handleToggleTask(context, intent)
            ACTION_OPEN_NOTE -> handleOpenNote(context, intent)
        }
    }

    private fun handleToggleTask(context: Context, intent: Intent) {
        val blockIndex = intent.getIntExtra(EXTRA_BLOCK_INDEX, -1)
        val itemIndex = intent.getIntExtra(EXTRA_ITEM_INDEX, -1)
        val uriStr = intent.getStringExtra(EXTRA_URI)
        if (blockIndex < 0 || itemIndex < 0 || uriStr.isNullOrBlank()) return
        val incomingUri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return

        val pendingResult = goAsync()
        widgetExecutor.execute {
            try {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                // Receiver é exported=true (exigência do AppWidgetProvider): valida contra a nota fixada.
                val allowedUri = resolveWidgetUri(context, prefs) ?: return@execute
                if (allowedUri.toString() != incomingUri.toString()) return@execute
                val resolver = context.contentResolver
                val currentText = readSafText(resolver, allowedUri) ?: return@execute
                val updatedText = toggleWidgetTask(currentText, blockIndex, itemIndex) ?: return@execute
                FileSession.insertFinalNewline = runCatching {
                    prefs.getBoolean(PREF_INSERT_FINAL_NEWLINE, false)
                }.getOrDefault(false)
                FileSession(resolver, allowedUri, currentText).saveIfChanged(updatedText)
                updateAllJotWidgets(context)
            } catch (_: Throwable) {
                // Falha de permissão/E/S no SAF nunca deve derrubar o processo ou launcher.
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun handleOpenNote(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pendingResult = goAsync()
        widgetExecutor.execute {
            try {
                // Sempre abre a nota configurada/resolvida no widget (ignora EXTRA_URI externo).
                launchMainActivity(context, resolveWidgetUri(context, prefs))
            } catch (_: Throwable) {
                launchMainActivity(context, null)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

private fun updateWidget(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val dailyMode = runCatching { prefs.getBoolean(PREF_WIDGET_DAILY_MODE, false) }.getOrDefault(false)
    val title = resolveWidgetTitle(prefs, dailyMode)

    val views = RemoteViews(context.packageName, R.layout.widget_jot_note)
    views.setTextViewText(R.id.widget_title, title)

    val serviceIntent = Intent(context, JotWidgetRemoteViewsService::class.java).apply {
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
    }
    views.setRemoteAdapter(R.id.widget_list, serviceIntent)
    views.setEmptyView(R.id.widget_list, R.id.widget_empty)

    val titlePendingIntent = if (dailyMode) {
        val openDailyIntent = Intent(context, JotNoteWidgetProvider::class.java).apply {
            setPackage(context.packageName)
            action = ACTION_OPEN_NOTE
        }
        PendingIntent.getBroadcast(
            context,
            appWidgetId * 10 + 1,
            openDailyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    } else {
        val savedUri = runCatching { prefs.getString(PREF_WIDGET_URI, null) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
        PendingIntent.getActivity(
            context,
            appWidgetId * 10 + 1,
            mainActivityIntent(context, savedUri),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
    views.setOnClickPendingIntent(R.id.widget_title, titlePendingIntent)

    val refreshIntent = Intent(context, JotNoteWidgetProvider::class.java).apply {
        setPackage(context.packageName)
        action = ACTION_REFRESH
    }
    val refreshPendingIntent = PendingIntent.getBroadcast(
        context,
        appWidgetId * 10 + 2,
        refreshIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    views.setOnClickPendingIntent(R.id.widget_refresh, refreshPendingIntent)

    val itemTemplateIntent = Intent(context, JotNoteWidgetProvider::class.java).apply {
        setPackage(context.packageName)
    }
    val itemTemplatePendingIntent = PendingIntent.getBroadcast(
        context,
        appWidgetId * 10 + 3,
        itemTemplateIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    )
    views.setPendingIntentTemplate(R.id.widget_list, itemTemplatePendingIntent)

    appWidgetManager.updateAppWidget(appWidgetId, views)
}

private fun resolveWidgetTitle(prefs: SharedPreferences, dailyMode: Boolean): String {
    if (dailyMode) {
        return dailyNoteFilename().substringBeforeLast('.')
    }
    return runCatching { prefs.getString(PREF_WIDGET_TITLE, null) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: "JotMD"
}

private fun resolveWidgetUri(context: Context, prefs: SharedPreferences): Uri? {
    val dailyMode = runCatching { prefs.getBoolean(PREF_WIDGET_DAILY_MODE, false) }.getOrDefault(false)
    if (!dailyMode) {
        val raw = runCatching { prefs.getString(PREF_WIDGET_URI, null) }.getOrNull()
        return raw?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
    }

    val rootRaw = runCatching { prefs.getString(PREF_ROOT, null) }.getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: return null
    val treeUri = runCatching { Uri.parse(rootRaw) }.getOrNull() ?: return null
    val targetName = dailyNoteFilename()

    return runCatching {
        val nodes = listMarkdownTree(context.contentResolver, treeUri)
        val match = nodes
            .filter { !it.isDir && it.name.equals(targetName, ignoreCase = true) }
            .minByOrNull { it.depth }
            ?: return@runCatching null
        DocumentsContract.buildDocumentUriUsingTree(treeUri, match.docId)
    }.getOrNull()
}

private fun readSafText(resolver: ContentResolver, uri: Uri): String? =
    runCatching {
        resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
    }.getOrNull()

private fun mainActivityIntent(context: Context, uri: Uri?): Intent =
    Intent(context, MainActivity::class.java).apply {
        setPackage(context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (uri != null) {
            action = Intent.ACTION_VIEW
            data = uri
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

private fun launchMainActivity(context: Context, uri: Uri?) {
    runCatching {
        context.startActivity(mainActivityIntent(context, uri))
    }
}

class JotWidgetRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        JotWidgetRemoteViewsFactory(applicationContext)
}

private class JotWidgetRemoteViewsFactory(
    private val context: Context,
) : RemoteViewsService.RemoteViewsFactory {

    private var lines: List<WidgetLine> = emptyList()
    private var resolvedUri: Uri? = null

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        val token = Binder.clearCallingIdentity()
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val uri = resolveWidgetUri(context, prefs)
            resolvedUri = uri
            val markdown = uri?.let { readSafText(context.contentResolver, it) }
            lines = if (markdown != null) widgetLinesOf(markdown) else emptyList()
        } catch (_: Throwable) {
            resolvedUri = null
            lines = emptyList()
        } finally {
            Binder.restoreCallingIdentity(token)
        }
    }

    override fun onDestroy() {
        lines = emptyList()
        resolvedUri = null
    }

    override fun getCount(): Int = lines.size

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_jot_note_item)
        val line = lines.getOrNull(position) ?: return views

        val normalColor = ContextCompat.getColor(context, R.color.widget_text)
        val mutedColor = ContextCompat.getColor(context, R.color.widget_muted)

        val displayText: CharSequence = when {
            line.isTask -> (if (line.checked) "☑ " else "☐ ") + line.text
            line.isHeading -> SpannableString(line.text).apply {
                setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            else -> line.text
        }

        views.setTextViewText(R.id.widget_item_text, displayText)
        views.setTextViewTextSize(
            R.id.widget_item_text,
            TypedValue.COMPLEX_UNIT_SP,
            if (line.isHeading) 15f else 14f,
        )
        views.setTextColor(
            R.id.widget_item_text,
            if (line.isTask && line.checked) mutedColor else normalColor,
        )
        views.setInt(
            R.id.widget_item_text,
            "setPaintFlags",
            if (line.isTask && line.checked) {
                BASE_TEXT_FLAGS or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                BASE_TEXT_FLAGS
            },
        )

        val uriStr = resolvedUri?.toString()
        val fillInIntent = if (line.isTask && line.blockIndex >= 0 && line.itemIndex >= 0 && uriStr != null) {
            Intent(ACTION_TOGGLE_TASK).apply {
                putExtra(EXTRA_BLOCK_INDEX, line.blockIndex)
                putExtra(EXTRA_ITEM_INDEX, line.itemIndex)
                putExtra(EXTRA_URI, uriStr)
            }
        } else {
            Intent(ACTION_OPEN_NOTE).apply {
                if (uriStr != null) putExtra(EXTRA_URI, uriStr)
            }
        }
        views.setOnClickFillInIntent(R.id.widget_item_text, fillInIntent)

        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = position.toLong()

    override fun hasStableIds(): Boolean = false
}
