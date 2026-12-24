package io.github.matguitarist.benchlog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.matguitarist.androidlib.qr.QrScanResult
import io.github.matguitarist.androidlib.qr.QrScanner
import io.github.matguitarist.benchlog.BuildConfig
import io.github.matguitarist.benchlog.Language
import io.github.matguitarist.benchlog.R
import io.github.matguitarist.benchlog.data.BenchStore
import io.github.matguitarist.benchlog.data.UiState
import io.github.matguitarist.benchlog.sync.SyncSetupUri
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: UiState,
    store: BenchStore,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var serverUrl by remember(state.serverUrl) { mutableStateOf(state.serverUrl) }
    var token by remember(state.token) { mutableStateOf(state.token) }
    var recoveryCode by remember(state.recoveryCode) { mutableStateOf(state.recoveryCode) }
    var localErrorRes by remember { mutableStateOf<Int?>(null) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_settings)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Server & Sync group
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.settings_sync),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        SmallBadge(
                            text = stringResource(if (state.isConnected) R.string.sync_connected else R.string.sync_not_connected),
                            background = if (state.isConnected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            foreground = if (state.isConnected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text(stringResource(R.string.settings_server_url)) },
                        placeholder = { Text(stringResource(R.string.settings_server_url_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_server_url")
                    )

                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text(stringResource(R.string.settings_token)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_token")
                    )

                    OutlinedTextField(
                        value = recoveryCode,
                        onValueChange = { recoveryCode = it },
                        label = { Text(stringResource(R.string.settings_library_key)) },
                        placeholder = { Text(stringResource(R.string.settings_library_key_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_library_key")
                    )

                    val resolvedError: String? = when {
                        localErrorRes != null -> stringResource(localErrorRes!!)
                        state.errorMessage == "invalid_key" -> stringResource(R.string.sync_error_key)
                        state.errorMessage == "unauthorized" -> stringResource(R.string.sync_error_unauthorized)
                        state.errorMessage == "wrong_key" -> stringResource(R.string.sync_error_wrong_key)
                        state.errorMessage == "secrets_unreadable" -> stringResource(R.string.sync_error_secrets_unreadable)
                        state.errorMessage == "secrets_unsaved" -> stringResource(R.string.sync_error_secrets_unsaved)
                        state.errorMessage != null -> stringResource(R.string.sync_error_unreachable, state.errorMessage)
                        else -> null
                    }
                    if (resolvedError != null) {
                        Text(
                            text = resolvedError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (state.isConnected) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { store.syncNow() },
                                enabled = !state.isSyncing,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(if (state.isSyncing) R.string.status_syncing else R.string.action_sync_now))
                            }
                            OutlinedButton(
                                onClick = { store.disconnect() },
                                enabled = !state.isSyncing
                            ) {
                                Text(stringResource(R.string.action_disconnect))
                            }
                        }
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    QrScanner.scan(context) { result ->
                                        when (result) {
                                            is QrScanResult.Scanned -> {
                                                val parsed = SyncSetupUri.parse(result.rawValue)
                                                if (parsed == null) {
                                                    localErrorRes = R.string.sync_error_qr
                                                } else {
                                                    localErrorRes = null
                                                    serverUrl = parsed.serverUrl
                                                    token = parsed.token
                                                    recoveryCode = parsed.recoveryCode
                                                    store.connect(parsed.serverUrl, parsed.token, parsed.recoveryCode, join = false)
                                                }
                                            }
                                            QrScanResult.Cancelled -> Unit
                                            is QrScanResult.Failed -> localErrorRes = R.string.sync_error_qr
                                        }
                                    }
                                },
                                enabled = !state.isSyncing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scan_qr_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.QrCodeScanner,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_scan_qr))
                            }
                            Button(
                                onClick = {
                                    when {
                                        !serverUrl.trim().startsWith("http") -> localErrorRes = R.string.sync_error_url
                                        token.isBlank() -> localErrorRes = R.string.sync_error_token
                                        else -> {
                                            localErrorRes = null
                                            store.connect(serverUrl, token, recoveryCode, join = false)
                                        }
                                    }
                                },
                                enabled = !state.isSyncing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("connect_btn")
                            ) {
                                Text(stringResource(if (state.isSyncing) R.string.status_syncing else R.string.action_connect))
                            }
                        }
                    }

                    if (state.isConnected) {
                        val syncedLabel = state.lastSyncedEpoch?.let { sec ->
                            val dt = Instant.ofEpochMilli((sec * 1000).toLong()).atZone(ZoneId.systemDefault())
                            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(dt)
                        } ?: stringResource(R.string.sync_never)
                        Text(
                            text = stringResource(R.string.sync_last_synced, syncedLabel),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.sync_reserved_tickets, state.reservedTickets),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        state.lastSyncReport?.let { rep ->
                            Text(
                                text = stringResource(R.string.sync_result_summary, rep.pushed, rep.pulled),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Appearance group
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_appearance),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.settings_accent),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Accent.entries.forEach { accent ->
                            val selected = state.accentId == accent.id
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { store.setAccent(accent.id) }
                                    .testTag("accent_${accent.id}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(accent.base))
                                        .then(
                                            if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                            else Modifier
                                        )
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = stringResource(accent.labelRes),
                                            tint = if (accent.darkTextOnBase) Color(0xFF16161C) else Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    var language by remember { mutableStateOf(Language.current(context)) }
                    Text(
                        text = stringResource(R.string.settings_language),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Language.all.forEach { tag ->
                            FilterChip(
                                selected = language == tag,
                                onClick = {
                                    language = tag
                                    Language.choose(context, tag)
                                },
                                // Languages name themselves, so they're never translated.
                                label = {
                                    Text(
                                        when (tag) {
                                            "en" -> "English"
                                            "fr" -> "Français"
                                            else -> stringResource(R.string.language_system)
                                        }
                                    )
                                },
                                modifier = Modifier.testTag("lang:${tag.ifEmpty { "system" }}")
                            )
                        }
                    }
                }
            }

            // About group
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_about),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    // Confirm replacing local library when server holds another library
    state.pendingReplaceRows?.let { rows ->
        AlertDialog(
            onDismissRequest = { store.dismissReplacePrompt() },
            title = { Text(stringResource(R.string.sync_confirm_replace_title)) },
            text = { Text(stringResource(R.string.sync_confirm_replace_body, rows)) },
            confirmButton = {
                TextButton(
                    onClick = { store.connect(serverUrl, token, recoveryCode, join = true) }
                ) {
                    Text(stringResource(R.string.sync_confirm_replace_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { store.dismissReplacePrompt() }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
