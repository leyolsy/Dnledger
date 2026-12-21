package com.dnledger.dnledger.data.service

import android.content.Context
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class DeviceContact(
    val displayName: String?,
    val phoneNumbers: List<String>,
)

data class PickedContact(
    val name: String,
    val phone: String,
)

object ContactPickerService {
    suspend fun fetchContacts(context: Context): List<DeviceContact> = withContext(Dispatchers.IO) {
        val byId = linkedMapOf<Long, DeviceContact>()
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf("contact_id", "display_name", "data1"),
            null,
            null,
            null,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow("contact_id")
            val nameIdx = cursor.getColumnIndexOrThrow("display_name")
            val phoneIdx = cursor.getColumnIndexOrThrow("data1")
            while (cursor.moveToNext()) {
                val contactId = cursor.getLong(idIdx)
                val displayName = cursor.getString(nameIdx)
                val number = cursor.getString(phoneIdx)?.takeIf { it.isNotEmpty() } ?: continue
                val existing = byId[contactId]
                byId[contactId] = if (existing == null) {
                    DeviceContact(displayName, listOf(number))
                } else {
                    existing.copy(phoneNumbers = existing.phoneNumbers + number)
                }
            }
        }
        byId.values.filter { it.phoneNumbers.isNotEmpty() }
    }

    fun filterContacts(contacts: List<DeviceContact>, query: String): List<DeviceContact> {
        if (query.isEmpty()) return contacts
        val lowerQuery = query.lowercase(Locale.ROOT)
        return contacts.filter { contact ->
            (contact.displayName ?: "").lowercase(Locale.ROOT).contains(lowerQuery)
        }
    }
}
