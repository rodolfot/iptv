package com.iptv.app.data.sync

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.room.withTransaction
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.iptv.app.data.db.AppDatabase
import com.iptv.app.data.db.DEFAULT_PROFILE_ID
import com.iptv.app.data.db.SyncControlEntity
import com.iptv.app.data.db.SyncDao
import com.iptv.app.data.db.SyncOutboxEntity
import com.iptv.app.data.prefs.Profile
import com.iptv.app.data.prefs.SecureStore
import com.iptv.app.diag.DiagLog
import com.iptv.app.premium.LicenseManager
import com.iptv.app.premium.PremiumFeature
import com.iptv.app.ui.premium.portalBaseUrl
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/** Estado da sincronização para a tela de Configurações. */
data class SyncState(
    val connected: Boolean = false,
    val email: String? = null,
    val lastSyncAt: Long = 0L,
    val syncing: Boolean = false,
    val error: SyncError? = null
)

enum class SyncError { OFFLINE, NOT_PREMIUM, DISCONNECTED, SERVER }

/** Pedido de conexão pelo QR code. */
data class SyncPairing(val code: String, val url: String, val poll: String, val expiresInSec: Int)

sealed interface SyncConnectResult {
    data object Pending : SyncConnectResult
    data object Connected : SyncConnectResult
    data object Expired : SyncConnectResult
    data class Failed(val message: String?) : SyncConnectResult
}

/**
 * Sincronização de favoritos, "Quero ver" e progresso entre aparelhos (#48).
 *
 * Cada aparelho com a própria chave Premium (benefício `sync`) se conecta à
 * conta do site — QR code confirmado no celular ou e-mail e senha. As
 * alterações locais entram na fila por gatilhos do banco ([com.iptv.app.data.db.SyncTriggers])
 * e vão numa única chamada que também traz o que mudou na conta. Vence a
 * alteração mais recente. Sem conexão, a fila espera.
 */
