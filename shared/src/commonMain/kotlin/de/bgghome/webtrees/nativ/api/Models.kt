package de.bgghome.webtrees.nativ.api

import de.bgghome.webtrees.nativ.data.Lebensjahre
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
)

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

/** Antwort von Places: Ortsnamen des Baums als Vorschlaege beim Tippen. */
@Serializable
data class PlaceList(val query: String = "", val data: List<String> = emptyList())

/** Ab dieser Stufe: Ortsliste (Places?list=1) und ein Ort (Place). */
const val API_PLACE_LIST = 21

/** Ab dieser Stufe: Ortsdaten speichern (POST Place). */
const val API_PLACE_WRITE = 22

/** Ab dieser Stufe: Orte umbenennen und zusammenfuehren (POST PlaceRename). */
const val API_PLACE_RENAME = 23
/** Ab Stufe 27: _LOC-Hierarchie (Hoefe/Haeuser als Unterorte), TYPE und Ereignisse am Ort. */
const val API_LOC_HIERARCHY = 27

/**
 * Ab Stufe 32: Verweise "3 _LOC" an den Ereignissen (beim Schreiben von selbst, linkEvents fuer vorhandene, unlinked
 * zaehlt die ohne), GOV-Typnummer der Art schreiben (govType), Oberort aendert nur den aktuellen Zeiger.
 */
const val API_LOC_LINKS = 32

/** Ab dieser Stufe schreibt POST Place die amtliche Kennung (adminId mit adminIdType). */
const val API_ADMIN_ID = 53
/** Ab Stufe 33: Adresse am Ereignis (address an jedem Fakt, POST Fact mit address). */
const val API_ADDRESS = 33

/** Ab Stufe 29: Personen zusammenfuehren (POST Merge, MergeUndo, Merges) - nur Verwalter des Stammbaums. */
const val API_MERGE = 29

/** Ein Fakt in der Vorschau des Zusammenfuehrens: [same] wortgleich auch bei der anderen Person, [link] bleibt immer, [keep] Vorschlag. */
@Serializable
data class MergeFact(val id: String, val tag: String = "", val label: String = "", val text: String = "", val same: Boolean = false, val link: Boolean = false, val keep: Boolean = true)

/** Ein Datensatz, der auf die zweite Person zeigt (Familie, Quelle, Notiz ...). */
@Serializable
data class MergeLink(val xref: String, val type: String = "", val name: String = "")

/** Ein weiteres Paar, das wahrscheinlich dieselbe Person ist (father, mother, spouse, child). */
@Serializable
data class MergeSuggestion(val role: String = "", val xref1: String, val name1: String = "", val xref2: String, val name2: String = "")

/** Antwort von Merge mit preview. */
@Serializable
data class MergePreview(
    val ok: Boolean = false,
    val person1: Person,
    val person2: Person,
    val facts1: List<MergeFact> = emptyList(),
    val facts2: List<MergeFact> = emptyList(),
    val links: List<MergeLink> = emptyList(),
    val suggestions: List<MergeSuggestion> = emptyList(),
)

/** Antwort von Merge ohne preview: [xref] bleibt, [removed] ist weg, [mergeId] fuer Rueckgaengig. */
@Serializable
data class MergeResult(val ok: Boolean = false, val xref: String = "", val removed: String = "", val mergeId: String = "", val records: Int = 0, val pending: Boolean = false)

/** Ein seitdem geaenderter Datensatz, der das Rueckgaengig verhindert. */
@Serializable
data class MergeChanged(val xref: String, val name: String = "")

/** Antwort von MergeUndo; bei ok = false mit [error] "changed-since" und [changed]. */
@Serializable
data class MergeUndoResult(val ok: Boolean = false, val preview: Boolean = false, val xref: String = "", val removed: String = "", val records: Int = 0,
    val pending: Boolean = false, val error: String? = null, val changed: List<MergeChanged> = emptyList())

