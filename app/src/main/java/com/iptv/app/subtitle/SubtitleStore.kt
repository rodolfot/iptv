package com.iptv.app.subtitle

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Legenda externa guardada por perfil e por filme/episódio (#45). O arquivo é
 * copiado para dentro do app — continua valendo mesmo que o original suma —
 * e o atraso fica ao lado, em SharedPreferences.
 */
@Singleton
class SubtitleStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    data class Saved(
        val name: String,
        val format: SubtitleFile.Format,
        val offsetMs: Long,
        val bytes: ByteArray
    )

    private val prefs by lazy { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    private fun dir(profileId: String) =
        File(context.filesDir, "subtitles/${safe(profileId)}")

    private fun file(profileId: String, key: String) = File(dir(profileId), safe(key))

    private fun pref(profileId: String, key: String) = "${safe(profileId)}/${safe(key)}"

    fun load(profileId: String, key: String): Saved? {
        val f = file(profileId, key)
        val p = pref(profileId, key)
        val format = prefs.getString("$p.format", null)
            ?.let { runCatching { SubtitleFile.Format.valueOf(it) }.getOrNull() }
        if (!f.isFile || format == null) return null
        return Saved(
            name = prefs.getString("$p.name", null) ?: "${key}.${format.extension}",
            format = format,
            offsetMs = prefs.getLong("$p.offset", 0L),
            bytes = f.readBytes()
        )
    }

    fun save(profileId: String, key: String, name: String, format: SubtitleFile.Format, bytes: ByteArray) {
        val f = file(profileId, key)
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(f)) {
            f.writeBytes(bytes)
            tmp.delete()
        }
        val p = pref(profileId, key)
        prefs.edit()
            .putString("$p.name", name)
            .putString("$p.format", format.name)
            .putLong("$p.offset", 0L)
            .apply()
    }

    fun setOffset(profileId: String, key: String, offsetMs: Long) {
        prefs.edit().putLong("${pref(profileId, key)}.offset", offsetMs).apply()
    }

    fun remove(profileId: String, key: String) {
        file(profileId, key).delete()
        val p = pref(profileId, key)
        prefs.edit().remove("$p.name").remove("$p.format").remove("$p.offset").apply()
    }

    private companion object {
        const val PREFS = "external_subtitles"
        fun safe(s: String) = s.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
    }
}
