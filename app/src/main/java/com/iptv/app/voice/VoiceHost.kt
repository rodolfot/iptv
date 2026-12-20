package com.iptv.app.voice

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.app.MainActivity
import com.iptv.app.R
import com.iptv.app.data.cache.ContentAccess
import com.iptv.app.data.cache.ContentGuard
import com.iptv.app.data.prefs.SettingsStore
import com.iptv.app.domain.model.ContentType
import com.iptv.app.premium.LicenseManager
import com.iptv.app.premium.PremiumFeature
import com.iptv.app.ui.common.AlertDialog
import com.iptv.app.ui.common.LocalSnackbar
import com.iptv.app.ui.common.TouchableButton
import com.iptv.app.ui.parental.ParentalPinDialog
import com.iptv.app.ui.parental.ParentalSession
import com.iptv.app.ui.player.LocalPlaybackHolder
import com.iptv.app.ui.player.PlayerArgs
import com.iptv.app.ui.premium.PremiumPaywallDialog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class VoiceViewModel @Inject constructor(
    val resolver: VoiceResolver,
    val guard: ContentGuard,
    private val license: LicenseManager,
    private val settings: SettingsStore
) : ViewModel() {
    suspend fun parentalPin(): String? = settings.flow.first().parentalPin

    fun createPin(pin: String) {
        viewModelScope.launch { settings.setPin(pin) }
    }

    suspend fun hasVoice(): Boolean {
        license.load()
        return license.has(PremiumFeature.VOICE)
    }
}

/** Começa a ouvir; nulo quando o aparelho não tem reconhecimento de voz. */
val LocalVoice = compositionLocalOf<(() -> Unit)?> { null }

/** Reconhecedor das TVs com Google. */
private const val TV_RECOGNIZER = "com.google.android.katniss"

private fun recognizerIntent(prompt: String? = null): Intent =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        // Os comandos são em português, seja qual for o idioma da interface.
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        .putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
        // Sem isto o player entraria em PiP ao abrir a tela de voz.
        .addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION)

/**
 * O Android TV costuma trazer dois reconhecedores do Google e perguntaria qual
 * usar a cada comando. Sem um padrão escolhido, vai direto no da TV.
 */
private fun Intent.preferTvRecognizer(context: Context): Intent = apply {
    val pm = context.packageManager
    if (resolveActivity(pm)?.packageName != "android") return@apply
    val onTv = Intent(this).setPackage(TV_RECOGNIZER)
    if (onTv.resolveActivity(pm) != null) setPackage(TV_RECOGNIZER)
}

/**
 * Executa os pedidos que não vêm das telas (#52): voz, deep links, busca do
 * sistema e assistente. Fica na raiz para valer em qualquer tela, com os
 * diálogos de escolha, PIN e Premium por cima do player.
 */
