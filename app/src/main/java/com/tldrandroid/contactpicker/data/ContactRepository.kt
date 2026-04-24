package com.tldrandroid.contactpicker.data

import android.content.ContentResolver
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ContactRepository(private val contentResolver: ContentResolver) {

    suspend fun fetchContacts(): List<Contact> = withContext(Dispatchers.IO) {
        // Retain names and emails
        val names = mutableMapOf<Long, Pair<String?, String?>>()
        val emails = mutableListOf<Pair<Long, String>>()

        // Set up the query parameters
        val projection = arrayOf(
            ContactsContract.Data.CONTACT_ID,
            ContactsContract.Data.MIMETYPE,
            ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME,
            ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME,
            ContactsContract.CommonDataKinds.Email.ADDRESS
        )

        val selection =
            "${ContactsContract.Data.MIMETYPE} = ? OR ${ContactsContract.Data.MIMETYPE} = ?"

        val selectionArgs = arrayOf(
            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE
        )

        // Run the query to extract the names and emails and save them by contact ID
        contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            null
        )?.use { cursor ->
            val contactIdIndex = cursor.getColumnIndex(ContactsContract.Data.CONTACT_ID)
            val mimetypeIndex = cursor.getColumnIndex(ContactsContract.Data.MIMETYPE)
            val givenNameIndex =
                cursor.getColumnIndex(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME)
            val familyNameIndex =
                cursor.getColumnIndex(ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME)
            val emailIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)

            while (cursor.moveToNext()) {
                val contactId = cursor.getLong(contactIdIndex)
                val mimetype = cursor.getString(mimetypeIndex)

                when (mimetype) {
                    ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> {
                        val givenName = cursor.getString(givenNameIndex)
                        val familyName = cursor.getString(familyNameIndex)
                        names[contactId] = Pair(givenName, familyName)
                    }

                    ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                        val emailAddress = cursor.getString(emailIndex)

                        if (emailAddress != null) {
                            emails.add(contactId to emailAddress)
                        }
                    }
                }
            }
        }

        // Map into a Contact() type
        val contacts = emails.map { (contactId, email) ->
            val (given, family) = names[contactId] ?: (null to null)

            val name = when {
                !given.isNullOrBlank() && !family.isNullOrBlank() -> "$given $family"
                !given.isNullOrBlank() -> given
                !family.isNullOrBlank() -> family
                else -> "Unknown"
            }

            Contact(name, email)
        }

        // For demo purposes only
        // Display the initials for the name, e.g.: John Smith -> JS
        // Display on the first letter of their email address, followed by the domain, e.g.: john.smith@gmail.com -> j@gmail.com
        val contactsWithInitials = contacts.map { contact ->
            val nameParts = contact.name.split(" ")
            val initials = nameParts.mapNotNull { it.firstOrNull()?.toString() }.joinToString("")

            val emailParts = contact.email.split("@")
            val emailInitials = emailParts.firstOrNull()?.firstOrNull()?.toString() ?: ""
            val emailDomain = emailParts.lastOrNull() ?: ""

            Contact(initials, "$emailInitials@$emailDomain")
        }

        // Sort
        contactsWithInitials.sortedBy { it.name.lowercase() }
    }
}
