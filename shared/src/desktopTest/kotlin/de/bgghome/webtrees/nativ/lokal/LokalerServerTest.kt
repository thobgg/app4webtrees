package de.bgghome.webtrees.nativ.lokal

import de.bgghome.webtrees.nativ.api.exportTree
import de.bgghome.webtrees.nativ.api.hat
import java.io.File
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URI
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Der lokale webtrees-Server (Stufe 4). Braucht ein PHP (WTAND_PHP oder /usr/bin/php) und die webtrees-ZIP
 * (WTAND_WEBTREES_ZIP); fehlt eins, wird still uebersprungen. Kern ist die Sperre fuer data/.
 */
class LokalerServerTest {
    private val php = (System.getenv("WTAND_PHP") ?: "/usr/bin/php").let(::File)
    private val zip = System.getenv("WTAND_WEBTREES_ZIP")?.let(::File)
    private val basis = createTempDirectory("wtlokal").toFile()
    private var server: LokalerServer? = null

    @AfterTest fun aufraeumen() {
        server?.beenden()
        basis.deleteRecursively()
        System.clearProperty("wtand.lokal")
    }

    /** Roh ueber den Socket, damit Pfade wie /DATA./ unveraendert beim Server ankommen. */
    private fun status(port: Int, pfad: String): Int = Socket("127.0.0.1", port).use { s ->
        s.getOutputStream().write("GET $pfad HTTP/1.0\r\nHost: 127.0.0.1\r\n\r\n".toByteArray())
        s.getInputStream().bufferedReader().readLine().split(' ')[1].toInt()
    }

    @Test fun sperrtDatenordner() {
        if (!php.canExecute() || zip?.isFile != true) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        LokalerServer.entpacken(zip, LokalOrte.webtrees)
        // So liegen Datenbank und Einstellungen nach der Einrichtung.
        File(LokalOrte.webtrees, "data/webtrees.sqlite").writeText("GEHEIM")
        File(LokalOrte.webtrees, "data/geheim.ini.php").writeText("; GEHEIM")

        val s = LokalerServer(php).also { server = it }
        s.starten()
        val p = s.port
        assertEquals(200, status(p, "/public/css/webtrees.min.css"))
        for (pfad in listOf(
            "/data/webtrees.sqlite", "/data/geheim.ini.php", "/DATA/webtrees.sqlite", "/data./webtrees.sqlite",
            "/data%20/webtrees.sqlite", "/Data%2Fwebtrees.sqlite", "/public/../data/webtrees.sqlite", "/data/",
            "/data/.htaccess", "/vendor/tecnickcom/tcpdf/tools/tcpdf_addfont.php",
            "/index.php/../data/webtrees.sqlite", "/.htaccess",
        )) {
            assertEquals(403, status(p, pfad), pfad)
        }
        // Die Startseite laeuft ueber index.php (ohne config: Weiterleitung oder Einrichtungsassistent).
        val c = URI("${s.adresse}index.php").toURL().openConnection() as HttpURLConnection
        c.instanceFollowRedirects = false
        assertTrue(c.responseCode in listOf(200, 302), "index.php liefert ${c.responseCode}")
        val body = runCatching { c.inputStream.bufferedReader().readText() }.getOrDefault("")
        assertTrue("GEHEIM" !in body)

        s.beenden()
        assertTrue(!s.laeuft)
    }
}

/** Ganze Einrichtung wie beim Klick auf "Neuen Stammbaum anlegen" - danach meldet sich der WtClient an. */
class LokaleEinrichtungTest {
    private val php = (System.getenv("WTAND_PHP") ?: "/usr/bin/php").let(::File)
    private val zip = System.getenv("WTAND_WEBTREES_ZIP")?.let(::File)
    private val api = System.getenv("WTAND_API_ZIP")?.let(::File)
    private val sammlungen = System.getenv("WTAND_SAMMLUNGEN_ZIP")?.let(::File)
    private val basis = createTempDirectory("wtlokal").toFile()

    @Test fun einrichtenUndAnmelden() {
        if (!php.canExecute() || zip?.isFile != true) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        try {
            val schritte = mutableListOf<String>()
            val (server, zugang) = LokaleEinrichtung(php, zip, api, sammlungen).einrichten("Familie Test") { schritte += it }
            try {
                assertTrue(LokalOrte.eingerichtet, schritte.toString())
                // Startperson in der Sprache der Einrichtung, ohne die englische Notiz der Kommandozeile
                val x1 = ProcessBuilder(
                    php.absolutePath, "-r",
                    // ohne doppelte Anfuehrungszeichen: Java unter Windows reicht sie nicht unveraendert an PHP weiter
                    "\$d=new PDO('sqlite:data/webtrees.sqlite');\$s=\$d->prepare('SELECT i_gedcom FROM wt_individuals WHERE i_id=?');\$s->execute([\$argv[1]]);echo \$s->fetchColumn();",
                    "X1",
                ).directory(LokalOrte.webtrees).redirectErrorStream(true).start().inputStream.bufferedReader().readText()
                assertTrue("1 NAME Karl /MUSTERMANN/" in x1 && "NOTE" !in x1, x1)
                assertTrue(LokaleEinrichtung.istPlatzhalter(x1), x1)
                // Modul Sammlungen (Archiv) liegt neben api4webtrees und ist eingeschaltet: die Archiv-Uebersicht antwortet
                if (sammlungen != null) assertTrue(File(LokalOrte.webtrees, "modules_v4/sammlungen/module.php").isFile, "Sammlungen fehlt")
                // Merkdatei traegt die ZIP-Namen; ein aelterer Stand loest beim naechsten Start das Auffrischen aus
                val marke = File(LokalOrte.webtrees, "modules_v4/.wtwin-paket")
                assertTrue(marke.isFile && marke.readText().contains(api?.name ?: "api4webtrees"), "Merkdatei fehlt")
                marke.writeText("alt")
                LokaleEinrichtung.moduleAuffrischen(LokalOrte.webtrees, api, sammlungen)
                assertTrue(marke.readText().contains(api?.name ?: "api4webtrees"), "Auffrischen hat die Merkdatei nicht erneuert")
                val client = de.bgghome.webtrees.nativ.api.WtClient(
                    SpeicherAblage(), SpeicherAblage(),
                    userAgent = "test",
                )
                client.baseUrl = server.adresse
                val info = kotlinx.coroutines.runBlocking { client.login(zugang.benutzer, zugang.passwort) }
                println("Info: $info")
                assertTrue(info.user.loggedIn && info.user.isAdmin, info.toString())
                assertTrue(info.trees.single().autoAccept, info.toString())
                if (sammlungen != null) {
                    val archiv = kotlinx.coroutines.runBlocking { client.archive(info.trees.single().name) }
                    println("Archiv: api=${archiv.api} darfHochladen=${archiv.darfHochladen}")
                    assertTrue(archiv.api >= 1, "Archiv-Route antwortet nicht: $archiv")
                }
                // GEDCOM-Text zum Ansehen (ab API-Stufe 60): am eigenen PC ist der Nutzer Verwalter und darf ihn sehen
                if (info.hat(de.bgghome.webtrees.nativ.api.API_GEDCOM)) {
                    assertTrue(info.trees.single().showGedcom, info.toString())
                    val satz = kotlinx.coroutines.runBlocking { client.gedcomText(info.trees.single().name, "X1") }
                    println("Gedcom: ${satz.type} ${satz.name}")
                    assertEquals("INDI", satz.type)
                    assertTrue(satz.gedcom.startsWith("0 @X1@ INDI") && "1 NAME Karl /MUSTERMANN/" in satz.gedcom, satz.gedcom)
                }
                // Zweiter Lauf (Neustart): nichts neu anlegen, derselbe Zugang.
                server.beenden()
                val (s2, z2) = LokaleEinrichtung(php, zip, api).einrichten("Familie Test")
                assertEquals(zugang.passwort, z2.passwort)
                assertEquals(server.port, s2.port)
                s2.beenden()
            } finally { server.beenden() }
        } finally {
            basis.deleteRecursively()
            System.clearProperty("wtand.lokal")
        }
    }

