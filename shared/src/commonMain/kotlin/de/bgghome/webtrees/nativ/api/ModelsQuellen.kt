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

@Serializable
data class RepositorySummary(val xref: String, val name: String = "", val address: String = "", val canEdit: Boolean = false, val uses: Int = 0)

@Serializable
data class RepositoryList(val total: Int = 0, val repositories: List<RepositorySummary> = emptyList())
