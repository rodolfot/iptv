package com.iptv.app.data.cache

import com.iptv.app.data.db.CategoryCacheDao
import com.iptv.app.data.db.LiveCacheDao
import com.iptv.app.data.db.MovieCacheDao
import com.iptv.app.data.prefs.SettingsStore
import com.iptv.app.domain.model.ContentType
import com.iptv.app.ui.parental.ParentalSession
import com.iptv.app.ui.player.PlayerArgs
import com.iptv.app.ui.player.PlayerKind
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** O que pode aparecer agora: controle parental + perfil infantil. */
data class ContentRules(
    private val adult: Set<Pair<ContentType, String>>,
    private val kids: Boolean,
    private val kidsAllowed: Set<String>,
    private val unlocked: Boolean
) {
    fun isVisible(type: ContentType, categoryId: String?): Boolean {
        if (kids && kidsAllowed.isNotEmpty()) return "${type.name.lowercase()}:$categoryId" in kidsAllowed
        val isAdult = categoryId != null && (type to categoryId) in adult
        return !isAdult || (unlocked && !kids)
    }
}

enum class ContentAccess { ALLOWED, NEEDS_PIN, BLOCKED }

/**
 * Regra única para o conteúdo que chega sem passar pelas telas de categoria —
 * busca, busca global da TV, deep links e voz. Essas entradas abriam canais e
 * filmes adultos sem pedir o PIN (#52).
 */
@Singleton
class ContentGuard @Inject constructor(
    private val categories: CategoryCacheDao,
    private val live: LiveCacheDao,
    private val movies: MovieCacheDao,
    private val settings: SettingsStore
) {
    /** [ignoreUnlock]: fora do app (busca da TV) o desbloqueio de 1h não vale. */
    suspend fun rules(ignoreUnlock: Boolean = false): ContentRules {
        val s = settings.flow.first()
        val profile = s.profiles.firstOrNull { it.id == s.activeProfileId }
        val adult = ContentType.entries.flatMap { type ->
            categories.get(type).filter { it.isAdult }.map { type to it.id }
        }.toSet()
        return ContentRules(
            adult = adult,
            kids = profile?.kids == true,
            kidsAllowed = profile?.allowedCategories.orEmpty(),
            unlocked = !ignoreUnlock && ParentalSession().isUnlocked()
        )
    }

    /** Decide pela categoria do catálogo, nunca pela que veio no link. */
    suspend fun access(args: PlayerArgs): ContentAccess {
        val s = settings.flow.first()
        val kids = s.profiles.firstOrNull { it.id == s.activeProfileId }?.kids == true
        val (type, known, categoryId) = when (args.kind) {
            PlayerKind.LIVE -> live.getById(args.streamId)
                .let { Triple(ContentType.LIVE, it != null, it?.categoryId) }
            PlayerKind.MOVIE -> movies.getById(args.streamId)
                .let { Triple(ContentType.MOVIE, it != null, it?.categoryId) }
            PlayerKind.EPISODE -> Triple(ContentType.SERIES, false, null)
        }
        val locked = !ParentalSession().isUnlocked()
        return when {
            // Fora do catálogo não dá para saber se é adulto: na dúvida, protege.
            !known && kids -> ContentAccess.BLOCKED
            !known -> if (locked && !s.parentalPin.isNullOrBlank()) ContentAccess.NEEDS_PIN
                else ContentAccess.ALLOWED
            rules().isVisible(type, categoryId) -> ContentAccess.ALLOWED
            kids -> ContentAccess.BLOCKED
            else -> ContentAccess.NEEDS_PIN
        }
    }
}
