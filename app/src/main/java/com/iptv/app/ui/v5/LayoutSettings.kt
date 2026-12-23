package com.iptv.app.ui.v5

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.iptv.app.R
import com.iptv.app.ui.theme.LocalAppPalette

/** Configurações → Aparência → Modelo de telas: Novo ou Legado, troca na hora. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LayoutSettingsContent() {
    val ctx = LocalContext.current
    val chosen by LayoutStore.layout.collectAsState()
    Spacer(Modifier.height(8.dp))
    Text(
        stringResource(R.string.layout_title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AppLayout.entries.forEach { l ->
            LayoutPreview(l, selected = l == chosen) { LayoutStore.set(ctx, l) }
        }
    }
    Text(
        stringResource(R.string.layout_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun LayoutPreview(layout: AppLayout, selected: Boolean, onClick: () -> Unit) {
    val p = LocalAppPalette.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val ring = when {
        focused -> MaterialTheme.colorScheme.primary
        selected -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        else -> Color.Transparent
    }
    Column(
        modifier = Modifier
            .width(240.dp)
            .clip(shape)
            .border(3.dp, ring, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Miniatura: o Novo com destaque grande e fileiras; o Legado com
        // abas no topo e grade de cartões.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(p.background)
                .padding(8.dp)
        ) {
            if (layout == AppLayout.NEW) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(6.dp))
                            .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(p.surfaceVariant, p.primaryContainer)))
                    ) {
                        Box(Modifier.padding(6.dp).width(30.dp).height(8.dp).background(p.primary, RoundedCornerShape(4.dp)).align(Alignment.BottomStart))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(4) { Box(Modifier.width(44.dp).height(26.dp).background(p.surfaceHigh, RoundedCornerShape(4.dp))) }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(5) { i -> Box(Modifier.width(26.dp).height(7.dp).background(if (i == 0) p.primary else p.surfaceVariant, RoundedCornerShape(3.dp))) }
                    }
                    repeat(2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(5) { Box(Modifier.width(34.dp).height(28.dp).background(p.surfaceHigh, RoundedCornerShape(4.dp))) }
                        }
                    }
                }
            }
            if (selected) {
                Icon(
                    Icons.Filled.CheckCircle, contentDescription = null, tint = p.primary,
                    modifier = Modifier.align(Alignment.TopEnd).size(18.dp)
                )
            }
        }
        Text(
            stringResource(if (layout == AppLayout.NEW) R.string.layout_new else R.string.layout_legacy),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            stringResource(if (layout == AppLayout.NEW) R.string.layout_new_desc else R.string.layout_legacy_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3
        )
    }
}

/**
 * Aviso único, na primeira abertura do Início depois da atualização para a
 * 5.0: o app está no Novo e dá para voltar ao Legado.
 */
@Composable
fun LayoutNoticeHost() {
    val ctx = LocalContext.current
    val pending by LayoutStore.noticePending.collectAsState()
    if (!pending) return
    AlertDialog(
        onDismissRequest = { LayoutStore.dismissNotice(ctx) },
        title = { Text(stringResource(R.string.layout_notice_title)) },
        text = { Text(stringResource(R.string.layout_notice_body)) },
        confirmButton = {
            TextButton(onClick = { LayoutStore.dismissNotice(ctx) }) { Text(stringResource(R.string.layout_notice_ok)) }
        },
        dismissButton = {
            TextButton(onClick = {
                LayoutStore.set(ctx, AppLayout.LEGACY)
                LayoutStore.dismissNotice(ctx)
            }) { Text(stringResource(R.string.layout_notice_legacy)) }
        }
    )
}
