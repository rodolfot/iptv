package com.iptv.app.premium

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.iptv.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/** Estado da licença exposto para a UI e para a camada de anúncios. */
data class LicenseState(
    val deviceId: String,
    val premium: Boolean,
    /** Chave ativa formatada (`ABCD-1234-…`), quando premium. */
    val key: String? = null,
    /** Validade em epoch segundos; 0 = vitalícia. */
    val expiresAt: Long = 0L,
    /** Benefícios do plano; null = todos (token anterior à lista). */
    val features: Set<String>? = null
) {
    /** Benefício liberado? Único ponto de decisão do Premium (#35). */
    fun has(feature: PremiumFeature): Boolean =
        premium && (features == null || feature.inAllPlans || feature.key in features)
}

/** Resultado de [LicenseManager.activate]. */
sealed interface ActivationResult {
    data object Success : ActivationResult
    data object InvalidKey : ActivationResult
    data object BoundToAnotherDevice : ActivationResult
    data object NotConfigured : ActivationResult
    data class Failed(val reason: String) : ActivationResult
}

/**
 * Licença Premium (sem anúncios) vinculada ao aparelho (#29).
 *
 * Fluxo:
 *  1. o usuário compra uma chave de 16 caracteres informando o ID/MAC exibido
 *     em Configurações → Premium;
 *  2. digita a chave; o app envia `{key, deviceId}` ao servidor de licenças;
 *  3. o servidor vincula a chave àquele deviceId na primeira ativação (e
 *     recusa com 409 "Licença já vinculada a outro dispositivo" qualquer
 *     outro aparelho depois disso) e devolve um token assinado
 *     ([LicenseToken]);
 *  4. o token fica no EncryptedSharedPreferences (chave AES-256 no Android
 *     Keystore — não sai do aparelho nem é copiável para outro) e é
 *     revalidado offline a cada abertura: assinatura ECDSA do servidor +
 *     deviceId deste aparelho + validade. Qualquer alteração manual invalida a
 *     licença e o app volta para a versão gratuita.
 *
 * [state] muda na hora da ativação: as telas e o player observam e escondem
 * os anúncios sem reiniciar o app.
 */
