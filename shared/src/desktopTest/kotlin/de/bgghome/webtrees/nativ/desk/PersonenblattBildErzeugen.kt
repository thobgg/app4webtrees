package de.bgghome.webtrees.nativ.desk

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import de.bgghome.webtrees.nativ.Desktop
import de.bgghome.webtrees.nativ.DesktopPlattform
import de.bgghome.webtrees.nativ.lokal.LokaleEinrichtung
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.Screen
import de.bgghome.webtrees.nativ.ui.login
import de.bgghome.webtrees.nativ.ui.select
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test

/**
 * Kein Test, sondern ein Werkzeug fuer das Facelifting: richtet den Stammbaum auf diesem PC mit Falkenrath ein und
 * zeichnet den Inhalt des Personenblatts als PNG, ohne Bildschirm. Laeuft nur mit WT_BLATTBILD (Zielordner):
 *
 *   WT_BLATTBILD=/pfad WT_NAME=vorher WTAND_PHP=desktop/build/lokal/linux-x64/php/php \
 *   WTAND_WEBTREES_ZIP=... WTAND_API_ZIP=... ./gradlew :shared:desktopTest --rerun --tests '*PersonenblattBildErzeugen*'
 *
 * WT_XREF (Vorgabe I1), WT_BILD="Breite:Hoehe" (Vorgabe 1100:820), WT_REITER="0 1 2" (je Reiter ein Bild, Vorgabe 0),
 * WT_ZEILE (gewaehlte Tabellenzeile, Vorgabe keine), WT_DETAILREITER (Reiter im Ereignisdetail, Vorgabe 0), WT_EINFACH=1 (Reiter Daten als Formular).
 * WT_TITEL (Titel des Stammbaums, Vorgabe falkenrath). WT_ZIEHEN="x1:y1:x2:y2": vor dem Bild mit gedrueckter Maustaste
 * von Punkt 1 nach Punkt 2 ziehen (Markieren von Text); die Zwischenablage ist dabei eine eigene, nicht die des Systems.
 */
