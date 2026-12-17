package com.iiitnr.borrowbuddy

import com.iiitnr.borrowbuddy.model.AuthResponse
import com.iiitnr.borrowbuddy.model.ItemsResponse
import com.iiitnr.borrowbuddy.model.TransactionsResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BorrowBuddyModelsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    @Test
    fun resolveImageUrl_handlesRelativeAndAbsolutePaths() {
        assertEquals(
            "https://borrowbuddy-iiitnr.vercel.app/images/calc.jpg",
            AppConfig.resolveImageUrl("/images/calc.jpg"),
        )
        assertEquals(
            "https://images.unsplash.com/photo-123",
            AppConfig.resolveImageUrl("https://images.unsplash.com/photo-123"),
        )
        assertEquals("", AppConfig.resolveImageUrl("   "))
    }

    @Test
    fun parseItemsResponse_parsesSampleApiPayload() {
        val raw = """
            {
              "items": [
                {
                  "id": "item_1",
                  "ownerId": "user_1",
                  "name": "Casio FX-991EX",
                  "category": "Electronics & Tech",
                  "description": "Scientific calculator",
                  "imageUrl": "/images/calc.png",
                  "condition": "Like New",
                  "mode": "BORROW",
                  "rentalPrice": null,
                  "declaredValue": 1200.0,
                  "maxDuration": 7,
                  "availability": "AVAILABLE",
                  "campusLocation": "Hostel Raman (Boys)",
                  "owner": {
                    "id": "user_1",
                    "studentId": "IIITNR-2025-014",
                    "name": "Priya Sharma",
                    "branch": "CSE",
                    "year": "2nd Year",
                    "rating": 4.9,
                    "reliabilityScore": 100.0
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = json.decodeFromString<ItemsResponse>(raw)
        assertEquals(1, parsed.items.size)
        assertEquals("Casio FX-991EX", parsed.items.first().name)
        assertEquals("Priya Sharma", parsed.items.first().owner?.name)
    }

    @Test
    fun parseAuthAndTransactionsResponse_handlesPartialFields() {
        val authRaw = """
            {
              "success": true,
              "user": {
                "id": "u1",
                "studentId": "IIITNR-2026-001",
                "name": "Arjun Mehta",
                "email": "arjun@iiitnr.edu.in",
                "role": "STUDENT"
              }
            }
        """.trimIndent()
        val auth = json.decodeFromString<AuthResponse>(authRaw)
        assertTrue(auth.success)
        assertEquals("IIITNR-2026-001", auth.user?.studentId)

        val txRaw = """{"transactions": []}"""
        val txRes = json.decodeFromString<TransactionsResponse>(txRaw)
        assertTrue(txRes.transactions.isEmpty())
    }
}

