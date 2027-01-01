package de.bgghome.webtrees.nativ.desk

import androidx.compose.runtime.Composable
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.RelativeDialog
import de.bgghome.webtrees.nativ.ui.RelativeTarget
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.ui.addRelative
import de.bgghome.webtrees.nativ.ui.addRelativeHandled
import de.bgghome.webtrees.nativ.ui.linkRelative
import de.bgghome.webtrees.nativ.ui.placeSuggestions

/**
 * "Verwandte hinzufuegen" in den PC-Ansichten - aus der Tafel, vom Menue einer Person oder von der "+"-Lasche einer
 * Karte: mit Vorwahl aus [Verwandtenwahl], weiteren Angaben, Vorschlag des Geschlechts und Dublettenwarnung.
 */
@Composable
fun VerwandtenDialog(state: UiState, viewModel: AppViewModel) {
    val detail = state.detail
    if (state.addRelativeFor != null && detail != null && detail.person.xref == state.addRelativeFor && !state.loadingDetail) {
        RelativeDialog(
            target = RelativeTarget.of(detail),
            suggestPlaces = viewModel.placeSuggestions(),
            onDismiss = { Verwandtenwahl.leeren(); viewModel.addRelativeHandled() },
            onSave = { Verwandtenwahl.leeren(); viewModel.addRelativeHandled(); viewModel.addRelative(it) },
            initialRelation = Verwandtenwahl.vorwahl, initialFamily = Verwandtenwahl.familie, initialSex = Verwandtenwahl.geschlecht,
            // Dublettenwarnung: gleichnamige Personen anzeigen und statt neu anzulegen anfuegen
            suche = { q -> state.tree?.let { t -> runCatching { viewModel.client.individuals(t.name, q, 1).data }.getOrNull() }.orEmpty() },
            weitereAngaben = true,
            geschlechtVorschlag = { vn -> GeschlechtVorschlag.fuer(state.tree?.name, vn) },
            spitzname = state.info.hat(de.bgghome.webtrees.nativ.api.API_NICKNAME_ADD),
            onLink = { p, rel, fam ->
                Verwandtenwahl.leeren(); viewModel.addRelativeHandled()
                viewModel.linkRelative(de.bgghome.webtrees.nativ.api.LinkRequest(p.xref, rel, detail.person.xref, fam))
            },
        )
    }
}
