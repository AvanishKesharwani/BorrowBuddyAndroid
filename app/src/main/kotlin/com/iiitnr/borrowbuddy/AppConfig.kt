/**
 * ============================================================================
 * APP CONFIGURATION & CAMPUS CONSTANTS (AppConfig.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Central configuration shared across the entire Android app:
 * 1. Backend Connection: Points the Android client to our live Vercel HTTPS
 *    server (`https://borrowbuddy-iiitnr.vercel.app`) and session cookie name
 *    (`campus_session`), so mobile & web share the exact same database.
 * 2. Campus Constants: Categories, conditions, IIIT-NR handover locations
 *    (Raman/Shabri hostels, labs, library), branches, years, and preset photos.
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this is our central configuration file. It connects the Android
 * frontend to our live Next.js + Supabase backend over HTTPS and keeps dropdown
 * options (hostels, branches, categories) identical to the web app."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy

object AppConfig {
    const val BASE_URL = "https://borrowbuddy-iiitnr.vercel.app"
    const val BASE_HOST = "borrowbuddy-iiitnr.vercel.app"
    const val AUTH_COOKIE_NAME = "campus_session"

    val CATEGORIES = listOf(
        "All",
        "Textbooks & Academics",
        "Electronics & Tech",
        "Outdoor & Sports",
        "Project & Lab Equipment",
        "Daily-use Items",
        "Other",
    )

    val ITEM_CONDITIONS = listOf("Brand New", "Like New", "Good", "Fair")

    val CAMPUS_LOCATIONS = listOf(
        "Hostel Raman (Boys)",
        "Hostel Shabri (Girls)",
        "Central Library",
        "Sports Complex",
        "Student Activity Centre (SAC)",
        "IoT & Robotics Lab",
        "Electronics Hardware Lab",
        "Academic Building (LT-1 / LT-2)",
        "Dining Hall / Cafeteria",
        "Campus Main Gate",
    )

    val BRANCHES = listOf("DSAI", "CSE", "ECE", "Other")
    val YEARS = listOf("1st Year", "2nd Year", "3rd Year", "4th Year", "M.Tech", "Ph.D.")

    val CRITERIA_OPTIONS = listOf(
        "Returned On-Time",
        "Mint / Pristine Condition",
        "Prompt Handover",
        "Polite & Respectful",
        "Clear Communication",
        "Highly Recommended",
    )

    val PRESET_IMAGES = listOf(
        "Calculator" to "https://images.unsplash.com/photo-1594980596870-8aa52a78d8cd?w=600&auto=format&fit=crop&q=80",
        "Arduino / IoT" to "https://images.unsplash.com/photo-1553406830-ef2513450d76?w=600&auto=format&fit=crop&q=80",
        "Laptop Charger" to "https://images.unsplash.com/photo-1583863788434-e58a36330cf0?w=600&auto=format&fit=crop&q=80",
        "Sports Gear" to "https://images.unsplash.com/photo-1626224583764-f87db24ac4ea?w=600&auto=format&fit=crop&q=80",
        "Textbook" to "https://images.unsplash.com/photo-1544716278-ca5e3f4abd8c?w=600&auto=format&fit=crop&q=80",
        "Bicycle" to "https://images.unsplash.com/photo-1485965120184-e220f721d03e?w=600&auto=format&fit=crop&q=80",
        "HDMI Cable" to "https://images.unsplash.com/photo-1544244015-0df4b3ffc6b0?w=600&auto=format&fit=crop&q=80",
        "Headphones" to "https://images.unsplash.com/photo-1505740420928-5e560c06d30e?w=600&auto=format&fit=crop&q=80",
    )

    fun resolveImageUrl(url: String?): String {
        val clean = url?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        return if (clean.startsWith("/")) "$BASE_URL$clean" else clean
    }
}

