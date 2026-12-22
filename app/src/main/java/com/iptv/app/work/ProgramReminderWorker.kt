package com.iptv.app.work

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.iptv.app.MainActivity
import com.iptv.app.R
import com.iptv.app.data.reminder.ProgramReminder
import com.iptv.app.data.reminder.ProgramReminders
import com.iptv.app.notify.NotificationChannels
import com.iptv.app.notify.Notifications
import com.iptv.app.ui.player.PlayerArgs
import com.iptv.app.ui.player.PlayerKind
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Notificação de um lembrete do guia na hora do programa. Com o app aberto o
 * aviso na tela ([com.iptv.app.ui.common.ReminderHost]) já cobre: a
 * notificação fica para o app fechado (celular, central multimídia, painel da TV).
 */
@HiltWorker
class ProgramReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val reminders: ProgramReminders
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_ID) ?: return Result.success()
        val r = reminders.find(id) ?: return Result.success()
        if (!r.isDue(System.currentTimeMillis())) return Result.success()
        val ctx = applicationContext
        Notifications.show(
            ctx, NotificationChannels.REMINDERS, notificationId(r),
            ctx.getString(R.string.reminder_now_title, r.title),
            ctx.getString(R.string.reminder_now_text, r.channelName),
            contentIntent = watchIntent(ctx, r)
        )
        return Result.success()
    }

    companion object {
        const val KEY_ID = "reminder_id"

        fun notificationId(r: ProgramReminder): Int = 3000 + (r.id.hashCode() and 0xFFFF)

        fun args(r: ProgramReminder) = PlayerArgs(
            kind = PlayerKind.LIVE, streamId = r.streamId, title = r.channelName, containerExtension = null
        )

        private fun watchIntent(ctx: Context, r: ProgramReminder): PendingIntent {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PlayerArgs.toDeepLink(args(r))), ctx, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            return PendingIntent.getActivity(
                ctx, notificationId(r), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
