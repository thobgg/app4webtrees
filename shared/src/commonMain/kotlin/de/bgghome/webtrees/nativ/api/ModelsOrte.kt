package de.bgghome.webtrees.nativ.api

import de.bgghome.webtrees.nativ.data.Lebensjahre
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Datenmodelle der Orte: Ortsliste, Ortsdatensatz (_LOC), Umbenennen, Verwendung.
 */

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
