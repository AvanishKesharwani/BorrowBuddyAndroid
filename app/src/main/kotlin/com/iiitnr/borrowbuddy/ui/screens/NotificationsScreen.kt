/**
 * ============================================================================
 * CAMPUS NOTIFICATIONS & ALERTS SCREEN (NotificationsScreen.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Displays real-time campus activity alerts (`REQUEST`, `ACCEPTED`, `DUE_SOON`,
 * `OVERDUE`, `RETURNED`, `DISPUTE`, `RATING`) from `GET /api/notifications`:
 * 1. Supports `All` / `Unread` filtering and pull-to-refresh.
 * 2. Marks individual or all alerts read via `PATCH /api/notifications` and
 *    updates the bottom bar unread badge immediately without extra API calls.
 * 3. Deep-links notifications directly to Lent, Borrowed, Disputes, or Admin.
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this is the mobile Alerts inbox. Tapping an alert marks it read via
 * `PATCH /api/notifications`, updates the bottom bar badge immediately, and jumps
 * straight to the relevant Borrowed, Lent, or Disputes screen."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iiitnr.borrowbuddy.data.BorrowBuddyApi
import com.iiitnr.borrowbuddy.data.BorrowBuddyRepository
import com.iiitnr.borrowbuddy.model.UserSummary
import com.iiitnr.borrowbuddy.ui.components.EmptyStateCard
import com.iiitnr.borrowbuddy.ui.components.ErrorBanner
import com.iiitnr.borrowbuddy.ui.components.formatRelativeTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    api: BorrowBuddyApi,
    repository: BorrowBuddyRepository,
    currentUser: UserSummary?,
    onUnreadCountChanged: (Int) -> Unit,
    onSignInClick: () -> Unit,
    onNavigateByLink: (String?) -> Unit,
) {
    if (currentUser == null) {
        Scaffold(topBar = { TopAppBar(title = { Text("Notifications", fontWeight = FontWeight.Bold) }) }) { pad ->
            Box(Modifier.fillMaxSize().padding(pad).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    title = "Sign In Required",
                    subtitle = "Sign in to view borrow requests, approvals, deadline alerts, and return notices.",
                    actionLabel = "Sign In",
                    onAction = onSignInClick,
                )
            }
        }
        return
    }

    val scope = rememberCoroutineScope()
    val notifications by repository.notifications.collectAsState()
    var unreadOnly by remember { mutableStateOf(false) }
    var isFetching by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load(force: Boolean = false, pullRefresh: Boolean = false) {
        if (pullRefresh) isRefreshing = true else isFetching = true
        try {
            val fresh = repository.loadNotifications(force = force || pullRefresh)
            onUnreadCountChanged(fresh.count { !it.read })
        } catch (e: Exception) {
            if (notifications.isEmpty()) error = e.message
        } finally {
            isFetching = false
            isRefreshing = false
        }
    }

    LaunchedEffect(currentUser.id) {
        load(force = false)
    }

    val filtered = if (unreadOnly) notifications.filter { !it.read } else notifications

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Campus Alerts", fontWeight = FontWeight.Bold) },
                actions = {
                    if (notifications.any { !it.read }) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    onUnreadCountChanged(0)
                                    runCatching { api.markAllNotificationsRead() }
                                    load(force = true)
                                }
                            },
                        ) {
                            Text("Mark All Read")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !unreadOnly,
                    onClick = { unreadOnly = false },
                    label = { Text("All (${notifications.size})") },
                )
                FilterChip(
                    selected = unreadOnly,
                    onClick = { unreadOnly = true },
                    label = { Text("Unread (${notifications.count { !it.read }})") },
                )
            }

            if (isFetching && notifications.isNotEmpty() && !isRefreshing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { scope.launch { load(force = true, pullRefresh = true) } },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (!error.isNullOrBlank()) {
                        item { ErrorBanner(error!!) }
                    }
                    if (isFetching && notifications.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    } else if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "All Caught Up!",
                                subtitle = if (unreadOnly) "You have no unread alerts." else "Campus alerts will appear here.",
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }, contentType = { "notif" }) { notif ->
                            val icon = when (notif.type.uppercase()) {
                                "OVERDUE", "PENALTY" -> Icons.Rounded.WarningAmber
                                "DUE_SOON" -> Icons.Rounded.Schedule
                                "ACCEPTED", "RETURNED" -> Icons.Rounded.CheckCircleOutline
                                "DISPUTE" -> Icons.Rounded.GppMaybe
                                else -> Icons.Rounded.Notifications
                            }
                            val tint = when (notif.type.uppercase()) {
                                "OVERDUE", "PENALTY" -> Color(0xFFE11D48)
                                "DUE_SOON" -> Color(0xFFD97706)
                                "ACCEPTED", "RETURNED" -> Color(0xFF059669)
                                "DISPUTE" -> Color(0xFFEA580C)
                                else -> MaterialTheme.colorScheme.primary
                            }

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (notif.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(
                                    1.dp,
                                    if (notif.read) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        scope.launch {
                                            if (!notif.read) {
                                                val unreadAfter = (notifications.count { !it.read } - 1).coerceAtLeast(0)
                                                onUnreadCountChanged(unreadAfter)
                                                runCatching { api.markNotificationRead(notif.id) }
                                                load(force = true)
                                            }
                                            onNavigateByLink(notif.link)
                                        }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Icon(imageVector = icon, contentDescription = null, tint = tint)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = notif.title,
                                                fontWeight = if (notif.read) FontWeight.SemiBold else FontWeight.Bold,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = formatRelativeTime(notif.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = notif.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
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