/** Ein Eintrag im Protokoll der Zusammenfuehrungen (Merges), [undone] = Zeitpunkt des Rueckgaengig oder null. */
@Serializable
data class MergeEntry(val id: String, val time: String = "", val user: String = "", val xref: String = "", val name: String = "", val removed: String = "",
    val removedName: String = "", val records: Int = 0, val undone: String? = null)

@Serializable
data class MergeList(val ok: Boolean = false, val merges: List<MergeEntry> = emptyList())

@Serializable
data class PlaceRenameLocation(val from: String? = null, val to: String? = null, val conflicts: List<String> = emptyList())

/** Antwort von PlaceRename - mit preview nur die Zahlen. */
@Serializable
data class PlaceRenameResult(
    val ok: Boolean = false,
    val preview: Boolean = false,
    val from: String = "",
    val to: String = "",
    val merge: Boolean = false,
    val records: Int = 0,
    val events: Int = 0,
    val subPlaces: Int = 0,
    val skipped: Int = 0,
    val location: PlaceRenameLocation = PlaceRenameLocation(),
    val pending: Boolean = false,
)

/**
 * Ortsdaten speichern: null = nicht anfassen. Koordinaten nur mit [koordinatenAendern]; dann entfernt lat/lng null sie.
 * [mapData]: auch in die Geografischen Daten von webtrees (nur Administratoren).
 */
data class PlaceRequest(
    val name: String,
    val gov: String? = null,
    val note: String? = null,
    val koordinatenAendern: Boolean = false,
    val lat: Double? = null,
    val lng: Double? = null,
    val mapData: Boolean = false,
    /** Die verknuepften Medienobjekte (Kennungen); ersetzt die Liste. null = nicht anfassen. */
    val media: List<String>? = null,
    val postalCode: String? = null,
    val region: String? = null,
    val country: String? = null,
    val shortName: String? = null,
    /** Art des Orts (TYPE am _LOC: Hof, Haus, Gemeinde ...), ab Stufe 27; "" entfernt. */
    val type: String? = null,
    /** Uebergeordneter _LOC (Hierarchie "1 _LOC @L1@"), ab Stufe 27 - nur mit parentAendern; null loest. */
    val parentAendern: Boolean = false,
    val parent: String? = null,
    /** GOV-Typnummer der Art (2 _GOVTYPE), ab Stufe 32 - nur mit govTypeAendern; null entfernt. */
    val govTypeAendern: Boolean = false,
    val govType: String? = null,
    /** Ab Stufe 32: alle Ereignisse am Ort ohne Verweis bekommen "3 _LOC" auf diesen Ortsdatensatz. */
    val linkEvents: Boolean = false,
    /**
     * Amtliche Kennung (1 _AIDN mit 2 TYPE: AGS, INSEE ...), ab Stufe 53. Geaendert wird die juengste Kennung der Art
     * [adminIdType], andere bleiben; "" entfernt die Kennungen dieser Art. null = nicht anfassen.
     */
    val adminId: String? = null,
    val adminIdType: String? = null,
    /** Die weiteren Namen des Orts (ab Stufe 53) nach dem ersten: ersetzt die Liste. null = nicht anfassen. */
    val otherNames: List<LocWert>? = null,
)

