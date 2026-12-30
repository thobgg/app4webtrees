package de.bgghome.webtrees.nativ.api

import de.bgghome.webtrees.nativ.data.Lebensjahre
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

// JSON-Formen des webtrees-Moduls "api4webtrees" (siehe README des Moduls: github.com/thobgg/api4webtrees).

@Serializable
data class Info(
    val api: Int = 0,
    val module: String = "",
    val webtrees: String = "",
    val baseUrl: String = "",
    val rewriteUrls: Boolean = false,
    val csrf: String = "",
    /** Groesste Datei in Bytes, die der Server beim Hochladen annimmt; 0 = unbekannt (Modul vor 0.6) */
    val maxUpload: Long = 0,
    val user: UserInfo = UserInfo(),
    val trees: List<TreeInfo> = emptyList(),
    /**
     * Faehigkeiten, die der Server vollstaendig anbietet (z. B. "read", "photos"). Nennt er sie, zaehlt nur diese
     * Liste und nicht die Stufe in [api]; null, wenn der Server das Feld nicht kennt.
     */
    val features: List<String>? = null,
    /**
     * Ab Stufe 70: Impressum, Datenschutzerklaerung und Aehnliches des Betreibers, auch ohne Anmeldung; leer, wenn die
     * Website nichts anbietet oder der Server das Feld nicht kennt.
     */
    val legalLinks: List<LegalLink> = emptyList(),
)

/**
 * Eine Rechtsseite des Betreibers ([Info.legalLinks]): [types] nennt, was sie abdeckt (imprint, privacy, terms; andere
 * Werte moeglich), [title] ist reiner Text in der Sprache der Anfrage, [url] eine vollstaendige Adresse, auch ausserhalb
 * von webtrees.
 */
@Serializable
data class LegalLink(val types: List<String> = emptyList(), val title: String = "", val url: String = "")

/**
 * Liegt [url] auf dem webtrees-Server [baseUrl] (gleicher Rechner und Port)? Solche Seiten zeigt webtrees oft nur
 * Angemeldeten - der Browser des Geraets kennt die Anmeldung der App nicht und bekaeme statt der Seite einen Fehler.
 */
fun aufDiesemServer(url: String, baseUrl: String): Boolean {
    val a = url.toHttpUrlOrNull() ?: return false
    val b = baseUrl.toHttpUrlOrNull() ?: return false
    return a.host.equals(b.host, ignoreCase = true) && a.port == b.port
}

/** Nur Eintraege mit Titel und http(s)-Adresse - alles andere oeffnet die App nicht. */
fun Info?.rechtsseiten(): List<LegalLink> = this?.legalLinks.orEmpty().filter {
    it.title.isNotBlank() && (it.url.startsWith("https://", ignoreCase = true) || it.url.startsWith("http://", ignoreCase = true))
}

/** Die Faehigkeit, die eine API-Stufe freischaltet; null, wenn es dafuer keine eigene Faehigkeit gibt. */
internal fun faehigkeitFuerStufe(stufe: Int): String? = when (stufe) {
    1 -> "read"            // MIN_API
    2 -> "photos"          // API_PHOTOS
    4 -> "anniversaries"   // API_ANNIVERSARIES
    11 -> "bookmarks"      // API_BOOKMARKS
    API_EXPORT -> "export"
    else -> null
}

/**
 * Bietet der Server, was ab dieser API-Stufe dazukommt? Mit [Info.features] entscheidet die Liste: Eine Stufe ohne
 * eigene Faehigkeit gilt dann als nicht angeboten. Ohne die Liste gilt wie bisher `api >= stufe`.
 */
/**
 * Rechte je Baum, beschraenkt auf die gemeldeten Faehigkeiten: Bearbeiten nur mit "write", Hochladen nur mit
 * "photos", Freigeben nur mit "moderation". Ohne [Info.features] bleibt alles, wie der Server es meldet.
 */
internal fun Info.nachFaehigkeiten(): Info {
    val liste = features ?: return this
    return copy(trees = trees.map {
        it.copy(
            canEdit = it.canEdit && "write" in liste,
            canUpload = it.canUpload && "photos" in liste,
            canModerate = it.canModerate && "moderation" in liste,
        )
    })
}

