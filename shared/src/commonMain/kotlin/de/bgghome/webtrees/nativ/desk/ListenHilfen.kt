package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.Texte
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.res.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal fun fusszeile(appName: String, baum: String): String =
    Texte.t(Res.string.desk_created, appName, LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)), baum)

/**
 * Das Personenblatt fuer einen Leser: nur, was er in webtrees sehen duerfte. Die Ereignisse der Person sind geladen,
 * darum zaehlen fuer Mitglieder nur die Lebensdaten, die ausschliesslich Verwalter sehen.
 */
fun personenblattFuer(d: IndividualDetail, sicht: Sichtbarkeit): IndividualDetail =
    if (sicht == Sichtbarkeit.Alle) d else SichtFilter(sicht, mapOf(d.person.xref to d.facts)).detail(d)

/** Fusszeile mit dem Leser, fuer den das Blatt gedacht ist ("· Was Besucher sehen duerfen"), damit Weggelassenes nicht unbemerkt bleibt. */
fun sichtZusatz(sicht: Sichtbarkeit): String = when (sicht) {
    Sichtbarkeit.Alle -> ""
    Sichtbarkeit.Mitglieder -> " · " + Texte.t(Res.string.desk_book_public_members)
    Sichtbarkeit.Besucher -> " · " + Texte.t(Res.string.desk_book_public_visitors)
}

