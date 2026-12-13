package com.example.medocumentation.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.medocumentation.data.local.SettingsDataStore
import com.example.medocumentation.data.model.AccessPermission
import com.example.medocumentation.data.model.AnonymizedSystemStats
import com.example.medocumentation.data.model.AppSettings
import com.example.medocumentation.data.model.AppUser
import com.example.medocumentation.data.model.Appointment
import com.example.medocumentation.data.model.AppointmentStatus
import com.example.medocumentation.data.model.DecryptedResult
import com.example.medocumentation.data.model.MedicalDocument
import com.example.medocumentation.data.model.UserRole
import com.example.medocumentation.data.repository.MedRepository
import com.example.medocumentation.util.FileShareHelper
import com.example.medocumentation.util.NotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val isReady: Boolean = false,
    val isBusy: Boolean = false,
    val currentUser: AppUser? = null,
    val settings: AppSettings = AppSettings(),
    val biometricUserId: String? = null,
    val usersMap: Map<String, AppUser> = emptyMap(),
    val activeDoctors: List<AppUser> = emptyList(),
    val activePatients: List<AppUser> = emptyList(),
    val documents: List<MedicalDocument> = emptyList(),
    val permissions: List<AccessPermission> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
    val conflictAppointmentIds: Set<String> = emptySet(),
    val adminUsers: List<AppUser> = emptyList(),
    val adminStats: AnonymizedSystemStats? = null,
    val selectedDocument: MedicalDocument? = null,
    val decryptedResult: DecryptedResult? = null,
    val decryptError: String? = null,
    val snackbarMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MedRepository.create(application)
    private val settingsStore = SettingsDataStore(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.initialize()
            _uiState.update { it.copy(isReady = true) }
        }
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            settingsStore.biometricUserIdFlow.collect { userId ->
                _uiState.update { it.copy(biometricUserId = userId) }
            }
        }
        viewModelScope.launch {
            repository.dataVersion.collect {
                if (_uiState.value.currentUser != null) {
                    refreshForCurrentUser()
                }
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    // --- LOGOWANIE I REJESTRACJA ---

    fun login(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            showMessage("Wpisz adres e-mail i hasło.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val user = repository.login(email, password)
            if (user == null) {
                _uiState.update {
                    it.copy(isBusy = false, snackbarMessage = "Błędne dane lub konto zablokowane.")
                }
            } else {
                if (_uiState.value.settings.biometricEnabled) {
                    settingsStore.setBiometricUserId(user.id)
                }
                _uiState.update { it.copy(isBusy = false, currentUser = user) }
                refreshForCurrentUser()
            }
        }
    }

    fun loginWithBiometrics() {
        val savedId = _uiState.value.biometricUserId
        if (savedId == null) {
            showMessage("Najpierw zaloguj się hasłem i włącz biometrię w ustawieniach.")
            return
        }
        viewModelScope.launch {
            val user = repository.getActiveUserById(savedId)
            if (user == null) {
                showMessage("Zapisane konto jest nieaktywne.")
            } else {
                _uiState.update { it.copy(currentUser = user, snackbarMessage = "Zalogowano biometrycznie.") }
                refreshForCurrentUser()
            }
        }
    }

    fun registerPatient(fullName: String, email: String, password: String, confirm: String, onSuccess: () -> Unit) {
        if (password != confirm) {
            showMessage("Hasła nie są takie same.")
            return
        }
        runAction("Konto pacjenta utworzone. Możesz się zalogować.") {
            repository.registerPatient(email, fullName, password)
            onSuccess()
        }
    }

    fun logout() {
        FileShareHelper.clearTempCache(getApplication())
        _uiState.update {
            it.copy(
                currentUser = null,
                documents = emptyList(),
                permissions = emptyList(),
                appointments = emptyList(),
                selectedDocument = null,
                decryptedResult = null,
                decryptError = null,
                adminUsers = emptyList(),
                adminStats = null
            )
        }
    }

    // --- ODŚWIEŻANIE DANYCH DLA ROLI ---

    private suspend fun refreshForCurrentUser() {
        val user = _uiState.value.currentUser ?: return
        val usersMap = repository.getUsersMap()
        val doctors = repository.getActiveDoctors()
        val patients = repository.getActivePatients()

        when (user.role) {
            UserRole.PATIENT -> {
                val docs = repository.getVisibleDocuments(user.id)
                val perms = repository.getActivePermissionsForPatient(user.id)
                val visits = repository.getAppointmentsForUser(user.id)
                _uiState.update {
                    it.copy(
                        usersMap = usersMap,
                        activeDoctors = doctors,
                        documents = docs,
                        permissions = perms,
                        appointments = visits
                    )
                }
            }
            UserRole.DOCTOR -> {
                val docs = repository.getVisibleDocuments(user.id)
                val visits = repository.getAppointmentsForUser(user.id)
                _uiState.update {
                    it.copy(
                        usersMap = usersMap,
                        activePatients = patients,
                        documents = docs,
                        appointments = visits
                    )
                }
            }
            UserRole.RECEPTIONIST -> {
                val visits = repository.getAppointmentsForUser(user.id)
                val conflicts = visits.filter {
                    it.status == AppointmentStatus.PENDING &&
                            repository.hasScheduleConflict(it.doctorId, it.appointmentDate, it.id)
                }.map { it.id }.toSet()
                _uiState.update {
                    it.copy(
                        usersMap = usersMap,
                        appointments = visits,
                        conflictAppointmentIds = conflicts
                    )
                }
            }
            UserRole.ADMIN -> {
                val allUsers = repository.getAllUsersForAdmin(user.id)
                val stats = repository.getAnonymizedStats(user.id)
                _uiState.update {
                    it.copy(
                        usersMap = usersMap,
                        adminUsers = allUsers,
                        adminStats = stats
                    )
                }
            }
        }
    }

    // --- DOKUMENTY I E-RECEPTY ---

    fun addTextDocument(title: String, docType: String, content: String, password: String) {
        val user = _uiState.value.currentUser ?: return
        runAction("Dokument zaszyfrowany i zapisany w sejfie.") {
            repository.addEncryptedDocument(user.id, title, docType, content, password)
        }
    }

    fun addBinaryDocument(
        title: String,
        docType: String,
        fileName: String,
        bytes: ByteArray,
        password: String
    ) {
        val user = _uiState.value.currentUser ?: return
        runAction("Plik zaszyfrowany i zapisany w sejfie.") {
            repository.addEncryptedDocument(user.id, title, docType, fileName, bytes, password)
        }
    }

    fun updateDocument(docId: String, newTitle: String, newType: String) {
        val user = _uiState.value.currentUser ?: return
        runAction("Zapisano zmiany dokumentu.") {
            repository.updateDocumentMetadata(user.id, docId, newTitle, newType)
        }
    }

    fun deleteDocument(docId: String) {
        val user = _uiState.value.currentUser ?: return
        runAction("Dokument został usunięty z sejfu.") {
            repository.deleteDocument(user.id, docId)
        }
    }

    fun selectDocumentForDetail(docId: String) {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            val doc = repository.getDocumentById(user.id, docId)
            _uiState.update {
                it.copy(selectedDocument = doc, decryptedResult = null, decryptError = null)
            }
        }
    }

    fun clearDecryptedState() {
        _uiState.update { it.copy(decryptedResult = null, decryptError = null) }
    }

    fun decryptSelectedDocument(password: String) {
        val user = _uiState.value.currentUser ?: return
        val doc = _uiState.value.selectedDocument ?: return
        if (password.isBlank()) {
            _uiState.update { it.copy(decryptError = "Podaj hasło lub kod recepty.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, decryptError = null, decryptedResult = null) }
            try {
                val res = repository.decryptDocument(user.id, doc, password)
                _uiState.update { it.copy(isBusy = false, decryptedResult = res) }
            } catch (_: SecurityException) {
                _uiState.update { it.copy(isBusy = false, decryptError = "Brak uprawnień lub dostęp wygasł.") }
            } catch (_: Exception) {
                _uiState.update { it.copy(isBusy = false, decryptError = "Błędne hasło lub uszkodzony plik.") }
            }
        }
    }

    fun grantDoctorAccess(doctorId: String, days: Int) {
        val user = _uiState.value.currentUser ?: return
        runAction("Nadano czasowy dostęp dla lekarza.") {
            repository.grantAccess(user.id, doctorId, days)
        }
    }

    fun revokeDoctorAccess(doctorId: String) {
        val user = _uiState.value.currentUser ?: return
        runAction("Cofnięto dostęp dla lekarza.") {
            repository.revokeAccess(user.id, doctorId)
        }
    }

    fun issuePrescription(patientId: String, title: String, content: String, code: String) {
        val doctor = _uiState.value.currentUser ?: return
        val fullContent = "=== E-RECEPTA ===\n" +
                "Lekarz: ${doctor.fullName} (PWZ: ${doctor.pwzNumber ?: "brak"})\n" +
                "-----------------\n$content"
        runAction("Wystawiono zaszyfrowaną e-Receptę.") {
            repository.issuePrescription(doctor.id, patientId, title, fullContent, code)
        }
    }

    // --- WIZYTY I RECEPCJA ---

    fun requestAppointment(doctorId: String, dateTime: Long, notes: String) {
        val user = _uiState.value.currentUser ?: return
        runAction("Wysłano prośbę o wizytę do recepcji.") {
            repository.requestAppointment(user.id, doctorId, dateTime, notes)
            NotificationHelper.showVisitNotification(
                getApplication(),
                "Zgłoszenie wizyty",
                "Twoja prośba o wizytę trafiła do recepcji."
            )
        }
    }

    fun approveAppointment(appointmentId: String) {
        val user = _uiState.value.currentUser ?: return
        runAction("Potwierdzono termin wizyty.") {
            repository.approveAppointment(user.id, appointmentId)
            NotificationHelper.showVisitNotification(
                getApplication(),
                "Wizyta potwierdzona",
                "Recepcja zatwierdziła termin wizyty."
            )
        }
    }

    fun proposeNewTime(appointmentId: String, proposedDate: Long, comment: String) {
        val user = _uiState.value.currentUser ?: return
        runAction("Wysłano propozycję nowego terminu.") {
            repository.proposeNewTime(user.id, appointmentId, proposedDate, comment)
            NotificationHelper.showVisitNotification(
                getApplication(),
                "Nowa propozycja terminu",
                "Recepcja zaproponowała inny termin wizyty."
            )
        }
    }

    fun respondToProposedTime(appointmentId: String, accept: Boolean) {
        val user = _uiState.value.currentUser ?: return
        val msg = if (accept) "Zaakceptowano termin wizyty." else "Odrzucono propozycję terminu."
        runAction(msg) {
            repository.respondToProposedTime(user.id, appointmentId, accept)
        }
    }

    fun updateAppointmentStatus(appointmentId: String, status: AppointmentStatus) {
        val user = _uiState.value.currentUser ?: return
        runAction("Zaktualizowano status wizyty.") {
            repository.updateAppointmentStatus(user.id, appointmentId, status)
        }
    }

    // --- ADMINISTRATOR ---

    fun addStaffByAdmin(isDoctor: Boolean, name: String, email: String, password: String, pwz: String) {
        val admin = _uiState.value.currentUser ?: return
        val msg = if (isDoctor) "Dodano konto lekarza." else "Dodano konto recepcjonisty."
        runAction(msg) {
            if (isDoctor) {
                repository.createDoctorByAdmin(admin.id, email, name, password, pwz)
            } else {
                repository.createReceptionistByAdmin(admin.id, email, name, password)
            }
        }
    }

    fun toggleUserActive(targetUserId: String, currentActive: Boolean) {
        val admin = _uiState.value.currentUser ?: return
        val msg = if (currentActive) "Zablokowano konto." else "Odblokowano konto."
        runAction(msg) {
            repository.setUserActive(admin.id, targetUserId, !currentActive)
        }
    }

    fun deleteUserByAdmin(targetUserId: String) {
        val admin = _uiState.value.currentUser ?: return
        runAction("Usunięto konto i powiązane dane.") {
            repository.deleteUser(admin.id, targetUserId)
        }
    }

    // --- USTAWIENIA (DATASTORE) ---

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDarkMode(enabled) }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setBiometricEnabled(enabled)
            val userId = if (enabled) _uiState.value.currentUser?.id else null
            settingsStore.setBiometricUserId(userId)
        }
    }

    fun setDefaultShareDays(days: Int) {
        viewModelScope.launch { settingsStore.setDefaultShareDays(days) }
    }

    private fun runAction(successMsg: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                block()
                _uiState.update { it.copy(isBusy = false, snackbarMessage = successMsg) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isBusy = false, snackbarMessage = e.message ?: "Wystąpił błąd.")
                }
            }
        }
    }
}