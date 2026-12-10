package org.openext.app

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Agenda(
    val id: String = UUID.randomUUID().toString(), val name: String,
    val url: String = "", val interval: Long = 1440, val wifiOnly: Boolean = false,
    val entries: List<Entry> = emptyList(), val favorites: Set<String> = emptySet(),
    val checked: Long = 0, val etag: String = "", val modified: String = "",
    val revision: Long = 1, val contacts: Boolean = false, val error: String = ""
)
data class Snapshot(val agendas: List<Agenda> = emptyList(), val activeId: String? = null) {
    val active get() = agendas.firstOrNull { it.id == activeId }
}
data class PendingImport(val name: String, val report: ImportReport, val url: String = "", val token: String = "",
    val interval: Long = 1440, val wifiOnly: Boolean = false, val etag: String = "", val modified: String = "", val targetId: String? = null)
class AppFailure(val code: String, val detail: String = "") : Exception(code)

object AgendaJson {
    fun encode(snapshot: Snapshot): String {
        val agendas = JSONArray()
        snapshot.agendas.forEach { a ->
            val rows = JSONArray()
            a.entries.forEach { rows.put(JSONObject().put("name", it.name).put("ext", it.extension).put("num", it.number)) }
            agendas.put(JSONObject().put("id", a.id).put("name", a.name).put("url", a.url).put("interval", a.interval)
                .put("wifi", a.wifiOnly).put("entries", rows).put("favorites", JSONArray(a.favorites.toList()))
                .put("checked", a.checked).put("etag", a.etag).put("modified", a.modified).put("revision", a.revision)
                .put("contacts", a.contacts).put("error", a.error))
        }
        return JSONObject().put("agendas", agendas).put("active", snapshot.activeId ?: JSONObject.NULL).toString()
    }
    fun decode(raw: String): Snapshot {
        val data = JSONObject(raw)
        val list = data.getJSONArray("agendas")
        val agendas = (0 until list.length()).map { i ->
            val a = list.getJSONObject(i); val rows = a.getJSONArray("entries"); val fav = a.optJSONArray("favorites") ?: JSONArray()
            Agenda(a.getString("id"), a.getString("name"), a.optString("url"), a.optLong("interval", 1440), a.optBoolean("wifi"),
                (0 until rows.length()).map { val e = rows.getJSONObject(it); Entry(e.getString("name"), e.getString("ext"), e.getString("num")) },
                (0 until fav.length()).map { fav.getString(it) }.toSet(), a.optLong("checked"), a.optString("etag"),
                a.optString("modified"), a.optLong("revision", 1), a.optBoolean("contacts"), a.optString("error"))
        }
        val active = data.optString("active").takeIf { id -> agendas.any { it.id == id } }
        return Snapshot(agendas, active)
    }
}
