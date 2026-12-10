package org.openext.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.net.URI
import java.text.DateFormat
import java.util.Date

private val light = lightColorScheme(primary = Color(0xFF4F46E5), onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E7FF), onPrimaryContainer = Color(0xFF28206F),
    secondary = Color(0xFF006B63), secondaryContainer = Color(0xFFD8F5EC), onSecondaryContainer = Color(0xFF003C37),
    background = Color(0xFFF5F7FB), surface = Color.White, onSurface = Color(0xFF16233A),
    onBackground = Color(0xFF16233A), onSurfaceVariant = Color(0xFF536176), outlineVariant = Color(0xFFDCE3EF))
private val dark = darkColorScheme(primary = Color(0xFFBEB7FF), onPrimary = Color(0xFF211658),
    primaryContainer = Color(0xFF383062), onPrimaryContainer = Color(0xFFE9E7FF),
    secondary = Color(0xFF79D9C6), secondaryContainer = Color(0xFF104B46), onSecondaryContainer = Color(0xFFCDF5EA),
    background = Color(0xFF101727), surface = Color(0xFF1B2538), onSurface = Color(0xFFEDF1FC),
    onBackground = Color(0xFFEDF1FC), onSurfaceVariant = Color(0xFFBAC6DA), outlineVariant = Color(0xFF354359))
