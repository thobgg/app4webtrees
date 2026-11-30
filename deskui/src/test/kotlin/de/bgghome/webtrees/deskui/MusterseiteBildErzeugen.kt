package de.bgghome.webtrees.deskui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/**
 * Erzeugt die Musterseite aller vier Fassungen als PNG, ohne Bildschirm.
 * Nur mit WT_MUSTER=<Zieldatei.png>: ./gradlew :deskui:test --tests '*MusterseiteBildErzeugen*' --rerun
 */
class MusterseiteBildErzeugen {
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun musterseite() {
        val ziel = System.getenv("WT_MUSTER") ?: return
        val b = 720; val h = 640
        val szene = ImageComposeScene(2 * b, 2 * h, Density(1f)) {
            Column {
                Row {
                    Musterseite(Bausatz.Windows11, dunkel = false, Modifier.size(b.dp, h.dp))
                    Musterseite(Bausatz.GnomeKlassisch, dunkel = false, Modifier.size(b.dp, h.dp))
                }
                Row {
                    Musterseite(Bausatz.Windows11, dunkel = true, Modifier.size(b.dp, h.dp))
                    Musterseite(Bausatz.GnomeKlassisch, dunkel = true, Modifier.size(b.dp, h.dp))
                }
            }
        }
        var bild = szene.render(0)
        for (t in 1..5) bild = szene.render(t * 100_000_000L)
        File(ziel).writeBytes(bild.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        szene.close()
    }
}
