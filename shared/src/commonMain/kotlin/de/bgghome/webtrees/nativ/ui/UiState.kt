package de.bgghome.webtrees.nativ.ui

import de.bgghome.webtrees.nativ.api.BasicAuth
import de.bgghome.webtrees.nativ.api.Anniversary
import de.bgghome.webtrees.nativ.api.ArchiveEntry
import de.bgghome.webtrees.nativ.api.ArchiveOverview
import de.bgghome.webtrees.nativ.api.CollectionPage
import de.bgghome.webtrees.nativ.api.Descendants
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.api.Info
import de.bgghome.webtrees.nativ.api.MediaJson
import de.bgghome.webtrees.nativ.api.MessageJson
import de.bgghome.webtrees.nativ.api.MessageRecipient
import de.bgghome.webtrees.nativ.api.Pedigree
import de.bgghome.webtrees.nativ.api.PendingRecord
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.TagInfo
import de.bgghome.webtrees.nativ.api.TreeInfo
import de.bgghome.webtrees.nativ.ui.tree.Sibling

// Der gesamte Zustand der Oberflaeche, den AppViewModel fuehrt und die Compose-Bildschirme nur lesen.

/** Die Bildschirme vor dem eigentlichen Hauptbildschirm: Adresse eingeben, anmelden, Baum waehlen. */
enum class Screen { Loading, Setup, Login, Trees, Main }

/** Die vier Bereiche der unteren Leiste (Tablet: seitliche Leiste). */
enum class Section { Home, Tree, Search, Photos }

/** Die zwei Reiter im Bereich Fotos: die Medienobjekte des Baums und das Archiv des Sammlungen-Moduls. */
enum class PhotosTab { Tree, Archive }

/** Ob der Server das Archiv anbietet (Modul "Sammlungen"): Missing = kein Modul, Forbidden = Gast oder kein Mitglied. */
enum class ArchiveStatus { Unknown, Loading, Missing, Forbidden, Ready }

/** Wie ein Bild am Stammbaum haengt: an Personen, als Medienobjekt ohne Person, oder nur als Datei im Archiv. */
enum class LinkState { Persons, ObjectOnly, FileOnly }

/** Ein Bild im Betrachter: Adresse in voller Groesse, Kachel zum Vorabladen, Unterschrift und die webtrees-Seite dazu. */
data class ViewerItem(
    val image: String, val thumb: String?, val caption: String, val subtitle: String, val webUrl: String?, val link: LinkState,
    /** Bei Bildern aus dem Archiv der Eintrag dazu - fuer das Bearbeiten der Beschriftung */
    val entry: ArchiveEntry? = null,
    /** Pfad der Datei im Medienordner - bei Baum- und Profilfotos ab api4webtrees 1.4; null: nicht beschriftbar */
    val path: String? = null,
    /** Laengerer Text unter dem Bild - bei Postkarten Motiv (Vorderseite) bzw. Transkription (Rueckseite) */
    val text: String = "",
    /** Kennung des Medienobjekts bei Bildern aus Baum und Profil - fuer das Speichern der Drehung; null bei Archivbildern */
    val xref: String? = null,
)

/** Woher die Bilder im Betrachter kommen - entscheidet, wo beim Erreichen des Endes nachgeladen wird. */
enum class ViewerSource { Tree, Profile, Collection }

data class ViewerState(val items: List<ViewerItem>, val index: Int, val source: ViewerSource)

/** Ein PDF im eigenen Betrachter: Adresse der Datei, Titel und die webtrees-Seite dazu (falls Medienobjekt). */
data class PdfTarget(val url: String, val title: String, val webUrl: String?)

/** Ein Kopplungs-Link (webtreesand://connect), der auf die Bestaetigung des Nutzers wartet. */
data class ConnectRequest(val url: String, val tree: String, val code: String, val user: String)