    /** Als GEDCOM speichern ueber die Kommandozeile (Issue 90): dieselben Datensaetze wie der Export ueber den Server. */
    @Test fun gedcomExportOhneServer() {
        val ged = File("../testdaten/falkenrath-1.3.ged").takeIf { it.isFile } ?: File("testdaten/falkenrath-1.3.ged")
        if (!php.canExecute() || zip?.isFile != true || !ged.isFile) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        val (server, zugang) = LokaleEinrichtung(php, zip, api).einrichten("falkenrath", ged)
        try {
            val ziel = File(basis, "export.ged")
            LokaleEinrichtung(php, zip, api).gedcomExport(zugang.baum, false, ziel)
            val client = de.bgghome.webtrees.nativ.api.WtClient(SpeicherAblage(), SpeicherAblage(), userAgent = "test")
            client.baseUrl = server.adresse
            val web = kotlinx.coroutines.runBlocking { client.login(zugang.benutzer, zugang.passwort); client.exportGedcom(zugang.baum) }.decodeToString()
            fun saetze(s: String) = s.lines().filter { it.startsWith("0 @") }.map { it.trim() }.sorted()
            assertTrue(saetze(web).size > 400)
            assertEquals(saetze(web), saetze(ziel.readText()))
            assertTrue(File(basis, "export.ged").length() > 100_000)
            assertTrue(!File(LokalOrte.webtrees, zugang.baum + ".ged").exists(), "Zwischendatei bleibt liegen")
        } finally { server.beenden() }
    }

    /**
     * Der ganze Baum seitenweise ueber den lokalen Server, wie ihn Pruefung, Listen und der Geschlechtsvorschlag laden
     * (Issue 78, 80) - mehrmals hintereinander, weil der Abbruch unter Windows nur ab und zu kam.
     */
    @Test fun ganzerBaumUeberDenLokalenServer() {
        val ged = File("../testdaten/falkenrath-1.3.ged").takeIf { it.isFile } ?: File("testdaten/falkenrath-1.3.ged")
        if (!php.canExecute() || zip?.isFile != true || !ged.isFile) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        val (server, zugang) = LokaleEinrichtung(php, zip, api).einrichten("falkenrath", ged)
        try {
            val client = de.bgghome.webtrees.nativ.api.WtClient(SpeicherAblage(), SpeicherAblage(), userAgent = "test")
            client.baseUrl = server.adresse
            kotlinx.coroutines.runBlocking {
                client.login(zugang.benutzer, zugang.passwort)
                repeat(5) { runde ->
                    val b = runCatching { client.exportTree(zugang.baum) }
                    assertTrue(b.isSuccess, "Runde ${runde + 1}: ${b.exceptionOrNull()}")
                    assertTrue(b.getOrThrow().individuals.size > 400)
                }
            }
        } finally { server.beenden() }
    }

    /**
     * Issue 78: der ganze Baum ohne den eingebauten Server (Skript baum-lesen.php) - dieselben Seiten wie ueber HTTP,
     * mit denselben Kennungen der Fakten (die Pruefung bearbeitet darueber).
     */
    @Test fun ganzerBaumOhneServer() {
        val ged = File("../testdaten/falkenrath-1.3.ged").takeIf { it.isFile } ?: File("testdaten/falkenrath-1.3.ged")
        if (!php.canExecute() || zip?.isFile != true || api?.isFile != true || !ged.isFile) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        val e = LokaleEinrichtung(php, zip, api)
        val (server, zugang) = e.einrichten("falkenrath", ged)
        try {
            val client = de.bgghome.webtrees.nativ.api.WtClient(SpeicherAblage(), SpeicherAblage(), userAgent = "test")
            client.baseUrl = server.adresse
            kotlinx.coroutines.runBlocking { client.login(zugang.benutzer, zugang.passwort) }
            // In zwei Sprachen: in der der Seite (Deutsch) und in einer anderen - unter Windows fiel "M" statt "Male" auf
            val alt = java.util.Locale.getDefault()
            var http = emptyList<de.bgghome.webtrees.nativ.api.ExportPage>()
            try {
                for ((sprache, maennlich) in listOf("de" to "männlich", "en-US" to "Male", "fr" to "Masculin")) {
                    java.util.Locale.setDefault(java.util.Locale.forLanguageTag(sprache))
                    val stufen = mutableListOf<Pair<Int, Int>>()
                    val seiten = mutableListOf<String>()
                    e.baumLesen(zugang.benutzer, zugang.baum, server.adresse, client.sprache(), { a, b -> stufen += a to b }) { seiten += it }
                    assertTrue(seiten.size >= 2, "Seiten: ${seiten.size}")
                    assertTrue(stufen.last().first == stufen.last().second && stufen.last().second > 400, stufen.toString())
                    val direkt = seiten.map { client.exportSeite(it) }
                    http = kotlinx.coroutines.runBlocking { (1..direkt.size).map { client.export(zugang.baum, it) } }
                    fun fakten(p: List<de.bgghome.webtrees.nativ.api.ExportPage>) =
                        p.flatMap { s -> s.individuals.flatMap { i -> i.facts.map { i.person.xref + ":" + it.id + ":" + it.tag + ":" + it.label + ":" + it.value } } }.sorted()
                    assertEquals(http.sumOf { it.individuals.size }, direkt.sumOf { it.individuals.size })
                    assertEquals(http.sumOf { it.families.size }, direkt.sumOf { it.families.size })
                    val fh = fakten(http); val fd = fakten(direkt)
                    assertEquals(fh, fd, "$sprache nur HTTP: " + (fh - fd.toSet()).take(4) + " / nur direkt: " + (fd - fh.toSet()).take(4))
                    assertTrue(client.sprache().startsWith(sprache.take(2)), "Sprache der App: " + client.sprache())
                    assertTrue(fd.any { it.endsWith(":$maennlich") }, "$sprache: " + fd.first { ":SEX:" in it })
                    assertEquals(http.first().lastChange, direkt.first().lastChange)
                    // Links und Bildadressen wie ueber HTTP
                    fun adressen(p: List<de.bgghome.webtrees.nativ.api.ExportPage>) =
                        p.flatMap { s -> s.individuals.flatMap { i -> listOf(i.person.url) + i.media.map { it.url + "|" + it.thumb } } }.sorted()
                    assertEquals(adressen(http), adressen(direkt))
                }
            } finally { java.util.Locale.setDefault(alt) }
            // Die App nimmt diesen Weg von selbst: der Server ist aus, der ganze Baum kommt trotzdem
            val adresse = server.adresse
            de.bgghome.webtrees.nativ.api.WtClient.lokal = object : de.bgghome.webtrees.nativ.api.WtClient.LokalerDienst {
                override fun betrifft(host: String, port: Int) = adresse == "http://$host:$port/"
                override fun neustarten(): Int? = null
                override fun ganzerBaum(tree: String, sprache: String, fortschritt: (Int, Int) -> Unit, seite: (String) -> Unit): Boolean {
                    e.baumLesen(zugang.benutzer, tree, adresse, sprache, fortschritt, seite)
                    return true
                }
            }
            server.beenden()
            val baum = kotlinx.coroutines.runBlocking { client.exportTree(zugang.baum) }
            assertEquals(http.sumOf { it.individuals.size }, baum.individuals.size)
            assertEquals(http.sumOf { it.families.size }, baum.families.size)
        } finally { de.bgghome.webtrees.nativ.api.WtClient.lokal = null; server.beenden() }
    }

