package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "advance_records",
    foreignKeys = [
        ForeignKey(
            entity = Employee::class,
            parentColumns = ["id"],
            childColumns = ["employeeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["employeeId"])]
)
data class AdvanceRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val employeeId: Long,
    val amount: Double,
    val advanceDate: Long, // millis
    val cycleName: String, // e.g., "10 May 2026 - 09 June 2026"
    val remarks: String?,
    val isSettled: Boolean = false, // Outstanding vs Settled
    val createdAt: Long = System.currentTimeMillis()
)
