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

    /** Der Dialog "Paten bearbeiten" mit einem Eintrag nur als Text. WT_DIALOGBILD wie oben, WT_SPRACHE=fr. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun paten() {
        val ziel = System.getenv("WT_DIALOGBILD")?.let(::File) ?: return
        ziel.mkdirs()
        System.getenv("WT_SPRACHE")?.let { java.util.Locale.setDefault(java.util.Locale.forLanguageTag(it)); de.bgghome.webtrees.nativ.Sprache.setzen(it) }
        val taufe = de.bgghome.webtrees.nativ.api.FactJson(id = "x", tag = "CHR", label = "Taufe",
            freeAssociates = listOf(de.bgghome.webtrees.nativ.api.FreeAssociate(role = "godparent", text = "Friedrich Plate, Anbauer zu Celle"), de.bgghome.webtrees.nativ.api.FreeAssociate(role = "godparent", text = "")))
        val bausaetze = System.getenv("WT_BAUSATZ")?.split(' ')?.filter(String::isNotBlank) ?: listOf("")
        for (b in bausaetze) {
            if (b.isNotEmpty()) System.setProperty("wtand.bausatz", b) else System.clearProperty("wtand.bausatz")
            ImageComposeScene(width = 760, height = 620, density = Density(1f)) {
                DeskTheme {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                    PatenDialog(taufe, "I1", "Taufe", suche = { emptyList() }, onSpeichern = { _, _ -> }, onDismiss = {})
                }
            }.use { scene ->
                scene.render(); (1..20).forEach { scene.render(it * 50_000_000L) }
                File(ziel, "dialog-paten" + (if (b.isEmpty()) "" else "-$b") + ".png").writeBytes(scene.render(1_100_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
        }
    }

    /** "Verwandte hinzufuegen" fuer einen Partner und "Neue Person ohne Verbindung". WT_DIALOGBILD wie oben, WT_SPRACHE=fr. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun partnerUndOhneVerbindung() {
        val ziel = System.getenv("WT_DIALOGBILD")?.let(::File) ?: return
        ziel.mkdirs()
        System.getenv("WT_SPRACHE")?.let { java.util.Locale.setDefault(java.util.Locale.forLanguageTag(it)); de.bgghome.webtrees.nativ.Sprache.setzen(it) }
        val mann = de.bgghome.webtrees.nativ.api.Person(xref = "I1", name = "Hector DUPOND", sortName = "DUPOND, Hector", sex = "M")
        val bausaetze = System.getenv("WT_BAUSATZ")?.split(' ')?.filter(String::isNotBlank) ?: listOf("")
        for (b in bausaetze) {
            if (b.isNotEmpty()) System.setProperty("wtand.bausatz", b) else System.clearProperty("wtand.bausatz")
            de.bgghome.webtrees.nativ.ui.WeitereAngaben.offen = true
            for ((name, inhalt) in listOf<Pair<String, @androidx.compose.runtime.Composable () -> Unit>>(
                "partner" to { de.bgghome.webtrees.nativ.ui.RelativeDialog(de.bgghome.webtrees.nativ.ui.RelativeTarget(mann, listOf("child", "spouse", "mother")), null, onDismiss = {}, onSave = {}, initialRelation = "spouse", weitereAngaben = true, spitzname = true) },
                "ohne-verbindung" to { de.bgghome.webtrees.nativ.ui.RelativeDialog(de.bgghome.webtrees.nativ.ui.RelativeTarget(de.bgghome.webtrees.nativ.api.Person(xref = ""), listOf("none")), null, onDismiss = {}, onSave = {}, weitereAngaben = true, spitzname = true) },
            )) {
                ImageComposeScene(width = 700, height = 980, density = Density(1f)) {
                    DeskTheme {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                        inhalt()
                    }
                }.use { scene ->
                    scene.render(); (1..20).forEach { scene.render(it * 50_000_000L) }
                    File(ziel, "dialog-$name" + (if (b.isEmpty()) "" else "-$b") + ".png").writeBytes(scene.render(1_100_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                }
            }
            de.bgghome.webtrees.nativ.ui.WeitereAngaben.offen = false
        }
    }

    /** Die Dialoge "Weiterer Name" (mit Art des Namens) und "Tod" (mit Todesursache und Alter). WT_DIALOGBILD wie oben. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun nameUndTod() {
        val ziel = System.getenv("WT_DIALOGBILD")?.let(::File) ?: return
        ziel.mkdirs()
        val arten = listOf("ADOPTED" to "Adoptivname", "AKA" to "auch bekannt als", "BIRTH" to "Geburtsname", "CHANGE" to "Namensänderung", "ESTATE" to "Hofname",
            "IMMIGRANT" to "Einwanderername", "MAIDEN" to "Mädchenname", "MARRIED" to "Ehename", "RELIGIOUS" to "Ordensname").map { de.bgghome.webtrees.nativ.api.Wahlwert(it.first, it.second) }
        val tod = de.bgghome.webtrees.nativ.api.FactJson(id = "x", tag = "DEAT", label = "Tod", cause = "Lungenentzündung", age = "72y 3m")
        // Frei benanntes Ereignis mit zwei schon einmal eingegebenen Namen
        val dispens = de.bgghome.webtrees.nativ.api.FactJson(id = "y", tag = "EVEN", label = "Ehedispens", type = "Ehedispens")
        val gemerkt = mutableMapOf("ereignis_namen" to "Ehedispens\nErbteilung\nHofübergabe")
        de.bgghome.webtrees.nativ.data.EreignisNamen.ablage = object : de.bgghome.webtrees.nativ.data.Ablage {
            override fun getString(key: String, default: String?) = gemerkt[key] ?: default
            override fun putString(key: String, value: String?) { if (value == null) gemerkt.remove(key) else gemerkt[key] = value }
            override fun getBoolean(key: String, default: Boolean) = default
            override fun putBoolean(key: String, value: Boolean) {}
            override fun alle() = gemerkt.toMap()
            override fun leeren() = gemerkt.clear()
        }
        val bausaetze = System.getenv("WT_BAUSATZ")?.split(' ')?.filter(String::isNotBlank) ?: listOf("")
        for (b in bausaetze) {
            if (b.isNotEmpty()) System.setProperty("wtand.bausatz", b) else System.clearProperty("wtand.bausatz")
            for ((name, inhalt) in listOf<Pair<String, @androidx.compose.runtime.Composable () -> Unit>>(
                "name" to { FactDialog(null, emptyList(), null, onDismiss = {}, onSave = {}, neuerName = true, namensarten = arten, onSaveAlsHauptname = {}) },
                "tod" to { FactDialog(tod, emptyList(), null, onDismiss = {}, onSave = {}, ursacheAlter = true) },
                "ereignis" to { FactDialog(dispens, emptyList(), null, onDismiss = {}, onSave = {}, typErlaubt = true) },
            )) {
                ImageComposeScene(width = 760, height = 760, density = Density(1f)) {
                    DeskTheme {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                        inhalt()
                    }
                }.use { scene ->
                    scene.render(); (1..20).forEach { scene.render(it * 50_000_000L) }
                    File(ziel, "dialog-$name" + (if (b.isEmpty()) "" else "-$b") + ".png").writeBytes(scene.render(1_100_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                }
            }
        }
    }
    /** Das Fenster "GEDCOM-Text" mit einem erfundenen Datensatz und mit der Meldung fuer Konten ohne Freigabe. WT_DIALOGBILD wie oben. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun gedcomText() {
        val ziel = System.getenv("WT_DIALOGBILD")?.let(::File) ?: return
        ziel.mkdirs()
        val satz = de.bgghome.webtrees.nativ.api.GedcomRecord("I7", "INDI", "Anton Muster", true,
            "0 @I7@ INDI\n1 NAME Anton /Muster/\n2 GIVN Anton\n2 SURN Muster\n1 SEX M\n1 BIRT\n2 DATE 3 MAR 1890\n2 PLAC Musterdorf, Beispielkreis, Deutschland\n1 FAMC @F3@\n1 CHAN\n2 DATE 10 DEC 2026")
        val bausaetze = System.getenv("WT_BAUSATZ")?.split(' ')?.filter(String::isNotBlank) ?: listOf("")
        for (b in bausaetze) {
            if (b.isNotEmpty()) System.setProperty("wtand.bausatz", b) else System.clearProperty("wtand.bausatz")
            for ((name, inhalt) in listOf<Pair<String, @androidx.compose.runtime.Composable () -> Unit>>(
                "gedcom" to { GedcomTextInhalt(satz, null, {}, {}) },
                "gedcom-fehler" to { GedcomTextInhalt(null, de.bgghome.webtrees.nativ.ui.meldung(de.bgghome.webtrees.nativ.api.ApiException("gedcom-hidden", 403)), {}) },
            )) {
                ImageComposeScene(width = 760, height = 420, density = Density(1f)) { DeskTheme { inhalt() } }.use { scene ->
                    scene.render(); (1..10).forEach { scene.render(it * 50_000_000L) }
                    File(ziel, "dialog-$name" + (if (b.isEmpty()) "" else "-$b") + ".png").writeBytes(scene.render(600_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                }
            }
        }
    }

    /** Der Dialog "Verwandte hinzufuegen" am PC mit aufgeklappten weiteren Angaben (Vater eines Verstorbenen). WT_DIALOGBILD wie oben. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun verwandte() {
        val ziel = System.getenv("WT_DIALOGBILD")?.let(::File) ?: return
        ziel.mkdirs()
        val person = de.bgghome.webtrees.nativ.api.Person(xref = "I1", name = "Johann Falkenrath", sortName = "Falkenrath, Johann", sex = "M", isDead = true)
        val ziel2 = de.bgghome.webtrees.nativ.ui.RelativeTarget(person, listOf("child", "spouse", "father", "mother"))
        de.bgghome.webtrees.nativ.ui.WeitereAngaben.offen = true
        val bausaetze = System.getenv("WT_BAUSATZ")?.split(' ')?.filter(String::isNotBlank) ?: listOf("")
        for (b in bausaetze) {
            if (b.isNotEmpty()) System.setProperty("wtand.bausatz", b) else System.clearProperty("wtand.bausatz")
            ImageComposeScene(width = 760, height = 1000, density = Density(1f)) {
                DeskTheme {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                    de.bgghome.webtrees.nativ.ui.RelativeDialog(ziel2, null, onDismiss = {}, onSave = {}, initialRelation = "father", weitereAngaben = true, spitzname = true)
                }
            }.use { scene ->
                scene.render(); (1..20).forEach { scene.render(it * 50_000_000L) }
                File(ziel, "dialog-verwandte" + (if (b.isEmpty()) "" else "-$b") + ".png").writeBytes(scene.render(1_100_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
        }
    }
}
