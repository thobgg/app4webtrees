package de.bgghome.webtrees.nativ.api

import de.bgghome.webtrees.nativ.data.Ablage
import de.bgghome.webtrees.nativ.data.Geheimfach
import de.bgghome.webtrees.nativ.Texte
import de.bgghome.webtrees.nativ.res.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Credentials
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Das Modul hat die Anfrage fachlich abgelehnt ({"ok":false,"error":..}). */
class ApiException(val code: String, val status: Int?, val element: JsonObject? = null) : Exception("API: $code")

/**
 * Die Antwort war kein JSON. Bei webtrees heisst das: nicht (mehr) angemeldet, Baum nicht
 * sichtbar, CSRF-Token abgelaufen - oder das Modul ist nicht installiert (404).
 */
class NotJsonException(
    val httpStatus: Int,
    /** Kam die Antwort erst nach einer Umleitung? So lehnt webtrees ab, BEVOR es etwas ausfuehrt (CSRF, Anmeldung). */
    val umgeleitet: Boolean = false,
    /** Was die Fehlerseite des Servers sagt ([Fehlerseite.kern]) - fuer die Meldung an den Nutzer; null ohne Text. */
    val serverText: String? = null,
    /** Die aufgerufene Adresse und die ganze Fehlerseite als Klartext - fuer die Details der Meldung. */
    val url: String = "",
    val serverSeite: String? = null,
) : Exception("Keine JSON-Antwort (HTTP $httpStatus)")

/**
 * Vor webtrees sitzt eine fremde Anmeldung (SSO wie Authelia, Authentik, oauth2-proxy, Cloudflare Access):
 * 401/407, eine Umleitung auf einen anderen Host oder JSON, das nicht von api4webtrees stammt. Frueher las
 * die App solches JSON als Info mit api=0 und meldete "Modul zu alt".
 */
class LoginWallException(
    val httpStatus: Int,
    val host: String = "",
    /** Die App hat Zugangsdaten fuer den Verzeichnisschutz mitgeschickt, und der Webserver hat sie abgelehnt (401). */
    val zugangsdatenAbgelehnt: Boolean = false,
) : Exception("Anmeldung vor webtrees (HTTP $httpStatus $host)")

/**
 * Zugangsdaten eines Verzeichnisschutzes des Webservers (HTTP Basic Auth, .htaccess/.htpasswd), der VOR webtrees sitzt.
 * Gehoeren zum Server, nicht zum webtrees-Konto: Sie gehen als Authorization-Header mit jeder Anfrage an genau diesen
 * Host - API, Bilder, Hintergrunddienst - und an keinen anderen (seit 06.10.2026, zweite Anfrage von Nutzern).
 */
data class BasicAuth(val user: String, val password: String)

/**
 * Ein Schreibzugriff wurde gesendet, aber die Verbindung brach ab, bevor eine Antwort kam. Ob der Server
 * die Aenderung verarbeitet hat, ist unbekannt - der Nutzer muss nachsehen, bevor er sie wiederholt.
 */
class WriteInterruptedException(cause: IOException) : IOException(cause.message, cause)

/**
 * Ein Schreibzugriff kam an, aber statt JSON kam eine Fehlerseite ohne Umleitung zurueck (z. B. PHP-Fehler nach dem
 * Speichern). Ob die Aenderung gespeichert ist, ist unbekannt - darum KEINE Wiederholung (Gutachten 27.09.2026:
 * sonst entstuende die Aenderung doppelt). Der Nutzer muss nachsehen.
 */
class WriteUnclearException(val httpStatus: Int, val serverText: String? = null, val url: String = "", val serverSeite: String? = null) :
    Exception("Schreibzugriff ohne JSON-Antwort (HTTP $httpStatus)")

/** http:// zu einem Server ausserhalb des Heimnetzes (auch per Weiterleitung) - abgebrochen, bevor etwas gesendet wurde. */
class KlartextException(val host: String) : IOException("cleartext outside home network: $host")

/**
 * Stammbaum auf diesem PC: die Verbindung zum eigenen Server brach auch nach allen Wiederholungen ab. Meist filtert ein
 * anderes Programm den Netzverkehr von wtWin (Werbe- oder Webschutz, Issue 9) - die Meldung sagt das statt "Connection reset".
 */
class LokalVerbindungException(cause: IOException) : IOException(cause.message, cause)

/**
 * Client fuer das webtrees-Modul "api4webtrees".
 *
 * Drei Dinge, die am echten Server gemessen wurden (17.09.2026):
 *  1. Liegt webtrees in einem Unterordner, gehoert dieser in den route-Parameter:
 *     https://host/webtrees/index.php?route=/webtrees/module/...
 *  2. Ehrlicher User-Agent. Wer sich als Chrome/Safari ausgibt und noch kein Cookie hat,
 *     bekommt vom BadBotBlocker einen "Cookie check" (406). Accept-Language immer mitsenden.
 *  3. Fachliche Fehler kommen als HTTP 200 mit {"ok":false,...}, weil Webserver wie der der
 *     Synology bei 4xx/5xx den Antwortinhalt durch ihre eigene Fehlerseite ersetzen.
 *
 * Dazu seit 21.09.2026: webtrees benennt ein Modul nach seinem Ordner. Seit Modul 1.3.0 heisst es
 * _api4webtrees_, bis 1.2 hiess es _webtreesand-api_. Welcher Name gilt, stellt info() fest (404 unter dem
 * neuen -> der alte); die Antwort merkt sich die App, damit auch der Hintergrunddienst sie kennt.
 */
/**
 * @param prefs     eigene Ablage des Clients (gewaehlter Modulname), Datei "wtclient" wie vor der Aufteilung
 * @param cookies   Ablage der Sitzungs-Cookies, Datei "cookies"
 * @param userAgent ehrliche Kennung gegenueber dem Server, z. B. "wtAnd/1.16 (Android 15)"
 * @param geheimfach verschluesselt das Geraete-Token (Android: Keystore), siehe [Geheimfach]
 * @param geraeteName so erscheint dieses Geraet in der Geraeteliste auf der Seite "App" (der Server kuerzt auf 32 Zeichen)
 */
