package com.iptv.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.app.R
import com.iptv.app.data.sync.SyncConnectResult
import com.iptv.app.data.sync.SyncError
import com.iptv.app.data.sync.SyncManager
import com.iptv.app.data.sync.SyncPairing
import com.iptv.app.premium.PremiumFeature
import com.iptv.app.ui.common.TouchableButton
import com.iptv.app.ui.common.TvSafeTextField
import com.iptv.app.ui.premium.PremiumPaywallDialog
import com.iptv.app.ui.premium.PremiumQrCode
import com.iptv.app.ui.premium.portalBaseUrl
import com.iptv.app.ui.premium.rememberHasPremium
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

/** Tela de conexão em andamento. */
sealed interface SyncConnectUi {
    data object Idle : SyncConnectUi
    data object Loading : SyncConnectUi
    data class Qr(val pairing: SyncPairing) : SyncConnectUi
    data object Email : SyncConnectUi
    data class Message(val text: Int) : SyncConnectUi
}

@HiltViewModel
class SyncViewModel @Inject constructor(private val sync: SyncManager) : ViewModel() {
    val state = sync.state

    private val _connect = MutableStateFlow<SyncConnectUi>(SyncConnectUi.Idle)
    val connect = _connect.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError = _loginError.asStateFlow()

    private var pollJob: Job? = null

    init {
        viewModelScope.launch { sync.load() }
    }

    fun startQr() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            _connect.value = SyncConnectUi.Loading
            val pairing = sync.startPairing()
            if (pairing == null) {
                _connect.value = SyncConnectUi.Message(R.string.sync_error_offline)
                return@launch
            }
            _connect.value = SyncConnectUi.Qr(pairing)
            val deadline = System.currentTimeMillis() + pairing.expiresInSec * 1000L
            while (System.currentTimeMillis() < deadline) {
                delay(POLL_MS)
                when (sync.pollPairing(pairing.poll)) {
                    SyncConnectResult.Connected -> { _connect.value = SyncConnectUi.Idle; return@launch }
                    SyncConnectResult.Expired -> break
                    else -> Unit
                }
            }
            _connect.value = SyncConnectUi.Message(R.string.sync_code_expired)
        }
    }

    fun showEmail() {
        pollJob?.cancel()
        _loginError.value = null
        _connect.value = SyncConnectUi.Email
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _connect.value = SyncConnectUi.Loading
            when (val r = sync.login(email, password)) {
                SyncConnectResult.Connected -> _connect.value = SyncConnectUi.Idle
                is SyncConnectResult.Failed -> {
                    _loginError.value = r.message
                    _connect.value = SyncConnectUi.Email
                }
                else -> _connect.value = SyncConnectUi.Email
            }
        }
    }

    fun cancel() {
        pollJob?.cancel()
        _connect.value = SyncConnectUi.Idle
    }

    fun syncNow() { viewModelScope.launch { sync.syncNow() } }

    fun disconnect() { viewModelScope.launch { sync.disconnect() } }

    override fun onCleared() {
        pollJob?.cancel()
    }

    private companion object { const val POLL_MS = 3_000L }
}

/**
 * Configurações → Sincronização (#48): favoritos, "Quero ver" e progresso
 * entre aparelhos. Cada aparelho precisa da própria chave Premium.
 */
