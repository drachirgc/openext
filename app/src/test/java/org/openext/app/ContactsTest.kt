package org.openext.app

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ContactsTest {
    lateinit var context: Context
    lateinit var provider: MemoryContacts
    @Before fun init() {
        val app = ApplicationProvider.getApplicationContext<Application>(); context = app
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)
        provider = MemoryContacts()
        provider.attachInfo(context, ProviderInfo().apply { authority = ContactsContract.AUTHORITY })
        ShadowContentResolver.registerProviderInternal(ContactsContract.AUTHORITY, provider)
        provider.raw[1L] = ContentValues().apply { put("_id", 1L); putNull("sync1"); put("sourceid", "personal") }
        provider.data += ContentValues().apply { put("raw_contact_id", 1L); put("mimetype", Phone.CONTENT_ITEM_TYPE); put("data1", "600111222") }
    }
    @Test fun `repeat export is idempotent and cleanup leaves personal raw contact intact`() {
        val bridge = ManagedContacts(context)
        val agenda = Agenda(id = "a", name = "Team", entries = listOf(Entry("Office", "3000", "928123456")))
        bridge.sync(agenda); bridge.sync(agenda)
        assertEquals(2, provider.raw.size)
        val updated = agenda.copy(entries = listOf(Entry("Office renamed", "3000", "828123456")))
        bridge.sync(updated)
        assertEquals(2, provider.raw.size)
        assertTrue(provider.data.any { it.getAsString("data1") == "828123456" })
        bridge.remove("a")
        assertEquals(setOf(1L), provider.raw.keys)
        assertEquals("600111222", provider.data.single().getAsString("data1"))
    }
    @Test fun `removing one exported directory keeps another directory`() {
        val bridge = ManagedContacts(context)
        bridge.sync(Agenda(id = "a", name = "A", entries = listOf(Entry("A", "3000", "928123456"))))
        bridge.sync(Agenda(id = "b", name = "B", entries = listOf(Entry("B", "3000", "828123456"))))
        bridge.remove("a")
        assertEquals(2, provider.raw.size)
        assertTrue(provider.raw.values.any { it.getAsString("sync1") == "${context.packageName}/b" })
    }
    @Test fun `revoked permission blocks writes before provider access`() {
        shadowOf(context as Application).denyPermissions(Manifest.permission.WRITE_CONTACTS)
        runCatching { ManagedContacts(context).sync(Agenda(name = "A")) }.onSuccess { fail("Permission was ignored") }
        assertEquals(1, provider.raw.size)
    }

    class MemoryContacts : ContentProvider() {
        val raw = linkedMapOf<Long, ContentValues>()
        val data = mutableListOf<ContentValues>()
        var next = 10L
        override fun onCreate() = true
        override fun getType(uri: Uri) = null
        override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor {
            require(uri.lastPathSegment == "raw_contacts")
            check(selection!!.contains("sync1=?") && selection.contains("account_type IS NULL") && selection.contains("account_name IS NULL"))
            val result = MatrixCursor(projection)
            raw.filterValues { it.getAsString("sync1") == args!![0] }.forEach { (id, value) -> result.addRow(arrayOf(id, value.getAsString("sourceid"))) }
            return result
        }
        override fun insert(uri: Uri, values: ContentValues?): Uri {
            val id = next++
            if (uri.lastPathSegment == "raw_contacts") raw[id] = ContentValues(values).apply { put("_id", id) }
            else data += ContentValues(values)
            return Uri.withAppendedPath(uri, id.toString())
        }
        override fun delete(uri: Uri, selection: String?, args: Array<out String>?): Int {
            if (uri.lastPathSegment == "raw_contacts") {
                check(selection!!.contains("sync1=?")) { "Raw deletion must constrain ownership" }
                val id = args!![0].toLong()
                if (raw[id]?.getAsString("sync1") != args[1]) return 0
                raw.remove(id); data.removeAll { it.getAsLong("raw_contact_id") == id }
            } else {
                check(selection!!.contains("raw_contact_id=?"))
                val id = args!![0].toLong()
                check(raw[id]?.getAsString("sync1") != null) { "Personal contact data touched" }
                data.removeAll { it.getAsLong("raw_contact_id") == id && it.getAsString("mimetype") in args.drop(1) }
            }
            return 1
        }
        override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
    }
}
