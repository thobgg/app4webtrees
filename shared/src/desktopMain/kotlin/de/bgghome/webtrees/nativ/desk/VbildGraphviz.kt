package de.bgghome.webtrees.nativ.desk

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Das Anordnungsprogramm `dot` aus Graphviz (Eclipse Public License 2.0): ein eigenes Programm, das wtWin startet und
 * dem es den Graphen ueber die Standardeingabe gibt. Mitgeliefert unter `resources/graphviz`
 * (compose.application.resources.dir, siehe desktop/build.gradle.kts); zum Entwickeln WTAND_DOT=/pfad/zu/dot.
 * Fehlt es dort, gilt ein `dot` aus dem Suchpfad des Systems.
 */
object VbildGraphviz {
    val programm: File? by lazy { finden() }

    internal fun finden(
        vorgabe: String? = System.getenv("WTAND_DOT"), ressourcen: String? = System.getProperty("compose.application.resources.dir"),
        daten: File = de.bgghome.webtrees.nativ.lokal.LokalOrte.basis, suchpfad: String = System.getenv("PATH").orEmpty(),
    ): File? {
        val name = if (System.getProperty("os.name").orEmpty().startsWith("Windows")) "dot.exe" else "dot"
        vorgabe?.takeIf { it.isNotBlank() }?.let { return File(it).takeIf(File::canExecute) }
        ressourcen?.let { File(it, "graphviz/$name") }?.takeIf(File::isFile)?.let { paket ->
            if (paket.canExecute()) return paket
            // Beim Paketbau geht das Ausfuehrungsrecht verloren (wie beim mitgelieferten PHP): den Ordner einmalig
            // in den eigenen Datenordner kopieren und das Programm dort ausfuehrbar machen.
            val ziel = File(daten, "graphviz")
            val kopie = File(ziel, name)
            if (!kopie.isFile || kopie.length() != paket.length() || kopie.lastModified() < paket.lastModified()) {
                ziel.mkdirs()
                paket.parentFile.listFiles().orEmpty().filter(File::isFile).forEach { it.copyTo(File(ziel, it.name), overwrite = true) }
            }
            kopie.setExecutable(true)
            if (kopie.canExecute()) return kopie
        }
        return suchpfad.split(File.pathSeparatorChar).filter { it.isNotBlank() }.map { File(it, name) }.firstOrNull { it.isFile && it.canExecute() }
    }

    /** Ordnet den Graphen an und gibt die Antwort im Format json0 zurueck. */
    fun anordnen(dot: String, sekunden: Long = 60, prog: File = programm ?: error("dot fehlt")): String {
        val pb = ProcessBuilder(prog.path, "-Tjson0").redirectError(ProcessBuilder.Redirect.DISCARD)
        // Die mitgelieferte Fassung bringt Bibliotheken und Plugin-Liste im eigenen Ordner mit
        prog.parentFile?.takeIf { File(it, "config8").isFile }?.let { ordner ->
            pb.environment()["GVBINDIR"] = ordner.path
            pb.environment()["LD_LIBRARY_PATH"] = listOfNotNull(ordner.path, System.getenv("LD_LIBRARY_PATH")?.takeIf(String::isNotBlank)).joinToString(File.pathSeparator)
        }
        val p = pb.start()
        try {
            // dot liest erst alles, dann schreibt es: nacheinander schreiben und lesen genuegt
            p.outputStream.use { it.write(dot.toByteArray(Charsets.UTF_8)) }
            var antwort = ""
            val leser = Thread { antwort = p.inputStream.readBytes().toString(Charsets.UTF_8) }.apply { isDaemon = true; start() }
            check(p.waitFor(sekunden, TimeUnit.SECONDS)) { "dot: Zeit abgelaufen" }
            leser.join(5000)
            check(p.exitValue() == 0 && antwort.isNotBlank()) { "dot: Ende mit ${p.exitValue()}" }
            return antwort
        } finally {
            if (p.isAlive) p.destroyForcibly()
        }
    }
}
