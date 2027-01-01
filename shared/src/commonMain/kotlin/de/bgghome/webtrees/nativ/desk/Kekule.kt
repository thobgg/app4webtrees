package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.Person

/*
 * Vorfahren nach Kekule-Nummern.
 */

/** Ein Vorfahr mit Kekule-Nummer (Long: Linien reichen bis 30 Generationen). */
class AhnenEintrag(val person: Person, val hatEltern: Boolean, val geschwister: List<Person>? = null)

/** Generation einer Kekule-Nummer: 1 = 0, 2..3 = 1, 4..7 = 2 ... */
fun reihe(n: Long): Int = 63 - java.lang.Long.numberOfLeadingZeros(n)