/** Ein Ort der Ortsliste - der PLAC-Text, wie er an sichtbaren Ereignissen steht. */
@Serializable
data class PlaceSummary(
    val name: String,
    val events: Int = 0,
    val individuals: Int = 0,
    val families: Int = 0,
    val lat: Double? = null,
    val lng: Double? = null,
    /** Herkunft der Koordinaten: "location" (_LOC), "mapData" (Geografische Daten), "event" (MAP am Ereignis). */
    val coordSource: String? = null,
    /** Kennung des _LOC-Datensatzes, wenn der Ort einen hat. */
    val location: String? = null,
    val gov: String? = null,
    /** Kurzname aus dem _LOC (NAME/ABBR) - fuer "Orte kuerzen" in Buechern. */
    val shortName: String? = null,
    /** Art des Orts aus dem _LOC (TYPE: Hof, Haus ...), ab Stufe 27. Orte nur aus der _LOC-Hierarchie haben events 0. */
    val type: String? = null,
    /** GOV-Typnummer der Art (GEDCOM-L 2 _GOVTYPE: 24 Hof, 55 Dorf ...), api4webtrees ab 1.18.1. */
    val govType: String? = null,
    /** Ereignisse am Ort ohne Verweis "3 _LOC" (ab Stufe 32; vorher null). */
    val unlinked: Int? = null,
)

@Serializable
data class PlaceSummaryList(val total: Int = 0, val places: List<PlaceSummary> = emptyList())

@Serializable
data class PlaceEvent(val tag: String = "", val label: String = "", val date: DateJson? = null)

@Serializable
data class PlaceUsePerson(
    val xref: String,
    val name: String = "",
    val sex: String = "U",
    val isDead: Boolean = false,
    @SerialName("private") val isPrivate: Boolean = false,
    @SerialName("lifespan") val lifespanServer: String = "",
    val lifespanGedcom: LifespanGedcom? = null,
    val thumb: String? = null,
    val url: String = "",
    val facts: List<PlaceEvent> = emptyList(),
) {
    val lifespan: String get() = Lebensjahre.markiert(lifespanServer, lifespanGedcom)

    fun person() = Person(xref = xref, name = name, sex = sex, isDead = isDead, isPrivate = isPrivate, lifespanServer = lifespanServer, lifespanGedcom = lifespanGedcom, thumb = thumb, url = url)
}

@Serializable
data class PlaceUseFamily(
    val xref: String,
    val name: String = "",
    val husband: String? = null,
    val wife: String? = null,
    val facts: List<PlaceEvent> = emptyList(),
)

/** Ort darunter; [location] und [type] (Hof, Haus ...) aus dem _LOC, ab Stufe 27. */
@Serializable
data class PlaceChild(val name: String, val events: Int = 0, val location: String? = null, val type: String? = null, val govType: String? = null,
    /** Ereignisse am Unterort samt seinen Unterorten (ab API-Stufe 64; vorher null). */
    val eventsBelow: Int? = null)

/** Quellenangabe am _LOC: Quelle (xref null bei Text-Quelle) und Seite. */
@Serializable
data class LocationSource(val xref: String? = null, val title: String? = null, val page: String? = null)

/** Uebergeordneter Ort in der _LOC-Hierarchie ("1 _LOC @L1@" mit 2 TYPE POLI/RELI/GEOG/CULT und 2 DATE), ab Stufe 27. */
@Serializable
data class LocationParent(val xref: String, val name: String = "", val fullName: String = "", val type: String? = null, val date: DateJson? = null)

/** Ereignis am Ort selbst ("1 EVEN" am _LOC: Brand, Umbau, Besitzwechsel ...), ab Stufe 27. */
@Serializable
data class LocationEvent(
    val factId: String = "",
    val type: String? = null,
    val label: String = "",
    val value: String? = null,
    val date: DateJson? = null,
    val place: String? = null,
    val notes: List<String> = emptyList(),
    val sources: List<LocationSource> = emptyList(),
)

