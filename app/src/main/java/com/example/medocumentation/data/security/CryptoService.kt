package com.example.medocumentation.data.security

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.math.BigInteger
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class CryptoService {
    private val secureRandom = SecureRandom()

    companion object {
        private const val SALT_SIZE = 16
        private const val NONCE_SIZE = 12
        private const val KEY_SIZE = 32
        private const val TAG_BITS = 128
    }

    // Wyprowadzenie klucza Argon2id
    private fun deriveKeyArgon2(password: String, salt: ByteArray): ByteArray {
        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withSalt(salt)
            .withIterations(2)
            .withMemoryAsKB(16384)
            .withParallelism(1)
            .build()

        val generator = Argon2BytesGenerator()
        generator.init(params)
        val key = ByteArray(KEY_SIZE)
        generator.generateBytes(password.toByteArray(Charsets.UTF_8), key)
        return key
    }

    // Hashowanie hasła (salt:hash)
    fun hashPassword(password: String): String {
        val salt = ByteArray(SALT_SIZE).also { secureRandom.nextBytes(it) }
        val hash = deriveKeyArgon2(password, salt)
        val enc = Base64.getEncoder()
        return "${enc.encodeToString(salt)}:${enc.encodeToString(hash)}"
    }

    fun verifyPassword(password: String, storedHash: String): Boolean {
        val parts = storedHash.split(":")
        if (parts.size != 2) return false
        val dec = Base64.getDecoder()
        val salt = dec.decode(parts[0])
        val expected = dec.decode(parts[1])
        val actual = deriveKeyArgon2(password, salt)
        return MessageDigest.isEqual(expected, actual)
    }

    // Odcisk SHA-256 jako BigInteger
    fun computeNumericFingerprint(data: ByteArray): BigInteger {
        val hash = MessageDigest.getInstance("SHA-256").digest(data)
        return BigInteger(1, hash)
    }

    // Szyfrowanie bajtów (AES-256-GCM)
    fun encrypt(plainBytes: ByteArray, password: String): ByteArray {
        val salt = ByteArray(SALT_SIZE).also { secureRandom.nextBytes(it) }
        val nonce = ByteArray(NONCE_SIZE).also { secureRandom.nextBytes(it) }
        val key = deriveKeyArgon2(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
        val cipherWithTag = cipher.doFinal(plainBytes)

        val result = ByteArray(SALT_SIZE + NONCE_SIZE + cipherWithTag.size)
        System.arraycopy(salt, 0, result, 0, SALT_SIZE)
        System.arraycopy(nonce, 0, result, SALT_SIZE, NONCE_SIZE)
        System.arraycopy(cipherWithTag, 0, result, SALT_SIZE + NONCE_SIZE, cipherWithTag.size)
        return result
    }

    // Szyfrowanie tekstu (przeciążenie)
    fun encrypt(plainText: String, password: String): ByteArray {
        return encrypt(plainText.toByteArray(Charsets.UTF_8), password)
    }

    // Deszyfrowanie bajtów
    fun decrypt(encryptedData: ByteArray, password: String): ByteArray {
        val headerSize = SALT_SIZE + NONCE_SIZE
        if (encryptedData.size <= headerSize + 16) {
            throw GeneralSecurityException("Uszkodzony plik")
        }

        val salt = encryptedData.copyOfRange(0, SALT_SIZE)
        val nonce = encryptedData.copyOfRange(SALT_SIZE, headerSize)
        val cipherWithTag = encryptedData.copyOfRange(headerSize, encryptedData.size)
        val key = deriveKeyArgon2(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
        return cipher.doFinal(cipherWithTag)
    }

    fun decryptText(encryptedData: ByteArray, password: String): String {
        return decrypt(encryptedData, password).toString(Charsets.UTF_8)
    }
}