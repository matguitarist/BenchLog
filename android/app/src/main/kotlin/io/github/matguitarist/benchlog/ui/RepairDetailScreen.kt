package io.github.matguitarist.benchlog.ui

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.matguitarist.benchlog.R
import io.github.matguitarist.benchlog.data.BenchStore
import io.github.matguitarist.benchlog.model.*
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepairDetailScreen(
    repairId: String,
    store: BenchStore,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var detail by remember { mutableStateOf<RepairDetail?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var showStatusSheet by remember { mutableStateOf(false) }
    var showPasscode by remember { mutableStateOf(false) }
    var editingDiagnosis by remember { mutableStateOf(false) }
    var diagnosisDraft by remember { mutableStateOf("") }
    var noteDraft by remember { mutableStateOf("") }
    var viewingAttachment by remember { mutableStateOf<Attachment?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    val snackbarHost = remember { SnackbarHostState() }

    val photoAddedMsg = stringResource(R.string.photo_added)
    val noteAddedMsg = stringResource(R.string.note_added)
    val statusUpdatedMsg = stringResource(R.string.status_updated)

    LaunchedEffect(repairId, reloadKey) {
        detail = store.loadRepairDetail(repairId)
        detail?.let { if (!editingDiagnosis) diagnosisDraft = it.row.repair.diagnosis }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) {
            store.addPhotoFromUri(repairId, uri, "IMG_${System.currentTimeMillis()}.jpg") { added ->
                if (added) {
                    reloadKey++
                }
            }
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            store.addPhotoFromUri(repairId, uri, "PHOTO_${System.currentTimeMillis()}.jpg") { added ->
                if (added) {
                    reloadKey++
                }
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            TopAppBar(
                title = {
                    val row = detail?.row
                    if (row != null) {
                        Column {
                            Text(
                                text = row.repair.ticketLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = row.device.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        val current = detail
        if (current == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val repair = current.row.repair
        val device = current.row.device
        val customer = current.row.customer

        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Status & Quick Actions
            item {
                SectionCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.section_status),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            StatusPill(status = repair.status, isShop = customer.isShop)
                            current.row.warrantyOfTicket?.let { wt ->
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.warranty_of_ticket, wt),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = { showStatusSheet = true },
                            modifier = Modifier.testTag("change_status_btn")
                        ) {
                            Text(stringResource(R.string.action_change_status))
                        }
                    }
                }
            }

            // Photos (Hero feature for Pixel!)
            item {
                SectionCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.section_photos),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilledTonalIconButton(
                                onClick = {
                                    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                                    val file = File(dir, "${UUID.randomUUID()}.jpg")
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        file
                                    )
                                    pendingCameraUri = uri
                                    takePictureLauncher.launch(uri)
                                },
                                modifier = Modifier.testTag("take_photo_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhotoCamera,
                                    contentDescription = stringResource(R.string.action_take_photo)
                                )
                            }
                            IconButton(
                                onClick = { pickPhotoLauncher.launch("image/*") },
                                modifier = Modifier.testTag("choose_photo_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhotoLibrary,
                                    contentDescription = stringResource(R.string.action_choose_photo)
                                )
                            }
                        }
                    }

                    val photos = current.attachments.filter { it.isImage }
                    if (photos.isEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.photos_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(photos, key = { it.id }) { att ->
                                val file = store.db.fileFor(att)
                                val thumb = remember(file.absolutePath, file.length()) {
                                    if (file.exists()) {
                                        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                                        BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
                                    } else null
                                }
                                Box(
                                    modifier = Modifier
                                        .size(104.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { viewingAttachment = att }
                                ) {
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb,
                                            contentDescription = att.originalName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Filled.Image, contentDescription = null)
                                            }
                                        }
                                    }
                                    SmallBadge(
                                        text = stringResource(attachmentKindLabelRes(att.kind)),
                                        background = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                        foreground = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Complaint & Diagnosis
            item {
                SectionCard {
                    Text(
                        text = stringResource(R.string.section_complaint),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = repair.complaint,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.section_diagnosis),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (!editingDiagnosis) {
                            TextButton(onClick = { editingDiagnosis = true }) {
                                Text(stringResource(R.string.action_edit_diagnosis))
                            }
                        }
                    }
                    if (editingDiagnosis) {
                        OutlinedTextField(
                            value = diagnosisDraft,
                            onValueChange = { diagnosisDraft = it },
                            placeholder = { Text(stringResource(R.string.hint_diagnosis)) },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TextButton(onClick = {
                                diagnosisDraft = repair.diagnosis
                                editingDiagnosis = false
                            }) {
                                Text(stringResource(R.string.action_cancel))
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = {
                                store.updateDiagnosis(repairId, diagnosisDraft) {
                                    editingDiagnosis = false
                                    reloadKey++
                                }
                            }) {
                                Text(stringResource(R.string.action_save))
                            }
                        }
                    } else if (repair.diagnosis.isNotBlank()) {
                        Text(
                            text = repair.diagnosis,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.hint_diagnosis),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Device & Passcode
            item {
                SectionCard {
                    Text(
                        text = stringResource(R.string.section_device),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = device.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    if (device.serial.isNotBlank()) {
                        DetailLine(stringResource(R.string.field_serial), device.serial)
                    }
                    if (device.colour.isNotBlank()) {
                        DetailLine(stringResource(R.string.field_colour), device.colour)
                    }
                    if (device.condition.isNotBlank()) {
                        DetailLine(stringResource(R.string.field_condition), device.condition)
                    }
                    if (device.passcode.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.field_passcode),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (showPasscode) {
                                        if (device.passcodeIsPattern) stringResource(R.string.passcode_pattern_label, device.passcode)
                                        else device.passcode
                                    } else "••••••",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            TextButton(
                                onClick = { showPasscode = !showPasscode },
                                modifier = Modifier.testTag("toggle_passcode_btn")
                            ) {
                                Text(
                                    stringResource(
                                        if (showPasscode) R.string.action_hide_passcode
                                        else R.string.action_show_passcode
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Customer
            if (!customer.isShop) {
                item {
                    SectionCard {
                        Text(
                            text = stringResource(R.string.section_customer),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = customer.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        if (customer.phone.isNotBlank()) {
                            Text(
                                text = customer.phone,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (customer.email.isNotBlank()) {
                            Text(
                                text = customer.email,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (customer.phone.isNotBlank() || customer.email.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (customer.phone.isNotBlank()) {
                                    FilledTonalButton(onClick = {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${customer.phone}")))
                                    }) {
                                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_call))
                                    }
                                    FilledTonalButton(onClick = {
                                        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${customer.phone}")))
                                    }) {
                                        Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_sms))
                                    }
                                }
                                if (customer.email.isNotBlank()) {
                                    FilledTonalButton(onClick = {
                                        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${customer.email}")))
                                    }) {
                                        Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_email))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Parts on this repair
            if (current.parts.isNotEmpty()) {
                item {
                    SectionCard {
                        Text(
                            text = stringResource(R.string.section_parts),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(8.dp))
                        current.parts.forEachIndexed { idx, partUse ->
                            if (idx > 0) HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (partUse.quantity > 1) "${partUse.quantity} × ${partUse.name}" else partUse.name,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    if (partUse.vendor.isNotBlank()) {
                                        Text(
                                            text = partUse.vendor,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                SmallBadge(
                                    text = stringResource(partUseStatusLabelRes(partUse.status)),
                                    background = MaterialTheme.colorScheme.secondaryContainer,
                                    foreground = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Timeline & Add Note
            item {
                SectionCard {
                    Text(
                        text = stringResource(R.string.section_timeline),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it },
                            placeholder = { Text(stringResource(R.string.hint_note)) },
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("note_input")
                        )
                        FilledIconButton(
                            onClick = {
                                val text = noteDraft
                                if (text.isNotBlank()) {
                                    noteDraft = ""
                                    store.addNote(repairId, text) { reloadKey++ }
                                }
                            },
                            enabled = noteDraft.isNotBlank(),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("send_note_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.action_add_note)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    if (current.notes.isEmpty()) {
                        Text(
                            text = stringResource(R.string.timeline_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        current.notes.forEachIndexed { idx, note ->
                            if (idx > 0) HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            val body = when (note.kind) {
                                NoteKind.STATUS -> {
                                    val st = RepairStatus.fromRaw(note.text)
                                    stringResource(R.string.status_note_prefix, stringResource(statusLabelRes(st, customer.isShop)))
                                }
                                NoteKind.ESTIMATE -> stringResource(
                                    if (note.text == "approved") R.string.estimate_note_approved
                                    else R.string.estimate_note_refused
                                )
                                NoteKind.TEXT -> note.text
                            }
                            Column {
                                Text(
                                    text = body,
                                    style = if (note.kind == NoteKind.TEXT) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelLarge,
                                    color = if (note.kind == NoteKind.TEXT) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = BenchDate.formatShort(note.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStatusSheet) {
        val current = detail
        ModalBottomSheet(
            onDismissRequest = { showStatusSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = stringResource(R.string.action_change_status),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                RepairStatus.entries.forEach { st ->
                    val selected = current?.row?.repair?.status == st
                    ListItem(
                        headlineContent = {
                            Text(
                                text = stringResource(statusLabelRes(st, current?.row?.customer?.isShop == true)),
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        trailingContent = {
                            if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showStatusSheet = false
                                store.updateRepairStatus(repairId, st) { reloadKey++ }
                            }
                    )
                }
            }
        }
    }

    viewingAttachment?.let { att ->
        PhotoViewerDialog(
            file = store.db.fileFor(att),
            title = att.originalName,
            onDismiss = { viewingAttachment = null }
        )
    }
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Spacer(Modifier.height(6.dp))
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Text(
        text = value,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface
    )
}