fun Info?.hat(stufe: Int): Boolean {
    val info = this ?: return false
    val liste = info.features ?: return info.api >= stufe
    return faehigkeitFuerStufe(stufe)?.let { it in liste } ?: false
}

@Serializable
data class UserInfo(
    val loggedIn: Boolean = false,
    val userName: String = "",
    val realName: String = "",
    val isAdmin: Boolean = false,
    /** Ab Stufe 42: Zahl der Nachrichten im Posteingang (webtrees' eigenes Nachrichtensystem). */
    val messages: Int = 0,
)

@Serializable
data class TreeInfo(
    val name: String,
    val title: String = "",
    val individuals: Int = 0,
    val role: String = "visitor",
    val canEdit: Boolean = false,
    val canUpload: Boolean = false,
    val canModerate: Boolean = false,
    /** Datensaetze mit ausstehenden Aenderungen (nur fuer Moderatoren gefuellt) */
    val pending: Int = 0,
    val autoAccept: Boolean = false,
    val userXref: String = "",
    val defaultXref: String = "",
    /** Nummer der letzten Aenderung im Baum (ab API-Stufe 17), null bei aelteren Modulen. Nur auf Gleichheit vergleichen. */
    val lastChange: Long? = null,
    /** Ob dieser Benutzer den GEDCOM-Text der Datensaetze dieses Baums ansehen darf (ab API-Stufe 60; Regel von webtrees). */
    val showGedcom: Boolean = false,
    /** Mit wem webtrees fuer diesen Benutzer startet (ab API-Stufe 24): eigene Standardperson, "Das bin ich",
     *  Standardperson des Stammbaums, sonst die erste Person; leer, wenn er sie nicht sehen darf. */
    val startXref: String = "",
    /** Standardperson des Stammbaums (Verwaltung, ab API-Stufe 24). */
    val treeDefaultXref: String = "",
    /** Module, die dieser Benutzer in diesem Baum nutzen darf (z. B. "_dna4webtrees_"); leer bei aelteren Servern. */
    val availableModules: List<String> = emptyList(),
    /** Wie webtrees Notizen dieses Baums zeigt (ab API-Stufe 48): "markdown" oder "" fuer reinen Text; null bei aelteren Servern. */
    val formatText: String? = null,
)

@Serializable
data class DateJson(
    val text: String = "",
    val year: Int = 0,
    val jd: Int = 0,
    /** Das Datum, wie es im GEDCOM steht ("ABT 1850") - nur bei Ereignissen und erst ab API-Stufe 8, sonst leer. */
    val gedcom: String = "",
    /** Kalender des Datums (gregorian, julian, jewish, french, hijri, jalali, roman); leer bei älteren Servern. */
    val calendar: String = "",
)

@Serializable
data class PlaceJson(
    val name: String = "",
    val short: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
)

@Serializable
data class EventJson(val date: DateJson? = null, val place: PlaceJson? = null)

@Serializable
data class Person(
    val xref: String,
    val name: String = "",
    val sortName: String = "",
    /** Vor- und Nachname getrennt (Nachname samt Zusatz wie "de' Medici"), ab api4webtrees 1.6; sonst leer. */
    val given: String = "",
    val surname: String = "",
    val sex: String = "U",
    val isDead: Boolean = false,
    @SerialName("private") val isPrivate: Boolean = false,
    /** Lebensjahre, wie webtrees sie bildet ("1865–1918"); angezeigt wird [lifespan] mit Kennzeichen. */
    @SerialName("lifespan") val lifespanServer: String = "",
    /** Ab API-Stufe 44: Geburts- und Sterbedatum der Lebensjahre in GEDCOM-Form ("ABT 1865"), sonst null. */
    val lifespanGedcom: LifespanGedcom? = null,
    val birth: EventJson? = null,
    val death: EventJson? = null,
    val thumb: String? = null,
    val url: String = "",
    /** Nur bei Kindern in den Partnerfamilien (ab API-Stufe 10): ihre Heiraten, fuer die Lebenslinie der Eltern. */
    val marriages: List<MarriageJson> = emptyList(),
    /** Nur bei Kindern einer Familie (ab API-Stufe 48): ihr Verhältnis zu diesen Eltern (2 PEDI), null ohne. */
    val pedigree: String? = null,
    /** Ab API-Stufe 14 (sonst leer/null): Rufname, Taufe (CHR, sonst BAPM), Begraebnis (BURI, sonst CREM), erster Beruf. */
    val call: String = "",
    val chr: EventJson? = null,
    val buri: EventJson? = null,
    val occupation: String? = null,
    /** Nur in der Merkliste ab API-Stufe 30: die Notiz zum Favoriten. */
    val note: String = "",
    /** Ab API-Stufe 36: wer die Person sehen darf (visitor, member, manager) und welche Lebensdaten Besucher nicht sehen duerften. */
    val access: String? = null,
    val restricted: List<String> = emptyList(),
    /** Ab API-Stufe 36: wer den Namen sehen darf (bei Lebenden nach der Baumeinstellung "Namen Lebender zeigen"). */
    val nameAccess: String? = null,
) {
    /** Lebensjahre zur Anzeige, ungenaue Daten gekennzeichnet ("1865–~1918", Issue #44). */
    val lifespan: String get() = Lebensjahre.markiert(lifespanServer, lifespanGedcom)
}

