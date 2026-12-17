package de.bgghome.webtrees.nativ.lokal

import de.bgghome.webtrees.nativ.DesktopPlattform
import de.bgghome.webtrees.nativ.api.WtClient
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * Stammbaum auf diesem PC (Stufe 4): haelt den PHP-Server fuer die Laufzeit von wtWin. Der Rest des Programms merkt
 * davon nichts - fuer ihn ist das ein webtrees unter http://127.0.0.1:<port>/, bei dem man schon angemeldet ist.
 */
object LokalBetrieb : WtClient.LokalerDienst {
    @Volatile private var server: LokalerServer? = null
    private var letzterNeustart = 0L

    override fun betrifft(host: String, port: Int): Boolean = host == "127.0.0.1" && port == server?.port

    /** Laeuft der Server nach einem Neustart unter einem anderen Port: neue Adresse fuer Einstellungen und Client. */
    @Volatile var beiNeuerAdresse: ((String) -> Unit)? = null

    /**
     * Antwortet der Server nicht mehr (abgestuerzt, haengt an einer Anfrage): beenden und moeglichst unter demselben Port
     * neu starten - die Anmeldung bleibt, die Sitzung liegt in webtrees/data. Unter Windows ist der alte Port kurz nach
     * dem Beenden oft noch belegt: bis zu 5 s warten, sonst einen neuen nehmen und Adresse und Zugang umstellen (der erste
     * Neustart lief sonst unbemerkt auf einem anderen Port, Issue 9). Mehrere Anfragen, die zugleich scheitern, loesen
     * nur einen Neustart aus. Ergebnis: der Port, unter dem der Server jetzt antwortet, oder null.
     */
    @Synchronized
    override fun neustarten(): Int? {
        val s = server ?: return null
        val jetzt = System.currentTimeMillis()
        if (jetzt - letzterNeustart < 10_000) return s.port.takeIf { s.laeuft }
        letzterNeustart = jetzt
        val alt = s.port
        LokalProtokoll.schreiben("Server antwortet nicht – Neustart (Port $alt)")
        s.beenden()
        val ende = System.currentTimeMillis() + 5_000
        while (!LokalerServer.frei(alt) && System.currentTimeMillis() < ende) Thread.sleep(200)
        return runCatching {
            s.starten(wunschPort = alt)
            if (s.port != alt) {
                LokalProtokoll.schreiben("Port $alt noch belegt – Server jetzt auf Port ${s.port}")
                LokalerZugang.laden()?.copy(port = s.port)?.sichern()
                beiNeuerAdresse?.invoke(s.adresse.trimEnd('/'))
            }
            s.port
        }.onFailure { LokalProtokoll.schreiben("Neustart gescheitert: ${it.message?.lineSequence()?.firstOrNull()}") }
            .getOrNull()
    }

    override fun protokoll(text: String) = LokalProtokoll.schreiben(text)

    /** webtrees-ZIP und api4webtrees-ZIP liegen im Paket unter resources/webtrees (desktop/build.gradle.kts). */
    private fun paketDatei(praefix: String, env: String): File? {
        System.getenv(env)?.takeIf { it.isNotBlank() }?.let { return File(it).takeIf(File::isFile) }
        val res = System.getProperty("compose.application.resources.dir") ?: return null
        return File(res, "webtrees").listFiles()?.filter { it.name.startsWith(praefix) && it.name.endsWith(".zip") }?.maxByOrNull { it.name }
    }
    private fun webtreesZip() = paketDatei("webtrees-", "WTAND_WEBTREES_ZIP")
    private fun apiZip() = paketDatei("api4webtrees-", "WTAND_API_ZIP")
    /** Modul Sammlungen (Archiv): mitgeliefert, damit Fotos und Dokumente nicht am Baum haengen muessen. */
    private fun sammlungenZip() = paketDatei("sammlungen-", "WTAND_SAMMLUNGEN_ZIP")
    /** Modul dna4webtrees: mitgeliefert, damit die DNA-Ansicht auch ohne Server geht. */
    private fun dnaZip() = paketDatei("dna4webtrees-", "WTAND_DNA_ZIP")

    /** Bringt dieses Paket alles mit, um einen Stammbaum auf dem PC anzulegen? */
    val verfuegbar: Boolean get() = mitgeliefertesPhp() != null && webtreesZip() != null