@Singleton
class SyncManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val dao: SyncDao,
    private val secure: SecureStore,
    private val license: LicenseManager,
    private val http: OkHttpClient
) {
    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            context, FILE_NAME, masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private val _state = MutableStateFlow(SyncState())
    val state: StateFlow<SyncState> = _state.asStateFlow()

    private val mutex = Mutex()
    @Volatile var lastAttemptAt: Long = 0L
        private set

    @Volatile private var loaded = false

    /** Lê o estado salvo; chamado no boot. */
    suspend fun load() = withContext(Dispatchers.IO) {
        loaded = true
        _state.update {
            it.copy(
                connected = prefs.getString(KEY_TOKEN, null) != null,
                email = prefs.getString(KEY_EMAIL, null),
                lastSyncAt = prefs.getLong(KEY_LAST_SYNC, 0L)
            )
        }
    }

    /** Pode sincronizar agora: conectado e com o benefício na chave deste aparelho. */
    fun canSync(): Boolean = _state.value.connected && license.has(PremiumFeature.SYNC)

    // ── Conexão ──────────────────────────────────────────────────

    suspend fun startPairing(): SyncPairing? = withContext(Dispatchers.IO) {
        val token = license.token() ?: return@withContext null
        val body = JSONObject().put("deviceId", license.state.value.deviceId).put("license", token).put("name", deviceName())
        val res = post("/pair", body, auth = false) ?: return@withContext null
        if (res.code != 200) return@withContext null
        SyncPairing(
            code = res.json.getString("code"),
            url = res.json.getString("url"),
            poll = res.json.getString("poll"),
            expiresInSec = res.json.optInt("expiresIn", 600)
        )
    }

    suspend fun pollPairing(poll: String): SyncConnectResult = withContext(Dispatchers.IO) {
        val res = post("/pair/poll", JSONObject().put("poll", poll), auth = false)
            ?: return@withContext SyncConnectResult.Pending
        if (res.code != 200) return@withContext SyncConnectResult.Pending
        when (res.json.optString("status")) {
            "approved" -> {
                onConnected(res.json.getString("token"), res.json.optString("email"))
                SyncConnectResult.Connected
            }
            "expired" -> SyncConnectResult.Expired
            else -> SyncConnectResult.Pending
        }
    }

    suspend fun login(email: String, password: String): SyncConnectResult = withContext(Dispatchers.IO) {
        val token = license.token() ?: return@withContext SyncConnectResult.Failed(null)
        val body = JSONObject().put("email", email.trim()).put("password", password)
            .put("deviceId", license.state.value.deviceId).put("license", token).put("name", deviceName())
        val res = post("/login", body, auth = false) ?: return@withContext SyncConnectResult.Failed(null)
        if (res.code != 200) return@withContext SyncConnectResult.Failed(res.json.optString("message").ifBlank { null })
        onConnected(res.json.getString("token"), res.json.optString("email"))
        SyncConnectResult.Connected
    }

    private suspend fun onConnected(token: String, email: String) {
        prefs.edit().putString(KEY_TOKEN, token).putString(KEY_EMAIL, email).putLong(KEY_CURSOR, 0L).remove(KEY_OFFSET).apply()
        // O que já existe neste aparelho vai para a conta; o que está lá vem para cá.
        db.withTransaction {
            dao.enqueueAllFavorites()
            dao.enqueueAllWatchlist()
            dao.enqueueAllMovies()
            dao.enqueueAllEpisodes()
            dao.enqueueAllSeries()
        }
        _state.update { it.copy(connected = true, email = email, error = null) }
        DiagLog.i("Sync: aparelho conectado à conta")
        syncNow()
    }

    /** Desconecta da conta. Os dados deste aparelho ficam como estão. */
    suspend fun disconnect() = withContext(Dispatchers.IO) {
        mutex.withLock {
            prefs.getString(KEY_TOKEN, null)?.let { token ->
                runCatching { post("/logout", JSONObject().put("deviceId", license.state.value.deviceId), auth = true, token = token) }
            }
            clearConnection()
        }
    }

    private suspend fun clearConnection(error: SyncError? = null) {
        prefs.edit().remove(KEY_TOKEN).remove(KEY_EMAIL).remove(KEY_CURSOR).remove(KEY_OFFSET).apply()
        dao.clearOutbox()
        _state.update { SyncState(connected = false, lastSyncAt = it.lastSyncAt, error = error) }
    }

    // ── Troca de alterações ──────────────────────────────────────

    /** Envia a fila e aplica o que mudou na conta. Sem efeito se não puder sincronizar. */
    suspend fun syncNow(): Boolean = withContext(Dispatchers.IO) {
        if (!loaded) load()
        license.load()
        if (!canSync()) {
            if (_state.value.connected && !license.has(PremiumFeature.SYNC)) {
                _state.update { it.copy(error = SyncError.NOT_PREMIUM) }
            }
            return@withContext false
        }
        mutex.withLock {
            lastAttemptAt = System.currentTimeMillis()
            _state.update { it.copy(syncing = true) }
            val ok = runCatching { exchangeAll() }.onFailure { DiagLog.e("Sync falhou", it) }.getOrDefault(false)
            _state.update { it.copy(syncing = false) }
            ok
        }
    }

    private suspend fun exchangeAll(): Boolean {
        val keys = profileKeys()
        repeat(MAX_ROUNDS) {
            // Sem a diferença de relógio para o servidor ainda, a 1ª troca só recebe.
            val clockKnown = prefs.contains(KEY_OFFSET)
            val offset = prefs.getLong(KEY_OFFSET, 0L)
            val batch = if (clockKnown) dao.pending(BATCH) else emptyList()
            val sent = mutableListOf<SyncOutboxEntity>()
            val changes = JSONArray()
            for (entry in batch) {
                val pk = keys[entry.profileId]
                if (pk == null) { // perfil apagado ou sem lista: não sincroniza
                    dao.ack(entry.kind, entry.profileId, entry.itemKey, entry.at)
                    continue
                }
                val item = readLocal(entry, pk, offset) ?: run {
                    dao.ack(entry.kind, entry.profileId, entry.itemKey, entry.at)
                    null
                } ?: continue
                changes.put(item.toJson())
                sent += entry
            }
            val token = license.token() ?: return false.also { _state.update { s -> s.copy(error = SyncError.NOT_PREMIUM) } }
            val body = JSONObject()
                .put("deviceId", license.state.value.deviceId)
                .put("license", token)
                .put("since", prefs.getLong(KEY_CURSOR, 0L))
                .put("changes", changes)
            val res = post("", body, auth = true)
                ?: return false.also { _state.update { s -> s.copy(error = SyncError.OFFLINE) } }
            when (res.code) {
                200 -> Unit
                401 -> { clearConnection(SyncError.DISCONNECTED); return false }
                403 -> { _state.update { s -> s.copy(error = SyncError.NOT_PREMIUM) }; return false }
                else -> { _state.update { s -> s.copy(error = SyncError.SERVER) }; return false }
            }
            val items = res.json.optJSONArray("items") ?: JSONArray()
            // Hora do servidor: aparelho com relógio errado (comum em TV box) ainda compara certo.
            val serverNow = res.json.optLong("now", 0L)
            val measured = if (serverNow > 0) serverNow - System.currentTimeMillis() else offset
            // Só muda com diferença real: oscilação de rede não reescreve itens já iguais.
            val newOffset = if (!clockKnown || kotlin.math.abs(measured - offset) > OFFSET_TOLERANCE_MS) measured else offset
            prefs.edit().putLong(KEY_OFFSET, newOffset).apply()
            applyRemote((0 until items.length()).map { SyncItem.fromJson(items.getJSONObject(it)) }, keys, newOffset)
            sent.forEach { dao.ack(it.kind, it.profileId, it.itemKey, it.at) }
            val now = System.currentTimeMillis()
            prefs.edit().putLong(KEY_CURSOR, res.json.optLong("cursor", 0L)).putLong(KEY_LAST_SYNC, now).apply()
            _state.update { s -> s.copy(lastSyncAt = now, error = null, email = res.json.optString("email").ifBlank { s.email }) }
            if (clockKnown && batch.size < BATCH) return true
        }
        return true
    }

    /** Linha local como item da conta; linha ausente vira remoção. */
    private suspend fun readLocal(e: SyncOutboxEntity, pk: String, offset: Long): SyncItem? {
        fun removed() = SyncItem(pk, e.kind, e.itemKey, e.at + offset, true, JSONObject())
        return when (e.kind) {
            SyncKinds.FAV -> {
                val (type, id) = SyncCodec.parseFavKey(e.itemKey) ?: return null
                dao.favorite(e.profileId, type, id)?.let { SyncItem(pk, e.kind, e.itemKey, it.addedAt + offset, false, SyncCodec.encode(it)) } ?: removed()
            }
            SyncKinds.WATCH -> {
                val (type, id) = SyncCodec.parseFavKey(e.itemKey) ?: return null
                dao.watchlist(e.profileId, type, id)?.let { SyncItem(pk, e.kind, e.itemKey, it.addedAt + offset, false, SyncCodec.encode(it)) } ?: removed()
            }
            SyncKinds.MOVIE -> {
                val id = e.itemKey.toIntOrNull() ?: return null
                dao.movie(e.profileId, id)?.let { SyncItem(pk, e.kind, e.itemKey, it.updatedAt + offset, false, SyncCodec.encode(it)) } ?: removed()
            }
            SyncKinds.EPISODE ->
                dao.episode(e.profileId, e.itemKey)?.let { SyncItem(pk, e.kind, e.itemKey, it.updatedAt + offset, false, SyncCodec.encode(it)) } ?: removed()
            SyncKinds.SERIES -> {
                val id = e.itemKey.toIntOrNull() ?: return null
                dao.series(e.profileId, id)?.let { SyncItem(pk, e.kind, e.itemKey, it.updatedAt + offset, false, SyncCodec.encode(it)) } ?: removed()
            }
            else -> null
        }
    }

    /** Grava o que veio da conta, sem voltar para a fila; a alteração mais recente vence. */
    private suspend fun applyRemote(items: List<SyncItem>, keys: Map<String, String>, offset: Long) {
        if (items.isEmpty()) return
        val byKey = keys.entries.groupBy({ it.value }, { it.key })
        db.withTransaction {
            dao.setControl(SyncControlEntity(applying = 1))
            try {
                for (item in items) {
                    for (pid in byKey[item.profileKey].orEmpty()) applyOne(pid, item, offset)
                }
            } finally {
                dao.setControl(SyncControlEntity(applying = 0))
            }
        }
    }

    private suspend fun applyOne(pid: String, item: SyncItem, offset: Long) {
        val pending = dao.outboxEntry(item.kind, pid, item.itemKey)
        val localTime: Long? = when (item.kind) {
            SyncKinds.FAV -> SyncCodec.parseFavKey(item.itemKey)?.let { (t, id) -> dao.favorite(pid, t, id)?.addedAt }
            SyncKinds.WATCH -> SyncCodec.parseFavKey(item.itemKey)?.let { (t, id) -> dao.watchlist(pid, t, id)?.addedAt }
            SyncKinds.MOVIE -> item.itemKey.toIntOrNull()?.let { dao.movie(pid, it)?.updatedAt }
            SyncKinds.EPISODE -> dao.episode(pid, item.itemKey)?.updatedAt
            SyncKinds.SERIES -> item.itemKey.toIntOrNull()?.let { dao.series(pid, it)?.updatedAt }
            else -> return
        } ?: pending?.at // removido aqui e ainda não enviado
        if (!SyncRules.remoteWins(item.updatedAt, localTime?.plus(offset))) return
        val d = item.data
        val u = item.updatedAt - offset // de volta ao relógio deste aparelho
        when (item.kind) {
            SyncKinds.FAV -> SyncCodec.parseFavKey(item.itemKey)?.let { (t, id) ->
                if (item.deleted) dao.deleteFavorite(pid, t, id) else dao.putFavorite(SyncCodec.favorite(pid, t, id, u, d))
            }
            SyncKinds.WATCH -> SyncCodec.parseFavKey(item.itemKey)?.let { (t, id) ->
                if (item.deleted) dao.deleteWatchlist(pid, t, id) else dao.putWatchlist(SyncCodec.watchlist(pid, t, id, u, d))
            }
            SyncKinds.MOVIE -> item.itemKey.toIntOrNull()?.let { id ->
                if (item.deleted) dao.deleteMovie(pid, id) else dao.putMovie(SyncCodec.movie(pid, id, u, d))
            }
            SyncKinds.EPISODE ->
                if (item.deleted) dao.deleteEpisode(pid, item.itemKey) else dao.putEpisode(SyncCodec.episode(pid, item.itemKey, u, d))
            SyncKinds.SERIES -> item.itemKey.toIntOrNull()?.let { id ->
                if (item.deleted) dao.deleteSeries(pid, id) else dao.putSeries(SyncCodec.series(pid, id, u, d))
            }
        }
        // A conta venceu: a versão local pendente não precisa mais subir.
        if (pending != null) dao.dropOutbox(item.kind, pid, item.itemKey)
    }

    /** Perfil local → identidade na conta. Instalação sem perfis usa a lista salva como "default". */
    private fun profileKeys(): Map<String, String> {
        val profiles = Profile.listFromJson(secure.getProfilesJson())
        val map = profiles.filter { it.host.isNotBlank() }
            .associate { it.id to SyncCodec.profileKey(it.host, it.username, it.name) }
            .toMutableMap()
        if (DEFAULT_PROFILE_ID !in map && profiles.none { it.id == DEFAULT_PROFILE_ID } && secure.getHost().isNotBlank()) {
            map[DEFAULT_PROFILE_ID] = SyncCodec.profileKey(secure.getHost(), secure.getUser(), DEFAULT_PROFILE_ID)
        }
        return map
    }

    // ── HTTP ─────────────────────────────────────────────────────

    private class Response(val code: Int, val json: JSONObject)

    private fun post(path: String, body: JSONObject, auth: Boolean, token: String? = null): Response? {
        val builder = Request.Builder()
            .url("${portalBaseUrl()}/api/app/v1/sync$path")
            .post(body.toString().toRequestBody(JSON))
        if (auth) {
            val t = token ?: prefs.getString(KEY_TOKEN, null) ?: return null
            builder.header("Authorization", "Bearer $t")
        }
        return runCatching {
            http.newCall(builder.build()).execute().use { r ->
                Response(r.code, runCatching { JSONObject(r.body?.string().orEmpty()) }.getOrDefault(JSONObject()))
            }
        }.getOrNull()
    }

    private fun deviceName(): String =
        (android.provider.Settings.Global.getString(context.contentResolver, "device_name")
            ?: "${Build.MANUFACTURER} ${Build.MODEL}").take(60)

    private companion object {
        const val FILE_NAME = "tartatv_sync"
        const val KEY_TOKEN = "token"
        const val KEY_EMAIL = "email"
        const val KEY_CURSOR = "cursor"
        const val KEY_LAST_SYNC = "last_sync"
        /** Hora do servidor menos a deste aparelho (ms). */
        const val KEY_OFFSET = "clock_offset"
        const val OFFSET_TOLERANCE_MS = 5_000L
        const val BATCH = 400
        const val MAX_ROUNDS = 20
        val JSON = "application/json".toMediaType()
    }
}

/** Regras puras da junção (testadas em unidade). */
object SyncRules {
    /** A versão da conta substitui a local? Empate mantém a local. */
    fun remoteWins(remoteUpdatedAt: Long, localUpdatedAt: Long?): Boolean =
        localUpdatedAt == null || remoteUpdatedAt > localUpdatedAt
}
