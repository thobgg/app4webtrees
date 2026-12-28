package de.bgghome.webtrees.nativ.api

import de.bgghome.webtrees.nativ.data.Lebensjahre
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Datenmodelle der Quellen und Archive.
 */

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
    /** Ab [API_SOURCE_DATA]: was die Quelle enthaelt (1 DATA am Quellen-Datensatz); davor leer. */
    val data: SourceData = SourceData(),
)

/** Ab dieser Stufe kennt api4webtrees Quellen (Routen Sources/Source, vollstaendige Verweise). */
const val API_SOURCES = 18

/** Ab dieser Stufe liest und schreibt Source den Abschnitt DATA der Quelle (Ereignisarten, Zeitraum, Ort, Behoerde). */
const val API_SOURCE_DATA = 68

/** Eine Ereignisart im Abschnitt DATA der Quelle: Kennung (BAPM) und Beschriftung in der Sprache der Anfrage. */
@Serializable
data class SourceDataType(val tag: String = "", val label: String = "")

/** Eine Zeile 2 EVEN der Quelle: welche Ereignisse sie verzeichnet, fuer welchen Zeitraum und welchen Ort. */
@Serializable
data class SourceDataEvent(val types: List<SourceDataType> = emptyList(), val date: DateJson? = null, val place: String = "") {
    /** "Taufe, Heirat · von 1700 bis 1750 · Winterbach" - leere Teile fehlen. */
    fun zeile(): String = listOf(types.joinToString(", ") { it.label.ifBlank { it.tag } }, date?.text.orEmpty(), place)
        .filter { it.isNotBlank() }.joinToString(" · ")
}

/** Der Abschnitt DATA der Quelle; [notes] (SOUR:DATA:NOTE) sind nur lesbar. */
@Serializable
data class SourceData(val events: List<SourceDataEvent> = emptyList(), val agency: String = "", val notes: List<String> = emptyList()) {
    val leer: Boolean get() = events.isEmpty() && agency.isBlank() && notes.isEmpty()
}

/** Ein Eintrag des Abschnitts DATA zum Speichern: Kennungen, Zeitraum als GEDCOM ("FROM 1700 TO 1750"), Ort. */
@Serializable
data class SourceDataEventRequest(val types: List<String> = emptyList(), val date: String = "", val place: String = "")

/** null = diesen Teil nicht anfassen; leere Liste bzw. "" = entfernen. */
@Serializable
data class SourceDataRequest(val events: List<SourceDataEventRequest>? = null, val agency: String? = null)

/**
 * Die Ereignisarten, die webtrees im Abschnitt DATA einer Quelle zur Wahl stellt (Personen-, dann Familienereignisse).
 * Andere Kennungen im Bestand bleiben stehen, werden aber nicht neu angeboten - webtrees verloere sie beim Bearbeiten.
 */
val QUELLE_EREIGNISARTEN: List<String> = listOf(
    "ADOP", "BAPM", "BARM", "BASM", "BIRT", "BLES", "BURI", "CAST", "CHR", "CENS", "CHRA", "CONF", "CREM", "DEAT", "DSCR", "EDUC", "EMIG",
    "FCOM", "GRAD", "IDNO", "IMMI", "NATI", "NATU", "NCHI", "NMR", "OCCU", "ORDN", "PROB", "PROP", "RELI", "RESI", "RETI", "SSN", "TITL", "WILL",
    "ANUL", "DIV", "DIVF", "ENGA", "MARB", "MARC", "MARL", "MARS", "MARR",
)

/**
 * Was vom Abschnitt DATA an den Server geht: nur der geaenderte Teil. [alt] null = neue Quelle (dann nur Gefuelltes).
 * Eintraege ganz ohne Angaben fallen weg. null = nichts zu senden.
 */
fun quelleDatenAnfrage(alt: SourceData?, eintraege: List<SourceDataEventRequest>, behoerde: String): SourceDataRequest? {
    val neu = eintraege.map { e -> SourceDataEventRequest(e.types.map { it.trim().uppercase() }.filter { it.isNotEmpty() }, e.date.trim(), e.place.trim()) }
        .filter { it.types.isNotEmpty() || it.date.isNotEmpty() || it.place.isNotEmpty() }
    val vorher = alt?.events.orEmpty().map { e -> SourceDataEventRequest(e.types.map { it.tag }, e.date?.gedcom.orEmpty(), e.place) }
    val events = neu.takeIf { it != vorher }
    val agency = behoerde.trim().takeIf { it != alt?.agency.orEmpty() }
    return if (events == null && agency == null) null else SourceDataRequest(events, agency)
}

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
    /** Ab [API_SOURCE_DATA]: der Abschnitt DATA (siehe [quelleDatenAnfrage]); null = nicht anfassen. */
    val data: SourceDataRequest? = null,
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

@Serializable
data class RepositorySummary(val xref: String, val name: String = "", val address: String = "", val canEdit: Boolean = false, val uses: Int = 0)

@Serializable
data class RepositoryList(val total: Int = 0, val repositories: List<RepositorySummary> = emptyList())
