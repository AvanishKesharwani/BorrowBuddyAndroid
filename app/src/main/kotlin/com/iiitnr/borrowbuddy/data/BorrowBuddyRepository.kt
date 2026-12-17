/**
 * ============================================================================
 * REPOSITORY & STALE-WHILE-REVALIDATE CACHE (BorrowBuddyRepository.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Central data cache between `BorrowBuddyApi` (network) and the Compose UI:
 * 1. Exposes reactive `StateFlow` streams (`exploreItems`, `borrowedTransactions`,
 *    `lentTransactions`, `myListedItems`, `notifications`) so UI updates automatically.
 * 2. Implements Stale-While-Revalidate (15s freshness window) + disk cache warmup
 *    so tab switches and item detail opens render immediately without spinners.
 * 3. Runs parallel `async` fetches (`loadLent`, `prefetchDashboard`) to minimize
 *    waiting on serverless database roundtrips.
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this is the Repository layer in MVVM architecture. It caches API
 * data in memory and pre-fetches dashboard tabs in parallel so switching screens
 * feels instant while staying synced with PostgreSQL in the background."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy.data

import com.iiitnr.borrowbuddy.model.ItemDto
import com.iiitnr.borrowbuddy.model.ItemsResponse
import com.iiitnr.borrowbuddy.model.NotificationDto
import com.iiitnr.borrowbuddy.model.ProfileResponse
import com.iiitnr.borrowbuddy.model.TransactionDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory + disk Stale-While-Revalidate cache so tab switches, item previews,
 * profiles, and notifications render immediately while syncing in the background.
 */
