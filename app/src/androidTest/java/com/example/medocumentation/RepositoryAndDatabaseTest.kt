package com.example.medocumentation

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medocumentation.data.local.MedDbHelper
import com.example.medocumentation.data.model.AppointmentStatus
import com.example.medocumentation.data.repository.MedRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RepositoryAndDatabaseTest {

    private lateinit var db: MedDbHelper
    private lateinit var tempVault: File
    private lateinit var repo: MedRepository

    @Before
    fun setUp() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // Baza SQLite w pamięci na potrzeby testu
        db = MedDbHelper(context, dbName = null)
        tempVault = File(context.cacheDir, "test_vault_${UUID.randomUUID()}").apply { mkdirs() }
        repo = MedRepository(db, tempVault)
        repo.initialize()
    }

    @After
    fun tearDown() {
        db.close()
        tempVault.deleteRecursively()
    }

    @Test
    fun documentCrud_andTemporaryDoctorAccess() = runBlocking {
        val patient = repo.login("pacjent@med.pl", "Pacjent123!")!!
        val doctor = repo.login("lekarz@med.pl", "Lekarz123!")!!

        // Create
        val doc = repo.addEncryptedDocument(patient.id, "Badanie krwi", "Wyniki", "HCT 47%", "Pin123")
        assertFalse(repo.canAccessDocumentSync(doctor.id, doc))

        // Update
        repo.updateDocumentMetadata(patient.id, doc.id, "Morfologia 2026", "Wyniki badań")
        val updated = repo.getDocumentById(patient.id, doc.id)!!
        assertEquals("Morfologia 2026", updated.title)

        // Udostępnienie lekarzowi i deszyfrowanie
        repo.grantAccess(patient.id, doctor.id, 7)
        assertTrue(repo.canAccessDocumentSync(doctor.id, updated))
        val decrypted = repo.decryptDocument(doctor.id, updated, "Pin123")
        assertEquals("HCT 47%", decrypted.bytes.toString(Charsets.UTF_8))

        // Cofnięcie dostępu
        repo.revokeAccess(patient.id, doctor.id)
        assertFalse(repo.canAccessDocumentSync(doctor.id, updated))

        // Delete
        repo.deleteDocument(patient.id, doc.id)
        assertNull(repo.getDocumentById(patient.id, doc.id))
        assertFalse(File(tempVault, doc.encryptedFileName).exists())
    }

    @Test
    fun prescriptionMirrorFlow_andGdprIsolation() = runBlocking {
        val patient = repo.login("pacjent@med.pl", "Pacjent123!")!!
        val doctor = repo.login("lekarz@med.pl", "Lekarz123!")!!
        val recep = repo.login("recepcja@med.pl", "Recepcja123!")!!
        val admin = repo.login("admin@med.pl", "Admin123!")!!

        val rx = repo.issuePrescription(doctor.id, patient.id, "Amoksiklav", "2x1 tabl.", "Kod999")
        assertTrue(repo.canAccessDocumentSync(patient.id, rx))
        assertFalse(repo.canAccessDocumentSync(recep.id, rx))
        assertFalse(repo.canAccessDocumentSync(admin.id, rx))

        val decrypted = repo.decryptDocument(patient.id, rx, "Kod999")
        assertEquals("2x1 tabl.", decrypted.bytes.toString(Charsets.UTF_8))

        // Pacjent nie może usunąć recepty wystawionej przez lekarza
        try {
            repo.deleteDocument(patient.id, rx.id)
            fail("Pacjent nie powinien usunąć recepty lekarza")
        } catch (_: IllegalStateException) {
            // OK
        }
    }

    @Test
    fun receptionConflictResolution_doctorGuard_andAdminGdpr() = runBlocking {
        val patient1 = repo.login("pacjent@med.pl", "Pacjent123!")!!
        val patient2 = repo.registerPatient("pacjent2@med.pl", "Jan Nowak", "Haslo123")
        val doctor = repo.login("lekarz@med.pl", "Lekarz123!")!!
        val recep = repo.login("recepcja@med.pl", "Recepcja123!")!!
        val admin = repo.login("admin@med.pl", "Admin123!")!!

        val slot10 = System.currentTimeMillis() + 24L * 3600L * 1000L
        val slot11 = slot10 + 3600L * 1000L

        val visit1 = repo.requestAppointment(patient1.id, doctor.id, slot10, "Poufny objaw 1")

        // Lekarz nie może odwołać wizyty oczekującej na recepcję
        try {
            repo.updateAppointmentStatus(doctor.id, visit1.id, AppointmentStatus.CANCELLED)
            fail("Lekarz nie powinien odwołać wizyty PENDING")
        } catch (_: IllegalStateException) {
            // OK
        }

        // Recepcja zatwierdza pierwszą wizytę
        repo.approveAppointment(recep.id, visit1.id)

        // Drugi pacjent prosi o tę samą godzinę -> wykryta kolizja
        val visit2 = repo.requestAppointment(patient2.id, doctor.id, slot10, "Poufny objaw 2")
        assertTrue(repo.hasScheduleConflict(doctor.id, slot10, visit2.id))

        // Recepcja nie widzi celu medycznego (RODO)
        val recepVisits = repo.getAppointmentsForUser(recep.id)
        assertTrue(recepVisits.all { !it.notes.contains("Poufny") })

        // Recepcja proponuje 11:00, pacjent akceptuje
        repo.proposeNewTime(recep.id, visit2.id, slot11, "Godzina zajęta")
        repo.respondToProposedTime(patient2.id, visit2.id, accept = true)

        // Admin nie widzi wizyt, ale widzi zanonimizowany licznik
        try {
            repo.getAppointmentsForUser(admin.id)
            fail("Admin nie powinien mieć dostępu do wizyt")
        } catch (_: SecurityException) {
            // OK
        }
        val stats = repo.getAnonymizedStats(admin.id)
        assertEquals(2, stats.activeAppointmentCount)
    }
}