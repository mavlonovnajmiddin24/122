package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.auth.authStateFlow
import com.example.data.auth.signOutUser
import com.example.data.local.NetworkMonitor
import com.example.data.model.WorkshopItem
import com.example.data.repository.UstaTopRepository
import com.example.ui.UstaTopViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ComplaintsScreen
import com.example.ui.screens.ContractSigningScreen
import com.example.ui.screens.OfflineMapScreen
import com.example.ui.screens.OnlineChatScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RegisterWorkshopScreen
import com.example.ui.screens.WorkshopDetailScreen
import com.example.ui.screens.WorkshopDirectoryScreen
import com.example.ui.theme.AmberGold
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.UstaTopTheme
import com.example.ui.theme.VerifiedEmerald
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UstaTopTheme {
                UstaTopRoot()
            }
        }
    }
}

private enum class MainTab(val label: String, val icon: ImageVector, val tag: String) {
    MAP("Xarita", Icons.Filled.Map, "tab_map"),
    WORKSHOPS("Ustaxona", Icons.Filled.Build, "tab_workshops"),
    CHAT("Chat", Icons.AutoMirrored.Filled.Chat, "tab_chat"),
    COMPLAINTS("Shikoyat", Icons.Filled.ReportProblem, "tab_complaints"),
    PROFILE("Profil", Icons.Filled.Person, "tab_profile")
}

private sealed interface SubScreen {
    data object None : SubScreen
    data class WorkshopDetail(val workshopId: String) : SubScreen
    data class RegisterWorkshop(val editingWorkshop: WorkshopItem?) : SubScreen
    data class SignContract(val workshop: WorkshopItem) : SubScreen
}