/** Der GEDCOM-L-Datensatz _LOC eines Orts. */
@Serializable
data class LocationJson(
    val xref: String,
    val name: String = "",
    /** Art des Orts (TYPE: Hof, Haus, Gemeinde ...), ab Stufe 27; bei mehreren datierten Arten die letzte. */
    val type: String? = null,
    /** GOV-Typnummer der Art (GEDCOM-L 2 _GOVTYPE), api4webtrees ab 1.18.1. */
    val govType: String? = null,
    val parents: List<LocationParent> = emptyList(),
    val events: List<LocationEvent> = emptyList(),
    val gov: String? = null,
    val shortName: String? = null,
    val postalCode: String? = null,
    val region: String? = null,
    val country: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val notes: List<String> = emptyList(),
    val sources: List<LocationSource> = emptyList(),
    val media: List<MediaJson> = emptyList(),
    val canEdit: Boolean = false,
    val url: String = "",
    /** Ab API-Stufe 34 (GEDCOM-L): alle Namen und Arten mit Datum, Postleitzahlen, amtliche Kennungen (_AIDN), Bevölkerung (_DMGD). */
    val names: List<LocWert> = emptyList(),
    val types: List<LocWert> = emptyList(),
    val postalCodes: List<LocWert> = emptyList(),
    val adminIds: List<LocWert> = emptyList(),
    val demographics: List<LocWert> = emptyList(),
    val maidenhead: String? = null,
    val religion: String? = null,
    val uids: List<String> = emptyList(),
)

/** Ein datierter Wert am Ortsdatensatz: Name (mit [lang], [abbr]), Art (mit [govType]), Kennung oder Zahl (mit [type]). */
@Serializable
data class LocWert(val value: String = "", val date: String? = null, val type: String? = null, val govType: String? = null,
    val lang: String? = null, val abbr: String? = null)

/** Ereignisse am Ort nach Art (Kacheln der Ortsansicht). */
@Serializable
data class PlaceEventCounts(val birth: Int = 0, val marriage: Int = 0, val death: Int = 0, val other: Int = 0)

@Serializable
data class PlaceDetail(
    val name: String,
    val eventCounts: PlaceEventCounts? = null,
    val levels: List<String> = emptyList(),
    val parent: String? = null,
    val children: List<PlaceChild> = emptyList(),
    val events: Int = 0,
    /** Ereignisse hier und an allen Orten darunter, gesamt und nach Art (ab API-Stufe 64; vorher null). */
    val eventsBelow: Int? = null,
    val eventCountsBelow: PlaceEventCounts? = null,
    /** Ereignisse hier ohne Verweis "3 _LOC" (ab Stufe 32; vorher null). */
    val unlinked: Int? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val coordSource: String? = null,
    val location: LocationJson? = null,
    val individuals: List<PlaceUsePerson> = emptyList(),
    val families: List<PlaceUseFamily> = emptyList(),
    val moreIndividuals: Int = 0,
    val moreFamilies: Int = 0,
    val canEdit: Boolean = false,
)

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

/** Ab Stufe 42: Nachrichten ueber webtrees' eigenes Nachrichtensystem (Tabelle message, Block "Nachrichten" auf "Meine Seite"). */
const val API_MESSAGES = 42

/** Ein Datensatz dieses Servers, der in einer Nachricht genannt wird; xref null = fehlt oder darf nicht gesehen werden. */
@Serializable
data class MessageLink(val url: String = "", val type: String = "", val xref: String? = null)

/**
 * Eine Nachricht im Posteingang. webtrees speichert die fertige Mail-Fassung (body); text ist die Nachricht allein,
 * url die Seite, von der aus gesendet wurde. senderName/senderUser fehlen, wenn das Konto des Absenders nicht mehr existiert.
 */
@Serializable
data class MessageJson(
    val id: Int = 0,
    val created: String = "",
    val sender: String = "",
    val senderName: String? = null,
    val senderUser: String? = null,
    val subject: String = "",
    val text: String = "",
    val url: String = "",
    val body: String = "",
    val links: List<MessageLink> = emptyList(),
) {
    /** Anzeigename des Absenders: Name, sonst Benutzername, sonst die E-Mail-Adresse. */
    val absender: String get() = senderName?.ifBlank { null } ?: senderUser?.ifBlank { null } ?: sender
}