    /**
     * Issue 87: GEDCOM aus einem anderen Programm mit Bildern. Volle Pfade werden um ihren gemeinsamen Anfang gekuerzt
     * (webtrees' "GEDCOM-Medienpfad"), Bilder am alten Pfad oder neben der GEDCOM-Datei kommen gleich mit, der Rest ueber
     * Datei > Bilder suchen aus einem Ordner - bei gleichem Dateinamen die Datei aus dem passenden Unterordner.
     */
    /** Die FamilySearch-Kennung (1 _FSFTID) einer eingelesenen Person kommt als Angabe bei der App an. */
    @Test fun familySearchKennungKommtAn() {
        if (!php.canExecute() || zip?.isFile != true || api?.isFile != true) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        val arbeit = createTempDirectory("wtfs").toFile()
        val ged = File(arbeit, "fs.ged").apply { writeText("0 HEAD\n1 SOUR Test\n1 GEDC\n2 VERS 5.5.1\n2 FORM LINEAGE-LINKED\n1 CHAR UTF-8\n" +
            "0 @I1@ INDI\n1 NAME Johannes /Muster/\n1 SEX M\n1 BIRT\n2 DATE 1744\n1 DEAT\n2 DATE 1802\n1 _FSFTID GMY1-31F\n0 TRLR\n") }
        val (server, zugang) = LokaleEinrichtung(php, zip, api).einrichten("Kennung FS", ged)
        try {
            val client = de.bgghome.webtrees.nativ.api.WtClient(SpeicherAblage(), SpeicherAblage(), userAgent = "test")
            client.baseUrl = server.adresse
            kotlinx.coroutines.runBlocking {
                client.login(zugang.benutzer, zugang.passwort)
                val x = client.individuals(zugang.baum, "", 1).data.first().xref
                assertEquals("GMY1-31F", de.bgghome.webtrees.nativ.desk.fsKennung(client.individual(zugang.baum, x)))
                // Fundstelle festhalten: Quelle nach Titel anlegen, die Adresse als Fundstelle am Ereignis - und sie kommt so zurueck
                val adresse = "https://www.familysearch.org/ark:/61903/1:1:ABCD-123?lang=de&x=1"
                val quelle = client.saveSource(zugang.baum, null, de.bgghome.webtrees.nativ.api.SourceRequest(title = "FamilySearch")).xref
                assertEquals(quelle, client.sources(zugang.baum).sources.single { it.title == "FamilySearch" }.xref)
                val geburt = client.individual(zugang.baum, x).facts.first { it.tag == "BIRT" }
                client.citation(zugang.baum, x, de.bgghome.webtrees.nativ.api.CitationRequest(factId = geburt.id, source = quelle, page = adresse))
                val verweis = client.individual(zugang.baum, x).facts.first { it.tag == "BIRT" }.sources.single()
                assertEquals(quelle, verweis.xref); assertEquals(adresse, verweis.page)
                // ... und an der Person allgemein
                client.citation(zugang.baum, x, de.bgghome.webtrees.nativ.api.CitationRequest(source = quelle, page = adresse))
                assertTrue(client.gedcomText(zugang.baum, x).toString().contains("1 SOUR @$quelle@"))
            }
        } finally { server.beenden(); arbeit.deleteRecursively() }
    }

