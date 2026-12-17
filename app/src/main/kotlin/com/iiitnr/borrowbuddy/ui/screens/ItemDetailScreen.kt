/**
 * ============================================================================
 * ITEM DETAIL & BORROW REQUEST SCREEN (ItemDetailScreen.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Displays complete specifications for a selected item and submits borrow requests:
 * 1. Instant Preview: Pre-populates from `BorrowBuddyRepository` cache while
 *    fetching full owner stats and active transactions from `GET /api/items/{id}`.
 * 2. Native Return Date & Time Picker: Material 3 `DatePickerDialog` constrained
 *    to `[today .. today + maxDuration]` + time slot selector.
 * 3. Borrow Request Submission: Sends `POST /api/requests` with deadline and notes.
 * 4. Owner Controls: Allows the item owner or an Admin to delete via `DELETE /api/items/{id}`.
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, when a student taps any item card, this screen shows photos,
 * declared value, pickup spot, and owner reputation. They pick a return date
 * bounded by the owner's `maxDuration` and submit a request to `/api/requests`."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import com.iiitnr.borrowbuddy.data.BorrowBuddyApi
import com.iiitnr.borrowbuddy.data.BorrowBuddyRepository
import com.iiitnr.borrowbuddy.model.CreateBorrowRequest
import com.iiitnr.borrowbuddy.model.UserSummary
import com.iiitnr.borrowbuddy.ui.components.ErrorBanner
import com.iiitnr.borrowbuddy.ui.components.StatusBadge
import com.iiitnr.borrowbuddy.ui.components.UserAvatar
import com.iiitnr.borrowbuddy.ui.components.formatINR
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemDetailScreen(
    api: BorrowBuddyApi,
    repository: BorrowBuddyRepository,
    itemId: String,
    currentUser: UserSummary?,
    onBack: () -> Unit,
    onOwnerClick: (String) -> Unit,
    onRequestSuccess: () -> Unit,
    onItemDeleted: () -> Unit,
    onSignInClick: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val cached = remember(itemId) { repository.getCachedItem(itemId) }
    var item by remember { mutableStateOf(cached) }
    var isLoading by remember { mutableStateOf(cached == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }

    var selectedMode by remember {
        mutableStateOf(if (cached?.mode == "RENT") "RENT" else "BORROW")
    }
    var borrowerNotes by remember { mutableStateOf("") }
    var selectedDate by remember {
        mutableStateOf(
            LocalDate.now().plusDays(
                minOf(2L, (cached?.maxDuration ?: 2).toLong().coerceAtLeast(1L)),
            ),
        )
    }
    var selectedTime by remember { mutableStateOf(LocalTime.of(18, 0)) }
    var showDatePicker by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(itemId) {
        if (item == null) isLoading = true
        error = null
        try {
            val loaded = repository.loadItemDetail(itemId)
            if (loaded != null) {
                item = loaded
                selectedMode = if (loaded.mode == "RENT") "RENT" else "BORROW"
                selectedDate = LocalDate.now().plusDays(minOf(2L, loaded.maxDuration.toLong().coerceAtLeast(1L)))
            }
        } catch (e: Exception) {
            if (item == null) {
                error = e.message ?: "Failed to load item"
            }
        } finally {
            isLoading = false
        }
    }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd MMM yyyy") }
    val timeSlots = remember {
        listOf(
            LocalTime.of(10, 0) to "10:00 AM",
            LocalTime.of(14, 0) to "2:00 PM",
            LocalTime.of(18, 0) to "6:00 PM",
            LocalTime.of(21, 0) to "9:00 PM",
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(item?.name ?: "Item Details", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val loaded = item
                    if (loaded != null && currentUser != null &&
                        (currentUser.id == loaded.ownerId || currentUser.role == "ADMIN")
                    ) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete listing",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                error != null || item == null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(error ?: "Item not found", color = MaterialTheme.colorScheme.error)
                        Button(onClick = onBack) { Text("Go Back") }
                    }
                }
                else -> {
                    val loaded = item!!
                    val isOwner = currentUser?.id == loaded.ownerId

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(230.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            AsyncImage(
                                model = AppConfig.resolveImageUrl(loaded.imageUrl),
                                contentDescription = loaded.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusBadge(loaded.availability)
                                Surface(color = Color(0xCC0F172A), shape = RoundedCornerShape(999.dp)) {
                                    Text(
                                        text = loaded.condition,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = loaded.category.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = loaded.name,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                text = loaded.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SpecPill(
                                label = "Pricing",
                                value = if (loaded.mode == "RENT" && loaded.rentalPrice != null) {
                                    "${formatINR(loaded.rentalPrice)}/day"
                                } else if (loaded.mode == "BOTH" && loaded.rentalPrice != null) {
                                    "Free / ${formatINR(loaded.rentalPrice)}/d"
                                } else {
                                    "Free Borrow"
                                },
                                modifier = Modifier.weight(1f),
                            )
                            SpecPill(
                                label = "Declared Value",
                                value = formatINR(loaded.declaredValue),
                                modifier = Modifier.weight(1f),
                            )
                            SpecPill(
                                label = "Max Duration",
                                value = "${loaded.maxDuration} days",
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text("Campus Pickup Spot", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(loaded.campusLocation, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        loaded.owner?.let { owner ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOwnerClick(owner.id) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    UserAvatar(avatarUrl = owner.avatarUrl, name = owner.name, sizeDp = 46)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(owner.name, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${owner.studentId} • ${owner.branch} (${owner.year})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "⭐ ${owner.rating} • ${owner.reliabilityScore.toInt()}% Reliable • ${owner._count?.lentTransactions ?: 0} lends",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "View profile")
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "Request This Item",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )

                                if (!actionError.isNullOrBlank()) {
                                    ErrorBanner(actionError!!) { actionError = null }
                                }

                                when {
                                    currentUser == null -> {
                                        Text(
                                            text = "Sign in with your IIIT-NR account to send a borrow request and chat with the owner.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Button(
                                            onClick = onSignInClick,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text("Sign In to Borrow")
                                        }
                                    }
                                    isOwner -> {
                                        Text(
                                            text = "You own this listing. Incoming borrow requests appear under the Lent tab.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    loaded.availability != "AVAILABLE" -> {
                                        Text(
                                            text = "This item is currently ${loaded.availability.lowercase()} and cannot be requested right now.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                    else -> {
                                        if (loaded.mode == "BOTH") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                FilterChip(
                                                    selected = selectedMode == "BORROW",
                                                    onClick = { selectedMode = "BORROW" },
                                                    label = { Text("Free Borrow") },
                                                )
                                                FilterChip(
                                                    selected = selectedMode == "RENT",
                                                    onClick = { selectedMode = "RENT" },
                                                    label = { Text("Rent (${formatINR(loaded.rentalPrice ?: 0.0)}/day)") },
                                                )
                                            }
                                        }

                                        OutlinedButton(
                                            onClick = { showDatePicker = true },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Return Date: ${selectedDate.format(dateFormatter)}")
                                        }

                                        Text("Return Time", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            timeSlots.forEach { (time, label) ->
                                                FilterChip(
                                                    selected = selectedTime == time,
                                                    onClick = { selectedTime = time },
                                                    label = { Text(label) },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }

                                        OutlinedTextField(
                                            value = borrowerNotes,
                                            onValueChange = { borrowerNotes = it },
                                            label = { Text("Note to Owner (optional)") },
                                            placeholder = { Text("Can pick up near Hostel Raman after 5 PM...") },
                                            minLines = 2,
                                            maxLines = 4,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )

                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    isSubmitting = true
                                                    actionError = null
                                                    try {
                                                        val deadlineInstant = selectedDate
                                                            .atTime(selectedTime)
                                                            .atZone(ZoneId.systemDefault())
                                                            .toInstant()
                                                        if (!deadlineInstant.isAfter(Instant.now())) {
                                                            actionError = "Return deadline must be in the future"
                                                            isSubmitting = false
                                                            return@launch
                                                        }
                                                        val res = api.createRequest(
                                                            CreateBorrowRequest(
                                                                itemId = loaded.id,
                                                                deadline = deadlineInstant.toString(),
                                                                mode = selectedMode,
                                                                borrowerNotes = borrowerNotes.trim(),
                                                            ),
                                                        )
                                                        if (res.success) {
                                                            repository.invalidateTransactions()
                                                            onRequestSuccess()
                                                        } else {
                                                            actionError = res.error ?: "Failed to submit request"
                                                        }
                                                    } catch (e: Exception) {
                                                        actionError = e.message ?: "Failed to submit request"
                                                    } finally {
                                                        isSubmitting = false
                                                    }
                                                }
                                            },
                                            enabled = !isSubmitting,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp),
                                        ) {
                                            Text(
                                                text = if (isSubmitting) "Sending Request..." else "Confirm Borrow Request",
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (showDatePicker) {
                        val todayUtc = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                        val maxUtc = LocalDate.now().plusDays(loaded.maxDuration.toLong().coerceAtLeast(1L))
                            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                        val initialUtc = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                        val pickerState = rememberDatePickerState(
                            initialSelectedDateMillis = initialUtc,
                            selectableDates = object : SelectableDates {
                                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                                    return utcTimeMillis in todayUtc..maxUtc
                                }
                            },
                        )

                        DatePickerDialog(
                            onDismissRequest = { showDatePicker = false },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        pickerState.selectedDateMillis?.let { millis ->
                                            selectedDate = Instant.ofEpochMilli(millis)
                                                .atZone(ZoneOffset.UTC)
                                                .toLocalDate()
                                        }
                                        showDatePicker = false
                                    },
                                ) { Text("Select") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
                            },
                        ) {
                            DatePicker(state = pickerState)
                        }
                    }

                    if (showDeleteConfirm) {
                        AlertDialog(
                            onDismissRequest = { showDeleteConfirm = false },
                            title = { Text("Delete Listing?") },
                            text = { Text("Are you sure you want to remove \"${loaded.name}\" from BorrowBuddy?") },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            showDeleteConfirm = false
                                            runCatching { api.deleteItem(loaded.id) }
                                                .onSuccess {
                                                    repository.invalidateExplore()
                                                    repository.invalidateTransactions()
                                                    onItemDeleted()
                                                }
                                                .onFailure { actionError = it.message }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                ) { Text("Delete") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
