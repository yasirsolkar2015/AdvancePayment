package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface EmployeeDao {
    // --- Employee Operations ---
    @Query("SELECT * FROM employees ORDER BY name ASC")
    fun getAllEmployeesFlow(): Flow<List<Employee>>

    @Query("SELECT * FROM employees WHERE id = :id")
    suspend fun getEmployeeById(id: Long): Employee?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEmployee(employee: Employee): Long

    @Update
    suspend fun updateEmployee(employee: Employee)

    @Delete
    suspend fun deleteEmployee(employee: Employee)

    // --- Advance Operations ---
    @Query("""
        SELECT r.id, r.employeeId, e.name AS employeeName, e.isActive AS employeeActive, 
               r.amount, r.advanceDate, r.cycleName, r.remarks, r.isSettled, r.createdAt
        FROM advance_records r
        INNER JOIN employees e ON r.employeeId = e.id
        ORDER BY r.advanceDate DESC, r.id DESC
    """)
    fun getAllAdvancesFlow(): Flow<List<AdvanceWithEmployee>>

    @Query("""
        SELECT r.id, r.employeeId, e.name AS employeeName, e.isActive AS employeeActive, 
               r.amount, r.advanceDate, r.cycleName, r.remarks, r.isSettled, r.createdAt
        FROM advance_records r
        INNER JOIN employees e ON r.employeeId = e.id
        WHERE r.employeeId = :employeeId
        ORDER BY r.advanceDate DESC, r.id DESC
    """)
    fun getAdvancesForEmployeeFlow(employeeId: Long): Flow<List<AdvanceWithEmployee>>

    @Query("SELECT * FROM advance_records WHERE id = :id")
    suspend fun getAdvanceById(id: Long): AdvanceRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAdvance(advance: AdvanceRecord): Long

    @Update
    suspend fun updateAdvance(advance: AdvanceRecord)

    @Delete
    suspend fun deleteAdvance(advance: AdvanceRecord)
}