/** An wen der Benutzer schreiben kann; contact: messaging, messaging2 (intern + Mail), messaging3 (nur Mail), mailto. */
@Serializable
data class MessageRecipient(val user: String = "", val name: String = "", val contact: String = "")

@Serializable
data class MessagePage(
    val messages: List<MessageJson> = emptyList(),
    val recipients: List<MessageRecipient> = emptyList(),
    val page: Int = 1,
    val nextPage: Int? = null,
)

@Serializable
data class MessageRequest(val to: List<String>, val subject: String, val body: String, val url: String? = null)

@Serializable
data class MessageSendResult(val ok: Boolean = false, val delivered: List<String> = emptyList())

@Serializable
data class MessageDeleteRequest(val ids: List<Int>)

@Serializable
data class MessageDeleteResult(val ok: Boolean = false, val deleted: Int = 0)

/** Ab Stufe 30: Forschungsaufgaben (webtrees _TODO), Reihenfolge, Aenderungsverlauf, Merkliste in den Favoriten. */
const val API_TASKS = 30

/** Eine Forschungsaufgabe an Person oder Familie. */
@Serializable
data class TaskJson(val record: String, val recordType: String = "INDI", val name: String = "", val factId: String = "", val text: String = "",
    val date: DateJson? = null, val jd: Int? = null, val user: String = "", val note: String = "", val pending: Boolean = false,
    /** Ab API-Stufe 34 (GEDCOM-L): DESC, _CAT, _PRTY (0-8), TYPE (0 Recherche, 1 Schriftverkehr, 2 Sonstiges), STAT, _RDATE, _CDATE, DATA, REPO. */
    val description: String? = null, val category: String? = null, val priority: String? = null, val taskType: String? = null,
    val status: String? = null, val reminder: DateJson? = null, val completed: DateJson? = null, val solution: String? = null,
    val repository: TaskRepo? = null)

/** Das Archiv einer Aufgabe (REPO); [name] null, wenn der Benutzer es nicht sehen darf. */
@Serializable
data class TaskRepo(val xref: String, val name: String? = null)

@Serializable
data class TaskList(val ok: Boolean = false, val today: Int = 0, val tasks: List<TaskJson> = emptyList())

@Serializable
data class TaskRequest(val factId: String? = null, val text: String, val date: String? = null, val user: String? = null, val note: String? = null,
    /** Ab API-Stufe 35 (GEDCOM-L): null = nicht anfassen, "" = Zeile entfernen. */
    val description: String? = null, val category: String? = null, val priority: String? = null, val taskType: String? = null,
    val status: String? = null, val reminder: String? = null, val completed: String? = null, val solution: String? = null,
    val repository: String? = null)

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

/** Ein Datensatz als GEDCOM-Text, vom Server fuer den Benutzer gefiltert; [type] ist die Datensatzart (INDI, FAM, SOUR ...). */
@Serializable
data class GedcomRecord(val xref: String = "", val type: String = "", val name: String = "", val canEdit: Boolean = false, val gedcom: String = "")

/**
 * Ausschnitt als GEDCOM (Route Extract, Stufe 50): die Personen und Familien in [xrefs], die verbindenden Familien und was
 * sie an Quellen, Notizen, Medien, Archiven und Orten brauchen. [privacy] visitor, member, manager oder none - welche der
 * Rolle erlaubt sind, wie im Sammelbehaelter von webtrees. [media]: GEDZIP mit den Bildern.
 */
@Serializable
data class ExtractRequest(
    val xrefs: List<String>,
    val privacy: String = "visitor",
    val media: Boolean = false,
    val filename: String? = null,
)

