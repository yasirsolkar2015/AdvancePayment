package com.example.data

import kotlinx.coroutines.flow.Flow

class AdvanceRepository(private val dao: EmployeeDao) {

    val allEmployees: Flow<List<Employee>> = dao.getAllEmployeesFlow()
    val allAdvances: Flow<List<AdvanceWithEmployee>> = dao.getAllAdvancesFlow()

    suspend fun getEmployeeById(id: Long): Employee? {
        return dao.getEmployeeById(id)
    }

    suspend fun insertEmployee(employee: Employee): Long {
        return dao.insertEmployee(employee)
    }

    suspend fun updateEmployee(employee: Employee) {
        dao.updateEmployee(employee)
    }

    suspend fun deleteEmployee(employee: Employee) {
        dao.deleteEmployee(employee)
    }

    fun getAdvancesForEmployee(employeeId: Long): Flow<List<AdvanceWithEmployee>> {
        return dao.getAdvancesForEmployeeFlow(employeeId)
    }

    suspend fun getAdvanceById(id: Long): AdvanceRecord? {
        return dao.getAdvanceById(id)
    }

    suspend fun insertAdvance(advance: AdvanceRecord): Long {
        return dao.insertAdvance(advance)
    }

    suspend fun updateAdvance(advance: AdvanceRecord) {
        dao.updateAdvance(advance)
    }

    suspend fun deleteAdvance(advance: AdvanceRecord) {
        dao.deleteAdvance(advance)
    }
}
