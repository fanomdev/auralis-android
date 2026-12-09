// PlayLikedWidgetReceiver.kt

package com.mochyy.mochymusic.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.mochyy.mochymusic.MainActivity
import com.mochyy.mochymusic.R

/** A launcher widget that opens Auralis and starts the liked songs in one tap. */
class PlayLikedWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_play_liked)

        val intent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_PLAY_LIKED
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_liked_play, pending)
        views.setOnClickPendingIntent(R.id.widget_liked_title, pending)

        appWidgetIds.forEach { appWidgetManager.updateAppWidget(it, views) }
    }
}
