package com.iptv.app.ui.common

import com.iptv.app.domain.model.Category
import com.iptv.app.domain.model.ContentType
import com.iptv.app.domain.model.sortedForDisplay
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryLayoutStateTest {
    private fun c(id: String, name: String, type: ContentType = ContentType.LIVE) = Category(id, name, type = type)
    private val items = listOf(c("1", "Abertos"), c("2", "Esportes"), c("3", "Filmes"), c("4", "Notícias"))

    @Test fun `sem organizacao devolve a mesma lista`() =
        assertEquals(items, CategoryLayoutState().apply(items))

    @Test fun `ocultas saem e fixadas sobem na ordem em que foram fixadas`() {
        val s = CategoryLayoutState(pinned = listOf("LIVE:4", "LIVE:2"), hidden = setOf("LIVE:3"))
        assertEquals(listOf("4", "2", "1"), s.apply(items).map { it.id })
        // A ordem alfabética do Ao Vivo respeita as fixadas.
        assertEquals(listOf("4", "2", "1"), s.apply(items).sortedForDisplay().map { it.id })
    }

    @Test fun `mesma id em outro tipo nao e afetada`() {
        val movies = listOf(c("3", "Ação", ContentType.MOVIE))
        val s = CategoryLayoutState(hidden = setOf("LIVE:3"))
        assertEquals(movies, s.apply(movies))
    }
}
