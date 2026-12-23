package com.iptv.app.ui.v5

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.iptv.app.R
import com.iptv.app.data.prefs.Profile
import com.iptv.app.premium.PremiumFeature
import com.iptv.app.ui.common.FormFactor
import com.iptv.app.ui.common.rememberLiteMode
import com.iptv.app.ui.common.rememberTvDim
import com.iptv.app.ui.parental.ParentalPinDialog
import com.iptv.app.ui.premium.rememberHasPremium
import com.iptv.app.ui.settings.ProfilesScreen
import com.iptv.app.ui.settings.SettingsViewModel
import com.iptv.app.ui.theme.LocalAppPalette
import kotlinx.coroutines.delay

/**
 * "Quem está assistindo?" do modelo Novo: na abertura (com 2 perfis ou mais)
 * e pelo avatar do topo. Sair de um perfil Infantil para outro pede o PIN.
 * "Novo perfil" e "Gerenciar perfis" abrem a tela de perfis de sempre (com o
 * limite do plano gratuito).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun V5ProfilesScreen(
    onDone: (changed: Boolean) -> Unit,
    onBack: (() -> Unit)?,
    vm: V5ProfilesViewModel = hiltViewModel()
) {
    val p = LocalAppPalette.current
    val dim = rememberTvDim()
    val phone = dim.formFactor == FormFactor.Phone
    val s by vm.state.collectAsState()
    val unlimited = rememberHasPremium(PremiumFeature.UNLIMITED_PROFILES)
    var manage by remember { mutableStateOf(false) }
    var pinFor by remember { mutableStateOf<Profile?>(null) }
    val settings = s ?: return
    val active = vm.active(settings)

    if (manage) {
        val settingsVm: SettingsViewModel = hiltViewModel()
        ProfilesScreen(
            vm = settingsVm,
            settingsStoreFlow = vm.settingsFlow,
            onClose = { manage = false },
            onProfileActivated = { manage = false; onDone(true) }
        )
        return
    }
    if (onBack != null) BackHandler(onBack = onBack)

    fun choose(target: Profile) {
        if (target.id == active?.id) { onDone(false); return }
        // Infantil → outro perfil: só com o PIN.
        if (active?.kids == true && !target.kids && !settings.parentalPin.isNullOrBlank()) {
            pinFor = target
            return
        }
        vm.activate(target.id) { onDone(true) }
    }

    pinFor?.let { target ->
        ParentalPinDialog(
            expectedPin = settings.parentalPin,
            onUnlocked = { pinFor = null; vm.activate(target.id) { onDone(true) } },
            onCancel = { pinFor = null }
        )
    }

    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (!dim.useTouchUi) { delay(80); runCatching { first.requestFocus() } } }
    val profiles = settings.profiles
    val tile: Dp = if (phone) 88.dp else 120.dp

    Column(
        Modifier
            .fillMaxSize()
            .background(p.background)
            .verticalScroll(rememberScrollState())
            .padding(dim.ScreenPadding, 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        com.iptv.app.ui.common.AnimatedTartaLogo(size = 44.dp)
        Text(
            stringResource(R.string.v5_who_watching), color = p.text,
            style = (if (phone) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge).copy(fontWeight = FontWeight.Bold)
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(if (phone) 18.dp else 32.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            profiles.forEachIndexed { i, prof ->
                ProfileTile(
                    name = prof.name,
                    meta = when {
                        prof.kids -> stringResource(R.string.v5_kids_locked)
                        prof.id == active?.id -> stringResource(R.string.v5_current_profile)
                        else -> null
                    },
                    color = V5AvatarColors[i % V5AvatarColors.size],
                    locked = prof.kids,
                    size = tile,
                    modifier = if (prof.id == active?.id || (active == null && i == 0)) Modifier.focusRequester(first) else Modifier,
                    onClick = { choose(prof) }
                )
            }
            // Perfil Infantil não cria nem edita perfis.
            if (active?.kids != true) {
                val canAdd = unlimited || profiles.size < PremiumFeature.FREE_PROFILE_LIMIT
                ProfileTile(
                    name = stringResource(R.string.v5_new_profile),
                    meta = if (unlimited) null else if (canAdd) stringResource(R.string.v5_free_limit_short, PremiumFeature.FREE_PROFILE_LIMIT)
                        else stringResource(R.string.v5_unlimited_premium),
                    color = p.surfaceVariant,
                    icon = Icons.Filled.Add,
                    size = tile,
                    onClick = { manage = true }
                )
            }
        }
        if (active?.kids != true) {
            V5Button(stringResource(R.string.v5_manage_profiles), { manage = true }, icon = Icons.Filled.ManageAccounts, primary = false)
        }
    }
}

@Composable
private fun ProfileTile(
    name: String,
    meta: String?,
    color: Color,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    locked: Boolean = false,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    val p = LocalAppPalette.current
    val lite = rememberLiteMode()
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused && !lite) 1.08f else 1f, label = "tile")
    Column(
        modifier
            .width(size + 40.dp)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier
                .scale(scale)
                .size(size)
                .border(if (focused) 4.dp else 0.dp, if (focused) p.text else Color.Transparent, CircleShape)
                .padding(if (focused) 6.dp else 0.dp)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) Icon(icon, null, tint = p.text, modifier = Modifier.size(size / 2.5f))
            else Text(
                name.trim().take(1).uppercase(), color = Color.White,
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold)
            )
            if (locked) Icon(
                Icons.Filled.Lock, null, tint = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).size(20.dp)
            )
        }
        Text(name, color = if (focused) p.text else p.textSecondary, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        if (meta != null) Text(meta, color = p.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 2, textAlign = TextAlign.Center)
    }
}
