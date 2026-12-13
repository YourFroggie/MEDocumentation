package com.example.medocumentation.data.security

object InputValidator {
    private val emailRegex = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    private val pwzRegex = Regex("^\\d{7}$")
    private val passwordRegex = Regex("^(?=.*\\d).{6,}$")

    fun isValidEmail(email: String?): Boolean =
        !email.isNullOrBlank() && emailRegex.matches(email.trim())

    fun isValidPwz(pwz: String?): Boolean =
        !pwz.isNullOrBlank() && pwzRegex.matches(pwz.trim())

    fun isValidPassword(password: String?): Boolean =
        !password.isNullOrEmpty() && passwordRegex.matches(password)
}