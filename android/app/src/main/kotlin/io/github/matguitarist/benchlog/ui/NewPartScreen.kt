package io.github.matguitarist.benchlog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.matguitarist.benchlog.R
import io.github.matguitarist.benchlog.data.BenchStore
import io.github.matguitarist.benchlog.model.Money
import io.github.matguitarist.benchlog.model.PartCondition
import io.github.matguitarist.benchlog.model.PartInput
import io.github.matguitarist.benchlog.model.PartKind

@Composable
fun NewPartScreen(
    store: BenchStore,
    country: String,
    onBack: () -> Unit,
    onCreated: (String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(PartKind.PART) }
    var condition by rememberSaveable { mutableStateOf<PartCondition?>(null) }
    var quantity by rememberSaveable { mutableStateOf("") }
    var threshold by rememberSaveable { mutableStateOf("") }
    var cost by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var vendor by rememberSaveable { mutableStateOf("") }
    var sku by rememberSaveable { mutableStateOf("") }
    var barcode by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val nameFocus = remember { FocusRequester() }
    val costFocus = remember { FocusRequester() }
    val priceFocus = remember { FocusRequester() }
    val barcodeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { nameFocus.requestFocus() }

    val wholeUnits = Money.usesWholeUnits(country)
    val costIsValid = cost.isBlank() || PartInput.cents(cost, wholeUnits) != null
    val priceIsValid = price.isBlank() || PartInput.cents(price, wholeUnits) != null
    val barcodeIsValid = barcode.isBlank() || PartInput.barcode(barcode) != null
    val amountError = stringResource(if (wholeUnits) R.string.error_whole_amount else R.string.error_amount)

    FormScreen(
        title = stringResource(R.string.action_new_part),
        discardTitle = stringResource(R.string.discard_part_title),
        hasChanges = kind != PartKind.PART || condition != null ||
            listOf(name, quantity, threshold, cost, price, location, vendor, sku, barcode, notes).any { it.isNotBlank() },
        canSave = !saving,
        onBack = onBack,
        onSave = {
            val firstWrong = when {
                name.isBlank() -> nameFocus
                !costIsValid -> costFocus
                !priceIsValid -> priceFocus
                !barcodeIsValid -> barcodeFocus
                else -> null
            }
            if (firstWrong != null) {
                showErrors = true
                firstWrong.requestFocus()
            } else {
                saving = true
                store.createPart(
                    name = name,
                    kind = kind,
                    condition = condition,
                    sku = sku,
                    barcode = barcode,
                    vendor = vendor,
                    location = location,
                    costCents = PartInput.cents(cost, wholeUnits),
                    priceCents = PartInput.cents(price, wholeUnits),
                    quantity = quantity.toIntOrNull() ?: 0,
                    lowStockThreshold = threshold.toIntOrNull() ?: 0,
                    notes = notes,
                    onCreated = onCreated
                )
            }
        }
    ) {
        FormField(
            value = name,
            onValueChange = { name = it },
            label = stringResource(R.string.field_name),
            error = if (showErrors && name.isBlank()) stringResource(R.string.error_name_required) else null,
            capitalization = KeyboardCapitalization.Sentences,
            modifier = Modifier.focusRequester(nameFocus).testTag("part_name")
        )
        FormChoice(
            label = stringResource(R.string.field_kind),
            options = PartKind.entries.map { it to stringResource(partKindLabelRes(it)) },
            selected = kind,
            onSelect = { kind = it }
        )
        FormChoice(
            label = stringResource(R.string.field_condition),
            options = listOf<Pair<PartCondition?, String>>(null to stringResource(R.string.condition_not_set)) +
                PartCondition.entries.map { it to stringResource(partConditionLabelRes(it)) },
            selected = condition,
            onSelect = { condition = it }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormField(
                value = quantity,
                onValueChange = { quantity = it.filter { c -> c in '0'..'9' }.take(4) },
                label = stringResource(R.string.field_in_stock),
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f).testTag("part_quantity")
            )
            FormField(
                value = threshold,
                onValueChange = { threshold = it.filter { c -> c in '0'..'9' }.take(3) },
                label = stringResource(R.string.field_low_stock_threshold),
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormField(
                value = cost,
                onValueChange = { cost = it },
                label = stringResource(R.string.field_cost),
                error = if (showErrors && !costIsValid) amountError else null,
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f).focusRequester(costFocus).testTag("part_cost")
            )
            FormField(
                value = price,
                onValueChange = { price = it },
                label = stringResource(R.string.field_price),
                error = if (showErrors && !priceIsValid) amountError else null,
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f).focusRequester(priceFocus).testTag("part_price")
            )
        }
        FormField(
            value = location,
            onValueChange = { location = it },
            label = stringResource(R.string.field_location),
            hint = stringResource(R.string.hint_location),
            capitalization = KeyboardCapitalization.Sentences
        )
        FormField(
            value = vendor,
            onValueChange = { vendor = it },
            label = stringResource(R.string.field_vendor),
            capitalization = KeyboardCapitalization.Words
        )
        FormField(
            value = sku,
            onValueChange = { sku = it },
            label = stringResource(R.string.field_sku),
            capitalization = KeyboardCapitalization.Characters
        )
        FormField(
            value = barcode,
            onValueChange = { barcode = it },
            label = stringResource(R.string.field_barcode),
            hint = stringResource(R.string.hint_barcode),
            error = if (showErrors && !barcodeIsValid) stringResource(R.string.error_barcode) else null,
            keyboardType = KeyboardType.Number,
            modifier = Modifier.focusRequester(barcodeFocus)
        )
        FormField(
            value = notes,
            onValueChange = { notes = it },
            label = stringResource(R.string.field_notes),
            singleLine = false,
            minLines = 2,
            capitalization = KeyboardCapitalization.Sentences
        )
    }
}