    /** Fuer "Ueber": die mitgelieferte webtrees-Version ("2.2.6"), oder null, wenn der Weg fehlt. */
    fun webtreesVersion(): String? =
        if (verfuegbar) webtreesZip()?.name?.removePrefix("webtrees-")?.removeSuffix(".zip") else null

    /** Fuer "Ueber", wenn der Weg fehlt: was im Paket nicht gefunden wurde und wo gesucht wurde. */
    fun fehlt(): String = listOfNotNull(
        "PHP".takeIf { runCatching { mitgeliefertesPhp() }.getOrNull() == null },
        "webtrees".takeIf { webtreesZip() == null },
    ).joinToString() + " – " + (System.getProperty("compose.application.resources.dir") ?: "-")

    /** Das Protokoll, auf das eine Fehlermeldung verweist. */
    val protokoll: String get() = LokalOrte.protokoll.absolutePath +
        (if (LokalOrte.importProtokoll.isFile) " (+ ${LokalOrte.importProtokoll.name})" else "")

    fun istLokal(baseUrl: String): Boolean = baseUrl.startsWith("http://127.0.0.1:")

    /**
     * "Neuen Stammbaum auf diesem PC anlegen", mit [gedcom] aus einer GEDCOM-Datei - blockiert (Auspacken, Datenbank anlegen), also nicht auf dem
     * Hauptthread. Danach zeigt [LokalerZugang] auf den laufenden Server; anmelden macht der Aufrufer.
     */
    fun anlegen(titel: String, gedcom: File? = null, neu: Boolean = false, schritt: (String) -> Unit): Pair<String, LokalerZugang> {
        server?.beenden()
        val (s, z) = einrichtung().einrichten(titel, gedcom, neu = neu, schritt = schritt)
        server = s
        return s.adresse to z
    }

    private fun einrichtung(): LokaleEinrichtung {
        val php = checkNotNull(mitgeliefertesPhp()) { "PHP fehlt im Paket" }
        val zip = checkNotNull(webtreesZip()) { "webtrees fehlt im Paket" }
        return LokaleEinrichtung(php, zip, apiZip(), sammlungenZip(), dnaZip())
    }

    /** Die Baeume auf diesem PC (Datei › Stammbaum auf diesem PC › Stammbäume verwalten). Blockiert kurz. */
    fun baeume(): List<LokalerBaum> = einrichtung().baeumeListe()

    fun umbenennen(name: String, titel: String) = einrichtung().baumTitel(name, titel)

    /**
     * Baum loeschen - nie den letzten. War es der gemerkte, zeigt der Zugang danach auf den groessten der uebrigen,
     * der auch Standard in webtrees wird. Liefert den Namen, der jetzt gemerkt ist.
     */
    fun loeschen(name: String): String {
        val e = einrichtung()
        val zugang = checkNotNull(LokalerZugang.laden()) { "Kein Stammbaum auf diesem PC" }
        val uebrig = e.baeumeListe().filter { it.name != name }
        check(uebrig.isNotEmpty()) { "Der letzte Stammbaum kann nicht gelöscht werden" }
        e.baumLoeschen(name, zugang.benutzer)
        return nachAufraeumen(e, zugang, uebrig)
    }

