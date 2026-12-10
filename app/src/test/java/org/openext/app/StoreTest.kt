package org.openext.app

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class StoreTest {
    lateinit var context: Context
    lateinit var downloader: FakeDownload
    lateinit var vault: MemoryVault
    lateinit var bridge: FakeContacts
    private val rows = listOf(Entry("Reception", "0300", "928123456"))
    @Before fun init() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("openext_directories", 0).edit().clear().commit()
        downloader = FakeDownload(); vault = MemoryVault(); bridge = FakeContacts()
    }
    private fun store(wifi: Boolean = true) = AgendaStore(context, downloader, vault, bridge) { wifi }
    private fun pending(name: String = "Team", url: String = "", entries: List<Entry> = rows) =
        PendingImport(name, ImportReport(entries, emptyList()), url, "secret", etag = "\"v1\"")

    @Test fun `offline cache preserves active agenda and zero prefix`() = runTest {
        val repo = store(); repo.accept(pending())
        assertEquals("928123456", repo.destination("03-00"))
        assertEquals("928123456", store().destination("0300"))
        assertNull(repo.destination("9999"))
    }
    @Test fun `multiple agendas are isolated and switching changes only active lookup`() = runTest {
        val repo = store(); repo.accept(pending("A")); val first = repo.state.value.active!!.id
        repo.accept(pending("B", entries = listOf(Entry("Other", "0300", "828123456"))))
        assertEquals("828123456", repo.destination("0300"))
        repo.activate(first); assertEquals("928123456", repo.destination("0300"))
    }
    @Test fun `favorites persist and disappear only when their extension is removed`() = runTest {
        val repo = store(); repo.accept(pending(url = "https://example.test/team.csv")); val id = repo.state.value.active!!.id
        repo.favorite(id, "0300"); assertTrue("0300" in store().state.value.active!!.favorites)
        downloader.response = Download("name,extension,phone\n")
        repo.refresh(id); assertTrue(repo.state.value.active!!.favorites.isEmpty()); assertNull(repo.destination("0300"))
    }
    @Test fun `invalid or unavailable remote data never overwrite good directory`() = runTest {
        val repo = store(); repo.accept(pending(url = "https://example.test/team.csv")); val id = repo.state.value.active!!.id
        downloader.response = Download("name,extension,phone\nA,0300,invalid")
        runCatching { repo.refresh(id) }.onSuccess { fail("Invalid update accepted") }
        assertEquals("928123456", repo.destination("0300"))
        downloader.failure = true
        runCatching { repo.refresh(id) }; assertEquals("928123456", repo.destination("0300"))
    }
    @Test fun `conditional 304 keeps entries and sends metadata plus encrypted-vault token`() = runTest {
        val repo = store(); repo.accept(pending(url = "https://example.test/team.csv")); val id = repo.state.value.active!!.id
        downloader.response = Download()
        assertFalse(repo.refresh(id)); assertEquals("\"v1\"", downloader.etag); assertEquals("secret", downloader.token)
        assertEquals("928123456", repo.destination("0300"))
        assertFalse(context.getSharedPreferences("openext_directories", 0).getString("state", "")!!.contains("secret"))
    }
    @Test fun `deleted agenda is never restored by late download`() = runTest {
        val repo = store(); repo.accept(pending(url = "https://example.test/team.csv")); val id = repo.state.value.active!!.id
        downloader.started = CompletableDeferred(); downloader.release = CompletableDeferred()
        val job = async { repo.refresh(id) }; downloader.started!!.await(); repo.remove(id); downloader.release!!.complete(Unit)
        assertFalse(job.await()); assertTrue(repo.state.value.agendas.isEmpty()); assertNull(repo.destination("0300"))
    }
    @Test fun `wifi restriction and not yet due refresh avoid network`() = runTest {
        val repo = store(false); repo.accept(pending(url = "https://example.test/team.csv").copy(wifiOnly = true))
        val id = repo.state.value.active!!.id
        assertFalse(repo.refresh(id, false)); assertEquals(0, downloader.calls)
        runCatching { repo.refresh(id) }.onSuccess { fail("Wi-Fi requirement ignored") }
        assertEquals(0, downloader.calls)
    }
    @Test fun `enabled contact export is synchronized and only its owner removed`() = runTest {
        val repo = store(); repo.accept(pending()); val id = repo.state.value.active!!.id
        repo.setContacts(id, true); assertEquals(id, bridge.lastSynced)
        repo.remove(id); assertEquals(id, bridge.lastRemoved)
    }
    @Test fun `partial contact failure remains marked for cleanup`() = runTest {
        val repo = store(); repo.accept(pending()); val id = repo.state.value.active!!.id
        bridge.failure = true; runCatching { repo.setContacts(id, true) }
        assertTrue(repo.state.value.active!!.contacts)
        bridge.failure = false; repo.setContacts(id, false)
        assertEquals(id, bridge.lastRemoved); assertFalse(repo.state.value.active!!.contacts)
    }
    @Test fun `invalid preview cannot be committed`() = runTest {
        val repo = store(); val bad = repo.previewFile("Bad", "name,extension,phone\nA,xxx,928123456")
        runCatching { repo.accept(bad) }.onSuccess { fail("Bad preview accepted") }
        assertTrue(repo.state.value.agendas.isEmpty())
    }
    @Test fun `deleting active agenda does not silently activate another company`() = runTest {
        val repo = store(); repo.accept(pending("A"))
        repo.accept(pending("B", entries = listOf(Entry("Other", "0300", "828123456"))))
        repo.remove(repo.state.value.active!!.id)
        assertEquals(1, repo.state.value.agendas.size)
        assertNull(repo.state.value.activeId)
        assertNull(repo.destination("0300"))
    }
    class FakeDownload : Downloader {
        var response = Download("name,extension,phone\nReception,0300,928123456", "\"v2\"")
        var failure = false; var etag = ""; var token = ""; var calls = 0
        var started: CompletableDeferred<Unit>? = null; var release: CompletableDeferred<Unit>? = null
        override suspend fun fetch(url: String, token: String, etag: String, modified: String): Download {
            calls++; this.token = token; this.etag = etag; started?.complete(Unit); release?.await()
            if (failure) throw java.io.IOException()
            return response
        }
    }
    class MemoryVault : TokenVault {
        private val data = mutableMapOf<String, String>()
        override fun read(id: String) = data[id].orEmpty()
        override fun put(id: String, token: String) { data[id] = token }
        override fun remove(id: String) { data.remove(id) }
    }
    class FakeContacts : ContactsBridge {
        var lastSynced = ""; var lastRemoved = ""; var failure = false
        override fun sync(agenda: Agenda) { if (failure) throw AppFailure("err_contacts"); lastSynced = agenda.id }
        override fun remove(id: String) { lastRemoved = id }
        override fun permitted() = true
    }
}
