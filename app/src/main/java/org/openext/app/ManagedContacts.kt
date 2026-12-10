package org.openext.app

import android.Manifest
import android.content.ContentProviderOperation
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import androidx.core.content.ContextCompat

interface ContactsBridge { fun sync(agenda: Agenda); fun remove(id: String); fun permitted(): Boolean }
class ManagedContacts(private val context: Context) : ContactsBridge {
    private val resolver get() = context.contentResolver
    private fun owner(id: String) = "${context.packageName}/$id"
    override fun permitted() = listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)
        .all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    private fun owned(id: String): Map<String, Long> {
        if (!permitted()) throw AppFailure("err_contacts_permission")
        val result = mutableMapOf<String, Long>()
        resolver.query(ContactsContract.RawContacts.CONTENT_URI,
            arrayOf(ContactsContract.RawContacts._ID, ContactsContract.RawContacts.SOURCE_ID),
            "${ContactsContract.RawContacts.SYNC1}=? AND ${ContactsContract.RawContacts.DELETED}=0 AND ${ContactsContract.RawContacts.ACCOUNT_TYPE} IS NULL AND ${ContactsContract.RawContacts.ACCOUNT_NAME} IS NULL",
            arrayOf(owner(id)), null)?.use { cursor ->
            while (cursor.moveToNext()) result[cursor.getString(1).orEmpty().substringAfterLast('/')] = cursor.getLong(0)
        } ?: throw AppFailure("err_contacts")
        return result
    }
    override fun sync(agenda: Agenda) {
        val existing = owned(agenda.id)
        val wanted = agenda.entries.associateBy { it.extension }
        // Delete only app-owned raw contacts, never an aggregated personal contact.
        existing.filterKeys { it !in wanted }.values.forEach { rawId -> deleteRaw(rawId, agenda.id) }
        agenda.entries.chunked(40).forEach { chunk ->
            val ops = arrayListOf<ContentProviderOperation>()
            chunk.forEach { entry ->
                val rawId = existing[entry.extension]
                val back = ops.size
                if (rawId == null) {
                    ops += ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                        .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                        .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                        .withValue(ContactsContract.RawContacts.SOURCE_ID, "${owner(agenda.id)}/${entry.extension}")
                        .withValue(ContactsContract.RawContacts.SYNC1, owner(agenda.id)).build()
                } else {
                    ops += ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                        .withSelection("${ContactsContract.Data.RAW_CONTACT_ID}=? AND (${ContactsContract.Data.MIMETYPE}=? OR ${ContactsContract.Data.MIMETYPE}=?)",
                            arrayOf(rawId.toString(), StructuredName.CONTENT_ITEM_TYPE, Phone.CONTENT_ITEM_TYPE)).build()
                }
                fun data(mime: String): ContentProviderOperation.Builder {
                    val b = ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValue(ContactsContract.Data.MIMETYPE, mime)
                    return if (rawId == null) b.withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, back)
                    else b.withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                }
                ops += data(StructuredName.CONTENT_ITEM_TYPE).withValue(StructuredName.DISPLAY_NAME, "${entry.extension} · ${entry.name}").build()
                ops += data(Phone.CONTENT_ITEM_TYPE).withValue(Phone.NUMBER, entry.number).withValue(Phone.TYPE, Phone.TYPE_WORK).build()
            }
            resolver.applyBatch(ContactsContract.AUTHORITY, ops)
        }
    }
    override fun remove(id: String) { owned(id).values.forEach { deleteRaw(it, id) } }
    private fun deleteRaw(rawId: Long, id: String) {
        resolver.delete(ContactsContract.RawContacts.CONTENT_URI,
            "${ContactsContract.RawContacts._ID}=? AND ${ContactsContract.RawContacts.SYNC1}=?",
            arrayOf(rawId.toString(), owner(id)))
    }
}
