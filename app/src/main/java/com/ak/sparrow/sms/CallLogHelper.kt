package com.ak.sparrow.sms

import android.Manifest
import android.content.Context
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import com.ak.sparrow.data.model.CallTemplateType
import com.ak.sparrow.data.model.ContactItem

data class LatestCallEntry(
    val phoneNumber: String,
    val cachedName: String?,
    val callType: CallTemplateType,
    val timestampMillis: Long,
)

object CallLogHelper {

    fun getLatestCallEntry(context: Context, sinceMillis: Long = 0L): LatestCallEntry? {
        if (!PermissionHelper.isPermissionGranted(context, Manifest.permission.READ_CALL_LOG)) {
            return null
        }

        return runCatching {
            val projection = arrayOf(
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
            )
            val selection = if (sinceMillis > 0L) "${CallLog.Calls.DATE} >= ?" else null
            val selectionArgs = if (sinceMillis > 0L) arrayOf(sinceMillis.toString()) else null
            val sortOrder = "${CallLog.Calls.DATE} DESC"

            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val numberIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                    val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                    val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                    val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)

                    val number = if (numberIdx >= 0) cursor.getString(numberIdx).orEmpty().trim() else ""
                    if (number.isBlank()) return@use null

                    val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } else null
                    val rawType = if (typeIdx >= 0) cursor.getInt(typeIdx) else CallLog.Calls.INCOMING_TYPE
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else System.currentTimeMillis()

                    val mappedType = when (rawType) {
                        CallLog.Calls.MISSED_TYPE,
                        CallLog.Calls.REJECTED_TYPE -> CallTemplateType.MISSED
                        CallLog.Calls.OUTGOING_TYPE -> CallTemplateType.OUTGOING
                        else -> CallTemplateType.INCOMING
                    }

                    LatestCallEntry(
                        phoneNumber = number,
                        cachedName = name,
                        callType = mappedType,
                        timestampMillis = date,
                    )
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    fun resolveContactName(context: Context, phoneNumber: String): String? {
        if (phoneNumber.isBlank() || !PermissionHelper.hasContactsPermission(context)) {
            return null
        }
        return runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber),
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    fun readContactFromUri(context: Context, contactUri: Uri): ContactItem? {
        if (!PermissionHelper.hasContactsPermission(context)) return null
        return runCatching {
            val id = context.contentResolver.query(
                contactUri,
                arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val contactId = cursor.getString(0)
                    val displayName = cursor.getString(1) ?: "Contact"
                    contactId to displayName
                } else {
                    null
                }
            } ?: return@runCatching null

            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                arrayOf(id.first),
                null,
            )?.use { phoneCursor ->
                if (phoneCursor.moveToFirst()) {
                    val number = phoneCursor.getString(0).orEmpty().trim()
                    if (number.isNotEmpty()) {
                        ContactItem(name = id.second, phoneNumber = number)
                    } else {
                        null
                    }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    fun loadContacts(context: Context, limit: Int = 50): List<ContactItem> {
        if (!PermissionHelper.hasContactsPermission(context)) return emptyList()
        return runCatching {
            val result = mutableListOf<ContactItem>()
            val seen = HashSet<String>()
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                ),
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && result.size < limit) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                    val num = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                    if (num.isNotEmpty() && seen.add("$name|$num")) {
                        result += ContactItem(name = name.ifEmpty { num }, phoneNumber = num)
                    }
                }
            }
            result
        }.getOrDefault(emptyList())
    }
}
