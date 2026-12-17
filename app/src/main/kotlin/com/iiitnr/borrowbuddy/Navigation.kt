/**
 * ============================================================================
 * APP NAVIGATION GRAPH & BOTTOM BAR SHELL (Navigation.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Connects all frontend screens and manages Android's native Back-button stack:
 * 1. Instant Start Route: Opens directly on `HomeRoute` if an encrypted session
 *    exists (zero startup spinner), or `LoginRoute` if signed out.
 * 2. 5-Tab Bottom Navigation: Explore, Borrowed, Lent, Alerts (with unread badge),
 *    and Profile — preserving scroll positions via `rememberSaveableStateHolder`.
 * 3. Native Android Back Handling: Detail screens pop cleanly off `NavDisplay`;
 *    from non-Explore root tabs, pressing Back returns to Explore first.
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this file handles all navigation in the native app. Each bottom tab
 * preserves its scroll state, and Android's hardware back button or swipe-back
 * gesture walks backward through our NavDisplay stack naturally."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.iiitnr.borrowbuddy.data.BorrowBuddyApi
import com.iiitnr.borrowbuddy.data.BorrowBuddyRepository
import com.iiitnr.borrowbuddy.ui.screens.*
import com.iiitnr.borrowbuddy.ui.state.SessionStateHolder

enum class HomeTab(val label: String) {
    EXPLORE("Explore"),
    BORROWINGS("Borrowed"),
    LENT("Lent"),
    ALERTS("Alerts"),
    PROFILE("Profile"),
}

@Composable
fun BorrowBuddyNavigation(
    api: BorrowBuddyApi,
    repository: BorrowBuddyRepository,
    sessionState: SessionStateHolder,
) {
    val uiState by sessionState.state.collectAsState()
    val startKey = if (uiState.user != null || uiState.guestBrowsing) HomeRoute else LoginRoute
    val backStack = rememberNavBackStack(startKey)
    var selectedTab by rememberSaveable { mutableStateOf(HomeTab.EXPLORE) }
    val tabStateHolder = rememberSaveableStateHolder()

    fun resetToHome(tab: HomeTab = HomeTab.EXPLORE) {
        selectedTab = tab
        while (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
        if (backStack.firstOrNull() != HomeRoute) {
            backStack.add(HomeRoute)
            if (backStack.size > 1) {
                backStack.removeAt(0)
            }
        }
    }

    fun openLogin() {
        sessionState.requestSignIn()
        if (backStack.lastOrNull() != LoginRoute) {
            backStack.add(LoginRoute)
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
            entry<LoginRoute> {
                LoginScreen(
                    api = api,
                    onAuthenticated = { user ->
                        sessionState.setAuthenticatedUser(user)
                        resetToHome(HomeTab.EXPLORE)
                    },
                    onNavigateToRegister = { backStack.add(RegisterRoute) },
                    onBrowseGuest = {
                        sessionState.enterGuestBrowsing()
                        resetToHome(HomeTab.EXPLORE)
                    },
                )
            }

            entry<RegisterRoute> {
                RegisterScreen(
                    api = api,
                    onAuthenticated = { user ->
                        sessionState.setAuthenticatedUser(user)
                        resetToHome(HomeTab.EXPLORE)
                    },
                    onBack = { backStack.removeLastOrNull() },
                )
            }

            entry<HomeRoute> {
                BackHandler(enabled = selectedTab != HomeTab.EXPLORE) {
                    selectedTab = HomeTab.EXPLORE
                }

                Scaffold(
                    bottomBar = {
                        // [PRESENTATION]: Modern Material 3 bottom bar with crisp top divider and unread badge
                        Column {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                            ) {
                                HomeTab.entries.forEach { tab ->
                                    val icon = when (tab) {
                                        HomeTab.EXPLORE -> Icons.Rounded.Explore
                                        HomeTab.BORROWINGS -> Icons.Rounded.Inventory2
                                        HomeTab.LENT -> Icons.Rounded.Handshake
                                        HomeTab.ALERTS -> Icons.Rounded.Notifications
                                        HomeTab.PROFILE -> Icons.Rounded.Person
                                    }
                                    NavigationBarItem(
                                        selected = selectedTab == tab,
                                        onClick = { selectedTab = tab },
                                        label = { Text(tab.label, maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        ),
                                        icon = {
                                            val unread = uiState.user?.unreadNotifications ?: 0
                                            if (tab == HomeTab.ALERTS && unread > 0) {
                                                BadgedBox(badge = { Badge { Text(unread.coerceAtMost(99).toString()) } }) {
                                                    Icon(icon, contentDescription = tab.label)
                                                }
                                            } else {
                                                Icon(icon, contentDescription = tab.label)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding())) {
                        // [PRESENTATION]: Crossfade animates tab switches smoothly while SaveableStateHolder preserves scroll positions
                        Crossfade(targetState = selectedTab, label = "home_tab_crossfade") { activeTab ->
                            tabStateHolder.SaveableStateProvider(activeTab.name) {
                                when (activeTab) {
                                HomeTab.EXPLORE -> ExploreScreen(
                                    repository = repository,
                                    currentUser = uiState.user,
                                    onItemClick = { id -> backStack.add(ItemDetailRoute(id)) },
                                    onCreateItemClick = { backStack.add(CreateItemRoute) },
                                    onSignInClick = ::openLogin,
                                )

                                HomeTab.BORROWINGS -> BorrowingsScreen(
                                    api = api,
                                    repository = repository,
                                    currentUser = uiState.user,
                                    onSignInClick = ::openLogin,
                                    onExploreClick = { selectedTab = HomeTab.EXPLORE },
                                    onOpenChat = { txId, title, peer ->
                                        backStack.add(TransactionChatRoute(txId, title, peer))
                                    },
                                    onItemClick = { id -> backStack.add(ItemDetailRoute(id)) },
                                    onUserClick = { id -> backStack.add(UserProfileRoute(id)) },
                                )

                                HomeTab.LENT -> LentScreen(
                                    api = api,
                                    repository = repository,
                                    currentUser = uiState.user,
                                    onSignInClick = ::openLogin,
                                    onCreateItemClick = { backStack.add(CreateItemRoute) },
                                    onOpenChat = { txId, title, peer ->
                                        backStack.add(TransactionChatRoute(txId, title, peer))
                                    },
                                    onItemClick = { id -> backStack.add(ItemDetailRoute(id)) },
                                    onUserClick = { id -> backStack.add(UserProfileRoute(id)) },
                                )

                                HomeTab.ALERTS -> NotificationsScreen(
                                    api = api,
                                    repository = repository,
                                    currentUser = uiState.user,
                                    onUnreadCountChanged = { count -> sessionState.updateUnreadCount(count) },
                                    onSignInClick = ::openLogin,
                                    onNavigateByLink = { link ->
                                        when {
                                            link?.contains("lent") == true -> selectedTab = HomeTab.LENT
                                            link?.contains("borrowings") == true -> selectedTab = HomeTab.BORROWINGS
                                            link?.contains("disputes") == true -> backStack.add(DisputesRoute)
                                            link?.contains("admin") == true && uiState.user?.role == "ADMIN" -> backStack.add(AdminRoute)
                                        }
                                    },
                                )

                                HomeTab.PROFILE -> ProfileScreen(
                                    repository = repository,
                                    targetUserId = uiState.user?.id,
                                    currentUser = uiState.user,
                                    isOwnTab = true,
                                    themePreference = uiState.themePreference,
                                    onThemeChange = sessionState::setThemePreference,
                                    onItemClick = { id -> backStack.add(ItemDetailRoute(id)) },
                                    onDisputesClick = { backStack.add(DisputesRoute) },
                                    onAdminClick = { backStack.add(AdminRoute) },
                                    onSignInClick = ::openLogin,
                                    onLogoutClick = {
                                        sessionState.logout {
                                            selectedTab = HomeTab.EXPLORE
                                            while (backStack.size > 1) backStack.removeLastOrNull()
                                            backStack.add(LoginRoute)
                                            if (backStack.size > 1) backStack.removeAt(0)
                                        }
                                    },
                                )
                            }
                        }
                        }
                    }
                }
            }

            entry<ItemDetailRoute> { route ->
                ItemDetailScreen(
                    api = api,
                    repository = repository,
                    itemId = route.itemId,
                    currentUser = uiState.user,
                    onBack = { backStack.removeLastOrNull() },
                    onOwnerClick = { ownerId -> backStack.add(UserProfileRoute(ownerId)) },
                    onRequestSuccess = {
                        backStack.removeLastOrNull()
                        selectedTab = HomeTab.BORROWINGS
                    },
                    onItemDeleted = { backStack.removeLastOrNull() },
                    onSignInClick = ::openLogin,
                )
            }

            entry<CreateItemRoute> {
                CreateItemScreen(
                    api = api,
                    repository = repository,
                    onBack = { backStack.removeLastOrNull() },
                    onItemCreated = { itemId ->
                        backStack.removeLastOrNull()
                        backStack.add(ItemDetailRoute(itemId))
                    },
                )
            }

            entry<TransactionChatRoute> { route ->
                TransactionChatScreen(
                    api = api,
                    transactionId = route.transactionId,
                    itemTitle = route.itemTitle,
                    counterpartName = route.counterpartName,
                    currentUser = uiState.user,
                    onBack = { backStack.removeLastOrNull() },
                )
            }

            entry<UserProfileRoute> { route ->
                ProfileScreen(
                    repository = repository,
                    targetUserId = route.userId,
                    currentUser = uiState.user,
                    isOwnTab = false,
                    themePreference = uiState.themePreference,
                    onThemeChange = sessionState::setThemePreference,
                    onBack = { backStack.removeLastOrNull() },
                    onItemClick = { id -> backStack.add(ItemDetailRoute(id)) },
                    onDisputesClick = { backStack.add(DisputesRoute) },
                    onAdminClick = { backStack.add(AdminRoute) },
                    onSignInClick = ::openLogin,
                    onLogoutClick = {},
                )
            }

            entry<DisputesRoute> {
                DisputesScreen(
                    api = api,
                    repository = repository,
                    onBack = { backStack.removeLastOrNull() },
                    onOpenChat = { txId, title, peer ->
                        backStack.add(TransactionChatRoute(txId, title, peer))
                    },
                )
            }

            entry<AdminRoute> {
                AdminScreen(
                    api = api,
                    onBack = { backStack.removeLastOrNull() },
                )
            }
        },
    )
}
