package de.bgghome.webtrees.deskui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Alle Bausteine eines Bausatzes auf einer Seite, mit erzwungenen Zuständen – zum Ansehen und für Bildtests. */
@Composable
fun Musterseite(bausatz: Bausatz, dunkel: Boolean, modifier: Modifier = Modifier) = DeskUiThema(bausatz, dunkel) {
    val ui = Ui.aktuell
    val name = (if (bausatz == Bausatz.Windows11) "Windows 11" else "GNOME klassisch") + if (dunkel) " – dunkel" else " – hell"
    var reiter by remember { mutableStateOf(0) }
    var haken by remember { mutableStateOf(true) }
    var ort by remember { mutableStateOf("Bienenbüttel, Uelzen, Niedersachsen") }
    var datum by remember { mutableStateOf("24 FEB 1833") }
    Column(modifier.fillMaxSize().background(ui.farben.fenster).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        UiText(name, stil = ui.schrift.titel)
        Reiter(listOf("Daten", "Eltern und Geschwister", "Partner und Kinder", "Quellen"), reiter, { reiter = it })
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Flaeche(Modifier.weight(1f)) {
                Column {
                    TabellenKopf { KopfZelle("Ereignis", 1f); KopfZelle("Datum ▲", 1f, onClick = {}); KopfZelle("Ort", 1.4f) }
                    listOf(
                        Triple("Geburt", "24. Februar 1833", "Bienenbüttel"), Triple("Taufe", "3. März 1833", "Bienenbüttel"),
                        Triple("Beruf", "", "Landwirt"), Triple("Tod", "7. September 1919", "Bienenbüttel"),
                    ).forEachIndexed { i, (a, d, o) ->
                        TabellenZeile(i == 2, i) { Zelle(a, 1f); Zelle(d, 1f); Zelle(o, 1.4f, zweit = true) }
                    }
                }
            }
            Column(Modifier.width(190.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Abschnitt("Eltern")
                UiText("Carl Mohwinkel", Modifier.padding(start = 8.dp))
                UiText("Friederike Hinrichs", Modifier.padding(start = 8.dp))
                Abschnitt("Kinder")
                UiText("Richard Mohwinkel", Modifier.padding(start = 8.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(ui.masse.knopfAbstand), verticalAlignment = Alignment.CenterVertically) {
            Knopf("Normal", {})
            Knopf("Maus darüber", {}, zeigeZustand = Zustand.Maus)
            Knopf("Gedrückt", {}, zeigeZustand = Zustand.Gedrueckt)
            Knopf("Gesperrt", {}, aktiv = false)
            Knopf("Fokus", {}, zeigeFokus = true)
            SchlichtKnopf("Schlicht", {})
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Feld(datum, { datum = it }, Modifier.width(180.dp), beschriftung = "Datum", hilfe = "z. B. ABT 1830")
            Feld(ort, { ort = it }, Modifier.weight(1f), beschriftung = "Ort (Fokus)", zeigeFokus = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Haken(haken, { haken = it }, "Quelle zitieren")
            Haken(!haken, { haken = !it }, "Nur Lebende")
        }
        Trenner()
        Dialogleiste("Speichern", {}, "Abbrechen", {}, Modifier.fillMaxWidth(), hilfe = "Hilfe" to {})
    }
}
