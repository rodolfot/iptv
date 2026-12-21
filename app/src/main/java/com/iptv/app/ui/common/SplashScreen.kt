package com.iptv.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.remember
import com.iptv.app.ui.theme.LocalAppPalette

/**
 * Splash com a marca (#53) se desenhando. Mostrado enquanto o RootViewModel ainda não emitiu o primeiro
 * estado do DataStore — em TVs lentas isso leva ~1-2s e antes mostrava uma
 * tela preta.
 */
@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandBackground),
        contentAlignment = Alignment.Center
    ) {
        BrandLoader()
    }
}

/** Fundo da aparência em uso (#55) com um leve halo no centro. */
val BrandBackground: Brush
    @Composable get() {
        val c = LocalAppPalette.current
        return remember(c) { Brush.radialGradient(listOf(c.backgroundGlow, c.background)) }
    }