@Composable
fun VoiceHost(
    request: ExternalRequest?,
    onRequestConsumed: () -> Unit,
    loggedIn: Boolean,
    navigateToPlayer: (PlayerArgs) -> Unit,
    navigateToHome: (HomeRequest) -> Unit,
    vm: VoiceViewModel = hiltViewModel(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val holder = LocalPlaybackHolder.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val available = remember {
        recognizerIntent().resolveActivity(context.packageManager) != null
    }
    var choices by remember { mutableStateOf<List<VoiceOption>?>(null) }
    var pinFor by remember { mutableStateOf<Pair<PlayerArgs, String?>?>(null) }
    var paywall by remember { mutableStateOf(false) }

    fun say(res: Int, vararg args: Any) {
        snackbar?.show(context.getString(res, *args))
    }

    fun openNow(args: PlayerArgs) {
        // Com o player aberto, troca o conteúdo nele: empilhar outra tela
        // faria a antiga parar o player compartilhado ao sair.
        if (holder?.controls?.open(args) != true) navigateToPlayer(args)
    }

    suspend fun open(args: PlayerArgs) {
        when (vm.guard.access(args)) {
            ContentAccess.ALLOWED -> openNow(args)
            ContentAccess.NEEDS_PIN -> pinFor = args to vm.parentalPin()
            ContentAccess.BLOCKED -> say(R.string.voice_blocked)
        }
    }

    suspend fun apply(result: VoiceResult) {
        when (result) {
            is VoiceResult.Play -> open(result.args)
            is VoiceResult.Choose -> choices = result.options
            is VoiceResult.Home -> {
                holder?.controls?.close()
                navigateToHome(result.request)
            }
            is VoiceResult.NotFound -> say(R.string.voice_not_found, result.text)
        }
    }

    /** Comandos que agem no que já está tocando; null = não é um deles. */
    fun control(command: VoiceCommand): Boolean? {
        val player = holder?.player
        return when (command) {
            VoiceCommand.NextChannel -> holder?.controls?.skip(1) == true
            VoiceCommand.PreviousChannel -> holder?.controls?.skip(-1) == true
            VoiceCommand.Tracks -> holder?.controls?.openTracks() == true
            VoiceCommand.Play -> player?.play() != null
            VoiceCommand.Pause -> player?.pause() != null
            VoiceCommand.Mute -> setMuted(context, true)
            VoiceCommand.Unmute -> setMuted(context, false)
            else -> null
        }
    }

    suspend fun runVoice(texts: List<String>) {
        if (!vm.hasVoice()) {
            paywall = true
            return
        }
        var result: VoiceResult? = null
        // O reconhecedor manda alternativas; vale a primeira que existir no catálogo.
        for (text in texts) {
            val command = VoiceCommandParser.parse(text) ?: continue
            com.iptv.app.diag.DiagLog.i("Voz: ${command::class.simpleName}")
            val done = control(command)
            if (done != null) {
                if (!done) say(R.string.voice_nothing_playing)
                return
            }
            val r = when (command) {
                is VoiceCommand.ChannelNumber -> vm.resolver.channelNumber(command.number)
                is VoiceCommand.Section -> VoiceResult.Home(HomeRequest(command.tab))
                is VoiceCommand.Search -> VoiceResult.Home(HomeRequest("search", query = command.query))
                is VoiceCommand.Category -> vm.resolver.category(command.name, command.type).let {
                    if (it is VoiceResult.NotFound && command.orOpen) vm.resolver.open(command.name) else it
                }
                is VoiceCommand.Open -> vm.resolver.open(command.query, command.type)
                else -> continue
            }
            if (result == null || r !is VoiceResult.NotFound) result = r
            if (r !is VoiceResult.NotFound) break
        }
        result?.let { apply(it) }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        holder?.player?.volume = 1f
        val texts = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
        if (r.resultCode == Activity.RESULT_OK && texts.isNotEmpty()) scope.launch { runVoice(texts) }
    }
    val prompt = stringResource(R.string.voice_prompt)
    val start: () -> Unit = {
        scope.launch {
            if (!vm.hasVoice()) {
                paywall = true
            } else {
                // Cala o canal para o microfone não ouvir a própria TV.
                holder?.player?.volume = 0f
                runCatching { launcher.launch(recognizerIntent(prompt).preferTvRecognizer(context)) }.onFailure {
                    holder?.player?.volume = 1f
                    say(R.string.voice_unavailable)
                }
            }
        }
    }

    // Tecla de busca/voz do controle, quando o sistema a entrega ao app.
    val activity = context as? MainActivity
    DisposableEffect(activity, available, loggedIn) {
        activity?.onVoiceKey = if (available && loggedIn) start else null
        onDispose { activity?.onVoiceKey = null }
    }

    LaunchedEffect(request, loggedIn) {
        if (request == null || !loggedIn) return@LaunchedEffect
        // Em outro escopo: consumir o pedido cancela este efeito.
        scope.launch {
            when (request) {
                is ExternalRequest.Play -> open(request.args)
                is ExternalRequest.Voice -> runVoice(listOf(request.text))
                is ExternalRequest.Search ->
                    apply(VoiceResult.Home(HomeRequest("search", query = request.text)))
                is ExternalRequest.Category -> apply(vm.resolver.category(request.text))
                is ExternalRequest.Channel -> {
                    val number = VoiceCommandParser.numberOf(VoiceCommandParser.normalize(request.text))
                    apply(
                        if (number != null) vm.resolver.channelNumber(number)
                        else vm.resolver.open(request.text, ContentType.LIVE)
                    )
                }
            }
        }
        onRequestConsumed()
    }

    CompositionLocalProvider(LocalVoice provides (if (available) start else null), content = content)

    choices?.let { list ->
        ChoiceDialog(
            options = list,
            onPick = { picked ->
                choices = null
                scope.launch { open(picked) }
            },
            onDismiss = { choices = null }
        )
    }
    pinFor?.let { (args, pin) ->
        ParentalPinDialog(
            expectedPin = pin,
            onUnlocked = {
                ParentalSession().unlock()
                pinFor = null
                openNow(args)
            },
            onCancel = { pinFor = null },
            onPinCreated = vm::createPin
        )
    }
    if (paywall) PremiumPaywallDialog(PremiumFeature.VOICE, onDismiss = { paywall = false })
}

/** Mudo do sistema: as teclas de volume do controle também o desfazem. */
private fun setMuted(context: Context, muted: Boolean): Boolean {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    return runCatching {
        audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (muted) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE,
            AudioManager.FLAG_SHOW_UI
        )
    }.isSuccess
}

/** Vários parecidos com o que foi falado: o usuário escolhe. */
@Composable
private fun ChoiceDialog(
    options: List<VoiceOption>,
    onPick: (PlayerArgs) -> Unit,
    onDismiss: () -> Unit
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(options) {
        kotlinx.coroutines.delay(80)
        runCatching { first.requestFocus() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.voice_choose_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEachIndexed { i, option ->
                    TouchableButton(
                        onClick = { onPick(option.args) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (i == 0) Modifier.focusRequester(first) else Modifier)
                    ) {
                        Text(
                            option.label,
                            // O corpo do AlertDialog herda um cinza ilegível sobre o botão.
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

/** Microfone. Some quando o aparelho não tem reconhecimento de voz. */
@Composable
fun VoiceButton(modifier: Modifier = Modifier, compact: Boolean = false) {
    val start = LocalVoice.current ?: return
    TouchableButton(onClick = start, modifier = modifier, compact = compact) {
        Icon(Icons.Filled.Mic, contentDescription = stringResource(R.string.voice_button))
    }
}