    @Test fun bilderAusAnderemProgramm() {
        if (!php.canExecute() || zip?.isFile != true) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        val arbeit = createTempDirectory("wtbilder").toFile()
        fun kopf(rest: String) = "0 HEAD\n1 SOUR Test\n1 GEDC\n2 VERS 5.5.1\n2 FORM LINEAGE-LINKED\n1 CHAR UTF-8\n" +
            "0 @I1@ INDI\n1 NAME Anna /Muster/\n1 SEX F\n1 OBJE @M1@\n1 OBJE @M2@\n1 OBJE @M3@\n" + rest + "0 TRLR\n"
        val e = LokaleEinrichtung(php, zip, api)
        try {
            // 1. Volle Windows-Pfade, die es hier nicht gibt, und eine Internetadresse
            val fremd = File(arbeit, "fremd.ged").apply { writeText(kopf(
                "0 @M1@ OBJE\n1 FILE C:\\Ahnen\\Bilder\\Acte_Autre\\urkunde.jpg\n2 FORM jpg\n2 TITL Urkunde\n" +
                "0 @M2@ OBJE\n1 FILE C:\\Ahnen\\Bilder\\Photos\\anna.jpg\n2 FORM jpg\n" +
                "0 @M3@ OBJE\n1 FILE C:\\Ahnen\\Bilder\\Photos\\fehlt.jpg\n2 FORM jpg\n" +
                "0 @M4@ OBJE\n1 FILE https://example.org/bild.jpg\n2 FORM jpg\n")) }
            val (server, zugang) = e.einrichten("Bilder", fremd)
            val medien = File(LokalOrte.webtrees, "data/media")
            try {
                val ged = createTempDirectory("wtaus").toFile().resolve("aus.ged").also { e.gedcomExport(zugang.baum, false, it) }.readText()
                assertTrue("1 FILE Acte_Autre/urkunde.jpg" in ged && "1 FILE Photos/anna.jpg" in ged, ged)
                assertTrue("1 FILE https://example.org/bild.jpg" in ged, ged)
                assertTrue(!File(medien, "Acte_Autre/urkunde.jpg").exists())
                // Datei > Bilder suchen: Ordner mit anderer Gross-/Kleinschreibung und einer gleichnamigen Datei woanders
                val quelle = File(arbeit, "NAS").apply {
                    File(this, "Sonstiges").mkdirs(); File(this, "Sonstiges/urkunde.jpg").writeText("falsch")
                    File(this, "acte_autre").mkdirs(); File(this, "acte_autre/Urkunde.JPG").writeText("richtig")
                    File(this, "tief/Photos").mkdirs(); File(this, "tief/Photos/anna.jpg").writeText("anna")
                }
                assertEquals(2 to 1, e.bilderSuchen(zugang.benutzer, zugang.baum, quelle))
                assertEquals("richtig", File(medien, "Acte_Autre/urkunde.jpg").readText())
                assertEquals("anna", File(medien, "Photos/anna.jpg").readText())
                assertEquals("richtig", File(quelle, "acte_autre/Urkunde.JPG").readText(), "Original bleibt")
                // Noch einmal: nichts mehr zu holen, das fehlende bleibt gemeldet
                assertEquals(0 to 1, e.bilderSuchen(zugang.benutzer, zugang.baum, quelle))
            } finally { server.beenden() }

            // 2. Bilder, die da sind: voller Pfad auf diesem PC und Pfad neben der GEDCOM-Datei - kommen beim Einlesen mit
            val hier = File(arbeit, "hier").apply { mkdirs() }
            File(hier, "voll").mkdirs(); File(hier, "voll/garten.jpg").writeText("garten")
            File(hier, "bilder").mkdirs(); File(hier, "bilder/haus.jpg").writeText("haus")
            val eigen = File(hier, "eigen.ged").apply { writeText(kopf(
                "0 @M1@ OBJE\n1 FILE " + File(hier, "voll/garten.jpg").absolutePath + "\n2 FORM jpg\n" +
                "0 @M2@ OBJE\n1 FILE bilder/haus.jpg\n2 FORM jpg\n" +
                "0 @M3@ OBJE\n1 FILE bilder/nirgends.jpg\n2 FORM jpg\n")) }
            val (s2, z2) = e.einrichten("Bilder zwei", eigen)
            try {
                assertEquals("garten", File(medien, "garten.jpg").readText())
                assertEquals("haus", File(medien, "bilder/haus.jpg").readText())
                assertTrue("BILDER 2 1" in LokalOrte.importProtokoll.readText(), LokalOrte.importProtokoll.readText())
                assertTrue(z2.baum != zugang.baum)
            } finally { s2.beenden() }
        } finally { arbeit.deleteRecursively() }
    }

    /**
     * Issue 79: die Kennung eines Ereignisses haengt an seinem Inhalt. Nach dem Schreiben gilt eine neue; wer mit der
     * alten weiterschreibt, bekommt "fact-not-found" - darum laedt das Formular erst den frischen Stand.
     */
    /** Issue 126: Medien direkt am Ereignis (2 OBJE) lesen, anhaengen und loesen - ab api4webtrees Stufe 67. */
    @Test fun medienAmEreignis() {
        if (!php.canExecute() || zip?.isFile != true || api?.isFile != true) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        val hier = File(basis, "quelle126").apply { mkdirs() }
        File(hier, "bilder").mkdirs()
        File(hier, "bilder/taufe.jpg").writeText("taufe"); File(hier, "bilder/heirat.jpg").writeText("heirat"); File(hier, "bilder/foto.jpg").writeText("foto")
        val ged = File(hier, "medien.ged").apply { writeText(
            "0 HEAD\n1 SOUR Test\n1 GEDC\n2 VERS 5.5.1\n2 FORM LINEAGE-LINKED\n1 CHAR UTF-8\n" +
            "0 @I1@ INDI\n1 NAME Anna /Muster/\n1 SEX F\n1 BIRT\n2 DATE 1 MAR 1850\n1 BAPM\n2 DATE 3 MAR 1850\n2 OBJE @M1@\n1 OBJE @M3@\n1 FAMS @F1@\n" +
            "0 @I2@ INDI\n1 NAME Karl /Beispiel/\n1 SEX M\n1 FAMS @F1@\n" +
            "0 @F1@ FAM\n1 HUSB @I2@\n1 WIFE @I1@\n1 MARR\n2 DATE 5 MAY 1875\n2 OBJE @M2@\n" +
            "0 @M1@ OBJE\n1 FILE bilder/taufe.jpg\n2 FORM jpg\n2 TITL Taufeintrag\n" +
            "0 @M2@ OBJE\n1 FILE bilder/heirat.jpg\n2 FORM jpg\n2 TITL Heiratseintrag\n" +
            "0 @M3@ OBJE\n1 FILE bilder/foto.jpg\n2 FORM jpg\n2 TITL Foto\n0 TRLR\n") }
        val (server, zugang) = LokaleEinrichtung(php, zip, api).einrichten("Medien am Ereignis", ged)
        try {
            val client = de.bgghome.webtrees.nativ.api.WtClient(SpeicherAblage(), SpeicherAblage(), userAgent = "test")
            client.baseUrl = server.adresse
            kotlinx.coroutines.runBlocking {
                val info = client.login(zugang.benutzer, zugang.passwort)
                assertTrue(info.hat(de.bgghome.webtrees.nativ.api.API_FACT_MEDIA), "mitgeliefertes Modul unter Stufe 67: $info")
                val t = zugang.baum
                fun de.bgghome.webtrees.nativ.api.IndividualDetail.fakt(tag: String) = facts.first { it.tag == tag }
                // Lesen: das Bild der Taufe steht an der Taufe, nicht an der Geburt; das Foto bleibt an der Person
                val anna = client.individual(t, "I1")
                assertEquals(listOf("M1"), anna.fakt("BAPM").media.map { it.xref })
                assertEquals("Taufeintrag", anna.fakt("BAPM").media.single().title)
                assertTrue(anna.fakt("BIRT").media.isEmpty())
                assertEquals(listOf("M3"), anna.media.map { it.xref })
                // Familienereignis: an der Heirat, in der Familie wie in den Ereignissen der Person
                assertEquals(listOf("M2"), client.family(t, "F1").facts.first { it.tag == "MARR" }.media.map { it.xref })
                // Anhaengen: das Foto zusaetzlich an die Geburt - die Antwort nennt die neue Kennung des Ereignisses
                val geburt = anna.fakt("BIRT").id
                val r = client.linkMedia(t, "I1", "M3", geburt)
                val danach = client.individual(t, "I1")
                assertEquals(danach.fakt("BIRT").id, r.factId)
                assertTrue(r.factId != geburt, "Kennung blieb gleich")
                assertEquals(listOf("M3"), danach.fakt("BIRT").media.map { it.xref })
                assertEquals(listOf("M3"), danach.media.map { it.xref }, "die Verknuepfung an der Person bleibt")
                // Ereignis aendern: das Medium bleibt
                client.saveFact(t, "I1", de.bgghome.webtrees.nativ.api.FactRequest(factId = r.factId, place = "Testdorf, Testland"))
                val geaendert = client.individual(t, "I1").fakt("BIRT")
                assertEquals(listOf("M3"), geaendert.media.map { it.xref })
                // Loesen nur am Ereignis
                client.unlinkMedia(t, "I1", "M3", geaendert.id)
                val zuletzt = client.individual(t, "I1")
                assertTrue(zuletzt.fakt("BIRT").media.isEmpty())
                assertEquals(listOf("M3"), zuletzt.media.map { it.xref })
                assertEquals(listOf("M1"), zuletzt.fakt("BAPM").media.map { it.xref })
                // Hochladen direkt ans Ereignis: die Datei haengt am Tod der neu angelegten Zeile, nicht an der Person
                client.saveFact(t, "I1", de.bgghome.webtrees.nativ.api.FactRequest(tag = "DEAT", date = "2 FEB 1920"))
                val tod = client.individual(t, "I1").fakt("DEAT").id
                val png = java.util.Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==")
                val hoch = client.uploadMedia(t, "I1", png, "sterbeeintrag.png", "image/png", "Sterbeeintrag", factId = tod)
                val mitTod = client.individual(t, "I1")
                assertEquals(listOf(hoch.media), mitTod.fakt("DEAT").media.map { it.xref })
                assertEquals("Sterbeeintrag", mitTod.fakt("DEAT").media.single().title)
                assertEquals(listOf("M3"), mitTod.media.map { it.xref }, "die hochgeladene Datei haengt nur am Ereignis")
            }
        } finally { server.beenden() }
    }

