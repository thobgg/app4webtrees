package de.bgghome.webtrees.nativ.api

import kotlinx.serialization.Serializable

/*
 * Datenmodelle der Nachrichten und der Forschungsaufgaben.
 */

/** Ab Stufe 42: Nachrichten ueber webtrees' eigenes Nachrichtensystem (Tabelle message, Block "Nachrichten" auf "Meine Seite"). */
const val API_MESSAGES = 42

/** Ein Datensatz dieses Servers, der in einer Nachricht genannt wird; xref null = fehlt oder darf nicht gesehen werden. */
@Serializable
data class MessageLink(val url: String = "", val type: String = "", val xref: String? = null)

/**
 * Eine Nachricht im Posteingang. webtrees speichert die fertige Mail-Fassung (body); text ist die Nachricht allein,
 * url die Seite, von der aus gesendet wurde. senderName/senderUser fehlen, wenn das Konto des Absenders nicht mehr existiert.
 */
@Serializable
data class MessageJson(
    val id: Int = 0,
    val created: String = "",
    val sender: String = "",
    val senderName: String? = null,
    val senderUser: String? = null,
    val subject: String = "",
    val text: String = "",
    val url: String = "",
    val body: String = "",
    val links: List<MessageLink> = emptyList(),
) {
    /** Anzeigename des Absenders: Name, sonst Benutzername, sonst die E-Mail-Adresse. */
    val absender: String get() = senderName?.ifBlank { null } ?: senderUser?.ifBlank { null } ?: sender
}

/** An wen der Benutzer schreiben kann; contact: messaging, messaging2 (intern + Mail), messaging3 (nur Mail), mailto. */
@Serializable
data class MessageRecipient(val user: String = "", val name: String = "", val contact: String = "")

@Serializable
data class MessagePage(
    val messages: List<MessageJson> = emptyList(),
    val recipients: List<MessageRecipient> = emptyList(),
    val page: Int = 1,
    val nextPage: Int? = null,
)

@Serializable
data class MessageRequest(val to: List<String>, val subject: String, val body: String, val url: String? = null)

@Serializable
data class MessageSendResult(val ok: Boolean = false, val delivered: List<String> = emptyList())

@Serializable
data class MessageDeleteRequest(val ids: List<Int>)

@Serializable
data class MessageDeleteResult(val ok: Boolean = false, val deleted: Int = 0)

/** Ab Stufe 30: Forschungsaufgaben (webtrees _TODO), Reihenfolge, Aenderungsverlauf, Merkliste in den Favoriten. */
const val API_TASKS = 30

/** Eine Forschungsaufgabe an Person oder Familie. */
@Serializable
data class TaskJson(val record: String, val recordType: String = "INDI", val name: String = "", val factId: String = "", val text: String = "",
    val date: DateJson? = null, val jd: Int? = null, val user: String = "", val note: String = "", val pending: Boolean = false,
    /** Ab API-Stufe 34 (GEDCOM-L): DESC, _CAT, _PRTY (0-8), TYPE (0 Recherche, 1 Schriftverkehr, 2 Sonstiges), STAT, _RDATE, _CDATE, DATA, REPO. */
    val description: String? = null, val category: String? = null, val priority: String? = null, val taskType: String? = null,
    val status: String? = null, val reminder: DateJson? = null, val completed: DateJson? = null, val solution: String? = null,
    val repository: TaskRepo? = null)

/** Das Archiv einer Aufgabe (REPO); [name] null, wenn der Benutzer es nicht sehen darf. */
@Serializable
data class TaskRepo(val xref: String, val name: String? = null)

@Serializable
data class TaskList(val ok: Boolean = false, val today: Int = 0, val tasks: List<TaskJson> = emptyList())

@Serializable
data class TaskRequest(val factId: String? = null, val text: String, val date: String? = null, val user: String? = null, val note: String? = null,
    /** Ab API-Stufe 35 (GEDCOM-L): null = nicht anfassen, "" = Zeile entfernen. */
    val description: String? = null, val category: String? = null, val priority: String? = null, val taskType: String? = null,
    val status: String? = null, val reminder: String? = null, val completed: String? = null, val solution: String? = null,
    val repository: String? = null)
