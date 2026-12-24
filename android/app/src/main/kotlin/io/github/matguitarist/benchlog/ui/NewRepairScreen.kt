package io.github.matguitarist.benchlog.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.matguitarist.benchlog.R
import io.github.matguitarist.benchlog.data.BenchStore
import io.github.matguitarist.benchlog.data.UiState
import io.github.matguitarist.benchlog.model.Device
import io.github.matguitarist.benchlog.model.DeviceCategory

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewRepairScreen(
    state: UiState,
    store: BenchStore,
    onBack: () -> Unit,
    onCreated: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCustomerId by remember { mutableStateOf<String?>(null) }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var customerEmail by remember { mutableStateOf("") }

    var customerDevices by remember { mutableStateOf<List<Device>>(emptyList()) }
    var selectedDeviceId by remember { mutableStateOf<String?>(null) }
    var category by remember { mutableStateOf(DeviceCategory.PHONE) }
    var brand by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var revision by remember { mutableStateOf("") }
    var serial by remember { mutableStateOf("") }
    var colour by remember { mutableStateOf("") }
    var passcode by remember { mutableStateOf("") }
    var complaint by remember { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(selectedCustomerId) {
        val cid = selectedCustomerId
        customerDevices = if (cid != null) store.loadCustomerDevices(cid) else emptyList()
        selectedDeviceId = null
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.new_repair_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            if (selectedCustomerId == null && customerName.isBlank()) {
                                errorRes = R.string.error_customer_required
                                return@TextButton
                            }
                            if (selectedDeviceId == null && (brand.isBlank() || model.isBlank())) {
                                errorRes = R.string.error_device_required
                                return@TextButton
                            }
                            if (complaint.isBlank()) {
                                errorRes = R.string.error_complaint_required
                                return@TextButton
                            }
                            errorRes = null
                            store.createRepair(
                                existingCustomerId = selectedCustomerId,
                                customerName = customerName,
                                customerPhone = customerPhone,
                                customerEmail = customerEmail,
                                existingDeviceId = selectedDeviceId,
                                category = category,
                                brand = brand,
                                model = model,
                                revision = revision,
                                serial = serial,
                                colour = colour,
                                passcode = passcode,
                                complaint = complaint
                            ) { newId ->
                                if (newId == null) {
                                    errorRes = R.string.error_no_ticket_numbers
                                } else {
                                    onCreated(newId)
                                }
                            }
                        },
                        modifier = Modifier.testTag("save_new_repair_btn")
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            errorRes?.let { res ->
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(res),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Customer section
            Text(
                text = stringResource(R.string.section_customer),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            if (state.customers.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCustomerId == null,
                        onClick = { selectedCustomerId = null },
                        label = { Text(stringResource(R.string.create_new_customer)) }
                    )
                    state.customers.take(8).forEach { summary ->
                        FilterChip(
                            selected = selectedCustomerId == summary.customer.id,
                            onClick = { selectedCustomerId = summary.customer.id },
                            label = { Text(summary.customer.name) }
                        )
                    }
                }
            }

            if (selectedCustomerId == null) {
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text(stringResource(R.string.field_customer_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text(stringResource(R.string.field_phone)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customerEmail,
                    onValueChange = { customerEmail = it },
                    label = { Text(stringResource(R.string.field_email)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Device section
            Text(
                text = stringResource(R.string.section_device),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            if (customerDevices.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedDeviceId == null,
                        onClick = { selectedDeviceId = null },
                        label = { Text(stringResource(R.string.add_new_device)) }
                    )
                    customerDevices.forEach { dev ->
                        FilterChip(
                            selected = selectedDeviceId == dev.id,
                            onClick = { selectedDeviceId = dev.id },
                            label = { Text(dev.title) }
                        )
                    }
                }
            }

            if (selectedDeviceId == null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DeviceCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(stringResource(categoryLabelRes(cat))) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text(stringResource(R.string.field_brand)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text(stringResource(R.string.field_model)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = revision,
                        onValueChange = { revision = it },
                        label = { Text(stringResource(R.string.field_revision)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = colour,
                        onValueChange = { colour = it },
                        label = { Text(stringResource(R.string.field_colour)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = serial,
                    onValueChange = { serial = it },
                    label = { Text(stringResource(R.string.field_serial)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = passcode,
                    onValueChange = { passcode = it },
                    label = { Text(stringResource(R.string.field_passcode)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = stringResource(R.string.section_complaint),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedTextField(
                value = complaint,
                onValueChange = { complaint = it },
                label = { Text(stringResource(R.string.field_complaint)) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
