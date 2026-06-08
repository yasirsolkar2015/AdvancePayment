package com.example.data

data class AdvanceWithEmployee(
    val id: Long,
    val employeeId: Long,
    val employeeName: String,
    val employeeActive: Boolean,
    val amount: Double,
    val advanceDate: Long,
    val cycleName: String,
    val remarks: String?,
    val isSettled: Boolean,
    val createdAt: Long
)
