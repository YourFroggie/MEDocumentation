package com.example.medocumentation.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.medocumentation.data.model.AppointmentStatus
import com.example.medocumentation.data.model.UserRole
import com.example.medocumentation.ui.admin.AdminScreen
import com.example.medocumentation.ui.auth.AuthScreen
import com.example.medocumentation.ui.doctor.DoctorDocumentsScreen
import com.example.medocumentation.ui.doctor.IssuePrescriptionScreen
import com.example.medocumentation.ui.patient.DocumentDetailScreen
import com.example.medocumentation.ui.patient.PatientDocumentsScreen
import com.example.medocumentation.ui.patient.PatientShareScreen
import com.example.medocumentation.ui.reception.ReceptionistScreen
import com.example.medocumentation.ui.settings.SettingsScreen
import com.example.medocumentation.ui.viewmodel.MainUiState
import com.example.medocumentation.ui.viewmodel.MainViewModel
import com.example.medocumentation.ui.visits.VisitsScreen

@Composable
fun MedAppRoot(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    // Uprawnienia powiadomień (Android 13+)
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { outerPadding ->
        if (!uiState.isReady) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(outerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        // Przełączanie między logowaniem a panelem dopiero po załadowaniu NavHost
        LaunchedEffect(uiState.currentUser?.id) {
            val currentRoute = navController.currentBackStackEntry?.destination?.route
            if (uiState.currentUser == null && currentRoute != "auth") {
                navController.navigate("auth") {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            } else if (uiState.currentUser != null && currentRoute == "auth") {
                navController.navigate("home") {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }

        NavHost(
            navController = navController,
            startDestination = "auth",
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding)
        ) {
            composable("auth") {
                AuthScreen(
                    uiState = uiState,
                    onLogin = viewModel::login,
                    onBiometricLogin = viewModel::loginWithBiometrics,
                    onRegisterPatient = viewModel::registerPatient,
                    onShowMessage = viewModel::showMessage
                )
            }

            composable("home") {
                RoleDashboardHost(
                    uiState = uiState,
                    viewModel = viewModel,
                    onOpenDocument = { docId -> navController.navigate("detail/$docId") },
                    onOpenSettings = { navController.navigate("settings") },
                    onLogout = viewModel::logout
                )
            }

            composable(
                route = "detail/{docId}",
                arguments = listOf(navArgument("docId") { type = NavType.StringType })
            ) { backStackEntry ->
                val docId = backStackEntry.arguments?.getString("docId") ?: ""
                DocumentDetailScreen(
                    docId = docId,
                    uiState = uiState,
                    onLoadDocument = viewModel::selectDocumentForDetail,
                    onDecrypt = viewModel::decryptSelectedDocument,
                    onBack = {
                        viewModel.clearDecryptedState()
                        navController.popBackStack()
                    },
                    onShowMessage = viewModel::showMessage
                )
            }

            composable("settings") {
                SettingsScreen(
                    uiState = uiState,
                    onDarkModeChange = viewModel::setDarkMode,
                    onBiometricChange = viewModel::setBiometricEnabled,
                    onDefaultShareDaysChange = viewModel::setDefaultShareDays,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoleDashboardHost(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onOpenDocument: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit
) {
    val user = uiState.currentUser ?: return
    var selectedTab by rememberSaveable(user.id) { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(user.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val roleSuffix = user.pwzNumber?.let { " • PWZ: $it" } ?: ""
                        Text(
                            text = "${user.role.label}$roleSuffix",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Ustawienia")
                    }
                    IconButton(onClick = onLogout) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Wyloguj się")
                    }
                }
            )
        },
        bottomBar = {
            when (user.role) {
                UserRole.PATIENT -> {
                    NavigationBar {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(Icons.Default.Description, contentDescription = "Sejf") },
                            label = { Text("Sejf") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(Icons.Default.Share, contentDescription = "Udostępnij") },
                            label = { Text("Udostępnij") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = { Icon(Icons.Default.CalendarMonth, contentDescription = "Wizyty") },
                            label = { Text("Wizyty") }
                        )
                    }
                }
                UserRole.DOCTOR -> {
                    NavigationBar {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(Icons.Default.Description, contentDescription = "Badania") },
                            label = { Text("Badania") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(Icons.Default.MedicalServices, contentDescription = "e-Recepta") },
                            label = { Text("e-Recepta") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = { Icon(Icons.Default.CalendarMonth, contentDescription = "Wizyty") },
                            label = { Text("Wizyty") }
                        )
                    }
                }
                else -> Unit
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (user.role) {
                UserRole.PATIENT -> when (selectedTab) {
                    0 -> PatientDocumentsScreen(
                        uiState = uiState,
                        onOpenDocument = onOpenDocument,
                        onAddTextDoc = viewModel::addTextDocument,
                        onAddBinaryDoc = viewModel::addBinaryDocument,
                        onUpdateDoc = viewModel::updateDocument,
                        onDeleteDoc = viewModel::deleteDocument,
                        onShowMessage = viewModel::showMessage
                    )
                    1 -> PatientShareScreen(
                        uiState = uiState,
                        onGrantAccess = viewModel::grantDoctorAccess,
                        onRevokeAccess = viewModel::revokeDoctorAccess
                    )
                    else -> VisitsScreen(
                        uiState = uiState,
                        onRequestVisit = viewModel::requestAppointment,
                        onRespondProposal = viewModel::respondToProposedTime,
                        onUpdateStatus = viewModel::updateAppointmentStatus
                    )
                }

                UserRole.DOCTOR -> when (selectedTab) {
                    0 -> DoctorDocumentsScreen(
                        uiState = uiState,
                        onOpenDocument = onOpenDocument
                    )
                    1 -> IssuePrescriptionScreen(
                        uiState = uiState,
                        onIssuePrescription = viewModel::issuePrescription
                    )
                    else -> VisitsScreen(
                        uiState = uiState,
                        onRequestVisit = viewModel::requestAppointment,
                        onRespondProposal = viewModel::respondToProposedTime,
                        onUpdateStatus = viewModel::updateAppointmentStatus
                    )
                }

                UserRole.RECEPTIONIST -> ReceptionistScreen(
                    uiState = uiState,
                    onApprove = viewModel::approveAppointment,
                    onProposeNewTime = viewModel::proposeNewTime,
                    onCancel = { id ->
                        viewModel.updateAppointmentStatus(id, AppointmentStatus.CANCELLED)
                    }
                )

                UserRole.ADMIN -> AdminScreen(
                    uiState = uiState,
                    onAddStaff = viewModel::addStaffByAdmin,
                    onToggleActive = viewModel::toggleUserActive,
                    onDeleteUser = viewModel::deleteUserByAdmin
                )
            }
        }
    }
}