/** Geburts- und Sterbedatum der Lebensjahre in GEDCOM-Form (api4webtrees ab Stufe 44), null wo keins ist. */
@Serializable
data class LifespanGedcom(val birth: String? = null, val death: String? = null)

/** Eine Heirat eines Kindes: Partner (leer, wenn privat), Datum und Ort (beides kann fehlen). */
@Serializable
data class MarriageJson(val family: String = "", val spouse: String = "", val date: DateJson? = null, val place: PlaceJson? = null)

@Serializable
data class SourceRef(
    val xref: String = "",
    val title: String = "",
    /** Seitenangabe des Verweises (PAGE, "Taufen 1833, Nr. 19"), ab api4webtrees mit Seitenangabe; sonst leer. */
    val page: String = "",
    /** Ab API-Stufe 18: Qualitaet (QUAY 0 unzuverlaessig ... 3 Primaerquelle), Datum und Text der Fundstelle (DATA), Notizen, Medien. */
    val quality: Int? = null,
    val date: DateJson? = null,
    val text: String = "",
    val notes: List<String> = emptyList(),
    val media: List<MediaJson> = emptyList(),
) {
    /** Eine Quelle ohne Datensatz ("laut Martha Meier"): nur Text, keine Quellenverwaltung. */
    val istText: Boolean get() = xref.isEmpty()

    /** Titel und Seite in einer Zeile: "Kirchenbuch Bienenbuettel, Taufen 1833, Nr. 19". */
    fun mitSeite(): String = title.ifBlank { xref } + page.replace('\n', ' ').trim().let { if (it.isEmpty()) "" else ", $it" }
}

@Serializable
data class FactJson(
    val id: String,
    val tag: String = "",
    val label: String = "",
    /** false: Hersteller-Tag, das webtrees nicht kennt (z. B. _INET) - die App blendet es aus. */
    val known: Boolean = true,
    val value: String = "",
    val type: String = "",
    val date: DateJson? = null,
    val place: PlaceJson? = null,
    val notes: List<String> = emptyList(),
    val sources: List<SourceRef> = emptyList(),
    /** Ab API-Stufe 19 (sonst leer/null): verlinkte Paten/Zeugen, freie aus Notizen, Art je Notiz, TYPE uebersetzt. */
    val associates: List<Associate> = emptyList(),
    val freeAssociates: List<FreeAssociate> = emptyList(),
    /** Parallel zu [notes]: "note" oder "associates" (die Notiz steckt schon in [freeAssociates]); leer bei aelteren Modulen. */
    val noteKinds: List<String> = emptyList(),
    val typeLabel: String? = null,
    /** Ab API-Stufe 23: Notiz, die auf einen Notiz-Datensatz zeigt (1 NOTE @N1@) - nicht als Text aendern. */
    val noteXref: String? = null,
    /** Ab API-Stufe 33: Adresse am Ereignis (2 ADDR, Zeilen mit \n), null ohne. */
    val address: String? = null,
    /** Ab API-Stufe 34: GEDCOM-L-Angaben ohne eigenes Feld (PLAC:_GOV, PLAC:_POST, PLAC:_MAIDENHEAD, ADDR:_NAME). */
    val extras: List<GedcomZusatz> = emptyList(),
    /** Ab API-Stufe 35: der Wert, wie er im GEDCOM steht, wenn [value] ihn übersetzt zeigt (1 _STAT NOT MARRIED); sonst null. */
    val gedcomValue: String? = null,
    /** Ab API-Stufe 36: wer das Ereignis sehen darf - visitor, member oder manager (RESN, Datenschutzregeln des Baums). */
    val access: String? = null,
    /** Ab API-Stufe 37: die übrigen Angaben (Alter, Ursache, Telefon, Abstammung ...), fertig übersetzt vom Server. */
    val details: List<FactDetail> = emptyList(),
    /** Ab API-Stufe 45, nur bei NAME: die Teile des Namens (2 NPFX, GIVN, NICK, SPFX, SURN, NSFX, _RUFNAME); sonst null. */
    val nameParts: NameParts? = null,
    /** Ab API-Stufe 48: Ursache (2 CAUS) und Alter (2 AGE) wie gespeichert, null ohne. */
    val cause: String? = null,
    val age: String? = null,
    /** Ab API-Stufe 67: Medien direkt am Ereignis (2 OBJE), etwa der Scan der Urkunde; leer ohne oder bei älterem Modul. */
    val media: List<MediaJson> = emptyList(),
)

