package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.ContextMenuItem
import de.bgghome.webtrees.nativ.Texte
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.bookmarksSupported
import de.bgghome.webtrees.nativ.ui.isBookmarked
import de.bgghome.webtrees.nativ.ui.requestAddRelative
import de.bgghome.webtrees.nativ.ui.setRoot
import de.bgghome.webtrees.nativ.ui.toggleBookmark
import org.jetbrains.compose.resources.StringResource

/**
 * Das Rechtsklick-Menue einer Person - eines fuer Personenliste, Baum, Familienansicht und Personentabelle, damit ein
 * neuer Eintrag an einer Stelle entsteht und ueberall in derselben Reihenfolge steht: zeigen und oeffnen, merken und
 * verbinden, kopieren und suchen, Verwandtschaft, zuletzt zusammenfuehren und loeschen. Eine private Person hat keins.
 *
 * @param person fuer "Vorhandene Person anfuegen"; null, wo nur Kennung und Name bekannt sind (Tabelle) - der Eintrag fehlt dann
 * @param alsProband der erste Eintrag; false an der Person, die schon in der Mitte steht
 * @param oeffnen Personenblatt (oder Profil) oeffnen; null = kein Eintrag
 */
internal fun personenMenue(
    viewModel: AppViewModel, xref: String, name: String, person: Person? = null, privat: Boolean = false,
    alsProband: Boolean = true, alsProbandText: StringResource = Res.string.action_make_root,
    oeffnen: ((String) -> Unit)? = null, oeffnenText: StringResource = Res.string.desk_sheet,
    verwandteHinzufuegen: Boolean = false, loeschen: Boolean = true, zusammenfuehren: ((String) -> Unit)? = null,
): List<ContextMenuItem> {
    if (privat) return emptyList()
    val darfAendern = viewModel.uiState.value.tree?.canEdit == true
    val proband = viewModel.uiState.value.root
    return buildList {
        if (alsProband) add(ContextMenuItem(Texte.t(alsProbandText)) { viewModel.setRoot(xref) })
        oeffnen?.let { o -> add(ContextMenuItem(Texte.t(oeffnenText)) { o(xref) }) }
        if (viewModel.bookmarksSupported)
            add(ContextMenuItem(Texte.t(if (viewModel.isBookmarked(xref)) Res.string.desk_bookmark_remove else Res.string.desk_bookmark_add)) { viewModel.toggleBookmark(xref) })
        if (verwandteHinzufuegen && darfAendern) add(ContextMenuItem(Texte.t(Res.string.action_add_relative)) { viewModel.requestAddRelative(xref) })
        if (person != null && darfAendern) add(ContextMenuItem(Texte.t(Res.string.desk_link_existing)) { Anfuegewahl.person = person })
        add(ContextMenuItem(Texte.t(Res.string.desk_copy_text)) { personentextKopieren(viewModel, xref) })
        if (GedcomAnsicht.erlaubt(viewModel)) add(ContextMenuItem(Texte.t(Res.string.desk_gedcom_show)) { GedcomAnsicht.xref = xref })
        add(ContextMenuItem(Texte.t(Res.string.desk_meta_menu)) { MetaSuche.fuer(viewModel, xref) })
        if (proband != null && proband != xref) add(ContextMenuItem(Texte.t(Res.string.desk_chart_way_menu)) { WegVorwahl.zeigen(xref) })
        add(ContextMenuItem(Texte.t(Res.string.desk_chart_way_other)) { viewModel.setRoot(xref); WegVorwahl.waehlen(xref) })
        zusammenfuehren?.let { z -> add(ContextMenuItem(Texte.t(Res.string.desk_merge_with)) { z(xref) }) }
        if (loeschen && darfAendern) add(ContextMenuItem(Texte.t(Res.string.action_delete_person)) { Loeschwahl.person = xref to name })
    }
}
