package io.github.matguitarist.benchlog

import android.app.UiModeManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import io.github.matguitarist.benchlog.data.BenchStore
import io.github.matguitarist.benchlog.ui.*

private enum class Tab { REPAIRS, CUSTOMERS, PARTS, SETTINGS }

class MainActivity : ComponentActivity() {

    private lateinit var store: BenchStore

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Language.wrap(newBase))
    }

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Test-copy extras used by tools/snap-android.sh (never used on real data)
        val nightExtra = if (BuildConfig.DEBUG) intent.getStringExtra("night") else null
        if (nightExtra != null) {
            val uiMode = getSystemService(UiModeManager::class.java)
            uiMode?.setApplicationNightMode(
                if (nightExtra == "yes") UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO
            )
        }
        val dbName = (if (BuildConfig.DEBUG) intent.getStringExtra("store") else null) ?: "benchlog.sqlite"
        val seedSample = BuildConfig.DEBUG && intent.getStringExtra("seed") == "1"
        val initialPage = if (BuildConfig.DEBUG) intent.getStringExtra("page") else null

        store = BenchStore(this, dbName = dbName, seedSample = seedSample)

        setContent {
            val state by store.state.collectAsState()
            val darkOverride = when (nightExtra) {
                "yes" -> true
                "no" -> false
                else -> isSystemInDarkTheme()
            }

            var activeTab by rememberSaveable {
                mutableStateOf(
                    when (initialPage) {
                        "customers" -> Tab.CUSTOMERS
                        "parts" -> Tab.PARTS
                        "settings" -> Tab.SETTINGS
                        else -> Tab.REPAIRS
                    }
                )
            }
            var openRepairId by remember { mutableStateOf<String?>(null) }
            var creatingRepair by remember { mutableStateOf(initialPage == "new") }
            var creatingCustomer by rememberSaveable { mutableStateOf(initialPage == "newcustomer") }
            var creatingPart by rememberSaveable { mutableStateOf(initialPage == "newpart") }
            var addedCustomerId by rememberSaveable { mutableStateOf<String?>(null) }
            var addedPartId by rememberSaveable { mutableStateOf<String?>(null) }
            var searching by remember { mutableStateOf(initialPage == "search") }

            // When snap-android.sh asks for "detail", open the first seeded repair
            LaunchedEffect(initialPage, state.repairs) {
                if (initialPage == "detail" && openRepairId == null && state.repairs.isNotEmpty()) {
                    openRepairId = state.repairs.first().repair.id
                }
            }

            BenchLogTheme(accentId = state.accentId, darkTheme = darkOverride) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { testTagsAsResourceId = true }
                ) {
                    when {
                        creatingRepair -> {
                            BackHandler { creatingRepair = false }
                            NewRepairScreen(
                                state = state,
                                store = store,
                                onBack = { creatingRepair = false },
                                onCreated = { newId ->
                                    creatingRepair = false
                                    openRepairId = newId
                                }
                            )
                        }
                        creatingCustomer -> NewCustomerScreen(
                            store = store,
                            onBack = { creatingCustomer = false },
                            onCreated = { newId ->
                                creatingCustomer = false
                                addedCustomerId = newId
                            }
                        )
                        creatingPart -> NewPartScreen(
                            store = store,
                            country = state.businessCountry,
                            onBack = { creatingPart = false },
                            onCreated = { newId ->
                                creatingPart = false
                                addedPartId = newId
                            }
                        )
                        openRepairId != null -> {
                            BackHandler { openRepairId = null }
                            RepairDetailScreen(
                                repairId = openRepairId!!,
                                store = store,
                                onBack = { openRepairId = null }
                            )
                        }
                        searching -> {
                            BackHandler { searching = false }
                            SearchScreen(
                                store = store,
                                onBack = { searching = false },
                                onRepairClick = {
                                    searching = false
                                    openRepairId = it
                                }
                            )
                        }
                        else -> {
                            Scaffold(
                                bottomBar = {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                    ) {
                                        NavigationBarItem(
                                            selected = activeTab == Tab.REPAIRS,
                                            onClick = { activeTab = Tab.REPAIRS },
                                            icon = { Icon(Icons.Filled.Build, contentDescription = null) },
                                            label = {
                                                Text(
                                                    text = stringResource(R.string.nav_repairs),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        )
                                        NavigationBarItem(
                                            selected = activeTab == Tab.CUSTOMERS,
                                            onClick = { activeTab = Tab.CUSTOMERS },
                                            icon = { Icon(Icons.Filled.People, contentDescription = null) },
                                            label = {
                                                Text(
                                                    text = stringResource(R.string.nav_customers),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        )
                                        NavigationBarItem(
                                            selected = activeTab == Tab.PARTS,
                                            onClick = { activeTab = Tab.PARTS },
                                            icon = { Icon(Icons.Filled.Inventory2, contentDescription = null) },
                                            label = {
                                                Text(
                                                    text = stringResource(R.string.nav_parts),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        )
                                        NavigationBarItem(
                                            selected = activeTab == Tab.SETTINGS,
                                            onClick = { activeTab = Tab.SETTINGS },
                                            icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                            label = {
                                                Text(
                                                    text = stringResource(R.string.nav_settings),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        )
                                    }
                                }
                            ) { innerPadding ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(bottom = innerPadding.calculateBottomPadding())
                                ) {
                                    when (activeTab) {
                                        Tab.REPAIRS -> RepairsScreen(
                                            state = state,
                                            onFilterChange = { store.setRepairFilter(it) },
                                            onRepairClick = { openRepairId = it },
                                            onNewRepair = { creatingRepair = true },
                                            onSearchClick = { searching = true },
                                            onSyncNow = { store.syncNow() }
                                        )
                                        Tab.CUSTOMERS -> CustomersScreen(
                                            state = state,
                                            store = store,
                                            onSearchClick = { searching = true },
                                            onRepairClick = { openRepairId = it },
                                            onNewCustomer = { creatingCustomer = true },
                                            openCustomerId = addedCustomerId,
                                            onCustomerOpened = { addedCustomerId = null }
                                        )
                                        Tab.PARTS -> PartsScreen(
                                            state = state,
                                            onSearchClick = { searching = true },
                                            onNewPart = { creatingPart = true },
                                            showPartId = addedPartId,
                                            onPartShown = { addedPartId = null }
                                        )
                                        Tab.SETTINGS -> SettingsScreen(
                                            state = state,
                                            store = store
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