/** Die Teile eines Namens, wie sie im GEDCOM stehen; null, wo eine Zeile fehlt. */
@Serializable
data class NameParts(
    val prefix: String? = null,
    val given: String? = null,
    val nickname: String? = null,
    val surnamePrefix: String? = null,
    val surname: String? = null,
    val suffix: String? = null,
    val callName: String? = null,
)

/** Ab dieser API-Stufe liefert api4webtrees die Namensteile ([FactJson.nameParts]) an jedem NAME-Fakt. */
const val API_NAME_PARTS = 45

/** Ab dieser Stufe schreibt api4webtrees die Namensteile ([FactRequest.nameParts]); darunter leitet es GIVN, SURN und NSFX aus dem Wert ab. */
const val API_NAME_PARTS_WRITE = 46

/**
 * Die Angaben zum Anzeigen: ohne Fortsetzungszeilen (CONT/CONC). Folgt eine Fortsetzung direkt auf die erste Zeile einer
 * Notiz, liefern Module bis 1.47 sie als eigene Angabe ("INDI:NOTE:CONT"), obwohl ihr Text schon im Wert steht.
 */
val FactJson.angaben: List<FactDetail> get() = details.filter { it.tag != "CONT" && it.tag != "CONC" }

/** Eine Angabe am Ereignis, wie webtrees sie zeigt; [level] 0 steht direkt am Ereignis, 1 darunter ... */
@Serializable
data class FactDetail(val tag: String = "", val label: String = "", val value: String = "", val level: Int = 0) {
    /** "Alter: 8 Tage", ohne Wert nur die Bezeichnung. */
    val text: String get() = if (value.isBlank()) label else "$label: $value"
}

/** Eine GEDCOM-L-Angabe an einem Ereignis: [tag] als Pfad unter dem Ereignis ("PLAC:_GOV"), [date] roh wie im GEDCOM. */
@Serializable
data class GedcomZusatz(val tag: String, val value: String = "", val date: String? = null)

/** Ab dieser API-Stufe liefert api4webtrees das GEDCOM-L-Addendum vollständig (extras, uids, Aufgaben- und Ortsfelder). */
const val API_GEDCOML = 34

/** Ab dieser Stufe schreibt api4webtrees Familienstand (gedcomValue), Hauptbild mit _PRIM und die Aufgabenfelder. */
const val API_GEDCOML_WRITE = 35

/** Ab dieser Stufe meldet api4webtrees an Ereignis, Person, Familie und Pate, wer sie sehen darf (access). */
const val API_ACCESS = 36

/**
 * Pate, Trauzeuge oder sonst Beteiligter mit eigenem Datensatz (2 _ASSO am Ereignis, 1 ASSO an der Person).
 * [role] ist normalisiert (godparent, witness, other), [rela] der Rohwert, [label] die Uebersetzung ("Patin").
 * [isPrivate]: Name und Geschlecht fehlen, die App zeigt nur "privat". [level1]: an der Person statt an der Taufe erfasst.
 */
