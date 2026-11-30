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
        WidgetStateRepository(context).moveVerseCursor(1)
        WidgetRefresh.verse(context)
    }

    companion object {
        fun action() = actionRunCallback<VerseNextAction>()
    }
}

class VersePrevAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Log.d(TAG, "Previous verse tapped")
        WidgetStateRepository(context).moveVerseCursor(-1)
        WidgetRefresh.verse(context)
    }

    companion object {
        fun action() = actionRunCallback<VersePrevAction>()
    }
}