    /** Issue 101: was die Quelle enthaelt (1 DATA) lesen, aendern, entfernen und beim Anlegen setzen - ab api4webtrees Stufe 68. */
    @Test fun inhaltDerQuelle() {
        if (!php.canExecute() || zip?.isFile != true || api?.isFile != true) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        val ged = File(basis, "quelle101.ged").apply { writeText(
            "0 HEAD\n1 SOUR Test\n1 GEDC\n2 VERS 5.5.1\n2 FORM LINEAGE-LINKED\n1 CHAR UTF-8\n" +
            "0 @I1@ INDI\n1 NAME Anna /Muster/\n1 SEX F\n1 SOUR @S1@\n" +
            "0 @S1@ SOUR\n1 TITL Kirchenbuch Winterbach\n1 DATA\n2 EVEN BAPM, MARR\n3 DATE FROM 1700 TO 1750\n3 PLAC Winterbach, Testland\n4 _GOV WINACH_W1234\n" +
            "2 EVEN BURI\n3 DATE FROM 1720 TO 1750\n3 PLAC Winterbach, Testland\n2 AGNC Pfarramt Winterbach\n2 NOTE Band 3 fehlt\n0 TRLR\n") }
        val (server, zugang) = LokaleEinrichtung(php, zip, api).einrichten("Inhalt der Quelle", ged)
        try {
            val client = de.bgghome.webtrees.nativ.api.WtClient(SpeicherAblage(), SpeicherAblage(), userAgent = "test")
            client.baseUrl = server.adresse
            kotlinx.coroutines.runBlocking {
                val info = client.login(zugang.benutzer, zugang.passwort)
                assertTrue(info.hat(de.bgghome.webtrees.nativ.api.API_SOURCE_DATA), "mitgeliefertes Modul unter Stufe 68: $info")
                val t = zugang.baum
                fun de.bgghome.webtrees.nativ.api.SourceData.eintraege() =
                    events.map { e -> de.bgghome.webtrees.nativ.api.SourceDataEventRequest(e.types.map { it.tag }, e.date?.gedcom.orEmpty(), e.place) }
                // Lesen
                val q = client.source(t, "S1")
                assertEquals(listOf(listOf("BAPM", "MARR"), listOf("BURI")), q.data.events.map { e -> e.types.map { it.tag } })
                assertEquals(listOf("FROM 1700 TO 1750", "FROM 1720 TO 1750"), q.data.events.map { it.date?.gedcom })
                assertTrue(q.data.events.all { e -> e.types.all { it.label.isNotBlank() && it.label != it.tag } && e.date!!.text.isNotBlank() }, "Beschriftungen fehlen: ${q.data}")
                assertEquals("Winterbach, Testland", q.data.events[0].place)
                assertEquals("Pfarramt Winterbach", q.data.agency)
                assertEquals(listOf("Band 3 fehlt"), q.data.notes)
                // Unveraendert gespeichert geht nichts an den Server
                assertEquals(null, de.bgghome.webtrees.nativ.api.quelleDatenAnfrage(q.data, q.data.eintraege(), q.data.agency))
                // Nur die Behoerde: die Eintraege bleiben, auch die Angabe unter dem Ort
                client.saveSource(t, "S1", de.bgghome.webtrees.nativ.api.SourceRequest(data = de.bgghome.webtrees.nativ.api.quelleDatenAnfrage(q.data, q.data.eintraege(), "Dekanat Winterbach")))
                val b = client.source(t, "S1")
                assertEquals("Dekanat Winterbach", b.data.agency); assertEquals(q.data.events, b.data.events); assertEquals("Kirchenbuch Winterbach", b.title)
                // Zeitraum des ersten Eintrags aendern, eine Art dazu, den zweiten Eintrag loeschen, einen neuen anhaengen
                val neu = listOf(b.data.eintraege()[0].copy(types = listOf("BAPM", "MARR", "CONF"), date = "FROM 1700 TO 1760"),
                    de.bgghome.webtrees.nativ.api.SourceDataEventRequest(listOf("DEAT"), "FROM 1800 TO 1850", "Neudorf, Testland"))
                client.saveSource(t, "S1", de.bgghome.webtrees.nativ.api.SourceRequest(data = de.bgghome.webtrees.nativ.api.quelleDatenAnfrage(b.data, neu, b.data.agency)))
                val c = client.source(t, "S1")
                assertEquals(neu, c.data.eintraege())
                assertEquals("Dekanat Winterbach", c.data.agency); assertEquals(listOf("Band 3 fehlt"), c.data.notes)
                if (info.hat(de.bgghome.webtrees.nativ.api.API_GEDCOM)) assertTrue("_GOV WINACH_W1234" in client.gedcomText(t, "S1").gedcom, "Angabe unter dem Ort ging verloren")
                // Alles entfernen: Eintraege und Behoerde weg, die Notiz bleibt
                client.saveSource(t, "S1", de.bgghome.webtrees.nativ.api.SourceRequest(data = de.bgghome.webtrees.nativ.api.quelleDatenAnfrage(c.data, emptyList(), "")))
                val d = client.source(t, "S1")
                assertTrue(d.data.events.isEmpty() && d.data.agency.isEmpty(), "nicht entfernt: ${d.data}")
                assertEquals(listOf("Band 3 fehlt"), d.data.notes)
                // Neue Quelle gleich mit Inhalt
                val x = client.saveSource(t, null, de.bgghome.webtrees.nativ.api.SourceRequest(title = "Standesamt Neudorf",
                    data = de.bgghome.webtrees.nativ.api.quelleDatenAnfrage(null, listOf(de.bgghome.webtrees.nativ.api.SourceDataEventRequest(listOf("BIRT"), "FROM 1876", "Neudorf, Testland")), "Standesamt Neudorf"))).xref
                val n = client.source(t, x)
                assertEquals(listOf(de.bgghome.webtrees.nativ.api.SourceDataEventRequest(listOf("BIRT"), "FROM 1876", "Neudorf, Testland")), n.data.eintraege())
                assertEquals("Standesamt Neudorf", n.data.agency)
            }
        } finally { server.beenden() }
    }

