package de.bgghome.webtrees.nativ.desk

import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.bgghome.webtrees.nativ.api.API_GEDCOM
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.UiState

/*
 * Was ein Menue einer Person vormerkt, damit das Hauptfenster das passende Fenster oder die Rueckfrage zeigt.
 */

/** Der Datensatz, dessen GEDCOM-Text gezeigt werden soll (aus Menue und Rechtsklick); null = Fenster zu. */
object GedcomAnsicht {
    var xref: String? by mutableStateOf(null)

    /** Ob der Server den Text diesem Benutzer fuer diesen Baum gibt - sonst erscheint der Menuepunkt nicht. */
    fun erlaubt(st: UiState) = st.info.hat(API_GEDCOM) && st.tree?.showGedcom == true
    fun erlaubt(viewModel: AppViewModel) = erlaubt(viewModel.uiState.value)
}

/**
 * "Person loeschen ..." aus Menue und Rechtsklick-Menues (Navigator, Familienansicht, Personentabelle): die Menues setzen
 * nur die Person, die Rueckfrage zeichnet das Hauptfenster - dieselbe wie unten im Personenblatt.
 */
object Loeschwahl {
    /** Kennung und Name der Person, nach der gefragt wird; null = keine Rueckfrage offen. */
    var person: Pair<String, String>? by mutableStateOf(null)
}

/**
 * "Verwandtschaft zum Probanden" aus dem Rechtsklick auf eine Person: merkt die Person vor und oeffnet die Tafel
 * Verwandtschaftsweg (oder holt das offene Tafelfenster nach vorn) - der Proband oben, die gewaehlte Person als zweite.
 */
object WegVorwahl {
    var person: Person? by mutableStateOf(null)
    /** Setzt das Hauptfenster: Tafelfenster mit dem Verwandtschaftsweg oeffnen. */
    var oeffnen: (() -> Unit)? = null

    fun zeigen(xref: String) { person = Person(xref = xref); oeffnen?.invoke() }

    /** "Verwandtschaft zu ...": diese Person ist eben Proband geworden - die Tafel oeffnet mit leerem Feld fuer die zweite. */
    var freiFuer: String? by mutableStateOf(null)

    fun waehlen(xref: String) { freiFuer = xref; oeffnen?.invoke() }
}

/** Ob der Dialog "Neue Person ohne Verbindung" offen ist. */
internal object NeuePerson {
    var offen by mutableStateOf(false)
}