@Serializable
data class Associate(
    val xref: String = "",
    val name: String? = null,
    val sex: String? = null,
    val rela: String = "",
    val role: String = "other",
    val label: String = "",
    @SerialName("private") val isPrivate: Boolean = false,
    /** Ab API-Stufe 36: wer den Paten/Zeugen sehen darf. */
    val access: String? = null,
    val level1: Boolean = false,
    val notes: List<String> = emptyList(),
    val sources: List<SourceRef> = emptyList(),
)

/** Pate/Zeuge ohne Datensatz aus einer Notiz "Paten: A, Beruf zu Ort; B": [name] bis zum Komma, [detail] der Rest; alte Schreibweise ohne ";" nur [text]. */
@Serializable
data class FreeAssociate(
    val role: String = "other",
    val name: String? = null,
    val detail: String? = null,
    val text: String = "",
)

/** Wo eine Person Pate oder Zeuge ist (Gegenrichtung): das Ereignis ([tag], [label]) am Datensatz [record] (INDI oder FAM). */
@Serializable
data class AssociatedIn(
    val record: String = "",
    val recordType: String = "INDI",
    val name: String = "",
    val tag: String = "",
    val label: String = "",
    val factId: String = "",
    val date: DateJson? = null,
    val place: PlaceJson? = null,
    val rela: String = "",
    val role: String = "other",
    /** Die Rolle uebersetzt ("Pate", "Zeugin"). */
    val label2: String = "",
    val level1: Boolean = false,
    val url: String = "",
    /** Bei Familien (erbeten, noch nicht im Modul): die Partner, damit der Eintrag zu einer Person fuehrt. */
    val husband: String? = null,
    val wife: String? = null,
)

/** Ab dieser Stufe liefert api4webtrees Paten und Trauzeugen (associates, freeAssociates, associatedIn, typeLabel). */
const val API_ASSOCIATES = 19

@Serializable
data class MediaJson(
    val xref: String = "",
    val title: String = "",
    val mime: String = "",
    val isImage: Boolean = false,
    val thumb: String? = null,
    val file: String = "",
    val url: String = "",
    /** Nur in der Fotouebersicht (MediaList): bis zu drei verknuepfte Personen. */
    val people: List<PersonRef> = emptyList(),
    /** Pfad der Datei im Medienordner des Baums (ab API-Stufe 9); null bei Internetadressen oder aelterem Modul. */
    val path: String? = null,
    /** Art (photo, document ...) und Format (JPG, PDF) - ab API-Stufe 23. */
    val type: String? = null,
    val format: String? = null,
    /** Nur bei Medien eines Orts: Dateigroesse und Bildmasse, wie webtrees sie zeigt. */
    val info: List<String> = emptyList(),
    /** Ab API-Stufe 34: GEDCOM-L "_PRIM Y" - das Bild, das andere Programme als Hauptbild zeigen. */
    val highlighted: Boolean = false,
    /** Notizen am Medienobjekt; nur bei Medien an Fundstellen und Ereignissen. */
    val notes: List<String> = emptyList(),
)

@Serializable
data class PersonRef(val xref: String, val name: String = "")

@Serializable
data class MediaPage(val page: Int = 1, val nextPage: Int? = null, val data: List<MediaJson> = emptyList())

@Serializable
data class FamilyJson(
    val xref: String,
    val name: String = "",
    val url: String = "",
    val husband: Person? = null,
    val wife: Person? = null,
    val spouse: Person? = null,
    val marriage: EventJson? = null,
    val facts: List<FactJson> = emptyList(),
    val children: List<Person> = emptyList(),
    val media: List<MediaJson> = emptyList(),
    /** Nur in stepFamilies: der gemeinsame Elternteil (XREF). */
    val parent: String? = null,
    /** Ab API-Stufe 30 (nur in der Family-Antwort): Forschungsaufgaben und letzte Aenderung. */
    val tasks: List<TaskJson> = emptyList(),
    val lastChange: LastChange? = null,
    /** Ab API-Stufe 34: eindeutige Kennungen (1 _UID). */
    val uids: List<String> = emptyList(),
    /** Ab API-Stufe 36: wer die Familie sehen darf (webtrees verbirgt sie, sobald ein Mitglied privat ist). */
    val access: String? = null,
    /** Ab API-Stufe 48, nur in parentFamilies: Verhältnis der Person zu diesen Eltern (2 PEDI: BIRTH, ADOPTED, FOSTER ...), null ohne. */
    val pedigree: String? = null,
)

