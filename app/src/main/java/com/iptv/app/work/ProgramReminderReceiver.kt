package com.iptv.app.work

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.iptv.app.MainActivity
import com.iptv.app.R
import com.iptv.app.data.reminder.ProgramReminder
import com.iptv.app.data.reminder.ProgramReminders
import com.iptv.app.notify.NotificationChannels
import com.iptv.app.notify.Notifications
import com.iptv.app.ui.player.PlayerArgs
import com.iptv.app.ui.player.PlayerKind
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Notificação de um lembrete do guia na hora do programa. Com o app aberto o
 * aviso na tela ([com.iptv.app.ui.common.ReminderHost]) já cobre: a
 * notificação fica para o app fechado (celular, central multimídia, painel da TV).
 */
@AndroidEntryPoint
class ProgramReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var reminders: ProgramReminders

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(KEY_ID) ?: return
        val r = reminders.find(id) ?: return
        if (!r.isDue(System.currentTimeMillis())) return
        Notifications.show(
            context, NotificationChannels.REMINDERS, notificationId(r),
            context.getString(R.string.reminder_now_title, r.title),
            context.getString(R.string.reminder_now_text, r.channelName),
            contentIntent = watchIntent(context, r)
        )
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
