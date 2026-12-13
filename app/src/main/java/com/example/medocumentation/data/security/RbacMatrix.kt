package com.example.medocumentation.data.security

import com.example.medocumentation.data.model.SystemPermission
import com.example.medocumentation.data.model.UserRole

object RbacMatrix {
    // Macierz uprawnień [rola][uprawnienie]
    private val matrix: Array<BooleanArray> = arrayOf(
        booleanArrayOf(true, false, true, false, false),   // PATIENT
        booleanArrayOf(false, true, true, false, false),   // DOCTOR
        booleanArrayOf(false, false, false, false, true),  // ADMIN
        booleanArrayOf(false, false, false, true, false)   // RECEPTIONIST
    )

    fun hasPermission(role: UserRole, permission: SystemPermission): Boolean {
        val row = role.code
        val col = permission.index
        if (row !in matrix.indices || col !in matrix[row].indices) return false
        return matrix[row][col]
    }

    fun getCopy(): Array<BooleanArray> = Array(matrix.size) { r -> matrix[r].copyOf() }
}