class BorrowBuddyRepository(
    private val api: BorrowBuddyApi,
    private val sessionStore: SecureSessionStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _exploreItems = MutableStateFlow<List<ItemDto>>(loadDiskExploreCache())
    val exploreItems: StateFlow<List<ItemDto>> = _exploreItems.asStateFlow()

    private val _borrowedTransactions = MutableStateFlow<List<TransactionDto>>(emptyList())
    val borrowedTransactions: StateFlow<List<TransactionDto>> = _borrowedTransactions.asStateFlow()

    private val _lentTransactions = MutableStateFlow<List<TransactionDto>>(emptyList())
    val lentTransactions: StateFlow<List<TransactionDto>> = _lentTransactions.asStateFlow()

    private val _myListedItems = MutableStateFlow<List<ItemDto>>(emptyList())
    val myListedItems: StateFlow<List<ItemDto>> = _myListedItems.asStateFlow()

    private val _notifications = MutableStateFlow<List<NotificationDto>>(emptyList())
    val notifications: StateFlow<List<NotificationDto>> = _notifications.asStateFlow()

    private val itemsById = ConcurrentHashMap<String, ItemDto>()
    private val profilesById = ConcurrentHashMap<String, ProfileResponse>()

    @Volatile private var lastExploreFetchMs: Long = 0L
    @Volatile private var lastBorrowedFetchMs: Long = 0L
    @Volatile private var lastLentFetchMs: Long = 0L
    @Volatile private var lastNotifFetchMs: Long = 0L

    init {
        _exploreItems.value.forEach { itemsById[it.id] = it }
    }

    private fun loadDiskExploreCache(): List<ItemDto> {
        val raw = sessionStore.loadExploreCacheJson() ?: return emptyList()
        return runCatching { api.json.decodeFromString<ItemsResponse>(raw).items }.getOrDefault(emptyList())
    }

    fun getCachedItem(itemId: String): ItemDto? = itemsById[itemId]

    fun getCachedProfile(userId: String): ProfileResponse? = profilesById[userId]

    fun prefetchExploreIfNeeded() {
        val now = System.currentTimeMillis()
        if (_exploreItems.value.isNotEmpty() && now - lastExploreFetchMs < STALE_MS) return
        scope.launch {
            runCatching { loadExplore(force = true) }
        }
    }

    // [PRESENTATION]: Pre-fetches all 4 dashboard feeds concurrently using structured concurrency
    fun prefetchDashboard(userId: String) {
        scope.launch {
            coroutineScope {
                launch { runCatching { loadExplore(force = false) } }
                launch { runCatching { loadBorrowed(force = false) } }
                launch { runCatching { loadLent(userId, force = false) } }
                launch { runCatching { loadNotifications(force = false) } }
            }
        }
    }

    // [PRESENTATION]: Stale-While-Revalidate loader: returns cached data in 0ms if fresh (<15s), else syncs from API
    suspend fun loadExplore(
        query: String = "",
        category: String = "All",
        mode: String = "ALL",
        availability: String = "ALL",
        force: Boolean = false,
    ): List<ItemDto> {
        val isDefaultQuery = query.isBlank() && category == "All" && mode == "ALL" && availability == "ALL"
        val now = System.currentTimeMillis()
        if (isDefaultQuery && !force && _exploreItems.value.isNotEmpty() && now - lastExploreFetchMs < STALE_MS) {
            return _exploreItems.value
        }
        val items = api.getItems(query, category, mode, availability).items
        items.forEach { itemsById[it.id] = it }
        if (isDefaultQuery) {
            lastExploreFetchMs = System.currentTimeMillis()
            _exploreItems.value = items
            scope.launch {
                runCatching {
                    sessionStore.saveExploreCacheJson(api.json.encodeToString(ItemsResponse(items = items)))
                }
            }
        }
        return items
    }

    suspend fun loadItemDetail(itemId: String): ItemDto? {
        val loaded = api.getItem(itemId).item
        if (loaded != null) {
            itemsById[itemId] = loaded
        }
        return loaded
    }

    suspend fun loadBorrowed(force: Boolean = false): List<TransactionDto> {
        val now = System.currentTimeMillis()
        if (!force && _borrowedTransactions.value.isNotEmpty() && now - lastBorrowedFetchMs < STALE_MS) {
            return _borrowedTransactions.value
        }
        val list = api.getTransactions("borrowed").transactions
        lastBorrowedFetchMs = System.currentTimeMillis()
        _borrowedTransactions.value = list
        return list
    }

    suspend fun loadLent(userId: String, force: Boolean = false): Pair<List<TransactionDto>, List<ItemDto>> {
        val now = System.currentTimeMillis()
        if (!force && (_lentTransactions.value.isNotEmpty() || _myListedItems.value.isNotEmpty()) &&
            now - lastLentFetchMs < STALE_MS
        ) {
            return _lentTransactions.value to _myListedItems.value
        }
        return coroutineScope {
            val txDeferred = async { api.getTransactions("lent").transactions }
            val profDeferred = async { api.getProfile(userId) }
            val txs = txDeferred.await()
            val prof = profDeferred.await()
            val items = prof.user?.items ?: emptyList()

            profilesById[userId] = prof
            items.forEach { itemsById[it.id] = it }
            lastLentFetchMs = System.currentTimeMillis()
            _lentTransactions.value = txs
            _myListedItems.value = items
            txs to items
        }
    }

    suspend fun loadNotifications(force: Boolean = false): List<NotificationDto> {
        val now = System.currentTimeMillis()
        if (!force && _notifications.value.isNotEmpty() && now - lastNotifFetchMs < STALE_MS) {
            return _notifications.value
        }
        val list = api.getNotifications().notifications
        lastNotifFetchMs = System.currentTimeMillis()
        _notifications.value = list
        return list
    }

    suspend fun loadProfile(userId: String): ProfileResponse {
        val res = api.getProfile(userId)
        profilesById[userId] = res
        return res
    }

    fun invalidateTransactions() {
        lastBorrowedFetchMs = 0L
        lastLentFetchMs = 0L
        lastNotifFetchMs = 0L
    }

    fun invalidateExplore() {
        lastExploreFetchMs = 0L
    }

    fun clearUserCaches() {
        lastBorrowedFetchMs = 0L
        lastLentFetchMs = 0L
        lastNotifFetchMs = 0L
        _borrowedTransactions.value = emptyList()
        _lentTransactions.value = emptyList()
        _myListedItems.value = emptyList()
        _notifications.value = emptyList()
        profilesById.clear()
    }

    companion object {
        private const val STALE_MS = 15_000L
    }
}

