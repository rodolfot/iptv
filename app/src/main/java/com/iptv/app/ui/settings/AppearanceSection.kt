package com.iptv.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iptv.app.R
import com.iptv.app.premium.PremiumFeature
import com.iptv.app.ui.common.TartaLogoMark
import com.iptv.app.ui.premium.PremiumPaywallDialog
import com.iptv.app.ui.premium.rememberHasPremium
import com.iptv.app.ui.theme.AppPalettes
import com.iptv.app.ui.theme.AppThemeId
import com.iptv.app.ui.theme.LocalAppPalette
import com.iptv.app.ui.theme.LocalAppTheme
import com.iptv.app.ui.theme.ThemeStore

/**
 * Configurações → Aparência (#55): uma miniatura de cada aparência, com as
 * cores e a marca dela. Escolher troca na hora; as do Premium mostram o
 * cadeado e abrem o "Seja Premium".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSettingsContent() {
    val ctx = LocalContext.current
    val chosen by ThemeStore.theme.collectAsState()
    val hasThemes = rememberHasPremium(PremiumFeature.THEMES)
    val inUse = LocalAppTheme.current
    var paywall by remember { mutableStateOf(false) }
    if (paywall) PremiumPaywallDialog(PremiumFeature.THEMES, onDismiss = { paywall = false })

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AppThemeId.entries.forEach { id ->
            val locked = id.premium && !hasThemes
            ThemePreview(
                id = id,
                selected = id == inUse,
                locked = locked,
                onClick = { if (locked) paywall = true else ThemeStore.set(ctx, id) }
            )
        }
    }
    if (chosen != inUse) {
        // Escolhida no Premium, mas a chave não vale mais: voltou para a Nova.
        Text(
            stringResource(R.string.theme_fallback, stringResource(chosen.label)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Text(
        stringResource(R.string.theme_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun ThemePreview(id: AppThemeId, selected: Boolean, locked: Boolean, onClick: () -> Unit) {
    val p = AppPalettes.of(id)
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val ring = when {
        focused -> MaterialTheme.colorScheme.primary
        selected -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        else -> Color.Transparent
    }
    Column(
        modifier = Modifier
            .width(168.dp)
            .clip(shape)
            .border(3.dp, ring, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Miniatura: fundo, um cartão, o botão principal e a marca da aparência.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(p.background)
                .padding(8.dp)
        ) {
            CompositionLocalProvider(LocalAppTheme provides id, LocalAppPalette provides p) {
                TartaLogoMark(size = 22.dp, modifier = Modifier.align(Alignment.TopStart))
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(p.surfaceVariant)
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(Modifier.width(70.dp).height(5.dp).background(p.text, RoundedCornerShape(3.dp)))
                Box(Modifier.width(48.dp).height(4.dp).background(p.textSecondary, RoundedCornerShape(2.dp)))
                Box(Modifier.width(44.dp).height(12.dp).background(p.primary, RoundedCornerShape(6.dp)))
            }
            if (selected || locked) {
                Icon(
                    if (locked) Icons.Filled.Lock else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = if (locked) p.textSecondary else p.primary,
                    modifier = Modifier.align(Alignment.TopEnd).size(18.dp)
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(id.label) + if (id.premium) " · Premium" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
