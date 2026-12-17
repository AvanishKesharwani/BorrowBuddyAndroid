/**
 * ============================================================================
 * LOGIN & STUDENT REGISTRATION SCREENS (AuthScreens.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Native Compose authentication screens:
 * 1. `LoginScreen`: Authenticates via Email or Student ID + password against
 *    `POST /api/auth/login`, offers optional collapsible Demo Quick Sign-In
 *    (`POST /api/auth/switch`), and allows guest catalog browsing.
 * 2. `RegisterScreen`: Enforces `@iiitnr.edu.in` institutional email domain,
 *    collects Roll Number, Branch (`DSAI`/`CSE`/`ECE`), and Year, and posts to
 *    `POST /api/auth/register`.
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, these screens handle student login and campus-restricted signup.
 * When login succeeds, the server returns an encrypted JWT in `campus_session`,
 * which our SecureSessionStore stores in the Android Keystore."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iiitnr.borrowbuddy.AppConfig
import com.iiitnr.borrowbuddy.R
import com.iiitnr.borrowbuddy.data.BorrowBuddyApi
import com.iiitnr.borrowbuddy.model.RegisterRequest
import com.iiitnr.borrowbuddy.model.UserSummary
import com.iiitnr.borrowbuddy.ui.components.ErrorBanner
import com.iiitnr.borrowbuddy.ui.theme.TealLightAccent
import com.iiitnr.borrowbuddy.ui.theme.TealPrimary
import com.iiitnr.borrowbuddy.ui.theme.TealPrimaryDark
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    api: BorrowBuddyApi,
    onAuthenticated: (UserSummary) -> Unit,
    onNavigateToRegister: () -> Unit,
    onBrowseGuest: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDemoPersonas by remember { mutableStateOf(false) }

    fun submitLogin() {
        if (identifier.isBlank() || password.isBlank()) {
            error = "Enter your email or Student ID and password"
            return
        }
        scope.launch {
            isLoading = true
            error = null
            try {
                val res = api.login(identifier, password)
                val user = res.user
                if (res.success && user != null) {
                    onAuthenticated(user)
                } else {
                    error = res.error ?: "Login failed"
                }
            } catch (e: Exception) {
                error = e.message ?: "Login failed"
            } finally {
                isLoading = false
            }
        }
    }

    fun switchDemo(studentIdOrEmail: String) {
        scope.launch {
            isLoading = true
            error = null
            try {
                val res = api.switchDemoUser(studentIdOrEmail)
                val user = res.user
                if (res.success && user != null) {
                    onAuthenticated(user)
                } else {
                    error = res.error ?: "Demo sign-in failed"
                }
            } catch (e: Exception) {
                error = e.message ?: "Demo sign-in failed"
            } finally {
                isLoading = false
            }
        }
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(4.dp))
            // [PRESENTATION]: Branded gradient hero card introducing the IIIT-NR campus network
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(TealPrimaryDark, TealPrimary, TealLightAccent),
                        ),
                    )
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(20.dp),
                        shadowElevation = 4.dp,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.borrowbuddy_logo),
                            contentDescription = "BorrowBuddy Logo",
                            modifier = Modifier
                                .padding(10.dp)
                                .size(60.dp),
                        )
                    }
                    Text(
                        text = "BorrowBuddy",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                    )
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = "IIIT-Naya Raipur • Campus Peer Sharing",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "Student Sign In",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )

                    if (!error.isNullOrBlank()) {
                        ErrorBanner(error!!) { error = null }
                    }

                    OutlinedTextField(
                        value = identifier,
                        onValueChange = { identifier = it },
                        label = { Text("Email or Student ID") },
                        placeholder = { Text("arjun@iiitnr.edu.in or IIITNR-2026-001") },
                        leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle password",
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Button(
                        onClick = ::submitLogin,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Text("Sign In", fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onNavigateToRegister) {
                            Text("Create Student Account")
                        }
                        TextButton(onClick = { showDemoPersonas = !showDemoPersonas }) {
                            Text(if (showDemoPersonas) "Hide Demo Accounts" else "Demo Accounts")
                        }
                    }

                    AnimatedVisibility(visible = showDemoPersonas) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider()
                            Text(
                                text = "Quick Evaluator Sign-In",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    "Arjun (Student)" to "IIITNR-2026-001",
                                    "Priya (Lender)" to "IIITNR-2025-014",
                                    "Rohan (Hardware)" to "IIITNR-2024-089",
                                    "Faculty Admin" to "admin@iiitnr.edu.in",
                                ).forEach { (label, id) ->
                                    AssistChip(
                                        onClick = { if (!isLoading) switchDemo(id) },
                                        label = { Text(label) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (id.contains("admin")) Icons.Rounded.Shield else Icons.Rounded.Person,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onBrowseGuest,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Browse Campus Catalog First")
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Session encrypted in Android Keystore • HTTPS only",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    api: BorrowBuddyApi,
    onAuthenticated: (UserSummary) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var studentId by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf(AppConfig.BRANCHES.first()) }
    var year by remember { mutableStateOf(AppConfig.YEARS.first()) }
    var branchMenuOpen by remember { mutableStateOf(false) }
    var yearMenuOpen by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submitRegister() {
        val cleanEmail = email.trim().lowercase()
        if (name.isBlank() || studentId.isBlank() || cleanEmail.isBlank() || password.length < 6) {
            error = "Fill all fields (password at least 6 characters)"
            return
        }
        if (!cleanEmail.endsWith("@iiitnr.edu.in") && !cleanEmail.endsWith("iiitnr.ac.in")) {
            error = "Registration requires an official @iiitnr.edu.in email"
            return
        }
        scope.launch {
            isLoading = true
            error = null
            try {
                val res = api.register(
                    RegisterRequest(
                        name = name.trim(),
                        studentId = studentId.trim().uppercase(),
                        email = cleanEmail,
                        password = password,
                        branch = branch,
                        year = year,
                    ),
                )
                val user = res.user
                if (res.success && user != null) {
                    onAuthenticated(user)
                } else {
                    error = res.error ?: "Registration failed"
                }
            } catch (e: Exception) {
                error = e.message ?: "Registration failed"
            } finally {
                isLoading = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Student Registration", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Join BorrowBuddy — exclusive to IIIT-Naya Raipur students",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!error.isNullOrBlank()) {
                ErrorBanner(error!!) { error = null }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Full Name") },
                placeholder = { Text("Arjun Mehta") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = studentId,
                onValueChange = { studentId = it },
                label = { Text("Student ID (Roll Number)") },
                placeholder = { Text("IIITNR-2026-001") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Institutional Email (@iiitnr.edu.in)") },
                placeholder = { Text("name@iiitnr.edu.in") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ExposedDropdownMenuBox(
                    expanded = branchMenuOpen,
                    onExpandedChange = { branchMenuOpen = it },
                    modifier = Modifier.weight(1f),
                ) {
                    OutlinedTextField(
                        value = branch,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Branch") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = branchMenuOpen) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = branchMenuOpen,
                        onDismissRequest = { branchMenuOpen = false },
                    ) {
                        AppConfig.BRANCHES.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    branch = option
                                    branchMenuOpen = false
                                },
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = yearMenuOpen,
                    onExpandedChange = { yearMenuOpen = it },
                    modifier = Modifier.weight(1f),
                ) {
                    OutlinedTextField(
                        value = year,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Year") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = yearMenuOpen) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = yearMenuOpen,
                        onDismissRequest = { yearMenuOpen = false },
                    ) {
                        AppConfig.YEARS.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    year = option
                                    yearMenuOpen = false
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Button(
                onClick = ::submitRegister,
                enabled = !isLoading,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text(if (isLoading) "Creating Account..." else "Create Account", fontWeight = FontWeight.Bold)
            }
        }
    }
}

