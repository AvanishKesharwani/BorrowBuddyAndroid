/**
 * ============================================================================
 * TYPE-SAFE NAVIGATION ROUTES (NavigationKeys.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Defines every screen route in the Android app as Kotlin `@Serializable`
 * `NavKey` objects for Jetpack Navigation 3 (e.g., Login, Explore Home, Item
 * Details with `itemId`, Transaction Chat, Student Profile, Disputes, Admin).
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, these are our type-safe screen route keys. Passing arguments like
 * `itemId` or `transactionId` is compile-time checked, and Android saves the
 * back-stack automatically across Recents and configuration changes."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object LoginRoute : NavKey

@Serializable
data object RegisterRoute : NavKey

@Serializable
data object HomeRoute : NavKey

@Serializable
data class ItemDetailRoute(val itemId: String) : NavKey

@Serializable
data object CreateItemRoute : NavKey

@Serializable
data class TransactionChatRoute(
    val transactionId: String,
    val itemTitle: String,
    val counterpartName: String,
) : NavKey

@Serializable
data class UserProfileRoute(val userId: String) : NavKey

@Serializable
data object DisputesRoute : NavKey

@Serializable
data object AdminRoute : NavKey
