/**
 * ============================================================================
 * SHARED UI COMPONENTS & FORMATTERS (BorrowBuddyComponents.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Reusable Material 3 UI building blocks & formatting helpers used across screens:
 * 1. Indian Rupee (`formatINR`) and date/relative time formatters.
 * 2. `StatusBadge`: Color-coded pills (`AVAILABLE`, `ACTIVE`, `OVERDUE`, `DISPUTED`, etc.).
 * 3. `UserAvatar`, `ErrorBanner`, `EmptyStateCard`.
 * 4. `RatingDialog` (1-5 stars + tags -> `POST /api/ratings`) and
 *    `DisputeDialog` (escalation ticket -> `POST /api/transactions/[id]/dispute`).
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this file contains our reusable Jetpack Compose components and
 * formatting utilities—like ₹ currency formatting, transaction status badges,
 * the peer Rating dialog, and the Dispute filing dialog."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.iiitnr.borrowbuddy.AppConfig
import com.iiitnr.borrowbuddy.ui.theme.*
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val indiaLocale: Locale = Locale.forLanguageTag("en-IN")
private val inrFormat: NumberFormat = NumberFormat.getCurrencyInstance(indiaLocale).apply {
    maximumFractionDigits = 0
}
private val dateTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM yyyy, h:mm a", Locale.ENGLISH)
private val shortDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)

// [PRESENTATION]: Formats any numeric rupee value using Indian grouping (₹1,200)
fun formatINR(amount: Double): String = inrFormat.format(amount)

fun formatCustomDate(iso: String?): String {
    if (iso.isNullOrBlank()) return "—"
    return runCatching {
        Instant.parse(iso).atZone(ZoneId.systemDefault()).format(dateTimeFormatter)
    }.getOrDefault(iso.take(16))
}

fun formatShortDate(iso: String?): String {
    if (iso.isNullOrBlank()) return "—"
    return runCatching {
        Instant.parse(iso).atZone(ZoneId.systemDefault()).format(shortDateFormatter)
    }.getOrDefault(iso.take(10))
}

fun formatRelativeTime(iso: String?): String {
    if (iso.isNullOrBlank()) return ""
    return runCatching {
        val instant = Instant.parse(iso)
        val diff = Duration.between(instant, Instant.now())
        val mins = diff.toMinutes()
        when {
            mins < 1 -> "just now"
            mins < 60 -> "${mins}m ago"
            diff.toHours() < 24 -> "${diff.toHours()}h ago"
            diff.toDays() < 30 -> "${diff.toDays()}d ago"
            else -> formatShortDate(iso)
        }
    }.getOrDefault("")
}

// [PRESENTATION]: Color-coded pill badge with a live status dot for instant visual scanning
@Composable
fun StatusBadge(status: String, modifier: Modifier = Modifier) {
    val upper = status.uppercase()
    val (bg, fg) = when (upper) {
        "AVAILABLE" -> MintSurface to TealPrimaryDark
        "BORROWED", "ACTIVE" -> StatusSuccessBg to StatusSuccessFg
        "REQUESTED" -> StatusWarningBg to StatusWarningFg
        "RETURN_PENDING" -> StatusPurpleBg to StatusPurpleFg
        "RETURNED" -> Color(0xFFCCFBF1) to Color(0xFF115E59)
        "OVERDUE" -> StatusErrorBg to StatusErrorFg
        "DISPUTED", "OPEN" -> StatusOrangeBg to StatusOrangeFg
        else -> Color(0xFFF1F5F9) to Color(0xFF475569)
    }

    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(0.5.dp, fg.copy(alpha = 0.25f)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(fg),
            )
            Text(
                text = upper.replace("_", " "),
                color = fg,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun UserAvatar(
    avatarUrl: String?,
    name: String,
    sizeDp: Int = 36,
    modifier: Modifier = Modifier,
) {
    val resolved = AppConfig.resolveImageUrl(avatarUrl)
    if (resolved.isNotBlank()) {
        AsyncImage(
            model = resolved,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
    } else {
        val initial = name.trim().firstOrNull()?.uppercase() ?: "B"
        Box(
            modifier = modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                fontSize = (sizeDp * 0.42f).sp,
            )
        }
    }
}

@Composable
fun ErrorBanner(message: String, onDismiss: (() -> Unit)? = null) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            if (onDismiss != null) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

// [PRESENTATION]: Reusable empty-state card with an optional call-to-action button
@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(6.dp))
                Button(onClick = onAction, shape = RoundedCornerShape(14.dp)) {
                    Text(actionLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun RatingDialog(
    itemTitle: String,
    revieweeName: String,
    isSubmitting: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSubmit: (rating: Int, comment: String, criteria: String) -> Unit,
) {
    var selectedStars by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    var selectedCriteria by remember {
        mutableStateOf(setOf("Returned On-Time", "Clear Communication"))
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Column {
                Text("Rate Your Experience", fontWeight = FontWeight.Bold)
                Text(
                    "$itemTitle • Peer: $revieweeName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!error.isNullOrBlank()) {
                    ErrorBanner(error)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    (1..5).forEach { star ->
                        IconButton(onClick = { selectedStars = star }) {
                            Icon(
                                imageVector = if (star <= selectedStars) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "$star stars",
                                tint = if (star <= selectedStars) Color(0xFFF59E0B) else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }
                }

                Text(
                    text = when (selectedStars) {
                        5 -> "5.0 — Outstanding & Reliable!"
                        4 -> "4.0 — Very Good Experience"
                        3 -> "3.0 — Average"
                        else -> "$selectedStars.0 — Needs Improvement"
                    },
                    color = Color(0xFFD97706),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )

                Text("Feedback tags", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppConfig.CRITERIA_OPTIONS.forEach { tag ->
                        val active = tag in selectedCriteria
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedCriteria = if (active) selectedCriteria - tag else selectedCriteria + tag
                            },
                            label = { Text(tag, fontSize = 11.sp) },
                        )
                    }
                }

                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Public Comment (optional)") },
                    placeholder = { Text("Punctual handover near hostel...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedStars, comment.trim(), selectedCriteria.joinToString(", ")) },
                enabled = !isSubmitting,
            ) {
                Text(if (isSubmitting) "Submitting..." else "Submit Rating")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun DisputeDialog(
    itemTitle: String,
    isSubmitting: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSubmit: (reason: String) -> Unit,
) {
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Raise Campus Dispute", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = StatusErrorBg,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = "Opening a dispute freezes this transaction as DISPUTED. Campus faculty/admin will audit chat logs and timestamps to resolve it fairly.",
                        color = StatusErrorFg,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
                if (!error.isNullOrBlank()) {
                    ErrorBanner(error)
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Issue with $itemTitle") },
                    placeholder = { Text("Explain what happened (damaged, missing parts, unreturned)...") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(reason.trim()) },
                enabled = !isSubmitting && reason.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
            ) {
                Text(if (isSubmitting) "Filing..." else "File Dispute")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Cancel")
            }
        },
    )
}

