package com.iptv.app.ui.common

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import com.iptv.app.R
import com.iptv.app.data.reminder.ProgramReminder
import com.iptv.app.data.reminder.ProgramReminders
import com.iptv.app.work.ProgramReminderReceiver
import kotlinx.coroutines.delay

/** Lembretes do guia para as telas (guia de programação); null fora do app. */
val LocalProgramReminders = androidx.compose.runtime.staticCompositionLocalOf<ProgramReminders?> { null }

/**
 * Aviso na tela quando chega a hora de um programa lembrado no guia, por
 * cima de qualquer tela (inclusive do player): "Assistir" abre o canal.
 */
@Composable
fun ReminderHost(reminders: ProgramReminders, onWatch: (ProgramReminder) -> Unit) {
    val items by reminders.items.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            now = System.currentTimeMillis()
        }
    }
    val due = items.firstOrNull { it.isDue(now) } ?: return
    val context = LocalContext.current
    fun consume() {
        reminders.consume(due.id)
        // Já avisado na tela: some a notificação, se tiver saído.
        NotificationManagerCompat.from(context).cancel(ProgramReminderReceiver.notificationId(due))
    }
    val watchFocus = remember(due.id) { FocusRequester() }
    AlertDialog(
        onDismissRequest = ::consume,
        title = { Text(stringResource(R.string.reminder_now_title, due.title)) },
        text = { Text(stringResource(R.string.reminder_now_text, due.channelName)) },
        confirmButton = {
            TextButton(
                onClick = { consume(); onWatch(due) },
                modifier = Modifier.focusRequester(watchFocus)
            ) { Text(stringResource(R.string.reminder_watch)) }
        },
        dismissButton = {
            TextButton(onClick = ::consume) { Text(stringResource(R.string.reminder_dismiss)) }
        }
    )
    LaunchedEffect(due.id) {
        delay(150)
        runCatching { watchFocus.requestFocus() }
    }
}
