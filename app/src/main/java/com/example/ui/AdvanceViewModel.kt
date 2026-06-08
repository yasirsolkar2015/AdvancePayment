package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.util.SalaryCycleUtil
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate

class AdvanceViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: AdvanceRepository
    
    init {
        val database = AppDatabase.getDatabase(application)
        repository = AdvanceRepository(database.employeeDao())
    }

    // Dynamic reactive inputs representing search, selected cycle, and custom range
    val searchQuery = MutableStateFlow("")
    val currentSelectedCycle = MutableStateFlow(SalaryCycleUtil.getCycleForDate(LocalDate.now()).name)
    val startDateFilter = MutableStateFlow<Long?>(null)
    val endDateFilter = MutableStateFlow<Long?>(null)

    // Raw database flows
    val employees: StateFlow<List<Employee>> = repository.allEmployees
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val advances: StateFlow<List<AdvanceWithEmployee>> = repository.allAdvances
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Search & Filtered Advances Flow ---
    val filteredAdvances: StateFlow<List<AdvanceWithEmployee>> = combine(
        advances,
        searchQuery,
        currentSelectedCycle,
        startDateFilter,
        endDateFilter
    ) { advList, query, cycle, start, end ->
        advList.filter { adv ->
            // Search filter keyword inside Employee Name, Employee Code (e.g. EMP-1002), or Remarks
            val matchesQuery = query.isBlank() || 
                adv.employeeName.contains(query, ignoreCase = true) ||
                "EMP-${1000 + adv.employeeId}".contains(query, ignoreCase = true) ||
                (adv.remarks ?: "").contains(query, ignoreCase = true)

            // Dynamic date filter
            val matchesDateRange = if (start != null && end != null) {
                adv.advanceDate in start..end
            } else {
                adv.cycleName == cycle
            }

            matchesQuery && matchesDateRange
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Dashboard Computations ---
    val dashboardState: StateFlow<DashboardData> = combine(
        employees,
        advances
    ) { empList, advList ->
        val totalEmp = empList.size
        
        val currentCycleName = SalaryCycleUtil.getCycleForDate(LocalDate.now()).name
        val totalCycleAdvance = advList
            .filter { it.cycleName == currentCycleName }
            .sumOf { it.amount }
            
        val outstandingAdvance = advList
            .filter { !it.isSettled }
            .sumOf { it.amount }

        val recentEntries = advList.take(5)

        DashboardData(
            totalEmployees = totalEmp,
            totalAdvanceThisCycle = totalCycleAdvance,
            totalOutstandingAdvance = outstandingAdvance,
            recentAdvances = recentEntries
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardData())

    // --- Monthly Report Computations ---
    val monthlyReportState: StateFlow<MonthlyReportData> = combine(
        advances,
        currentSelectedCycle
    ) { advList, cycle ->
        val filtered = advList.filter { it.cycleName == cycle }
        
        val grouped = filtered.groupBy { it.employeeId }
        val rows = grouped.map { (empId, list) ->
            val first = list.first()
            MonthlyReportRow(
                employeeId = empId,
                employeeName = first.employeeName,
                totalAdvance = list.sumOf { it.amount }
            )
        }.sortedByDescending { it.totalAdvance }

        val grandTotal = rows.sumOf { it.totalAdvance }

        MonthlyReportData(
            cycleName = cycle,
            rows = rows,
            grandTotal = grandTotal
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonthlyReportData())

    // --- Employee Ledger Computations ---
    fun getEmployeeLedger(employeeId: Long): Flow<EmployeeLedgerData> {
        return combine(
            employees,
            advances
        ) { empList, advList ->
            val employee = empList.find { it.id == employeeId }
            if (employee == null) return@combine EmployeeLedgerData()

            val empAdvances = advList.filter { it.employeeId == employeeId }
            val groupedByCycle = empAdvances.groupBy { it.cycleName }
                .map { (cycleName, list) ->
                    EmployeeLedgerCycle(
                        cycleName = cycleName,
                        entries = list.sortedByDescending { it.advanceDate },
                        totalAdvance = list.sumOf { it.amount }
                    )
                }.sortedByDescending { it.cycleName } // Sort cycles with newest first

            val totalOutstanding = empAdvances.filter { !it.isSettled }.sumOf { it.amount }
            val totalAllTime = empAdvances.sumOf { it.amount }

            EmployeeLedgerData(
                employee = employee,
                cycles = groupedByCycle,
                totalOutstanding = totalOutstanding,
                totalAllTime = totalAllTime
            )
        }
    }

    // --- DB Mutations ---
    fun saveEmployee(id: Long, name: String, mobileNumber: String?, isActive: Boolean, onComplete: () -> Unit) {
        viewModelScope.launch {
            val emp = Employee(
                id = id,
                name = name,
                mobileNumber = mobileNumber.takeIf { !it.isNullOrBlank() },
                isActive = isActive
            )
            if (id == 0L) {
                repository.insertEmployee(emp)
            } else {
                repository.updateEmployee(emp)
            }
            onComplete()
        }
    }

    fun deleteEmployee(employee: Employee, onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteEmployee(employee)
            onComplete()
        }
    }

    fun saveAdvance(
        id: Long,
        employeeId: Long,
        amount: Double,
        advanceDate: Long,
        remarks: String?,
        isSettled: Boolean,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            val cycle = SalaryCycleUtil.getCycleForMillis(advanceDate).name
            val adv = AdvanceRecord(
                id = id,
                employeeId = employeeId,
                amount = amount,
                advanceDate = advanceDate,
                cycleName = cycle,
                remarks = remarks.takeIf { !it.isNullOrBlank() },
                isSettled = isSettled
            )
            if (id == 0L) {
                repository.insertAdvance(adv)
            } else {
                repository.updateAdvance(adv)
            }
            onComplete()
        }
    }

    fun deleteAdvance(advanceId: Long, onComplete: () -> Unit) {
        viewModelScope.launch {
            val adv = repository.getAdvanceById(advanceId)
            if (adv != null) {
                repository.deleteAdvance(adv)
            }
            onComplete()
        }
    }
}

// Supporting State Models
data class DashboardData(
    val totalEmployees: Int = 0,
    val totalAdvanceThisCycle: Double = 0.0,
    val totalOutstandingAdvance: Double = 0.0,
    val recentAdvances: List<AdvanceWithEmployee> = emptyList()
)

data class MonthlyReportRow(
    val employeeId: Long,
    val employeeName: String,
    val totalAdvance: Double
)

data class MonthlyReportData(
    val cycleName: String = "",
    val rows: List<MonthlyReportRow> = emptyList(),
    val grandTotal: Double = 0.0
)

data class EmployeeLedgerCycle(
    val cycleName: String,
    val entries: List<AdvanceWithEmployee>,
    val totalAdvance: Double
)

data class EmployeeLedgerData(
    val employee: Employee? = null,
    val cycles: List<EmployeeLedgerCycle> = emptyList(),
    val totalOutstanding: Double = 0.0,
    val totalAllTime: Double = 0.0
)
