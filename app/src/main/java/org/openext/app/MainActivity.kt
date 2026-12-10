package org.openext.app

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()
    override fun attachBaseContext(newBase: Context) { super.attachBaseContext(Languages.wrap(newBase)) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); enableEdgeToEdge()
        setContent {
            val state by vm.ui.collectAsStateWithLifecycle()
            var fileName by remember { mutableStateOf("") }
            var fileTarget by remember { mutableStateOf<String?>(null) }
            var exportRows by remember { mutableStateOf(emptyList<Entry>()) }
            var contactAction by remember { mutableStateOf<Pair<String, String>?>(null) }
            val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) vm.previewFile(fileName, uri, fileTarget)
            }
            val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
                if (uri != null) vm.export(uri, exportRows)
                exportRows = emptyList()
            }
            fun perform(action: Pair<String, String>) {
                when (action.second) {
                    "on" -> vm.contacts(action.first, true)
                    "off" -> vm.contacts(action.first, false)
                    "delete" -> vm.remove(action.first)
                }
            }
            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
                val action = contactAction; contactAction = null
                if (action != null && result.values.all { it } && ManagedContacts(this).permitted()) perform(action)
                else vm.run { throw AppFailure("err_contacts_permission") }
            }
            val role = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.role() }
            val lifecycle = LocalLifecycleOwner.current
            DisposableEffect(lifecycle) {
                val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) vm.role() }
                lifecycle.lifecycle.addObserver(observer); onDispose { lifecycle.lifecycle.removeObserver(observer) }
            }
            OpenExtTheme {
                OpenExtScreen(state, vm::activate, vm::favorite, vm::refresh, vm::settings, vm::cancelPreview, vm::accept,
                    vm::clearMessage, vm::diagnose,
                    onFile = { name, target -> fileName = name; fileTarget = target; pick.launch(arrayOf("text/*", "application/octet-stream", "application/csv")) },
                    onUrl = vm::previewUrl,
                    onExport = { agenda -> exportRows = agenda.entries; export.launch("${agenda.name.replace(Regex("[^\\p{L}\\p{N}_-]"), "_")}.csv") },
                    onContacts = { id, enable ->
                        val action = id to if (enable) "on" else "off"
                        if (ManagedContacts(this).permitted()) perform(action)
                        else { contactAction = action; permission.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)) }
                    },
                    onDelete = { agenda ->
                        if (agenda.contacts && !ManagedContacts(this).permitted()) {
                            contactAction = agenda.id to "delete"
                            permission.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS))
                        } else vm.remove(agenda.id)
                    },
                    onRole = {
                        val manager = getSystemService(RoleManager::class.java)
                        if (manager?.isRoleAvailable(RoleManager.ROLE_CALL_REDIRECTION) == true)
                            role.launch(manager.createRequestRoleIntent(RoleManager.ROLE_CALL_REDIRECTION))
                    },
                    onLanguage = { tag -> Languages.set(this, tag); recreate() },
                    onDial = { value -> startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", value, null))) }
                )
            }
        }
    }
}