    /** Drehung speichern (ab api4webtrees Stufe 69): neue Datei im Medienordner, GET MediaObject nennt sie, das Bild steht im Uhrzeigersinn gedreht. */
    @Test fun drehungSpeichern() {
        if (!php.canExecute() || zip?.isFile != true || api?.isFile != true) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        val ged = File(basis, "drehen.ged").apply { writeText(
            "0 HEAD\n1 SOUR Test\n1 GEDC\n2 VERS 5.5.1\n2 FORM LINEAGE-LINKED\n1 CHAR UTF-8\n0 @I1@ INDI\n1 NAME Anna /Muster/\n1 SEX F\n0 TRLR\n") }
        val (server, zugang) = LokaleEinrichtung(php, zip, api).einrichten("Drehung", ged)
        try {
            val client = de.bgghome.webtrees.nativ.api.WtClient(SpeicherAblage(), SpeicherAblage(), userAgent = "test")
            client.baseUrl = server.adresse
            kotlinx.coroutines.runBlocking {
                val info = client.login(zugang.benutzer, zugang.passwort)
                assertTrue(info.hat(de.bgghome.webtrees.nativ.api.API_MEDIA_ROTATE), "mitgeliefertes Modul unter Stufe 69: $info")
                val t = zugang.baum
                // Querformat 30 x 20, die Ecke oben links rot - nach einer Vierteldrehung im Uhrzeigersinn liegt sie oben rechts
                val quer = java.awt.image.BufferedImage(30, 20, java.awt.image.BufferedImage.TYPE_INT_RGB).apply { setRGB(0, 0, 0xFF0000) }
                val png = java.io.ByteArrayOutputStream().also { javax.imageio.ImageIO.write(quer, "png", it) }.toByteArray()
                val m = client.uploadMedia(t, "I1", png, "quer.png", "image/png", "Quer").media!!
                val vorher = client.individual(t, "I1").media.single()
                val r = client.mediaRotate(t, m, 1)
                assertTrue(r.ok && r.file.isNotBlank() && r.file != vorher.path, "keine neue Datei: $r")
                val neu = client.mediaFiles(t, m).single()
                assertEquals(r.file, neu.path)
                assertTrue(neu.file != vorher.file && neu.thumb != vorher.thumb, "Adressen unveraendert: $neu")
                assertEquals(neu.path, client.individual(t, "I1").media.single().path)
                val bild = javax.imageio.ImageIO.read(File(LokalOrte.webtrees, "data/media/" + r.file))
                assertEquals(20 to 30, bild.width to bild.height)
                assertEquals(0xFF0000, bild.getRGB(19, 0) and 0xFFFFFF)
            }
        } finally { server.beenden() }
    }

    @Test fun kennungAendertSichMitDemInhalt() {
        if (!php.canExecute() || zip?.isFile != true || api?.isFile != true) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        val (server, zugang) = LokaleEinrichtung(php, zip, api).einrichten("Kennung")
        try {
            val client = de.bgghome.webtrees.nativ.api.WtClient(SpeicherAblage(), SpeicherAblage(), userAgent = "test")
            client.baseUrl = server.adresse
            kotlinx.coroutines.runBlocking {
                client.login(zugang.benutzer, zugang.passwort)
                val x = client.individuals(zugang.baum, "", 1).data.first().xref
                fun de.bgghome.webtrees.nativ.api.IndividualDetail.taufe() = facts.firstOrNull { it.tag == "CHR" }
                client.saveFact(zugang.baum, x, de.bgghome.webtrees.nativ.api.FactRequest(tag = "CHR", date = "22 NOV 1867"))
                val alt = client.individual(zugang.baum, x).taufe()!!.id
                client.saveFact(zugang.baum, x, de.bgghome.webtrees.nativ.api.FactRequest(factId = alt, place = "Testdorf, Testland"))
                val neu = client.individual(zugang.baum, x).taufe()!!.id
                assertTrue(alt != neu, "Kennung blieb gleich")
                val e = runCatching { client.saveFact(zugang.baum, x, de.bgghome.webtrees.nativ.api.FactRequest(factId = alt, date = "23 NOV 1867")) }.exceptionOrNull()
                assertTrue(e != null && "fact-not-found" in e.toString() + e.message, e.toString())
                client.saveFact(zugang.baum, x, de.bgghome.webtrees.nativ.api.FactRequest(factId = neu, date = "23 NOV 1867"))
                assertEquals(1, client.individual(zugang.baum, x).facts.count { it.tag == "CHR" })
                // Issue 100: frei benanntes Ereignis - der Name steht als Art, webtrees benennt die Zeile danach
                client.saveFact(zugang.baum, x, de.bgghome.webtrees.nativ.api.FactRequest(tag = "EVEN", type = "Ehedispens", date = "1 JUN 1847"))
                val frei = client.individual(zugang.baum, x).facts.first { it.tag == "EVEN" }
                assertEquals("Ehedispens", frei.label)
                assertEquals("Ehedispens", frei.type.trim())
                client.saveFact(zugang.baum, x, de.bgghome.webtrees.nativ.api.FactRequest(factId = frei.id, type = "Dispens"))
                assertEquals("Dispens", client.individual(zugang.baum, x).facts.first { it.tag == "EVEN" }.label)
            }
        } finally { server.beenden() }
    }