@Composable
fun SyncSettingsContent(vm: SyncViewModel = hiltViewModel()) {
    val premium = rememberHasPremium(PremiumFeature.SYNC)
    val state by vm.state.collectAsState()
    val connect by vm.connect.collectAsState()
    var paywall by remember { mutableStateOf(false) }
    // Os botões somem ao trocar de etapa: o foco vai para o próximo passo, e
    // não para a barra de abas (controle remoto). Só depois de o usuário agir
    // aqui, para não roubar o foco do menu ao abrir a seção.
    var acted by remember { mutableStateOf(false) }
    val qrButton = remember { FocusRequester() }
    val emailField = remember { FocusRequester() }
    val qrCancel = remember { FocusRequester() }
    val syncNowButton = remember { FocusRequester() }
    val step = when {
        state.connected -> "connected"
        connect is SyncConnectUi.Qr -> "qr"
        connect is SyncConnectUi.Email -> "email"
        connect is SyncConnectUi.Loading -> "loading"
        else -> "idle"
    }
    LaunchedEffect(step, premium) {
        if (!acted || !premium) return@LaunchedEffect
        withFrameNanos { }
        runCatching {
            when (step) {
                "connected" -> syncNowButton.requestFocus()
                "qr" -> qrCancel.requestFocus()
                "email" -> emailField.requestFocus()
                "idle" -> qrButton.requestFocus()
            }
        }
    }
    val act: (() -> Unit) -> () -> Unit = { f -> { acted = true; f() } }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.sync_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!premium) {
            if (paywall) PremiumPaywallDialog(PremiumFeature.SYNC, onDismiss = { paywall = false })
            TouchableButton(compact = true, onClick = { paywall = true }) {
                Text(stringResource(R.string.sync_connect_locked))
            }
            return@Column
        }
        if (state.connected) {
            Text(
                stringResource(R.string.sync_connected_as, state.email.orEmpty()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                if (state.lastSyncAt > 0) {
                    stringResource(
                        R.string.sync_last,
                        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(state.lastSyncAt))
                    )
                } else stringResource(R.string.sync_never),
                style = MaterialTheme.typography.bodySmall
            )
            state.error?.let { SyncErrorText(it) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TouchableButton(compact = true, enabled = !state.syncing, onClick = act(vm::syncNow), modifier = Modifier.focusRequester(syncNowButton)) {
                    Text(stringResource(R.string.sync_now))
                }
                TouchableButton(compact = true, onClick = act(vm::disconnect)) {
                    Text(stringResource(R.string.sync_disconnect))
                }
                if (state.syncing) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            }
            return@Column
        }
        state.error?.let { SyncErrorText(it) }
        when (val c = connect) {
            SyncConnectUi.Idle, is SyncConnectUi.Message -> {
                if (c is SyncConnectUi.Message) {
                    Text(stringResource(c.text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TouchableButton(compact = true, onClick = act(vm::startQr), modifier = Modifier.focusRequester(qrButton)) { Text(stringResource(R.string.sync_connect_qr)) }
                    TouchableButton(compact = true, onClick = act(vm::showEmail)) { Text(stringResource(R.string.sync_connect_email)) }
                }
            }
            SyncConnectUi.Loading -> CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            is SyncConnectUi.Qr -> {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    PremiumQrCode(c.pairing.url, 150.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.sync_qr_hint), style = MaterialTheme.typography.bodySmall)
                        Text(c.pairing.code, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                        Text(
                            stringResource(R.string.sync_qr_manual, "${portalBaseUrl()}/conta/aparelho"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TouchableButton(compact = true, onClick = act(vm::cancel), modifier = Modifier.focusRequester(qrCancel)) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                }
            }
            SyncConnectUi.Email -> SyncEmailForm(vm, emailField, onAct = { acted = true })
        }
    }
}

@Composable
private fun SyncEmailForm(vm: SyncViewModel, emailFocus: FocusRequester, onAct: () -> Unit) {
    val error by vm.loginError.collectAsState()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    TvSafeTextField(
        value = email,
        onValueChange = { email = it.trim() },
        label = stringResource(R.string.sync_email),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier.fillMaxWidth().focusRequester(emailFocus)
    )
    TvSafeTextField(
        value = password,
        onValueChange = { password = it },
        label = stringResource(R.string.sync_password),
        isPassword = true,
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        error ?: stringResource(R.string.sync_email_hint),
        style = MaterialTheme.typography.bodySmall,
        color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TouchableButton(
            compact = true,
            enabled = email.contains('@') && password.isNotEmpty(),
            onClick = { onAct(); vm.login(email, password) }
        ) { Text(stringResource(R.string.sync_login)) }
        TouchableButton(compact = true, onClick = { onAct(); vm.cancel() }) { Text(stringResource(R.string.cancel)) }
    }
}

@Composable
private fun SyncErrorText(error: SyncError) {
    Text(
        stringResource(
            when (error) {
                SyncError.OFFLINE -> R.string.sync_error_offline
                SyncError.NOT_PREMIUM -> R.string.sync_error_premium
                SyncError.DISCONNECTED -> R.string.sync_error_disconnected
                SyncError.SERVER -> R.string.sync_error_server
            }
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error
    )
}
