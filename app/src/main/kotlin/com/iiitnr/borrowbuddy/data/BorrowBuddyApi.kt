/**
 * ============================================================================
 * BACKEND REST API CLIENT (BorrowBuddyApi.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * The network bridge between the Android frontend and the Next.js backend at
 * `https://borrowbuddy-iiitnr.vercel.app/api/...`:
 * 1. Configures `OkHttpClient` with `SecureSessionStore` cookie handling,
 *    connection pooling, 12 MB HTTP cache, and `maxRequestsPerHost = 12`.
 * 2. Executes all GET / POST / PATCH / DELETE requests on `Dispatchers.IO`.
 * 3. Parses JSON responses with `kotlinx.serialization` and automatically clears
 *    stale sessions if the backend returns HTTP 401.
 *
 * BACKEND ENDPOINTS COVERED:
 * - Auth: `/api/auth/me`, `/api/auth/login`, `/api/auth/register`, `/api/auth/switch`, `/api/auth/logout`
 * - Items: `/api/items`, `/api/items/{id}`
 * - Transactions & Chat: `/api/requests`, `/api/transactions`, `accept`, `reject`, `return`, `confirm-return`, `dispute`, `messages`
 * - Trust & Alerts: `/api/ratings`, `/api/notifications`, `/api/profile/{id}`
 * - Admin & Time Simulator: `/api/admin/...`, `/api/simulation/time`
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this is our API client layer. Every action in the Android app
 * calls the exact same REST API endpoints as our Next.js website over HTTPS,
 * keeping both platforms synced in real time."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy.data

import com.iiitnr.borrowbuddy.AppConfig
import com.iiitnr.borrowbuddy.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(message: String, val code: Int = 0) : IOException(message)

class BorrowBuddyApi(
    val sessionStore: SecureSessionStore,
    cacheDir: File? = null,
) {

    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        encodeDefaults = true
    }

    private val okDispatcher = Dispatcher().apply {
        maxRequests = 32
        maxRequestsPerHost = 12
    }

    // [PRESENTATION]: Configured OkHttp client with connection pooling, 12 MB disk cache, and encrypted CookieJar
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(sessionStore)
        .dispatcher(okDispatcher)
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .apply {
            if (cacheDir != null) {
                cache(Cache(File(cacheDir, "okhttp_cache"), 12L * 1024 * 1024))
            }
        }
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    // [PRESENTATION]: Generic coroutine GET helper running on Dispatchers.IO so UI stays at 60/120fps
    private suspend inline fun <reified T> get(
        path: String,
        queryParams: Map<String, String> = emptyMap(),
    ): T = withContext(Dispatchers.IO) {
        val urlBuilder = "${AppConfig.BASE_URL}$path".toHttpUrl().newBuilder()
        queryParams.forEach { (k, v) ->
            if (v.isNotBlank()) urlBuilder.addQueryParameter(k, v)
        }
        val request = Request.Builder()
            .url(urlBuilder.build())
            .get()
            .header("Accept", "application/json")
            .build()
        execute(request)
    }

    private suspend inline fun <reified Req, reified Res> postJson(
        path: String,
        body: Req,
    ): Res = withContext(Dispatchers.IO) {
        val payload = json.encodeToString(body).toRequestBody(jsonMediaType)
        val request = Request.Builder()
            .url("${AppConfig.BASE_URL}$path")
            .post(payload)
            .header("Accept", "application/json")
            .build()
        execute(request)
    }

    private suspend inline fun <reified Res> postEmpty(path: String): Res = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${AppConfig.BASE_URL}$path")
            .post("{}".toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .build()
        execute(request)
    }

    private suspend inline fun <reified Req, reified Res> patchJson(
        path: String,
        body: Req,
    ): Res = withContext(Dispatchers.IO) {
        val payload = json.encodeToString(body).toRequestBody(jsonMediaType)
        val request = Request.Builder()
            .url("${AppConfig.BASE_URL}$path")
            .patch(payload)
            .header("Accept", "application/json")
            .build()
        execute(request)
    }

    private suspend inline fun <reified Req, reified Res> deleteJson(
        path: String,
        body: Req,
    ): Res = withContext(Dispatchers.IO) {
        val payload = json.encodeToString(body).toRequestBody(jsonMediaType)
        val request = Request.Builder()
            .url("${AppConfig.BASE_URL}$path")
            .delete(payload)
            .header("Accept", "application/json")
            .build()
        execute(request)
    }

    private suspend inline fun <reified Res> deleteEmpty(path: String): Res = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${AppConfig.BASE_URL}$path")
            .delete()
            .header("Accept", "application/json")
            .build()
        execute(request)
    }

    private inline fun <reified T> execute(request: Request): T {
        val response = try {
            httpClient.newCall(request).execute()
        } catch (e: IOException) {
            throw ApiException("Network error: check your internet connection (${e.message ?: "offline"})")
        }

        val rawBody = response.use { res ->
            val bodyString = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val parsedErr = runCatching { json.decodeFromString<ApiErrorResponse>(bodyString) }.getOrNull()
                val msg = parsedErr?.error?.takeIf { it.isNotBlank() }
                    ?: parsedErr?.message?.takeIf { it.isNotBlank() }
                    ?: "Request failed (HTTP ${res.code})"
                if (res.code == 401) {
                    sessionStore.clearSession()
                }
                throw ApiException(msg, res.code)
            }
            bodyString
        }

        return try {
            json.decodeFromString<T>(rawBody)
        } catch (e: Exception) {
            throw ApiException("Unexpected response from server: ${e.message}")
        }
    }

    // Auth endpoints
    suspend fun me(): MeResponse = get("/api/auth/me")
    suspend fun login(identifier: String, password: String): AuthResponse =
        postJson("/api/auth/login", LoginRequest(identifier.trim(), password))

    suspend fun register(request: RegisterRequest): AuthResponse =
        postJson("/api/auth/register", request)

    suspend fun switchDemoUser(studentIdOrEmail: String): AuthResponse =
        postJson("/api/auth/switch", SwitchUserRequest(studentIdOrEmail))

    suspend fun logout(): ActionResponse {
        val res: ActionResponse = postEmpty("/api/auth/logout")
        sessionStore.clearSession()
        return res
    }

    // Marketplace Items
    suspend fun getItems(
        query: String = "",
        category: String = "All",
        mode: String = "ALL",
        availability: String = "ALL",
        minRating: Double = 0.0,
    ): ItemsResponse {
        val params = buildMap {
            if (query.isNotBlank()) put("q", query.trim())
            if (category.isNotBlank() && category != "All") put("category", category)
            if (mode.isNotBlank() && mode != "ALL") put("mode", mode)
            if (availability.isNotBlank() && availability != "ALL") put("availability", availability)
            if (minRating > 0.0) put("minRating", minRating.toString())
        }
        return get("/api/items", params)
    }

    suspend fun getItem(id: String): SingleItemResponse = get("/api/items/$id")
    suspend fun createItem(request: CreateItemRequest): SingleItemResponse = postJson("/api/items", request)
    suspend fun deleteItem(id: String): ActionResponse = deleteEmpty("/api/items/$id")

    // Borrow Requests & Transactions
    suspend fun createRequest(request: CreateBorrowRequest): ActionResponse = postJson("/api/requests", request)
    suspend fun getTransactions(type: String = "all"): TransactionsResponse =
        get("/api/transactions", mapOf("type" to type))

    suspend fun acceptTransaction(txId: String): ActionResponse = postEmpty("/api/transactions/$txId/accept")
    suspend fun rejectTransaction(txId: String): ActionResponse = postEmpty("/api/transactions/$txId/reject")
    suspend fun markReturned(txId: String): ActionResponse = postEmpty("/api/transactions/$txId/return")
    suspend fun confirmReturn(txId: String): ActionResponse = postEmpty("/api/transactions/$txId/confirm-return")
    suspend fun raiseDispute(txId: String, reason: String): ActionResponse =
        postJson("/api/transactions/$txId/dispute", RaiseDisputeRequest(reason.trim()))

    // Transaction Chat
    suspend fun getMessages(txId: String): MessagesResponse = get("/api/transactions/$txId/messages")
    suspend fun sendMessage(txId: String, content: String): SendMessageResponse =
        postJson("/api/transactions/$txId/messages", SendMessageRequest(content.trim()))

    // Ratings
    suspend fun submitRating(request: SubmitRatingRequest): ActionResponse = postJson("/api/ratings", request)

    // Notifications
    suspend fun getNotifications(): NotificationsResponse = get("/api/notifications")
    suspend fun markNotificationRead(id: String): ActionResponse =
        patchJson("/api/notifications", MarkNotificationRequest(id = id))

    suspend fun markAllNotificationsRead(): ActionResponse =
        patchJson("/api/notifications", MarkNotificationRequest(markAll = true))

    // Profiles
    suspend fun getProfile(userId: String): ProfileResponse = get("/api/profile/$userId")

    // Simulation & Admin
    suspend fun getSimulationTime(): SimulationTimeResponse = get("/api/simulation/time")
    suspend fun simulateTime(action: String, hours: Int = 24): SimulationTimeResponse =
        postJson("/api/simulation/time", SimulateTimeRequest(action, hours))

    suspend fun getAdminStats(): AdminStatsResponse = get("/api/admin/stats")
    suspend fun getAdminUsers(): AdminUsersResponse = get("/api/admin/users")
    suspend fun toggleSuspendUser(userId: String, isSuspended: Boolean): ActionResponse =
        patchJson("/api/admin/users", AdminToggleSuspendRequest(userId, isSuspended))

    suspend fun deleteAdminUser(userId: String): ActionResponse =
        deleteJson("/api/admin/users", AdminDeleteUserRequest(userId))

    suspend fun getAdminItems(): AdminItemsResponse = get("/api/admin/items")
    suspend fun deleteAdminItem(itemId: String): ActionResponse =
        deleteJson("/api/admin/items", AdminDeleteItemRequest(itemId))

    suspend fun getAdminConfig(): AdminConfigResponse = get("/api/admin/config")
    suspend fun updateAdminConfig(penaltyRateDaily: Double, penaltyMaxPercent: Double): AdminConfigResponse =
        patchJson("/api/admin/config", AdminUpdateConfigRequest(penaltyRateDaily, penaltyMaxPercent))
}
