package org.openext.app

import android.app.Application
import android.app.role.RoleManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ScreenState(val snapshot: Snapshot = Snapshot(), val busy: Boolean = false,
    val pending: PendingImport? = null, val message: String? = null, val detail: String = "", val role: Int = 0)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val store = AgendaStore.get(application)
    private val _ui = MutableStateFlow(ScreenState(snapshot = store.state.value))
    val ui = _ui.asStateFlow()
    init { viewModelScope.launch { store.state.collect { snapshot -> _ui.update { it.copy(snapshot = snapshot) } } }; role() }
    fun role() {
        val manager = getApplication<Application>().getSystemService(RoleManager::class.java)
        val status = if (manager == null || !manager.isRoleAvailable(RoleManager.ROLE_CALL_REDIRECTION)) -1
            else if (manager.isRoleHeld(RoleManager.ROLE_CALL_REDIRECTION)) 1 else 0
        _ui.update { it.copy(role = status) }
    }
    fun clearMessage() { _ui.update { it.copy(message = null, detail = "") } }
    fun cancelPreview() { _ui.update { it.copy(pending = null) } }
    fun run(block: suspend () -> String?) {
        if (_ui.value.busy) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, message = null) }
            try {
                val message = block(); _ui.update { it.copy(message = message) }
            } catch (e: CancellationException) { throw e }
              catch (e: Exception) { _ui.update { it.copy(message = (e as? AppFailure)?.code ?: "err_file", detail = (e as? AppFailure)?.detail.orEmpty()) } }
            finally { _ui.update { it.copy(busy = false) } }
        }
    }
    fun previewFile(name: String, uri: android.net.Uri, target: String?) = run {
        val text = withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openInputStream(uri)?.let(::readBounded)?.toString(Charsets.UTF_8) ?: throw AppFailure("err_file")
        }
        val pending = store.previewFile(name, text, target)
        _ui.update { it.copy(pending = pending) }; null
    }
    fun previewUrl(name: String, url: String, token: String, interval: Long, wifi: Boolean, target: String?) = run {
        val pending = store.previewUrl(name, url, token, interval, wifi, target)
        _ui.update { it.copy(pending = pending) }; null
    }
    fun accept() = run {
        _ui.value.pending?.let { store.accept(it) }; _ui.update { it.copy(pending = null) }; "imported"
    }
    fun activate(id: String) = run { store.activate(id); null }
    fun favorite(id: String, extension: String) = run { store.favorite(id, extension); null }
    fun remove(id: String) = run { store.remove(id); "done" }
    fun contacts(id: String, enable: Boolean) = run { store.setContacts(id, enable); "done" }
    fun refresh(id: String) = run { if (store.refresh(id)) "refreshed" else "unchanged" }
    fun settings(id: String, interval: Long, wifi: Boolean) = run { store.settings(id, interval, wifi); "done" }
    fun diagnose(raw: String) = store.destination(raw)
    fun export(uri: android.net.Uri, entries: List<Entry>) = run {
        withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use {
                it.write(AgendaFormats.export(entries).toByteArray(Charsets.UTF_8))
            } ?: throw AppFailure("err_file")
        }; "exported"
    }
}