    /**
     * Stammbaum und Archiv als ZIP sichern: eine stimmige Kopie der Datenbank (Baeume, Nutzer, Sammlungen des Moduls),
     * data/config.ini.php und der ganze Medienordner data/media - auch die freien Bestaende, die eine GEDZIP-Datei nicht
     * mitnaehme. Zurueckholen: den Ordner data aus dem ZIP in den webtrees-Ordner legen. Blockiert; [schritt] meldet Dateien.
     */
    fun sichern(ziel: File, schritt: (String) -> Unit = {}) {
        val db = File(LokalOrte.basis, "sicherung.sqlite")
        val teil = File(ziel.absoluteFile.parentFile, ziel.name + ".teil")
        try {
            einrichtung().datenbankKopie(db)
            val data = File(LokalOrte.webtrees, "data")
            val medien = File(data, "media")
            java.util.zip.ZipOutputStream(teil.outputStream().buffered()).use { zip ->
                fun eintrag(name: String, datei: File) {
                    zip.putNextEntry(java.util.zip.ZipEntry(name).apply { time = datei.lastModified() })
                    datei.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
                eintrag("data/webtrees.sqlite", db)
                File(data, "config.ini.php").takeIf { it.isFile }?.let { eintrag("data/config.ini.php", it) }
                if (medien.isDirectory) medien.walkTopDown().filter { it.isFile }.forEach { f ->
                    schritt(f.name)
                    eintrag("data/media/" + f.relativeTo(medien).invariantSeparatorsPath, f)
                }
            }
            ziel.delete()
            check(teil.renameTo(ziel)) { "Sicherung ließ sich nicht nach $ziel schreiben" }
        } finally {
            db.delete(); teil.delete()
        }
    }

    /** Den ganzen Baum fuer Pruefung, Listen und Statistik ohne den Server lesen (siehe LokaleEinrichtung.baumLesen). */
    override fun ganzerBaum(tree: String, sprache: String, fortschritt: (Int, Int) -> Unit, seite: (String) -> Unit): Boolean {
        val s = server ?: return false
        if (!verfuegbar) return false
        einrichtung().baumLesen(LokalerZugang.laden()?.benutzer.orEmpty(), tree, s.adresse, sprache, fortschritt, seite)
        return true
    }

    /** Datei › Bilder suchen: fehlende Bilddateien des Baums aus [ordner] uebernehmen (siehe LokaleEinrichtung.bilderSuchen). */
    fun bilderSuchen(baum: String, ordner: File): Pair<Int, Int> =
        einrichtung().bilderSuchen(LokalerZugang.laden()?.benutzer.orEmpty(), baum, ordner)

    /** Datei › Als GEDCOM speichern: ueber die webtrees-Kommandozeile statt den Server (siehe LokaleEinrichtung.gedcomExport). */
    fun gedcomExport(baum: String, gedzip: Boolean, ziel: File) = einrichtung().gedcomExport(baum, gedzip, ziel)

    /** Zugang und webtrees-Standard auf einen vorhandenen Baum richten, falls der gemerkte weg ist. */
    private fun nachAufraeumen(e: LokaleEinrichtung, zugang: LokalerZugang, uebrig: List<LokalerBaum>): String {
        if (uebrig.isEmpty() || uebrig.any { it.name == zugang.baum }) return zugang.baum
        val ziel = uebrig.maxBy { it.personen }.name
        (LokalerZugang.laden() ?: zugang).copy(baum = ziel).sichern()
        runCatching { e.standardBaum(ziel) }
        return ziel
    }

    /**
     * Beim Programmstart, vor dem ersten Blick auf den Server: war zuletzt der Stammbaum auf diesem PC gewaehlt,
     * PHP starten und still anmelden. Scheitert das, bleibt es beim normalen Weg (Startbildschirm mit Fehler).
     */
    fun beimStart(plattform: DesktopPlattform) {
        val settings = plattform.settings
        if (!istLokal(settings.baseUrl)) return
        val zugang = LokalerZugang.laden() ?: return
        val php = mitgeliefertesPhp() ?: return
        runCatching {
            // Neue Programmversion, neue Module: vor dem Start auffrischen (nur wenn sich das Paket geaendert hat)
            LokaleEinrichtung.moduleAuffrischen(LokalOrte.webtrees, apiZip(), sammlungenZip(), dnaZip = dnaZip())
            val s = LokalerServer(php).also { server = it }
            s.starten(wunschPort = zugang.port)
            LokalProtokoll.schreiben("Start: Server bereit auf Port ${s.port}")
            if (s.port != zugang.port) zugang.copy(port = s.port).sichern()
            // Leere Reste alter Importversuche weg; zeigte die Merkung auf so einen, den Baum mit den Daten oeffnen
            runCatching {
                val e = einrichtung()
                val vorher = settings.tree
                val uebrig = e.aufraeumen(zugang.benutzer, zugang.baum)
                val gemerkt = nachAufraeumen(e, zugang, uebrig)
                if (vorher.isNotEmpty() && uebrig.none { it.name == vorher }) settings.tree = gemerkt
            }.onFailure { System.err.println("Lokaler Stammbaum, Aufräumen: ${it.message}") }
            settings.baseUrl = s.adresse.trimEnd('/')
            plattform.client.baseUrl = settings.baseUrl
            runBlocking { plattform.client.login(zugang.benutzer, zugang.passwort) }
            settings.userName = zugang.benutzer
            LokalProtokoll.schreiben("Start: angemeldet")
        }.onFailure {
            System.err.println("Lokaler Stammbaum: ${it.message}")
            LokalProtokoll.schreiben("Start gescheitert: $it")
        }
    }

    fun beenden() {
        server?.beenden()
        server = null
    }
}
