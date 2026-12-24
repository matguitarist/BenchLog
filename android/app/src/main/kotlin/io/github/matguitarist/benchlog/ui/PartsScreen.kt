package io.github.matguitarist.benchlog.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.matguitarist.benchlog.R
import io.github.matguitarist.benchlog.data.UiState
import io.github.matguitarist.benchlog.model.Part
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartsScreen(
    state: UiState,
    onSearchClick: () -> Unit,
    onNewPart: () -> Unit,
    showPartId: String?,
    onPartShown: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    // A part just added scrolls into view once the list has it
    LaunchedEffect(showPartId, state.parts) {
        val index = state.parts.indexOfFirst { it.id == showPartId }
        if (index < 0) return@LaunchedEffect
        listState.scrollToItem(index)
        onPartShown()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_parts)) },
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
            AddButton(stringResource(R.string.action_new_part), tag = "new_part_fab", onClick = onNewPart)
        }
    ) { innerPadding ->
        if (state.parts.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Text(
                    text = stringResource(R.string.parts_empty),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 88.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(state.parts, key = { it.id }) { part ->
                    PartCard(part, state.businessCountry)
                }
            }
        }
    }
}

@Composable
private fun PartCard(part: Part, country: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(16.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = part.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val details = listOf(part.sku, part.location)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (details.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (part.vendor.isNotBlank()) {
                    Text(
                        text = part.vendor,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.parts_in_stock, part.quantity),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (part.isLowStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                if (part.isLowStock) {
                    Spacer(Modifier.height(4.dp))
                    val warn = StatusInk.overdue()
                    SmallBadge(
                        text = stringResource(R.string.parts_low_stock),
                        background = warn.background,
                        foreground = warn.foreground
                    )
                }
                part.priceCents?.let { cents ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatCents(cents, country),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** In the business's currency: the app's own language ("fr") names no country, and would print "¤". */
internal fun formatCents(cents: Int, country: String): String {
    val locale = Locale.Builder().setLanguage(Locale.getDefault().language).setRegion(country).build()
    return NumberFormat.getCurrencyInstance(locale).format(cents / 100.0)
}
