package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "employees")
data class Employee(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val mobileNumber: String?,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    val formattedId: String
        get() = "EMP-${1000 + id}"
}