@Serializable
data class WriteResult(
    val ok: Boolean = false,
    val xref: String = "",
    val pending: Boolean = false,
    val family: String? = null,
    val media: String? = null,
    /** Route Citation: die neue Kennung des Ereignisses (Hash des Inhalts, aendert sich mit jedem Schreiben). */
    val factId: String? = null,
    /** Route MediaFromFile: true, wenn es das Medienobjekt zu der Datei schon gab. */
    val existing: Boolean? = null,
    /** Route Place: so viele Ereignisse bekamen den Verweis auf den _LOC. */
    val linked: Int? = null,
    /** Route Place: Koordinaten auch in die Geografischen Daten von webtrees geschrieben. */
    val mapData: Boolean? = null,
)

@Serializable
data class MediaFromFileRequest(val file: String, val title: String? = null, val type: String? = null)

/**
 * Quellenverweis anlegen, aendern, loeschen oder verschieben (Route Citation, ab Stufe 18). Null = nicht anfassen:
 * nur genannte Teile werden ersetzt. [factId] null = allgemeiner Verweis am Datensatz; [index] null = neu anhaengen.
 */
@Serializable
data class CitationRequest(
    val factId: String? = null,
    val index: Int? = null,
    val delete: Boolean? = null,
    val moveTo: Int? = null,
    /** Kennung einer Quelle ("S1") oder freier Text ("laut Martha Meier"). */
    val source: String? = null,
    val page: String? = null,
    val quality: String? = null,
    val date: String? = null,
    val text: String? = null,
    val note: String? = null,
    val media: List<String>? = null,
)

// ── Schreib-Anfragen ─────────────────────────────────────────────────

/** null = Feld nicht anfassen; "" = Feld leeren. Deshalb werden null-Werte nicht mitgeschickt. */
@Serializable
data class FactRequest(
    val factId: String? = null,
    val tag: String? = null,
    val value: String? = null,
    val date: String? = null,
    val place: String? = null,
    val note: String? = null,
    /** Art (2 TYPE), ab API-Stufe 20; bei der Heirat civil, religious, partners oder "common law" - der Server schreibt webtrees' Form. */
    val type: String? = null,
    /** Adresse (2 ADDR), ab API-Stufe 33; "" entfernt sie, null laesst sie stehen. */
    val address: String? = null,
    /**
     * Namensteile (nur bei NAME, ab API-Stufe 46): ein gesendeter Teil wird gesetzt, "" entfernt seine Zeile, null (nicht
     * gesendet) laesst sie stehen. Sobald das Feld mitgeht - auch leer -, leitet der Server nichts mehr aus [value] ab;
     * ohne das Feld schreibt er GIVN, SURN und NSFX aus dem Wert wie bisher. Vor Stufe 46 nicht senden (wird ignoriert).
     */
    val nameParts: NameParts? = null,
    /** Ursache (2 CAUS) und Alter (2 AGE, "72y 3m"), ab API-Stufe 48; "" entfernt die Zeile, null laesst sie stehen. */
    val cause: String? = null,
    val age: String? = null,
)

/**
 * Paten, Trauzeugen und andere Beteiligte eines Ereignisses schreiben (Route Association, ab Stufe 20). null = nicht
 * anfassen. [linked] ersetzt die verknuepften Personen in dieser Reihenfolge, [free] die ohne Datensatz (je eine Zeile
 * _GODP/_WITN); [convertLevel1] holt "1 ASSO" der Person, die in [linked] stehen, in die Taufe.
 */
@Serializable
data class AssociationRequest(
    val factId: String,
    val linked: List<LinkedAssociateRequest>? = null,
    val free: List<FreeAssociateRequest>? = null,
    val convertLevel1: Boolean? = null,
)

/** [role]: godparent, witness oder other (dann [rela] als Text, z. B. "Hebamme"); [note] null = Notiz nicht anfassen. */
@Serializable
data class LinkedAssociateRequest(val xref: String, val role: String, val rela: String? = null, val note: String? = null)

/** [role]: godparent oder witness. */
@Serializable
data class FreeAssociateRequest(val text: String, val role: String)