@Serializable
data class IndividualDetail(
    val person: Person,
    /** "Urgrossmutter" ... - Verwandtschaft zur Bezugsperson, leer wenn unbekannt (Modul ab API 2). */
    val relationship: String = "",
    val canEdit: Boolean = false,
    val facts: List<FactJson> = emptyList(),
    val parentFamilies: List<FamilyJson> = emptyList(),
    val spouseFamilies: List<FamilyJson> = emptyList(),
    /** Familien der Eltern mit anderen Partnern, ihre Kinder sind die Halbgeschwister (api4webtrees ab 1.8.0, Stufe 12). */
    val stepFamilies: List<FamilyJson> = emptyList(),
    val media: List<MediaJson> = emptyList(),
    /** Wo die Person Pate oder Zeuge ist (ab API-Stufe 19, sonst leer), nach Datum. */
    val associatedIn: List<AssociatedIn> = emptyList(),
    /** Ab API-Stufe 30: Forschungsaufgaben und letzte Aenderung. */
    val tasks: List<TaskJson> = emptyList(),
    val lastChange: LastChange? = null,
    /** Ab API-Stufe 34: eindeutige Kennungen (1 _UID). */
    val uids: List<String> = emptyList(),
)

/** Ein Halbgeschwister und ob es ueber den Vater verwandt ist (sonst ueber die Mutter). */
data class HalfSibling(val person: Person, val paternal: Boolean)

/** Halbgeschwister aus stepFamilies, vaeterlicherseits zuerst; leer bei Modulen vor 1.8.0. */
fun IndividualDetail.halfSiblings(): List<HalfSibling> {
    val fathers = parentFamilies.mapNotNull { it.husband?.xref }.toSet()
    val full = parentFamilies.flatMap { it.children }.map { it.xref }.toSet()
    return stepFamilies
        .flatMap { family -> family.children.map { HalfSibling(it, family.parent != null && family.parent in fathers) } }
        .filter { it.person.xref != person.xref && it.person.xref !in full }
        .distinctBy { it.person.xref }
        .sortedByDescending { it.paternal }
}

@Serializable
data class PersonPage(
    val query: String = "",
    val page: Int = 1,
    val nextPage: Int? = null,
    val data: List<Person> = emptyList(),
)

@Serializable
data class Ancestor(
    val n: Int,
    val person: Person,
    val hasParents: Boolean = false,
    /** Nur mit siblings=1 ab API-Stufe 15: die anderen Kinder der Elternfamilie (ohne Halbgeschwister); sonst null. */
    val siblings: List<Person>? = null,
    /** Heirat der Eltern dieses Ahns (ab API-Stufe 64; vorher und ohne Heirat null). */
    val parentsMarriage: EventJson? = null,
)

@Serializable
data class Pedigree(
    val root: String = "",
    val generations: Int = 0,
    val ancestors: List<Ancestor> = emptyList(),
)

@Serializable
data class DescendantFamily(
    val xref: String,
    val spouse: Person? = null,
    val marriage: EventJson? = null,
    val children: List<DescendantNode> = emptyList(),
)

@Serializable
data class DescendantNode(
    val person: Person,
    val families: List<DescendantFamily> = emptyList(),
    /** Nur in der App: unterste gezeigte Reihe, unter der es weitere Nachkommen gibt (Baum zum Aufklappen nach unten). */
    @kotlinx.serialization.Transient val weitere: Boolean = false,
    /** Nur in der App: von Hand aufgeklappt - laesst sich wieder zuklappen. */
    @kotlinx.serialization.Transient val aufgeklappt: Boolean = false,
)

@Serializable
data class Descendants(val root: String = "", val generations: Int = 0, val tree: DescendantNode)

/** Merkliste (ab API-Stufe 11): die gemerkten Personen des Benutzers in diesem Baum. */
/** Das webtrees-Modul dna4webtrees: alles zu DNA kommt von dort (JSON-Routen ab 0.9.0, die Linien ab 0.11.0), nicht aus api4webtrees. */
const val DNA_MODUL = "_dna4webtrees_"

/** Welche Vererbungslinie: Y-Chromosom (Vater an Sohn), mitochondriale DNA (Mutter an alle Kinder) oder X-Chromosom. */
enum class DnaLinie(val code: String) { Y("y"), Mt("mt"), X("x") }

