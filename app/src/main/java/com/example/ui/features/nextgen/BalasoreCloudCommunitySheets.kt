package com.example.ui.features.nextgen

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.firebase.CarpoolCorridor
import com.example.data.firebase.CarpoolRide
import com.example.data.firebase.CarpoolStatus
import com.example.data.firebase.CloudTravelJournalEntry
import com.example.data.firebase.FirebaseAuthManager
import com.example.data.firebase.HeritagePassportStamp
import com.example.data.firebase.NextGenCloudRepository
import com.example.data.model.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

@Composable
private fun rememberFirebaseSignedInUser(): FirebaseUser? {
    var currentUser by remember { mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull()) }
    DisposableEffect(Unit) {
        val auth = runCatching { Firebase.auth }.getOrNull()
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth?.addAuthStateListener(listener)
        onDispose {
            auth?.removeAuthStateListener(listener)
        }
    }
    return currentUser
}

@Composable
private fun GoogleSignInGateCard(
    title: String,
    subtitle: String,
    onSignedIn: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authManager = remember(context) { FirebaseAuthManager(context) }
    var isLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            Text(subtitle, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

            authError?.let { err ->
                Text(err, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }

            Button(
                onClick = {
                    isLoading = true
                    authError = null
                    scope.launch {
                        val res = authManager.signInWithGoogle(context)
                        isLoading = false
                        res.onSuccess { onSignedIn() }
                            .onFailure { authError = it.localizedMessage ?: "Google Sign-In failed" }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("cloud_feature_google_signin_btn")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Signing in...")
                } else {
                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign in with Google")
                }
            }
        }
    }
}

// ============================================================================
// FEATURE 4: BALASORE DAILY CARPOOL & NH-16 COMMUTE SHARE (FIRESTORE)
// ============================================================================

@Composable
fun BalasoreCarpoolShareSheet(
    language: AppLanguage,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA
    val currentUser = rememberFirebaseSignedInUser()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("balasore_carpool_share_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isOdia) "ବାଲେଶ୍ୱର ଦୈନିକ କାରପୁଲ୍ ଓ NH-16 ଯାତ୍ରା ସେୟାର" else "Balasore Daily Carpool & NH-16 Share",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
                Text(
                    text = if (isOdia) "ରେଳ ଷ୍ଟେସନ୍, ବାଲଗୋପାଳପୁର, FM ବିଶ୍ୱବିଦ୍ୟାଳୟ ଓ NH-16 ଦୈନିକ ରାଇଡ୍" else "Shared rides across Station, Remuna, Balgopalpur, FMU & NH-16 corridors",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("carpool_close_btn")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        if (currentUser == null) {
            GoogleSignInGateCard(
                title = if (isOdia) "କାରପୁଲ୍ ପାଇଁ Google ସାଇନ୍-ଇନ୍ ଆବଶ୍ୟକ" else "Sign in with Google for Verified Carpool",
                subtitle = if (isOdia) "ନିରାପଦ ଯାତ୍ରା ତାଲିକା ଦେଖିବା ଓ ସିଟ୍ ପୋଷ୍ଟ କରିବା ପାଇଁ Google ଆକାଉଣ୍ଟ୍ ରେ ସାଇନ୍ ଇନ୍ କରନ୍ତୁ।" else "Verify your identity with Google Sign-In to browse live commuter rides or post available seats.",
                onSignedIn = {}
            )
        } else {
            key(currentUser.uid) {
                AuthenticatedCarpoolContent(
                    currentUser = currentUser,
                    isOdia = isOdia
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedCarpoolContent(
    currentUser: FirebaseUser,
    isOdia: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { NextGenCloudRepository(context) }

    var selectedCorridor by remember { mutableStateOf<CarpoolCorridor?>(null) }
    var showCreateForm by remember { mutableStateOf(false) }

    var origin by remember { mutableStateOf("Balasore Railway Station") }
    var destination by remember { mutableStateOf("Balgopalpur Industrial Estate") }
    var postCorridor by remember { mutableStateOf(CarpoolCorridor.BALGOPALPUR_INDUSTRIAL) }
    var departureWindow by remember { mutableStateOf("Daily 08:30 AM") }
    var seatsCount by remember { mutableIntStateOf(3) }
    var fareInr by remember { mutableIntStateOf(40) }
    var vehicleType by remember { mutableStateOf("Hatchback") }
    var contactHint by remember { mutableStateOf("Meet near Station Gate #2") }
    var isSubmitting by remember { mutableStateOf(false) }

    var ridesState by remember { mutableStateOf<CloudUiState<List<CarpoolRide>>>(CloudUiState.Loading) }

    LaunchedEffect(currentUser.uid) {
        repo.observeActiveCarpoolRides()
            .map<List<CarpoolRide>, CloudUiState<List<CarpoolRide>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(CloudUiState.Error(root.localizedMessage ?: "Failed to load carpool rides"))
            }
            .collect { ridesState = it }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xFFDCFCE7)
        ) {
            Text(
                text = "Signed in: ${currentUser.displayName ?: currentUser.email ?: "Verified"}",
                color = Color(0xFF166534),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        Button(
            onClick = { showCreateForm = !showCreateForm },
            modifier = Modifier.heightIn(min = 48.dp).testTag("carpool_toggle_post_btn")
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(if (showCreateForm) "Hide Form" else "Offer Ride", fontSize = 12.sp)
        }
    }

    if (showCreateForm) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Post Daily Commute Ride", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CarpoolCorridor.entries.forEach { corridor ->
                        FilterChip(
                            selected = postCorridor == corridor,
                            onClick = { postCorridor = corridor },
                            label = { Text(if (isOdia) corridor.labelOd else corridor.labelEn, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = origin,
                    onValueChange = { origin = it },
                    label = { Text("Pickup Hub") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text("Drop-off Destination") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = departureWindow,
                    onValueChange = { departureWindow = it },
                    label = { Text("Departure Time Window") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contactHint,
                    onValueChange = { contactHint = it },
                    label = { Text("Pickup Landmark / Handle (no personal phone needed)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Seats: $seatsCount", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { if (seatsCount > 1) seatsCount-- }) { Text("-") }
                        OutlinedButton(onClick = { if (seatsCount < 6) seatsCount++ }) { Text("+") }
                    }
                    Text("₹$fareInr/seat", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { if (fareInr >= 10) fareInr -= 10 }) { Text("-₹10") }
                        OutlinedButton(onClick = { if (fareInr <= 1950) fareInr += 10 }) { Text("+₹10") }
                    }
                }

                Button(
                    onClick = {
                        isSubmitting = true
                        scope.launch {
                            val res = repo.postCarpoolRide(
                                driverName = currentUser.displayName ?: "Balasore Commuter",
                                origin = origin,
                                destination = destination,
                                corridor = postCorridor,
                                departureWindow = departureWindow,
                                seatsAvailable = seatsCount,
                                fareContributionInr = fareInr,
                                vehicleType = vehicleType,
                                contactHint = contactHint
                            )
                            isSubmitting = false
                            res.onSuccess {
                                showCreateForm = false
                                Toast.makeText(context, "Carpool ride published to Firestore!", Toast.LENGTH_SHORT).show()
                            }.onFailure {
                                Toast.makeText(context, it.localizedMessage ?: "Failed to post ride", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("carpool_submit_ride_btn")
                ) {
                    Text(if (isSubmitting) "Publishing..." else "Publish Ride to Cloud")
                }
            }
        }
    }

    // Corridor Filter Strip
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(
            selected = selectedCorridor == null,
            onClick = { selectedCorridor = null },
            label = { Text("All Corridors", fontSize = 11.5.sp) }
        )
        CarpoolCorridor.entries.forEach { corridor ->
            FilterChip(
                selected = selectedCorridor == corridor,
                onClick = { selectedCorridor = corridor },
                label = { Text(if (isOdia) corridor.labelOd else corridor.labelEn, fontSize = 11.5.sp) }
            )
        }
    }

    when (val state = ridesState) {
        is CloudUiState.Loading -> {
            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is CloudUiState.Error -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = state.message,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp),
                    fontSize = 12.5.sp
                )
            }
        }
        is CloudUiState.Success -> {
            val filtered = state.data.filter { selectedCorridor == null || it.corridor == selectedCorridor?.code }
            if (filtered.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No active carpool listings in this corridor yet. Tap 'Offer Ride' to post the first commute share!",
                        fontSize = 13.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                filtered.forEach { ride ->
                    val isOwner = ride.userId == currentUser.uid
                    val corridorObj = CarpoolCorridor.fromCode(ride.corridor)
                    val statusObj = CarpoolStatus.fromCode(ride.status)

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("${ride.origin} -> ${ride.destination}", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (statusObj == CarpoolStatus.OPEN) Color(0xFFDCFCE7) else Color(0xFFFEF3C7)
                                ) {
                                    Text(
                                        text = if (statusObj == CarpoolStatus.OPEN) "${ride.seatsAvailable} seats" else "FULL",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (statusObj == CarpoolStatus.OPEN) Color(0xFF166534) else Color(0xFF92400E),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Text(
                                text = "${corridorObj.labelEn} • ${ride.departureWindow} • ₹${ride.fareContributionInr}/seat",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Driver: ${ride.driverName} (${ride.vehicleType})${if (ride.contactHint.isNotBlank()) " • ${ride.contactHint}" else ""}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (isOwner) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val nextSeats = (ride.seatsAvailable - 1).coerceAtLeast(0)
                                            val nextStatus = if (nextSeats == 0) CarpoolStatus.FULL else CarpoolStatus.OPEN
                                            scope.launch { repo.updateCarpoolSeatsOrStatus(ride.id, nextSeats, nextStatus) }
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text("-1 Seat", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val nextSeats = (ride.seatsAvailable + 1).coerceAtMost(6)
                                            scope.launch { repo.updateCarpoolSeatsOrStatus(ride.id, nextSeats, CarpoolStatus.OPEN) }
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text("+1 Seat", fontSize = 12.sp)
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch { repo.deleteCarpoolRide(ride.id) }
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Ride", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// FEATURE 5: CLOUD-SYNCED HERITAGE PASSPORT & TRAVEL JOURNAL (FIRESTORE)
// ============================================================================

private data class HeritageSiteSeed(
    val stampId: String,
    val titleEn: String,
    val titleOd: String,
    val badge: String
)

private val HERITAGE_PASSPORT_SEEDS = listOf(
    HeritageSiteSeed("stamp_chandipur", "Chandipur Vanishing Sea", "ଚାନ୍ଦିପୁର ଲୁଚକାଳି ସମୁଦ୍ର", "Vanishing Sea Explorer"),
    HeritageSiteSeed("stamp_remuna", "Remuna Khirachora Gopinatha", "ରେମୁଣା କ୍ଷୀରଚୋରା ଗୋପୀନାଥ", "Amruta Keli Pilgrim"),
    HeritageSiteSeed("stamp_nilagiri", "Nilagiri Royal Palace", "ନୀଳଗିରି ରାଜବାଟୀ", "Royal Nilagiri Historian"),
    HeritageSiteSeed("stamp_panchalingeswar", "Panchalingeswar Hill Shrine", "ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ପୀଠ", "Nilagiri Stream Trekker"),
    HeritageSiteSeed("stamp_raibania", "Raibania Medieval Fort", "ରାଇବଣିଆ ଦୁର୍ଗ", "Eastern Frontier Guardian")
)

@Composable
fun CloudHeritagePassportSyncSheet(
    language: AppLanguage,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA
    val currentUser = rememberFirebaseSignedInUser()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("cloud_heritage_passport_sync_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isOdia) "କ୍ଲାଉଡ୍ ଐତିହ୍ୟ ପାସପୋର୍ଟ ଓ ଭ୍ରମଣ ଡାଏରୀ" else "Cloud Heritage Passport & Journal",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
                Text(
                    text = if (isOdia) "ସମସ୍ତ ଡିଭାଇସ୍ ରେ ଆପଣଙ୍କ ଐତିହ୍ୟ ଷ୍ଟାମ୍ପ୍ ଓ ଭ୍ରମଣ ସ୍ମୃତି ସୁରକ୍ଷିତ ରଖନ୍ତୁ" else "Cross-device Firestore backup for Heritage Passport stamps & travel memories",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("cloud_passport_close_btn")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        if (currentUser == null) {
            GoogleSignInGateCard(
                title = if (isOdia) "କ୍ଲାଉଡ୍ ସିଙ୍କ୍ ପାଇଁ Google ସାଇନ୍-ଇନ୍ କରନ୍ତୁ" else "Sign in with Google to Sync Your Passport",
                subtitle = if (isOdia) "ଆପଣଙ୍କ ୫ଟି ଐତିହ୍ୟ ବ୍ୟାଜ୍ ଓ ଭ୍ରମଣ ଲେଖା Firestore ରେ ସୁରକ୍ଷିତ ରଖିବା ପାଇଁ ସାଇନ୍ ଇନ୍ କରନ୍ତୁ।" else "Back up your earned Balasore Heritage Passport stamps and personal travel journal across devices.",
                onSignedIn = {}
            )
        } else {
            key(currentUser.uid) {
                AuthenticatedPassportAndJournalContent(
                    currentUser = currentUser,
                    isOdia = isOdia
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedPassportAndJournalContent(
    currentUser: FirebaseUser,
    isOdia: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { NextGenCloudRepository(context) }
    val localPrefs = remember { context.getSharedPreferences("balasore_heritage_passport_prefs", Context.MODE_PRIVATE) }

    var stampsState by remember { mutableStateOf<CloudUiState<List<HeritagePassportStamp>>>(CloudUiState.Loading) }
    var journalState by remember { mutableStateOf<CloudUiState<List<CloudTravelJournalEntry>>>(CloudUiState.Loading) }

    var noteTitle by remember { mutableStateOf("") }
    var noteLocation by remember { mutableStateOf("Chandipur Beach") }
    var noteText by remember { mutableStateOf("") }
    var isSavingJournal by remember { mutableStateOf(false) }

    LaunchedEffect(currentUser.uid) {
        launch {
            repo.observeHeritagePassportStamps()
                .map<List<HeritagePassportStamp>, CloudUiState<List<HeritagePassportStamp>>> { CloudUiState.Success(it) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(CloudUiState.Error((fsErr ?: error).localizedMessage ?: "Failed to load cloud passport"))
                }
                .collect { state ->
                    stampsState = state
                    if (state is CloudUiState.Success) {
                        val cloudIds = state.data.map { it.stampId }.toSet()
                        val localIds = localPrefs.getStringSet("collected_stamps", emptySet()).orEmpty()
                        localPrefs.edit().putStringSet("collected_stamps", localIds + cloudIds).apply()
                    }
                }
        }
        launch {
            repo.observeCloudTravelJournal()
                .map<List<CloudTravelJournalEntry>, CloudUiState<List<CloudTravelJournalEntry>>> { CloudUiState.Success(it) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(CloudUiState.Error((fsErr ?: error).localizedMessage ?: "Failed to load cloud journal"))
                }
                .collect { journalState = it }
        }
    }

    when (val state = stampsState) {
        is CloudUiState.Loading -> CircularProgressIndicator()
        is CloudUiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error, fontSize = 12.5.sp)
        is CloudUiState.Success -> {
            val stampedIds = state.data.map { it.stampId }.toSet()
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F3FF)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.CloudDone, contentDescription = null, tint = Color(0xFF6D28D9))
                            Text("Synced Stamps: ${stampedIds.size} / ${HERITAGE_PASSPORT_SEEDS.size}", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                val localIds = localPrefs.getStringSet("collected_stamps", setOf("stamp_chandipur")).orEmpty()
                                scope.launch {
                                    HERITAGE_PASSPORT_SEEDS.filter { it.stampId in localIds && it.stampId !in stampedIds }
                                        .forEach { seed ->
                                            repo.upsertHeritagePassportStamp(seed.stampId, seed.titleEn, seed.badge, "Synced from local Heritage Passport")
                                        }
                                    Toast.makeText(context, "Local passport synced to cloud!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Sync Local", fontSize = 12.sp)
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (stampedIds.size.toFloat() / HERITAGE_PASSPORT_SEEDS.size.toFloat()).coerceIn(0f, 1f) },
                        color = Color(0xFF7C3AED),
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                    )

                    HERITAGE_PASSPORT_SEEDS.forEach { seed ->
                        val isEarned = seed.stampId in stampedIds
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isOdia) seed.titleOd else seed.titleEn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(seed.badge, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        if (isEarned) {
                                            repo.deleteHeritagePassportStamp(seed.stampId)
                                        } else {
                                            repo.upsertHeritagePassportStamp(seed.stampId, seed.titleEn, seed.badge, "Visited ${seed.titleEn}")
                                        }
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = if (isEarned) Icons.Default.Verified else Icons.Default.EmojiEvents,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isEarned) "Synced ✓" else "Claim", fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    // Cloud Travel Journal Section
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Cloud Travel Journal", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
            OutlinedTextField(
                value = noteTitle,
                onValueChange = { noteTitle = it },
                label = { Text("Memory Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = noteLocation,
                onValueChange = { noteLocation = it },
                label = { Text("Balasore Place") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Your Travel Story") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    isSavingJournal = true
                    scope.launch {
                        val res = repo.saveCloudTravelJournalEntry(
                            title = noteTitle,
                            locationName = noteLocation,
                            category = "Heritage",
                            notes = noteText,
                            moodTag = "Inspired",
                            rating = 5
                        )
                        isSavingJournal = false
                        res.onSuccess {
                            noteTitle = ""
                            noteText = ""
                            Toast.makeText(context, "Journal memory saved to Firestore!", Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            Toast.makeText(context, it.localizedMessage ?: "Failed to save note", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                enabled = !isSavingJournal && noteTitle.isNotBlank() && noteText.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("cloud_journal_save_btn")
            ) {
                Text(if (isSavingJournal) "Saving..." else "Save Memory to Cloud")
            }
        }
    }

    when (val jState = journalState) {
        is CloudUiState.Loading -> CircularProgressIndicator()
        is CloudUiState.Error -> Text(jState.message, color = MaterialTheme.colorScheme.error, fontSize = 12.5.sp)
        is CloudUiState.Success -> {
            jState.data.forEach { entry ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(entry.title, fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp)
                            Text("${entry.locationName} • ${entry.moodTag}", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.primary)
                            Text(entry.notes, fontSize = 12.5.sp)
                        }
                        IconButton(
                            onClick = { scope.launch { repo.deleteCloudTravelJournalEntry(entry.id) } },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Journal Entry", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
