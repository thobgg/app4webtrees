package de.bgghome.webtrees.nativ.desk

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.util.concurrent.ConcurrentHashMap

/**
 * Farbige Symbole der Desktop-Oberflaeche (src/bilder/symbole, 64 x 64 Pixel, gezeigt in 32 dp - scharf bis 200 %).
 * Herkunft und Lizenz: src/bilder/symbole/LIZENZ.txt.
 */
actual object Symbole {
    private val geladen = ConcurrentHashMap<String, java.util.Optional<ImageBitmap>>()

    /** Das Symbol [name] (ohne Endung) oder null, wenn es fehlt - dann zeichnet der Aufrufer sein einfarbiges Symbol. */
    actual fun bild(name: String): ImageBitmap? = geladen.getOrPut(name) {
        java.util.Optional.ofNullable(runCatching {
            Symbole::class.java.classLoader?.getResourceAsStream("symbole/$name.png")?.use {
                org.jetbrains.skia.Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap()
            }
        }.getOrNull())
    }.orElse(null)
}
