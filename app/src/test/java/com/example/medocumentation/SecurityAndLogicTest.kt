package com.example.medocumentation

import com.example.medocumentation.data.model.SystemPermission
import com.example.medocumentation.data.model.UserRole
import com.example.medocumentation.data.security.CryptoService
import com.example.medocumentation.data.security.InputValidator
import com.example.medocumentation.data.security.RbacMatrix
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.math.BigInteger
import java.security.GeneralSecurityException

class SecurityAndLogicTest {

    private val crypto = CryptoService()

    @Test
    fun passwordHash_verifiesCorrectAndRejectsWrong() {
        val hash = crypto.hashPassword("Pacjent123!")

        assertTrue(crypto.verifyPassword("Pacjent123!", hash))
        assertFalse(crypto.verifyPassword("ZleHaslo1", hash))
    }

    @Test
    fun encryptAndDecrypt_textAndBytes_returnsOriginalData() {
        val note = "Morfologia: HCT 45%, ĄĆĘŁŃÓŚŹŻ."
        val encryptedText = crypto.encrypt(note, "Pin123")
        assertEquals(note, crypto.decryptText(encryptedText, "Pin123"))

        val pdfBytes = byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x37)
        val encryptedPdf = crypto.encrypt(pdfBytes, "HasloPdf1")
        assertArrayEquals(pdfBytes, crypto.decrypt(encryptedPdf, "HasloPdf1"))
    }

    @Test
    fun decrypt_wrongPasswordOrTamperedFile_throwsSecurityException() {
        val encrypted = crypto.encrypt("Poufna recepta", "Tajne123")

        try {
            crypto.decryptText(encrypted, "Bledne123")
            fail("Oczekiwano wyjątku przy złym haśle")
        } catch (_: GeneralSecurityException) {
            // OK
        }

        // Modyfikacja ostatniego bajtu szyfrogramu
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0xFF).toByte()
        try {
            crypto.decryptText(tampered, "Tajne123")
            fail("Oczekiwano wyjątku przy uszkodzonym tagu GCM")
        } catch (_: GeneralSecurityException) {
            // OK
        }
    }

    @Test
    fun numericFingerprint_computesPositiveBigInteger() {
        val encrypted = crypto.encrypt("Dane medyczne", "Pin123")
        val fingerprint = crypto.computeNumericFingerprint(encrypted)

        assertTrue(fingerprint > BigInteger.ZERO)
        assertTrue(fingerprint > BigInteger.valueOf(Long.MAX_VALUE))
    }

    @Test
    fun inputValidator_validatesEmailPwzAndPassword() {
        assertTrue(InputValidator.isValidEmail("jan.kowalski@med.pl"))
        assertFalse(InputValidator.isValidEmail("zly-email"))

        assertTrue(InputValidator.isValidPwz("7654321"))
        assertFalse(InputValidator.isValidPwz("12345"))
        assertFalse(InputValidator.isValidPwz("123456A"))

        assertTrue(InputValidator.isValidPassword("Haslo1"))
        assertFalse(InputValidator.isValidPassword("BezCyfry"))
        assertFalse(InputValidator.isValidPassword("Ab1"))
    }

    @Test
    fun rbacMatrix_enforcesPermissionsForAllFourRoles() {
        val copy = RbacMatrix.getCopy()
        assertEquals(4, copy.size)
        assertEquals(5, copy[0].size)

        assertTrue(RbacMatrix.hasPermission(UserRole.PATIENT, SystemPermission.MANAGE_OWN_DOCS))
        assertTrue(RbacMatrix.hasPermission(UserRole.DOCTOR, SystemPermission.ISSUE_PRESCRIPTIONS))
        assertTrue(RbacMatrix.hasPermission(UserRole.RECEPTIONIST, SystemPermission.MANAGE_SCHEDULE))
        assertTrue(RbacMatrix.hasPermission(UserRole.ADMIN, SystemPermission.MANAGE_USERS))

        // RODO: Admin i Recepcja bez dostępu do sejfu medycznego
        assertFalse(RbacMatrix.hasPermission(UserRole.ADMIN, SystemPermission.VIEW_MEDICAL_VAULT))
        assertFalse(RbacMatrix.hasPermission(UserRole.RECEPTIONIST, SystemPermission.VIEW_MEDICAL_VAULT))
    }
}