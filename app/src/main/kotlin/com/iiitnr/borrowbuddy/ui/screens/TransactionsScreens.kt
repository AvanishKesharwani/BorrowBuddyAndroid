/**
 * ============================================================================
 * TRANSACTIONS, CHAT & DISPUTES SCREENS (TransactionsScreens.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Implements the full peer-to-peer borrowing & lending lifecycle in native Compose:
 * 1. `BorrowingsScreen`: Tracks items the student requested/borrowed (`Active`,
 *    `Sent`, `History`), overdue penalty banners, `Mark Returned` (`/return`),
 *    Peer Rating (`/api/ratings`), and Dispute escalation (`/dispute`).
 * 2. `LentScreen`: Lender dashboard (`Requests`, `Loans`, `My Items`) with
 *    `Accept` (`/accept`), `Decline` (`/reject`), and `Confirm Return` (`/confirm-return`).
 * 3. `TransactionChatScreen`: Live 3.5s polling handover chat (`/messages`)
 *    with optimistic message append and keyboard-aware input (`imePadding()`).
 * 4. `DisputesScreen`: Student Campus Dispute Center showing open & resolved cases.
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this file powers our two-step physical handover and return workflow.
 * Borrowers mark items returned, owners inspect and confirm receipt, and both can
 * coordinate in transaction chat, submit 5-star reviews, or escalate disputes."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.iiitnr.borrowbuddy.AppConfig
import com.iiitnr.borrowbuddy.data.BorrowBuddyApi
import com.iiitnr.borrowbuddy.data.BorrowBuddyRepository
import com.iiitnr.borrowbuddy.model.MessageDto
import com.iiitnr.borrowbuddy.model.SubmitRatingRequest
import com.iiitnr.borrowbuddy.model.TransactionDto
import com.iiitnr.borrowbuddy.model.UserSummary
import com.iiitnr.borrowbuddy.ui.components.*
import com.iiitnr.borrowbuddy.ui.theme.StatusErrorBg
import com.iiitnr.borrowbuddy.ui.theme.StatusErrorFg
import com.iiitnr.borrowbuddy.ui.theme.StatusOrangeBg
import com.iiitnr.borrowbuddy.ui.theme.StatusOrangeFg
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BorrowingsScreen(
    api: BorrowBuddyApi,
    repository: BorrowBuddyRepository,
    currentUser: UserSummary?,
    onSignInClick: () -> Unit,
    onExploreClick: () -> Unit,
    onOpenChat: (txId: String, itemTitle: String, counterpartName: String) -> Unit,
    onItemClick: (String) -> Unit,
    onUserClick: (String) -> Unit,
) {
    if (currentUser == null) {
        Scaffold(topBar = { TopAppBar(title = { Text("My Borrowings", fontWeight = FontWeight.Bold) }) }) { pad ->
            Box(Modifier.fillMaxSize().padding(pad).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    title = "Sign In Required",
                    subtitle = "Sign in with your IIIT-NR account to track your active loans, return deadlines, and borrow requests.",
                    actionLabel = "Sign In",
                    onAction = onSignInClick,
                )
            }
        }
        return
    }

    val scope = rememberCoroutineScope()
    val transactions by repository.borrowedTransactions.collectAsState()
    var activeTab by remember { mutableIntStateOf(0) }
    var isFetching by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyTxId by remember { mutableStateOf<String?>(null) }

    var rateTx by remember { mutableStateOf<TransactionDto?>(null) }
    var disputeTx by remember { mutableStateOf<TransactionDto?>(null) }
    var dialogLoading by remember { mutableStateOf(false) }
    var dialogError by remember { mutableStateOf<String?>(null) }

    suspend fun loadBorrowings(force: Boolean = false, pullRefresh: Boolean = false) {
        if (pullRefresh) isRefreshing = true else isFetching = true
        try {
            repository.loadBorrowed(force = force || pullRefresh)
        } catch (e: Exception) {
            if (transactions.isEmpty()) error = e.message
        } finally {
            isFetching = false
            isRefreshing = false
        }
    }

    LaunchedEffect(currentUser.id) {
        loadBorrowings(force = false)
    }

    val activeList = transactions.filter { it.status in listOf("ACTIVE", "OVERDUE", "RETURN_PENDING", "DISPUTED") }
    val pendingList = transactions.filter { it.status in listOf("REQUESTED", "REJECTED", "CANCELLED") }
    val historyList = transactions.filter { it.status == "RETURNED" }
    val shown = when (activeTab) {
        0 -> activeList
        1 -> pendingList
        else -> historyList
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("My Borrowings", fontWeight = FontWeight.Bold) })
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Active (${activeList.size})", maxLines = 1) })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Sent (${pendingList.size})", maxLines = 1) })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("History (${historyList.size})", maxLines = 1) })
            }

            if (isFetching && transactions.isNotEmpty() && !isRefreshing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { scope.launch { loadBorrowings(force = true, pullRefresh = true) } },
                modifier = Modifier.fillMaxSize(),
            ) {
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

                    if (isFetching && transactions.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    } else if (shown.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Nothing here yet",
                                subtitle = "Explore campus items and submit a borrow request to get started.",
                                actionLabel = "Explore Campus Items",
                                onAction = onExploreClick,
                            )
                        }
                    } else {
                        items(shown, key = { it.id }, contentType = { "tx_card" }) { tx ->
                            val alreadyRated = tx.ratings.any { it.reviewerId == currentUser.id }
                            TransactionCard(
                                tx = tx,
                                isLenderView = false,
                                busy = busyTxId == tx.id,
                                alreadyRated = alreadyRated,
                                onItemClick = { tx.item?.id?.let(onItemClick) },
                                onPeerClick = { tx.owner?.id?.let(onUserClick) },
                                onChat = {
                                    onOpenChat(
                                        tx.id,
                                        tx.item?.name ?: "Item",
                                        tx.owner?.name ?: "Owner",
                                    )
                                },
                                onPrimaryAction = if (tx.status == "ACTIVE" || tx.status == "OVERDUE") {
                                    {
                                        scope.launch {
                                            busyTxId = tx.id
                                            try {
                                                val res = api.markReturned(tx.id)
                                                feedback = res.message ?: "Marked as returned! Owner notified to confirm."
                                                repository.invalidateTransactions()
                                                loadBorrowings(force = true)
                                            } catch (e: Exception) {
                                                error = e.message
                                            } finally {
                                                busyTxId = null
                                            }
                                        }
                                    }
                                } else {
                                    null
                                },
                                primaryActionLabel = "Mark Returned",
                                onRate = {
                                    dialogError = null
                                    rateTx = tx
                                },
                                onDispute = {
                                    dialogError = null
                                    disputeTx = tx
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    rateTx?.let { tx ->
        RatingDialog(
            itemTitle = tx.item?.name ?: "Item",
            revieweeName = tx.owner?.name ?: "Owner",
            isSubmitting = dialogLoading,
            error = dialogError,
            onDismiss = { rateTx = null },
            onSubmit = { stars, comment, criteria ->
                scope.launch {
                    dialogLoading = true
                    dialogError = null
                    try {
                        api.submitRating(
                            SubmitRatingRequest(
                                transactionId = tx.id,
                                rating = stars,
                                comment = comment,
                                criteria = criteria,
                            ),
                        )
                        rateTx = null
                        feedback = "Thanks! Your peer review has been recorded."
                        repository.invalidateTransactions()
                        loadBorrowings(force = true)
                    } catch (e: Exception) {
                        dialogError = e.message
                    } finally {
                        dialogLoading = false
                    }
                }
            },
        )
    }

    disputeTx?.let { tx ->
        DisputeDialog(
            itemTitle = tx.item?.name ?: "Item",
            isSubmitting = dialogLoading,
            error = dialogError,
            onDismiss = { disputeTx = null },
            onSubmit = { reason ->
                scope.launch {
                    dialogLoading = true
                    dialogError = null
                    try {
                        api.raiseDispute(tx.id, reason)
                        disputeTx = null
                        feedback = "Dispute filed. Campus admin has been notified."
                        repository.invalidateTransactions()
                        loadBorrowings(force = true)
                    } catch (e: Exception) {
                        dialogError = e.message
                    } finally {
                        dialogLoading = false
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LentScreen(
    api: BorrowBuddyApi,
    repository: BorrowBuddyRepository,
    currentUser: UserSummary?,
    onSignInClick: () -> Unit,
    onCreateItemClick: () -> Unit,
    onOpenChat: (txId: String, itemTitle: String, counterpartName: String) -> Unit,
    onItemClick: (String) -> Unit,
    onUserClick: (String) -> Unit,
) {
    if (currentUser == null) {
        Scaffold(topBar = { TopAppBar(title = { Text("Lent & Inventory", fontWeight = FontWeight.Bold) }) }) { pad ->
            Box(Modifier.fillMaxSize().padding(pad).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    title = "Sign In Required",
                    subtitle = "Sign in to review incoming borrow requests, confirm returns, and manage your listed items.",
                    actionLabel = "Sign In",
                    onAction = onSignInClick,
                )
            }
        }
        return
    }

    val scope = rememberCoroutineScope()
    val transactions by repository.lentTransactions.collectAsState()
    val myItems by repository.myListedItems.collectAsState()
    var activeTab by remember { mutableIntStateOf(0) }
    var isFetching by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyTxId by remember { mutableStateOf<String?>(null) }

    var rateTx by remember { mutableStateOf<TransactionDto?>(null) }
    var disputeTx by remember { mutableStateOf<TransactionDto?>(null) }
    var dialogLoading by remember { mutableStateOf(false) }
    var dialogError by remember { mutableStateOf<String?>(null) }

    suspend fun loadLent(force: Boolean = false, pullRefresh: Boolean = false) {
        if (pullRefresh) isRefreshing = true else isFetching = true
        try {
            repository.loadLent(currentUser.id, force = force || pullRefresh)
        } catch (e: Exception) {
            if (transactions.isEmpty() && myItems.isEmpty()) error = e.message
        } finally {
            isFetching = false
            isRefreshing = false
        }
    }

    LaunchedEffect(currentUser.id) {
        loadLent(force = false)
    }

    val requestsList = transactions.filter { it.status == "REQUESTED" }
    val activeList = transactions.filter { it.status in listOf("ACTIVE", "OVERDUE", "RETURN_PENDING", "DISPUTED", "RETURNED") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lent & Inventory", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onCreateItemClick) {
                        Icon(Icons.Rounded.AddCircleOutline, contentDescription = "List new item")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Requests (${requestsList.size})", maxLines = 1) })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Loans (${activeList.size})", maxLines = 1) })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("My Items (${myItems.size})", maxLines = 1) })
            }

            if (isFetching && (transactions.isNotEmpty() || myItems.isNotEmpty()) && !isRefreshing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { scope.launch { loadLent(force = true, pullRefresh = true) } },
                modifier = Modifier.fillMaxSize(),
            ) {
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

                    if (isFetching && transactions.isEmpty() && myItems.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    } else if (activeTab == 2) {
                        if (myItems.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "No Listed Items",
                                    subtitle = "List calculators, lab kits, books, or gadgets to help peers on campus.",
                                    actionLabel = "List an Item",
                                    onAction = onCreateItemClick,
                                )
                            }
                        } else {
                            items(myItems, key = { it.id }, contentType = { "my_item" }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth().clickable { onItemClick(item.id) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        AsyncImage(
                                            model = AppConfig.resolveImageUrl(item.imageUrl),
                                            contentDescription = item.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)),
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(item.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${item.category} • ${item.campusLocation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                            StatusBadge(item.availability)
                                        }
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                                    }
                                }
                            }
                        }
                    } else {
                        val list = if (activeTab == 0) requestsList else activeList
                        if (list.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = if (activeTab == 0) "No Pending Requests" else "No Active or Completed Loans",
                                    subtitle = if (activeTab == 0) "Incoming student requests for your items will appear here." else "Approved and completed lending transactions appear here.",
                                )
                            }
                        } else {
                            items(list, key = { it.id }, contentType = { "tx_card" }) { tx ->
                                val alreadyRated = tx.ratings.any { it.reviewerId == currentUser.id }
                                TransactionCard(
                                    tx = tx,
                                    isLenderView = true,
                                    busy = busyTxId == tx.id,
                                    alreadyRated = alreadyRated,
                                    onItemClick = { tx.item?.id?.let(onItemClick) },
                                    onPeerClick = { tx.borrower?.id?.let(onUserClick) },
                                    onChat = {
                                        onOpenChat(
                                            tx.id,
                                            tx.item?.name ?: "Item",
                                            tx.borrower?.name ?: "Borrower",
                                        )
                                    },
                                    onAccept = if (tx.status == "REQUESTED") {
                                        {
                                            scope.launch {
                                                busyTxId = tx.id
                                                try {
                                                    api.acceptTransaction(tx.id)
                                                    feedback = "Request accepted! Item is now ACTIVE."
                                                    repository.invalidateExplore()
                                                    repository.invalidateTransactions()
                                                    loadLent(force = true)
                                                } catch (e: Exception) {
                                                    error = e.message
                                                } finally {
                                                    busyTxId = null
                                                }
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    onReject = if (tx.status == "REQUESTED") {
                                        {
                                            scope.launch {
                                                busyTxId = tx.id
                                                try {
                                                    api.rejectTransaction(tx.id)
                                                    feedback = "Borrow request declined."
                                                    repository.invalidateTransactions()
                                                    loadLent(force = true)
                                                } catch (e: Exception) {
                                                    error = e.message
                                                } finally {
                                                    busyTxId = null
                                                }
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    onPrimaryAction = if (tx.status in listOf("RETURN_PENDING", "ACTIVE", "OVERDUE")) {
                                        {
                                            scope.launch {
                                                busyTxId = tx.id
                                                try {
                                                    api.confirmReturn(tx.id)
                                                    feedback = "Return confirmed! Item is AVAILABLE again."
                                                    repository.invalidateExplore()
                                                    repository.invalidateTransactions()
                                                    loadLent(force = true)
                                                } catch (e: Exception) {
                                                    error = e.message
                                                } finally {
                                                    busyTxId = null
                                                }
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    primaryActionLabel = "Confirm Return",
                                    onRate = {
                                        dialogError = null
                                        rateTx = tx
                                    },
                                    onDispute = {
                                        dialogError = null
                                        disputeTx = tx
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    rateTx?.let { tx ->
        RatingDialog(
            itemTitle = tx.item?.name ?: "Item",
            revieweeName = tx.borrower?.name ?: "Borrower",
            isSubmitting = dialogLoading,
            error = dialogError,
            onDismiss = { rateTx = null },
            onSubmit = { stars, comment, criteria ->
                scope.launch {
                    dialogLoading = true
                    dialogError = null
                    try {
                        api.submitRating(
                            SubmitRatingRequest(
                                transactionId = tx.id,
                                rating = stars,
                                comment = comment,
                                criteria = criteria,
                            ),
                        )
                        rateTx = null
                        feedback = "Review submitted!"
                        repository.invalidateTransactions()
                        loadLent(force = true)
                    } catch (e: Exception) {
                        dialogError = e.message
                    } finally {
                        dialogLoading = false
                    }
                }
            },
        )
    }

    disputeTx?.let { tx ->
        DisputeDialog(
            itemTitle = tx.item?.name ?: "Item",
            isSubmitting = dialogLoading,
            error = dialogError,
            onDismiss = { disputeTx = null },
            onSubmit = { reason ->
                scope.launch {
                    dialogLoading = true
                    dialogError = null
                    try {
                        api.raiseDispute(tx.id, reason)
                        disputeTx = null
                        feedback = "Dispute filed. Campus admin notified."
                        repository.invalidateTransactions()
                        loadLent(force = true)
                    } catch (e: Exception) {
                        dialogError = e.message
                    } finally {
                        dialogLoading = false
                    }
                }
            },
        )
    }
}

@Composable
private fun TransactionCard(
    tx: TransactionDto,
    isLenderView: Boolean,
    busy: Boolean,
    alreadyRated: Boolean,
    onItemClick: () -> Unit,
    onPeerClick: () -> Unit,
    onChat: () -> Unit,
    onAccept: (() -> Unit)? = null,
    onReject: (() -> Unit)? = null,
    onPrimaryAction: (() -> Unit)? = null,
    primaryActionLabel: String = "",
    onRate: () -> Unit,
    onDispute: () -> Unit,
) {
    val context = LocalContext.current
    val peer = if (isLenderView) tx.borrower else tx.owner
    val peerRole = if (isLenderView) "Borrower" else "Owner"
    val thumbReq = remember(tx.item?.imageUrl) {
        ImageRequest.Builder(context)
            .data(AppConfig.resolveImageUrl(tx.item?.imageUrl))
            .size(200, 200)
            .build()
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (tx.status == "OVERDUE") Color(0xFFFCA5A5) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.clickable(onClick = onItemClick),
            ) {
                AsyncImage(
                    model = thumbReq,
                    contentDescription = tx.item?.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusBadge(tx.status)
                        Text(
                            text = if (tx.mode == "RENT") "RENT" else "BORROW",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = tx.item?.name ?: "Campus Item",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Due: ${formatCustomDate(tx.deadline)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (tx.status == "OVERDUE" || tx.overdueDays > 0 || tx.penalty > 0) {
                Surface(color = StatusErrorBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Overdue by ${tx.overdueDays} day(s) • Penalty: ${formatINR(tx.penalty)}",
                        color = StatusErrorFg,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            if (tx.status == "DISPUTED" && tx.disputes.isNotEmpty()) {
                Surface(color = StatusOrangeBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Dispute Open: ${tx.disputes.last().reason}",
                        color = StatusOrangeFg,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            peer?.let { p ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onPeerClick)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    UserAvatar(avatarUrl = p.avatarUrl, name = p.name, sizeDp = 30)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$peerRole: ${p.name}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${p.studentId} • ⭐ ${p.rating} • ${p.reliabilityScore.toInt()}% reliable",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }

            if (!tx.borrowerNotes.isNullOrBlank()) {
                Text(
                    text = "Note: \"${tx.borrowerNotes}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onAccept != null && onReject != null) {
                    Button(
                        onClick = onAccept,
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Accept")
                    }
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Decline")
                    }
                }

                if (onPrimaryAction != null) {
                    Button(
                        onClick = onPrimaryAction,
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(if (busy) "Working..." else primaryActionLabel)
                    }
                }

                FilledTonalButton(onClick = onChat, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Chat")
                }

                if (tx.status == "RETURNED" && !alreadyRated) {
                    OutlinedButton(onClick = onRate, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.StarOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rate")
                    }
                }

                if (tx.status in listOf("ACTIVE", "OVERDUE", "RETURN_PENDING")) {
                    TextButton(onClick = onDispute) {
                        Text("Dispute", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionChatScreen(
    api: BorrowBuddyApi,
    transactionId: String,
    itemTitle: String,
    counterpartName: String,
    currentUser: UserSummary?,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var messages by remember { mutableStateOf<List<MessageDto>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun fetchMessages() {
        runCatching { api.getMessages(transactionId) }
            .onSuccess { res -> messages = res.messages }
            .onFailure { if (messages.isEmpty()) error = it.message }
    }

    LaunchedEffect(transactionId) {
        while (true) {
            fetchMessages()
            delay(3500)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(itemTitle, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Chat with $counterpartName",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth().imePadding().navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Meet near Hostel Raman at 5 PM...") },
                        maxLines = 3,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f),
                    )
                    FilledIconButton(
                        onClick = {
                            val text = draft.trim()
                            if (text.isEmpty() || isSending) return@FilledIconButton
                            scope.launch {
                                isSending = true
                                try {
                                    val res = api.sendMessage(transactionId, text)
                                    draft = ""
                                    res.message?.let { sent ->
                                        if (messages.none { it.id == sent.id }) {
                                            messages = messages + sent
                                        }
                                    }
                                    fetchMessages()
                                } catch (e: Exception) {
                                    error = e.message
                                } finally {
                                    isSending = false
                                }
                            }
                        },
                        enabled = draft.isNotBlank() && !isSending,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Coordinate safe campus handover & return times here.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            if (!error.isNullOrBlank()) {
                Box(Modifier.padding(12.dp)) { ErrorBanner(error!!) { error = null } }
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == currentUser?.id
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                    ) {
                        Text(
                            text = "${msg.sender?.name ?: "Student"} • ${formatRelativeTime(msg.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(3.dp))
                        Surface(
                            color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.widthIn(max = 290.dp),
                        ) {
                            Text(
                                text = msg.content,
                                color = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisputesScreen(
    api: BorrowBuddyApi,
    repository: BorrowBuddyRepository,
    onBack: () -> Unit,
    onOpenChat: (txId: String, itemTitle: String, counterpartName: String) -> Unit,
) {
    val cachedBorrowed by repository.borrowedTransactions.collectAsState()
    val cachedLent by repository.lentTransactions.collectAsState()
    val initialDisputes = remember(cachedBorrowed, cachedLent) {
        (cachedBorrowed + cachedLent)
            .distinctBy { it.id }
            .filter { it.status == "DISPUTED" || it.disputes.isNotEmpty() }
    }
    var disputedTxs by remember { mutableStateOf(initialDisputes) }
    var isLoading by remember { mutableStateOf(initialDisputes.isEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            val all = api.getTransactions("all").transactions
            disputedTxs = all.filter { it.status == "DISPUTED" || it.disputes.isNotEmpty() }
        } catch (e: Exception) {
            if (disputedTxs.isEmpty()) error = e.message
        } finally {
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Campus Dispute Center", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            if (!error.isNullOrBlank()) {
                item { ErrorBanner(error!!) }
            }
            if (isLoading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (disputedTxs.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No Active Disputes",
                        subtitle = "All your campus transactions are in good standing with zero open disputes.",
                    )
                }
            } else {
                items(disputedTxs, key = { it.id }) { tx ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, Color(0xFFFDBA74)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusBadge(if (tx.status == "DISPUTED") "UNDER INVESTIGATION" else "RESOLVED")
                                TextButton(onClick = { onOpenChat(tx.id, tx.item?.name ?: "Item", "Counterparty") }) {
                                    Text("View Chat")
                                }
                            }
                            Text(tx.item?.name ?: "Campus Item", fontWeight = FontWeight.Bold)
                            Text(
                                text = "Owner: ${tx.owner?.name ?: "—"} • Borrower: ${tx.borrower?.name ?: "—"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            tx.disputes.forEach { d ->
                                Surface(color = StatusOrangeBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("\"${d.reason}\"", color = StatusOrangeFg, style = MaterialTheme.typography.bodySmall)
                                        if (!d.resolutionNotes.isNullOrBlank()) {
                                            HorizontalDivider()
                                            Text(
                                                text = "Admin Resolution: ${d.resolutionNotes}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF065F46),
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
}