data class UiState(
    val screen: Screen = Screen.Loading,
    val busy: Boolean = false,
    /** Fehler auf den Startbildschirmen (unter dem Formular); im Hauptbildschirm laufen Fehler ueber message. */
    val error: String? = null,
    /** Einmalige Meldung fuer die Snackbar; die Oberflaeche setzt sie nach dem Anzeigen zurueck. */
    val message: String? = null,
    /** Technische Einzelheiten zu [message] (Adresse, HTTP, Fehlerseite): dann erscheint sie als Dialog mit Kopieren und Details. */
    val messageDetails: String? = null,
    val baseUrl: String = "",
    val userName: String = "",
    /** Zugangsdaten des Verzeichnisschutzes (Vorbelegung des Adressbildschirms), siehe WtClient.basicAuth. */
    val basicAuth: BasicAuth? = null,
    /** Der letzte Fehler war eine Anmeldung vor webtrees - der Adressbildschirm klappt dann die Felder dafuer auf. */
    val loginWall: Boolean = false,
    /** Kopplungs-Link, der noch bestaetigt werden muss - jede Webseite koennte einen solchen Link ausloesen. */
    val pendingConnect: ConnectRequest? = null,
    /** Geteilter Link auf einen Datensatz des eigenen Servers, den der Hauptbildschirm noch oeffnen muss (GeteilteLinks.kt). */
    val sharedLink: GeteilterLink? = null,
    val info: Info? = null,
    val tree: TreeInfo? = null,
    val section: Section = Section.Tree,
    /** Bezugsperson fuer "Urgrossmutter von ...": eigene Person des Benutzers, sonst Startperson des Baums. */
    val home: String? = null,

    // ── Suche ────────────────────────────────────────────────────────
    val query: String = "",
    val people: List<Person> = emptyList(),
    val nextPage: Int? = null,
    val loadingPeople: Boolean = false,

    // ── Baum: die Mittelperson (root) ist unabhaengig von der Person im Profil-Panel (selected) ──
    val root: String? = null,
    /** Fruehere Mittelpersonen - die Zurueck-Taste geht sie rueckwaerts durch. */
    val rootHistory: List<String> = emptyList(),
    val ancestorGenerations: Int = 4,
    /** Wie viele Generationen Nachkommen der Baum unter der Mittelperson zeigt (0 = nur das Paar, Vorgabe Kinder und Enkel). */
    val descendantRows: Int = 2,
    val pedigree: Pedigree? = null,
    val descendants: Descendants? = null,
    /** Geschwister (mit Partnern) je XREF fuer die unteren Ahnenreihen; null = noch nicht geladen */
    val siblings: Map<String, List<Sibling>>? = null,
    val showSiblings: Boolean = true,
    /** Cousins der Mittelperson unter den Geschwistern ihrer Eltern (nur zusammen mit showSiblings) */
    val showCousins: Boolean = true,
    /** Partner der Cousins neben ihnen (nur zusammen mit showCousins) */
    val showCousinSpouses: Boolean = false,
    val treeFullscreen: Boolean = false,

    // ── Profil-Panel ─────────────────────────────────────────────────
    val selected: String? = null,
    val detail: IndividualDetail? = null,
    val loadingDetail: Boolean = false,
    /** Handy: das Profil als eigene Seite (am Tablet steht es immer neben dem Baum). */
    val profileOpen: Boolean = false,
    /** Gewaehlter Reiter im Profil; liegt hier, damit er beim Personenwechsel erhalten bleibt. */
    val detailTab: Int = 0,
    /** "+" an einer Karte getippt: sobald die Details dieser Person da sind, oeffnet sich der Hinzufuegen-Dialog. */
    val addRelativeFor: String? = null,
    /** Ereignisarten, die sich einer Person hinzufuegen lassen (vom Server, in der Sprache der App) */
    val tags: List<TagInfo> = emptyList(),
    /** Ereignisarten fuer Familien (Heirat, Scheidung ...) */
    val familyTags: List<TagInfo> = emptyList(),
    /** Ab API-Stufe 48 (sonst leer): Arten eines Namens und Verhältnisse eines Kindes zu den Eltern, von webtrees beschriftet */
    val nameTypes: List<de.bgghome.webtrees.nativ.api.Wahlwert> = emptyList(),
    val pedigrees: List<de.bgghome.webtrees.nativ.api.Wahlwert> = emptyList(),

    // ── Start ────────────────────────────────────────────────────────
    val recent: List<Person> = emptyList(),
    val anniversaries: List<Anniversary> = emptyList(),
    /** Fuer Moderatoren: Datensaetze, deren Aenderungen auf Freigabe warten */
    val pending: List<PendingRecord> = emptyList(),
    val reminders: Boolean = false,
    /** Jahrestage nur von Lebenden zeigen (Einstellung, Issue 17). */
    val anniversaryLivingOnly: Boolean = false,
    /** Merkliste des Benutzers in diesem Baum (ab API-Stufe 11) */
    val bookmarks: List<Person> = emptyList(),
    /** Favoriten des Stammbaums, die Verwalter fuer alle setzen (ab API-Stufe 30) */
    val treeBookmarks: List<Person> = emptyList(),

    // ── Nachrichten (webtrees' eigenes Nachrichtensystem, ab API-Stufe 42) ──
    val messages: List<MessageJson> = emptyList(),
    val messagesNextPage: Int? = null,
    /** An wen der Benutzer schreiben kann (Liste des webtrees-Blocks) */
    val recipients: List<MessageRecipient> = emptyList(),
    /** Hoechste Nachrichtennummer, die der Benutzer schon gesehen hat - lokal gemerkt, webtrees kennt kein Gelesen-Kennzeichen */
    val messagesSeen: Int = 0,

    // ── Fotos ────────────────────────────────────────────────────────
    val media: List<MediaJson> = emptyList(),
    val mediaNextPage: Int? = null,
    val loadingMedia: Boolean = false,
    val mediaLoaded: Boolean = false,
    val photosTab: PhotosTab = PhotosTab.Tree,
    /** Dichtes Raster ohne Unterschriften (Einstellung, bleibt erhalten) */
    val denseGrid: Boolean = false,

    // ── Archiv (Modul "Sammlungen") ──────────────────────────────────
    val archiveStatus: ArchiveStatus = ArchiveStatus.Unknown,
    val archive: ArchiveOverview? = null,
    /** Die geoeffnete Sammlung (Kopfdaten der zuletzt geladenen Seite); null = Uebersicht */
    val collection: CollectionPage? = null,
    /** Alle bisher geladenen Eintraege der geoeffneten Sammlung */
    val collectionEntries: List<ArchiveEntry> = emptyList(),
    val collectionNextPage: Int? = null,
    val loadingCollection: Boolean = false,

    /** Der Vollbild-Betrachter, wenn offen - liegt ueber allem anderen */
    val viewer: ViewerState? = null,
    /** Der PDF-Betrachter, wenn offen */
    val pdf: PdfTarget? = null,
    /** Der Eintrag, dessen Beschriftung gerade im Betrachter bearbeitet wird */
    val exifEditing: ArchiveEntry? = null,
)
