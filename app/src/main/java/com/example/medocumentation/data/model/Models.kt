package com.example.medocumentation.data.model

import java.math.BigInteger
import java.util.UUID

enum class UserRole(val code: Int, val label: String) {
    PATIENT(0, "Pacjent"),
    DOCTOR(1, "Lekarz"),
    ADMIN(2, "Administrator"),
    RECEPTIONIST(3, "Recepcjonista");

    companion object {
        fun fromCode(code: Int): UserRole = entries.firstOrNull { it.code == code } ?: PATIENT
    }
}

enum class SystemPermission(val index: Int) {
    MANAGE_OWN_DOCS(0),
    ISSUE_PRESCRIPTIONS(1),
    VIEW_MEDICAL_VAULT(2),
    MANAGE_SCHEDULE(3),
    MANAGE_USERS(4)
}

enum class AppointmentStatus(val code: Int, val label: String) {
    SCHEDULED(0, "Potwierdzona"),
    COMPLETED(1, "Zakończona"),
    CANCELLED(2, "Odwołana"),
    PENDING(3, "Oczekuje na recepcję"),
    RESCHEDULE_PROPOSED(4, "Nowa propozycja terminu");

    companion object {
        fun fromCode(code: Int): AppointmentStatus =
            entries.firstOrNull { it.code == code } ?: PENDING
    }
}

data class AppUser(
    val id: String = UUID.randomUUID().toString(),
    val email: String,
    val fullName: String,
    val passwordHash: String,
    val role: UserRole,
    val pwzNumber: String? = null,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

data class MedicalDocument(
    val id: String = UUID.randomUUID().toString(),
    val ownerUserId: String,
    val issuedByDoctorId: String? = null,
    val title: String,
    val documentType: String,
    val originalFileName: String,
    val fileExtension: String,
    val encryptedFileName: String,
    val uploadDate: Long = System.currentTimeMillis()
) {
    val isDoctorIssued: Boolean get() = issuedByDoctorId != null
    val isBinaryFile: Boolean get() = !fileExtension.equals(".txt", ignoreCase = true)
    val isImageFile: Boolean
        get() = fileExtension.equals(".png", ignoreCase = true) ||
                fileExtension.equals(".jpg", ignoreCase = true) ||
                fileExtension.equals(".jpeg", ignoreCase = true)
}

data class AccessPermission(
    val id: String = UUID.randomUUID().toString(),
    val ownerUserId: String,
    val viewerUserId: String,
    val validUntil: Long,
    val isActive: Boolean = true
)

data class Appointment(
    val id: String = UUID.randomUUID().toString(),
    val patientId: String,
    val doctorId: String,
    val appointmentDate: Long,
    val proposedDate: Long? = null,
    val receptionistComment: String? = null,
    val notes: String,
    val status: AppointmentStatus = AppointmentStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis()
)

data class AnonymizedSystemStats(
    val patientCount: Int,
    val doctorCount: Int,
    val receptionistCount: Int,
    val documentCount: Int,
    val activeAppointmentCount: Int
)

data class DecryptedResult(
    val bytes: ByteArray,
    val sha256Fingerprint: BigInteger
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DecryptedResult) return false
        return bytes.contentEquals(other.bytes) && sha256Fingerprint == other.sha256Fingerprint
    }

    override fun hashCode(): Int = 31 * bytes.contentHashCode() + sha256Fingerprint.hashCode()
}

data class AppSettings(
    val darkMode: Boolean = false,
    val biometricEnabled: Boolean = false,
    val defaultShareDays: Int = 7
)