/** Die Linie endet an dieser Person: die Eltern sind nicht als leibliche eingetragen bzw. das Geschlecht fehlt. */
const val DNA_STOP_NICHT_LEIBLICH = "non-biological"
const val DNA_STOP_GESCHLECHT = "unknown-sex"

/**
 * Ein Vorfahr auf der Linie - nur die Kennung; Name und Bild holt die App ueber api4webtrees. [sex] ("M", "F", "U") steht
 * auch bei Personen, die der Benutzer nicht sehen darf ([private]). [sosa]: alle Kekule-Nummern, unter denen er in dieser
 * Generation steht (mehrere bei Ahnenschwund). [carrier] ist nur bei einer Ausgangsperson falsch, die die Linie nicht
 * traegt (Y-Linie einer Frau).
 */
@Serializable
data class DnaVorfahr(
    val xref: String, val private: Boolean = false, val sex: String = "U",
    val sosa: List<Long> = emptyList(), val carrier: Boolean = true, val stop: String? = null,
)

/** Eine Generation der Linie; 0 ist die Ausgangsperson. [possible]: so viele Vorfahren haette ein lueckenloser Baum hier. */
@Serializable
data class DnaGeneration(val generation: Int = 0, val possible: Int = 1, val people: List<DnaVorfahr> = emptyList())

/** Ein Nachkomme auf der Linie mit denen seiner Kinder, die sie von ihm haben koennen. */
@Serializable
data class DnaNachkomme(
    val xref: String,
    val private: Boolean = false,
    val sex: String = "U",
    val carrier: Boolean = true,
    /** Kann die Linie an Kinder weitergeben (ein Mann gibt mitochondriale DNA nicht weiter). */
    val passesOn: Boolean = true,
    val stop: String? = null,
    val children: List<DnaNachkomme> = emptyList(),
)

/**
 * Antwort der Route ApiLines von dna4webtrees: fuer Vorfahren [generationsList], fuer Nachkommen [tree] und [count]. Der Server leitet
 * die Linie aus den eingetragenen Verwandtschaften ab - es ist kein Testergebnis.
 */
@Serializable
data class DnaLinien(
    val root: String = "",
    val line: String = "",
    val direction: String = "",
    val generations: Int = 0,
    val generationsList: List<DnaGeneration> = emptyList(),
    val count: Int = 0,
    val tree: DnaNachkomme? = null,
)

@Serializable
data class BookmarkList(val data: List<Person> = emptyList(), /** Ab Stufe 30: die Favoriten des Stammbaums (Verwalter setzen sie). */ val treeFavorites: List<Person> = emptyList())

@Serializable
data class BookmarkRequest(val xref: String, val add: Boolean, val note: String? = null, val forTree: Boolean = false)

@Serializable
data class ReorderRequest(val type: String, val order: List<String>)

/** Vorhandene Person anfuegen (Route Link, ab Stufe 8): [individual] wird [relation] von [relativeTo]. */
@Serializable
data class LinkRequest(
    val individual: String, val relation: String, val relativeTo: String, val family: String? = null, val marriageDate: String? = null, val marriagePlace: String? = null,
    /**
     * Ab API-Stufe 48, bei relation child: Verhältnis zu den Eltern (BIRTH, ADOPTED, FOSTER ...). Ist das Kind schon in der
     * Familie, ändert die Anfrage nur dieses Verhältnis ("" entfernt es); null = nicht senden.
     */
    val pedigree: String? = null,
)

/** Letzte Aenderung eines Datensatzes (CHAN). */
@Serializable
data class LastChange(val time: String = "", val user: String = "")

/** Ein Eintrag im Aenderungsverlauf des Baums. */
@Serializable
data class ChangeEntry(val time: String = "", val user: String = "", val xref: String = "", val type: String = "", val name: String = "", val action: String = "", val pending: Boolean = false)

@Serializable
data class ChangeList(val ok: Boolean = false, val changes: List<ChangeEntry> = emptyList())

/** Startperson festlegen (ab API-Stufe 24): ohne [forTree] die eigene Standardperson, mit die des Stammbaums. */
const val API_START_PERSON = 24

@Serializable
data class StartPersonRequest(val xref: String, val forTree: Boolean = false)