/** Ab dieser Stufe schreibt api4webtrees Paten/Trauzeugen (Route Association) und die Art eines Ereignisses. */
const val API_ASSOCIATES_WRITE = 20

@Serializable
data class DeleteFactRequest(val factId: String)

@Serializable
data class UnlinkRequest(val family: String, val individual: String)

@Serializable
data class PairRequest(val code: String, val deviceName: String? = null)

/** Ab Stufe 47 mit [PairRequest.deviceName]: das Geraete-Token (siehe [API_DEVICE]), sonst null. */
@Serializable
data class PairResult(val ok: Boolean = false, val tree: String = "", val user: String = "", val deviceToken: String? = null)

/**
 * Ab dieser Stufe kennt api4webtrees das Geraete-Token (Routen Device, DeviceDelete): Die App bleibt angemeldet, auch wenn
 * der Server die webtrees-Sitzung wegraeumt (PHP session.gc_maxlifetime). Das Passwort speichert die App weiter nie.
 */
const val API_DEVICE = 47

/** Device: [deviceName] stellt ein Token aus (angemeldet), [deviceToken] loest es ein bzw. trennt das Geraet (DeviceDelete). */
@Serializable
data class DeviceRequest(val deviceName: String? = null, val deviceToken: String? = null)

/** [deviceToken] ist beim Einloesen das NAECHSTE Token, [csrf] gilt fuer die folgenden POSTs. */
@Serializable
data class DeviceResult(val ok: Boolean = false, val deviceToken: String? = null, val user: String? = null, val csrf: String? = null)

@Serializable
class EmptyRequest

@Serializable
data class AddIndividualRequest(
    val relation: String,
    val relativeTo: String? = null,
    val family: String? = null,
    val given: String = "",
    val surname: String = "",
    val sex: String = "U",
    val birthDate: String? = null,
    val birthPlace: String? = null,
    val dead: Boolean = false,
    val deathDate: String? = null,
    val deathPlace: String? = null,
    val marriageDate: String? = null,
    val marriagePlace: String? = null,
    /** Weitere Ereignisse (Taufe, Beruf, Begraebnis ...), die mit der neuen Person in einem Schritt gespeichert werden. */
    val facts: List<FactRequest>? = null,
    /** Spitzname (2 NICK), ab API-Stufe 49; aeltere Server ignorieren ihn - dann nicht senden. */
    val nickname: String? = null,
)

// ── Quellen (ab API-Stufe 18) ─────────────────────────────────────────

/** Eine Quelle in der Liste: Kopfdaten, erstes Archiv mit Signatur und wie oft sie zitiert wird. */
@Serializable
data class SourceSummary(
    val xref: String,
    val title: String = "",
    val author: String = "",
    val publication: String = "",
    val abbreviation: String = "",
    val repository: String = "",
    val callNumber: String = "",
    val canEdit: Boolean = false,
    val url: String = "",
    val uses: Int = 0,
)

@Serializable
data class SourceList(val total: Int = 0, val sources: List<SourceSummary> = emptyList())

@Serializable
data class RepositoryRef(val xref: String = "", val name: String = "", val callNumber: String = "")

/** Wer eine Quelle zitiert: die Person bzw. Familie und die Ereignisse mit dem Verweis. */
@Serializable
data class SourceUseFamily(val xref: String, val name: String = "", val husband: String? = null, val wife: String? = null, val facts: List<String> = emptyList())

@Serializable
data class SourceUsePerson(
    val xref: String,
    val name: String = "",
    val sex: String = "U",
    val isDead: Boolean = false,
    @SerialName("private") val isPrivate: Boolean = false,
    @SerialName("lifespan") val lifespanServer: String = "",
    val lifespanGedcom: LifespanGedcom? = null,
    val thumb: String? = null,
    val url: String = "",
    val facts: List<String> = emptyList(),
) {
    val lifespan: String get() = Lebensjahre.markiert(lifespanServer, lifespanGedcom)

    fun person() = Person(xref = xref, name = name, sex = sex, isDead = isDead, isPrivate = isPrivate, lifespanServer = lifespanServer, lifespanGedcom = lifespanGedcom, thumb = thumb, url = url)
}