class PersonenblattBildErzeugen {
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun erzeugen() {
        val ziel = System.getenv("WT_BLATTBILD")?.let(::File) ?: return
        val php = File(System.getenv("WTAND_PHP") ?: return)
        val zip = File(System.getenv("WTAND_WEBTREES_ZIP") ?: return)
        val api = System.getenv("WTAND_API_ZIP")?.let(::File)
        val ged = System.getenv("WT_GED")?.let(::File) ?: File("../testdaten/falkenrath-1.3.ged").takeIf { it.isFile } ?: File("testdaten/falkenrath-1.3.ged")
        ziel.mkdirs()
        val basis = createTempDirectory("wtblatt").toFile()
        System.setProperty("wtand.lokal", basis.absolutePath)
        System.setProperty("java.util.prefs.userRoot", File(basis, "prefs").absolutePath)
        val (server, zugang) = LokaleEinrichtung(php, zip, api).einrichten(System.getenv("WT_TITEL") ?: "falkenrath", ged)
        System.getenv("WT_MEDIEN")?.let(::File)?.let { quelle ->
            basis.walkTopDown().firstOrNull { it.name == "config.ini.php" }?.parentFile?.let { daten -> quelle.copyRecursively(File(daten, "media").apply { mkdirs() }, overwrite = true) }
        }
        try {
            val plat = DesktopPlattform().also { Desktop.plattform = it }
            plat.client.klartextUeberall = true
            plat.settings.baseUrl = server.adresse
            plat.client.baseUrl = server.adresse
            // Erst anmelden, dann das ViewModel anlegen - wie beim Programmstart. Andernfalls laufen dessen erste Abfrage und die
            // Anmeldung gleichzeitig ohne Sitzung los, Cookie und Formular-Token stammen dann aus zwei Sitzungen.
            kotlinx.coroutines.runBlocking { plat.client.login(zugang.benutzer, zugang.passwort) }
            plat.settings.userName = zugang.benutzer
            // Bilder des Servers laden wie das Programm selbst (mit der angemeldeten Sitzung)
            coil3.SingletonImageLoader.setSafe { context -> de.bgghome.webtrees.nativ.ui.wtImageLoader(context, plat.client) }
            val vm = AppViewModel(plat)
            var w = 0
            while ((vm.state.value.screen != Screen.Main || vm.state.value.busy) && w++ < 300) Thread.sleep(100)
            check(vm.state.value.screen == Screen.Main) { "Anmeldung fehlgeschlagen: ${vm.state.value.error}" }
            Thread.sleep(1500)
            val xref = System.getenv("WT_XREF") ?: "I1"
            vm.select(xref)
            w = 0
            while ((vm.state.value.detail?.person?.xref != xref || vm.state.value.loadingDetail) && w++ < 200) Thread.sleep(100)
            check(vm.state.value.detail?.person?.xref == xref) { "Person $xref nicht geladen: ${vm.state.value.error}" }
            Thread.sleep(1000)
            val (bw, bh) = (System.getenv("WT_BILD") ?: "1100:820").split(':').map(String::toInt)
            val name = System.getenv("WT_NAME") ?: "personenblatt"
            // WT_BAUSATZ="windows11 gnome": je Bausatz ein Bild (<name>-<bausatz>.png); ohne: der des Systems
            val bausaetze = System.getenv("WT_BAUSATZ")?.split(' ')?.filter(String::isNotBlank) ?: listOf("")
            val reiterListe = (System.getenv("WT_REITER") ?: "0").split(' ').filter(String::isNotBlank).map(String::toInt)
            val zeile = System.getenv("WT_ZEILE")?.toIntOrNull() ?: -1
            for (b in bausaetze) for (r in reiterListe) {
                if (b.isNotEmpty()) System.setProperty("wtand.bausatz", b) else System.clearProperty("wtand.bausatz")
                ImageComposeScene(width = bw, height = bh, density = Density(1f)) {
                    val st by vm.state.collectAsState()
                    DeskTheme { androidx.compose.runtime.CompositionLocalProvider(LocalBlattVorwahl provides BlattVorwahl(r, zeile, System.getenv("WT_DETAILREITER")?.toIntOrNull() ?: 0)) {
                        PersonSheetInhalt(st, vm, {}, null, einfach = System.getenv("WT_EINFACH") == "1", onEinfach = {}, canPrev = true, canNext = true,
                            onStep = {}, onFirst = {}, onLast = {}, onClose = {})
                    } }
                }.use { scene ->
                    scene.render(); (1..40).forEach { scene.render(it * 50_000_000L); Thread.sleep(50) }
                    System.getenv("WT_ZIEHEN")?.split(':')?.map(String::toFloat)?.let { (x1, y1, x2, y2) ->
                        val an = androidx.compose.ui.input.pointer.PointerButtons(isPrimaryPressed = true)
                        val von = androidx.compose.ui.geometry.Offset(x1, y1); val bis = androidx.compose.ui.geometry.Offset(x2, y2)
                        scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Move, von)
                        scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Press, von, buttons = an, button = androidx.compose.ui.input.pointer.PointerButton.Primary)
                        (1..10).forEach { i -> scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Move, von + (bis - von) * (i / 10f), buttons = an); scene.render(2_000_000_000L + i) }
                        scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Release, bis, button = androidx.compose.ui.input.pointer.PointerButton.Primary)
                    }
                    val datei = name + (if (b.isEmpty()) "" else "-$b") + (if (reiterListe.size > 1) "-r$r" else "") + ".png"
                    File(ziel, datei).writeBytes(scene.render(2_100_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                }
            }
        } finally {
            server.beenden()
            basis.deleteRecursively()
            System.clearProperty("wtand.lokal")
        }
    }
}
