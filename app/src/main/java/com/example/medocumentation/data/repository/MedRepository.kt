package com.example.medocumentation.data.repository

import android.content.Context
import com.example.medocumentation.data.local.MedDbHelper
import com.example.medocumentation.data.model.AccessPermission
import com.example.medocumentation.data.model.AnonymizedSystemStats
import com.example.medocumentation.data.model.AppUser
import com.example.medocumentation.data.model.Appointment
import com.example.medocumentation.data.model.AppointmentStatus
import com.example.medocumentation.data.model.DecryptedResult
import com.example.medocumentation.data.model.MedicalDocument
import com.example.medocumentation.data.model.SystemPermission
import com.example.medocumentation.data.model.UserRole
import com.example.medocumentation.data.security.CryptoService
import com.example.medocumentation.data.security.InputValidator
import com.example.medocumentation.data.security.RbacMatrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.abs

class MedRepository(
    private val db: MedDbHelper,
    private val vaultDir: File,
    private val crypto: CryptoService = CryptoService()
) {
    private val _dataVersion = MutableStateFlow(0L)
    val dataVersion: StateFlow<Long> = _dataVersion.asStateFlow()

    // Stos zdarzeń w bieżącej sesji (LIFO)
    private val _auditStack = ArrayDeque<String>()
    val auditStack: List<String> get() = _auditStack.toList()

    companion object {
        fun create(context: Context): MedRepository {
            val appCtx = context.applicationContext
            val vault = File(appCtx.filesDir, "vault").apply { mkdirs() }
            return MedRepository(MedDbHelper(appCtx), vault)
        }
    }

    init {
        if (!vaultDir.exists()) vaultDir.mkdirs()
    }

    private fun notifyChanged(action: String) {
        _auditStack.addFirst(action)
        _dataVersion.value += 1
    }

    // Konta startowe przy pierwszym uruchomieniu
    suspend fun initialize() = withContext(Dispatchers.IO) {
        if (db.getAllUsers().isNotEmpty()) return@withContext
        registerUserInternal("pacjent@med.pl", "Włodzimierz Marchewka", "Pacjent123!", UserRole.PATIENT, null)
        registerUserInternal("lekarz@med.pl", "dr Anna Kowalska", "Lekarz123!", UserRole.DOCTOR, "7654321")
        registerUserInternal("recepcja@med.pl", "Magdalena Zielińska", "Recepcja123!", UserRole.RECEPTIONIST, null)
        registerUserInternal("admin@med.pl", "Administrator Izby", "Admin123!", UserRole.ADMIN, null)
        notifyChanged("Zainicjalizowano konta startowe")
    }

    // --- UŻYTKOWNICY I LOGOWANIE ---

    private fun registerUserInternal(
        email: String,
        fullName: String,
        password: String,
        role: UserRole,
        pwzNumber: String?
    ): AppUser {
        if (!InputValidator.isValidEmail(email)) {
            throw IllegalArgumentException("Nieprawidłowy adres e-mail.")
        }
        if (fullName.isBlank()) {
            throw IllegalArgumentException("Podaj imię i nazwisko.")
        }
        if (!InputValidator.isValidPassword(password)) {
            throw IllegalArgumentException("Hasło musi mieć min. 6 znaków i cyfrę.")
        }
        if (role == UserRole.DOCTOR && !InputValidator.isValidPwz(pwzNumber)) {
            throw IllegalArgumentException("Numer PWZ musi mieć dokładnie 7 cyfr.")
        }
        if (db.getUserByEmail(email) != null) {
            throw IllegalStateException("Użytkownik o tym e-mailu już istnieje.")
        }

        val user = AppUser(
            email = email.trim(),
            fullName = fullName.trim(),
            passwordHash = crypto.hashPassword(password),
            role = role,
            pwzNumber = if (role == UserRole.DOCTOR) pwzNumber?.trim() else null
        )
        db.insertUser(user)
        return user
    }

    suspend fun registerPatient(email: String, fullName: String, password: String): AppUser =
        withContext(Dispatchers.IO) {
            val user = registerUserInternal(email, fullName, password, UserRole.PATIENT, null)
            notifyChanged("Zarejestrowano pacjenta: ${user.email}")
            user
        }

    suspend fun login(email: String, password: String): AppUser? = withContext(Dispatchers.Default) {
        val user = db.getUserByEmail(email) ?: return@withContext null
        if (!user.isActive) return@withContext null
        if (crypto.verifyPassword(password, user.passwordHash)) {
            notifyChanged("Zalogowano: ${user.email}")
            user
        } else {
            null
        }
    }

    suspend fun getActiveUserById(userId: String): AppUser? = withContext(Dispatchers.IO) {
        db.getUserById(userId)?.takeIf { it.isActive }
    }

    suspend fun getUsersMap(): Map<String, AppUser> = withContext(Dispatchers.IO) {
        db.getAllUsers().associateBy { it.id }
    }

    suspend fun getActiveDoctors(): List<AppUser> = withContext(Dispatchers.IO) {
        db.getAllUsers().filter { it.role == UserRole.DOCTOR && it.isActive }
    }

    suspend fun getActivePatients(): List<AppUser> = withContext(Dispatchers.IO) {
        db.getAllUsers().filter { it.role == UserRole.PATIENT && it.isActive }
    }

    // --- DOKUMENTY I E-RECEPTY (PEŁNY CRUD + AES-256-GCM) ---

    suspend fun addEncryptedDocument(
        ownerId: String,
        title: String,
        documentType: String,
        plainText: String,
        docPassword: String
    ): MedicalDocument = addEncryptedDocument(
        ownerId = ownerId,
        title = title,
        documentType = documentType,
        originalFileName = "${title.trim()}.txt",
        rawBytes = plainText.toByteArray(Charsets.UTF_8),
        docPassword = docPassword
    )

    suspend fun addEncryptedDocument(
        ownerId: String,
        title: String,
        documentType: String,
        originalFileName: String,
        rawBytes: ByteArray,
        docPassword: String
    ): MedicalDocument = withContext(Dispatchers.IO) {
        val owner = db.getUserById(ownerId)
        if (owner == null || !owner.isActive || !RbacMatrix.hasPermission(owner.role, SystemPermission.MANAGE_OWN_DOCS)) {
            throw SecurityException("Tylko pacjent może dodawać dokumenty.")
        }
        if (title.isBlank() || docPassword.isBlank()) {
            throw IllegalArgumentException("Uzupełnij tytuł i hasło szyfrujące.")
        }

        val ext = originalFileName.substringAfterLast('.', "txt").lowercase().let { ".$it" }
        val doc = MedicalDocument(
            ownerUserId = ownerId,
            title = title.trim(),
            documentType = documentType,
            originalFileName = originalFileName,
            fileExtension = ext,
            encryptedFileName = "${UUID.randomUUID()}.enc"
        )

        val encrypted = crypto.encrypt(rawBytes, docPassword)
        File(vaultDir, doc.encryptedFileName).writeBytes(encrypted)
        db.insertDocument(doc)
        notifyChanged("Zaszyfrowano dokument: ${doc.title}")
        doc
    }

    suspend fun updateDocumentMetadata(
        requesterId: String,
        docId: String,
        newTitle: String,
        newType: String
    ) = withContext(Dispatchers.IO) {
        val doc = db.getDocumentById(docId) ?: throw IllegalArgumentException("Dokument nie istnieje.")
        if (doc.ownerUserId != requesterId) {
            throw SecurityException("Tylko właściciel może edytować dokument.")
        }
        if (doc.isDoctorIssued) {
            throw IllegalStateException("Nie można edytować recepty wystawionej przez lekarza.")
        }
        if (newTitle.isBlank()) {
            throw IllegalArgumentException("Tytuł dokumentu nie może być pusty.")
        }
        db.updateDocumentMetadata(docId, newTitle.trim(), newType)
        notifyChanged("Edytowano dokument: ${newTitle.trim()}")
    }

    suspend fun deleteDocument(requesterId: String, docId: String) = withContext(Dispatchers.IO) {
        val doc = db.getDocumentById(docId) ?: return@withContext
        if (doc.ownerUserId != requesterId) {
            throw SecurityException("Tylko właściciel może usunąć dokument.")
        }
        if (doc.isDoctorIssued) {
            throw IllegalStateException("Recepty wystawionej przez lekarza nie można usunąć.")
        }
        val file = File(vaultDir, doc.encryptedFileName)
        if (file.exists()) file.delete()
        db.deleteDocument(docId)
        notifyChanged("Usunięto dokument: ${doc.title}")
    }

    suspend fun issuePrescription(
        doctorId: String,
        patientId: String,
        title: String,
        content: String,
        rxPassword: String
    ): MedicalDocument = withContext(Dispatchers.IO) {
        val doctor = db.getUserById(doctorId)
        if (doctor == null || !doctor.isActive || !RbacMatrix.hasPermission(doctor.role, SystemPermission.ISSUE_PRESCRIPTIONS)) {
            throw SecurityException("Tylko aktywny lekarz może wystawić e-Receptę.")
        }
        val patient = db.getUserById(patientId)
        if (patient == null || !patient.isActive || patient.role != UserRole.PATIENT) {
            throw IllegalArgumentException("Wybrany pacjent jest niedostępny.")
        }
        if (title.isBlank() || content.isBlank() || rxPassword.isBlank()) {
            throw IllegalArgumentException("Uzupełnij tytuł, treść recepty i kod dostępu.")
        }

        val doc = MedicalDocument(
            ownerUserId = patientId,
            issuedByDoctorId = doctorId,
            title = title.trim(),
            documentType = "e-Recepta",
            originalFileName = "eRecepta_${title.trim()}.txt",
            fileExtension = ".txt",
            encryptedFileName = "${UUID.randomUUID()}.enc"
        )
        val encrypted = crypto.encrypt(content, rxPassword)
        File(vaultDir, doc.encryptedFileName).writeBytes(encrypted)
        db.insertDocument(doc)
        notifyChanged("Wystawiono e-Receptę: ${doc.title}")
        doc
    }

    // --- UDOSTĘPNIANIE I DESZYFROWANIE ---

    suspend fun grantAccess(ownerId: String, doctorId: String, days: Int) = withContext(Dispatchers.IO) {
        if (days <= 0) throw IllegalArgumentException("Liczba dni musi być dodatnia.")
        val validUntil = System.currentTimeMillis() + days * 24L * 60L * 60L * 1000L
        db.upsertPermission(
            AccessPermission(
                ownerUserId = ownerId,
                viewerUserId = doctorId,
                validUntil = validUntil,
                isActive = true
            )
        )
        notifyChanged("Nadano dostęp lekarzowi na $days dni")
    }

    suspend fun revokeAccess(ownerId: String, doctorId: String) = withContext(Dispatchers.IO) {
        db.upsertPermission(
            AccessPermission(
                ownerUserId = ownerId,
                viewerUserId = doctorId,
                validUntil = System.currentTimeMillis() - 60_000L,
                isActive = false
            )
        )
        notifyChanged("Cofnięto dostęp lekarzowi")
    }

    suspend fun getActivePermissionsForPatient(patientId: String): List<AccessPermission> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            db.getAllPermissions().filter {
                it.ownerUserId == patientId && it.isActive && it.validUntil > now
            }
        }

    fun canAccessDocumentSync(viewerId: String, doc: MedicalDocument): Boolean {
        val viewer = db.getUserById(viewerId) ?: return false
        if (!viewer.isActive) return false
        if (!RbacMatrix.hasPermission(viewer.role, SystemPermission.VIEW_MEDICAL_VAULT)) return false
        if (doc.ownerUserId == viewerId) return true

        if (viewer.role == UserRole.DOCTOR) {
            if (doc.issuedByDoctorId == viewerId) return true
            val now = System.currentTimeMillis()
            return db.getAllPermissions().any {
                it.ownerUserId == doc.ownerUserId &&
                        it.viewerUserId == viewerId &&
                        it.isActive &&
                        it.validUntil > now
            }
        }
        return false
    }

    suspend fun getVisibleDocuments(userId: String): List<MedicalDocument> = withContext(Dispatchers.IO) {
        db.getAllDocuments().filter { canAccessDocumentSync(userId, it) }
    }

    suspend fun getDocumentById(userId: String, docId: String): MedicalDocument? = withContext(Dispatchers.IO) {
        val doc = db.getDocumentById(docId) ?: return@withContext null
        if (canAccessDocumentSync(userId, doc)) doc else null
    }

    suspend fun decryptDocument(viewerId: String, doc: MedicalDocument, password: String): DecryptedResult =
        withContext(Dispatchers.Default) {
            if (!canAccessDocumentSync(viewerId, doc)) {
                throw SecurityException("Brak uprawnień lub dostęp wygasł.")
            }
            val encryptedBytes = File(vaultDir, doc.encryptedFileName).readBytes()
            val plain = crypto.decrypt(encryptedBytes, password)
            val fingerprint = crypto.computeNumericFingerprint(encryptedBytes)
            notifyChanged("Odszyfrowano dokument: ${doc.title}")
            DecryptedResult(plain, fingerprint)
        }

    // --- WIZYTY I RECEPCJA (RODO) ---

    suspend fun hasScheduleConflict(doctorId: String, dateTime: Long, excludeId: String? = null): Boolean =
        withContext(Dispatchers.IO) {
            hasScheduleConflictSync(doctorId, dateTime, excludeId)
        }

    private fun hasScheduleConflictSync(doctorId: String, dateTime: Long, excludeId: String? = null): Boolean {
        val hourMillis = 60L * 60L * 1000L
        return db.getAllAppointments().any {
            it.id != excludeId &&
                    it.doctorId == doctorId &&
                    it.status == AppointmentStatus.SCHEDULED &&
                    abs(it.appointmentDate - dateTime) < hourMillis
        }
    }

    suspend fun requestAppointment(
        patientId: String,
        doctorId: String,
        dateTime: Long,
        notes: String
    ): Appointment = withContext(Dispatchers.IO) {
        val patient = db.getUserById(patientId)
        if (patient == null || !patient.isActive || patient.role != UserRole.PATIENT) {
            throw SecurityException("Tylko pacjent może umówić wizytę.")
        }
        val doctor = db.getUserById(doctorId)
        if (doctor == null || !doctor.isActive || doctor.role != UserRole.DOCTOR) {
            throw IllegalArgumentException("Wybrany lekarz jest niedostępny.")
        }

        val appointment = Appointment(
            patientId = patientId,
            doctorId = doctorId,
            appointmentDate = dateTime,
            notes = notes.trim().ifBlank { "Konsultacja lekarska" },
            status = AppointmentStatus.PENDING
        )
        db.insertAppointment(appointment)
        notifyChanged("Zgłoszono prośbę o wizytę")
        appointment
    }

    suspend fun approveAppointment(receptionistId: String, appointmentId: String) = withContext(Dispatchers.IO) {
        val recep = db.getUserById(receptionistId)
        if (recep == null || !recep.isActive || !RbacMatrix.hasPermission(recep.role, SystemPermission.MANAGE_SCHEDULE)) {
            throw SecurityException("Tylko recepcjonista może zatwierdzać wizyty.")
        }
        val app = db.getAppointmentById(appointmentId) ?: return@withContext
        if (app.status == AppointmentStatus.COMPLETED || app.status == AppointmentStatus.CANCELLED) {
            throw IllegalStateException("Wizyta jest już zamknięta.")
        }
        if (hasScheduleConflictSync(app.doctorId, app.appointmentDate, app.id)) {
            throw IllegalStateException("Kolizja terminu u lekarza. Zaproponuj inną godzinę.")
        }
        db.updateAppointment(
            app.copy(status = AppointmentStatus.SCHEDULED, proposedDate = null, receptionistComment = null)
        )
        notifyChanged("Recepcja potwierdziła wizytę")
    }

    suspend fun proposeNewTime(
        receptionistId: String,
        appointmentId: String,
        proposedDate: Long,
        comment: String
    ) = withContext(Dispatchers.IO) {
        val recep = db.getUserById(receptionistId)
        if (recep == null || !recep.isActive || !RbacMatrix.hasPermission(recep.role, SystemPermission.MANAGE_SCHEDULE)) {
            throw SecurityException("Tylko recepcjonista może proponować termin.")
        }
        val app = db.getAppointmentById(appointmentId) ?: return@withContext
        if (app.status == AppointmentStatus.COMPLETED || app.status == AppointmentStatus.CANCELLED) {
            throw IllegalStateException("Wizyta jest już zamknięta.")
        }
        if (hasScheduleConflictSync(app.doctorId, proposedDate, app.id)) {
            throw IllegalStateException("Nowy termin również ma kolizję u tego lekarza.")
        }
        db.updateAppointment(
            app.copy(
                proposedDate = proposedDate,
                receptionistComment = comment.trim().ifBlank { "Zaproponowano wolny termin." },
                status = AppointmentStatus.RESCHEDULE_PROPOSED
            )
        )
        notifyChanged("Recepcja zaproponowała nowy termin")
    }

    suspend fun respondToProposedTime(patientId: String, appointmentId: String, accept: Boolean) =
        withContext(Dispatchers.IO) {
            val app = db.getAppointmentById(appointmentId)
                ?: throw IllegalArgumentException("Wizyta nie istnieje.")
            if (app.patientId != patientId) throw SecurityException("Brak uprawnień do wizyty.")
            if (app.status != AppointmentStatus.RESCHEDULE_PROPOSED || app.proposedDate == null) {
                throw IllegalStateException("Brak propozycji terminu dla tej wizyty.")
            }

            if (accept) {
                if (hasScheduleConflictSync(app.doctorId, app.proposedDate, app.id)) {
                    throw IllegalStateException("Proponowany termin został już zajęty.")
                }
                db.updateAppointment(
                    app.copy(
                        appointmentDate = app.proposedDate,
                        proposedDate = null,
                        receptionistComment = "Zaakceptowano termin recepcji.",
                        status = AppointmentStatus.SCHEDULED
                    )
                )
            } else {
                db.updateAppointment(app.copy(status = AppointmentStatus.CANCELLED))
            }
            notifyChanged(if (accept) "Pacjent zaakceptował termin" else "Pacjent odrzucił termin")
        }

    suspend fun getAppointmentsForUser(requesterId: String): List<Appointment> = withContext(Dispatchers.IO) {
        val user = db.getUserById(requesterId)
            ?: throw SecurityException("Nieprawidłowy użytkownik.")
        if (!user.isActive) throw SecurityException("Konto zablokowane.")

        when (user.role) {
            UserRole.ADMIN -> throw SecurityException("Administrator nie ma wglądu w wizyty (RODO).")
            UserRole.PATIENT -> db.getAllAppointments().filter { it.patientId == requesterId }
            UserRole.DOCTOR -> db.getAllAppointments().filter { it.doctorId == requesterId }
            UserRole.RECEPTIONIST -> db.getAllAppointments().map {
                it.copy(notes = "[Ukryte — dane medyczne (RODO)]")
            }
        }
    }

    suspend fun updateAppointmentStatus(
        requesterId: String,
        appointmentId: String,
        newStatus: AppointmentStatus
    ) = withContext(Dispatchers.IO) {
        val user = db.getUserById(requesterId)
        if (user == null || !user.isActive || user.role == UserRole.ADMIN) {
            throw SecurityException("Brak uprawnień do zmiany statusu wizyty.")
        }
        val app = db.getAppointmentById(appointmentId) ?: return@withContext
        if (app.status == AppointmentStatus.COMPLETED || app.status == AppointmentStatus.CANCELLED) {
            throw IllegalStateException("Wizyta jest już zakończona lub odwołana.")
        }

        when (user.role) {
            UserRole.PATIENT -> {
                if (app.patientId != requesterId || newStatus != AppointmentStatus.CANCELLED) {
                    throw SecurityException("Pacjent może tylko odwołać własną wizytę.")
                }
            }
            UserRole.DOCTOR -> {
                if (app.doctorId != requesterId) throw SecurityException("Brak uprawnień do wizyty.")
                if (app.status != AppointmentStatus.SCHEDULED) {
                    throw IllegalStateException("Lekarz obsługuje tylko potwierdzone wizyty.")
                }
                if (newStatus != AppointmentStatus.COMPLETED && newStatus != AppointmentStatus.CANCELLED) {
                    throw SecurityException("Niedozwolona zmiana statusu.")
                }
            }
            UserRole.RECEPTIONIST -> {
                if (newStatus != AppointmentStatus.CANCELLED) {
                    throw SecurityException("Recepcja może tylko odwołać, zatwierdzić lub przełożyć wizytę.")
                }
            }
            UserRole.ADMIN -> throw SecurityException("Brak uprawnień.")
        }

        db.updateAppointment(app.copy(status = newStatus))
        notifyChanged("Zmieniono status wizyty: ${newStatus.label}")
    }

    // --- PANEL ADMINISTRATORA (RODO) ---

    private fun requireAdmin(adminId: String) {
        val admin = db.getUserById(adminId)
        if (admin == null || !admin.isActive || !RbacMatrix.hasPermission(admin.role, SystemPermission.MANAGE_USERS)) {
            throw SecurityException("Wymagane uprawnienia administratora.")
        }
    }

    suspend fun getAllUsersForAdmin(adminId: String): List<AppUser> = withContext(Dispatchers.IO) {
        requireAdmin(adminId)
        db.getAllUsers()
    }

    suspend fun getAnonymizedStats(adminId: String): AnonymizedSystemStats = withContext(Dispatchers.IO) {
        requireAdmin(adminId)
        val users = db.getAllUsers()
        val docs = db.getAllDocuments()
        val activeVisits = db.getAllAppointments().count {
            it.status == AppointmentStatus.SCHEDULED ||
                    it.status == AppointmentStatus.PENDING ||
                    it.status == AppointmentStatus.RESCHEDULE_PROPOSED
        }
        AnonymizedSystemStats(
            patientCount = users.count { it.role == UserRole.PATIENT },
            doctorCount = users.count { it.role == UserRole.DOCTOR },
            receptionistCount = users.count { it.role == UserRole.RECEPTIONIST },
            documentCount = docs.size,
            activeAppointmentCount = activeVisits
        )
    }

    suspend fun createDoctorByAdmin(
        adminId: String,
        email: String,
        fullName: String,
        password: String,
        pwz: String
    ): AppUser = withContext(Dispatchers.IO) {
        requireAdmin(adminId)
        val user = registerUserInternal(email, fullName, password, UserRole.DOCTOR, pwz)
        notifyChanged("Dodano lekarza: ${user.email}")
        user
    }

    suspend fun createReceptionistByAdmin(
        adminId: String,
        email: String,
        fullName: String,
        password: String
    ): AppUser = withContext(Dispatchers.IO) {
        requireAdmin(adminId)
        val user = registerUserInternal(email, fullName, password, UserRole.RECEPTIONIST, null)
        notifyChanged("Dodano recepcjonistę: ${user.email}")
        user
    }

    suspend fun setUserActive(adminId: String, targetUserId: String, isActive: Boolean) =
        withContext(Dispatchers.IO) {
            requireAdmin(adminId)
            if (adminId == targetUserId) throw IllegalStateException("Nie możesz zablokować własnego konta.")
            db.updateUserActive(targetUserId, isActive)
            notifyChanged("Zmieniono status konta")
        }

    suspend fun deleteUser(adminId: String, targetUserId: String) = withContext(Dispatchers.IO) {
        requireAdmin(adminId)
        if (adminId == targetUserId) throw IllegalStateException("Nie możesz usunąć własnego konta.")
        // Usuwanie zaszyfrowanych plików użytkownika z dysku
        db.getDocumentsByOwner(targetUserId).forEach { doc ->
            val file = File(vaultDir, doc.encryptedFileName)
            if (file.exists()) file.delete()
        }
        db.deleteUser(targetUserId)
        notifyChanged("Usunięto konto użytkownika")
    }
}