@Serializable
data class StartPersonResult(val ok: Boolean = false, val startXref: String = "", val defaultXref: String = "", val treeDefaultXref: String = "")

@Serializable
data class PendingRecord(
    val xref: String,
    val type: String = "",
    val name: String = "",
    /** new | changed | deleted */
    val kind: String = "changed",
    val changes: Int = 0,
    val users: List<String> = emptyList(),
    val time: String = "",
)

@Serializable
data class PendingList(val data: List<PendingRecord> = emptyList())

@Serializable
data class ModerationResult(val ok: Boolean = false, val pending: Int = 0)

@Serializable
data class Anniversary(
    val inDays: Int = 0,
    val tag: String = "",
    val label: String = "",
    val years: Int = 0,
    val date: DateJson? = null,
    val xref: String = "",
    val name: String = "",
    val person: Person? = null,
    val couple: List<Person> = emptyList(),
)

@Serializable
data class AnniversaryList(val days: Int = 0, val data: List<Anniversary> = emptyList())

@Serializable
data class TagInfo(
    val tag: String, val label: String = "", val isEvent: Boolean = false,
    /** Ab API-Stufe 48 (Tags mit all=1): false = steht unter "Weitere …" (Adoption, Testament, Ehevertrag ...); davor immer true. */
    val common: Boolean = true,
)

/** Ein Wert einer Auswahlliste von webtrees mit seiner Bezeichnung (Art des Namens, Verhältnis zu den Eltern). */
@Serializable
data class Wahlwert(val value: String, val label: String = "")

@Serializable
data class TagList(
    val type: String = "", val data: List<TagInfo> = emptyList(),
    /** Ab API-Stufe 48, nur bei INDI: Arten eines Namens (2 TYPE: BIRTH, MARRIED, AKA ...) und Verhältnisse zu den Eltern (2 PEDI). */
    val nameTypes: List<Wahlwert> = emptyList(),
    val pedigrees: List<Wahlwert> = emptyList(),
)

/**
 * Ab dieser Stufe: weitere Namen mit Art, alle Ereignisarten von webtrees (Tags mit all=1), Ursache und Alter am Ereignis,
 * Verhältnis eines Kindes zu den Eltern (pedigree) lesen und schreiben.
 */
const val API_NAMES_EVENTS = 48

/** Ab dieser Stufe nimmt AddIndividual den Spitznamen (nickname, 2 NICK) gleich beim Anlegen an. */
const val API_NICKNAME_ADD = 49

/** Ab dieser Stufe: Route Extract - ein Ausschnitt des Baums als GEDCOM oder GEDZIP mit Bildern. */
const val API_EXTRACT = 50

/** Ab dieser Stufe: Route Gedcom - der GEDCOM-Text eines Datensatzes zum Ansehen; wer darf, sagt TreeInfo.showGedcom. */
const val API_GEDCOM = 60

/**
 * Ab dieser Stufe wechselt POST Fact mit factId und [FactRequest.tag] die Ereignisart, alles darunter bleibt (Issue 53).
 * Nur innerhalb der Gruppen in [ART_GRUPPEN]; sonst antwortet der Server invalid-tag.
 */
const val API_FACT_TAG = 65

/**
 * Ab dieser Stufe liefert jedes Ereignis seine Medien ([FactJson.media]); Media und UnlinkMedia nehmen die Kennung
 * eines Ereignisses und hängen oder lösen das Medium dort statt am Datensatz.
 */
const val API_FACT_MEDIA = 67

/** Ab dieser Stufe dreht POST MediaRotate das Bild eines Medienobjekts dauerhaft (neue Datei, Ausschnitte drehen mit). */
const val API_MEDIA_ROTATE = 69

/** Ereignisarten, die sich ineinander umwandeln lassen (wie api4webtrees Stufe 65). */
val ART_GRUPPEN: List<List<String>> = listOf(listOf("BIRT", "CHR", "BAPM"), listOf("DEAT", "BURI", "CREM"), listOf("MARR", "ENGA", "MARB"))

/** Die Arten, in die sich [tag] umwandeln laesst (ohne [tag] selbst); leer, wenn keine. */
fun artWechsel(tag: String): List<String> = ART_GRUPPEN.firstOrNull { tag in it }?.minus(tag).orEmpty()