@Composable fun OpenExtTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) dark else light, content = content)
}
@Composable fun message(code: String, detail: String = ""): String {
    val context = LocalContext.current
    return context.getString(Messages.id(code), detail)
}
@Composable private fun intervalName(value: Long) = stringResource(when (value) {
    15L -> R.string.minutes_15; 60L -> R.string.hour_1; 360L -> R.string.hours_6
    720L -> R.string.hours_12; 1440L -> R.string.hours_24; else -> R.string.manual
})

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun OpenExtScreen(
    state: ScreenState,
    onActivate: (String) -> Unit = {}, onFavorite: (String, String) -> Unit = { _, _ -> },
    onRefresh: (String) -> Unit = {}, onSettings: (String, Long, Boolean) -> Unit = { _, _, _ -> },
    onCancelPreview: () -> Unit = {}, onAccept: () -> Unit = {}, onDismiss: () -> Unit = {},
    onDiagnose: (String) -> String? = { null }, onFile: (String, String?) -> Unit = { _, _ -> },
    onUrl: (String, String, String, Long, Boolean, String?) -> Unit = { _, _, _, _, _, _ -> },
    onExport: (Agenda) -> Unit = {}, onContacts: (String, Boolean) -> Unit = { _, _ -> },
    onDelete: (Agenda) -> Unit = {}, onRole: () -> Unit = {}, onLanguage: (String) -> Unit = {},
    onDial: (String) -> Unit = {}
) {
    var showImport by remember { mutableStateOf(false) }
    var replace by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var languageMenu by remember { mutableStateOf(false) }
    var diagnostics by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    var removeContacts by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var favorites by remember { mutableStateOf(false) }
    val dateLocale = LocalContext.current.resources.configuration.locales[0]
    val active = state.snapshot.active
    Scaffold(containerColor = MaterialTheme.colorScheme.background, contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { TopAppBar(title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primary) {
                    Icon(Icons.Outlined.PhoneForwarded, null, Modifier.padding(10.dp).size(24.dp), tint = MaterialTheme.colorScheme.onPrimary)
                }
                Column {
                    Text("OpenExt", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.brand_caption), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background), actions = {
            IconButton(onClick = { languageMenu = true }) { Icon(Icons.Outlined.Language, stringResource(R.string.language)) }
            DropdownMenu(expanded = languageMenu, onDismissRequest = { languageMenu = false }) {
                listOf("system" to stringResource(R.string.system), "es" to "Español", "en" to "English").forEach { (tag, label) ->
                    DropdownMenuItem(text = { Text(label) }, onClick = { languageMenu = false; onLanguage(tag) })
                }
            }
            IconButton(onClick = { showHelp = true }) { Icon(Icons.Outlined.HelpOutline, stringResource(R.string.help)) }
        }) }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Text(stringResource(R.string.app_subtitle), style = if (active == null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (active == null) Text(stringResource(R.string.empty_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { replace = false; showImport = true }, enabled = !state.busy, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.add))
                }
            }
            if (state.snapshot.agendas.isNotEmpty()) item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.snapshot.agendas, key = { it.id }) { agenda ->
                        FilterChip(selected = agenda.id == active?.id, enabled = !state.busy, onClick = { onActivate(agenda.id) },
                            label = { Text(agenda.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp)) })
                    }
                }
            }
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(if (state.role == 1) Icons.Outlined.CheckCircle else Icons.Outlined.PhoneForwarded, null, tint = MaterialTheme.colorScheme.secondary)
                            Text(stringResource(if (state.role == 1) R.string.role_active else R.string.role_inactive), fontWeight = FontWeight.Bold)
                        }
                        if (state.role != 1) Text(stringResource(if (state.role < 0) R.string.role_unavailable else R.string.role_info), style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.role == 0) Button(onClick = onRole) { Text(stringResource(R.string.activate)) }
                            TextButton(onClick = { diagnostics = true }) { Text(stringResource(R.string.diagnostics)) }
                        }
                    }
                }
            }
            if (state.busy) item { Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp); Spacer(Modifier.width(12.dp)); Text(stringResource(R.string.busy))
            } }
            state.message?.let { code -> item {
                Surface(color = if (code.startsWith("err_")) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(message(code, state.detail), Modifier.weight(1f).padding(vertical = 12.dp), style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, stringResource(R.string.close)) }
                    }
                }
            } }
            if (active != null) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(active.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text(if (active.url.isEmpty()) stringResource(R.string.local_source) else runCatching { URI(active.url).host }.getOrDefault("HTTPS"),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { showSettings = true }, enabled = !state.busy) { Icon(Icons.Outlined.Settings, stringResource(R.string.settings)) }
                            }
                            Text(if (active.checked == 0L) stringResource(R.string.never) else stringResource(R.string.checked,
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, dateLocale).format(Date(active.checked))),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (active.url.isNotEmpty()) {
                                Text(intervalName(active.interval), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onRefresh(active.id) }, enabled = !state.busy) { Text(stringResource(R.string.refresh)) }
                                    OutlinedButton(onClick = { onExport(active) }, enabled = !state.busy) { Text(stringResource(R.string.export)) }
                                }
                            } else OutlinedButton(onClick = { onExport(active) }, enabled = !state.busy) { Text(stringResource(R.string.export)) }
                            if (active.error.isNotEmpty()) Text(message(active.error), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.directory), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.rows_count, active.entries.size), color = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                        placeholder = { Text(stringResource(R.string.search)) }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        shape = RoundedCornerShape(16.dp))
                    FilterChip(favorites, { favorites = !favorites }, label = { Text(stringResource(R.string.favorites)) },
                        leadingIcon = { Icon(Icons.Filled.Star, null, Modifier.size(16.dp)) })
                }
                val visible = active.entries.filter {
                    (!favorites || it.extension in active.favorites) && (query.isBlank() || it.name.contains(query.trim(), true) || it.extension.contains(query.trim()) || it.number.contains(query.trim()))
                }
                if (visible.isEmpty()) item { Text(stringResource(if (active.entries.isEmpty()) R.string.empty_rows else R.string.no_results), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(visible, key = { it.extension }) { entry ->
                    Surface(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), color = MaterialTheme.colorScheme.surface) {
                        Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                Text(entry.extension, Modifier.padding(12.dp), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.titleMedium)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                Text(entry.number, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onFavorite(active.id, entry.extension) }, enabled = !state.busy) {
                                Icon(if (entry.extension in active.favorites) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    stringResource(R.string.favorite), tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onDial(entry.number) }) { Icon(Icons.Outlined.Call, stringResource(R.string.call), tint = MaterialTheme.colorScheme.secondary) }
                        }
                    }
                }
                item { Text(stringResource(R.string.offline_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
    if (showImport) ImportDialog(active.takeIf { replace }, state.busy, onDismiss = { showImport = false }, onFile = { name, target ->
        showImport = false; onFile(name, target)
    }, onUrl = { name, url, token, interval, wifi, target -> showImport = false; onUrl(name, url, token, interval, wifi, target) })
    state.pending?.let { preview -> PreviewDialog(preview, state.busy, onCancelPreview, onAccept) }
    if (showSettings && active != null) SettingsDialog(active, onDismiss = { showSettings = false }, onSave = { interval, wifi ->
        showSettings = false; onSettings(active.id, interval, wifi)
    }, onContacts = { showSettings = false; onContacts(active.id, true) }, onRemoveContacts = { showSettings = false; removeContacts = true },
        onReplace = { showSettings = false; replace = true; showImport = true }, onDelete = { showSettings = false; delete = true })
    if (delete && active != null) ConfirmDialog(R.string.delete_title, R.string.delete_body, { delete = false }, { delete = false; onDelete(active) })
    if (removeContacts && active != null) ConfirmDialog(R.string.remove_contacts_title, R.string.remove_contacts_body,
        { removeContacts = false }, { removeContacts = false; onContacts(active.id, false) })
    if (diagnostics) DiagnosticsDialog(state.role, onDiagnose) { diagnostics = false }
    if (showHelp) AlertDialog(onDismissRequest = { showHelp = false }, title = { Text(stringResource(R.string.help)) }, text = {
        Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.help_body)); Text(stringResource(R.string.csv_example), fontWeight = FontWeight.Bold)
            Text("name,extension,phone\nReception,3000,+34928123456", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
        }
    }, confirmButton = { TextButton(onClick = { showHelp = false }) { Text(stringResource(R.string.close)) } })
}

