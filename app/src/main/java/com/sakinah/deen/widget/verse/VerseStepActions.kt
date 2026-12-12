package com.sakinah.deen.widget.verse

import android.content.Context
import android.util.Log
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import com.sakinah.deen.widget.core.WidgetRefresh
import com.sakinah.deen.widget.core.WidgetStateRepository

private const val TAG = "VerseStepAction"

/** Explicit callbacks avoid relying on ActionParameters serialization inside a widget. */
class VerseNextAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Log.d(TAG, "Next verse tapped")
        runCatching {
            WidgetStateRepository(context).moveVerseCursor(1)
            VerseCardWidget().update(context, glanceId)
        }.onFailure {
            Log.w(TAG, "Next verse action failed", it)
            runCatching { WidgetRefresh.verse(context) }
        }
    }

    companion object {
        fun action() = actionRunCallback<VerseNextAction>()
    }
}

class VersePrevAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Log.d(TAG, "Previous verse tapped")
        runCatching {
            WidgetStateRepository(context).moveVerseCursor(-1)
            VerseCardWidget().update(context, glanceId)
        }.onFailure {
            Log.w(TAG, "Previous verse action failed", it)
            runCatching { WidgetRefresh.verse(context) }
        }
    }

    companion object {
        fun action() = actionRunCallback<VersePrevAction>()
    }
}

class VerseMarkReadAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Log.d(TAG, "Mark verse as read tapped")
        runCatching {
            val repository = WidgetStateRepository(context)
            val current = loadVerseContent(context, repository.verseCursor())
            if (current.verseKey.isBlank()) {
                Log.w(TAG, "Mark-as-read skipped: current verse is unavailable")
                WidgetRefresh.verse(context)
                return
            }
            repository.toggleVerseRead(current.verseKey)
            VerseCardWidget().update(context, glanceId)
        }.onFailure {
            Log.w(TAG, "Mark verse as read action failed", it)
            runCatching { WidgetRefresh.verse(context) }
        }
    }

    companion object {
        fun action() = actionRunCallback<VerseMarkReadAction>()
    }
}
