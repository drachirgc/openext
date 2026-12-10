package org.openext.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException

class AgendaStore(
    context: Context,
    private val downloader: Downloader = HttpsDownloader(),
    private val vault: TokenVault = SecretVault(context),
    private val contacts: ContactsBridge = ManagedContacts(context),
    private val wifi: () -> Boolean = {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        manager.getNetworkCapabilities(manager.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }
) {
    private val prefs = context.getSharedPreferences("openext_directories", Context.MODE_PRIVATE)
    private val lock = Any()
    private val _state = MutableStateFlow(runCatching { AgendaJson.decode(prefs.getString("state", "").orEmpty()) }.getOrDefault(Snapshot()))
    val state = _state.asStateFlow()
    @Volatile private var lookup = _state.value.active?.entries?.associate { it.extension to it.number }.orEmpty()

    fun destination(raw: String): String? {
        val number = AgendaFormats.normalize(raw)
        return lookup[number]?.takeUnless { it == number }
    }
    suspend fun previewFile(name: String, text: String, targetId: String? = null) = withContext(Dispatchers.IO) {
        PendingImport(name, AgendaFormats.parse(text), targetId = targetId)
    }
    suspend fun previewUrl(name: String, url: String, token: String, interval: Long, wifiOnly: Boolean, targetId: String? = null) = withContext(Dispatchers.IO) {
        if (wifiOnly && !wifi()) throw AppFailure("err_wifi")
        HttpsDownloader.parseUrl(url)
        val download = downloader.fetch(url.trim(), token.trim())
        PendingImport(name, AgendaFormats.parse(download.body ?: throw AppFailure("err_network")), url.trim(), token.trim(),
            interval, wifiOnly, download.etag, download.modified, targetId)
    }
    suspend fun accept(pending: PendingImport) = withContext(Dispatchers.IO) { synchronized(lock) {
        if (!pending.report.valid) throw AppFailure("err_validation")
        if (pending.name.isBlank()) throw AppFailure("err_name")
        val old = _state.value.agendas.firstOrNull { it.id == pending.targetId }
        if (pending.targetId != null && old == null) throw AppFailure("err_changed")
        var agenda = Agenda(id = old?.id ?: java.util.UUID.randomUUID().toString(), name = pending.name.trim(),
            url = pending.url, interval = pending.interval, wifiOnly = pending.wifiOnly, entries = pending.report.entries,
            favorites = old?.favorites.orEmpty().intersect(pending.report.entries.map { it.extension }.toSet()),
            checked = System.currentTimeMillis(), etag = pending.etag, modified = pending.modified,
            revision = (old?.revision ?: 0) + 1, contacts = old?.contacts ?: false)
        vault.put(agenda.id, pending.token)
        if (agenda.contacts) agenda = contactSyncResult(agenda)
        val next = _state.value.agendas.filterNot { it.id == agenda.id } + agenda
        publish(Snapshot(next, agenda.id))
    } }
    suspend fun activate(id: String) = withContext(Dispatchers.IO) { synchronized(lock) {
        if (_state.value.agendas.any { it.id == id }) publish(_state.value.copy(activeId = id))
    } }
    suspend fun favorite(id: String, extension: String) = withContext(Dispatchers.IO) { synchronized(lock) {
        val a = current(id)
        val fav = if (extension in a.favorites) a.favorites - extension else a.favorites + extension
        replace(a.copy(favorites = fav, revision = a.revision + 1))
    } }
    suspend fun remove(id: String) = withContext(Dispatchers.IO) { synchronized(lock) {
        val a = current(id)
        if (a.contacts) contacts.remove(id)
        vault.remove(id)
        val list = _state.value.agendas.filterNot { it.id == id }
        publish(Snapshot(list, if (_state.value.activeId == id) null else _state.value.activeId))
    } }
    suspend fun settings(id: String, interval: Long, wifiOnly: Boolean) = withContext(Dispatchers.IO) { synchronized(lock) {
        require(interval in setOf(0L, 15L, 60L, 360L, 720L, 1440L))
        val a = current(id); replace(a.copy(interval = interval, wifiOnly = wifiOnly, revision = a.revision + 1))
    } }
    suspend fun setContacts(id: String, enabled: Boolean) = withContext(Dispatchers.IO) { synchronized(lock) {
        val a = current(id)
        if (enabled) {
            // Record ownership before provider writes: a partial provider failure remains removable/retryable.
            val exporting = a.copy(contacts = true, error = "", revision = a.revision + 1)
            replace(exporting)
            try { contacts.sync(exporting) }
            catch (e: Exception) {
                replace(exporting.copy(error = "err_contacts", revision = exporting.revision + 1))
                throw e
            }
        } else {
            contacts.remove(id)
            replace(a.copy(contacts = false, error = "", revision = a.revision + 1))
        }
    } }
    suspend fun refresh(id: String, force: Boolean = true): Boolean = withContext(Dispatchers.IO) {
        val before = synchronized(lock) { current(id) }
        if (before.url.isEmpty()) throw AppFailure("err_local_source")
        if (!force && (before.interval == 0L || System.currentTimeMillis() - before.checked < before.interval * 60_000)) return@withContext false
        if (before.wifiOnly && !wifi()) { if (force) throw AppFailure("err_wifi") else return@withContext false }
        try {
            val response = downloader.fetch(before.url, vault.read(id), before.etag, before.modified)
            val report = response.body?.let(AgendaFormats::parse)
            if (report != null && !report.valid) throw AppFailure("err_validation")
            synchronized(lock) {
                val a = _state.value.agendas.firstOrNull { it.id == id }
                if (a == null || a.revision != before.revision) return@synchronized false
                val rows = report?.entries ?: a.entries
                var next = a.copy(entries = rows, favorites = a.favorites.intersect(rows.map { it.extension }.toSet()),
                    checked = System.currentTimeMillis(), etag = if (response.body == null) a.etag else response.etag,
                    modified = if (response.body == null) a.modified else response.modified, revision = a.revision + 1, error = "")
                if (next.contacts) next = contactSyncResult(next)
                replace(next)
                response.body != null
            }
        } catch (e: CancellationException) { throw e }
          catch (e: Exception) {
            val code = if (e is AppFailure) e.code else "err_network"
            synchronized(lock) {
                _state.value.agendas.firstOrNull { it.id == id && it.revision == before.revision }?.let {
                    replace(it.copy(error = code, revision = it.revision + 1))
                }
            }
            if (e is AppFailure) throw e else throw AppFailure("err_network")
        }
    }
    suspend fun syncDue() {
        state.value.agendas.filter { it.url.isNotEmpty() }.forEach { a ->
            try { refresh(a.id, false) } catch (e: CancellationException) { throw e } catch (_: Exception) { /* errors are visible per agenda */ }
        }
    }
    private fun contactSyncResult(a: Agenda): Agenda = try { contacts.sync(a); a.copy(error = "") }
        catch (e: Exception) { a.copy(error = if (e is AppFailure) e.code else "err_contacts") }
    private fun current(id: String) = _state.value.agendas.firstOrNull { it.id == id } ?: throw AppFailure("err_changed")
    private fun replace(a: Agenda) = publish(_state.value.copy(agendas = _state.value.agendas.map { if (it.id == a.id) a else it }))
    private fun publish(s: Snapshot) {
        if (!prefs.edit().putString("state", AgendaJson.encode(s)).commit()) throw AppFailure("err_save")
        lookup = s.active?.entries?.associate { it.extension to it.number }.orEmpty()
        _state.value = s
    }
    companion object {
        @Volatile private var instance: AgendaStore? = null
        fun get(context: Context) = instance ?: synchronized(this) {
            instance ?: AgendaStore(context.applicationContext).also { instance = it }
        }
    }
}