class WtClient(
    private val prefs: Ablage, cookies: Ablage, val userAgent: String,
    private val geheimfach: Geheimfach = Geheimfach.Offen,
    private val geraeteName: String = userAgent.substringBefore('/'),
    private val verbindenGrenzeS: Long = VERBINDEN_GRENZE_S,
) {

    val cookieJar = PersistentCookieJar(cookies)

    /** Nur Debug-Builds: http:// zu jedem Server (lokale Testinstanz im Emulator, 10.0.2.2 ist ohnehin privat). */
    var klartextUeberall: Boolean = false

    /** Fuer Lesezugriffe und Bilder. Darf bei Verbindungsproblemen still wiederholen (OkHttp-Standard) - Schreibzugriffe nicht, siehe writeHttp. */
    val http: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        // Stammbaum auf diesem PC: der eingebaute PHP-Server bearbeitet eine Anfrage nach der anderen. Darum hoechstens
        // zwei gleichzeitig an ihn. Unter Windows gingen Antworten verloren, die der Server laut php.log verschickt hatte
        // ("Connection reset", Issue 9): Leseanfragen und die Anmeldung erst sofort wiederholen, dann nach einem Neustart
        // des Servers noch einmal. Jeder Fehlschlag steht in wtwin.log. Andere Server sind nicht betroffen.
        .addInterceptor { chain ->
            val anfrage = chain.request()
            val dienst = lokal?.takeIf { it.betrifft(anfrage.url.host, anfrage.url.port) } ?: return@addInterceptor chain.proceed(anfrage)
            val ziel = anfrage.method + " " + (anfrage.url.queryParameter("route") ?: anfrage.url.encodedPath)
            val wiederholbar = anfrage.method == "GET" || anfrage.method == "HEAD" || anfrage.url.queryParameter("route") in setOf("/login", "/logout")
            lokalSperre.acquire()
            try {
                try {
                    chain.proceed(anfrage)
                } catch (e1: IOException) {
                    dienst.protokoll("$ziel: $e1")
                    if (!wiederholbar) throw e1
                    try {
                        chain.proceed(anfrage).also { dienst.protokoll("$ziel: zweiter Versuch ok") }
                    } catch (e2: IOException) {
                        dienst.protokoll("$ziel: zweiter Versuch: $e2")
                        val port = dienst.neustarten() ?: throw LokalVerbindungException(e2)
                        // Lief der Server danach unter einem anderen Port (der alte war unter Windows noch belegt), dorthin
                        val nochmal = if (port == anfrage.url.port) anfrage else anfrage.newBuilder().url(anfrage.url.newBuilder().port(port).build()).build()
                        try {
                            chain.proceed(nochmal).also { dienst.protokoll("$ziel: nach Neustart ok") }
                        } catch (e3: IOException) {
                            dienst.protokoll("$ziel: nach Neustart: $e3")
                            throw LokalVerbindungException(e3)
                        }
                    }
                }
            } finally {
                lokalSperre.release()
            }
        }
        .addInterceptor { chain ->
            val builder = chain.request().newBuilder()
                .header("User-Agent", userAgent)
                .header("Accept-Language", Locale.getDefault().toLanguageTag() + ",en;q=0.5")
            // Verzeichnisschutz: vorab mitschicken (kein doppelter Umlauf je Anfrage), aber nur an den eigenen Server.
            // Leitet der Server auf einen anderen Host um, nimmt OkHttp den Header ohnehin weg.
            basicAuth?.let { auth ->
                if (chain.request().url.host.equals(serverHost, ignoreCase = true)) {
                    builder.header("Authorization", Credentials.basic(auth.user, auth.password, Charsets.UTF_8))
                }
            }
            chain.proceed(builder.build())
        }
        // Unverschluesselt nur im Heimnetz - vor JEDER Anfrage, auch nach einer Weiterleitung (Sitzungs-Cookie!) und fuer
        // Bilder. Geprueft wird der Name und die Adresse, zu der die Verbindung tatsaechlich besteht; gesendet ist noch nichts.
        .addNetworkInterceptor { chain ->
            val url = chain.request().url
            if (!url.isHttps && !klartextUeberall) {
                val ip = chain.connection()?.route()?.socketAddress?.address
                if (!Heimnetz.host(url.host) && (ip == null || !Heimnetz.privat(ip))) throw KlartextException(url.host)
            }
            chain.proceed(chain.request())
        }
        // webtrees beantwortet fehlende Bilddateien mit einem SVG-Platzhalter ("404") - aber mit Status 200 und
        // einem Jahr Cache-Erlaubnis. Ohne diesen Eingriff merkt sich der Bild-Cache den Platzhalter, auch wenn
        // die Datei laengst hochgeladen ist.
        .addNetworkInterceptor { chain ->
            val response = chain.proceed(chain.request())
            if (response.header("Content-Type").orEmpty().startsWith("image/svg")) {
                response.newBuilder().header("Cache-Control", "no-store").build()
            } else {
                response
            }
        }
        // Zertifikatspeicher des Systems dazu (lokale Server mit eigener Zertifikatsstelle), nur am Desktop
        .apply { systemVertrauen(this) }
        .build()

    /**
     * Fuer das Verbinden und Anmelden: der ganze Aufruf samt Namensaufloesung, allen Adressen des Servers und
     * Weiterleitungen endet nach [VERBINDEN_GRENZE_S] Sekunden. Die Grenzen von [http] gelten je Adresse und je Schritt -
     * antwortet das Netz nicht, summieren sie sich sonst auf Minuten, in denen nur "Verbinden ..." dasteht.
     */
    private val verbindenHttp: OkHttpClient = http.newBuilder().callTimeout(verbindenGrenzeS, TimeUnit.SECONDS).build()

    /** Der Client fuer einen Aufruf: begrenzt nur auf Wunsch und nie beim Stammbaum auf diesem PC (dessen Server startet notfalls neu). */
    private fun httpFuer(begrenzt: Boolean): OkHttpClient = if (begrenzt && !istLokal()) verbindenHttp else http

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    /** Basis-URL ohne abschliessenden Schraegstrich, z. B. https://example.org/webtrees */
    var baseUrl: String = ""
        set(value) {
            field = normalizeBaseUrl(value)
        }

    private var csrf: String = ""

    /** Host der Basis-URL, fuer den Verzeichnisschutz (leer, solange keine Adresse gesetzt ist). */
    private val serverHost: String get() = baseUrl.toHttpUrlOrNull()?.host.orEmpty()

    /**
     * Zugangsdaten des Verzeichnisschutzes, siehe [BasicAuth]; null = keiner. Liegen in der Ablage des Clients, damit
     * auch der Hintergrunddienst (Jahrestage) sie kennt. Bleiben beim Abmelden von webtrees erhalten, sie gehoeren zum Server.
     */
    var basicAuth: BasicAuth?
        get() {
            val user = prefs.getString("basicUser", null) ?: return null
            return BasicAuth(user, prefs.getString("basicPass", "").orEmpty())
        }
        set(value) {
            if (value == null || value.user.isEmpty()) {
                prefs.putString("basicUser", null)
                prefs.putString("basicPass", null)
            } else {
                prefs.putStrings(mapOf("basicUser" to value.user, "basicPass" to value.password))
            }
        }

    /** Name des Moduls in der Route - siehe Klassenkommentar. */
    var module: String
        get() = prefs.getString("module", MODULE) ?: MODULE
        private set(value) = prefs.putString("module", value)

    // ── Lesen ────────────────────────────────────────────────────────

    /** Erster Aufruf jeder Sitzung: liefert CSRF-Token und Serverstand - und findet den Modulnamen, falls der bisherige 404 gibt. */
    suspend fun info(begrenzt: Boolean = false): Info {
        val info = try {
            get("Info", null, emptyMap(), Info.serializer(), httpFuer(begrenzt))
        } catch (e: NotJsonException) {
            if (e.httpStatus != 404) throw e
            val other = if (module == MODULE) LEGACY_MODULE else MODULE
            val previous = module
            module = other
            try {
                get("Info", null, emptyMap(), Info.serializer(), httpFuer(begrenzt))
            } catch (retry: NotJsonException) {
                module = previous
                throw if (retry.httpStatus == 404) e else retry
            }
        }
        // Jede Info-Antwort von api4webtrees traegt api >= 1 und den Modulstand. Fehlt beides, kam das JSON von
        // etwas anderem vor webtrees - meist einer SSO-Anmeldung.
        if (info.api == 0 && info.module.isEmpty()) throw LoginWallException(200)
        csrf = info.csrf
        schreiben = info.features?.let { "write" in it } ?: true

        return info.nachFaehigkeiten()
    }

    /** false, wenn der Server Faehigkeiten nennt und "write" nicht dabei ist; dann gilt kein canEdit. */
    private var schreiben = true

    suspend fun individuals(tree: String, query: String, page: Int): PersonPage =
        get("Individuals", tree, mapOf("q" to query, "page" to page.toString()), PersonPage.serializer())

    /** relativeTo: Bezugsperson fuer die Verwandtschaftsangabe ("Urgrossmutter"); leer = eigene Person des Benutzers. */
    suspend fun individual(tree: String, xref: String, relativeTo: String = ""): IndividualDetail =
        get("Individual", tree, mapOf("xref" to xref, "relativeTo" to relativeTo), IndividualDetail.serializer())
            .let { if (schreiben) it else it.copy(canEdit = false) }

    suspend fun mediaList(tree: String, page: Int): MediaPage =
        get("MediaList", tree, mapOf("page" to page.toString()), MediaPage.serializer())

    /** Eine Seite des ganzen Baums (ab API-Stufe 17). Die Personen tragen die Kurzfassung und famc/fams/facts/media in einem Objekt. */
    suspend fun export(tree: String, page: Int): ExportPage =
        exportSeite(get("Export", tree, mapOf("page" to page.toString()), ExportPageJson.serializer()))

    /** Eine Exportseite aus ihrem JSON-Text (Stammbaum auf diesem PC: vom Skript statt vom Server, Issue 78). */
    fun exportSeite(text: String): ExportPage = exportSeite(json.decodeFromString(ExportPageJson.serializer(), text))

    private fun exportSeite(raw: ExportPageJson): ExportPage {
        return ExportPage(
            raw.lastChange, raw.page, raw.nextPage, raw.total,
            raw.individuals.map { e ->
                val links = json.decodeFromJsonElement(ExportLinks.serializer(), e)
                ExportIndividual(json.decodeFromJsonElement(Person.serializer(), e), links.famc, links.fams, links.facts, links.media)
            },
            raw.families,
        )
    }

    // ── Archiv: Modul "Sammlungen" (eigene Routen, nicht Teil von api4webtrees) ──

    /** Uebersicht des Archivs. Kein JSON (404-Seite von webtrees): das Modul fehlt. JSON-Fehler 403: kein Zugriff. */
    suspend fun archive(tree: String): ArchiveOverview =
        getRoute("/tree/$tree/archiv/api/sammlungen", emptyMap(), ArchiveOverview.serializer())

    /** Eine Seite einer Sammlung. typ nur fuer nicht eingebundene Medien (kategorie "__unlinked__"). */
    suspend fun collection(tree: String, kategorie: String, typ: String, page: Int, perPage: Int): CollectionPage =
        getRoute(
            "/tree/$tree/archiv/api/sammlung",
            mapOf("kategorie" to kategorie, "typ" to typ, "seite" to page.toString(), "pro_seite" to perPage.toString()),
            CollectionPage.serializer(),
        )

    /** Alle Archivbilder, auf denen die Person [xref] als Gesicht markiert ist (Modul Sammlungen ab Stufe 5, Filter person). */
    suspend fun archivePerson(tree: String, xref: String, page: Int, perPage: Int): CollectionPage =
        getRoute(
            "/tree/$tree/archiv/api/sammlung",
            mapOf("person" to xref, "seite" to page.toString(), "pro_seite" to perPage.toString()),
            CollectionPage.serializer(),
        )

    /** Ein Foto ins Archiv legen: Datei plus Beschriftung, Modul Sammlungen ab Stufe 2. Braucht wie jeder POST das CSRF-Token. */
    suspend fun uploadArchive(tree: String, request: ArchiveUploadRequest, bytes: ByteArray, fileName: String, mime: String): ArchiveUploadResult {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("ordner", request.ordner)
            .addFormDataPart("beschreibung", request.beschreibung)
            .addFormDataPart("datum", request.datum)
            .addFormDataPart("personen", request.personen.joinToString(", "))
            .addFormDataPart("keywords", request.keywords.joinToString(", "))
            .addFormDataPart("sammlung", request.sammlung)
            .addFormDataPart("file", fileName, bytes.toRequestBody(mime.toMediaType()))
            .build()

        return postRoute("/tree/$tree/archiv/api/hochladen", body, ArchiveUploadResult.serializer())
    }

    /** Ein Eintrag zu einer Datei im Medienordner (Modul Sammlungen ab Stufe 3) - fuer Fotos, die die App aus dem Baum kennt. */
    suspend fun archiveEntry(tree: String, pfad: String): EntryResult =
        getRoute("/tree/$tree/archiv/api/eintrag", mapOf("pfad" to pfad), EntryResult.serializer())

    /** Beschriftung eines Archivbildes in die Datei schreiben - nur Verwalter (Modul Sammlungen ab Stufe 2). */
    suspend fun writeExif(tree: String, pfad: String, request: ExifRequest): ExifWriteResult {
        val form = FormBody.Builder()
            .add("pfad", pfad)
            .add("beschreibung", request.beschreibung)
            .add("datum", request.datum)
            .add("personen", request.personen.joinToString(", "))
            .add("keywords", request.keywords.joinToString(", "))
            .build()

        return postRoute("/tree/$tree/archiv/api/exif", form, ExifWriteResult.serializer())
    }

    /**
     * Gesichter eines Archivbildes schreiben (ersetzt alle Face-Bereiche der Datei) - Modul Sammlungen ab Stufe 5, ueber die
     * Route exif: nur pfad und bereiche, die Beschriftung bleibt (nicht Gesendetes aendert das Modul ab Stufe 5 nicht).
     */
    suspend fun writeRegions(tree: String, pfad: String, bereiche: List<Bereich>): ExifWriteResult {
        val form = FormBody.Builder()
            .add("pfad", pfad)
            .add("bereiche", json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Bereich.serializer()), bereiche))
            .build()

        return postRoute("/tree/$tree/archiv/api/exif", form, ExifWriteResult.serializer())
    }

    // ── Archiv, Stufe 6: Verwaltung aus der App ──

    /** Uebersicht mit Verwaltung (alle Sammlungen samt inaktiven, Auswahllisten) - nur Verwalter. */
    suspend fun archiveAdmin(tree: String): ArchiveOverview =
        getRoute("/tree/$tree/archiv/api/sammlungen", mapOf("alle" to "1"), ArchiveOverview.serializer())

    private fun formular(vararg felder: Pair<String, String?>): FormBody =
        FormBody.Builder().apply { felder.forEach { (k, v) -> if (v != null) add(k, v) } }.build()

    /** Datei umbenennen: gleicher Ordner, gleiche Endung; die FILE-Zeile des Medienobjekts zieht mit. */
    suspend fun archiveRename(tree: String, pfad: String, neuerName: String): UmbenennenErgebnis =
        postRoute("/tree/$tree/archiv/api/umbenennen", formular("pfad" to pfad, "neuer_name" to neuerName), UmbenennenErgebnis.serializer())

    /** Bild einem Album hinzufuegen oder daraus entfernen. */
    suspend fun archiveAssign(tree: String, pfad: String, sammlung: String, hinzu: Boolean): ZuordnenErgebnis =
        postRoute("/tree/$tree/archiv/api/zuordnen",
            formular("pfad" to pfad, "sammlung" to sammlung, "aktion" to if (hinzu) "hinzufuegen" else "entfernen"), ZuordnenErgebnis.serializer())

    suspend fun archiveVisible(tree: String, sammlung: String, aktiv: Boolean): SammlungErgebnis =
        postRoute("/tree/$tree/archiv/api/sichtbar", formular("sammlung" to sammlung, "aktiv" to if (aktiv) "1" else "0"), SammlungErgebnis.serializer())

    /** Sammlung anlegen ([s].slug leer) oder aendern. */
    suspend fun archiveSaveCollection(tree: String, s: SammlungDaten): SammlungErgebnis =
        postRoute("/tree/$tree/archiv/api/sammlung-speichern", formular(
            "slug" to s.slug, "name" to s.name, "beschreibung" to s.beschreibung, "icon" to s.symbol, "farbe" to s.farbe,
            "ansicht" to s.ansicht, "ordner" to s.ordner, "aktiv" to if (s.aktiv) "1" else "0", "reihenfolge" to s.reihenfolge.toString(),
        ), SammlungErgebnis.serializer())

    /** Antwort {ok, sammlung} nennt nur den Slug - dafuer reicht das schlichte Ergebnis. */
    suspend fun archiveDeleteCollection(tree: String, sammlung: String): SchlichtesErgebnis =
        postRoute("/tree/$tree/archiv/api/sammlung-loeschen", formular("sammlung" to sammlung), SchlichtesErgebnis.serializer())

    suspend fun archiveSettings(tree: String): ArchivEinstellungen =
        getRoute("/tree/$tree/archiv/api/einstellungen", emptyMap(), ArchivEinstellungen.serializer())

    suspend fun archiveSaveSettings(tree: String, cacheTtl: Int, seitenGroesse: Int): ArchivEinstellungen =
        postRoute("/tree/$tree/archiv/api/einstellungen", formular("cacheTtl" to cacheTtl.toString(), "seitenGroesse" to seitenGroesse.toString()),
            ArchivEinstellungen.serializer())

    suspend fun archiveClearCache(tree: String): SchlichtesErgebnis =
        postRoute("/tree/$tree/archiv/api/cache-leeren", formular(), SchlichtesErgebnis.serializer())

    /** Postkarte beschriften (Stufe 6): nur gesendete Felder aendern sich, beide Seiten werden geschrieben. */
    suspend fun writePostcard(tree: String, pfad: String, a: PostkartenAnfrage): ExifWriteResult =
        postRoute("/tree/$tree/archiv/api/exif", formular(
            "pfad" to pfad, "motiv" to a.motiv, "transkription" to a.transkription, "notiz" to a.notiz, "datum" to a.datum,
            "datum_unsicher" to a.datumUnsicher?.let { if (it) "1" else "0" },
            "personen" to a.personen?.joinToString(", "), "keywords" to a.keywords?.joinToString(", "),
        ), ExifWriteResult.serializer())

    /** Aeltere Module kappen generations selbst (bis 1.8: 7, ab 1.9: 12) und nennen die gelieferte Tiefe; siblings ab Stufe 15. */
    suspend fun pedigree(tree: String, xref: String, generations: Int, siblings: Boolean = false): Pedigree =
        get("Pedigree", tree, mapOf("xref" to xref, "generations" to generations.toString()) + (if (siblings) mapOf("siblings" to "1") else emptyMap()), Pedigree.serializer())

    suspend fun descendants(tree: String, xref: String, generations: Int): Descendants =
        get("Descendants", tree, mapOf("xref" to xref, "generations" to generations.toString()), Descendants.serializer())

    /**
     * Vererbungslinie einer Person aus dem Modul dna4webtrees (Route ApiLines, ab 0.11.0); [nachkommen]: wer sie von ihr
     * haben kann, sonst von wem sie sie hat. Die Antwort nennt Personen nur als Kennung.
     */
    suspend fun dnaLinien(tree: String, xref: String, linie: DnaLinie, nachkommen: Boolean, generationen: Int): DnaLinien =
        getRoute("/module/$DNA_MODUL/ApiLines/$tree", mapOf("xref" to xref, "line" to linie.code,
            "direction" to if (nachkommen) "descendants" else "ancestors", "generations" to generationen.toString()), DnaLinien.serializer())

    /** Was der Reiter "DNA" des Moduls dna4webtrees fuer eine Person zeigt: Eintraege, dieselbe Linie, Treffer. */
    suspend fun dnaPerson(tree: String, xref: String): DnaPerson =
        getRoute("/module/$DNA_MODUL/ApiPerson/$tree", mapOf("xref" to xref), DnaPerson.serializer())

    /** Wer auf der Y- und der mt-Linie einer Person lebt und einen Test machen koennte. */
    suspend fun dnaTester(tree: String, xref: String): DnaTester =
        getRoute("/module/$DNA_MODUL/ApiTesters/$tree", mapOf("xref" to xref), DnaTester.serializer())

    /** Fassung und Auswahllisten des Moduls dna4webtrees. */
    suspend fun dnaModul(): DnaModulInfo = getRoute("/module/$DNA_MODUL/ApiInfo", emptyMap(), DnaModulInfo.serializer())

    /** Wie viel der DNA einer Person durch getestete Nachkommen vertreten ist (Modul ab JSON-Stufe 4). */
    suspend fun dnaAbdeckung(tree: String, xref: String): DnaAbdeckung =
        getRoute("/module/$DNA_MODUL/ApiCoverage/$tree", mapOf("xref" to xref), DnaAbdeckung.serializer())

    /** Welche Verbindungen Kind - Elternteil unter den Vorfahren durch Treffer gestuetzt sind (Modul ab JSON-Stufe 5). */
    suspend fun dnaGestuetzt(tree: String, xref: String): DnaGestuetzt =
        getRoute("/module/$DNA_MODUL/ApiEvidence/$tree", mapOf("xref" to xref), DnaGestuetzt.serializer())

    /** Treffer einer Person in Gruppen gemeinsamer Treffer, mit Triangulation (Modul ab JSON-Stufe 6). */
    suspend fun dnaCluster(tree: String, xref: String): DnaCluster = getRoute("/module/$DNA_MODUL/ApiClusters/$tree", mapOf("xref" to xref), DnaCluster.serializer())

    /** Wo jemand ausserhalb des Baums haengen koennte, aus den Treffern unter [name] (Modul ab JSON-Stufe 10). */
    suspend fun dnaEinordnung(tree: String, xref: String, name: String): DnaEinordnung =
        getRoute("/module/$DNA_MODUL/ApiPlacement/$tree", mapOf("xref" to xref, "name" to name), DnaEinordnung.serializer())

    /** Chromosomen-Karte der gemeinsamen Segmente als SVG (nur Mitglieder). */
    suspend fun dnaKarte(tree: String, xref: String): DnaKarte = getRoute("/module/$DNA_MODUL/ApiChromosomes/$tree", mapOf("xref" to xref), DnaKarte.serializer())

    /** Alte DNA nahe den Linien der Person (Modul ab JSON-Stufe 14). */
    suspend fun dnaAlt(tree: String, xref: String): DnaAlt = getRoute("/module/$DNA_MODUL/ApiAncient/$tree", mapOf("xref" to xref), DnaAlt.serializer())

    /** DNA-Tests bei WikiTree zur Person - fragt WikiTree bei jedem Aufruf, darum nur auf ausdruecklichen Wunsch (Stufe 12). */
    suspend fun dnaWikiTree(tree: String, xref: String): DnaWikiTree = getRoute("/module/$DNA_MODUL/ApiWikiTree/$tree", mapOf("xref" to xref), DnaWikiTree.serializer())

    /** Alle DNA-Eintraege eines Baums, die der Benutzer sehen darf. */
    suspend fun dnaUebersicht(tree: String): DnaUebersicht = getRoute("/module/$DNA_MODUL/ApiOverview/$tree", emptyMap(), DnaUebersicht.serializer())

    /**
     * DNA-Test bzw. DNA-Treffer an einer Person anlegen. Das Modul schreibt den Eintrag und setzt den Schutzvermerk (RESN)
     * nach seinen Regeln - darum laeuft das Anlegen ueber das Modul und nicht ueber die allgemeine Schreib-Route.
     */
    suspend fun dnaTestAnlegen(tree: String, xref: String, eingabe: DnaTestEingabe): DnaGeschrieben = dnaSchreiben("ApiAddTest", tree, xref, eingabe.felder())

    suspend fun dnaTrefferAnlegen(tree: String, xref: String, eingabe: DnaTrefferEingabe): DnaGeschrieben = dnaSchreiben("ApiAddMatch", tree, xref, eingabe.felder())

    private suspend fun dnaSchreiben(aktion: String, tree: String, xref: String, felder: Map<String, String>): DnaGeschrieben {
        val form = FormBody.Builder().apply { felder.forEach { (k, v) -> add(k, v) } }.build()
        return postUrl(url("/module/$DNA_MODUL/$aktion/$tree", mapOf("xref" to xref)), form, DnaGeschrieben.serializer())
    }

    suspend fun pending(tree: String): PendingList = get("Pending", tree, emptyMap(), PendingList.serializer())

    suspend fun bookmarks(tree: String): BookmarkList = get("Bookmarks", tree, emptyMap(), BookmarkList.serializer())

    suspend fun setBookmark(tree: String, xref: String, add: Boolean, note: String? = null, forTree: Boolean = false): BookmarkList =
        post("Bookmarks", tree, emptyMap(), jsonBody(BookmarkRequest.serializer(), BookmarkRequest(xref, add, note, forTree)), BookmarkList.serializer())

    /** Ab Stufe 42: Posteingang des Benutzers aus webtrees' Nachrichtensystem, 50 je Seite, dazu die moeglichen Empfaenger. */
    suspend fun messages(tree: String, page: Int = 1): MessagePage =
        get("Messages", tree, mapOf("page" to page.toString()), MessagePage.serializer())

    /** Sendet ueber webtrees' Nachrichtendienst als angemeldeter Benutzer; intern, per Mail oder beides entscheidet der Empfaenger. */
    suspend fun sendMessage(tree: String, r: MessageRequest): MessageSendResult =
        post("Messages", tree, emptyMap(), jsonBody(MessageRequest.serializer(), r), MessageSendResult.serializer())

    /** Loescht eigene Nachrichten; fremde Nummern uebergeht der Server. */
    suspend fun deleteMessages(tree: String, ids: List<Int>): MessageDeleteResult =
        post("MessageDelete", tree, emptyMap(), jsonBody(MessageDeleteRequest.serializer(), MessageDeleteRequest(ids)), MessageDeleteResult.serializer())

    /** Zwei vorhandene Personen verknuepfen (ab Stufe 8): als Kind, Partner, Vater oder Mutter. */
    suspend fun link(tree: String, r: LinkRequest): WriteResult =
        post("Link", tree, emptyMap(), jsonBody(LinkRequest.serializer(), r))

    /** Alle Forschungsaufgaben des Baums (ab Stufe 30); [nurOffene] laesst Wiedervorlagen in der Zukunft weg. */
    suspend fun tasks(tree: String, nurOffene: Boolean): TaskList =
        get("Tasks", tree, if (nurOffene) mapOf("open" to "1") else emptyMap(), TaskList.serializer())

    /** Aufgabe anlegen oder aendern (ab Stufe 30); erledigt = deleteFact mit der factId. */
    suspend fun saveTask(tree: String, xref: String, r: TaskRequest): WriteResult =
        post("Task", tree, mapOf("xref" to xref), jsonBody(TaskRequest.serializer(), r))

    /** Reihenfolge von Kindern (an der Familie), Partnerschaften, Namen oder Medien (ab Stufe 30). */
    suspend fun reorder(tree: String, xref: String, type: String, order: List<String>): WriteResult =
        post("Reorder", tree, mapOf("xref" to xref), jsonBody(ReorderRequest.serializer(), ReorderRequest(type, order)))

    /** Aenderungsverlauf des Baums (ab Stufe 30), juengste zuerst; [xref] nur dieser Datensatz. */
    suspend fun changes(tree: String, limit: Int = 100, xref: String? = null): ChangeList =
        get("Changes", tree, buildMap { put("limit", limit.toString()); xref?.let { put("xref", it) } }, ChangeList.serializer())

    suspend fun setStartPerson(tree: String, xref: String, forTree: Boolean): StartPersonResult =
        post("StartPerson", tree, emptyMap(), jsonBody(StartPersonRequest.serializer(), StartPersonRequest(xref, forTree)), StartPersonResult.serializer())

    suspend fun anniversaries(tree: String, days: Int): AnniversaryList =
        get("Anniversaries", tree, mapOf("days" to days.toString()), AnniversaryList.serializer())

    /** Ab API-Stufe 18: alle sichtbaren Quellen des Baums. */
    suspend fun sources(tree: String): SourceList = get("Sources", tree, emptyMap(), SourceList.serializer())

    /** Ab API-Stufe 60: der GEDCOM-Text eines Datensatzes, nur zum Ansehen (Fehler gedcom-hidden, wenn der Benutzer nicht darf). */
    suspend fun gedcomText(tree: String, xref: String): GedcomRecord = get("Gedcom", tree, mapOf("xref" to xref), GedcomRecord.serializer())

    /** Ab API-Stufe 18: eine Quelle mit allem, was sie zitiert. */
    suspend fun source(tree: String, xref: String): SourceDetail = get("Source", tree, mapOf("xref" to xref), SourceDetail.serializer())

    /** Ab API-Stufe 18: Quelle anlegen ([xref] null) oder aendern; Antwort mit der Kennung der Quelle. */
    suspend fun saveSource(tree: String, xref: String?, request: SourceRequest): WriteResult =
        post("Source", tree, if (xref == null) emptyMap() else mapOf("xref" to xref), jsonBody(SourceRequest.serializer(), request))

    /**
     * Ab API-Stufe 18: Medienobjekt fuer eine Datei, die schon im Medienordner liegt (Archiv) - ohne Verknuepfung.
     * [xref]: irgendein Datensatz des Baums, nur fuer die Rechtepruefung.
     */
    suspend fun mediaFromFile(tree: String, xref: String, file: String, title: String, type: String = "document"): WriteResult =
        post("MediaFromFile", tree, mapOf("xref" to xref), jsonBody(MediaFromFileRequest.serializer(), MediaFromFileRequest(file, title, type)))

    /**
     * Ab API-Stufe 69: das Bild eines Medienobjekts im Uhrzeigersinn drehen und so speichern ([turns] 1 bis 3 Vierteldrehungen).
     * Der Server legt eine neue Datei an und dreht die Ausschnitte aller Verweise mit.
     */
    suspend fun mediaRotate(tree: String, xref: String, turns: Int): MediaRotateResult =
        post("MediaRotate", tree, mapOf("xref" to xref), jsonBody(MediaRotateRequest.serializer(), MediaRotateRequest(turns)), MediaRotateResult.serializer())

    /** Die Dateien eines Medienobjekts mit ihren aktuellen Adressen (GET MediaObject, ab Stufe 40). */
    suspend fun mediaFiles(tree: String, xref: String): List<MediaJson> =
        get("MediaObject", tree, mapOf("xref" to xref), MediaObjectFiles.serializer()).files

    /** Eine Familie mit ihren Medien - die Familien im Personenblatt (spouseFamilies) tragen keine. */
    suspend fun family(tree: String, xref: String): FamilyJson = get("Family", tree, mapOf("xref" to xref), FamilyJson.serializer())

    suspend fun repositories(tree: String): RepositoryList = get("Repositories", tree, emptyMap(), RepositoryList.serializer())

    suspend fun saveRepository(tree: String, xref: String?, name: String): WriteResult = saveRepository(tree, xref, RepositoryRequest(name))

    suspend fun saveRepository(tree: String, xref: String?, request: RepositoryRequest): WriteResult =
        post("Repository", tree, if (xref == null) emptyMap() else mapOf("xref" to xref), jsonBody(RepositoryRequest.serializer(), request))

    suspend fun repository(tree: String, xref: String): RepositoryDetail = get("Repository", tree, mapOf("xref" to xref), RepositoryDetail.serializer())

    /** [alle]: ab API-Stufe 48 die ganze Liste von webtrees (common = false für "Weitere …") samt Namensarten und Verhältnissen. */
    suspend fun tags(tree: String, type: String, alle: Boolean = false): TagList =
        get("Tags", tree, if (alle) mapOf("type" to type, "all" to "1") else mapOf("type" to type), TagList.serializer())

    /** Nur fuer Bearbeiter; "Wien, Ö" sucht je Ebene wie die Vorschlaege der webtrees-Website. */
    suspend fun places(tree: String, query: String): PlaceList =
        get("Places", tree, mapOf("q" to query), PlaceList.serializer())

    /** Alle Orte an sichtbaren Ereignissen (ab Stufe 21). */
    suspend fun placeList(tree: String): PlaceSummaryList =
        get("Places", tree, mapOf("list" to "1"), PlaceSummaryList.serializer())

    /** Ortsdaten in den _LOC des Orts (ab Stufe 22); legt ihn bei Bedarf an. */
    suspend fun savePlace(tree: String, r: PlaceRequest): WriteResult {
        val body = kotlinx.serialization.json.buildJsonObject {
            put("name", kotlinx.serialization.json.JsonPrimitive(r.name))
            r.gov?.let { put("gov", kotlinx.serialization.json.JsonPrimitive(it)) }
            r.note?.let { put("note", kotlinx.serialization.json.JsonPrimitive(it)) }
            r.postalCode?.let { put("postalCode", kotlinx.serialization.json.JsonPrimitive(it)) }
            r.region?.let { put("region", kotlinx.serialization.json.JsonPrimitive(it)) }
            r.country?.let { put("country", kotlinx.serialization.json.JsonPrimitive(it)) }
            r.shortName?.let { put("shortName", kotlinx.serialization.json.JsonPrimitive(it)) }
            r.type?.let { put("type", kotlinx.serialization.json.JsonPrimitive(it)) }
            if (r.parentAendern) put("parent", kotlinx.serialization.json.JsonPrimitive(r.parent))
            if (r.govTypeAendern) put("govType", kotlinx.serialization.json.JsonPrimitive(r.govType))
            if (r.linkEvents) put("linkEvents", kotlinx.serialization.json.JsonPrimitive(true))
            r.adminId?.let {
                put("adminId", kotlinx.serialization.json.JsonPrimitive(it))
                put("adminIdType", kotlinx.serialization.json.JsonPrimitive(r.adminIdType.orEmpty()))
            }
            r.otherNames?.let { namen ->
                put("otherNames", kotlinx.serialization.json.JsonArray(namen.map { n ->
                    kotlinx.serialization.json.buildJsonObject {
                        put("value", kotlinx.serialization.json.JsonPrimitive(n.value))
                        put("date", kotlinx.serialization.json.JsonPrimitive(n.date.orEmpty()))
                        n.lang?.let { put("lang", kotlinx.serialization.json.JsonPrimitive(it)) }
                        n.abbr?.let { put("abbr", kotlinx.serialization.json.JsonPrimitive(it)) }
                    }
                }))
            }
            // Hier zaehlt null: es entfernt die Koordinaten (der allgemeine Json laesst null weg)
            if (r.koordinatenAendern) {
                put("lat", kotlinx.serialization.json.JsonPrimitive(r.lat))
                put("lng", kotlinx.serialization.json.JsonPrimitive(r.lng))
            }
            if (r.mapData) put("mapData", kotlinx.serialization.json.JsonPrimitive(true))
            r.media?.let { m -> put("media", kotlinx.serialization.json.JsonArray(m.map { kotlinx.serialization.json.JsonPrimitive(it) })) }
        }
        return post("Place", tree, emptyMap(), body.toString().toRequestBody("application/json".toMediaType()))
    }

    /** Ort umbenennen oder zusammenfuehren (ab Stufe 23); [preview] aendert nichts und liefert nur die Zahlen. */
    suspend fun renamePlace(tree: String, from: String, to: String, preview: Boolean): PlaceRenameResult {
        val body = kotlinx.serialization.json.buildJsonObject {
            put("from", kotlinx.serialization.json.JsonPrimitive(from))
            put("to", kotlinx.serialization.json.JsonPrimitive(to))
            put("preview", kotlinx.serialization.json.JsonPrimitive(preview))
        }
        return post("PlaceRename", tree, emptyMap(), body.toString().toRequestBody("application/json".toMediaType()), PlaceRenameResult.serializer())
    }

    /** Vorschau zum Zusammenfuehren (ab Stufe 29): beide Personen, Fakten mit Vorschlag, Verweise, weitere Paare. */
    suspend fun mergePreview(tree: String, xref1: String, xref2: String): MergePreview {
        val body = kotlinx.serialization.json.buildJsonObject {
            put("xref1", kotlinx.serialization.json.JsonPrimitive(xref1))
            put("xref2", kotlinx.serialization.json.JsonPrimitive(xref2))
            put("preview", kotlinx.serialization.json.JsonPrimitive(true))
        }
        return post("Merge", tree, emptyMap(), body.toString().toRequestBody("application/json".toMediaType()), MergePreview.serializer())
    }

    /** Zusammenfuehren (ab Stufe 29): [xref2] geht in [xref1] auf; [keep1]/[keep2] sind die Fakt-Kennungen, die bleiben. */
    suspend fun merge(tree: String, xref1: String, xref2: String, keep1: List<String>, keep2: List<String>): MergeResult {
        val body = kotlinx.serialization.json.buildJsonObject {
            put("xref1", kotlinx.serialization.json.JsonPrimitive(xref1))
            put("xref2", kotlinx.serialization.json.JsonPrimitive(xref2))
            put("keep1", kotlinx.serialization.json.JsonArray(keep1.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            put("keep2", kotlinx.serialization.json.JsonArray(keep2.map { kotlinx.serialization.json.JsonPrimitive(it) }))
        }
        return post("Merge", tree, emptyMap(), body.toString().toRequestBody("application/json".toMediaType()), MergeResult.serializer())
    }

    /**
     * Zusammenfuehren rueckgaengig machen (ab Stufe 29). Wurde seitdem an einem Datensatz gearbeitet, kommt
     * ok = false mit error "changed-since" und den Datensaetzen - kein Fehler, der Aufrufer entscheidet.
     */
    suspend fun mergeUndo(tree: String, id: String, preview: Boolean): MergeUndoResult {
        val body = kotlinx.serialization.json.buildJsonObject {
            put("id", kotlinx.serialization.json.JsonPrimitive(id))
            put("preview", kotlinx.serialization.json.JsonPrimitive(preview))
        }
        return try {
            post("MergeUndo", tree, emptyMap(), body.toString().toRequestBody("application/json".toMediaType()), MergeUndoResult.serializer())
        } catch (e: ApiException) {
            if (e.code == "changed-since" && e.element != null) json.decodeFromJsonElement(MergeUndoResult.serializer(), e.element) else throw e
        }
    }

    /** Das Protokoll der Zusammenfuehrungen dieses Baums, juengste zuerst (ab Stufe 29, nur Verwalter). */
    suspend fun merges(tree: String): MergeList = get("Merges", tree, emptyMap(), MergeList.serializer())

    /**
     * Ein vorhandenes Medienobjekt mit dem Datensatz [xref] verknuepfen (ab Stufe 23). Mit [factId] (ab Stufe 67) haengt es
     * am Ereignis statt am Datensatz; die Antwort nennt dann die neue Kennung des Ereignisses.
     */
    suspend fun linkMedia(tree: String, xref: String, media: String, factId: String? = null): WriteResult =
        post("Media", tree, mapOf("xref" to xref), medienBody(media, factId))

    private fun medienBody(media: String, factId: String?) = kotlinx.serialization.json.buildJsonObject {
        put("media", kotlinx.serialization.json.JsonPrimitive(media))
        if (factId != null) put("factId", kotlinx.serialization.json.JsonPrimitive(factId))
    }.toString().toRequestBody("application/json".toMediaType())

    /** Medium zum Hauptbild machen: an die erste Stelle, ab Stufe 35 auch mit GEDCOM-L "_PRIM Y". */
    suspend fun primaryMedia(tree: String, xref: String, media: String): WriteResult =
        post("PrimaryMedia", tree, mapOf("xref" to xref), kotlinx.serialization.json.buildJsonObject { put("media", kotlinx.serialization.json.JsonPrimitive(media)) }
            .toString().toRequestBody("application/json".toMediaType()))

    /** Verknuepfung loesen - Medienobjekt und Datei bleiben. Mit [factId] (ab Stufe 67) nur die am Ereignis, die am Datensatz bleibt. */
    suspend fun unlinkMedia(tree: String, xref: String, media: String, factId: String? = null): WriteResult =
        post("UnlinkMedia", tree, mapOf("xref" to xref), medienBody(media, factId))

    /** Titel und Art eines Medienobjekts aendern (ab Stufe 23); null = nicht anfassen. */
    suspend fun mediaObject(tree: String, xref: String, title: String?, type: String?): WriteResult {
        val body = kotlinx.serialization.json.buildJsonObject {
            title?.let { put("title", kotlinx.serialization.json.JsonPrimitive(it)) }
            type?.let { put("type", kotlinx.serialization.json.JsonPrimitive(it)) }
        }
        return post("MediaObject", tree, mapOf("xref" to xref), body.toString().toRequestBody("application/json".toMediaType()))
    }

    /** Ein Ort mit Personen, Familien, Unterorten und _LOC (ab Stufe 21). */
    suspend fun place(tree: String, name: String): PlaceDetail =
        get("Place", tree, mapOf("name" to name), PlaceDetail.serializer())

    // ── Anmelden ─────────────────────────────────────────────────────

    /**
     * webtrees-Login: erst Info (setzt das Sitzungs-Cookie und liefert das CSRF-Token - ohne
     * vorhandenes Cookie lehnt webtrees die Anmeldung ab), dann das normale Login-Formular.
     * Ob es geklappt hat, zeigt das anschliessende Info.
     */
    suspend fun login(user: String, password: String, begrenzt: Boolean = false): Info {
        info(begrenzt)

        val form = FormBody.Builder()
            .add("_csrf", csrf)
            .add("username", user)
            .add("password", password)
            .build()

        withContext(Dispatchers.IO) {
            httpFuer(begrenzt).newCall(Request.Builder().url(url("/login", emptyMap())).post(form).build()).execute().close()
        }

        return info(begrenzt).also { geraetEinrichten(it) }
    }

    /**
     * GEDCOM-Export ueber webtrees' eigene Seite (Verwaltung > Stammbaum > Exportieren), nicht ueber das Modul: alles,
     * was die angemeldete Person sehen darf, als GEDCOM 5.5.1 in UTF-8 - oder als GEDZIP mit den Bildern. Nur fuer
     * Verwalter des Baums; im Stammbaum auf diesem PC ist das immer der Fall. [privacy]: none (alles), gedadmin, user, visitor.
     */
    suspend fun exportGedcom(tree: String, gedzip: Boolean = false, privacy: String = "none"): ByteArray {
        if (csrf.isEmpty()) info()
        val form = FormBody.Builder()
            .add("_csrf", csrf)
            .add("filename", tree)
            .add("format", if (gedzip) "gedzip" else "gedcom")
            .add("privacy", privacy)
            .add("encoding", "UTF-8")
            .add("line_endings", "LF")
            .build()
        return withContext(Dispatchers.IO) {
            http.newCall(Request.Builder().url(url("/tree/$tree/export-client", emptyMap())).header("X-CSRF-TOKEN", csrf).post(form).build()).execute().use { r ->
                val type = r.header("Content-Type").orEmpty()
                // Eine HTML-Antwort ist die Anmelde- oder Fehlerseite (fehlendes Recht), kein GEDCOM
                if (!r.isSuccessful || type.contains("html")) throw IOException("export failed: HTTP ${r.code}")
                r.body?.bytes() ?: ByteArray(0)
            }
        }
    }

    /**
     * Ausschnitt des Baums als Datei (Route Extract, ab Stufe 50): GEDCOM-Text oder GEDZIP. Fehler des Moduls kommen als
     * JSON und werden zu [ApiException]; ein abgelaufenes Formular-Token wird einmal erneuert (Umleitung durch webtrees).
     */
    suspend fun extract(tree: String, request: ExtractRequest): ByteArray {
        if (csrf.isEmpty()) info()
        suspend fun versuch(): Pair<Boolean, ByteArray> = withContext(Dispatchers.IO) {
            val anfrage = Request.Builder().url(url(apiRoute("Extract", tree), emptyMap())).header("X-CSRF-TOKEN", csrf)
                .post(jsonBody(ExtractRequest.serializer(), request)).build()
            // Grosse Baeume mit Bildern brauchen laenger als die ueblichen 60 Sekunden
            http.newBuilder().readTimeout(10, TimeUnit.MINUTES).build().newCall(anfrage).execute().use { r ->
                val type = r.header("Content-Type").orEmpty()
                val daten = r.body?.bytes() ?: ByteArray(0)
                when {
                    type.contains("json") -> decode(r.code to daten.decodeToString(), WriteResult.serializer()).let { throw IOException("extract: unexpected answer") }
                    type.contains("html") -> (r.priorResponse != null) to ByteArray(0)
                    !r.isSuccessful -> throw IOException("extract failed: HTTP ${r.code}")
                    else -> false to daten
                }
            }
        }
        val (umgeleitet, daten) = versuch()
        if (!umgeleitet) return daten
        info()
        return versuch().also { if (it.first) throw IOException("extract: session expired") }.second
    }

    /**
     * Koppeln: den Einmal-Code von der Seite "App" in webtrees einloesen. Danach ist diese Sitzung angemeldet,
     * ohne dass die App je ein Passwort gesehen hat.
     */
    suspend fun pair(code: String): PairResult {
        val name = geraeteName.takeIf { geraetMoeglich(info()) }
        return geraetSperre.withLock {
            post("Pair", null, emptyMap(), jsonBody(PairRequest.serializer(), PairRequest(code, name)), PairResult.serializer())
                .also { r -> r.deviceToken?.let(::tokenSpeichern) }
        }
    }

    suspend fun logout() {
        geraetTrennen()
        withContext(Dispatchers.IO) {
            runCatching {
                http.newCall(Request.Builder().url(url("/logout", emptyMap())).post(FormBody.Builder().build()).build())
                    .execute().close()
            }
        }
        cookieJar.clear()
        csrf = ""
    }

    // ── Geraete-Token (ab Stufe 47) ──────────────────────────────────
    //
    // webtrees haelt die Anmeldung nur, solange der Server die Sitzung aufhebt - mit PHPs Standard nach rund 24 Minuten
    // Pause nicht mehr. Nach der Anmeldung (Passwort oder Verbinden) stellt api4webtrees deshalb ein Token fuer dieses
    // Geraet aus; ist die Sitzung weg, meldet die App sich damit still neu an. Jedes Einloesen liefert das naechste Token,
    // das alte gilt nur noch 2 Minuten (danach sperrt es das Geraet) - deshalb Sperre, frisch lesen, sofort speichern.
    // Das Passwort speichert die App weiter nie. Nicht beim Stammbaum auf diesem PC, der meldet sich selbst an.

    private val geraetSperre = Mutex()

    /** Zeitpunkt der letzten Anfrage; nach laengerer Pause prueft [sitzungPruefen] vor der naechsten die Anmeldung. */
    @Volatile private var letzteAnfrage = 0L
    private val pruefungLaeuft = java.util.concurrent.atomic.AtomicBoolean(false)

    /** Das Token gehoert zu genau einem Server; nach einem Wechsel gilt es nicht mehr. */
    private fun tokenLesen(): String? {
        if (prefs.getString(DEVICE_SERVER, null) != baseUrl) return null
        val text = prefs.getString(DEVICE_TOKEN, null) ?: return null
        return geheimfach.auf(text) ?: run { tokenSpeichern(null); null }
    }

    private fun tokenSpeichern(token: String?) {
        if (token == null) {
            listOf(DEVICE_TOKEN, DEVICE_SERVER, DEVICE_AT).forEach { prefs.putStringSofort(it, null) }
            return
        }
        prefs.putStringSofort(DEVICE_TOKEN, geheimfach.zu(token))
        prefs.putStringSofort(DEVICE_SERVER, baseUrl)
        prefs.putStringSofort(DEVICE_AT, System.currentTimeMillis().toString())
    }

    private fun istLokal(): Boolean {
        val u = baseUrl.toHttpUrlOrNull() ?: return false
        return lokal?.betrifft(u.host, u.port) == true
    }

    private fun geraetMoeglich(info: Info): Boolean = info.api >= API_DEVICE && !istLokal()

    /**
     * Wie [info], meldet aber mit dem Geraete-Token still an, wenn die Sitzung weg ist. Auch bei gueltiger Sitzung wird das
     * Token nach 7 Tagen einmal eingeloest: die 90 Tage des Servers zaehlen ab dem letzten Einloesen, und auf Servern, die
     * Sitzungen lange halten, verfiele es sonst trotz taeglicher Benutzung.
     */
    suspend fun infoMitGeraet(begrenzt: Boolean = false): Info {
        val info = info(begrenzt)
        if (!geraetMoeglich(info) || tokenLesen() == null) return info
        val zuletzt = prefs.getString(DEVICE_AT, null)?.toLongOrNull() ?: 0L
        if (info.user.loggedIn && System.currentTimeMillis() - zuletzt < ERNEUERN_NACH) return info
        return if (geraetEinloesen()) info(begrenzt) else info
    }

    /** Token einloesen; true = jetzt angemeldet. Bei device-busy und Netzfehlern bleibt das Token, sonst ist es weg. */
    private suspend fun geraetEinloesen(): Boolean = geraetSperre.withLock {
        val token = tokenLesen() ?: return@withLock false
        suspend fun versuch(): DeviceResult =
            post("Device", null, emptyMap(), jsonBody(DeviceRequest.serializer(), DeviceRequest(deviceToken = token)), DeviceResult.serializer())
        val antwort = try {
            // Antwort unterwegs verloren: dasselbe Token gilt noch 2 Minuten, also gleich noch einmal
            try { versuch() } catch (e: WriteInterruptedException) { versuch() }
        } catch (e: ApiException) {
            if (e.code != "device-busy") tokenSpeichern(null)
            return@withLock false
        } catch (e: NotJsonException) {
            // Umleitung statt JSON: ein anderes Modul verlangt eine zweite Anmeldestufe (OTP, Issue 41). Das Token hat am
            // Server schon gewechselt, das neue kommt nie an - fuer dieses Konto ist es nutzlos, also nicht wieder einloesen.
            if (e.umgeleitet) tokenSpeichern(null)
            return@withLock false
        } catch (e: Exception) {
            return@withLock false
        }
        antwort.deviceToken?.let(::tokenSpeichern)
        antwort.csrf?.takeIf { it.isNotEmpty() }?.let { csrf = it }
        true
    }

    /** Nach der Anmeldung mit Passwort: Token fuer dieses Geraet holen; ein altes wird vorher am Server getrennt. */
    private suspend fun geraetEinrichten(info: Info) {
        if (!info.user.loggedIn || !geraetMoeglich(info)) return
        geraetTrennen()
        geraetSperre.withLock {
            runCatching {
                post("Device", null, emptyMap(), jsonBody(DeviceRequest.serializer(), DeviceRequest(deviceName = geraeteName)), DeviceResult.serializer())
            }.getOrNull()?.deviceToken?.let(::tokenSpeichern)
        }
    }

    /** Abmelden, Serverwechsel, neu Verbinden: Token hier loeschen und am Server trennen (dort ohne Sitzung moeglich). */
    suspend fun geraetTrennen() {
        val token = geraetSperre.withLock { tokenLesen().also { tokenSpeichern(null) } } ?: return
        runCatching {
            post("DeviceDelete", null, emptyMap(), jsonBody(DeviceRequest.serializer(), DeviceRequest(deviceToken = token)), DeviceResult.serializer())
        }
    }

    /** Vor einer Anfrage nach laengerer Pause: Anmeldung pruefen und notfalls mit dem Token erneuern (nur mit Token). */
    private suspend fun sitzungPruefen() {
        val jetzt = System.currentTimeMillis()
        val pause = jetzt - letzteAnfrage
        letzteAnfrage = jetzt
        if (pause < PAUSE_PRUEFEN || prefs.getString(DEVICE_TOKEN, null) == null) return
        if (!pruefungLaeuft.compareAndSet(false, true)) return
        try { runCatching { infoMitGeraet() } } finally { pruefungLaeuft.set(false) }
    }

    // ── Schreiben ────────────────────────────────────────────────────

    suspend fun saveFact(tree: String, xref: String, request: FactRequest): WriteResult =
        post("Fact", tree, mapOf("xref" to xref), jsonBody(FactRequest.serializer(), request))

    /** Ab API-Stufe 18: Quellenverweis an einem Ereignis von [xref] (Person oder Familie) schreiben. */
    /** Paten/Trauzeugen eines Ereignisses schreiben (ab API-Stufe 20); die Antwort traegt die neue factId. */
    suspend fun association(tree: String, xref: String, request: AssociationRequest): WriteResult =
        post("Association", tree, mapOf("xref" to xref), jsonBody(AssociationRequest.serializer(), request))

    suspend fun citation(tree: String, xref: String, request: CitationRequest): WriteResult =
        post("Citation", tree, mapOf("xref" to xref), jsonBody(CitationRequest.serializer(), request))

    suspend fun deleteFact(tree: String, xref: String, factId: String): WriteResult =
        post("DeleteFact", tree, mapOf("xref" to xref), jsonBody(DeleteFactRequest.serializer(), DeleteFactRequest(factId)))

    /** Loescht den Datensatz mit der Logik von webtrees (Verweise werden entfernt, leere Familien mit geloescht). */
    suspend fun deleteRecord(tree: String, xref: String): WriteResult =
        post("DeleteRecord", tree, mapOf("xref" to xref), jsonBody(EmptyRequest.serializer(), EmptyRequest()))

    /** Loest nur die Verknuepfung zwischen Person und Familie - beide Datensaetze bleiben. */
    suspend fun unlink(tree: String, family: String, individual: String): WriteResult =
        post("Unlink", tree, emptyMap(), jsonBody(UnlinkRequest.serializer(), UnlinkRequest(family, individual)))

    /** Ausstehende Aenderungen annehmen oder verwerfen - eines Datensatzes oder (xref = null) des ganzen Baums. */
    suspend fun moderate(tree: String, xref: String?, accept: Boolean): ModerationResult {
        val params = if (xref == null) emptyMap() else mapOf("xref" to xref)

        return post(if (accept) "Accept" else "Reject", tree, params, jsonBody(EmptyRequest.serializer(), EmptyRequest()), ModerationResult.serializer())
    }

    suspend fun addIndividual(tree: String, request: AddIndividualRequest): WriteResult =
        post("AddIndividual", tree, emptyMap(), jsonBody(AddIndividualRequest.serializer(), request))

    /** [type]: Art der Datei ab API-Stufe 18 ("document" fuer Scans von Urkunden), sonst Foto. */
    /** [link] false (ab Stufe 18): nur das Medienobjekt anlegen; die Antwort nennt es in media, die App verknuepft es selbst. */
    suspend fun uploadMedia(tree: String, xref: String, bytes: ByteArray, fileName: String, mime: String, title: String, type: String? = null, link: Boolean = true, note: String? = null, factId: String? = null): WriteResult {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("title", title)
            .apply { if (!note.isNullOrBlank()) addFormDataPart("note", note) }
            .apply { if (type != null) addFormDataPart("type", type); if (!link) addFormDataPart("link", "false") }
            // Ab Stufe 67: die Datei haengt am Ereignis statt am Datensatz
            .apply { if (factId != null) addFormDataPart("factId", factId) }
            .addFormDataPart("file", fileName, bytes.toRequestBody(mime.toMediaType()))
            .build()

        return post("Media", tree, mapOf("xref" to xref), body)
    }

    // ── Transport ────────────────────────────────────────────────────

    /** Adresse einer webtrees-Route. Der Pfad der Basis-URL (Unterordner) gehoert in den route-Parameter. */
    fun url(route: String, params: Map<String, String>): HttpUrl {
        val base = baseUrl.toHttpUrlOrNull() ?: throw IOException("invalid address: $baseUrl")
        val basePath = base.encodedPath.trimEnd('/')

        return base.newBuilder()
            .addPathSegment("index.php")
            .addQueryParameter("route", basePath + route)
            .addQueryParameter("lang", apiLanguage())
            .apply { params.forEach { (key, value) -> addQueryParameter(key, value) } }
            .build()
    }

    /**
     * In dieser Sprache soll der Server antworten: die Sprache, in der die App gerade ihre eigenen Texte zeigt.
     * (Nicht einfach die Geraetesprache - auf einem franzoesischen Geraet spricht die App Deutsch, siehe strings.xml.)
     * Passt die Geraetesprache dazu, geht die volle Kennung mit (en-GB statt en), sonst nur die Sprache.
     */
    /** Die Sprache fuer den Server (Parameter lang), siehe [apiLanguage]. */
    fun sprache(): String = apiLanguage()

    private fun apiLanguage(): String {
        val appLanguage = Texte.t(Res.string.api_language)
        val device = Locale.getDefault()

        return if (device.language == appLanguage) device.toLanguageTag() else appLanguage
    }

    private fun apiRoute(action: String, tree: String?): String =
        "/module/$module/$action" + if (tree != null) "/$tree" else ""

    /**
     * Fuer POSTs: KEINE stille Wiederholung. OkHttp wiederholt sonst eine Anfrage, deren Verbindung nach dem Senden
     * abbrach - hat der Server sie schon verarbeitet, entstuende das Ereignis doppelt. Teilt die Cookies mit http, aber
     * nicht die Verbindungen: Ohne Wiederholung scheitert eine Anfrage auf einer ruhenden Verbindung, die der Server schon
     * geschlossen hat ("unexpected end of stream", Issue 66) - viele Webserver schliessen nach wenigen Sekunden Pause.
     * Darum geht jede Aenderung ueber eine frische Verbindung, die danach nicht aufgehoben wird.
     */
    private val writeHttp: OkHttpClient = http.newBuilder()
        .retryOnConnectionFailure(false)
        .connectionPool(okhttp3.ConnectionPool(0, 1, TimeUnit.SECONDS))
        .build()

    private suspend fun <T> get(
        action: String, tree: String?, params: Map<String, String>, deserializer: DeserializationStrategy<T>, client: OkHttpClient = http,
    ): T {
        if (action != "Info") sitzungPruefen()
        val request = Request.Builder().url(url(apiRoute(action, tree), params)).build()

        return decode(execute(request, client), deserializer)
    }

    /** Wie get(), aber fuer eine beliebige webtrees-Route statt einer Aktion von api4webtrees. */
    private suspend fun <T> getRoute(route: String, params: Map<String, String>, deserializer: DeserializationStrategy<T>): T {
        val request = Request.Builder().url(url(route, params)).build()

        return decode(execute(request), deserializer)
    }

    private suspend fun post(action: String, tree: String, params: Map<String, String>, body: RequestBody): WriteResult =
        post(action, tree, params, body, WriteResult.serializer())

    private suspend fun <T> post(action: String, tree: String?, params: Map<String, String>, body: RequestBody, deserializer: DeserializationStrategy<T>): T =
        postUrl(url(apiRoute(action, tree), params), body, deserializer)

    /** POST an eine beliebige webtrees-Route (Modul Sammlungen) - dieselbe CSRF-Behandlung wie bei api4webtrees. */
    private suspend fun <T> postRoute(route: String, body: RequestBody, deserializer: DeserializationStrategy<T>): T =
        postUrl(url(route, emptyMap()), body, deserializer)

    private suspend fun <T> postUrl(target: HttpUrl, body: RequestBody, deserializer: DeserializationStrategy<T>): T {
        if (pruefungLaeuft.get().not() && geraetSperre.isLocked.not()) sitzungPruefen()
        suspend fun attempt(): T {
            val request = Request.Builder()
                .url(target)
                .header("X-CSRF-TOKEN", csrf)
                .post(body)
                .build()

            val response = try {
                execute(request, writeHttp)
            } catch (e: IOException) {
                // Verbindung kam gar nicht zustande: nichts gesendet, normaler Fehler. Sonst: Ausgang unbekannt.
                if (e is ConnectException || e is UnknownHostException || e is KlartextException) throw e else throw WriteInterruptedException(e)
            }

            return decode(response, deserializer)
        }

        if (csrf.isEmpty()) info()
        return try {
            attempt()
        } catch (e: NotJsonException) {
            // Abgelaufenes CSRF-Token: webtrees leitet um, ohne die Aenderung auszufuehren (CheckCsrf) - Token
            // erneuern, einmal wiederholen. Ohne Umleitung lief die Anfrage dagegen bis zum Modul durch: nicht wiederholen.
            if (!e.umgeleitet) throw WriteUnclearException(e.httpStatus, e.serverText, e.url, e.serverSeite)
            info()
            try {
                attempt()
            } catch (e2: NotJsonException) {
                if (e2.umgeleitet) throw e2 else throw WriteUnclearException(e2.httpStatus, e2.serverText, e2.url, e2.serverSeite)
            }
        }
    }

    private suspend fun execute(request: Request, client: OkHttpClient = http): Pair<Int, String> = withContext(Dispatchers.IO) {
        // 429 "Too Many Requests" (Issue 91): ein vorgeschalteter Cache oder Anbieter begrenzt die Anfragen je Zeit und
        // hat diese abgewiesen, bevor webtrees sie sah. Lesende Anfragen warten und kommen noch einmal (RFC 6585,
        // Abschnitt 4: Retry-After, sonst 1, 2, 4 Sekunden); Aenderungen wiederholt das Programm nie von selbst.
        var versuch = 0
        var ergebnis: Pair<Int, String>? = null
        while (ergebnis == null) {
            var warten = 0L
            ergebnis = einmal(request, client) { retryAfter ->
                (request.method == "GET" && versuch < ZU_VIELE_WIEDERHOLUNGEN).also { if (it) warten = wartezeitBei429(retryAfter, versuch) }
            }
            if (ergebnis == null) { versuch++; kotlinx.coroutines.delay(warten) }
        }
        ergebnis
    }

    /** Eine Anfrage; null, wenn der Server mit 429 antwortet und [nochmal] (bekommt Retry-After) eine Wiederholung will. */
    private fun einmal(request: Request, client: OkHttpClient, nochmal: (String?) -> Boolean): Pair<Int, String>? =
        client.newCall(request).execute().use { response ->
            if (response.code == 429 && nochmal(response.header("Retry-After"))) return null
            val type = response.header("Content-Type").orEmpty()
            val text = response.body?.string().orEmpty()

            // webtrees selbst antwortet nie mit 401/407 - das tut eine vorgeschaltete Anmeldung (SSO, Basic-Auth, Proxy).
            // 401 trotz mitgeschickter Zugangsdaten: der Verzeichnisschutz hat sie abgelehnt.
            if (response.code == 401 || response.code == 407) {
                throw LoginWallException(response.code, zugangsdatenAbgelehnt = response.code == 401 && basicAuth != null)
            }

            if (!type.contains("json")) {
                // Umleitung auf einen anderen Host und dort kein JSON: die Anmeldeseite eines SSO-Dienstes.
                // (example.org -> www.example.org mit JSON-Antwort ist dagegen in Ordnung und kommt hier nicht an.)
                val finalHost = response.request.url.host
                if (!finalHost.equals(request.url.host, ignoreCase = true)) throw LoginWallException(response.code, finalHost)
                throw NotJsonException(
                    response.code, umgeleitet = response.priorResponse != null, serverText = Fehlerseite.kern(text),
                    url = request.url.toString(), serverSeite = Fehlerseite.klartext(text),
                )
            }

            response.code to text
        }

    private fun <T> decode(response: Pair<Int, String>, deserializer: DeserializationStrategy<T>): T {
        val element = json.parseToJsonElement(response.second)

        if (element is JsonObject && element["ok"]?.jsonPrimitive?.booleanOrNull == false) {
            throw ApiException(
                element["error"]?.jsonPrimitive?.contentOrNull ?: "unknown",
                element["status"]?.jsonPrimitive?.intOrNull,
                element,
            )
        }

        return json.decodeFromJsonElement(deserializer, element)
    }

    private fun <T> jsonBody(serializer: SerializationStrategy<T>, value: T): RequestBody =
        json.encodeToString(serializer, value).toRequestBody("application/json".toMediaType())

    /** Der PHP-Server fuer den Stammbaum auf diesem PC (nur am Desktop gesetzt). */
    interface LokalerDienst {
        /** Ist [host]:[port] der laufende lokale Server? */
        fun betrifft(host: String, port: Int): Boolean
        /** Server neu starten; der Port, unter dem er danach antwortet (moeglichst derselbe), oder null. */
        fun neustarten(): Int?
        /** Eine Zeile fuer wtwin.log. */
        fun protokoll(text: String) {}
        /**
         * Der ganze Baum als JSON-Seiten der Route Export, ohne den Server gelesen (Issue 78: unter Windows brach der
         * seitenweise Abruf ueber den eingebauten PHP-Server ab). Jede Seite geht einzeln an [seite] - der ganze Text
         * eines grossen Baums (ueber 100.000 Personen: mehrere hundert MB) steht nie auf einmal im Speicher.
         * false: nicht moeglich, dann wie sonst ueber HTTP.
         */
        fun ganzerBaum(tree: String, sprache: String, fortschritt: (geladen: Int, alle: Int) -> Unit, seite: (String) -> Unit): Boolean = false
    }

    /** Laeuft dieser Client gegen den Stammbaum auf diesem PC, liest [LokalerDienst.ganzerBaum] den Baum direkt. */
    internal fun ganzerBaumLokal(tree: String, fortschritt: (geladen: Int, alle: Int) -> Unit, seite: (String) -> Unit): Boolean =
        istLokal() && lokal?.ganzerBaum(tree, apiLanguage(), fortschritt, seite) == true

    companion object {
        /** So oft wartet eine lesende Anfrage nach 429 und kommt noch einmal. */
        internal const val ZU_VIELE_WIEDERHOLUNGEN = 3

        /** Gesamtgrenze in Sekunden fuer das Verbinden und Anmelden, siehe verbindenHttp. */
        internal const val VERBINDEN_GRENZE_S = 30L

        /** Wartezeit in ms nach 429: Retry-After in Sekunden (hoechstens 20), sonst 1, 2, 4 Sekunden. */
        internal fun wartezeitBei429(retryAfter: String?, versuch: Int): Long =
            retryAfter?.trim()?.toLongOrNull()?.coerceIn(1, 20)?.times(1000) ?: (1000L shl versuch.coerceIn(0, 4))

        /** Stammbaum auf diesem PC: setzt der Desktop beim Start (LokalBetrieb), sonst null. */
        @Volatile var lokal: LokalerDienst? = null
        private const val DEVICE_TOKEN = "deviceToken"
        private const val DEVICE_SERVER = "deviceServer"
        private const val DEVICE_AT = "deviceAt"
        private const val ERNEUERN_NACH = 7L * 24 * 60 * 60 * 1000
        private const val PAUSE_PRUEFEN = 20L * 60 * 1000
        private val lokalSperre = java.util.concurrent.Semaphore(2, true)

        /** Modul ab 1.3.0 (Ordner api4webtrees) */
        const val MODULE = "_api4webtrees_"

        /** Modul bis 1.2 (Ordner webtreesand-api) */
        const val LEGACY_MODULE = "_webtreesand-api_"

        /** Unverschluesselte Adresse (http://)? Erlaubt nur im Heimnetz, siehe [Heimnetz]. */
        fun isCleartext(input: String): Boolean = input.trim().startsWith("http://", ignoreCase = true)

        /** Unverschluesselt und im Heimnetz (Name, Literal oder privat aufgeloest)? Blockiert (DNS) - nicht auf dem Hauptthread. */
        fun cleartextHome(input: String): Boolean =
            isCleartext(input) && normalizeBaseUrl(input).toHttpUrlOrNull()?.host?.let(Heimnetz::hostAufgeloest) == true

        /**
         * Sieht der Text aus der Zwischenablage wie eine webtrees-Adresse aus? Nur eine Zeile, die mit http:// oder
         * https:// beginnt, ohne Leerzeichen und nicht ueberlang - sonst null. Fuer "Adresse kopieren" auf der Seite
         * "App" (api4webtrees 1.9.3): wtWin/wtTux belegen damit das Adressfeld vor (26.09.2026).
         */
        fun adresseAusText(text: String?): String? {
            val t = text?.trim() ?: return null
            if (t.length > 300 || t.any { it.isWhitespace() }) return null
            if (!t.startsWith("http://", ignoreCase = true) && !t.startsWith("https://", ignoreCase = true)) return null
            val url = normalizeBaseUrl(t)
            return url.takeIf { it.toHttpUrlOrNull()?.host?.isNotEmpty() == true }
        }

        /** "example.org/webtrees/" -> "https://example.org/webtrees" */
        fun normalizeBaseUrl(input: String): String {
            var url = input.trim()

            if (url.isEmpty()) return ""

            url = when {
                url.startsWith("https://", ignoreCase = true) -> "https://" + url.drop(8)
                url.startsWith("http://", ignoreCase = true) -> "http://" + url.drop(7)
                else -> "https://$url"
            }

            // Wer die Adresse aus dem Browser kopiert, bringt oft index.php?route=... mit.
            url = url.substringBefore("/index.php").substringBefore('?')
            // Mit schoenen Adressen (rewrite_urls) haengt an einer Baumseite /tree/<Baum>/..., an der Anmeldung /login (Issue 91)
            url = url.substringBefore('#').replace(Regex("(?i)/(tree/[^/]+(/.*)?|login/?)$"), "")

            return url.trimEnd('/')
        }
    }
}
