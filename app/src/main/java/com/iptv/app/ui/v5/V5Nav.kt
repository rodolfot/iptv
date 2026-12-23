package com.iptv.app.ui.v5

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iptv.app.R
import com.iptv.app.ui.common.AnimatedTartaLogo
import com.iptv.app.ui.common.rememberTvDim
import com.iptv.app.ui.theme.LocalAppPalette
import kotlinx.coroutines.delay

/** Aba do menu do modelo Novo. */
data class V5Tab(val key: String, val label: Int, val icon: ImageVector)

/** Botão redondo só com ícone (voltar, ajustes, microfone). */
@Composable
fun V5IconButton(icon: ImageVector, contentDescription: String?, onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false) {
    val p = LocalAppPalette.current
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                when {
                    focused -> p.text
                    selected -> p.primary
                    else -> p.text.copy(alpha = 0.10f)
                }
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, contentDescription,
            tint = when {
                focused -> p.background
                selected -> p.onPrimary
                else -> p.text
            },
            modifier = Modifier.size(22.dp)
        )
    }
}

/** Relógio do topo, atualizado a cada 20 s. */
@Composable
fun V5Clock(modifier: Modifier = Modifier) {
    val p = LocalAppPalette.current
    val ctx = LocalContext.current
    val fmt = remember { android.text.format.DateFormat.getTimeFormat(ctx) }
    var text by remember { mutableStateOf(fmt.format(java.util.Date())) }
    LaunchedEffect(Unit) { while (true) { delay(20_000); text = fmt.format(java.util.Date()) } }
    Text(text, color = p.text, style = MaterialTheme.typography.titleMedium, modifier = modifier)
}

/**
 * Topo do modelo Novo na TV: logo, menu em pílulas (entrar no menu pelo D-pad
 * cai sempre na aba ativa), relógio, ajustes e o avatar do perfil.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun V5TopBar(
    tabs: List<V5Tab>,
    selectedKey: String,
    onSelected: (String) -> Unit,
    onBack: (() -> Unit)?,
    profileName: String?,
    onProfile: (() -> Unit)?,
    showSettings: Boolean
) {
    val dim = rememberTvDim()
    val p = LocalAppPalette.current
    val menuTabs = tabs.filter { it.key != "settings" }
    val requesters = remember(menuTabs.size) { List(menuTabs.size) { FocusRequester() } }
    val selectedIndex = menuTabs.indexOfFirst { it.key == selectedKey }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = dim.ScreenPadding, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (onBack != null) {
            V5IconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack)
        }
        AnimatedTartaLogo(size = 36.dp)
        Row(
            Modifier
                .weight(1f)
                .focusProperties {
                    enter = { if (selectedIndex >= 0) requesters[selectedIndex] else FocusRequester.Default }
                }
                .focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            menuTabs.forEachIndexed { i, t ->
                V5Pill(
                    text = stringResource(t.label),
                    selected = t.key == selectedKey,
                    onClick = { onSelected(t.key) },
                    modifier = Modifier.focusRequester(requesters[i])
                )
            }
        }
        V5Clock()
        if (showSettings) {
            V5IconButton(
                Icons.Filled.Settings, stringResource(R.string.tab_settings),
                { onSelected("settings") }, selected = selectedKey == "settings"
            )
        }
        if (profileName != null) {
            var focused by remember { mutableStateOf(false) }
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(if (focused) p.text else Color.Transparent)
                    .padding(3.dp)
                    .onFocusChanged { focused = it.isFocused }
                    .then(if (onProfile != null) Modifier.clickable(onClick = onProfile) else Modifier)
            ) { V5Avatar(profileName, 34.dp) }
        }
    }
}

/** Grupo de abas do celular: o item da barra de baixo pode cobrir mais de uma aba. */
data class V5PhoneItem(val keys: List<String>, val label: Int, val icon: ImageVector)

/** Topo enxuto do celular/central: voltar, logo, ajustes e perfil. */
@Composable
fun V5PhoneTopBar(
    onBack: (() -> Unit)?,
    profileName: String?,
    onProfile: (() -> Unit)?,
    onSettings: (() -> Unit)?,
    settingsSelected: Boolean
) {
    val dim = rememberTvDim()
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .padding(horizontal = dim.ScreenPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (onBack != null) V5IconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack)
        AnimatedTartaLogo(size = 32.dp)
        Spacer(Modifier.weight(1f))
        if (onSettings != null) V5IconButton(Icons.Filled.Settings, stringResource(R.string.tab_settings), onSettings, selected = settingsSelected)
        if (profileName != null) {
            Box(Modifier.clip(CircleShape).then(if (onProfile != null) Modifier.clickable(onClick = onProfile) else Modifier)) {
                V5Avatar(profileName, 34.dp)
            }
        }
    }
}

/** Barra de baixo do celular/central (até 5 itens). */
@Composable
fun V5BottomBar(items: List<V5PhoneItem>, selectedKey: String, onSelected: (String) -> Unit) {
    val p = LocalAppPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .background(p.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .height(72.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            val selected = selectedKey in item.keys
            Column(
                Modifier
                    .weight(1f)
                    .clickable { onSelected(item.keys.first()) }
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) p.primary.copy(alpha = 0.22f) else Color.Transparent)
                        .padding(horizontal = 14.dp, vertical = 3.dp)
                ) {
                    Icon(item.icon, null, tint = if (selected) p.primary else p.textSecondary, modifier = Modifier.size(22.dp))
                }
                Text(
                    stringResource(item.label),
                    color = if (selected) p.text else p.textSecondary,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
                    maxLines = 2,
                    lineHeight = 12.sp,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

/** Segmentos dentro de um item da barra (Filmes | Séries, Favoritos | Lista). */
@Composable
fun V5Segments(options: List<Pair<String, Int>>, selectedKey: String, onSelected: (String) -> Unit) {
    if (options.size < 2) return
    val dim = rememberTvDim()
    LazyRow(
        Modifier.fillMaxWidth().padding(horizontal = dim.ScreenPadding, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(options) { (key, label) ->
            V5Pill(stringResource(label), selected = key == selectedKey, onClick = { onSelected(key) })
        }
    }
    Spacer(Modifier.width(0.dp))
}
