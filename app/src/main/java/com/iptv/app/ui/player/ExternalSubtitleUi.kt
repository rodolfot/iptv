@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.iptv.app.ui.player

import android.content.ActivityNotFoundException
import android.net.Uri
import android.provider.OpenableColumns
import android.view.Gravity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.media3.common.Player
import androidx.media3.ui.SubtitleView
import com.iptv.app.R
import com.iptv.app.data.prefs.SubtitleStyle
import com.iptv.app.subtitle.SubtitleFile
import com.iptv.app.subtitle.SubtitleReceiver
import com.iptv.app.ui.common.Dialog
import com.iptv.app.ui.common.TouchableButton
import com.iptv.app.ui.common.TvSafeTextField
import com.iptv.app.ui.premium.PremiumQrCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Desenha a legenda externa (#45) por cima do vídeo, sincronizada com a
 * posição do player menos o atraso escolhido. Mesmo tamanho e estilo da
 * legenda normal (Configurações).
 */
@Composable
fun ExternalSubtitleOverlay(
    player: Player,
    subtitle: ExternalSubtitle,
    scalePercent: Int,
    style: SubtitleStyle,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = remember { SubtitleView(context) }
    LaunchedEffect(scalePercent, style) { applySubtitleStyle(view, scalePercent, style) }
    LaunchedEffect(subtitle, player) {
        while (isActive) {
            val positionUs = (player.currentPosition - subtitle.offsetMs) * 1000L
            view.setCues(subtitle.track.at(positionUs))
            delay(80)
        }
    }
    DisposableEffect(view) { onDispose { view.setCues(emptyList()) } }
    AndroidView(factory = { view }, modifier = modifier.fillMaxSize())
}

private enum class SubtitleMessage { LOADING, LOADED, INVALID, DOWNLOAD_FAILED, NO_PICKER }

/**
 * "Legenda externa" (#45): arquivo (seletor do Android), endereço, ou envio
 * pelo celular via QR code; e o ajuste de atraso. Fica no topo da tela e sem
 * escurecer o vídeo, para ver a legenda enquanto ajusta.
 */
@Composable
fun ExternalSubtitleDialog(
    vm: PlayerViewModel,
    item: PlayableItem,
    current: ExternalSubtitle?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<Pair<SubtitleMessage, String>?>(null) }
    var editingUrl by remember { mutableStateOf(false) }
    var url by remember { mutableStateOf("") }
    var phoneUrl by remember { mutableStateOf<String?>(null) }
    var phoneChecked by remember { mutableStateOf(false) }
    val currentItem by rememberUpdatedState(item)
    val minusFocus = remember { FocusRequester() }
    val pickFocus = remember { FocusRequester() }
    val urlButtonFocus = remember { FocusRequester() }
    val urlFieldFocus = remember { FocusRequester() }
    // Botão que some (endereço, carregar, remover) leva o foco junto; sem
    // isto o foco caía no "−0,5 s" e o próximo OK mexia no atraso.
    var focusNext by remember { mutableStateOf<FocusRequester?>(null) }
    LaunchedEffect(focusNext) {
        val target = focusNext ?: return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        runCatching { target.requestFocus() }
        focusNext = null
    }

    fun report(ok: Boolean, name: String, failure: SubtitleMessage = SubtitleMessage.INVALID) {
        message = if (ok) SubtitleMessage.LOADED to name else failure to ""
    }

    // Receptor do celular: no ar só enquanto este diálogo está aberto.
    val page = SubtitleReceiver.Page(
        title = stringResource(R.string.ext_sub_page_title),
        hint = stringResource(R.string.ext_sub_page_hint),
        button = stringResource(R.string.ext_sub_page_button),
        sending = stringResource(R.string.ext_sub_page_sending),
        done = stringResource(R.string.ext_sub_page_done),
        failed = stringResource(R.string.ext_sub_page_failed)
    )
    val receiver = remember {
        SubtitleReceiver(page) { name, bytes ->
            val ok = runBlocking { vm.importSubtitle(currentItem, name, bytes) }
            scope.launch { report(ok, name) }
            ok
        }
    }
    LaunchedEffect(receiver) {
        phoneUrl = withContext(Dispatchers.IO) { receiver.start(context.applicationContext) }
        phoneChecked = true
    }
    DisposableEffect(receiver) { onDispose { receiver.stop() } }

    var pickerOpenedAt by remember { mutableStateOf(0L) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) {
            // Voltou vazio quase na hora: o "seletor" era um stub que fecha
            // sozinho (comum em TV) — avisa em vez de não acontecer nada.
            if (android.os.SystemClock.elapsedRealtime() - pickerOpenedAt < 1_000L) {
                message = SubtitleMessage.NO_PICKER to ""
            }
            return@rememberLauncherForActivityResult
        }
        message = SubtitleMessage.LOADING to ""
        scope.launch {
            val (name, bytes) = withContext(Dispatchers.IO) { readDocument(context, uri) }
            val ok = bytes != null && vm.importSubtitle(currentItem, name, bytes)
            report(ok, name)
        }
    }

    LaunchedEffect(Unit) { focusNext = if (current != null) minusFocus else pickFocus }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // Topo da tela e sem escurecer: a legenda (embaixo) continua visível.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        LaunchedEffect(window) {
            window?.setDimAmount(0f)
            window?.setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .padding(top = 16.dp, start = 12.dp, end = 12.dp)
                .widthIn(max = 760.dp)
        ) {
            // Celular em pé: QR embaixo em vez de ao lado.
            val narrow = LocalConfiguration.current.screenWidthDp < 600
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(stringResource(R.string.player_ext_sub), style = MaterialTheme.typography.titleMedium)
                val leftPane: @Composable (Modifier) -> Unit = { mod ->
                    Column(
                        modifier = mod,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            if (current != null) stringResource(R.string.ext_sub_current, current.name)
                            else stringResource(R.string.ext_sub_current, stringResource(R.string.ext_sub_none)),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2
                        )
                        if (current != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TouchableButton(
                                    onClick = { vm.shiftExternalSubtitle(-OFFSET_STEP_MS) },
                                    compact = true,
                                    modifier = Modifier.focusRequester(minusFocus)
                                ) { Text(formatOffset(-OFFSET_STEP_MS)) }
                                Text(
                                    stringResource(R.string.ext_sub_delay, formatOffset(current.offsetMs)),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(150.dp)
                                )
                                TouchableButton(
                                    onClick = { vm.shiftExternalSubtitle(OFFSET_STEP_MS) },
                                    compact = true
                                ) { Text(formatOffset(OFFSET_STEP_MS)) }
                            }
                        }
                        TouchableButton(
                            onClick = {
                                if (!hasDocumentPicker(context)) {
                                    message = SubtitleMessage.NO_PICKER to ""
                                } else {
                                    try {
                                        pickerOpenedAt = android.os.SystemClock.elapsedRealtime()
                                        picker.launch(arrayOf("*/*"))
                                    } catch (_: ActivityNotFoundException) {
                                        message = SubtitleMessage.NO_PICKER to ""
                                    }
                                }
                            },
                            compact = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(pickFocus)
                        ) { Text(stringResource(R.string.ext_sub_pick_file)) }
                        if (editingUrl) {
                            TvSafeTextField(
                                value = url,
                                onValueChange = { url = it },
                                label = stringResource(R.string.ext_sub_url_label),
                                modifier = Modifier.fillMaxWidth().focusRequester(urlFieldFocus)
                            )
                            TouchableButton(
                                onClick = {
                                    message = SubtitleMessage.LOADING to ""
                                    scope.launch {
                                        val ok = vm.importSubtitleFromUrl(currentItem, url)
                                        report(ok, url.substringAfterLast('/'), SubtitleMessage.DOWNLOAD_FAILED)
                                        if (ok) {
                                            editingUrl = false
                                            focusNext = urlButtonFocus
                                        }
                                    }
                                },
                                compact = true,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(stringResource(R.string.ext_sub_load)) }
                        } else {
                            TouchableButton(
                                onClick = {
                                    editingUrl = true
                                    focusNext = urlFieldFocus
                                },
                                compact = true,
                                modifier = Modifier.fillMaxWidth().focusRequester(urlButtonFocus)
                            ) { Text(stringResource(R.string.ext_sub_enter_url)) }
                        }
                        if (current != null) {
                            TouchableButton(
                                onClick = {
                                    vm.removeExternalSubtitle()
                                    focusNext = pickFocus
                                },
                                compact = true,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(stringResource(R.string.ext_sub_remove)) }
                        }
                        message?.let { (kind, name) ->
                            Text(
                                when (kind) {
                                    SubtitleMessage.LOADING -> stringResource(R.string.ext_sub_loading)
                                    SubtitleMessage.LOADED -> stringResource(R.string.ext_sub_loaded, name)
                                    SubtitleMessage.INVALID -> stringResource(R.string.ext_sub_invalid)
                                    SubtitleMessage.DOWNLOAD_FAILED -> stringResource(R.string.ext_sub_download_failed)
                                    SubtitleMessage.NO_PICKER -> stringResource(R.string.ext_sub_no_picker)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (kind == SubtitleMessage.LOADED || kind == SubtitleMessage.LOADING)
                                    MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                val rightPane: @Composable (Modifier) -> Unit = { mod ->
                    Column(
                        modifier = mod,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(stringResource(R.string.ext_sub_phone_title), style = MaterialTheme.typography.labelLarge)
                        val link = phoneUrl
                        if (link != null) {
                            PremiumQrCode(link, size = 150.dp)
                            Text(
                                stringResource(R.string.ext_sub_phone_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        } else if (phoneChecked) {
                            Text(
                                stringResource(R.string.ext_sub_no_network),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                if (narrow) {
                    leftPane(Modifier.fillMaxWidth())
                    rightPane(Modifier.fillMaxWidth().padding(top = 8.dp))
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        leftPane(Modifier.weight(1f))
                        rightPane(Modifier.width(220.dp))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TouchableButton(onClick = onDismiss, compact = true) {
                        Text(stringResource(R.string.close))
                    }
                }
            }
        }
    }
}

private const val OFFSET_STEP_MS = 500L


private fun formatOffset(ms: Long): String =
    String.format(Locale.getDefault(), "%+.1f s", ms / 1000.0)

/** Há um seletor de arquivos de verdade? Android TV costuma ter só um stub
 *  (`frameworkpackagestubs`) que fecha na hora sem escolher nada. */
private fun hasDocumentPicker(context: android.content.Context): Boolean {
    val intent = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT)
        .addCategory(android.content.Intent.CATEGORY_OPENABLE)
        .setType("*/*")
    val info = context.packageManager.resolveActivity(intent, 0) ?: return false
    return !info.activityInfo.packageName.contains("stub", ignoreCase = true)
}

/** Nome e conteúdo do arquivo escolhido; bytes null se passar do limite. */
private fun readDocument(context: android.content.Context, uri: Uri): Pair<String, ByteArray?> {
    val resolver = context.contentResolver
    val name = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment ?: "legenda"
    val bytes = runCatching {
        resolver.openInputStream(uri)?.use { input ->
            val buf = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(chunk)
                if (n < 0) break
                buf.write(chunk, 0, n)
                if (buf.size() > SubtitleFile.MAX_BYTES) return@use null
            }
            buf.toByteArray()
        }
    }.getOrNull()
    return name to bytes
}
