package io.github.matguitarist.benchlog.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import io.github.matguitarist.benchlog.R
import io.github.matguitarist.benchlog.data.BenchStore

@Composable
fun NewCustomerScreen(
    store: BenchStore,
    onBack: () -> Unit,
    onCreated: (String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var firstNote by rememberSaveable { mutableStateOf("") }
    var pickedLanguage by rememberSaveable { mutableStateOf<String?>(null) }
    var defaultLanguage by rememberSaveable { mutableStateOf("fr") }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val nameFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        nameFocus.requestFocus()
        defaultLanguage = store.defaultDocumentsLanguage()
    }

    FormScreen(
        title = stringResource(R.string.create_new_customer),
        discardTitle = stringResource(R.string.discard_customer_title),
        hasChanges = pickedLanguage != null || listOf(name, phone, email, address, firstNote).any { it.isNotBlank() },
        canSave = !saving,
        onBack = onBack,
        onSave = {
            if (name.isBlank()) {
                showErrors = true
                nameFocus.requestFocus()
            } else {
                saving = true
                store.createCustomer(
                    name = name,
                    phone = phone,
                    email = email,
                    address = address,
                    documentsLanguage = pickedLanguage ?: defaultLanguage,
                    firstNote = firstNote,
                    onCreated = onCreated
                )
            }
        }
    ) {
        FormField(
            value = name,
            onValueChange = { name = it },
            label = stringResource(R.string.field_customer_name),
            error = if (showErrors && name.isBlank()) stringResource(R.string.error_customer_required) else null,
            capitalization = KeyboardCapitalization.Words,
            modifier = Modifier.focusRequester(nameFocus).testTag("customer_name")
        )
        FormField(
            value = phone,
            onValueChange = { phone = it },
            label = stringResource(R.string.field_phone),
            keyboardType = KeyboardType.Phone,
            modifier = Modifier.testTag("customer_phone")
        )
        FormField(
            value = email,
            onValueChange = { email = it },
            label = stringResource(R.string.field_email),
            keyboardType = KeyboardType.Email
        )
        FormField(
            value = address,
            onValueChange = { address = it },
            label = stringResource(R.string.field_address),
            singleLine = false,
            capitalization = KeyboardCapitalization.Words
        )
        FormField(
            value = firstNote,
            onValueChange = { firstNote = it },
            label = stringResource(R.string.field_notes),
            hint = stringResource(R.string.hint_first_note),
            singleLine = false,
            minLines = 2,
            capitalization = KeyboardCapitalization.Sentences,
            modifier = Modifier.testTag("customer_note")
        )
        FormChoice(
            label = stringResource(R.string.field_documents_language),
            options = listOf(
                "fr" to stringResource(R.string.documents_french),
                "en" to stringResource(R.string.documents_english)
            ),
            selected = pickedLanguage ?: defaultLanguage,
            onSelect = { pickedLanguage = it }
        )
    }
}
