package com.iptv.app.data.reminder

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.iptv.app.work.ProgramReminderWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Programa do guia que o usuário pediu para ser lembrado. */
data class ProgramReminder(
    val streamId: Int,
    val channelName: String,
    val title: String,
    val startMs: Long,
    val stopMs: Long
) {
    val id: String get() = "${streamId}_$startMs"

    /** Hora de avisar: um minuto antes do início até o fim do programa. */
    fun isDue(now: Long): Boolean = now >= startMs - LEAD_MS && now < stopMs.coerceAtLeast(startMs + LEAD_MS)

    companion object {
        const val LEAD_MS = 60_000L
    }
}

/**
 * Lembretes de programas do guia (EPG). No horário, o app aberto mostra um
 * aviso com "Assistir" ([com.iptv.app.ui.common.ReminderHost]); fechado, uma
 * notificação abre o canal ([ProgramReminderWorker]). Guardados no aparelho,
 * por isso valem para todos os perfis.
 */
@Singleton
class ProgramReminders @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs by lazy { context.getSharedPreferences(FILE, Context.MODE_PRIVATE) }
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<ProgramReminder>> = _items.asStateFlow()

    fun isSet(streamId: Int, startMs: Long): Boolean =
        _items.value.any { it.streamId == streamId && it.startMs == startMs }

    /** Liga ou desliga o lembrete; devolve true se ficou ligado. */
    @Synchronized
    fun toggle(reminder: ProgramReminder): Boolean {
        val current = _items.value
        val on = current.none { it.id == reminder.id }
        save(if (on) current + reminder else current.filterNot { it.id == reminder.id })
        val wm = WorkManager.getInstance(context)
        if (on) {
            val delay = (reminder.startMs - ProgramReminder.LEAD_MS - System.currentTimeMillis()).coerceAtLeast(0)
            wm.enqueueUniqueWork(
                work(reminder.id), ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<ProgramReminderWorker>()
                    .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf(ProgramReminderWorker.KEY_ID to reminder.id))
                    .build()
            )
        } else {
            wm.cancelUniqueWork(work(reminder.id))
        }
        return on
    }

    fun find(id: String): ProgramReminder? = _items.value.firstOrNull { it.id == id }

    /** Já avisado (ou dispensado): sai da lista. */
    @Synchronized
    fun consume(id: String) {
        val current = _items.value
        if (current.any { it.id == id }) save(current.filterNot { it.id == id })
        WorkManager.getInstance(context).cancelUniqueWork(work(id))
    }

    private fun work(id: String) = "program_reminder_$id"

    private fun save(list: List<ProgramReminder>) {
        // Terminados ficam de fora: a lista não cresce sem limite.
        val now = System.currentTimeMillis()
        val kept = list.filter { it.stopMs.coerceAtLeast(it.startMs + ProgramReminder.LEAD_MS) > now }
            .sortedBy { it.startMs }
        val arr = JSONArray()
        kept.forEach {
            arr.put(
                JSONObject().put("s", it.streamId).put("c", it.channelName).put("t", it.title)
                    .put("a", it.startMs).put("b", it.stopMs)
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
        _items.value = kept
    }

    private fun load(): List<ProgramReminder> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        val now = System.currentTimeMillis()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ProgramReminder(o.getInt("s"), o.getString("c"), o.getString("t"), o.getLong("a"), o.getLong("b"))
            }.filter { it.stopMs.coerceAtLeast(it.startMs + ProgramReminder.LEAD_MS) > now }
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val FILE = "tartatv_reminders"
        const val KEY = "items_v1"
    }
}
