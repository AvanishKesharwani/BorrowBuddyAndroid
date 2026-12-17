/**
 * ============================================================================
 * STUDENT PROFILE, REPUTATION & SETTINGS SCREEN (ProfileScreen.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Displays a student's campus trust dossier from `GET /api/profile/{id}`:
 * 1. Shows Roll Number, Branch, Year, 5-star Campus Rating, Reliability Score (%),
 *    and lifetime Borrowed / Returned / Active / Lent counters.
 * 2. Lists items owned by the student and peer review testimonials received.
 * 3. On the user's own Profile tab, provides Theme switching (System/Light/Dark),
 *    shortcuts to Dispute Center & Admin Panel (for `ADMIN` role), and Sign Out.
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this screen serves both as the student's own Profile & Settings
 * hub and as a public peer trust profile when tapping any item owner or borrower."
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.iiitnr.borrowbuddy.AppConfig
import com.iiitnr.borrowbuddy.data.BorrowBuddyRepository
import com.iiitnr.borrowbuddy.model.ProfileResponse
import com.iiitnr.borrowbuddy.model.UserSummary
import com.iiitnr.borrowbuddy.ui.components.EmptyStateCard
import com.iiitnr.borrowbuddy.ui.components.ErrorBanner
import com.iiitnr.borrowbuddy.ui.components.StatusBadge
import com.iiitnr.borrowbuddy.ui.components.UserAvatar
import com.iiitnr.borrowbuddy.ui.components.formatShortDate
import com.iiitnr.borrowbuddy.ui.theme.ThemePreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    repository: BorrowBuddyRepository,
    targetUserId: String?,
    currentUser: UserSummary?,
    isOwnTab: Boolean,
    themePreference: ThemePreference,
    onThemeChange: (ThemePreference) -> Unit,
    onBack: (() -> Unit)? = null,
    onItemClick: (String) -> Unit,
    onDisputesClick: () -> Unit,
    onAdminClick: () -> Unit,
    onSignInClick: () -> Unit,
    onLogoutClick: () -> Unit,
) {
    val resolvedId = targetUserId ?: currentUser?.id

    if (resolvedId.isNullOrBlank()) {
        Scaffold(topBar = { TopAppBar(title = { Text("Profile", fontWeight = FontWeight.Bold) }) }) { pad ->
            Box(Modifier.fillMaxSize().padding(pad).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    title = "Sign In to View Profile",
                    subtitle = "Track your IIIT-NR campus rating, reliability score, listed items, and peer reviews.",
                    actionLabel = "Sign In",
                    onAction = onSignInClick,
                )
            }
        }
        return
    }

    val cached = remember(resolvedId) { repository.getCachedProfile(resolvedId) }
    var profile by remember { mutableStateOf<ProfileResponse?>(cached) }
    var isLoading by remember { mutableStateOf(cached == null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(resolvedId) {
        if (profile == null) isLoading = true
        error = null
        try {
            profile = repository.loadProfile(resolvedId)
        } catch (e: Exception) {
            if (profile == null) error = e.message
        } finally {
            isLoading = false
        }
    }

    val fallbackOwn = if (isOwnTab && profile?.user == null) currentUser else null

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isOwnTab) "My Profile" else profile?.user?.name ?: "Student Profile",
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            if (!error.isNullOrBlank()) {
                item { ErrorBanner(error!!) }
            }

            val loadedUser = profile?.user
            val headerName = loadedUser?.name ?: fallbackOwn?.name
            val headerStudentId = loadedUser?.studentId ?: fallbackOwn?.studentId.orEmpty()
            val headerBranch = loadedUser?.branch ?: fallbackOwn?.branch.orEmpty()
            val headerYear = loadedUser?.year ?: fallbackOwn?.year.orEmpty()
            val headerEmail = loadedUser?.email ?: fallbackOwn?.email.orEmpty()
            val headerAvatar = loadedUser?.avatarUrl ?: fallbackOwn?.avatarUrl
            val headerRole = loadedUser?.role ?: fallbackOwn?.role ?: "STUDENT"
            val headerRating = loadedUser?.rating ?: fallbackOwn?.rating ?: 5.0
            val headerReliability = loadedUser?.reliabilityScore ?: fallbackOwn?.reliabilityScore ?: 100.0
            val headerId = loadedUser?.id ?: fallbackOwn?.id

            if (headerName != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                UserAvatar(avatarUrl = headerAvatar, name = headerName, sizeDp = 64)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(headerName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                                    Text(
                                        text = "$headerStudentId • $headerBranch ($headerYear)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = headerEmail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (headerRole == "ADMIN") {
                                    StatusBadge("ADMIN")
                                }
                            }

                            // [PRESENTATION]: Side-by-side trust metrics with animated reliability progress bar
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Campus Rating", style = MaterialTheme.typography.labelSmall)
                                        Text("⭐ $headerRating / 5.0", fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Reliability", style = MaterialTheme.typography.labelSmall)
                                        Text("${headerReliability.toInt()}%", fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                                        LinearProgressIndicator(
                                            progress = { (headerReliability / 100.0).toFloat().coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(999.dp)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            profile?.stats?.let { stats ->
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniStat("Borrowed", stats.totalBorrowed, Modifier.weight(1f))
                        MiniStat("Returned", stats.successfullyReturned, Modifier.weight(1f))
                        MiniStat("Active", stats.currentlyBorrowed, Modifier.weight(1f))
                        MiniStat("Lent", stats.totalLent, Modifier.weight(1f))
                    }
                }
            }

            if (isOwnTab && currentUser != null && currentUser.id == headerId) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("App Settings & Tools", fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    ThemePreference.SYSTEM to "System",
                                    ThemePreference.LIGHT to "Light",
                                    ThemePreference.DARK to "Dark",
                                ).forEach { (pref, label) ->
                                    FilterChip(
                                        selected = themePreference == pref,
                                        onClick = { onThemeChange(pref) },
                                        label = { Text(label) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            ListItem(
                                headlineContent = { Text("Campus Dispute Center") },
                                leadingContent = { Icon(Icons.Rounded.GppMaybe, contentDescription = null) },
                                trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                                modifier = Modifier.clickable(onClick = onDisputesClick),
                            )

                            if (currentUser.role == "ADMIN") {
                                ListItem(
                                    headlineContent = { Text("Admin Control Panel") },
                                    supportingContent = { Text("Stats, Students, Catalog Audit, Rules & Time Sim") },
                                    leadingContent = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                    trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                                    modifier = Modifier.clickable(onClick = onAdminClick),
                                )
                            }

                            OutlinedButton(
                                onClick = onLogoutClick,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Sign Out", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (isLoading && loadedUser == null) {
                item {
                    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            if (loadedUser != null) {
                if (loadedUser.items.isNotEmpty()) {
                    item {
                        Text("Listed Items (${loadedUser.items.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(loadedUser.items, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().clickable { onItemClick(item.id) },
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AsyncImage(
                                    model = AppConfig.resolveImageUrl(item.imageUrl),
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(50.dp).clip(RoundedCornerShape(10.dp)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, fontWeight = FontWeight.Bold)
                                    Text(item.campusLocation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusBadge(item.availability)
                            }
                        }
                    }
                }

                if (loadedUser.ratingsReceived.isNotEmpty()) {
                    item {
                        Text("Peer Reviews (${loadedUser.ratingsReceived.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(loadedUser.ratingsReceived, key = { it.id }) { rating ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(rating.reviewer?.name ?: "Student", fontWeight = FontWeight.Bold)
                                    Text("⭐ ${rating.rating}", color = Color(0xFFD97706), fontWeight = FontWeight.Bold)
                                }
                                if (!rating.criteria.isNullOrBlank()) {
                                    Text(rating.criteria, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(rating.comment, style = MaterialTheme.typography.bodySmall)
                                Text(formatShortDate(rating.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: Int, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
