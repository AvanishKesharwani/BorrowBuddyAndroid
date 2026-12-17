/**
 * ============================================================================
 * CREATE NEW ITEM LISTING SCREEN (CreateItemScreen.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Native form allowing authenticated students to list equipment on BorrowBuddy:
 * 1. Collects title, category, description, condition, sharing mode (`BORROW`,
 *    `RENT`, or `BOTH`), daily rental price, declared value, deposit, and max days.
 * 2. Provides curated preset campus equipment images plus custom image URL input.
 * 3. Publishes the listing via `POST /api/items` and invalidates local caches.
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this screen lets students publish items to campus. It validates
 * fields locally, lets them choose a campus handover spot (like Hostel Raman or
 * Central Library), and creates the record in PostgreSQL via `POST /api/items`."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.iiitnr.borrowbuddy.AppConfig
import com.iiitnr.borrowbuddy.data.BorrowBuddyApi
import com.iiitnr.borrowbuddy.data.BorrowBuddyRepository
import com.iiitnr.borrowbuddy.model.CreateItemRequest
import com.iiitnr.borrowbuddy.ui.components.ErrorBanner
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateItemScreen(
    api: BorrowBuddyApi,
    repository: BorrowBuddyRepository,
    onBack: () -> Unit,
    onItemCreated: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(AppConfig.CATEGORIES[1]) }
    var description by remember { mutableStateOf("") }
    var imageUrl by remember { mutableStateOf(AppConfig.PRESET_IMAGES.first().second) }
    var condition by remember { mutableStateOf("Good") }
    var mode by remember { mutableStateOf("BORROW") }
    var rentalPrice by remember { mutableStateOf("") }
    var declaredValue by remember { mutableStateOf("1000") }
    var securityDeposit by remember { mutableStateOf("") }
    var maxDuration by remember { mutableStateOf("7") }
    var campusLocation by remember { mutableStateOf(AppConfig.CAMPUS_LOCATIONS.first()) }

    var catExpanded by remember { mutableStateOf(false) }
    var locExpanded by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("List an Item on Campus", fontWeight = FontWeight.Bold) },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!error.isNullOrBlank()) {
                ErrorBanner(error!!) { error = null }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Item Title") },
                placeholder = { Text("e.g. Casio FX-991EX Scientific Calculator") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
                OutlinedTextField(
                    value = category,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Category") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                )
                ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                    AppConfig.CATEGORIES.filter { it != "All" }.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = {
                                category = cat
                                catExpanded = false
                            },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description & Usage Rules") },
                placeholder = { Text("Mention included cables/accessories and condition notes...") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Preset Photo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(AppConfig.PRESET_IMAGES) { (label, url) ->
                    val selected = imageUrl == url
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .width(106.dp)
                            .clickable { imageUrl = url },
                    ) {
                        Column {
                            AsyncImage(
                                model = url,
                                contentDescription = label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(68.dp)
                                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)),
                            )
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = imageUrl,
                onValueChange = { imageUrl = it },
                label = { Text("Image URL") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Condition", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppConfig.ITEM_CONDITIONS.forEach { cond ->
                    FilterChip(
                        selected = condition == cond,
                        onClick = { condition = cond },
                        label = { Text(cond, fontSize = 12.sp) },
                    )
                }
            }

            Text("Sharing Mode", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("BORROW" to "Free Borrow", "RENT" to "Daily Rent", "BOTH" to "Both").forEach { (key, label) ->
                    FilterChip(
                        selected = mode == key,
                        onClick = { mode = key },
                        label = { Text(label, fontSize = 12.sp) },
                    )
                }
            }

            if (mode != "BORROW") {
                OutlinedTextField(
                    value = rentalPrice,
                    onValueChange = { rentalPrice = it },
                    label = { Text("Daily Rental Price (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = declaredValue,
                    onValueChange = { declaredValue = it },
                    label = { Text("Declared Value (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = maxDuration,
                    onValueChange = { maxDuration = it },
                    label = { Text("Max Days") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = securityDeposit,
                onValueChange = { securityDeposit = it },
                label = { Text("Optional Security Deposit (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            ExposedDropdownMenuBox(expanded = locExpanded, onExpandedChange = { locExpanded = it }) {
                OutlinedTextField(
                    value = campusLocation,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Campus Handover Location") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = locExpanded) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                )
                ExposedDropdownMenu(expanded = locExpanded, onDismissRequest = { locExpanded = false }) {
                    AppConfig.CAMPUS_LOCATIONS.forEach { loc ->
                        DropdownMenuItem(
                            text = { Text(loc) },
                            onClick = {
                                campusLocation = loc
                                locExpanded = false
                            },
                        )
                    }
                }
            }

            Button(
                onClick = {
                    if (name.isBlank() || description.isBlank()) {
                        error = "Title and description are required"
                        return@Button
                    }
                    scope.launch {
                        isSubmitting = true
                        error = null
                        try {
                            val res = api.createItem(
                                CreateItemRequest(
                                    name = name.trim(),
                                    category = category,
                                    description = description.trim(),
                                    imageUrl = imageUrl.trim(),
                                    condition = condition,
                                    mode = mode,
                                    rentalPrice = if (mode != "BORROW") rentalPrice.toDoubleOrNull() else null,
                                    declaredValue = declaredValue.toDoubleOrNull() ?: 1000.0,
                                    securityDeposit = securityDeposit.toDoubleOrNull(),
                                    maxDuration = maxDuration.toIntOrNull()?.coerceAtLeast(1) ?: 7,
                                    campusLocation = campusLocation,
                                ),
                            )
                            val created = res.item
                            if (res.success && created != null) {
                                repository.invalidateExplore()
                                repository.invalidateTransactions()
                                onItemCreated(created.id)
                            } else {
                                error = res.error ?: "Failed to create listing"
                            }
                        } catch (e: Exception) {
                            error = e.message ?: "Failed to create listing"
                        } finally {
                            isSubmitting = false
                        }
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(if (isSubmitting) "Publishing..." else "Publish Item Listing", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