    /** Mitgeliefertes Modul dna4webtrees: eingeschaltet, die App findet es in der Modulliste, Linien und Reiter antworten. */
    @Test fun dnaImStammbaumAufDiesemPc() {
        val dna = System.getenv("WTAND_DNA_ZIP")?.let(::File)
        val ged = File("../testdaten/falkenrath-1.3.ged").takeIf { it.isFile } ?: File("testdaten/falkenrath-1.3.ged")
        if (!php.canExecute() || zip?.isFile != true || dna?.isFile != true || !ged.isFile) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        try {
            val (server, zugang) = LokaleEinrichtung(php, zip, api, dnaZip = dna).einrichten("falkenrath", ged)
            try {
                assertTrue(File(LokalOrte.webtrees, "modules_v4/dna4webtrees/module.php").isFile, "dna4webtrees fehlt")
                val client = de.bgghome.webtrees.nativ.api.WtClient(SpeicherAblage(), SpeicherAblage(), userAgent = "test")
                client.baseUrl = server.adresse
                kotlinx.coroutines.runBlocking {
                    val info = client.login(zugang.benutzer, zugang.passwort)
                    assertTrue(de.bgghome.webtrees.nativ.api.DNA_MODUL in info.trees.single().availableModules, info.trees.single().availableModules.toString())
                    // Falkenrath: I1 Jonas, Y-Linie ueber Vater und Grossvater
                    val y = client.dnaLinien(zugang.baum, "I1", de.bgghome.webtrees.nativ.api.DnaLinie.Y, false, 4)
                    assertTrue(y.generationsList.size >= 3, y.toString())
                    assertEquals(listOf(1L), y.generationsList[0].people.single().sosa)
                    client.dnaPerson(zugang.baum, "I1")
                    assertTrue(client.dnaModul().level >= 11)
                }
            } finally {
                server.beenden()
            }
        } finally {
            System.clearProperty("wtand.lokal")
        }
    }

    /** Umsteiger: Stammbaum aus einer GEDCOM-Datei; ein zweiter Import legt einen neuen Baum an statt zu ueberschreiben. */
    @Test fun ausGedcomUebernehmen() {
        val ged = File("../testdaten/falkenrath-1.3.ged").takeIf { it.isFile } ?: File("testdaten/falkenrath-1.3.ged")
        if (!php.canExecute() || zip?.isFile != true || !ged.isFile) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        try {
            val (server, zugang) = LokaleEinrichtung(php, zip, api).einrichten("falkenrath", ged)
            try {
                val client = de.bgghome.webtrees.nativ.api.WtClient(SpeicherAblage(), SpeicherAblage(), userAgent = "test")
                client.baseUrl = server.adresse
                kotlinx.coroutines.runBlocking {
                    client.login(zugang.benutzer, zugang.passwort)
                    val leute = client.individuals(zugang.baum, "Falkenrath", 1).data
                    assertTrue(leute.size > 5, leute.toString())
                    // Datei > Als GEDCOM speichern: webtrees' Export ueber die Verwalter-Sitzung, alle Personen, auch Lebende
                    val ged2 = String(client.exportGedcom(zugang.baum), Charsets.UTF_8)
                    assertTrue(ged2.startsWith("0 HEAD") && ged2.contains("\n0 @I1@ INDI") && "0 TRLR" in ged2, ged2.take(200))
                    assertEquals(Regex("\n0 @I\\d+@ INDI").findAll(ged.readText()).count(), Regex("\n0 @I\\d+@ INDI").findAll(ged2).count())
                    val gdz = client.exportGedcom(zugang.baum, gedzip = true)
                    assertTrue(gdz.size > 4 && gdz[0] == 'P'.code.toByte() && gdz[1] == 'K'.code.toByte(), "kein ZIP: ${gdz.size} Bytes")
                }
                server.beenden()
                val (s2, z2) = LokaleEinrichtung(php, zip, api).einrichten("zweiter", ged)
                try {
                    assertEquals(zugang.baum + "2", z2.baum)
                    val c2 = de.bgghome.webtrees.nativ.api.WtClient(SpeicherAblage(), SpeicherAblage(), userAgent = "test")
                    c2.baseUrl = s2.adresse
                    val info = kotlinx.coroutines.runBlocking { c2.login(z2.benutzer, z2.passwort) }
                    assertEquals(setOf(zugang.baum, z2.baum), info.trees.map { it.name }.toSet(), info.toString())
                } finally { s2.beenden() }
            } finally { server.beenden() }
        } finally {
            basis.deleteRecursively()
            System.clearProperty("wtand.lokal")
        }
    }
}

/**
 * Issue 1: GEDCOM-Dateien, wie andere Programme sie schreiben - Byte-Reihenfolge-Marke mit Windows-Zeilenenden, ANSI
 * (Windows-1252) mit doppeltem Kennzeichen, UTF-16 - und eine Datei, die gar keine GEDCOM ist. Lebende Personen stehen
 * mit Namen im Index (nicht "Private"), ein Fehlschlag laesst keinen halben Baum zurueck.
 */
class GedcomVariantenTest {
    private val php = (System.getenv("WTAND_PHP") ?: "/usr/bin/php").let(::File)
    private val zip = System.getenv("WTAND_WEBTREES_ZIP")?.let(::File)
    private val api = System.getenv("WTAND_API_ZIP")?.let(::File)
    private val basis = createTempDirectory("wtlokal").toFile()

    private fun namen(): List<String> = ProcessBuilder(
        php.absolutePath, "-r",
        "\$d=new PDO('sqlite:data/webtrees.sqlite');foreach(\$d->query('SELECT n_full FROM wt_name') as \$r)echo \$r[0],PHP_EOL;",
    ).directory(LokalOrte.webtrees).redirectErrorStream(true).start().inputStream.bufferedReader().readText().lines()

    private fun baeume(): List<String> = ProcessBuilder(
        php.absolutePath, "-r",
        "\$d=new PDO('sqlite:data/webtrees.sqlite');foreach(\$d->query('SELECT gedcom_name FROM wt_gedcom WHERE gedcom_id>0') as \$r)echo \$r[0],PHP_EOL;",
    ).directory(LokalOrte.webtrees).redirectErrorStream(true).start().inputStream.bufferedReader().readText().lines().filter { it.isNotBlank() }

    private fun gefunden(server: LokalerServer, zugang: LokalerZugang, name: String): Int {
        val client = de.bgghome.webtrees.nativ.api.WtClient(SpeicherAblage(), SpeicherAblage(), userAgent = "test")
        client.baseUrl = server.adresse
        return kotlinx.coroutines.runBlocking {
            client.login(zugang.benutzer, zugang.passwort)
            client.individuals(zugang.baum, name, 1).data.size
        }
    }

