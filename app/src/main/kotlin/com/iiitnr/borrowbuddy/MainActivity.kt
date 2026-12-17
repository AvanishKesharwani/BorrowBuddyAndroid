/**
 * ============================================================================
 * MAIN LAUNCHER ACTIVITY (MainActivity.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * The single native Android Activity entry point launched from the home screen:
 * 1. Enables Edge-to-Edge display (`enableEdgeToEdge()`) for modern Android UI.
 * 2. Observes light/dark/system theme preference from `SessionStateHolder`.
 * 3. Hosts the Jetpack Compose navigation root (`BorrowBuddyNavigation`).
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this app uses modern single-Activity Jetpack Compose architecture.
 * MainActivity sets up the Material 3 theme and hands off screen rendering and
 * system back-button navigation to BorrowBuddyNavigation."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.iiitnr.borrowbuddy.ui.theme.BorrowBuddyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as BorrowBuddyApp

        enableEdgeToEdge()
        setContent {
            val sessionUi by app.sessionState.state.collectAsState()
            BorrowBuddyTheme(themePreference = sessionUi.themePreference) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    BorrowBuddyNavigation(
                        api = app.api,
                        repository = app.repository,
                        sessionState = app.sessionState,
                    )
                }
            }
        }
    }
}
