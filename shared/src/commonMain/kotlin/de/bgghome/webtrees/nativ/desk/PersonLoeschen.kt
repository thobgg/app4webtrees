package de.bgghome.webtrees.nativ.desk

import androidx.compose.runtime.Composable
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.ConfirmDialog
import de.bgghome.webtrees.nativ.ui.deletePerson
import org.jetbrains.compose.resources.stringResource

@Composable
fun LoeschRueckfrage(viewModel: AppViewModel) {
    val (xref, name) = Loeschwahl.person ?: return
    ConfirmDialog(
        title = stringResource(Res.string.delete_person_title, name),
        text = stringResource(Res.string.delete_person_text),
        confirm = stringResource(Res.string.action_delete),
        onDismiss = { Loeschwahl.person = null },
        onConfirm = { Loeschwahl.person = null; viewModel.deletePerson(xref) },
    )
}
