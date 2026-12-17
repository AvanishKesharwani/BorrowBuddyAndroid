/**
 * ============================================================================
 * CAMPUS MARKETPLACE & EXPLORE FEED (ExploreScreen.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Main home catalog screen where students browse and filter campus items:
 * 1. Instant Client-Side Filtering + Live Sync: Filters cached items in 0ms
 *    when typing or tapping category/mode/availability chips, while syncing with
 *    `GET /api/items` in the background.
 * 2. Pull-to-Refresh (`PullToRefreshBox`) and `+ List Item` Floating Action Button.
 * 3. `CampusItemCard`: Renders downsized Coil images, pricing mode (`FREE BORROW`
 *    or `₹/day`), pickup location, and owner star rating/reliability score.
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this is the Explore catalog screen. It renders cached items
 * immediately from our repository, filters locally with zero lag, and fetches
 * updated listings from `GET /api/items` in the background."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.iiitnr.borrowbuddy.AppConfig
import com.iiitnr.borrowbuddy.R
import com.iiitnr.borrowbuddy.data.BorrowBuddyRepository
import com.iiitnr.borrowbuddy.model.ItemDto
import com.iiitnr.borrowbuddy.model.UserSummary
import com.iiitnr.borrowbuddy.ui.components.EmptyStateCard
import com.iiitnr.borrowbuddy.ui.components.ErrorBanner
import com.iiitnr.borrowbuddy.ui.components.StatusBadge
import com.iiitnr.borrowbuddy.ui.components.UserAvatar
import com.iiitnr.borrowbuddy.ui.components.formatINR
import com.iiitnr.borrowbuddy.ui.theme.TealLightAccent
import com.iiitnr.borrowbuddy.ui.theme.TealPrimary
import com.iiitnr.borrowbuddy.ui.theme.TealPrimaryDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    repository: BorrowBuddyRepository,
    currentUser: UserSummary?,
    onItemClick: (String) -> Unit,
    onCreateItemClick: () -> Unit,
    onSignInClick: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val cachedDefaultItems by repository.exploreItems.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedMode by remember { mutableStateOf("ALL") }
    var onlyAvailable by remember { mutableStateOf(false) }

    var remoteFilteredItems by remember { mutableStateOf<List<ItemDto>?>(null) }
    var isFetching by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val isDefaultQuery = searchQuery.isBlank() &&
        selectedCategory == "All" &&
        selectedMode == "ALL" &&
        !onlyAvailable

    // Instant client-side filtering over cached catalog while server refresh runs
    val localPreview = remember(cachedDefaultItems, searchQuery, selectedCategory, selectedMode, onlyAvailable) {
        val tokens = searchQuery.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        cachedDefaultItems.filter { item ->
            val matchesQuery = tokens.all { tok ->
                item.name.lowercase().contains(tok) ||
                    item.description.lowercase().contains(tok) ||
                    item.category.lowercase().contains(tok) ||
                    item.campusLocation.lowercase().contains(tok)
            }
            val matchesCategory = selectedCategory == "All" || item.category == selectedCategory
            val matchesMode = selectedMode == "ALL" || item.mode == selectedMode || item.mode == "BOTH"
            val matchesAvail = !onlyAvailable || item.availability == "AVAILABLE"
            matchesQuery && matchesCategory && matchesMode && matchesAvail
        }
    }

    val displayedItems = when {
        isDefaultQuery -> cachedDefaultItems
        remoteFilteredItems != null -> remoteFilteredItems!!
        else -> localPreview
    }

    suspend fun loadItems(force: Boolean = false, pullRefresh: Boolean = false) {
        if (pullRefresh) isRefreshing = true else isFetching = true
        error = null
        try {
            val loaded = repository.loadExplore(
                query = searchQuery,
                category = selectedCategory,
                mode = selectedMode,
                availability = if (onlyAvailable) "AVAILABLE" else "ALL",
                force = force || pullRefresh,
            )
            remoteFilteredItems = if (isDefaultQuery) null else loaded
        } catch (e: Exception) {
            if (displayedItems.isEmpty()) {
                error = e.message ?: "Failed to load campus catalog"
            }
        } finally {
            isFetching = false
            isRefreshing = false
        }
    }

    LaunchedEffect(searchQuery, selectedCategory, selectedMode, onlyAvailable) {
        remoteFilteredItems = null
        if (searchQuery.isNotBlank()) {
            delay(180)
        }
        loadItems(force = !isDefaultQuery)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.borrowbuddy_logo),
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                        )
                        Column {
                            Text(
                                text = "BorrowBuddy",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                text = "IIIT-NR Campus Marketplace",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    if (currentUser == null) {
                        FilledTonalButton(
                            onClick = onSignInClick,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.padding(end = 12.dp),
                        ) {
                            Text("Sign In", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (currentUser != null) onCreateItemClick() else onSignInClick()
                },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("List Item", fontWeight = FontWeight.Bold) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (isFetching && displayedItems.isNotEmpty() && !isRefreshing) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                )
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { scope.launch { loadItems(force = true, pullRefresh = true) } },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    // [PRESENTATION]: Modern gradient Hero Banner showing personalized greeting & live campus stats
                    item(contentType = "hero") {
                        val availableCount = remember(cachedDefaultItems) {
                            cachedDefaultItems.count { it.availability == "AVAILABLE" }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(TealPrimaryDark, TealPrimary, TealLightAccent),
                                    ),
                                )
                                .padding(18.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Surface(
                                        color = Color.White.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(999.dp),
                                    ) {
                                        Text(
                                            text = "IIIT-NR VERIFIED CAMPUS",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = if (currentUser != null) {
                                            "Hey ${currentUser.name.substringBefore(" ")} 👋"
                                        } else {
                                            "Share & Borrow on Campus"
                                        },
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = "$availableCount items ready to borrow or rent nearby",
                                        color = Color.White.copy(alpha = 0.88f),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Surface(
                                    color = Color.White.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(18.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Handshake,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier
                                            .padding(12.dp)
                                            .size(28.dp),
                                    )
                                }
                            }
                        }
                    }

                    // [PRESENTATION]: Search bar with instant local token matching
                    item(contentType = "search") {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search calculators, Arduino, cycles, books...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // [PRESENTATION]: Horizontal category filter chips with distinct Material icons
                    item(contentType = "categories") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AppConfig.CATEGORIES) { cat ->
                                val icon: ImageVector = when (cat) {
                                    "All" -> Icons.Rounded.GridView
                                    "Textbooks & Academics" -> Icons.Rounded.MenuBook
                                    "Electronics & Tech" -> Icons.Rounded.Devices
                                    "Outdoor & Sports" -> Icons.Rounded.SportsBasketball
                                    "Project & Lab Equipment" -> Icons.Rounded.Science
                                    "Daily-use Items" -> Icons.Rounded.Backpack
                                    else -> Icons.Rounded.Category
                                }
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    label = { Text(cat, fontSize = 12.sp) },
                                )
                            }
                        }
                    }

                    item(contentType = "modes") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val modeOptions = listOf(
                                "ALL" to "All Modes",
                                "BORROW" to "Free Borrow",
                                "RENT" to "Daily Rent",
                            )
                            items(modeOptions) { (key, label) ->
                                FilterChip(
                                    selected = selectedMode == key,
                                    onClick = { selectedMode = key },
                                    label = { Text(label, fontSize = 12.sp) },
                                )
                            }
                            item {
                                FilterChip(
                                    selected = onlyAvailable,
                                    onClick = { onlyAvailable = !onlyAvailable },
                                    label = { Text("Available Only", fontSize = 12.sp) },
                                    leadingIcon = if (onlyAvailable) {
                                        {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                    }

                    if (!error.isNullOrBlank()) {
                        item(contentType = "error") { ErrorBanner(error!!) { error = null } }
                    }

                    if (isFetching && displayedItems.isEmpty()) {
                        item(contentType = "loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    } else if (displayedItems.isEmpty()) {
                        item(contentType = "empty") {
                            EmptyStateCard(
                                title = "No matching campus items",
                                subtitle = "Try clearing your search keywords or switching category filters.",
                                actionLabel = "Reset Filters",
                                onAction = {
                                    searchQuery = ""
                                    selectedCategory = "All"
                                    selectedMode = "ALL"
                                    onlyAvailable = false
                                },
                            )
                        }
                    } else {
                        items(
                            items = displayedItems,
                            key = { it.id },
                            contentType = { "item_card" },
                        ) { item ->
                            CampusItemCard(item = item, onClick = { onItemClick(item.id) })
                        }
                    }
                }
            }
        }
    }
}

// [PRESENTATION]: Card component rendering downsized Coil image, gradient scrim, pricing pill, & owner trust score
@Composable
fun CampusItemCard(item: ItemDto, onClick: () -> Unit) {
    val context = LocalContext.current
    val imageUrl = remember(item.imageUrl) { AppConfig.resolveImageUrl(item.imageUrl) }
    val imageRequest = remember(imageUrl) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .size(800, 480)
            .allowHardware(true)
            .build()
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(184.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // [PRESENTATION]: Smooth vertical gradient scrim ensures badges remain legible over bright photos
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.28f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.45f),
                                ),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusBadge(item.availability)
                    Surface(
                        color = Color(0xCC0F172A),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = item.condition,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }

                Surface(
                    color = if (item.mode == "RENT") Color(0xFF0F172A) else MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp),
                ) {
                    val priceText = when {
                        item.mode == "RENT" && item.rentalPrice != null -> "${formatINR(item.rentalPrice)}/day"
                        item.mode == "BOTH" && item.rentalPrice != null -> "Free / ${formatINR(item.rentalPrice)}/d"
                        else -> "FREE BORROW"
                    }
                    Text(
                        text = priceText,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = item.category.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = item.campusLocation,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "Max ${item.maxDuration}d",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                item.owner?.let { owner ->
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            UserAvatar(avatarUrl = owner.avatarUrl, name = owner.name, sizeDp = 28)
                            Column {
                                Text(
                                    text = owner.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${owner.branch} • ${owner.year}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "${owner.rating}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "• ${owner.reliabilityScore.toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}
