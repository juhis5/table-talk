package app.tabletalk.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

private const val CHANNEL_ID = "table"

/** Says a table is open: tapping it opens the app, and its one action sends [leave]. */
internal fun tableNotification(
    context: Context,
    leave: Intent,
): Notification {
    val channel =
        NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.table_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        )
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    // Brings the running activity forward instead of stacking a second one on it.
    val open =
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    val leaveAction =
        Notification.Action
            .Builder(
                null,
                context.getString(R.string.table_leave),
                PendingIntent.getService(context, 0, leave, PendingIntent.FLAG_IMMUTABLE),
            ).build()
    return Notification
        .Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_launcher)
        .setContentTitle(context.getString(R.string.app_name))
        .setContentText(context.getString(R.string.table_open))
        .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
        .setOngoing(true)
        .addAction(leaveAction)
        .build()
}