@Singleton
class LicenseManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val identity: DeviceIdentity,
    private val http: OkHttpClient
) {
    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private val publicKey by lazy { LicenseToken.parsePublicKey(BuildConfig.LICENSE_PUBLIC_KEY) }

    /** Servidor de licenças e chave pública presentes neste build. */
    val isConfigured: Boolean
        get() = BuildConfig.LICENSE_API_URL.isNotBlank() && publicKey != null

    private val _state = MutableStateFlow(LicenseState(deviceId = "", premium = false))
    val state: StateFlow<LicenseState> = _state.asStateFlow()

    @Volatile
    private var loaded = false
    private val loadLock = Mutex()
    private val refreshLock = Mutex()
    /** Última revalidação tentada (na memória: cada abertura do app confere uma vez). */
    @Volatile
    private var lastRefreshAttemptMs = 0L

    /** Carrega e revalida a licença salva. Idempotente; chamado no boot. */
    suspend fun load() = withContext(Dispatchers.IO) {
        // Quem chega durante a carga espera por ela: senão leria "gratuito"
        // num aparelho Premium.
        loadLock.withLock {
            if (loaded) return@withLock
            _state.value = evaluate()
            loaded = true
        }
    }

    fun isPremium(): Boolean = _state.value.premium

    /** Token assinado da licença ativa, para provar o Premium ao portal (sincronização, #48). */
    fun token(): String? = if (_state.value.premium) prefs.getString(KEY_TOKEN, null) else null

    /** Ver [LicenseState.has]. */
    fun has(feature: PremiumFeature): Boolean = _state.value.has(feature)

    /** Liga/desliga na hora em que a licença é ativada ou removida. */
    fun observe(feature: PremiumFeature): Flow<Boolean> =
        state.map { it.has(feature) }.distinctUntilChanged()

    /** Ativa [rawKey] neste aparelho no servidor de licenças. */
    suspend fun activate(rawKey: String): ActivationResult = withContext(Dispatchers.IO) {
        val key = LicenseToken.normalizeKey(rawKey)
        if (key.length != LicenseToken.KEY_LENGTH) return@withContext ActivationResult.InvalidKey
        val pk = publicKey
        if (BuildConfig.LICENSE_API_URL.isBlank() || pk == null) {
            return@withContext ActivationResult.NotConfigured
        }
        val deviceId = deviceId()
        val body = JSONObject().put("key", key).put("deviceId", deviceId).toString()
        val request = Request.Builder()
            .url(BuildConfig.LICENSE_API_URL.trimEnd('/') + "/v1/activate")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        try {
            http.newCall(request).execute().use { resp ->
                when (resp.code) {
                    404 -> return@withContext ActivationResult.InvalidKey
                    409 -> return@withContext ActivationResult.BoundToAnotherDevice
                }
                if (!resp.isSuccessful) return@withContext ActivationResult.Failed("HTTP ${resp.code}")
                val token = JSONObject(resp.body?.string().orEmpty()).optString("token")
                val payload = LicenseToken.verify(token, pk)
                    ?: return@withContext ActivationResult.Failed("token inválido")
                if (!LicenseToken.isValidFor(payload, deviceId, nowSeconds()) || payload.key != key) {
                    return@withContext ActivationResult.Failed("token não corresponde a este aparelho")
                }
                prefs.edit().putString(KEY_TOKEN, token).remove(KEY_SUSPENDED).apply()
                _state.value = evaluate()
                ActivationResult.Success
            }
        } catch (e: Exception) {
            Log.w(TAG, "Falha na ativação", e)
            ActivationResult.Failed(e.javaClass.simpleName)
        }
    }

    /**
     * Revalida a chave no servidor: revogada, vencida ou desvinculada no
     * portal deixa de valer na próxima abertura do app (ou em até
     * [REFRESH_INTERVAL_MS]), e mudanças de plano chegam sem reativar.
     *
     * Recusa (410) só **suspende**: o token fica guardado e o Premium volta
     * sozinho se a chave voltar a valer (engano no portal, base restaurada),
     * sem redigitar 16 caracteres no controle. Chave desconhecida (404),
     * sem internet ou servidor fora do ar: nada muda.
     */
    suspend fun refresh(force: Boolean = false): Unit = withContext(Dispatchers.IO) {
        // Boot e onResume chegam juntos: um pedido só.
        refreshLock.withLock { refreshLocked(force) }
    }

    private fun refreshLocked(force: Boolean) {
        val token = prefs.getString(KEY_TOKEN, null) ?: return
        val pk = publicKey ?: return
        if (BuildConfig.LICENSE_API_URL.isBlank()) return
        val now = System.currentTimeMillis()
        if (!force && lastRefreshAttemptMs != 0L && now - lastRefreshAttemptMs in 0 until REFRESH_INTERVAL_MS) return
        lastRefreshAttemptMs = now
        val payload = LicenseToken.verify(token, pk) ?: return
        val deviceId = deviceId()
        val body = JSONObject().put("key", payload.key).put("deviceId", deviceId).toString()
        val request = Request.Builder()
            .url(BuildConfig.LICENSE_API_URL.trimEnd('/') + "/v1/refresh")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        runCatching {
            http.newCall(request).execute().use { resp ->
                when {
                    resp.code == 410 -> {
                        Log.i(TAG, "Licença recusada pelo servidor — Premium suspenso")
                        prefs.edit().putBoolean(KEY_SUSPENDED, true).apply()
                        _state.value = evaluate()
                    }
                    resp.isSuccessful -> {
                        val fresh = JSONObject(resp.body?.string().orEmpty()).optString("token")
                        val p = LicenseToken.verify(fresh, pk)
                        if (p != null && LicenseToken.isValidFor(p, deviceId, nowSeconds()) && p.key == payload.key) {
                            prefs.edit().putString(KEY_TOKEN, fresh).remove(KEY_SUSPENDED).apply()
                            _state.value = evaluate()
                        }
                    }
                    // 404 = chave desconhecida ou servidor sem a rota: confere em 6 h.
                    resp.code == 404 -> Unit
                    // 429/5xx: tenta de novo na próxima volta ao app, depois de 5 min.
                    else -> lastRefreshAttemptMs = now - REFRESH_INTERVAL_MS + RETRY_AFTER_FAILURE_MS
                }
            }
        }.onFailure {
            Log.d(TAG, "Revalidação adiada: ${it.javaClass.simpleName}")
            // Sem rede: tenta de novo na próxima volta ao app, sem esperar 6 h.
            lastRefreshAttemptMs = now - REFRESH_INTERVAL_MS + RETRY_AFTER_FAILURE_MS
        }
    }

    /** Remove a licença deste aparelho (volta para a versão gratuita). */
    suspend fun deactivateLocally() = withContext(Dispatchers.IO) {
        prefs.edit().remove(KEY_TOKEN).remove(KEY_SUSPENDED).apply()
        _state.value = evaluate()
    }

    private fun deviceId(): String {
        prefs.getString(KEY_DEVICE_ID, null)?.let { return it }
        val computed = identity.compute()
        prefs.edit().putString(KEY_DEVICE_ID, computed).apply()
        return computed
    }

    private fun evaluate(): LicenseState {
        val deviceId = runCatching { deviceId() }.getOrElse { identity.compute() }
        val token = runCatching { prefs.getString(KEY_TOKEN, null) }.getOrNull()
        val pk = publicKey
        if (token.isNullOrBlank() || pk == null) return LicenseState(deviceId, premium = false)
        val payload = LicenseToken.verify(token, pk)
        if (payload == null || !LicenseToken.isValidFor(payload, deviceId, nowSeconds())) {
            // Token adulterado, de outro aparelho ou vencido: descarta.
            Log.w(TAG, "Licença salva inválida — voltando para a versão gratuita")
            prefs.edit().remove(KEY_TOKEN).apply()
            return LicenseState(deviceId, premium = false)
        }
        // Recusada na revalidação: gratuita até o servidor voltar a aceitar.
        if (prefs.getBoolean(KEY_SUSPENDED, false)) return LicenseState(deviceId, premium = false)
        return LicenseState(
            deviceId = deviceId,
            premium = true,
            key = LicenseToken.formatKey(payload.key),
            expiresAt = payload.expiresAt,
            features = payload.features
        )
    }

    private fun nowSeconds(): Long = System.currentTimeMillis() / 1000

    private companion object {
        const val TAG = "LicenseManager"
        const val FILE_NAME = "tartatv_license"
        const val KEY_TOKEN = "license_token_v1"
        const val KEY_DEVICE_ID = "device_id_v1"
        const val KEY_SUSPENDED = "license_suspended_v1"
        /** Revalidação ao abrir o app e, com ele aberto, no máximo a cada 6 h. */
        const val REFRESH_INTERVAL_MS = 6 * 60 * 60 * 1000L
        /** Falha de rede: nova tentativa na volta ao app depois de 5 min. */
        const val RETRY_AFTER_FAILURE_MS = 5 * 60 * 1000L
    }
}
