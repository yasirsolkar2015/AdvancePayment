package com.example

import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.*
import com.example.ui.AdvanceViewModel
import com.example.ui.DashboardData
import com.example.ui.EmployeeLedgerData
import com.example.ui.MonthlyReportData
import com.example.ui.theme.*
import com.example.util.ExportUtil
import com.example.util.SalaryCycleUtil
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

sealed class Screen {
    object Dashboard : Screen()
    object Employees : Screen()
    object Advances : Screen()
    object Reports : Screen()
    data class Ledger(val employeeId: Long) : Screen()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val sharedPrefs = remember {
                context.getSharedPreferences("app_theme_prefs", android.content.Context.MODE_PRIVATE)
            }
            val savedThemeName = sharedPrefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
            val initialTheme = remember {
                try { ThemeMode.valueOf(savedThemeName) } catch (e: Exception) { ThemeMode.SYSTEM }
            }
            var themeState by remember { mutableStateOf(initialTheme) }

            val isDark = when (themeState) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            MyApplicationTheme(darkTheme = isDark) {
                MainAppScreen(
                    currentTheme = themeState,
                    onThemeChange = { newTheme ->
                        themeState = newTheme
                        sharedPrefs.edit().putString("theme_mode", newTheme.name).apply()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    currentTheme: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val viewModel: AdvanceViewModel = viewModel()

    var currentScreen by remember { mutableStateOf<Screen>(Screen.Dashboard) }

    // Dialog state controllers
    var showAddEmployeeDialog by remember { mutableStateOf(false) }
    var employeeToEdit by remember { mutableStateOf<Employee?>(null) }

    var showAddAdvanceDialog by remember { mutableStateOf(false) }
    var advanceToEdit by remember { mutableStateOf<AdvanceWithEmployee?>(null) }

    var showDatePickerRangeDialog by remember { mutableStateOf(false) }

    // Intercept hardware/gesture back buttons
    BackHandler(enabled = currentScreen !is Screen.Dashboard) {
        if (currentScreen is Screen.Ledger) {
            currentScreen = Screen.Employees
        } else {
            currentScreen = Screen.Dashboard
        }
    }

    // Load reactive StateFlows from ViewModel
    val employees by viewModel.employees.collectAsStateWithLifecycle()
    val advances by viewModel.advances.collectAsStateWithLifecycle()
    val filteredAdvances by viewModel.filteredAdvances.collectAsStateWithLifecycle()
    val dashboardData by viewModel.dashboardState.collectAsStateWithLifecycle()
    val monthlyReportData by viewModel.monthlyReportState.collectAsStateWithLifecycle()
    val selectedCycle by viewModel.currentSelectedCycle.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val startDateFilter by viewModel.startDateFilter.collectAsStateWithLifecycle()
    val endDateFilter by viewModel.endDateFilter.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier,
        topBar = {
            if (currentScreen !is Screen.Dashboard) {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = when (currentScreen) {
                                is Screen.Dashboard -> "Advance Tracker"
                                is Screen.Employees -> "Employees"
                                is Screen.Advances -> "Advances"
                                is Screen.Reports -> "Cycle Report"
                                is Screen.Ledger -> "Employee Ledger"
                            },
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (currentScreen is Screen.Ledger) {
                                    currentScreen = Screen.Employees
                                } else {
                                    currentScreen = Screen.Dashboard
                                }
                            },
                            modifier = Modifier.testTag("top_bar_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Go Back"
                            )
                        }
                    },
                    actions = {
                        // Quick contextual top bars
                        when (currentScreen) {
                            is Screen.Employees -> {
                                IconButton(
                                    onClick = {
                                        employeeToEdit = null
                                        showAddEmployeeDialog = true
                                    },
                                    modifier = Modifier.testTag("add_employee_top_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add Employee")
                                }
                            }
                            is Screen.Advances -> {
                                IconButton(
                                    onClick = {
                                        advanceToEdit = null
                                        showAddAdvanceDialog = true
                                    },
                                    modifier = Modifier.testTag("add_advance_top_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add Advance")
                                }
                            }
                            else -> {}
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        },
        bottomBar = {
            NavigationBar(
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = currentScreen is Screen.Dashboard,
                    onClick = { currentScreen = Screen.Dashboard },
                    icon = { Icon(Icons.Default.GridView, contentDescription = "Dashboard") },
                    label = { Text("Dashboard") },
                    modifier = Modifier.testTag("nav_dashboard")
                )
                NavigationBarItem(
                    selected = currentScreen is Screen.Employees || currentScreen is Screen.Ledger,
                    onClick = { currentScreen = Screen.Employees },
                    icon = { Icon(Icons.Default.PeopleOutline, contentDescription = "Employees") },
                    label = { Text("Employees") },
                    modifier = Modifier.testTag("nav_employees")
                )
                NavigationBarItem(
                    selected = currentScreen is Screen.Advances,
                    onClick = { currentScreen = Screen.Advances },
                    icon = { Icon(Icons.Default.Payments, contentDescription = "Advances") },
                    label = { Text("Advances") },
                    modifier = Modifier.testTag("nav_advances")
                )
                NavigationBarItem(
                    selected = currentScreen is Screen.Reports,
                    onClick = { currentScreen = Screen.Reports },
                    icon = { Icon(Icons.Default.Assessment, contentDescription = "Reports") },
                    label = { Text("Reports") },
                    modifier = Modifier.testTag("nav_reports")
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) {
            when (val screen = currentScreen) {
                is Screen.Dashboard -> {
                    DashboardScreen(
                        data = dashboardData,
                        currentTheme = currentTheme,
                        onThemeChange = onThemeChange,
                        onAddEmployeeClick = {
                            employeeToEdit = null
                            showAddEmployeeDialog = true
                        },
                        onAddAdvanceClick = {
                            advanceToEdit = null
                            showAddAdvanceDialog = true
                        },
                        onRecentAdvanceClick = { adv ->
                            advanceToEdit = adv
                            showAddAdvanceDialog = true
                        },
                        onViewEmployees = { currentScreen = Screen.Employees }
                    )
                }
                is Screen.Employees -> {
                    EmployeesScreen(
                        employees = employees,
                        advances = advances,
                        onEmployeeClick = { currentScreen = Screen.Ledger(it.id) },
                        onEditEmployee = { emp ->
                            employeeToEdit = emp
                            showAddEmployeeDialog = true
                        },
                        onDeleteEmployee = { viewModel.deleteEmployee(it) {} }
                    )
                }
                is Screen.Advances -> {
                    AdvancesScreen(
                        advances = filteredAdvances,
                        rawAdvances = advances,
                        searchQuery = searchQuery,
                        onSearchChange = { viewModel.searchQuery.value = it },
                        selectedCycle = selectedCycle,
                        onCycleChange = { viewModel.currentSelectedCycle.value = it },
                        startDate = startDateFilter,
                        endDate = endDateFilter,
                        onFilterClick = { showDatePickerRangeDialog = true },
                        onClearFilters = {
                            viewModel.startDateFilter.value = null
                            viewModel.endDateFilter.value = null
                        },
                        onAddAdvanceClick = {
                            advanceToEdit = null
                            showAddAdvanceDialog = true
                        },
                        onEditAdvance = { adv ->
                            advanceToEdit = adv
                            showAddAdvanceDialog = true
                        },
                        onDeleteAdvance = { viewModel.deleteAdvance(it) {} },
                        onToggleSettle = { adv ->
                            viewModel.saveAdvance(
                                id = adv.id,
                                employeeId = adv.employeeId,
                                amount = adv.amount,
                                advanceDate = adv.advanceDate,
                                remarks = adv.remarks,
                                isSettled = !adv.isSettled
                            ) {}
                        }
                    )
                }
                is Screen.Reports -> {
                    ReportsScreen(
                        reportData = monthlyReportData,
                        selectedCycle = selectedCycle,
                        onCycleChange = { viewModel.currentSelectedCycle.value = it },
                        advances = advances
                    )
                }
                is Screen.Ledger -> {
                    val ledgerFlow = remember(screen.employeeId) {
                        viewModel.getEmployeeLedger(screen.employeeId)
                    }
                    val ledgerData by ledgerFlow.collectAsStateWithLifecycle(initialValue = EmployeeLedgerData())
                    
                    LedgerScreen(
                        data = ledgerData,
                        onBackClick = { currentScreen = Screen.Employees },
                        onToggleSettle = { adv ->
                            viewModel.saveAdvance(
                                id = adv.id,
                                employeeId = adv.employeeId,
                                amount = adv.amount,
                                advanceDate = adv.advanceDate,
                                remarks = adv.remarks,
                                isSettled = !adv.isSettled
                            ) {}
                        },
                        onEditAdvance = { adv ->
                            advanceToEdit = adv
                            showAddAdvanceDialog = true
                        },
                        onDeleteAdvance = { viewModel.deleteAdvance(it) {} }
                    )
                }
            }
        }
    }

    // Dialog components
    if (showAddEmployeeDialog) {
        EmployeeFormDialog(
            employee = employeeToEdit,
            onDismiss = { showAddEmployeeDialog = false },
            onSave = { name, mobile, isActive ->
                viewModel.saveEmployee(
                    id = employeeToEdit?.id ?: 0L,
                    name = name,
                    mobileNumber = mobile,
                    isActive = isActive
                ) {
                    showAddEmployeeDialog = false
                    Toast.makeText(context, "Employee saved successfully!", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    if (showAddAdvanceDialog) {
        AdvanceFormDialog(
            advance = advanceToEdit,
            employees = employees.filter { it.isActive || advanceToEdit != null },
            onDismiss = { showAddAdvanceDialog = false },
            onSave = { employeeId, amount, date, remarks, isSettled ->
                viewModel.saveAdvance(
                    id = advanceToEdit?.id ?: 0L,
                    employeeId = employeeId,
                    amount = amount,
                    advanceDate = date,
                    remarks = remarks,
                    isSettled = isSettled
                ) {
                    showAddAdvanceDialog = false
                    Toast.makeText(context, "Advance entry saved!", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    if (showDatePickerRangeDialog) {
        DateRangePackerDialog(
            currentStart = startDateFilter,
            currentEnd = endDateFilter,
            onDismiss = { showDatePickerRangeDialog = false },
            onSelect = { start, end ->
                viewModel.startDateFilter.value = start
                viewModel.endDateFilter.value = end
                showDatePickerRangeDialog = false
            }
        )
    }
}

// ==========================================
// SCREEN 1: DASHBOARD
// ==========================================
@Composable
fun DashboardScreen(
    data: DashboardData,
    currentTheme: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    onAddEmployeeClick: () -> Unit,
    onAddAdvanceClick: () -> Unit,
    onRecentAdvanceClick: (AdvanceWithEmployee) -> Unit,
    onViewEmployees: () -> Unit
) {
    val currentCycleName = remember { SalaryCycleUtil.getCycleForDate(LocalDate.now()).name }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Bento Header Block
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Tracker",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = BentoTheme.colors.textDark,
                    letterSpacing = (-0.8).sp
                )
                Text(
                    text = currentCycleName,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = BentoTheme.colors.textMedium
                )
            }
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Beautiful Bento-style Theme Cycle Switcher Task
                IconButton(
                    onClick = {
                        val nextTheme = when (currentTheme) {
                            ThemeMode.SYSTEM -> ThemeMode.LIGHT
                            ThemeMode.LIGHT -> ThemeMode.DARK
                            ThemeMode.DARK -> ThemeMode.SYSTEM
                        }
                        onThemeChange(nextTheme)
                    },
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(BentoTheme.colors.secondary)
                        .testTag("theme_toggle_btn")
                ) {
                    val icon = when (currentTheme) {
                        ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                        ThemeMode.LIGHT -> Icons.Default.LightMode
                        ThemeMode.DARK -> Icons.Default.DarkMode
                    }
                    val contentDesc = when (currentTheme) {
                        ThemeMode.SYSTEM -> "System Theme"
                        ThemeMode.LIGHT -> "Light Theme"
                        ThemeMode.DARK -> "Dark Theme"
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDesc,
                        tint = BentoTheme.colors.textDark,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Bento User Profile Avatar Badge
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(BentoTheme.colors.primary)
                        .clickable { /* Profile setup */ }
                        .testTag("avatar_profile_badge"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "YS",
                        fontWeight = FontWeight.Bold,
                        color = BentoTheme.colors.textDark,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // 2. Large Highlight Stat Card (Col span 2 style)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = BentoTheme.colors.primary
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Advances",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = BentoTheme.colors.textDark
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(BentoTheme.colors.secondary)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "THIS CYCLE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = BentoTheme.colors.textDark,
                            fontSize = 9.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = SalaryCycleUtil.formatCurrency(data.totalAdvanceThisCycle),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Black,
                    color = BentoTheme.colors.textDark,
                    letterSpacing = (-1.5).sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "+12% from last cycle period",
                    style = MaterialTheme.typography.bodySmall,
                    color = BentoTheme.colors.textBodySmall,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                )
            }
        }

        // 3. Small Adjacent Stat Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { onViewEmployees() },
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = BentoTheme.colors.secondary)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Active Staff",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = BentoTheme.colors.textBodySmall
                    )
                    Text(
                        text = "${data.totalEmployees}",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = BentoTheme.colors.textDarkGrey
                    )
                }
            }

            Card(
                modifier = Modifier
                    .weight(1f),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = BentoTheme.colors.tertiary)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Outstanding",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = BentoTheme.colors.textBodySmall
                    )
                    Text(
                        text = SalaryCycleUtil.formatCurrency(data.totalOutstandingAdvance),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = BentoTheme.colors.textDarkGrey,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 4. Quick Actions block
        Text(
            text = "Quick Actions",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = BentoTheme.colors.textMedium,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onAddEmployeeClick,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("dashboard_add_emp_btn"),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BentoTheme.colors.tertiary,
                    contentColor = BentoTheme.colors.textDarkGrey
                ),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Staff", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
            }

            Button(
                onClick = onAddAdvanceClick,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("dashboard_add_adv_btn"),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BentoTheme.colors.primary,
                    contentColor = BentoTheme.colors.textDark
                ),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Icon(Icons.Default.AddCard, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Advance", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // 5. Recent Advances Listing
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent Advances",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = BentoTheme.colors.textMedium
            )
            TextButton(
                onClick = onViewEmployees,
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(
                    text = "VIEW ALL",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = BentoTheme.colors.textDark
                )
            }
        }

        if (data.recentAdvances.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.ReceiptLong,
                        contentDescription = null,
                        tint = BentoTheme.colors.textMedium.copy(alpha = 0.5f),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No recent advance entries",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BentoTheme.colors.textMedium
                    )
                }
            }
        } else {
            // White rounded box container just like mockup
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = BentoTheme.colors.white),
                border = BorderStroke(1.dp, BentoTheme.colors.secondary.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    data.recentAdvances.forEach { adv ->
                        RecentAdvanceItem(
                            advance = adv,
                            onClick = { onRecentAdvanceClick(adv) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    subtext: String? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = onClick != null) { onClick?.invoke() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.outline,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtext != null) {
                Text(
                    text = subtext,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
fun RecentAdvanceItem(
    advance: AdvanceWithEmployee,
    onClick: () -> Unit
) {
    val initials = remember(advance.employeeName) {
        advance.employeeName.trim().split("\\s+".toRegex())
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .take(2)
            .joinToString("")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(vertical = 10.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Initials avatar box
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(BentoTheme.colors.tertiary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials.ifBlank { "AT" },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = BentoTheme.colors.textDark
            )
        }

        // Mid text info
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = advance.employeeName,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium,
                color = BentoTheme.colors.textDarkGrey
            )
            val desc = remember(advance.remarks) {
                if (advance.remarks.isNullOrBlank()) "Advance payment" else advance.remarks
            }
            Text(
                text = "${SalaryCycleUtil.formatMillisDate(advance.advanceDate)} • $desc",
                style = MaterialTheme.typography.bodySmall,
                color = BentoTheme.colors.textMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Amount right text
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = SalaryCycleUtil.formatCurrency(advance.amount),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = BentoTheme.colors.textDark
            )
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (advance.isSettled) Color(0xFFE8F5E9) else Color(0xFFFFF3E0)
                    )
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = if (advance.isSettled) "Settled" else "Outstanding",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 8.sp,
                    color = if (advance.isSettled) Color(0xFF2E7D32) else Color(0xFFE65100),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// ==========================================
// SCREEN 2: EMPLOYEES
// ==========================================
@Composable
fun EmployeesScreen(
    employees: List<Employee>,
    advances: List<AdvanceWithEmployee>,
    onEmployeeClick: (Employee) -> Unit,
    onEditEmployee: (Employee) -> Unit,
    onDeleteEmployee: (Employee) -> Unit
) {
    if (employees.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Group,
                    contentDescription = null,
                    modifier = Modifier.size(72.dp),
                    tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "No Employees Added Yet",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Add employees to record advances and view individual ledgers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(employees, key = { it.id }) { emp ->
                var showDeleteConfirm by remember { mutableStateOf(false) }

                EmployeeItemCard(
                    employee = emp,
                    advances = advances.filter { it.employeeId == emp.id },
                    onClick = { onEmployeeClick(emp) },
                    onEdit = { onEditEmployee(emp) },
                    onDelete = { showDeleteConfirm = true }
                )

                if (showDeleteConfirm) {
                    AlertDialog(
                        onDismissRequest = { showDeleteConfirm = false },
                        title = { Text("Delete Employee?") },
                        text = {
                            Text(
                                "Are you sure you want to delete ${emp.name}? " +
                                "All advances associated with this employee will be deleted permanently."
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    onDeleteEmployee(emp)
                                    showDeleteConfirm = false
                                }
                            ) {
                                Text("Delete", color = MaterialTheme.colorScheme.error)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDeleteConfirm = false }) {
                                Text("Cancel")
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun EmployeeItemCard(
    employee: Employee,
    advances: List<AdvanceWithEmployee>,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val totalAdvance = remember(advances) { advances.sumOf { it.amount } }
    val totalOutstanding = remember(advances) { advances.filter { !it.isSettled }.sumOf { it.amount } }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = employee.name,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (employee.isActive) Color(0xFFE8F5E9) else Color(0xFFECEFF1)
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (employee.isActive) "Active" else "Inactive",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (employee.isActive) Color(0xFF2E7D32) else Color(0xFF546E7A),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = "Employee ID: ${employee.formattedId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }

                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Body info
            if (!employee.mobileNumber.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.outline
                    )
                    Text(
                        text = employee.mobileNumber,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Divider line
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(12.dp))

            // Stats footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Total Cumulative Advance",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Text(
                        text = SalaryCycleUtil.formatCurrency(totalAdvance),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Outstanding Advance",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Text(
                        text = SalaryCycleUtil.formatCurrency(totalOutstanding),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (totalOutstanding > 0) Color(0xFFE65100) else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "View Ledger",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// ==========================================
// SCREEN 3: ADVANES LIST
// ==========================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvancesScreen(
    advances: List<AdvanceWithEmployee>,
    rawAdvances: List<AdvanceWithEmployee>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedCycle: String,
    onCycleChange: (String) -> Unit,
    startDate: Long?,
    endDate: Long?,
    onFilterClick: () -> Unit,
    onClearFilters: () -> Unit,
    onAddAdvanceClick: () -> Unit,
    onEditAdvance: (AdvanceWithEmployee) -> Unit,
    onDeleteAdvance: (Long) -> Unit,
    onToggleSettle: (AdvanceWithEmployee) -> Unit
) {
    val context = LocalContext.current

    // Aggregate unique cycle names from all advances, sorting Chronologically
    val cycles = remember(rawAdvances) {
        val calculated = SalaryCycleUtil.getRecentCycles()
        val inDb = rawAdvances.map { it.cycleName }.distinct()
        (calculated.map { it.name } + inDb).distinct()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Upper search and filters column
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Search field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("advances_search_input"),
                placeholder = { Text("Search Employee Name, ID, Remarks...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    focusedContainerColor = MaterialTheme.colorScheme.background
                )
            )

            // Cycle dropdown and date range buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                var cycleExpanded by remember { mutableStateOf(false) }

                Box(modifier = Modifier.weight(1.3f)) {
                    Button(
                        onClick = { cycleExpanded = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("cycle_selector_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Cycle: " + if (startDate != null && endDate != null) "Custom Date" else selectedCycle.split(" - ").firstOrNull()?.split(" ")?.drop(1)?.joinToString(" ") ?: selectedCycle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                    }

                    DropdownMenu(
                        expanded = cycleExpanded,
                        onDismissRequest = { cycleExpanded = false },
                        modifier = Modifier.requiredWidthIn(min = 200.dp)
                    ) {
                        cycles.forEach { valName ->
                            DropdownMenuItem(
                                text = { Text(valName) },
                                onClick = {
                                    onClearFilters()
                                    onCycleChange(valName)
                                    cycleExpanded = false
                                }
                            )
                        }
                    }
                }

                // Range pick button
                IconButton(
                    onClick = onFilterClick,
                    modifier = Modifier
                        .background(
                            if (startDate != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .size(48.dp)
                        .testTag("filter_range_btn")
                ) {
                    Icon(
                        Icons.Default.FilterList,
                        contentDescription = "Custom Date Filter",
                        tint = if (startDate != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Export active items button
                IconButton(
                    onClick = {
                        ExportUtil.exportAdvancesToCsv(context, if (startDate != null && endDate != null) "CustomDateRange" else selectedCycle, advances)
                    },
                    modifier = Modifier
                        .background(
                            MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .size(48.dp)
                        .testTag("export_csv_btn")
                ) {
                    Icon(
                        Icons.Default.IosShare,
                        contentDescription = "Export to Excel CSV",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Custom range indicator chip
            if (startDate != null && endDate != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Range: ${SalaryCycleUtil.formatMillisDate(startDate)} to ${SalaryCycleUtil.formatMillisDate(endDate)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(onClick = onClearFilters) {
                        Text("Clear Custom Filters")
                    }
                }
            }
        }

        // List contents
        if (advances.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Payments,
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No Advances Found",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Change the selected cycle, adjust search query, or record a new advance entry.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(advances, key = { it.id }) { adv ->
                    var showDeleteConfirm by remember { mutableStateOf(false) }

                    AdvanceItemCard(
                        advance = adv,
                        onEdit = { onEditAdvance(adv) },
                        onDelete = { showDeleteConfirm = true },
                        onToggleSettle = { onToggleSettle(adv) }
                    )

                    if (showDeleteConfirm) {
                        AlertDialog(
                            onDismissRequest = { showDeleteConfirm = false },
                            title = { Text("Delete Advance Record?") },
                            text = {
                                Text(
                                    "Are you sure you want to delete this advance entry of " +
                                    "${SalaryCycleUtil.formatCurrency(adv.amount)} for ${adv.employeeName}?"
                                )
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        onDeleteAdvance(adv.id)
                                        showDeleteConfirm = false
                                    }
                                ) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showDeleteConfirm = false }) {
                                    Text("Cancel")
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdvanceItemCard(
    advance: AdvanceWithEmployee,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleSettle: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = advance.employeeName,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Employee ID: EMP-${1000 + advance.employeeId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }

                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Info rows
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Advance Date",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Text(
                        text = SalaryCycleUtil.formatMillisDate(advance.advanceDate),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Amount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Text(
                        text = SalaryCycleUtil.formatCurrency(advance.amount),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (!advance.remarks.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    Text(
                        text = "Remarks: ${advance.remarks}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Divider line
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(12.dp))

            // Action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (advance.isSettled) Color(0xFF2E7D32) else Color(0xFFE65100))
                    )
                    Text(
                        text = if (advance.isSettled) "Repaid / Settled" else "Outstanding Advance",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (advance.isSettled) Color(0xFF2E7D32) else Color(0xFFE65100)
                    )
                }

                Button(
                    onClick = onToggleSettle,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (advance.isSettled) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (advance.isSettled) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.height(36.dp).testTag("action_toggle_settled")
                ) {
                    Text(
                        text = if (advance.isSettled) "Mark Outstanding" else "Mark Settled",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// ==========================================
// SCREEN 4: MONTHLY REPORTS SCREEN
// ==========================================
@Composable
fun ReportsScreen(
    reportData: MonthlyReportData,
    selectedCycle: String,
    onCycleChange: (String) -> Unit,
    advances: List<AdvanceWithEmployee>
) {
    val context = LocalContext.current

    val cycles = remember(advances) {
        val calculated = SalaryCycleUtil.getRecentCycles()
        val inDb = advances.map { it.cycleName }.distinct()
        (calculated.map { it.name } + inDb).distinct()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Selector bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                var cycleExpanded by remember { mutableStateOf(false) }

                Box(modifier = Modifier.weight(1f)) {
                    Button(
                        onClick = { cycleExpanded = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("report_cycle_picker"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Select Cycle: $selectedCycle",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                    }

                    DropdownMenu(
                        expanded = cycleExpanded,
                        onDismissRequest = { cycleExpanded = false },
                        modifier = Modifier.requiredWidthIn(min = 280.dp)
                    ) {
                        cycles.forEach { valName ->
                            DropdownMenuItem(
                                text = { Text(valName) },
                                onClick = {
                                    onCycleChange(valName)
                                    cycleExpanded = false
                                }
                            )
                        }
                    }
                }

                // Share PDF action
                Button(
                    onClick = {
                        ExportUtil.exportAdvancesToPdf(
                            context = context,
                            title = "Salary Cycle Report",
                            subtitle = "Cycle: $selectedCycle",
                            advances = advances.filter { it.cycleName == selectedCycle },
                            grandTotal = reportData.grandTotal
                        )
                    },
                    modifier = Modifier.height(48.dp).testTag("report_pdf_export_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export PDF", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Report summary contents
        if (reportData.rows.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Assessment,
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No advances in this cycle",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Salary Cycle: $selectedCycle has no advances. Try selecting a different cycle from the dropdown.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Grand Total Overview card
                Card(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Cycle Grand Total",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = selectedCycle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                            )
                        }

                        Text(
                            text = SalaryCycleUtil.formatCurrency(reportData.grandTotal),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                // Column listing of employee-wise summaries for this cycle
                Text(
                    text = "Employee Summary",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(reportData.rows, key = { it.employeeId }) { row ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.employeeName,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Employee ID: EMP-${1000 + row.employeeId}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                }

                                Text(
                                    text = SalaryCycleUtil.formatCurrency(row.totalAdvance),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// SCREEN 5: EMPLOYEE LEDGER (SUB-VIEW)
// ==========================================
@Composable
fun LedgerScreen(
    data: EmployeeLedgerData,
    onBackClick: () -> Unit,
    onToggleSettle: (AdvanceWithEmployee) -> Unit,
    onEditAdvance: (AdvanceWithEmployee) -> Unit,
    onDeleteAdvance: (Long) -> Unit
) {
    if (data.employee == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val context = LocalContext.current
    val employee = data.employee

    Column(modifier = Modifier.fillMaxSize()) {
        // Executive Profile Banner
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = employee.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Employee ID: ${employee.formattedId}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline
                        )
                        if (!employee.mobileNumber.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Phone,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = MaterialTheme.colorScheme.outline
                                )
                                Text(
                                    text = employee.mobileNumber,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Floating Status
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (employee.isActive) Color(0xFFE8F5E9) else Color(0xFFECEFF1)
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (employee.isActive) "Active" else "Inactive",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (employee.isActive) Color(0xFF2E7D32) else Color(0xFF546E7A),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Spacer(modifier = Modifier.height(14.dp))

                // Global Stats
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Outstanding Owed",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = SalaryCycleUtil.formatCurrency(data.totalOutstanding),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (data.totalOutstanding > 0) Color(0xFFE65100) else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "All-Time Advances",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = SalaryCycleUtil.formatCurrency(data.totalAllTime),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Action share LEDGER pdf
                Button(
                    onClick = {
                        val flatList = data.cycles.flatMap { it.entries }
                        ExportUtil.exportAdvancesToPdf(
                            context = context,
                            title = "${employee.name} Ledger",
                            subtitle = "Employee ID: ${employee.formattedId} • Outstanding: ${SalaryCycleUtil.formatCurrency(data.totalOutstanding)}",
                            advances = flatList,
                            grandTotal = data.totalAllTime
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("ledger_pdf_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export Complete Ledger PDF", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Cycle grouping listing
        Text(
            text = "Ledger Cycles History",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )

        if (data.cycles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Inventory2,
                        contentDescription = null,
                        modifier = Modifier.size(60.dp),
                        tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No recorded advances for user",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(data.cycles) { cycleGroup ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            // Cycle Header
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = cycleGroup.cycleName,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )

                                Text(
                                    text = "Total: " + SalaryCycleUtil.formatCurrency(cycleGroup.totalAdvance),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(8.dp))

                            // Entries rows under this cycle
                            cycleGroup.entries.forEach { entry ->
                                var showDeleteConfirm by remember { mutableStateOf(false) }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = SalaryCycleUtil.formatMillisDate(entry.advanceDate),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (!entry.remarks.isNullOrBlank()) {
                                                Text(
                                                    text = entry.remarks,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.outline
                                                )
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = SalaryCycleUtil.formatCurrency(entry.amount),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )

                                            // Edit/Delete tools
                                            IconButton(onClick = { onEditAdvance(entry) }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(16.dp))
                                            }
                                            IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    // Settle button in Ledger
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (entry.isSettled) "Settled" else "Outstanding",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (entry.isSettled) Color(0xFF2E7D32) else Color(0xFFE65100),
                                            fontWeight = FontWeight.Bold
                                        )

                                        TextButton(
                                            onClick = { onToggleSettle(entry) },
                                            colors = ButtonDefaults.textButtonColors(
                                                contentColor = MaterialTheme.colorScheme.primary
                                            )
                                        ) {
                                            Text(
                                                text = if (entry.isSettled) "Mark Outstanding" else "Mark Paid",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                if (showDeleteConfirm) {
                                    AlertDialog(
                                        onDismissRequest = { showDeleteConfirm = false },
                                        title = { Text("Delete advance entry?") },
                                        text = { Text("Are you sure you want to delete this specific entry of ${SalaryCycleUtil.formatCurrency(entry.amount)}?") },
                                        confirmButton = {
                                            TextButton(
                                                onClick = {
                                                    onDeleteAdvance(entry.id)
                                                    showDeleteConfirm = false
                                                }
                                            ) {
                                                Text("Delete", color = MaterialTheme.colorScheme.error)
                                            }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = { showDeleteConfirm = false }) {
                                                Text("Cancel")
                                            }
                                        }
                                    )
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// FORM 1: EMPLOYEE FORM DIALOG
// ==========================================
@Composable
fun EmployeeFormDialog(
    employee: Employee?,
    onDismiss: () -> Unit,
    onSave: (name: String, mobile: String?, isActive: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(employee?.name ?: "") }
    var mobile by remember { mutableStateOf(employee?.mobileNumber ?: "") }
    var isActive by remember { mutableStateOf(employee?.isActive ?: true) }

    var hasAttempted by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = if (employee == null) "Add Employee" else "Edit Employee",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                // Employee Name
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Employee Name *") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("employee_form_name_input"),
                    singleLine = true,
                    isError = hasAttempted && name.isBlank()
                )
                if (hasAttempted && name.isBlank()) {
                    Text(
                        text = "Name cannot be empty",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                // Mobile Number
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile Number (Optional)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("employee_form_phone_input"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )

                // Status Checkbox
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = isActive,
                        onCheckedChange = { isActive = it },
                        modifier = Modifier.testTag("employee_form_status_checkbox")
                    )
                    Text("Employee is Active", style = MaterialTheme.typography.bodyLarge)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            hasAttempted = true
                            if (name.isNotBlank()) {
                                onSave(name, mobile, isActive)
                            }
                        },
                        modifier = Modifier.testTag("employee_form_save_btn")
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}

// ==========================================
// FORM 2: ADVANCE ENTRY DIALOG
// ==========================================
@Composable
fun AdvanceFormDialog(
    advance: AdvanceWithEmployee?,
    employees: List<Employee>,
    onDismiss: () -> Unit,
    onSave: (employeeId: Long, amount: Double, date: Long, remarks: String?, isSettled: Boolean) -> Unit
) {
    val context = LocalContext.current

    var selectedEmployee by remember {
        mutableStateOf(employees.find { it.id == advance?.employeeId } ?: employees.firstOrNull())
    }

    var amountStr by remember {
        mutableStateOf(advance?.amount?.let {
            val isWhole = (it - it.toLong()) == 0.0
            if (isWhole) "${it.toLong()}" else "$it"
        } ?: "")
    }

    var selectedDate by remember {
        mutableStateOf(advance?.advanceDate ?: System.currentTimeMillis())
    }

    var remarks by remember { mutableStateOf(advance?.remarks ?: "") }
    var isSettled by remember { mutableStateOf(advance?.isSettled ?: false) }

    var showEmployeeSelector by remember { mutableStateOf(false) }
    var hasAttempted by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .verticalScroll(rememberScrollState()),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = if (advance == null) "New Advance Entry" else "Edit Advance",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                // Select Employee Box
                Column {
                    Text(
                        text = "Employee",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (employees.isEmpty()) {
                        Text(
                            text = "Add and Activate Employees first!",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        val currentEmpName = selectedEmployee?.name ?: "Select Employee"
                        Button(
                            onClick = { showEmployeeSelector = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("advance_form_emp_selector"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = currentEmpName,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        }
                    }
                }

                // Amount
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Advance Amount (₹) *") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("advance_form_amount_input"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = hasAttempted && (amountStr.toDoubleOrNull() == null || amountStr.toDouble() <= 0)
                )
                if (hasAttempted && (amountStr.toDoubleOrNull() == null || amountStr.toDouble() <= 0)) {
                    Text(
                        text = "Ener a valid positive amount",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                // Date Picker Block
                Column {
                    Text(
                        text = "Advance Date",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            val currentDate = Instant.ofEpochMilli(selectedDate)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                            
                            DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    val local = LocalDate.of(year, month + 1, dayOfMonth)
                                    selectedDate = local.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                },
                                currentDate.year,
                                currentDate.monthValue - 1,
                                currentDate.dayOfMonth
                            ).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("advance_form_date_picker"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = SalaryCycleUtil.formatMillisDate(selectedDate),
                                fontWeight = FontWeight.Bold
                            )
                            Icon(Icons.Default.CalendarToday, contentDescription = null)
                        }
                    }
                    Text(
                        text = "Belongs to Salary Cycle: " + SalaryCycleUtil.getCycleForMillis(selectedDate).name,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                // Remarks
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks / Purpose") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("advance_form_remarks_input"),
                    minLines = 2,
                    maxLines = 3
                )

                // Settlement Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mark Paid / Settled", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                        Text("Check this box if employee returned this advance payment", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                    }
                    Switch(
                        checked = isSettled,
                        onCheckedChange = { isSettled = it },
                        modifier = Modifier.testTag("advance_form_settle_switch")
                    )
                }

                // Form Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            hasAttempted = true
                            val amountVal = amountStr.toDoubleOrNull()
                            val employeeVal = selectedEmployee

                            if (employeeVal != null && amountVal != null && amountVal > 0) {
                                onSave(employeeVal.id, amountVal, selectedDate, remarks, isSettled)
                            }
                        },
                        enabled = employees.isNotEmpty(),
                        modifier = Modifier.testTag("advance_form_save_btn")
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }

    // Modal employee list search picker
    if (showEmployeeSelector) {
        Dialog(onDismissRequest = { showEmployeeSelector = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                     .heightIn(max = 450.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                var searchEmployeeText by remember { mutableStateOf("") }
                val filteredList = remember(employees, searchEmployeeText) {
                    employees.filter {
                        it.name.contains(searchEmployeeText, ignoreCase = true) ||
                        it.formattedId.contains(searchEmployeeText, ignoreCase = true)
                    }
                }

                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Select Employee",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = searchEmployeeText,
                        onValueChange = { searchEmployeeText = it },
                        placeholder = { Text("Search employees") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (filteredList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No employees matching filter")
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            items(filteredList) { emp ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedEmployee = emp
                                            showEmployeeSelector = false
                                        }
                                        .padding(vertical = 12.dp, horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(emp.name, fontWeight = FontWeight.Bold)
                                        Text(emp.formattedId, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                                    }
                                    if (selectedEmployee?.id == emp.id) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    TextButton(
                        onClick = { showEmployeeSelector = false },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

// ==========================================
// FILTER DIALOG: CUSTOM DATE RANGE
// ==========================================
@Composable
fun DateRangePackerDialog(
    currentStart: Long?,
    currentEnd: Long?,
    onDismiss: () -> Unit,
    onSelect: (start: Long, end: Long) -> Unit
) {
    val context = LocalContext.current

    var startLocal by remember {
        mutableStateOf(currentStart?.let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
        } ?: LocalDate.now())
    }

    var endLocal by remember {
        mutableStateOf(currentEnd?.let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
        } ?: LocalDate.now())
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Pick Custom Date Range",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                // Start Date Pick list
                Column {
                    Text("Start Date", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    startLocal = LocalDate.of(year, month + 1, dayOfMonth)
                                    if (startLocal.isAfter(endLocal)) {
                                        endLocal = startLocal
                                    }
                                },
                                startLocal.year,
                                startLocal.monthValue - 1,
                                startLocal.dayOfMonth
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text(startLocal.toString(), fontWeight = FontWeight.Bold)
                    }
                }

                // End Date Pick list
                Column {
                    Text("End Date", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    endLocal = LocalDate.of(year, month + 1, dayOfMonth)
                                },
                                endLocal.year,
                                endLocal.monthValue - 1,
                                endLocal.dayOfMonth
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text(endLocal.toString(), fontWeight = FontWeight.Bold)
                    }
                }

                if (startLocal.isAfter(endLocal)) {
                    Text(
                        text = "Error: Start Date must be before or equal to End Date",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (!startLocal.isAfter(endLocal)) {
                                val sMillis = startLocal.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                // Extend end date to 23:59:59 key block to capture full end date advances
                                val eMillis = endLocal.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
                                onSelect(sMillis, eMillis)
                            }
                        },
                        enabled = !startLocal.isAfter(endLocal)
                    ) {
                        Text("Apply Filters")
                    }
                }
            }
        }
    }
}
