package com.iptv.app

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.iptv.app.data.prefs.SettingsStore
import com.iptv.app.ui.home.HomeScreen
import com.iptv.app.ui.legal.OnboardingScreen
import com.iptv.app.ui.login.LoginScreen
import com.iptv.app.ui.player.PlayerArgs
import com.iptv.app.ui.player.PlayerScreen
import com.iptv.app.ui.common.LocalSnackbar
import com.iptv.app.ui.common.SnackbarController
import com.iptv.app.ui.player.ActivePlaybackHolder
import com.iptv.app.ui.player.LocalPlaybackHolder
import com.iptv.app.ui.theme.IptvTheme
import com.iptv.app.voice.ExternalRequest
import com.iptv.app.voice.HomeRequest
import com.iptv.app.voice.VoiceHost
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** When true, leaving the app while playing puts the player into PiP. */
    var pipEnabled: Boolean = false

    /**
     * Central multimídia com o player aberto: ao ir para segundo plano (câmera
     * de ré, GPS) o áudio continua, como no Spotify, em vez de pausar.
     */
    var keepAudioInBackground: Boolean = false

    /** Em Picture-in-Picture agora — o player esconde a própria interface. */
    val inPictureInPicture = mutableStateOf(false)

    val playbackHolder = ActivePlaybackHolder()

    @Inject lateinit var homeChannelPublisher: com.iptv.app.tv.HomeChannelPublisher
    @Inject lateinit var licenseManager: com.iptv.app.premium.LicenseManager
    @Inject lateinit var programReminders: com.iptv.app.data.reminder.ProgramReminders

    /** Pedido externo (deep link, busca do sistema, voz) ainda não atendido. */
    private val pendingRequest = mutableStateOf<ExternalRequest?>(null)

    /** Abre o microfone; nulo sem reconhecimento de voz ou sem login. */
    var onVoiceKey: (() -> Unit)? = null

    private fun handleIntent(intent: Intent?) {
        ExternalRequest.from(intent)?.let { pendingRequest.value = it }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /**
     * Aplica o locale persistido na Configuration da Activity. ComponentActivity
     * não tem o hook do AppCompat, então sem isso as strings continuariam
     * resolvendo no idioma do sistema mesmo após o usuário escolher outro.
     */
    override fun attachBaseContext(newBase: Context) {
        val localeTag = newBase.getSharedPreferences(IptvApp.LOCALE_PREFS, Context.MODE_PRIVATE)
            .getString(IptvApp.LOCALE_KEY, null)
        super.attachBaseContext(IptvApp.applyLocaleToContext(newBase, localeTag))
    }

    override fun onDestroy() {
        playbackHolder.release()
        super.onDestroy()
    }

    private val dpadThrottle = com.iptv.app.ui.common.DpadRepeatThrottle()

    /**
     * Ponto único de entrada de teclas antes do Compose:
     *  - segurar ↑/↓ no controle gera ~20–30 eventos de repetição por segundo;
     *    cada um movia o foco, rolava a lista e recompunha os cards. Em TVs
     *    lentas a fila de rolagens travava a UI até o app ser encerrado
     *    (#25). [DpadRepeatThrottle] descarta repetições que chegam rápido
     *    demais — o primeiro toque e os toques isolados passam intactos;
     *  - knob rotativo de central multimídia (NAVIGATE_NEXT/PREVIOUS) vira
     *    ↓/↑ do D-pad, que a UI inteira já entende.
     */
    // O lint marca o override como API restrita porque ComponentActivity herda
    // a anotação de androidx.core.app.ComponentActivity; dispatchKeyEvent é a
    // API pública de Activity.
    @android.annotation.SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (dpadThrottle.shouldDrop(event)) return true
        if (event.keyCode == android.view.KeyEvent.KEYCODE_SEARCH ||
            event.keyCode == android.view.KeyEvent.KEYCODE_VOICE_ASSIST
        ) {
            onVoiceKey?.let { start ->
                if (event.action == android.view.KeyEvent.ACTION_UP) start()
                return true
            }
        }
        val mapped = com.iptv.app.ui.common.InputMapper.normalize(event)
        return super.dispatchKeyEvent(mapped)
    }

    /** Revalidação do Premium enquanto o app está na tela (revogação em até 1 min). */
    private var licensePoll: kotlinx.coroutines.Job? = null

    override fun onStart() {
        super.onStart()
        com.iptv.app.diag.DiagLog.i("Tela: onStart")
        licensePoll?.cancel()
        licensePoll = lifecycleScope.launch {
            // 1ª conferência respeita o intervalo mínimo (a abertura do app já conferiu);
            // depois, uma a cada minuto. Falha de rede só espera o próximo ciclo.
            runCatching { licenseManager.refresh() }
            while (true) {
                kotlinx.coroutines.delay(com.iptv.app.premium.LicenseManager.POLL_INTERVAL_MS)
                runCatching { licenseManager.refresh(force = true) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        com.iptv.app.diag.DiagLog.i("Tela: onResume")
    }

    override fun onPause() {
        super.onPause()
        com.iptv.app.diag.DiagLog.i("Tela: onPause")
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        com.iptv.app.diag.DiagLog.i("Tela: foco da janela=$hasFocus")
    }

    override fun onStop() {
        super.onStop()
        licensePoll?.cancel()
        licensePoll = null
        com.iptv.app.diag.DiagLog.i(
            "Tela: onStop (finishing=$isFinishing, áudio em 2º plano=$keepAudioInBackground, " +
                "tocando=${playbackHolder.player?.isPlaying})"
        )
        // On TV there's no PiP and no mini-player overlay to host playback
        // when the app goes to background. Pausing wasn't enough — when the
        // process is kept alive by the system, the ExoPlayer occasionally
        // resumed audio playback. Release fully when we're not in PiP and
        // the activity is actually finishing or backgrounded.
        val inPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode
        if (!inPip) {
            if (isFinishing) {
                playbackHolder.release()
            } else if (!keepAudioInBackground) {
                playbackHolder.player?.pause()
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!pipEnabled) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPictureInPicture.value = isInPictureInPictureMode
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // TV/Android entra em standby após ~10min sem input. Como app de
        // streaming, queremos manter a tela acordada o tempo todo enquanto
        // a Activity estiver em primeiro plano — não só durante o player.
        // O sistema limpa o flag automaticamente quando a Activity é
        // pausada/destruída.
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Recriada pelo sistema: a navegação salva já tem o conteúdo aberto.
        if (savedInstanceState == null) handleIntent(intent)
        playbackHolder.onSearchRequest = { pendingRequest.value = ExternalRequest.Voice(it) }
        // Publica/atualiza o canal de recomendações na home da Android TV.
        lifecycleScope.launch { runCatching { homeChannelPublisher.publish() } }
        setContent {
            // Aparência (#55): a escolhida vale desde o primeiro quadro; as do
            // Premium só caem para a Nova depois que a licença carregou e não
            // tem o benefício (antes disso o estado ainda é "gratuito").
            val chosenTheme by com.iptv.app.ui.theme.ThemeStore.theme.collectAsState()
            val license by licenseManager.state.collectAsState()
            val themeAllowed = license.deviceId.isEmpty() || license.has(com.iptv.app.premium.PremiumFeature.THEMES)
            IptvTheme(com.iptv.app.ui.theme.ThemeStore.effective(chosenTheme, themeAllowed)) {
                Surface(
                    // Mesma cor das telas: a margem de overscan da TV fica
                    // invisível em vez de virar uma moldura.
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    val snackbarHostState = remember { SnackbarHostState() }
                    val scope = rememberCoroutineScope()
                    val controller = remember { SnackbarController(snackbarHostState, scope) }
                    val appLayout by com.iptv.app.ui.v5.LayoutStore.layout.collectAsState()
                    CompositionLocalProvider(
                        com.iptv.app.ui.v5.LocalAppLayout provides appLayout,
                        LocalSnackbar provides controller,
                        LocalPlaybackHolder provides playbackHolder,
                        com.iptv.app.ui.common.LocalProgramReminders provides programReminders
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AppNav(
                                request = pendingRequest.value,
                                onRequestConsumed = { pendingRequest.value = null }
                            )
                            // Lembretes do guia: aviso na hora, em qualquer tela.
                            com.iptv.app.ui.common.ReminderHost(programReminders) {
                                pendingRequest.value = ExternalRequest.Play(
                                    com.iptv.app.work.ProgramReminderReceiver.args(it)
                                )
                            }
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

data class RootState(
    val termsAccepted: Boolean = false,
    val loggedIn: Boolean = false,
    val deviceProfile: com.iptv.app.data.prefs.DeviceProfile? = null,
    /** Chip de horário a cada hora cheia (Configurações). */
    val showHourlyClock: Boolean = false,
    /** Margem contra overscan na TV (Configurações → Tela). */
    val overscanPercent: Int = com.iptv.app.data.prefs.DEFAULT_OVERSCAN_PERCENT,
    /** Tamanho da interface (Configurações → Tela); 0 = automático. */
    val uiScalePercent: Int = 0,
    /** Falso até o primeiro emit do DataStore. Sem isso, o NavHost arranca em
     *  "onboarding" com base no estado default e dá um flash da tela de
     *  boas-vindas antes do estado real chegar (termos já aceitos). */
    val loaded: Boolean = false,
    /** Perfis cadastrados: com 2 ou mais, o modelo Novo pergunta quem está assistindo. */
    val profileCount: Int = 0
)

@HiltViewModel
class RootViewModel @Inject constructor(
    settings: SettingsStore,
    license: com.iptv.app.premium.LicenseManager
) : ViewModel() {
    val state = kotlinx.coroutines.flow.combine(settings.flow, license.state) { it, lic -> it to lic }
        .map { (it, lic) ->
            RootState(
                termsAccepted = it.termsAccepted,
                loggedIn = it.isLoggedIn && it.host.isNotBlank(),
                deviceProfile = it.deviceProfile,
                showHourlyClock = it.showHourlyClock,
                overscanPercent = it.overscanPercent,
                // Tamanho escolhido vale só no Premium; no gratuito, além do
                // automático, só o 85% (#premium) — um valor salvo antes cai
                // no automático.
                uiScalePercent = it.uiScalePercent.takeIf { v ->
                    v in com.iptv.app.premium.PremiumFeature.FREE_UI_SCALES ||
                        lic.has(com.iptv.app.premium.PremiumFeature.UI_SCALE)
                } ?: 0,
                loaded = true,
                profileCount = it.profiles.size
            )
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, RootState())
}

@Composable
fun AppNav(
    request: ExternalRequest? = null,
    onRequestConsumed: () -> Unit = {},
    vm: RootViewModel = androidx.hilt.navigation.compose.hiltViewModel()
) {
    val state by vm.state.collectAsState()
    // Override do form factor escolhido no onboarding aplica em toda a árvore.
    CompositionLocalProvider(
        com.iptv.app.ui.common.LocalDeviceProfile provides state.deviceProfile
    ) {
    // Densidade normalizada + margem de overscan na TV (32" a 100").
    com.iptv.app.ui.common.TvScreenAdapter(overscanPercent = state.overscanPercent, uiScalePercent = state.uiScalePercent) {
        // Espera o primeiro emit do DataStore + mínimo de 2 segundos antes
        // de montar o NavHost. Sem o mínimo, em TVs rápidas o splash piscava
        // (200ms); com 2s o usuário tem tempo de ver a animação e os
        // outros subsistemas (Room, WorkManager) terminam de inicializar.
        var minSplashElapsed by remember { mutableStateOf(false) }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(2000)
            minSplashElapsed = true
        }
        if (!state.loaded || !minSplashElapsed) {
            com.iptv.app.ui.common.SplashScreen()
            return@TvScreenAdapter
        }
        val nav = rememberNavController()
        var homeRequest by remember { mutableStateOf<HomeRequest?>(null) }
        // Deep links, busca do sistema e voz só valem com o usuário logado.
        VoiceHost(
            request = request,
            onRequestConsumed = onRequestConsumed,
            loggedIn = state.loggedIn,
            navigateToPlayer = { args ->
                nav.navigate(PlayerArgs.toRoute(args)) { popUpTo("home") }
            },
            navigateToHome = {
                homeRequest = it
                nav.popBackStack("home", inclusive = false)
            }
        ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AppNavRoutes(state, nav, homeRequest, onHomeRequestConsumed = { homeRequest = null })
            // Relógio de hora em hora na raiz: aparece em qualquer tela,
            // inclusive por cima do player (antes só existia dentro da Home).
            if (state.loggedIn) {
                com.iptv.app.ui.common.HourlyClockChip(
                    enabled = state.showHourlyClock,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                            )
                        )
                        .padding(com.iptv.app.ui.common.LocalOverscanPadding.current)
                        .padding(top = 64.dp, end = 16.dp)
                )
            }
        }
        }
    }
    }
}

@Composable
private fun AppNavRoutes(
    state: RootState,
    nav: androidx.navigation.NavHostController,
    homeRequest: HomeRequest?,
    onHomeRequestConsumed: () -> Unit
) {
    val v5 = com.iptv.app.ui.v5.LocalAppLayout.current == com.iptv.app.ui.v5.AppLayout.NEW
    val start = when {
        !state.termsAccepted -> "onboarding"
        // Modelo Novo: "Quem está assistindo?" na abertura, com 2 perfis ou mais.
        state.loggedIn && v5 && state.profileCount >= 2 &&
            !com.iptv.app.ui.v5.V5ProfilesViewModel.askedThisLaunch -> "profiles"
        state.loggedIn -> "home"
        else -> "login"
    }
    // Telas de navegação respeitam a margem de overscan da TV; o player não
    // (vídeo de borda a borda — ele aplica a margem só nos controles).
    val safe = Modifier.fillMaxSize().padding(com.iptv.app.ui.common.LocalOverscanPadding.current)
    NavHost(navController = nav, startDestination = start) {
        composable("onboarding") {
            Box(safe) { OnboardingScreen(onAccepted = {
                nav.navigate(if (state.loggedIn) "home" else "login") {
                    popUpTo("onboarding") { inclusive = true }
                }
            }) }
        }
        composable("login") {
            Box(safe) { LoginScreen(onLogged = {
                // Instalação nova (ou novo login): já começa no Novo, sem o
                // aviso de "dá para voltar ao Legado".
                com.iptv.app.ui.v5.LayoutStore.dismissNotice(nav.context)
                nav.navigate("home") {
                    popUpTo("login") { inclusive = true }
                }
            }) }
        }
        composable("home") {
            Box(safe) { HomeScreen(
                request = homeRequest,
                onRequestConsumed = onHomeRequestConsumed,
                onPlay = { args -> nav.navigate(PlayerArgs.toRoute(args)) },
                onSwitchProfile = if (v5) ({ nav.navigate("profiles") }) else null,
                onLogout = {
                    nav.navigate("login") {
                        popUpTo("home") { inclusive = true }
                    }
                }
            ) }
        }
        composable("profiles") {
            androidx.compose.runtime.SideEffect { com.iptv.app.ui.v5.V5ProfilesViewModel.askedThisLaunch = true }
            val fromHome = nav.previousBackStackEntry?.destination?.route == "home"
            Box(safe) { com.iptv.app.ui.v5.V5ProfilesScreen(
                onDone = { changed ->
                    if (changed) com.iptv.app.ui.v5.V5ProfilesViewModel.pendingRefresh = true
                    if (fromHome) nav.popBackStack()
                    else nav.navigate("home") { popUpTo("profiles") { inclusive = true } }
                },
                onBack = if (fromHome) ({ nav.popBackStack() }) else null
            ) }
        }
        composable(PlayerArgs.ROUTE) { backStack ->
            val args = PlayerArgs.fromBackStack(backStack)
            PlayerScreen(args = args, onClose = { nav.popBackStack() })
        }
    }
}
