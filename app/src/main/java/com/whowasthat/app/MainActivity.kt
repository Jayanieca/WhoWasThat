package com.whowasthat.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.os.BadParcelableException
import android.os.Bundle
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val truecallerPackage = "com.truecaller"

class MainActivity : ComponentActivity() {
    private val model by viewModels<NotebookViewModel>()

    private val contactsPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) model.importPhoneContacts() else model.contactsPermissionDenied()
    }

    private val contactPicker = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == RESULT_OK && uri != null) {
            model.finishContactPick { readContact(uri) }
        } else {
            model.finishContactPick(null)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent.action == Intent.ACTION_SEND) {
            if (savedInstanceState == null) acceptShare(intent)
            setIntent(Intent(intent).replaceExtras(null as Bundle?).apply { clipData = null })
        }
        setContent {
            WhoWasThatTheme {
                NotebookApp(
                    model,
                    openLink = ::openLink,
                    searchTruecaller = ::searchTruecaller,
                    openTruecallerApp = ::openTruecallerApp,
                    pickContact = ::pickContact,
                    importContacts = ::requestContactImport,
                    dial = ::dial,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        acceptShare(intent)
    }

    private fun acceptShare(incoming: Intent) {
        if (incoming.action != Intent.ACTION_SEND || incoming.type != "text/plain") return
        val text = try {
            incoming.getCharSequenceExtra(Intent.EXTRA_TEXT) ?: ""
        } catch (_: BadParcelableException) {
            ""
        } catch (_: ClassCastException) {
            ""
        }
        model.receiveShare(text)
    }

    private fun openLink(url: String): Boolean = launchExternal(
        Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE),
    )

    private fun dial(number: String): Boolean = launchExternal(
        Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)),
    )

    private fun requestContactImport() {
        val permission = Manifest.permission.READ_CONTACTS
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            model.importPhoneContacts()
        } else {
            contactsPermission.launch(permission)
        }
    }

    private fun searchTruecaller(number: String): Boolean = launchExternal(
        Intent(Intent.ACTION_PROCESS_TEXT)
            .setPackage(truecallerPackage)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_PROCESS_TEXT, number)
            .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true),
    )

    private fun openTruecallerApp(): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(truecallerPackage) ?: return false
        return launchExternal(intent)
    }

    private fun launchExternal(intent: Intent): Boolean = try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private fun pickContact() {
        model.beginContactPick()
        try {
            contactPicker.launch(Intent(Intent.ACTION_PICK).setType(Phone.CONTENT_TYPE))
        } catch (_: ActivityNotFoundException) {
            model.finishContactPick(null)
            model.report("This device has no phone contact picker. Enter the number manually.")
        } catch (_: SecurityException) {
            model.finishContactPick(null)
            model.report("This device blocked contact selection. Enter the number manually.")
        }
    }

    private suspend fun readContact(uri: Uri): PickedPhone? = withContext(Dispatchers.IO) {
        if (uri.scheme != "content") return@withContext null
        try {
            contentResolver.query(uri, arrayOf(Phone.NUMBER, Phone.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        PickedPhone(cursor.getString(0).orEmpty(), cursor.getString(1).orEmpty())
                    } else {
                        null
                    }
                }
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: SQLiteException) {
            null
        }
    }
}
