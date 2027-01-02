package de.bgghome.webtrees.nativ.desk

import androidx.compose.runtime.Composable
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.data.vornamen
import de.bgghome.webtrees.nativ.res.*
import org.jetbrains.compose.resources.stringResource

/*
 * Namen und Lebensdaten einer Person als Text, wie sie Listen, Register und Koepfe der Fenster zeigen.
 */

/** "Nachname, Vorname" wie in einem Register - mit Namenszusatz ("de' Medici, Cosimo I"), wenn der Server ihn liefert. */
internal fun registerName(person: Person, privateLabel: String, noName: String): String = when {
    person.isPrivate -> privateLabel
    person.surname.isNotBlank() || person.vornamen.isNotBlank() -> listOf(person.surname, person.vornamen).filter(String::isNotBlank).joinToString(", ")
    person.sortName.isNotBlank() -> person.sortName.replace(Regex(",(?=\\S)"), ", ")
    else -> person.name.ifBlank { noName }
}

/** Anstelle eines fehlenden Partners: "Mutter unbekannt" bei einem Mann, "Vater unbekannt" bei einer Frau. */
@Composable
internal fun unbekannterPartner(sex: String): String = stringResource(when (sex) {
    "M" -> Res.string.desk_unknown_mother
    "F" -> Res.string.desk_unknown_father
    else -> Res.string.desk_unknown_partner
})

/** Lebensjahre ohne den Platzhalter von webtrees ("…–…" bei fehlenden Daten wird leer). */
internal fun jahre(p: Person): String = p.lifespan.takeIf { l -> l.any(Char::isDigit) }.orEmpty()

/** Name in natuerlicher Folge ohne die Platzhalter von webtrees ("Henry II …" wird "Henry II"). */
internal fun klarName(p: Person): String =
    listOf(p.vornamen, p.surname).filter(String::isNotBlank).joinToString(" ").ifBlank { p.name.replace("…", "").replace("@N.N.", "").trim() }.ifBlank { p.name }

/** Nachname, Vorname - wie in Registern. */
internal fun registerName(p: Person) = listOf(p.surname, p.vornamen).filter(String::isNotBlank).joinToString(", ").ifBlank { p.name.ifBlank { "?" } }

// ── Gemeinsame Bausteine ──

/** "von 1814 bis 1850" aus den Daten einer Gruppe: gleiche Angabe einmal, sonst fruehestes bis spaetestes Jahr. */
/**
 * Lebensspanne in der Form von webtrees, ueberall gleich (Issue 19): "1850 – 1925", lebend "1950 –", gestorben ohne
 * Todesdatum "1850 – …", ohne Geburtsdatum "… – 1925". Ein Jahr steht nie allein, sonst liest man ein Todesjahr als Geburt.
 */
internal fun lebensspanne(geburt: String?, tod: String?, gestorben: Boolean): String = when {
    geburt == null && tod == null -> ""
    tod != null -> "${geburt ?: "…"} – $tod"
    gestorben -> "$geburt – …"
    else -> "$geburt –"
}

/** Lebensjahre einer Person (Titelblatt von Ahnen- und Nachfahrenbuch, Ersatz, wenn webtrees keine Lebensdaten liefert). */
internal fun lebensjahre(p: Person): String =
    lebensspanne(p.birth?.date?.year?.takeIf { it > 0 }?.toString(), p.death?.date?.year?.takeIf { it > 0 }?.toString(), p.isDead)
