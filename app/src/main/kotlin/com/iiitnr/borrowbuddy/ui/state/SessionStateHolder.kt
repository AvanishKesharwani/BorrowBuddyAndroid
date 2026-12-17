/**
 * ============================================================================
 * GLOBAL SESSION & THEME STATE HOLDER (SessionStateHolder.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Holds reactive app-wide state (`SessionUiState`) observed by `MainActivity`
 * and `BorrowBuddyNavigation`:
 * 1. Synchronous Startup Hydration: Reads encrypted cached user + cookie from
 *    `SecureSessionStore` immediately so the app opens with zero startup delay.
 * 2. Background Verification: Refreshes `/api/auth/me` silently and triggers
 *    `prefetchDashboard` when logged in.
 * 3. Unread Badge & Logout: Tracks unread notification count, theme mode
 *    (System / Light / Dark), and clears all user caches safely on sign-out.
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this class manages global authentication and theme state via Kotlin
 * StateFlow. It boots immediately from our encrypted local cache and refreshes
 * session validity in the background."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy.ui.state

import com.iiitnr.borrowbuddy.data.BorrowBuddyApi
import com.iiitnr.borrowbuddy.data.BorrowBuddyRepository
import com.iiitnr.borrowbuddy.data.SecureSessionStore
import com.iiitnr.borrowbuddy.model.UserSummary
import com.iiitnr.borrowbuddy.ui.theme.ThemePreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

data class SessionUiState(
    val user: UserSummary? = null,
    val simulatedNow: String? = null,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val guestBrowsing: Boolean = false,
)

class SessionStateHolder(
    private val api: BorrowBuddyApi,
    private val sessionStore: SecureSessionStore,
    private val repository: BorrowBuddyRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // [PRESENTATION]: Reactive StateFlow observed by MainActivity and Navigation for zero-lag UI updates
    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<SessionUiState> = _state.asStateFlow()

    init {
        repository.prefetchExploreIfNeeded()
        val cachedUser = _state.value.user
        if (cachedUser != null) {
            repository.prefetchDashboard(cachedUser.id)
        }
        if (sessionStore.hasActiveSession()) {
            refreshSession()
        }
    }

    private fun loadInitialState(): SessionUiState {
        val cachedUser = if (sessionStore.hasActiveSession()) {
            sessionStore.loadCachedUserJson()?.let { raw ->
                runCatching { api.json.decodeFromString<UserSummary>(raw) }.getOrNull()
            }
        } else {
            null
        }
        return SessionUiState(
            user = cachedUser,
            themePreference = sessionStore.getThemePreference(),
        )
    }

    fun refreshSession() {
        scope.launch {
            try {
                val res = api.me()
                val freshUser = res.user
                if (freshUser != null) {
                    persistUser(freshUser)
                    repository.prefetchDashboard(freshUser.id)
                } else if (!sessionStore.hasActiveSession()) {
                    repository.clearUserCaches()
                }
                _state.value = _state.value.copy(
                    user = freshUser,
                    simulatedNow = res.simulatedNow,
                )
            } catch (_: Exception) {
                // Keep cached user when temporarily offline
            }
        }
    }

    fun setAuthenticatedUser(user: UserSummary) {
        val previousUserId = _state.value.user?.id
        if (previousUserId != null && previousUserId != user.id) {
            repository.clearUserCaches()
        }
        persistUser(user)
        _state.value = _state.value.copy(
            user = user,
            guestBrowsing = false,
        )
        repository.prefetchDashboard(user.id)
        refreshSession()
    }

    fun updateUnreadCount(count: Int) {
        val current = _state.value.user ?: return
        if (current.unreadNotifications == count) return
        val updated = current.copy(unreadNotifications = count)
        persistUser(updated)
        _state.value = _state.value.copy(user = updated)
    }

    fun enterGuestBrowsing() {
        _state.value = _state.value.copy(guestBrowsing = true)
        repository.prefetchExploreIfNeeded()
    }

    fun requestSignIn() {
        _state.value = _state.value.copy(guestBrowsing = false)
    }

    fun setThemePreference(preference: ThemePreference) {
        sessionStore.setThemePreference(preference)
        _state.value = _state.value.copy(themePreference = preference)
    }

    fun logout(onComplete: (() -> Unit)? = null) {
        scope.launch {
            runCatching { api.logout() }
            sessionStore.clearSession()
            repository.clearUserCaches()
            _state.value = _state.value.copy(
                user = null,
                guestBrowsing = false,
            )
            onComplete?.invoke()
        }
    }

    private fun persistUser(user: UserSummary) {
        runCatching {
            sessionStore.saveCachedUserJson(api.json.encodeToString(user))
        }
    }
}