@Serializable
data class SourceDetail(
    val xref: String,
    val title: String = "",
    val author: String = "",
    val publication: String = "",
    val abbreviation: String = "",
    val repository: String = "",
    val callNumber: String = "",
    val canEdit: Boolean = false,
    val url: String = "",
    val text: String = "",
    val notes: List<String> = emptyList(),
    val media: List<MediaJson> = emptyList(),
    val repositories: List<RepositoryRef> = emptyList(),
    val individuals: List<SourceUsePerson> = emptyList(),
    val families: List<SourceUseFamily> = emptyList(),
    val moreIndividuals: Int = 0,
    val moreFamilies: Int = 0,
)

/** Ab dieser Stufe kennt api4webtrees Quellen (Routen Sources/Source, vollstaendige Verweise). */
const val API_SOURCES = 18

/** Quelle anlegen (title Pflicht) oder aendern - null = nicht anfassen; repository "" = Archiv entfernen. */
@Serializable
data class SourceRequest(
    val title: String? = null,
    val author: String? = null,
    val publication: String? = null,
    val abbreviation: String? = null,
    val text: String? = null,
    val note: String? = null,
    val repository: String? = null,
    val callNumber: String? = null,
    /** Die verknuepften Medienobjekte (Kennungen); ersetzt die Liste. */
    val media: List<String>? = null,
)

@Serializable
data class RepositoryRequest(
    val name: String? = null,
    /** Adresse, Telefon, E-Mail, Webadresse (ab API_REPOSITORY_FIELDS): gesendet = setzen, "" = entfernen, null = nicht anfassen. */
    val address: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val www: String? = null,
)

/** Ein Archiv mit allen Angaben und den Quellen, die darauf verweisen (GET Repository, ab API_REPOSITORY). */
@Serializable
data class RepositoryDetail(
    val xref: String = "",
    val name: String = "",
    val address: String = "",
    val phone: String = "",
    val email: String = "",
    val www: String = "",
    val notes: List<String> = emptyList(),
    val sources: List<SourceSummary> = emptyList(),
    val moreSources: Int = 0,
    val canEdit: Boolean = false,
    val url: String = "",
)

/** GET Repository: ein Archiv mit Adresse, Telefon, E-Mail, Webadresse, Notizen und Quellen. */
const val API_REPOSITORY = 55

/** POST Repository nimmt auch Adresse, Telefon, E-Mail und Webadresse. */
const val API_REPOSITORY_FIELDS = 63

/**
 * Ab dieser Stufe wechselt POST Fact mit factId und [FactRequest.tag] die Ereignisart, alles darunter bleibt (Issue 53).
 * Nur innerhalb der Gruppen in [ART_GRUPPEN]; sonst antwortet der Server invalid-tag.
 */
const val API_FACT_TAG = 65

/** Ereignisarten, die sich ineinander umwandeln lassen (wie api4webtrees Stufe 65). */
val ART_GRUPPEN: List<List<String>> = listOf(listOf("BIRT", "CHR", "BAPM"), listOf("DEAT", "BURI", "CREM"), listOf("MARR", "ENGA", "MARB"))

/** Die Arten, in die sich [tag] umwandeln laesst (ohne [tag] selbst); leer, wenn keine. */
fun artWechsel(tag: String): List<String> = ART_GRUPPEN.firstOrNull { tag in it }?.minus(tag).orEmpty()

@Serializable
data class RepositorySummary(val xref: String, val name: String = "", val address: String = "", val canEdit: Boolean = false, val uses: Int = 0)

@Serializable
data class RepositoryList(val total: Int = 0, val repositories: List<RepositorySummary> = emptyList())
