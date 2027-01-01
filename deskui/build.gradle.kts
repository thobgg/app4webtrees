// Bausteine der Desktop-Oberfläche (wtWin/wtTux/wtMac): Werte je Bausatz (Windows 11, GNOME klassisch,
// je hell und dunkel), Stile aus Farben und Maßen je Baustein, Bausteine ohne Material.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    // src/main uebersetzt auch das Modul :shared mit (fuer PC und Tablet); src/pc ist, was es nur am PC gibt.
    sourceSets.main { kotlin.srcDir("src/pc/kotlin") }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    api(compose.runtime)
    api(compose.foundation)
    api(compose.ui)
    testImplementation(compose.desktop.currentOs)
    testImplementation(kotlin("test-junit"))
}
