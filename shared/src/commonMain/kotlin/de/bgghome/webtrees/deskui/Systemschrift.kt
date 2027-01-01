package de.bgghome.webtrees.deskui

import androidx.compose.ui.text.font.FontFamily

/**
 * Schriften der Systeme fuer die Bausaetze. Am PC nennt das System sie beim Namen (Segoe UI), am Tablet gibt es
 * nur die Schrift des Geraets. Das Modul :deskui bringt fuer sich allein dieselbe PC-Fassung mit (src/pc).
 */
internal expect object Systemschrift {
    val windows: FontFamily
    val gnome: FontFamily
}
