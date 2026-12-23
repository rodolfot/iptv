package com.iptv.app.ui.v5

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.app.data.prefs.AppSettings
import com.iptv.app.data.prefs.Profile
import com.iptv.app.data.prefs.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Perfis da casa para o topo (avatar) e a tela "Quem está assistindo?". */
@HiltViewModel
class V5ProfilesViewModel @Inject constructor(
    private val settings: SettingsStore
) : ViewModel() {
    val settingsFlow = settings.flow
    val state: StateFlow<AppSettings?> = settings.flow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun activate(id: String, onDone: () -> Unit) {
        viewModelScope.launch {
            settings.activateProfile(id)
            onDone()
        }
    }

    fun active(s: AppSettings?): Profile? =
        s?.profiles?.firstOrNull { it.id == s.activeProfileId }

    companion object {
        /**
         * "Quem está assistindo?" só aparece uma vez por abertura do app (não
         * ao voltar do segundo plano). Estático: vale para o processo.
         */
        @Volatile var askedThisLaunch: Boolean = false

        /** Trocou de perfil: o Início recarrega as categorias (como no Legado). */
        @Volatile var pendingRefresh: Boolean = false
    }
}