    @Test fun varianten() {
        val ged = File("../testdaten/falkenrath-1.3.ged").takeIf { it.isFile } ?: File("testdaten/falkenrath-1.3.ged")
        if (!php.canExecute() || zip?.isFile != true || !ged.isFile) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        val text = ged.readText()
        val bom = File(basis, "bom.ged").apply { writeBytes("\uFEFF".toByteArray() + text.replace("\n", "\r\n").toByteArray()) }
        val ansi = File(basis, "ansi.ged").apply {
            writeBytes(text.replace("1 CHAR UTF-8", "1 CHAR ANSI").replace("0 TRLR", "0 @I1@ INDI\n1 NAME Doppelt /Kennzeichen/\n0 TRLR")
                .toByteArray(java.nio.charset.Charset.forName("windows-1252")))
        }
        val utf16 = File(basis, "utf16.ged").apply { writeBytes(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)) }
        val keine = File(basis, "keine.ged").apply { writeText("Das ist keine GEDCOM-Datei.\n") }
        try {
            val (s1, z1) = LokaleEinrichtung(php, zip, api).einrichten("bom", bom)
            try {
                assertTrue(gefunden(s1, z1, "Krümmel") > 0, "Umlaut-Name nach BOM/CRLF nicht gefunden")
                assertTrue("Private" !in namen(), "Lebende stehen als Private im Namensindex")
            } finally { s1.beenden() }

            val (s2, z2) = LokaleEinrichtung(php, zip, api).einrichten("ansi", ansi)
            try {
                assertEquals(z1.baum + "2", z2.baum)
                assertTrue(gefunden(s2, z2, "Krümmel") > 0, "Umlaut-Name aus Windows-1252 nicht gefunden")
                val log = LokalOrte.importProtokoll.readText()
                assertTrue("CP1252" in log && "UEBERSPRUNGEN 1" in log && "@I1@" in log, log)
            } finally { s2.beenden() }

            val (s3, z3) = LokaleEinrichtung(php, zip, api).einrichten("utf16", utf16)
            try {
                assertTrue(gefunden(s3, z3, "Krümmel") > 0, "Umlaut-Name aus UTF-16 nicht gefunden")
            } finally { s3.beenden() }

            val vorher = baeume()
            val e = assertFailsWith<IllegalStateException> { LokaleEinrichtung(php, zip, api).einrichten("keine", keine) }
            assertTrue("0 HEAD" in e.message.orEmpty(), e.message)
            assertEquals(vorher, baeume())
            assertEquals(z3.baum, LokalerZugang.laden()?.baum)
            assertTrue("FEHLGESCHLAGEN" in LokalOrte.importProtokoll.readText())
        } finally {
            basis.deleteRecursively()
            System.clearProperty("wtand.lokal")
        }
    }
}

private class SpeicherAblage : de.bgghome.webtrees.nativ.data.Ablage {
    private val m = mutableMapOf<String, Any>()
    override fun getString(key: String, default: String?) = m[key] as? String ?: default
    override fun putString(key: String, value: String?) { if (value == null) m.remove(key) else m[key] = value }
    override fun getBoolean(key: String, default: Boolean) = m[key] as? Boolean ?: default
    override fun putBoolean(key: String, value: Boolean) { m[key] = value }
    override fun alle() = m.filterValues { it is String }.mapValues { it.value as String }
    override fun leeren() = m.clear()
}

/**
 * Issue 1, Nachgang: vor 1.29 blieb nach jedem gescheiterten Import ein Baum mit der Beispielperson stehen, alle mit
 * demselben Titel. Aufraeumen nimmt diese Reste weg, aber keinen Baum, den wtWin auf Wunsch leer angelegt hat;
 * umbenennen trifft nur den einen Baum (Tree::setPreference('title') aendert in webtrees 2.2.6 alle).
 */
class LokaleBaeumeTest {
    private val php = (System.getenv("WTAND_PHP") ?: "/usr/bin/php").let(::File)
    private val zip = System.getenv("WTAND_WEBTREES_ZIP")?.let(::File)
    private val api = System.getenv("WTAND_API_ZIP")?.let(::File)
    private val basis = createTempDirectory("wtlokal").toFile()

    /** Ein Rest wie aus 1.26–1.28: mit der webtrees-Kommandozeile angelegt, nie angefasst. */
    private fun rest(name: String) {
        val p = ProcessBuilder(php.absolutePath, "index.php", "--no-interaction", "tree", name, "--create", "--title=Mein Stammbaum")
            .directory(LokalOrte.webtrees).redirectErrorStream(true).start()
        val aus = p.inputStream.bufferedReader().readText()
        assertEquals(0, p.waitFor(), aus)
    }

    @Test fun resteAufraeumenUmbenennenLoeschen() {
        val ged = File("../testdaten/falkenrath-1.3.ged").takeIf { it.isFile } ?: File("testdaten/falkenrath-1.3.ged")
        if (!php.canExecute() || zip?.isFile != true || !ged.isFile) return
        System.setProperty("wtand.lokal", basis.absolutePath)
        try {
            val e = LokaleEinrichtung(php, zip, api)
            // Gewollt leer angelegt: bleibt, obwohl nur die Beispielperson drinsteht
            val (s1, z1) = e.einrichten("Familie Test")
            s1.beenden()
            assertTrue(e.baeumeListe().single().platzhalter, e.baeumeListe().toString())
            rest("stammbaum2"); rest("stammbaum3")
            assertEquals(3, e.baeumeListe().count { it.platzhalter })

            // Naechste Uebernahme raeumt zuerst auf und legt dann daneben an
            val (s2, z2) = e.einrichten("falkenrath", ged)
            s2.beenden()
            val nachher = e.baeumeListe()
            assertEquals(setOf(z1.baum, z2.baum), nachher.map { it.name }.toSet(), nachher.toString())
            val daten = nachher.single { it.name == z2.baum }
            assertTrue(!daten.platzhalter && daten.personen > 400, daten.toString())

            e.baumTitel(z2.baum, "Familie Falkenrath")
            assertEquals(mapOf(z1.baum to "Familie Test", z2.baum to "Familie Falkenrath"), e.baeumeListe().associate { it.name to it.titel })

            // Ohne Merkung (wie bei arbor95) ist auch der erste ein Rest - der Baum mit den Daten bleibt
            File(LokalOrte.basis, "leer-angelegt.txt").delete()
            assertEquals(listOf(z2.baum), e.aufraeumen(z2.benutzer, z1.baum).map { it.name })
            // Nur noch Reste: einer bleibt, der gemerkte
            e.baumLoeschen(z2.baum, z2.benutzer)
            rest("a"); rest("b")
            assertEquals(listOf("b"), e.aufraeumen(z2.benutzer, "b").map { it.name })
        } finally {
            basis.deleteRecursively()
            System.clearProperty("wtand.lokal")
        }
    }
}
