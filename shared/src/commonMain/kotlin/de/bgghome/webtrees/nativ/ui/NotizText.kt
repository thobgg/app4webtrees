package de.bgghome.webtrees.nativ.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import de.bgghome.webtrees.nativ.data.Markdown
import de.bgghome.webtrees.nativ.data.MdBlock
import de.bgghome.webtrees.nativ.data.MdLauf
import de.bgghome.webtrees.nativ.data.NotizFormat

/**
 * Eine Notiz, wie webtrees sie zeigt: im Markdown-Stammbaum mit fett, kursiv, Ueberschriften, Aufzaehlungen und
 * anklickbaren Links, sonst als reiner Text.
 */
@Composable
fun NotizText(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyMedium, color: Color = Color.Unspecified) {
    if (!NotizFormat.markdown) { Text(text, modifier, style = style, color = color); return }
    val linkFarbe = MaterialTheme.colorScheme.primary
    val inhalt = remember(text, linkFarbe) { notizAnnotiert(text, linkFarbe) }
    Text(inhalt, modifier, style = style, color = color)
}

/** Die Notiz als formatierter Text fuer Compose. */
fun notizAnnotiert(text: String, linkFarbe: Color): AnnotatedString = buildAnnotatedString {
    fun laeufe(l: List<MdLauf>) = l.forEach { r ->
        val stil = SpanStyle(
            fontWeight = if (r.fett) FontWeight.Bold else null,
            fontStyle = if (r.kursiv) FontStyle.Italic else null,
            fontFamily = if (r.code) FontFamily.Monospace else null,
        )
        if (r.link != null) withLink(LinkAnnotation.Url(r.link, TextLinkStyles(SpanStyle(color = linkFarbe, textDecoration = TextDecoration.Underline)))) { withStyle(stil) { append(r.text) } }
        else withStyle(stil) { append(r.text) }
    }
    val bloecke = Markdown.bloecke(text)
    bloecke.forEachIndexed { i, b ->
        if (i > 0) append(if (b is MdBlock.Punkt && bloecke[i - 1] is MdBlock.Punkt) "\n" else "\n\n")
        when (b) {
            is MdBlock.Absatz -> b.zeilen.forEachIndexed { j, z -> if (j > 0) append("\n"); laeufe(z) }
            is MdBlock.Ueberschrift -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { laeufe(b.laeufe) }
            is MdBlock.Punkt -> {
                append("    ".repeat(b.tiefe) + b.marke + " ")
                b.zeilen.forEachIndexed { j, z -> if (j > 0) append("\n   " + "    ".repeat(b.tiefe)); laeufe(z) }
            }
            MdBlock.Trenner -> append("―――――")
        }
    }
}
