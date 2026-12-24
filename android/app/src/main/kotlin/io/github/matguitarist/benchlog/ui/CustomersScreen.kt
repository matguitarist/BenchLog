package io.github.matguitarist.benchlog.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.matguitarist.benchlog.R
import io.github.matguitarist.benchlog.data.BenchStore
import io.github.matguitarist.benchlog.data.UiState
import io.github.matguitarist.benchlog.model.CustomerSummary
import io.github.matguitarist.benchlog.model.RepairRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(
    state: UiState,
    store: BenchStore,
    onSearchClick: () -> Unit,
    onRepairClick: (String) -> Unit,
    onNewCustomer: () -> Unit,
    openCustomerId: String?,
    onCustomerOpened: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedCustomer by remember { mutableStateOf<CustomerSummary?>(null) }
    var customerRepairs by remember { mutableStateOf<List<RepairRow>>(emptyList()) }

    LaunchedEffect(selectedCustomer?.customer?.id) {
        val cid = selectedCustomer?.customer?.id
        customerRepairs = if (cid != null) store.loadCustomerRepairs(cid) else emptyList()
    }

    // A customer just added opens once the list has them
    LaunchedEffect(openCustomerId, state.customers) {
        val added = state.customers.firstOrNull { it.customer.id == openCustomerId } ?: return@LaunchedEffect
        selectedCustomer = added
        onCustomerOpened()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_customers)) },
                actions = {
                    IconButton(onClick = onSearchClick) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.nav_search)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            AddButton(stringResource(R.string.create_new_customer), tag = "new_customer_fab", onClick = onNewCustomer)
        }
    ) { innerPadding ->
        if (state.customers.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Text(
                    text = stringResource(R.string.customers_empty),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 88.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(state.customers, key = { it.customer.id }) { summary ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedCustomer = summary }
                            .testTag("customer_${summary.customer.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = summary.customer.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val contact = listOf(summary.customer.phone, summary.customer.email)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                if (contact.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = contact,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                val devText = pluralStringResource(R.plurals.device_count, summary.deviceCount, summary.deviceCount)
                                val repText = pluralStringResource(R.plurals.repair_count, summary.openRepairCount, summary.openRepairCount)
                                Text(
                                    text = "$devText · $repText",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (summary.customer.phone.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${summary.customer.phone}")))
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = stringResource(R.string.action_call),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedCustomer?.let { summary ->
        ModalBottomSheet(
            onDismissRequest = { selectedCustomer = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = summary.customer.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (summary.customer.phone.isNotBlank()) {
                    Text(
                        text = summary.customer.phone,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (summary.customer.email.isNotBlank()) {
                    Text(
                        text = summary.customer.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (summary.customer.phone.isNotBlank()) {
                        FilledTonalButton(onClick = {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${summary.customer.phone}")))
                        }) {
                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_call))
                        }
                        FilledTonalButton(onClick = {
                            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${summary.customer.phone}")))
                        }) {
                            Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_sms))
                        }
                    }
                    if (summary.customer.email.isNotBlank()) {
                        FilledTonalButton(onClick = {
                            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${summary.customer.email}")))
                        }) {
                            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_email))
                        }
                    }
                }
                if (customerRepairs.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.nav_repairs),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    customerRepairs.forEach { row ->
                        ListItem(
                            headlineContent = { Text("${row.repair.ticketLabel} · ${row.device.title}") },
                            supportingContent = { Text(row.repair.complaint, maxLines = 1) },
                            trailingContent = { StatusPill(row.repair.status) },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.clickable {
                                selectedCustomer = null
                                onRepairClick(row.repair.id)
                            }
                        )
                    }
                }
            }
        }
    }
}
