package com.tldrandroid.contactpicker.data

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ContactRepository(private val contentResolver: ContentResolver) {

    @RequiresApi(Build.VERSION_CODES.CINNAMON_BUN)
    suspend fun fetchContactsApi37(uri: Uri): List<Contact> = withContext(Dispatchers.IO) {
        // The columns we intend to query
        val projection = arrayOf(
            ContactsContract.Contacts.LOOKUP_KEY,
            ContactsContract.Data.MIMETYPE,
            ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME,
            ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME,
            ContactsContract.CommonDataKinds.Email.ADDRESS,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        // Session URI does not support selection or selectionArgs
        contentResolver.query(
            uri,
            projection,
            null,
            null,
            null
        )?.use { cursor ->
            processCursor(cursor)
        } ?: emptyList()
    }

    suspend fun fetchContactsApiBaseline(): List<Contact> = withContext(Dispatchers.IO) {
        // The columns we intend to query
        val projection = arrayOf(
            ContactsContract.Contacts.LOOKUP_KEY,
            ContactsContract.Data.MIMETYPE,

            ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME,
            ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME,

            ContactsContract.CommonDataKinds.Email.ADDRESS,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        val selection =
            "${ContactsContract.Data.MIMETYPE} = ? OR ${ContactsContract.Data.MIMETYPE} = ? OR ${ContactsContract.Data.MIMETYPE} = ?"

        val selectionArgs = arrayOf(
            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
        )

        contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            null
        )?.use { cursor ->
            processCursor(cursor)
        } ?: emptyList()
    }

    private fun processCursor(cursor: Cursor): List<Contact> {
        // Local cache
        val contacts = mutableMapOf<String, Contact>()

        // Get the column indices for each of the returned rows
        val lookupKeyIndex = cursor.getColumnIndex(ContactsContract.Contacts.LOOKUP_KEY)
        val mimetypeIndex = cursor.getColumnIndex(ContactsContract.Data.MIMETYPE)
        val givenNameIndex =
            cursor.getColumnIndex(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME)
        val familyNameIndex =
            cursor.getColumnIndex(ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME)
        val emailIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
        val phoneIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

        while (cursor.moveToNext()) {
            // General metadata for this row
            val lookupKey = cursor.getString(lookupKeyIndex)
            val mimetype = cursor.getString(mimetypeIndex)

            // Local cache lookup
            val existingContact = contacts[lookupKey]

            // Insert the name
            if (mimetype == ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE) {
                val givenName = cursor.getString(givenNameIndex)
                val familyName = cursor.getString(familyNameIndex)

                val name = when {
                    !givenName.isNullOrBlank() && !familyName.isNullOrBlank() -> "$givenName $familyName"
                    !givenName.isNullOrBlank() -> givenName
                    !familyName.isNullOrBlank() -> familyName
                    else -> "Unknown"
                }

                if (existingContact != null) {
                    contacts[lookupKey] = existingContact.copy(
                        name = name
                    )
                } else {
                    contacts[lookupKey] = Contact(
                        name = name,
                        email = null,
                        phoneNumber = null
                    )
                }
            }

            // Insert the email address
            if (mimetype == ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE) {
                val emailAddress = cursor.getString(emailIndex)

                if (existingContact != null) {
                    contacts[lookupKey] = existingContact.copy(
                        email = emailAddress
                    )
                } else {
                    contacts[lookupKey] = Contact(
                        name = "",
                        email = emailAddress,
                        phoneNumber = null
                    )
                }
            }

            // Insert the phone number
            if (mimetype == ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE) {
                val phoneNumber = cursor.getString(phoneIndex)

                if (existingContact != null) {
                    contacts[lookupKey] = existingContact.copy(
                        phoneNumber = phoneNumber
                    )
                } else {
                    contacts[lookupKey] = Contact(
                        name = "",
                        email = null,
                        phoneNumber = phoneNumber
                    )
                }
            }
        }

        return contacts.values.sortedBy { it.name.lowercase() }
    }
}