@Composable
fun UstaTopRoot() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var pendingPhoneFromAuth by rememberSaveable { mutableStateOf("") }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { phone ->
                pendingPhoneFromAuth = phone
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: UstaTopViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val repo = UstaTopRepository(app)
                        val monitor = NetworkMonitor(app)
                        UstaTopViewModel(
                            repository = repo,
                            networkMonitor = monitor,
                            currentUserId = uid,
                            initialDisplayName = user.displayName ?: "UstaTop Haydovchi",
                            initialEmail = user.email
                        )
                    }
                }
            )

            LaunchedEffect(pendingPhoneFromAuth) {
                if (pendingPhoneFromAuth.isNotBlank()) {
                    viewModel.saveUserPhoneAndRole(
                        displayName = user.displayName ?: "UstaTop Haydovchi",
                        rawPhone = pendingPhoneFromAuth,
                        role = "driver"
                    )
                    pendingPhoneFromAuth = ""
                }
            }

            UstaTopMainShell(viewModel = viewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UstaTopMainShell(viewModel: UstaTopViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val userLat by viewModel.userLat.collectAsStateWithLifecycle()
    val userLng by viewModel.userLng.collectAsStateWithLifecycle()
    val locationLabel by viewModel.locationLabel.collectAsStateWithLifecycle()
    val gpsActive by viewModel.gpsActive.collectAsStateWithLifecycle()
    val workshops by viewModel.workshops.collectAsStateWithLifecycle()
    val nearestWorkshop by viewModel.nearestWorkshop.collectAsStateWithLifecycle()
    val selectedWorkshopId by viewModel.selectedWorkshopId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val only24h by viewModel.only24hFilter.collectAsStateWithLifecycle()
    val selectedService by viewModel.selectedServiceFilter.collectAsStateWithLifecycle()
    val vehicles by viewModel.vehicles.collectAsStateWithLifecycle()
    val contracts by viewModel.contracts.collectAsStateWithLifecycle()
    val complaints by viewModel.complaints.collectAsStateWithLifecycle()
    val activeChatWorkshopId by viewModel.activeChatWorkshopId.collectAsStateWithLifecycle()
    val activeChatMessages by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val selectedWorkshopReviews by viewModel.selectedWorkshopReviews.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(MainTab.MAP) }
    var subScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }
    var complaintPrefillWorkshop by remember { mutableStateOf<WorkshopItem?>(null) }
    var showDownloadQrDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    if (showDownloadQrDialog) {
        com.example.ui.components.AppDownloadQrDialog(
            onDismiss = { showDownloadQrDialog = false }
        )
    }

    // Full-screen secondary flows with built-in BackHandler
    when (val screen = subScreen) {
        is SubScreen.WorkshopDetail -> {
            val ws = workshops.firstOrNull { it.id == screen.workshopId }
            if (ws != null) {
                WorkshopDetailScreen(
                    workshop = ws,
                    reviews = selectedWorkshopReviews,
                    currentUserId = viewModel.currentUserId,
                    onBack = { subScreen = SubScreen.None },
                    onEditWorkshop = { editing -> subScreen = SubScreen.RegisterWorkshop(editing) },
                    onOpenChat = { target ->
                        viewModel.openChatWithWorkshop(target.id)
                        subScreen = SubScreen.None
                        currentTab = MainTab.CHAT
                    },
                    onOpenContract = { target -> subScreen = SubScreen.SignContract(target) },
                    onOpenComplaint = { target ->
                        complaintPrefillWorkshop = target
                        subScreen = SubScreen.None
                        currentTab = MainTab.COMPLAINTS
                    },
                    onSubmitReview = { rating, comment, onDone ->
                        viewModel.submitReview(ws, rating, comment, onDone)
                    }
                )
                return
            } else {
                subScreen = SubScreen.None
            }
        }

        is SubScreen.RegisterWorkshop -> {
            RegisterWorkshopScreen(
                existing = screen.editingWorkshop,
                defaultLat = userLat,
                defaultLng = userLng,
                onBack = { subScreen = SubScreen.None },
                onSave = { name, region, address, phone, lat, lng, services, mechanics, desc, avail24h, docNum, docAuth, docUri ->
                    viewModel.registerOrUpdateWorkshop(
                        existing = screen.editingWorkshop,
                        name = name,
                        region = region,
                        address = address,
                        phone = phone,
                        lat = lat,
                        lng = lng,
                        services = services,
                        mechanics = mechanics,
                        description = desc,
                        available24h = avail24h,
                        docNumber = docNum,
                        docAuthority = docAuth,
                        docUri = docUri,
                        onSaved = { saved ->
                            viewModel.selectWorkshop(saved.id)
                            subScreen = SubScreen.WorkshopDetail(saved.id)
                        }
                    )
                }
            )
            return
        }

        is SubScreen.SignContract -> {
            ContractSigningScreen(
                workshop = screen.workshop,
                vehicles = vehicles,
                signerDefaultName = userProfile?.displayName?.ifBlank { viewModel.initialDisplayName }
                    ?: viewModel.initialDisplayName,
                onBack = { subScreen = SubScreen.None },
                onSignContract = { mech, veh, issue, fee, signer, pts ->
                    viewModel.signContract(
                        workshop = screen.workshop,
                        mechanicName = mech,
                        vehicleSummary = veh,
                        issueSummary = issue,
                        agreedFeeUzs = fee,
                        signerName = signer,
                        signaturePointsCount = pts,
                        onSigned = {
                            subScreen = SubScreen.None
                            currentTab = MainTab.PROFILE
                        }
                    )
                }
            )
            return
        }

        SubScreen.None -> Unit
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 680.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("UstaTop", style = MaterialTheme.typography.titleLarge)
                            Surface(
                                color = if (isOnline) VerifiedEmerald.copy(alpha = 0.14f) else AmberGold.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                        contentDescription = null,
                                        tint = if (isOnline) VerifiedEmerald else AmberGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (isOnline) "Onlayn" else "Oflayn",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isOnline) VerifiedEmerald else AmberGold
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showDownloadQrDialog = true },
                            modifier = Modifier.testTag("top_qr_download_button")
                        ) {
                            Icon(
                                Icons.Filled.QrCode2,
                                contentDescription = "QR kod va APK yuklab olish",
                                tint = SignalOrange
                            )
                        }
                        IconButton(
                            onClick = { viewModel.triggerCloudSync(silent = false) },
                            enabled = !isSyncing,
                            modifier = Modifier.testTag("top_sync_button")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = SignalOrange
                                )
                            } else {
                                Icon(Icons.Filled.Sync, contentDescription = "Bulut bilan sinxronlash")
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail {
                        MainTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        MainTab.MAP -> OfflineMapScreen(
                            userLat = userLat,
                            userLng = userLng,
                            locationLabel = locationLabel,
                            gpsActive = gpsActive,
                            isOnline = isOnline,
                            workshops = workshops,
                            nearestWorkshop = nearestWorkshop,
                            selectedWorkshopId = selectedWorkshopId,
                            onSelectWorkshop = { ws -> viewModel.selectWorkshop(ws.id) },
                            onOpenDetail = { ws ->
                                viewModel.selectWorkshop(ws.id)
                                subScreen = SubScreen.WorkshopDetail(ws.id)
                            },
                            onOpenChat = { ws ->
                                viewModel.openChatWithWorkshop(ws.id)
                                currentTab = MainTab.CHAT
                            },
                            onOpenContract = { ws -> subScreen = SubScreen.SignContract(ws) },
                            onUpdateLocation = { lat, lng, lbl, gps ->
                                viewModel.updateGpsLocation(lat, lng, lbl, gps)
                            }
                        )

                        MainTab.WORKSHOPS -> WorkshopDirectoryScreen(
                            workshops = workshops,
                            nearestWorkshopId = nearestWorkshop?.id,
                            searchQuery = searchQuery,
                            only24h = only24h,
                            selectedService = selectedService,
                            onSearchChange = viewModel::updateSearchQuery,
                            onToggle24h = viewModel::toggle24hFilter,
                            onSelectService = viewModel::selectServiceFilter,
                            onOpenDetail = { ws ->
                                viewModel.selectWorkshop(ws.id)
                                subScreen = SubScreen.WorkshopDetail(ws.id)
                            },
                            onOpenRegisterWorkshop = { subScreen = SubScreen.RegisterWorkshop(null) }
                        )

                        MainTab.CHAT -> OnlineChatScreen(
                            workshops = workshops,
                            activeWorkshopId = activeChatWorkshopId,
                            messages = activeChatMessages,
                            isOnline = isOnline,
                            userLat = userLat,
                            userLng = userLng,
                            onSelectChatWorkshop = viewModel::openChatWithWorkshop,
                            onSendMessage = viewModel::sendChat,
                            onOpenContract = { ws -> subScreen = SubScreen.SignContract(ws) }
                        )

                        MainTab.COMPLAINTS -> ComplaintsScreen(
                            complaints = complaints,
                            prefillWorkshop = complaintPrefillWorkshop,
                            onClearPrefill = { complaintPrefillWorkshop = null },
                            onSubmitComplaint = viewModel::submitComplaint
                        )

                        MainTab.PROFILE -> ProfileScreen(
                            displayName = userProfile?.displayName?.ifBlank { viewModel.initialDisplayName }
                                ?: viewModel.initialDisplayName,
                            email = viewModel.initialEmail,
                            profile = userProfile,
                            decryptedPhone = viewModel.getDecryptedUserPhone(),
                            vehicles = vehicles,
                            contracts = contracts,
                            onSavePhoneAndRole = viewModel::saveUserPhoneAndRole,
                            onSaveVehicle = viewModel::saveVehicle,
                            onDeleteVehicle = viewModel::deleteVehicle,
                            onCompleteContract = viewModel::completeContract,
                            onSignOut = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