@Composable private fun IntervalField(value: Long, onChange: (Long) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(stringResource(R.string.interval), style = MaterialTheme.typography.labelMedium)
        OutlinedButton(onClick = { expanded = true }) { Text(intervalName(value)) }
        DropdownMenu(expanded, { expanded = false }) {
            listOf(0L, 15L, 60L, 360L, 720L, 1440L).forEach { minutes ->
                DropdownMenuItem(text = { Text(intervalName(minutes)) }, onClick = { expanded = false; onChange(minutes) })
            }
        }
    }
}
@Composable private fun ImportDialog(existing: Agenda?, busy: Boolean, onDismiss: () -> Unit,
    onFile: (String, String?) -> Unit, onUrl: (String, String, String, Long, Boolean, String?) -> Unit) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var online by remember { mutableStateOf(existing?.url?.isNotEmpty() == true) }
    var url by remember { mutableStateOf(existing?.url.orEmpty()) }
    var token by remember { mutableStateOf("") }
    var interval by remember { mutableStateOf(existing?.interval ?: 1440L) }
    var wifi by remember { mutableStateOf(existing?.wifiOnly ?: false) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(if (existing == null) R.string.add else R.string.replace)) }, text = {
        Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!online, { online = false }, label = { Text(stringResource(R.string.from_file)) })
                FilterChip(online, { online = true }, label = { Text(stringResource(R.string.from_url)) })
            }
            if (online) {
                OutlinedTextField(url, { url = it }, label = { Text(stringResource(R.string.url)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                Text(stringResource(R.string.url_hint), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(token, { token = it }, label = { Text(stringResource(R.string.token)) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                IntervalField(interval) { interval = it }
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(wifi, { wifi = it }); Text(stringResource(R.string.wifi)) }
            }
            if (existing != null) Text(stringResource(R.string.replace_warning), style = MaterialTheme.typography.bodySmall)
        }
    }, confirmButton = { TextButton(enabled = !busy && name.isNotBlank() && (!online || url.isNotBlank()), onClick = {
        if (online) onUrl(name, url, token, interval, wifi, existing?.id) else onFile(name, existing?.id)
    }) { Text(stringResource(if (online) R.string.download else R.string.import_file)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } })
}
@Composable private fun PreviewDialog(pending: PendingImport, busy: Boolean, cancel: () -> Unit, accept: () -> Unit) {
    AlertDialog(onDismissRequest = { if (!busy) cancel() }, title = { Text(stringResource(R.string.preview)) }, text = {
        Column(Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(pending.name, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.preview_valid, pending.report.entries.size))
            if (pending.targetId != null) Text(stringResource(R.string.replace_warning), color = MaterialTheme.colorScheme.primary)
            if (pending.report.entries.isEmpty() && pending.report.valid) Text(stringResource(R.string.empty_warning), color = MaterialTheme.colorScheme.error)
            if (pending.report.duplicates > 0) Text(stringResource(R.string.preview_duplicates, pending.report.duplicates))
            if (!pending.report.valid) {
                Text(stringResource(R.string.preview_errors, pending.report.issues.size), color = MaterialTheme.colorScheme.error)
                pending.report.issues.take(12).forEach { issue -> Text(stringResource(R.string.line_error, issue.line, message("issue_${issue.code}")), style = MaterialTheme.typography.bodySmall) }
            }
            pending.report.entries.take(12).forEach { Text("${it.name}\n${it.extension} → ${it.number}", style = MaterialTheme.typography.bodySmall) }
        }
    }, confirmButton = { TextButton(onClick = accept, enabled = pending.report.valid && !busy) { Text(stringResource(R.string.confirm_import)) } },
        dismissButton = { TextButton(onClick = cancel, enabled = !busy) { Text(stringResource(R.string.cancel)) } })
}
@Composable private fun SettingsDialog(agenda: Agenda, onDismiss: () -> Unit, onSave: (Long, Boolean) -> Unit,
    onContacts: () -> Unit, onRemoveContacts: () -> Unit, onReplace: () -> Unit, onDelete: () -> Unit) {
    var interval by remember { mutableStateOf(agenda.interval) }; var wifi by remember { mutableStateOf(agenda.wifiOnly) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.settings)) }, text = {
        Column(Modifier.heightIn(max = 490.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(agenda.name, fontWeight = FontWeight.Bold)
            if (agenda.url.isNotEmpty()) {
                IntervalField(interval) { interval = it }
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(wifi, { wifi = it }); Text(stringResource(R.string.wifi)) }
                Text(stringResource(R.string.schedule_note), style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
            Text(stringResource(R.string.contacts), fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.contacts_info), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = onContacts) { Text(stringResource(R.string.add_contacts)) }
            if (agenda.contacts) TextButton(onClick = onRemoveContacts) { Text(stringResource(R.string.remove_contacts)) }
            HorizontalDivider()
            TextButton(onClick = onReplace) { Text(stringResource(R.string.replace)) }
            TextButton(onClick = onDelete) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
        }
    }, confirmButton = { TextButton(onClick = { onSave(interval, wifi) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } })
}
@Composable private fun ConfirmDialog(title: Int, body: Int, cancel: () -> Unit, accept: () -> Unit) {
    AlertDialog(onDismissRequest = cancel, title = { Text(stringResource(title)) }, text = { Text(stringResource(body)) },
        confirmButton = { TextButton(onClick = accept) { Text(stringResource(R.string.done)) } },
        dismissButton = { TextButton(onClick = cancel) { Text(stringResource(R.string.cancel)) } })
}
@Composable private fun DiagnosticsDialog(role: Int, resolve: (String) -> String?, close: () -> Unit) {
    var value by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = close, title = { Text(stringResource(R.string.diagnostics)) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(if (role == 1) R.string.role_active else if (role < 0) R.string.role_unavailable else R.string.role_inactive))
            OutlinedTextField(value, { value = it }, label = { Text(stringResource(R.string.extension)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            if (value.isNotEmpty()) Text(resolve(value) ?: stringResource(R.string.no_match), fontFamily = FontFamily.Monospace)
        }
    }, confirmButton = { TextButton(onClick = close) { Text(stringResource(R.string.close)) } })
}
