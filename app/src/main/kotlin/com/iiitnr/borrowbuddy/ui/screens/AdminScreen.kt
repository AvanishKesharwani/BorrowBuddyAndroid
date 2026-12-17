/**
 * ============================================================================
 * CAMPUS FACULTY & ADMIN CONTROL PANEL (AdminScreen.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Role-restricted (`role == "ADMIN"`) administrative dashboard loaded in parallel
 * across 5 backend endpoints:
 * 1. `Overview`: Campus KPIs (students, items, active/overdue loans, penalties,
 *    average trust scores) + Virtual Time-Travel Simulator (`/api/simulation/time`).
 * 2. `Users`: Student directory with one-tap Suspend / Unsuspend (`/api/admin/users`).
 * 3. `Items`: Catalog audit with admin removal powers (`/api/admin/items`).
 * 4. `Rules`: Global daily penalty % and max cap % settings (`/api/admin/config`).
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this is the native Admin Panel. It loads all 5 admin APIs
 * concurrently using Kotlin coroutines (`async`) and gives faculty oversight
 * over users, listings, penalty rates, and our overdue time-travel simulator."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iiitnr.borrowbuddy.data.BorrowBuddyApi
import com.iiitnr.borrowbuddy.model.AdminItemDto
import com.iiitnr.borrowbuddy.model.AdminStatsResponse
import com.iiitnr.borrowbuddy.model.AdminUserDto
import com.iiitnr.borrowbuddy.model.SimulationTimeResponse
import com.iiitnr.borrowbuddy.ui.components.ErrorBanner
import com.iiitnr.borrowbuddy.ui.components.StatusBadge
import com.iiitnr.borrowbuddy.ui.components.formatCustomDate
import com.iiitnr.borrowbuddy.ui.components.formatINR
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    api: BorrowBuddyApi,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableIntStateOf(0) }
    var stats by remember { mutableStateOf<AdminStatsResponse?>(null) }
    var users by remember { mutableStateOf<List<AdminUserDto>>(emptyList()) }
    var items by remember { mutableStateOf<List<AdminItemDto>>(emptyList()) }
    var simTime by remember { mutableStateOf<SimulationTimeResponse?>(null) }
    var dailyRate by remember { mutableStateOf("5") }
    var maxCap by remember { mutableStateOf("50") }
    var isLoading by remember { mutableStateOf(true) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun loadAll() {
        isLoading = true
        error = null
        try {
            coroutineScope {
                val statsDef = async { api.getAdminStats() }
                val usersDef = async { api.getAdminUsers().users }
                val itemsDef = async { api.getAdminItems().items }
                val simDef = async { api.getSimulationTime() }
                val cfgDef = async { api.getAdminConfig().config }

                stats = statsDef.await()
                users = usersDef.await()
                items = itemsDef.await()
                simTime = simDef.await()
                cfgDef.await()?.let { cfg ->
                    dailyRate = (cfg.penaltyRateDaily * 100).toInt().toString()
                    maxCap = (cfg.penaltyMaxPercent * 100).toInt().toString()
                }
            }
        } catch (e: Exception) {
            error = e.message
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadAll()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Control Panel", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Overview", maxLines = 1) })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Users (${users.size})", maxLines = 1) })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Items (${items.size})", maxLines = 1) })
                Tab(selected = activeTab == 3, onClick = { activeTab = 3 }, text = { Text("Rules", maxLines = 1) })
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (!feedback.isNullOrBlank()) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(14.dp)) {
                            Text(
                                text = feedback!!,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                            )
                        }
                    }
                }
                if (!error.isNullOrBlank()) {
                    item { ErrorBanner(error!!) { error = null } }
                }

                if (isLoading) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                } else {
                    when (activeTab) {
                        0 -> {
                            stats?.let { s ->
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        AdminKpiCard("Students", s.totalStudents.toString(), Modifier.weight(1f))
                                        AdminKpiCard("Listed Items", s.totalItems.toString(), Modifier.weight(1f))
                                    }
                                }
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        AdminKpiCard("Active Loans", s.activeBorrowings.toString(), Modifier.weight(1f))
                                        AdminKpiCard("Overdue", s.overdueTransactions.toString(), Modifier.weight(1f))
                                    }
                                }
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        AdminKpiCard("Open Disputes", s.disputedTransactions.toString(), Modifier.weight(1f))
                                        AdminKpiCard("Penalties", formatINR(s.totalSimulatedPenalties), Modifier.weight(1f))
                                    }
                                }
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        AdminKpiCard("Avg Rating", "⭐ ${s.averageStudentRating}", Modifier.weight(1f))
                                        AdminKpiCard("Avg Reliability", "${s.averageReliability}%", Modifier.weight(1f))
                                    }
                                }
                            }
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Campus Time-Travel Simulator", fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "Simulated Now: ${formatCustomDate(simTime?.simulatedNow)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    scope.launch {
                                                        runCatching { api.simulateTime("advance", 24) }
                                                        feedback = "Fast-forwarded +1 Day"
                                                        loadAll()
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                            ) { Text("+1 Day") }
                                            OutlinedButton(
                                                onClick = {
                                                    scope.launch {
                                                        runCatching { api.simulateTime("advanceToDeadline", 24) }
                                                        feedback = "Jumped past earliest deadline"
                                                        loadAll()
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                            ) { Text("Past Due") }
                                            TextButton(
                                                onClick = {
                                                    scope.launch {
                                                        runCatching { api.simulateTime("reset", 0) }
                                                        feedback = "Clock reset"
                                                        loadAll()
                                                    }
                                                },
                                            ) { Text("Reset") }
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            items(users, key = { it.id }) { u ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${u.name} (${u.role})", fontWeight = FontWeight.Bold)
                                            Text("${u.studentId} • ${u.email}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("⭐ ${u.rating} • ${u.reliabilityScore.toInt()}% • Items: ${u._count?.items ?: 0}", style = MaterialTheme.typography.labelSmall)
                                        }
                                        if (u.role != "ADMIN") {
                                            OutlinedButton(
                                                onClick = {
                                                    scope.launch {
                                                        runCatching { api.toggleSuspendUser(u.id, !u.isSuspended) }
                                                        feedback = if (!u.isSuspended) "${u.name} suspended" else "${u.name} reactivated"
                                                        loadAll()
                                                    }
                                                },
                                            ) {
                                                Text(if (u.isSuspended) "Unsuspend" else "Suspend")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        2 -> {
                            items(items, key = { it.id }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(item.name, fontWeight = FontWeight.Bold)
                                            Text("Owner: ${item.owner?.name ?: "—"} • ${item.category}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            StatusBadge(item.availability)
                                        }
                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    runCatching { api.deleteAdminItem(item.id) }
                                                    feedback = "Removed ${item.name}"
                                                    loadAll()
                                                }
                                            },
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text("Overdue Penalty Configuration", fontWeight = FontWeight.Bold)
                                        OutlinedTextField(
                                            value = dailyRate,
                                            onValueChange = { dailyRate = it },
                                            label = { Text("Daily Penalty Rate (%)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        OutlinedTextField(
                                            value = maxCap,
                                            onValueChange = { maxCap = it },
                                            label = { Text("Maximum Penalty Cap (% of Value)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    val d = (dailyRate.toDoubleOrNull() ?: 5.0) / 100.0
                                                    val m = (maxCap.toDoubleOrNull() ?: 50.0) / 100.0
                                                    runCatching { api.updateAdminConfig(d, m) }
                                                        .onSuccess { feedback = "Penalty rules updated" }
                                                        .onFailure { error = it.message }
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text("Save Penalty Rules")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminKpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        }
    }
}

