package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import de.bgghome.webtrees.nativ.api.TagInfo
import de.bgghome.webtrees.nativ.ui.FactDialog
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/**
 * Kein Test, sondern ein Werkzeug: zeichnet den Dialog "Ereignis hinzufuegen" ohne Bildschirm und ohne Server.
 * Laeuft nur mit WT_DIALOGBILD (Zielordner); WT_BAUSATZ="windows11 gnome".
 */
class DialogBildErzeugen {
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun erzeugen() {
        val ziel = System.getenv("WT_DIALOGBILD")?.let(::File) ?: return
        ziel.mkdirs()
        val bausaetze = System.getenv("WT_BAUSATZ")?.split(' ')?.filter(String::isNotBlank) ?: listOf("")
        for (b in bausaetze) {
            if (b.isNotEmpty()) System.setProperty("wtand.bausatz", b) else System.clearProperty("wtand.bausatz")
            ImageComposeScene(width = 760, height = 640, density = Density(1f)) {
                DeskTheme {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                    FactDialog(null, listOf(TagInfo("BIRT", "Geburt"), TagInfo("DEAT", "Tod")), null, onDismiss = {}, onSave = {})
                }
            }.use { scene ->
                scene.render(); (1..20).forEach { scene.render(it * 50_000_000L) }
                File(ziel, "dialog" + (if (b.isEmpty()) "" else "-$b") + ".png").writeBytes(scene.render(1_100_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
        }
    }

    /** Ein aufgeklapptes Menue mit Eintraegen: normal, mit Symbol, gesperrt. WT_DIALOGBILD wie oben. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun menue() {
        val ziel = System.getenv("WT_DIALOGBILD")?.let(::File) ?: return
        ziel.mkdirs()
        val bausaetze = System.getenv("WT_BAUSATZ")?.split(' ')?.filter(String::isNotBlank) ?: listOf("")
        for (b in bausaetze) {
            if (b.isNotEmpty()) System.setProperty("wtand.bausatz", b) else System.clearProperty("wtand.bausatz")
            ImageComposeScene(width = 360, height = 300, density = Density(1f)) {
                DeskTheme {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        androidx.compose.material3.DropdownMenu(expanded = true, onDismissRequest = {}) {
                            listOf("2 Generationen", "3 Generationen", "4 Generationen", "5 Generationen").forEach { t ->
                                de.bgghome.webtrees.nativ.ui.DropdownMenuItem(text = { androidx.compose.material3.Text(t) }, onClick = {})
                            }
                            de.bgghome.webtrees.nativ.ui.DropdownMenuItem(text = { androidx.compose.material3.Text("Drucken") }, onClick = {},
                                leadingIcon = { Symbole.bild("drucken")?.let { androidx.compose.foundation.Image(it, null, Modifier.size(20.dp)) } })
                            de.bgghome.webtrees.nativ.ui.DropdownMenuItem(text = { androidx.compose.material3.Text("Gesperrt") }, onClick = {}, enabled = false)
                        }
                    }
                }
            }.use { scene ->
                scene.render(); (1..20).forEach { scene.render(it * 50_000_000L) }
                // Maus ueber dem dritten Eintrag
                scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Move, androidx.compose.ui.geometry.Offset(60f, 85f))
                (21..30).forEach { scene.render(it * 50_000_000L) }
                File(ziel, "menue" + (if (b.isEmpty()) "" else "-$b") + ".png").writeBytes(scene.render(1_600_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
        }
    }
}
