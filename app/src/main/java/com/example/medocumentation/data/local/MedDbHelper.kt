package com.example.medocumentation.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.medocumentation.data.model.AccessPermission
import com.example.medocumentation.data.model.AppUser
import com.example.medocumentation.data.model.Appointment
import com.example.medocumentation.data.model.AppointmentStatus
import com.example.medocumentation.data.model.MedicalDocument
import com.example.medocumentation.data.model.UserRole

class MedDbHelper(context: Context, dbName: String? = DB_NAME) :
    SQLiteOpenHelper(context, dbName, null, DB_VERSION) {

    companion object {
        const val DB_NAME = "medocumentation.db"
        const val DB_VERSION = 1
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        // Tabela użytkowników
        db.execSQL(
            """
            CREATE TABLE users (
                id TEXT PRIMARY KEY,
                email TEXT UNIQUE NOT NULL,
                full_name TEXT NOT NULL,
                password_hash TEXT NOT NULL,
                role INTEGER NOT NULL,
                pwz_number TEXT,
                is_active INTEGER NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        // Tabela zaszyfrowanych dokumentów i recept
        db.execSQL(
            """
            CREATE TABLE medical_documents (
                id TEXT PRIMARY KEY,
                owner_user_id TEXT NOT NULL,
                issued_by_doctor_id TEXT,
                title TEXT NOT NULL,
                document_type TEXT NOT NULL,
                original_file_name TEXT NOT NULL,
                file_extension TEXT NOT NULL,
                encrypted_file_name TEXT NOT NULL,
                upload_date INTEGER NOT NULL,
                FOREIGN KEY(owner_user_id) REFERENCES users(id) ON DELETE CASCADE,
                FOREIGN KEY(issued_by_doctor_id) REFERENCES users(id) ON DELETE SET NULL
            )
            """.trimIndent()
        )

        // Tabela czasowych uprawnień lekarzy
        db.execSQL(
            """
            CREATE TABLE access_permissions (
                id TEXT PRIMARY KEY,
                owner_user_id TEXT NOT NULL,
                viewer_user_id TEXT NOT NULL,
                valid_until INTEGER NOT NULL,
                is_active INTEGER NOT NULL,
                FOREIGN KEY(owner_user_id) REFERENCES users(id) ON DELETE CASCADE,
                FOREIGN KEY(viewer_user_id) REFERENCES users(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )

        // Tabela wizyt
        db.execSQL(
            """
            CREATE TABLE appointments (
                id TEXT PRIMARY KEY,
                patient_id TEXT NOT NULL,
                doctor_id TEXT NOT NULL,
                appointment_date INTEGER NOT NULL,
                proposed_date INTEGER,
                receptionist_comment TEXT,
                notes TEXT NOT NULL,
                status INTEGER NOT NULL,
                created_at INTEGER NOT NULL,
                FOREIGN KEY(patient_id) REFERENCES users(id) ON DELETE CASCADE,
                FOREIGN KEY(doctor_id) REFERENCES users(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS appointments")
        db.execSQL("DROP TABLE IF EXISTS access_permissions")
        db.execSQL("DROP TABLE IF EXISTS medical_documents")
        db.execSQL("DROP TABLE IF EXISTS users")
        onCreate(db)
    }

    // --- UŻYTKOWNICY ---

    fun insertUser(user: AppUser) {
        val cv = ContentValues().apply {
            put("id", user.id)
            put("email", user.email)
            put("full_name", user.fullName)
            put("password_hash", user.passwordHash)
            put("role", user.role.code)
            put("pwz_number", user.pwzNumber)
            put("is_active", if (user.isActive) 1 else 0)
            put("created_at", user.createdAt)
        }
        writableDatabase.insertOrThrow("users", null, cv)
    }

    fun getAllUsers(): List<AppUser> {
        val list = mutableListOf<AppUser>()
        readableDatabase.rawQuery("SELECT * FROM users ORDER BY created_at ASC", null).use { c ->
            while (c.moveToNext()) list.add(c.toUser())
        }
        return list
    }

    fun getUserById(id: String): AppUser? {
        readableDatabase.rawQuery("SELECT * FROM users WHERE id = ?", arrayOf(id)).use { c ->
            return if (c.moveToFirst()) c.toUser() else null
        }
    }

    fun getUserByEmail(email: String): AppUser? {
        readableDatabase.rawQuery(
            "SELECT * FROM users WHERE LOWER(email) = LOWER(?)",
            arrayOf(email.trim())
        ).use { c ->
            return if (c.moveToFirst()) c.toUser() else null
        }
    }

    fun updateUserActive(userId: String, isActive: Boolean) {
        val cv = ContentValues().apply { put("is_active", if (isActive) 1 else 0) }
        writableDatabase.update("users", cv, "id = ?", arrayOf(userId))
    }

    fun deleteUser(userId: String) {
        writableDatabase.delete("users", "id = ?", arrayOf(userId))
    }

    // --- DOKUMENTY ---

    fun insertDocument(doc: MedicalDocument) {
        val cv = ContentValues().apply {
            put("id", doc.id)
            put("owner_user_id", doc.ownerUserId)
            put("issued_by_doctor_id", doc.issuedByDoctorId)
            put("title", doc.title)
            put("document_type", doc.documentType)
            put("original_file_name", doc.originalFileName)
            put("file_extension", doc.fileExtension)
            put("encrypted_file_name", doc.encryptedFileName)
            put("upload_date", doc.uploadDate)
        }
        writableDatabase.insertOrThrow("medical_documents", null, cv)
    }

    fun getAllDocuments(): List<MedicalDocument> {
        val list = mutableListOf<MedicalDocument>()
        readableDatabase.rawQuery(
            "SELECT * FROM medical_documents ORDER BY upload_date DESC",
            null
        ).use { c ->
            while (c.moveToNext()) list.add(c.toDocument())
        }
        return list
    }

    fun getDocumentById(id: String): MedicalDocument? {
        readableDatabase.rawQuery("SELECT * FROM medical_documents WHERE id = ?", arrayOf(id)).use { c ->
            return if (c.moveToFirst()) c.toDocument() else null
        }
    }

    fun getDocumentsByOwner(ownerId: String): List<MedicalDocument> {
        val list = mutableListOf<MedicalDocument>()
        readableDatabase.rawQuery(
            "SELECT * FROM medical_documents WHERE owner_user_id = ? ORDER BY upload_date DESC",
            arrayOf(ownerId)
        ).use { c ->
            while (c.moveToNext()) list.add(c.toDocument())
        }
        return list
    }

    fun updateDocumentMetadata(docId: String, newTitle: String, newType: String) {
        val cv = ContentValues().apply {
            put("title", newTitle)
            put("document_type", newType)
        }
        writableDatabase.update("medical_documents", cv, "id = ?", arrayOf(docId))
    }

    fun deleteDocument(docId: String) {
        writableDatabase.delete("medical_documents", "id = ?", arrayOf(docId))
    }

    // --- UPRAWNIENIA ---

    fun upsertPermission(permission: AccessPermission) {
        val existingId = readableDatabase.rawQuery(
            "SELECT id FROM access_permissions WHERE owner_user_id = ? AND viewer_user_id = ?",
            arrayOf(permission.ownerUserId, permission.viewerUserId)
        ).use { c -> if (c.moveToFirst()) c.getString(0) else null }

        if (existingId != null) {
            val cv = ContentValues().apply {
                put("valid_until", permission.validUntil)
                put("is_active", if (permission.isActive) 1 else 0)
            }
            writableDatabase.update("access_permissions", cv, "id = ?", arrayOf(existingId))
        } else {
            val cv = ContentValues().apply {
                put("id", permission.id)
                put("owner_user_id", permission.ownerUserId)
                put("viewer_user_id", permission.viewerUserId)
                put("valid_until", permission.validUntil)
                put("is_active", if (permission.isActive) 1 else 0)
            }
            writableDatabase.insertOrThrow("access_permissions", null, cv)
        }
    }

    fun getAllPermissions(): List<AccessPermission> {
        val list = mutableListOf<AccessPermission>()
        readableDatabase.rawQuery("SELECT * FROM access_permissions", null).use { c ->
            while (c.moveToNext()) list.add(c.toPermission())
        }
        return list
    }

    // --- WIZYTY ---

    fun insertAppointment(app: Appointment) {
        val cv = ContentValues().apply {
            put("id", app.id)
            put("patient_id", app.patientId)
            put("doctor_id", app.doctorId)
            put("appointment_date", app.appointmentDate)
            if (app.proposedDate != null) put("proposed_date", app.proposedDate) else putNull("proposed_date")
            put("receptionist_comment", app.receptionistComment)
            put("notes", app.notes)
            put("status", app.status.code)
            put("created_at", app.createdAt)
        }
        writableDatabase.insertOrThrow("appointments", null, cv)
    }

    fun getAllAppointments(): List<Appointment> {
        val list = mutableListOf<Appointment>()
        readableDatabase.rawQuery(
            "SELECT * FROM appointments ORDER BY appointment_date ASC",
            null
        ).use { c ->
            while (c.moveToNext()) list.add(c.toAppointment())
        }
        return list
    }

    fun getAppointmentById(id: String): Appointment? {
        readableDatabase.rawQuery("SELECT * FROM appointments WHERE id = ?", arrayOf(id)).use { c ->
            return if (c.moveToFirst()) c.toAppointment() else null
        }
    }

    fun updateAppointment(app: Appointment) {
        val cv = ContentValues().apply {
            put("appointment_date", app.appointmentDate)
            if (app.proposedDate != null) put("proposed_date", app.proposedDate) else putNull("proposed_date")
            put("receptionist_comment", app.receptionistComment)
            put("status", app.status.code)
        }
        writableDatabase.update("appointments", cv, "id = ?", arrayOf(app.id))
    }

    // --- MAPOWANIE KURSORÓW ---

    private fun Cursor.toUser() = AppUser(
        id = getString(getColumnIndexOrThrow("id")),
        email = getString(getColumnIndexOrThrow("email")),
        fullName = getString(getColumnIndexOrThrow("full_name")),
        passwordHash = getString(getColumnIndexOrThrow("password_hash")),
        role = UserRole.fromCode(getInt(getColumnIndexOrThrow("role"))),
        pwzNumber = getStringOrNull("pwz_number"),
        isActive = getInt(getColumnIndexOrThrow("is_active")) == 1,
        createdAt = getLong(getColumnIndexOrThrow("created_at"))
    )

    private fun Cursor.toDocument() = MedicalDocument(
        id = getString(getColumnIndexOrThrow("id")),
        ownerUserId = getString(getColumnIndexOrThrow("owner_user_id")),
        issuedByDoctorId = getStringOrNull("issued_by_doctor_id"),
        title = getString(getColumnIndexOrThrow("title")),
        documentType = getString(getColumnIndexOrThrow("document_type")),
        originalFileName = getString(getColumnIndexOrThrow("original_file_name")),
        fileExtension = getString(getColumnIndexOrThrow("file_extension")),
        encryptedFileName = getString(getColumnIndexOrThrow("encrypted_file_name")),
        uploadDate = getLong(getColumnIndexOrThrow("upload_date"))
    )

    private fun Cursor.toPermission() = AccessPermission(
        id = getString(getColumnIndexOrThrow("id")),
        ownerUserId = getString(getColumnIndexOrThrow("owner_user_id")),
        viewerUserId = getString(getColumnIndexOrThrow("viewer_user_id")),
        validUntil = getLong(getColumnIndexOrThrow("valid_until")),
        isActive = getInt(getColumnIndexOrThrow("is_active")) == 1
    )

    private fun Cursor.toAppointment() = Appointment(
        id = getString(getColumnIndexOrThrow("id")),
        patientId = getString(getColumnIndexOrThrow("patient_id")),
        doctorId = getString(getColumnIndexOrThrow("doctor_id")),
        appointmentDate = getLong(getColumnIndexOrThrow("appointment_date")),
        proposedDate = getLongOrNull("proposed_date"),
        receptionistComment = getStringOrNull("receptionist_comment"),
        notes = getString(getColumnIndexOrThrow("notes")),
        status = AppointmentStatus.fromCode(getInt(getColumnIndexOrThrow("status"))),
        createdAt = getLong(getColumnIndexOrThrow("created_at"))
    )

    private fun Cursor.getStringOrNull(col: String): String? {
        val idx = getColumnIndexOrThrow(col)
        return if (isNull(idx)) null else getString(idx)
    }

    private fun Cursor.getLongOrNull(col: String): Long? {
        val idx = getColumnIndexOrThrow(col)
        return if (isNull(idx)) null else getLong(idx)
    }
}