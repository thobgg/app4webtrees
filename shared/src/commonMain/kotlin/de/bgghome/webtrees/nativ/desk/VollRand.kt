@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/*
 * Die Anordnung der vollstaendigen Ansicht, wie das System sie fuer grosse Bildschirme vorsieht: am linken Rand die
 * Leiste mit den Hauptzielen, rechts davon oben die Leiste mit dem Stammbaum, den Befehlen zur Person und dem Menue
 * fuer alles Weitere. Beide Leisten sind die Bausteine von Material, dieselben wie in der einfachen Ansicht.
 */

/** Ein Ziel der Randleiste; [aktiv] ist das, was gerade zu sehen ist. */
internal class RandZiel(val symbol: ImageVector, val text: String, val aktiv: Boolean = false, val onClick: () -> Unit)

/** Die Leiste am linken Rand; ist der Bildschirm zu niedrig fuer alle Ziele, laesst sie sich schieben. */
@Composable
internal fun Randleiste(ziele: List<RandZiel>) {
    NavigationRail(containerColor = MaterialTheme.colorScheme.surface, windowInsets = WindowInsets(0, 0, 0, 0)) {
        Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ziele.forEach { z ->
                NavigationRailItem(selected = z.aktiv, onClick = z.onClick, icon = { Icon(z.symbol, null) },
                    label = { Text(z.text, maxLines = 1, overflow = TextOverflow.Ellipsis) })
            }
        }
    }
}

/** Ein Befehl der oberen Leiste: das Symbol; der Name erscheint bei langem Druecken und fuer Bildschirmleser. */
internal class KopfBefehl(val symbol: ImageVector, val text: String, val moeglich: Boolean = true, val onClick: () -> Unit)

/** Die obere Leiste: links [titel] (der Stammbaum), rechts [davor] (die Wahl des Aufbaus), die Befehle und [menue]. */
@Composable
internal fun Kopfleiste(titel: @Composable () -> Unit, befehle: List<KopfBefehl>, davor: @Composable RowScope.() -> Unit, menue: @Composable () -> Unit) {
    TopAppBar(
        title = titel,
        actions = {
            davor()
            befehle.forEach { b -> Tipp(b.text) { IconButton(onClick = b.onClick, enabled = b.moeglich) { Icon(b.symbol, b.text) } } }
            menue()
        },
        windowInsets = WindowInsets(0, 0, 0, 0),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
    )
}
