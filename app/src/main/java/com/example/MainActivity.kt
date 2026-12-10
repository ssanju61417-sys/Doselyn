package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.remote.MedicineLookupService
import com.example.data.repository.MediTrackRepository
import com.example.data.repository.SyncPreferencesRepository
import com.example.notifications.ExpiryNotificationHelper
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.screens.CabinetScreen
import com.example.ui.screens.ConfirmMedicineScreen
import com.example.ui.screens.ScannerMode
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.SyncAndAlertsScreen
import com.example.ui.theme.MediTrackTheme
import com.example.ui.viewmodel.MediTrackViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object CabinetRoute

@Serializable
data class ScannerRoute(val initialMode: String = ScannerMode.BARCODE.name)

@Serializable
data object ConfirmMedicineRoute

@Serializable
data object SyncRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ExpiryNotificationHelper.ensureChannel(applicationContext)
        ExpiryNotificationHelper.scheduleDailyWorker(applicationContext)
        setContent {
            MediTrackTheme {
                MediTrackAppRoot()
            }
        }
    }
}

@Composable
fun MediTrackAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            MediTrackAuthenticatedShell(
                currentUserId = uid,
                userDisplayName = user.displayName ?: user.email.orEmpty()
            )
        }
    }
}

@Composable
private fun MediTrackAuthenticatedShell(
    currentUserId: String,
    userDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MediTrackViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MediTrackViewModel(
                    repository = MediTrackRepository(db),
                    lookupService = MedicineLookupService(),
                    prefsRepository = SyncPreferencesRepository(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val medicinesState by viewModel.medicinesState.collectAsStateWithLifecycle()
    val scanEvents by viewModel.scanEventsState.collectAsStateWithLifecycle()
    val syncSettings by viewModel.syncSettings.collectAsStateWithLifecycle()
    val scanDraft by viewModel.scanDraft.collectAsStateWithLifecycle()
    val nameSearchResults by viewModel.nameSearchResults.collectAsStateWithLifecycle()
    val isSearchingNames by viewModel.isSearchingNames.collectAsStateWithLifecycle()
    val webhookHealth by viewModel.webhookHealthStatus.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = currentDestination?.hasRoute<CabinetRoute>() == true ||
        currentDestination?.hasRoute<SyncRoute>() == true

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    windowInsets = WindowInsets.navigationBars
                ) {
                    val isCabinet = currentDestination?.hasRoute<CabinetRoute>() == true
                    val isSync = currentDestination?.hasRoute<SyncRoute>() == true

                    NavigationBarItem(
                        selected = isCabinet,
                        onClick = {
                            navController.navigate(CabinetRoute) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (isCabinet) Icons.Rounded.Medication else Icons.Outlined.Medication,
                                contentDescription = stringResource(R.string.nav_cabinet)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_cabinet)) },
                        modifier = Modifier.testTag("nav_cabinet")
                    )

                    NavigationBarItem(
                        selected = false,
                        onClick = { navController.navigate(ScannerRoute()) },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = stringResource(R.string.nav_scan)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_scan)) },
                        modifier = Modifier.testTag("nav_scan")
                    )

                    NavigationBarItem(
                        selected = isSync,
                        onClick = {
                            navController.navigate(SyncRoute) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (isSync) Icons.Rounded.CloudSync else Icons.Outlined.CloudSync,
                                contentDescription = stringResource(R.string.nav_sync)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_sync)) },
                        modifier = Modifier.testTag("nav_sync")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = CabinetRoute
            ) {
                composable<CabinetRoute> {
                    CabinetScreen(
                        userDisplayName = userDisplayName,
                        medicinesState = medicinesState,
                        onScanMedicineClick = {
                            navController.navigate(ScannerRoute(ScannerMode.BARCODE.name))
                        },
                        onNoBarcodeClick = {
                            viewModel.searchMedicinesByName("")
                            navController.navigate(ScannerRoute(ScannerMode.SEARCH_NAME.name))
                        },
                        onUpdateMedicine = { id, name, expiryIso, leadDays, qty, notes, status, onDone ->
                            viewModel.updateExistingMedicine(
                                medicineId = id,
                                name = name,
                                expiryDateIso = expiryIso,
                                reminderDaysBefore = leadDays,
                                quantity = qty,
                                notes = notes,
                                status = status,
                                onComplete = onDone
                            )
                        },
                        onMarkStatus = { med, status ->
                            viewModel.markMedicineStatus(med, status)
                        },
                        onDeleteMedicine = { med, onDone ->
                            viewModel.deleteMedicine(med, onDone)
                        },
                        onSignOutClick = {
                            signOutUser(credentialManager, scope)
                        }
                    )
                }

                composable<ScannerRoute> { backStackEntry ->
                    val route = backStackEntry.toRoute<ScannerRoute>()
                    ScannerScreen(
                        initialMode = route.initialMode,
                        nameSearchResults = nameSearchResults,
                        isSearchingNames = isSearchingNames,
                        onNameSearchQueryChange = viewModel::searchMedicinesByName,
                        onBack = { navController.popBackStack() },
                        onBarcodeDetected = { barcode, format ->
                            viewModel.startBarcodeScanFlow(barcode, format)
                            navController.navigate(ConfirmMedicineRoute) {
                                popUpTo(backStackEntry.destination.id) { inclusive = true }
                            }
                        },
                        onOcrLabelCaptured = { lines ->
                            viewModel.startOcrLabelFlow(lines)
                            navController.navigate(ConfirmMedicineRoute) {
                                popUpTo(backStackEntry.destination.id) { inclusive = true }
                            }
                        },
                        onCatalogMedicineSelected = { item ->
                            viewModel.startCatalogOrManualEntry(item)
                            navController.navigate(ConfirmMedicineRoute) {
                                popUpTo(backStackEntry.destination.id) { inclusive = true }
                            }
                        },
                        onCreateManual = { customName ->
                            viewModel.startCatalogOrManualEntry(
                                selected = null,
                                customNameFallback = customName
                            )
                            navController.navigate(ConfirmMedicineRoute) {
                                popUpTo(backStackEntry.destination.id) { inclusive = true }
                            }
                        }
                    )
                }

                composable<ConfirmMedicineRoute> {
                    ConfirmMedicineScreen(
                        draft = scanDraft,
                        onBack = { navController.popBackStack() },
                        onNameChange = viewModel::updateDraftName,
                        onGenericNameChange = viewModel::updateDraftGenericName,
                        onManufacturerChange = viewModel::updateDraftManufacturer,
                        onStrengthChange = viewModel::updateDraftStrength,
                        onDosageFormChange = viewModel::updateDraftDosageForm,
                        onExpiryIsoChange = viewModel::updateDraftExpiryIso,
                        onExpiryMillisPick = viewModel::updateDraftExpiryMillis,
                        onReminderDaysChange = viewModel::updateDraftReminderDays,
                        onQuantityChange = viewModel::updateDraftQuantity,
                        onNotesChange = viewModel::updateDraftNotes,
                        onSaveClick = {
                            viewModel.saveDraftMedicine {
                                navController.navigate(CabinetRoute) {
                                    popUpTo(CabinetRoute) { inclusive = true }
                                }
                            }
                        }
                    )
                }

                composable<SyncRoute> {
                    SyncAndAlertsScreen(
                        currentUserId = currentUserId,
                        medicinesState = medicinesState,
                        scanEvents = scanEvents,
                        syncSettings = syncSettings,
                        webhookHealthStatus = webhookHealth,
                        onToggleNotifications = viewModel::updateNotificationsEnabled,
                        onDefaultReminderDaysChange = viewModel::updateDefaultReminderDays,
                        onSaveWebhookUrl = viewModel::saveWebhookUrl,
                        onTestWebhook = viewModel::testWebhook,
                        onNotifyMessage = { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    )
                }
            }
        }
    }
}
