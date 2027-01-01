package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.res.*

/*
 * Die Arten der Listen und Tafeln - im gemeinsamen Teil, weil die Symbolleiste sie nennt.
 */

enum class ListenArt { Ahnen, Spitzenahnen, Stammlinie, Mutterstamm, Ahnenwertung, Stamm, Nachfahrenzahl, Ereignisse, Namen, Orte, Familien, Fakten, Taufpaten, Vollstaendigkeit, Personenblatt }

/**
 * Stammtafel: Ausgangsperson oben, Nachfahren darunter. Ahnentafel: Ausgangsperson unten, Vorfahren darueber.
 * Sanduhr: beides. Paar: die Vorfahren beider Partner oben nebeneinander, die gemeinsamen Nachfahren darunter. Linien (Stammlinie, Mutterstamm, aeltester Vorfahr): eine Folge von Elternpaaren.
 * AhnenSeiten: die Ahnentafel in Stuecken zu vier Generationen je A4-Seite, StammSeiten ebenso die Stammtafel (StammSeiten.kt). Faecher und Kreis: Ringe um den
 * Probanden (Faechertafel.kt).
 */
enum class TafelArt { Ahnen, AhnenSeiten, Faecher, Kreis, Stammlinie, Mutterstamm, Aeltester, Stamm, StammSeiten, Cousins, Sanduhr, Paar, Verwandt, Zeitleiste, Weg }
