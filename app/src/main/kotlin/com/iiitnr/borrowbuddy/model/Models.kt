/**
 * ============================================================================
 * JSON DATA TRANSFER OBJECTS / DTOs (Models.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Defines Kotlin `@Serializable` data classes that map 1-to-1 with the JSON
 * payloads returned by and sent to our Next.js + Prisma backend APIs:
 * - Auth & Profiles (`UserSummary`, `LoginRequest`, `RegisterRequest`, `ProfileResponse`)
 * - Marketplace (`ItemDto`, `ItemOwner`, `CreateItemRequest`, `ItemsResponse`)
 * - Transactions (`TransactionDto`, `CreateBorrowRequest`, `MessageDto`, `RatingDto`, `DisputeDto`)
 * - Alerts & Admin (`NotificationDto`, `AdminStatsResponse`, `SimulationTimeResponse`)
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, these Kotlin data classes mirror our backend Prisma PostgreSQL
 * models. Using kotlinx.serialization, JSON from `/api/...` endpoints is parsed
 * safely without reflection overhead."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy.model

import kotlinx.serialization.Serializable

@Serializable
data class ApiErrorResponse(
    val error: String? = null,
    val message: String? = null,
)

@Serializable
data class UserSummary(
    val id: String = "",
    val studentId: String = "",
    val name: String = "",
    val email: String = "",
    val branch: String = "",
    val year: String = "",
    val avatarUrl: String = "",
    val rating: Double = 5.0,
    val reliabilityScore: Double = 100.0,
    val role: String = "STUDENT",
    val isSuspended: Boolean = false,
    val unreadNotifications: Int = 0,
    val createdAt: String = "",
)

@Serializable
data class MeResponse(
    val user: UserSummary? = null,
    val simulatedNow: String? = null,
    val error: String? = null,
)

@Serializable
data class AuthResponse(
    val success: Boolean = false,
    val user: UserSummary? = null,
    val error: String? = null,
    val message: String? = null,
)

@Serializable
data class OwnerCounts(
    val lentTransactions: Int = 0,
    val borrowedTransactions: Int = 0,
)

@Serializable
data class ItemOwner(
    val id: String = "",
    val studentId: String = "",
    val name: String = "",
    val email: String = "",
    val branch: String = "",
    val year: String = "",
    val avatarUrl: String = "",
    val rating: Double = 5.0,
    val reliabilityScore: Double = 100.0,
    val _count: OwnerCounts? = null,
)

@Serializable
data class ActiveItemTransaction(
    val id: String = "",
    val status: String = "",
    val deadline: String = "",
    val borrowerId: String = "",
)

@Serializable
data class ItemDto(
    val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val category: String = "",
    val description: String = "",
    val imageUrl: String = "",
    val condition: String = "Good",
    val mode: String = "BORROW",
    val rentalPrice: Double? = null,
    val declaredValue: Double = 1000.0,
    val securityDeposit: Double? = null,
    val maxDuration: Int = 7,
    val availability: String = "AVAILABLE",
    val campusLocation: String = "Hostel Raman",
    val createdAt: String = "",
    val owner: ItemOwner? = null,
    val transactions: List<ActiveItemTransaction> = emptyList(),
)

@Serializable
data class ItemsResponse(
    val items: List<ItemDto> = emptyList(),
    val error: String? = null,
)

@Serializable
data class SingleItemResponse(
    val item: ItemDto? = null,
    val success: Boolean = false,
    val error: String? = null,
)

@Serializable
data class RatingReviewer(
    val id: String = "",
    val name: String = "",
    val studentId: String = "",
    val avatarUrl: String = "",
)

@Serializable
data class RatingTransactionRef(
    val id: String = "",
    val item: ItemDto? = null,
)

@Serializable
data class RatingDto(
    val id: String = "",
    val transactionId: String = "",
    val reviewerId: String = "",
    val revieweeId: String = "",
    val rating: Int = 5,
    val comment: String = "",
    val criteria: String? = null,
    val createdAt: String = "",
    val reviewer: RatingReviewer? = null,
    val transaction: RatingTransactionRef? = null,
)

@Serializable
data class DisputeDto(
    val id: String = "",
    val transactionId: String = "",
    val raisedById: String = "",
    val reason: String = "",
    val status: String = "OPEN",
    val resolutionNotes: String? = null,
    val createdAt: String = "",
    val resolvedAt: String? = null,
)

@Serializable
data class TransactionDto(
    val id: String = "",
    val itemId: String = "",
    val ownerId: String = "",
    val borrowerId: String = "",
    val requestDate: String = "",
    val approvalDate: String? = null,
    val startDate: String? = null,
    val deadline: String = "",
    val actualReturnDate: String? = null,
    val mode: String = "BORROW",
    val status: String = "REQUESTED",
    val overdueDays: Int = 0,
    val penalty: Double = 0.0,
    val penaltyRate: Double = 0.05,
    val maxPenaltyCap: Double = 0.5,
    val ratingChange: Double = 0.0,
    val borrowerNotes: String? = null,
    val createdAt: String = "",
    val item: ItemDto? = null,
    val owner: ItemOwner? = null,
    val borrower: ItemOwner? = null,
    val ratings: List<RatingDto> = emptyList(),
    val disputes: List<DisputeDto> = emptyList(),
)

@Serializable
data class TransactionsResponse(
    val transactions: List<TransactionDto> = emptyList(),
    val error: String? = null,
)

@Serializable
data class ActionResponse(
    val success: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val transaction: TransactionDto? = null,
    val newAverage: Double? = null,
)

@Serializable
data class MessageSender(
    val id: String = "",
    val name: String = "",
    val studentId: String = "",
    val avatarUrl: String = "",
)

@Serializable
data class MessageDto(
    val id: String = "",
    val transactionId: String = "",
    val senderId: String = "",
    val receiverId: String = "",
    val content: String = "",
    val createdAt: String = "",
    val sender: MessageSender? = null,
)

@Serializable
data class MessagesResponse(
    val messages: List<MessageDto> = emptyList(),
    val error: String? = null,
)

@Serializable
data class SendMessageResponse(
    val success: Boolean = false,
    val message: MessageDto? = null,
    val error: String? = null,
)

@Serializable
data class NotificationDto(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "SYSTEM",
    val link: String? = null,
    val read: Boolean = false,
    val createdAt: String = "",
)

@Serializable
data class NotificationsResponse(
    val notifications: List<NotificationDto> = emptyList(),
    val error: String? = null,
)

@Serializable
data class ProfileUserDto(
    val id: String = "",
    val studentId: String = "",
    val name: String = "",
    val email: String = "",
    val branch: String = "",
    val year: String = "",
    val avatarUrl: String = "",
    val rating: Double = 5.0,
    val reliabilityScore: Double = 100.0,
    val role: String = "STUDENT",
    val createdAt: String = "",
    val items: List<ItemDto> = emptyList(),
    val ratingsReceived: List<RatingDto> = emptyList(),
)

@Serializable
data class ProfileStats(
    val totalBorrowed: Int = 0,
    val successfullyReturned: Int = 0,
    val currentlyBorrowed: Int = 0,
    val overdueReturns: Int = 0,
    val totalLent: Int = 0,
)

@Serializable
data class ProfileResponse(
    val user: ProfileUserDto? = null,
    val stats: ProfileStats? = null,
    val error: String? = null,
)

@Serializable
data class SimulationTimeResponse(
    val success: Boolean = false,
    val simulatedNow: String = "",
    val offsetHours: Int = 0,
    val penaltyRateDaily: Double = 0.05,
    val penaltyMaxPercent: Double = 0.5,
    val message: String? = null,
    val error: String? = null,
)

@Serializable
data class AdminStatsResponse(
    val totalStudents: Int = 0,
    val totalItems: Int = 0,
    val activeBorrowings: Int = 0,
    val completedReturns: Int = 0,
    val overdueTransactions: Int = 0,
    val disputedTransactions: Int = 0,
    val totalSimulatedPenalties: Double = 0.0,
    val averageStudentRating: Double = 5.0,
    val averageReliability: Double = 100.0,
    val error: String? = null,
)

@Serializable
data class AdminUserCounts(
    val items: Int = 0,
    val borrowedTransactions: Int = 0,
    val lentTransactions: Int = 0,
)

@Serializable
data class AdminUserDto(
    val id: String = "",
    val studentId: String = "",
    val name: String = "",
    val email: String = "",
    val branch: String = "",
    val year: String = "",
    val avatarUrl: String = "",
    val rating: Double = 5.0,
    val reliabilityScore: Double = 100.0,
    val role: String = "STUDENT",
    val isSuspended: Boolean = false,
    val _count: AdminUserCounts? = null,
)

@Serializable
data class AdminUsersResponse(
    val users: List<AdminUserDto> = emptyList(),
    val error: String? = null,
)

@Serializable
data class AdminItemCounts(
    val transactions: Int = 0,
)

@Serializable
data class AdminItemDto(
    val id: String = "",
    val name: String = "",
    val category: String = "",
    val availability: String = "AVAILABLE",
    val mode: String = "BORROW",
    val rentalPrice: Double? = null,
    val declaredValue: Double = 1000.0,
    val campusLocation: String = "",
    val owner: ItemOwner? = null,
    val _count: AdminItemCounts? = null,
)

@Serializable
data class AdminItemsResponse(
    val items: List<AdminItemDto> = emptyList(),
    val error: String? = null,
)

@Serializable
data class PlatformConfigDto(
    val id: String = "global",
    val penaltyRateDaily: Double = 0.05,
    val penaltyMaxPercent: Double = 0.50,
    val simulatedTimeOffsetHours: Int = 0,
)

@Serializable
data class AdminConfigResponse(
    val success: Boolean = false,
    val config: PlatformConfigDto? = null,
    val error: String? = null,
)

@Serializable
data class AdminDisputeDetail(
    val id: String = "",
    val transactionId: String = "",
    val reason: String = "",
    val status: String = "OPEN",
    val resolutionNotes: String? = null,
    val createdAt: String = "",
)

// Request payloads
@Serializable
data class LoginRequest(val identifier: String, val password: String)

@Serializable
data class RegisterRequest(
    val name: String,
    val studentId: String,
    val email: String,
    val password: String,
    val branch: String,
    val year: String,
)

@Serializable
data class SwitchUserRequest(val studentIdOrEmail: String)

@Serializable
data class CreateItemRequest(
    val name: String,
    val category: String,
    val description: String,
    val imageUrl: String,
    val condition: String,
    val mode: String,
    val rentalPrice: Double? = null,
    val declaredValue: Double = 1000.0,
    val securityDeposit: Double? = null,
    val maxDuration: Int = 7,
    val campusLocation: String,
)

@Serializable
data class CreateBorrowRequest(
    val itemId: String,
    val deadline: String,
    val mode: String,
    val borrowerNotes: String,
)

@Serializable
data class SendMessageRequest(val content: String)

@Serializable
data class SubmitRatingRequest(
    val transactionId: String,
    val rating: Int,
    val comment: String,
    val criteria: String,
)

@Serializable
data class RaiseDisputeRequest(val reason: String)

@Serializable
data class MarkNotificationRequest(
    val id: String? = null,
    val markAll: Boolean? = null,
)

@Serializable
data class SimulateTimeRequest(val action: String, val hours: Int = 24)

@Serializable
data class AdminToggleSuspendRequest(val userId: String, val isSuspended: Boolean)

@Serializable
data class AdminDeleteUserRequest(val userId: String)

@Serializable
data class AdminDeleteItemRequest(val itemId: String)

@Serializable
data class AdminUpdateConfigRequest(
    val penaltyRateDaily: Double,
    val penaltyMaxPercent: Double,
)

