package com.guberdev.codexusage

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

object WidgetDisplay {
    fun percent(snapshot: UsageSnapshot?): String =
        snapshot?.let { "${it.primary.remainingPercent}%" } ?: "—"

    fun reset(snapshot: UsageSnapshot?): String =
        snapshot?.let { "Reset: ${UsageText.shortResetDate(it.primary.resetAtEpochSeconds)}" }
            ?: "Tap to sign in"

    fun secondaryBalance(snapshot: UsageSnapshot?): String? =
        snapshot?.secondary?.let(UsageText::windowSummary)

    fun progress(snapshot: UsageSnapshot?): Int =
        snapshot?.primary?.remainingPercent?.coerceIn(0, 100) ?: 0

    fun spark(snapshot: UsageSnapshot?): String = snapshot
        ?.additionalLimits
        ?.firstOrNull { it.feature == "codex_bengalfox" }
        ?.let(UsageText::limitSummary)
        ?: "Spark unavailable"

    fun manualResets(snapshot: UsageSnapshot?): String {
        val count = snapshot?.availableResetCount ?: return "Reset count unavailable"
        return "$count ${if (count == 1) "reset" else "resets"}"
    }
}

class CodexUsageWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateAll(context)
    }

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(repaintIntent(context))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REPAINT) updateAll(context)
    }

    companion object {
        private const val ACTION_REPAINT = "com.guberdev.codexusage.action.REPAINT_WIDGET"
        private fun repaintIntent(context: Context) = PendingIntent.getBroadcast(
            context, 73, Intent(context, CodexUsageWidgetProvider::class.java).setAction(ACTION_REPAINT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        @Synchronized
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, CodexUsageWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            val alarm = context.getSystemService(AlarmManager::class.java)
            val repaint = repaintIntent(context)
            if (ids.isEmpty()) {
                alarm.cancel(repaint)
                return
            }
            val now = System.currentTimeMillis()
            val model = ReserveDisplay.from(UsageStore(context).load(), now)
            val ring = ReserveRing.bitmap(model)
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.codex_usage_widget).apply {
                    setTextViewText(R.id.widget_percent, model.text)
                    setImageViewBitmap(R.id.widget_track, ring)
                    setContentDescription(R.id.widget_percent, model.description)
                    setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(
                        context, id, Intent(context, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ))
                }
                manager.updateAppWidget(id, views)
            }
            val next = model.repaintAtMillis
            if (next == null) alarm.cancel(repaint)
            else {
                // Non-waking, inexact system timer. This redraw never requests network usage.
                alarm.set(AlarmManager.RTC, next.coerceAtLeast(now + 250L), repaint)
            }
        }
    }
}
