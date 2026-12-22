package com.iptv.app.ui.common

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.iptv.app.R
import com.iptv.app.domain.model.Category
import com.iptv.app.domain.model.ContentType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Categorias fixadas no topo (na ordem em que foram fixadas) e ocultas. */
data class CategoryLayoutState(
    val pinned: List<String> = emptyList(),
    val hidden: Set<String> = emptySet()
) {
    /**
     * Tira as ocultas e marca a posição das fixadas ([Category.pinRank]) —
     * [com.iptv.app.domain.model.sortedForDisplay] e as gavetas põem essas
     * primeiro.
     */
    fun apply(items: List<Category>): List<Category> {
        if (pinned.isEmpty() && hidden.isEmpty()) return items
        val visible = items.filterNot { key(it) in hidden }.map { c ->
            val rank = pinned.indexOf(key(c))
            if (rank >= 0) c.copy(pinRank = rank) else c
        }
        // Ordem do provedor mantida para as demais; fixadas vão para cima.
        return visible.sortedBy { it.pinRank }
    }

    fun isPinned(c: Category) = key(c) in pinned

    companion object {
        fun key(c: Category) = key(c.type, c.id)
        fun key(type: ContentType, id: String) = "${type.name}:$id"
    }
}

/**
 * Organização das categorias escolhida pelo usuário (fixar no topo, ocultar),
 * guardada no aparelho. Segurar OK numa categoria da gaveta abre as opções;
 * Configurações → Catálogo mostra de novo as ocultas.
 */
object CategoryLayout {
    private const val PREFS = "tartatv_categories"
    private const val KEY_PINNED = "pinned"
    private const val KEY_HIDDEN = "hidden"

    private val _state = MutableStateFlow(CategoryLayoutState())
    val state: StateFlow<CategoryLayoutState> = _state.asStateFlow()

    fun init(context: Context) {
        val p = prefs(context)
        _state.value = CategoryLayoutState(
            pinned = p.getString(KEY_PINNED, "").orEmpty().split('\n').filter { it.isNotBlank() },
            hidden = p.getString(KEY_HIDDEN, "").orEmpty().split('\n').filter { it.isNotBlank() }.toSet()
        )
    }

    fun togglePin(context: Context, c: Category) {
        val k = CategoryLayoutState.key(c)
        val s = _state.value
        save(context, s.copy(pinned = if (k in s.pinned) s.pinned - k else s.pinned + k))
    }

    fun hide(context: Context, c: Category) {
        val k = CategoryLayoutState.key(c)
        val s = _state.value
        save(context, s.copy(hidden = s.hidden + k, pinned = s.pinned - k))
    }

    fun showAll(context: Context) = save(context, _state.value.copy(hidden = emptySet()))

    private fun save(context: Context, s: CategoryLayoutState) {
        prefs(context).edit()
            .putString(KEY_PINNED, s.pinned.joinToString("\n"))
            .putString(KEY_HIDDEN, s.hidden.joinToString("\n"))
            .apply()
        _state.value = s
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Opções da categoria (segurar OK na gaveta): fixar no topo ou ocultar. */
@Composable
fun CategoryOptionsDialog(category: Category, pinned: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val first = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(category.name) },
        text = {
            Column {
                TextButton(
                    onClick = { CategoryLayout.togglePin(context, category); onDismiss() },
                    modifier = Modifier.fillMaxWidth().focusRequester(first)
                ) { Text(stringResource(if (pinned) R.string.category_unpin else R.string.category_pin)) }
                TextButton(
                    onClick = { CategoryLayout.hide(context, category); onDismiss() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.category_hide)) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.reminder_dismiss)) }
        }
    )
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}
