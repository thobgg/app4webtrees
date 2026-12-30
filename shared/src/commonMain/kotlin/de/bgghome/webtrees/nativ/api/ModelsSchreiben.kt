package de.bgghome.webtrees.nativ.api

import kotlinx.serialization.Serializable

/*
 * Was die App zum Server schickt: Anfragen zum Anlegen, Aendern, Verbinden und Loeschen, dazu die Antwort darauf.
 */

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

/** Antwort von POST MediaRotate: [file] ist der neue Pfad im Medienordner, [turnedCrops] die mitgedrehten Ausschnitte. */
@Serializable
data class MediaRotateResult(
    val ok: Boolean = false,
    val xref: String = "",
    val pending: Boolean = false,
    val file: String = "",
    val turnedCrops: Int = 0,
)

@Serializable
internal data class MediaRotateRequest(val quarterTurns: Int)

/** Aus GET MediaObject nur die Dateien - nach dem Drehen die neuen Adressen des Bildes. */
@Serializable
data class MediaObjectFiles(val files: List<MediaJson> = emptyList())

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
    /** Route Media mit vorhandenem Medium (ab Stufe 66): true, wenn es dort schon hing - nichts geändert. */
    val alreadyLinked: Boolean? = null,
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
