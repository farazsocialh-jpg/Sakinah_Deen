package com.sakinah.deen.widget.verse

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import com.sakinah.deen.widget.core.WidgetRefresh
import com.sakinah.deen.widget.core.WidgetStateRepository

/** Moves only the verse cursor. Time widgets are never repainted by this action. */
class VerseStepAction : ActionCallback {

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val delta = parameters[STEP] ?: 1
        WidgetStateRepository(context).moveVerseCursor(delta)
        WidgetRefresh.verse(context)
    }

    companion object {
        private val STEP = ActionParameters.Key<Int>("verse_step")

        fun action(step: Int) = actionRunCallback<VerseStepAction>(actionParametersOf(STEP to step))
    }
}
