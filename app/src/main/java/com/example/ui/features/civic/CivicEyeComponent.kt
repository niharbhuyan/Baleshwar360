package com.example.ui.features.civic

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.window.Dialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.core.R
import com.example.data.firebase.FirebaseAuthManager
import com.example.data.local.CivicReportEntity
import com.example.data.model.AppLanguage
import com.example.data.model.FirestoreUserReport
import com.example.ui.viewmodel.CivicEyeSubmitStatus
import com.example.util.BalasoreHapticHelper
import com.example.util.ShareHelper
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Civic Eye Component: Allows citizens of Balasore to capture camera photos and live GPS
 * coordinates for infrastructure issues (potholes, drainage issues, etc.) and persist them
 * directly to Firebase Firestore (gated by Google Sign-In) with local Room DB fallback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CivicEyeComponent(
    language: AppLanguage = AppLanguage.ENGLISH,
    myReports: List<CivicReportEntity> = emptyList(),
    firestoreReports: List<FirestoreUserReport> = emptyList(),
    isFirestoreLoading: Boolean = false,
    submitStatus: CivicEyeSubmitStatus = CivicEyeSubmitStatus.Idle,
    onClearSubmitStatus: () -> Unit = {},
    onRefreshFirestore: () -> Unit = {},
    onSubmitReport: (
        title: String,
        category: String,
        wardLocation: String,
        description: String,
        urgency: String,
        hasPhoto: Boolean,
        photoUri: String?,
        photoBase64: String?,
        latitude: Double?,
        longitude: Double?,
        geoAddress: String?,
        userId: String,
        userName: String
    ) -> Unit,
    onAdvanceStatus: (String) -> Unit = {},
    onDeleteReport: (String) -> Unit = {},
    onUpvoteReport: (String) -> Unit = {},
    onQueueReportOffline: ((
        title: String,
        category: String,
        wardLocation: String,
        description: String,
        urgency: String,
        hasPhoto: Boolean,
        photoUri: String?
    ) -> Unit)? = null,
    onFlushSyncQueue: (() -> Int)? = null,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA

    var selectedTabIndex by remember { mutableIntStateOf(0) } // 0: Submit Report, 1: Live Feed (List View), 2: Map Pins
    var reportCategory by remember { mutableStateOf("Potholes") }
    var issueTitle by remember { mutableStateOf("") }
    var selectedWard by remember { mutableStateOf("Ward 14 - OT Road / Phandi Chhak") }
    var issueDescription by remember { mutableStateOf("") }
    var selectedUrgency by remember { mutableStateOf("HIGH") }
    var attachedPhotoUris by remember { mutableStateOf<List<String>>(emptyList()) }
    var attachedPhotoBitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var attachedPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var isEncodingPhoto by remember { mutableStateOf(false) }
    var queueWhenOnlineMode by remember { mutableStateOf(false) }

    // Firebase Auth live session state (Google Sign-In required for Firestore writes)
    var firebaseUser by remember {
        mutableStateOf<FirebaseUser?>(
            runCatching {
                if (FirebaseApp.getApps(context).isNotEmpty()) FirebaseAuth.getInstance().currentUser else null
            }.getOrNull()
        )
    }
    var isSigningInWithGoogle by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val auth = runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) FirebaseAuth.getInstance() else null
        }.getOrNull()
        val listener = FirebaseAuth.AuthStateListener { fa ->
            firebaseUser = fa.currentUser
        }
        auth?.addAuthStateListener(listener)
        onDispose {
            auth?.removeAuthStateListener(listener)
        }
    }

    // Real device GPS telemetry state
    var gpsFix by remember { mutableStateOf<CivicGpsFix?>(null) }
    var isAcquiringGps by remember { mutableStateOf(false) }
    var locationPermissionDenied by remember { mutableStateOf(false) }

    val fetchLiveGps: () -> Unit = {
        coroutineScope.launch {
            isAcquiringGps = true
            locationPermissionDenied = false
            val fix = CivicEyeMediaAndLocationHelper.acquireUserLocation(context)
            gpsFix = fix
            isAcquiringGps = false
            if (fix == null) {
                Toast.makeText(
                    context,
                    if (isOdia) "GPS ସିଗନାଲ୍ ମିଳିଲା ନାହିଁ, ଦୟାକରି ପୁନଃ ଚେଷ୍ଟା କରନ୍ତୁ" else "Unable to obtain GPS fix. Ensure Location Services are on and retry.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            locationPermissionDenied = false
            fetchLiveGps()
        } else {
            locationPermissionDenied = true
            Toast.makeText(
                context,
                if (isOdia) "ସ୍ଥାନ ଅନୁମତି ନାକଚ ହୋଇଛି" else "Location permission denied. Enable it to attach live coordinates.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val requestLocationAndAcquire: () -> Unit = {
        BalasoreHapticHelper.vibrateButtonClick(context)
        if (CivicEyeMediaAndLocationHelper.hasLocationPermission(context)) {
            fetchLiveGps()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(Unit) {
        if (CivicEyeMediaAndLocationHelper.hasLocationPermission(context) && gpsFix == null) {
            fetchLiveGps()
        }
    }

    // Reset form inputs once Firestore or offline save completes
    LaunchedEffect(submitStatus) {
        if (submitStatus is CivicEyeSubmitStatus.SyncedToFirestore ||
            submitStatus is CivicEyeSubmitStatus.SavedOffline
        ) {
            issueTitle = ""
            issueDescription = ""
            attachedPhotoBitmaps = emptyList()
            attachedPhotoUris = emptyList()
            attachedPhotoBase64 = null
        }
    }

    // Search, Sort & Filter in Feed
    var searchQuery by remember { mutableStateOf("") }
    var feedStatusFilter by remember { mutableStateOf("ALL") }
    var feedCategoryFilter by remember { mutableStateOf("ALL") }
    var feedUrgencyFilter by remember { mutableStateOf("ALL") }
    var feedSortOrder by remember { mutableStateOf(CivicReportSortOrder.NEWEST) }
    var showFeedFilterSheet by remember { mutableStateOf(false) }
    var focusedMapReportId by remember { mutableStateOf<String?>(null) }

    val queuedSyncReports = remember(myReports) {
        myReports.filter { it.isQueuedForSync }
    }

    // Combined Room + Firestore Reports across all tabs
    val allCombinedReports = remember(myReports, firestoreReports) {
        val firestoreAsEntities = firestoreReports.map { f ->
            val mergedPhotos = CivicPhotoCodec.mergePhotoSources(f.photoBase64, f.photoUrl)
            val resolvedPhoto = CivicPhotoCodec.encodePhotos(mergedPhotos)
            CivicReportEntity(
                id = f.id,
                title = f.title,
                category = normalizeCivicEyeCategory(f.category),
                wardLocation = f.wardLocation,
                description = f.description,
                status = when (f.status.uppercase()) {
                    "RESOLVED" -> "RESOLVED"
                    "IN_PROGRESS" -> "IN_PROGRESS"
                    else -> "PENDING"
                },
                urgency = f.urgency,
                assignedDepartment = "Balasore Municipality Grievance Cell",
                reportedTimestamp = f.reportedTimestamp,
                lastUpdatedTimestamp = f.lastUpdatedTimestamp,
                hasPhotoAttached = mergedPhotos.isNotEmpty(),
                photoUri = resolvedPhoto,
                latitude = f.latitude,
                longitude = f.longitude,
                geoAddress = f.geoAddress ?: f.wardLocation,
                resolutionNotes = f.resolutionNotes ?: "Filed via Civic Eye."
            )
        }
        (firestoreAsEntities + myReports).distinctBy { it.id }.sortedByDescending { it.reportedTimestamp }
    }

    // Localities & Wards in Balasore
    val wardList = remember {
        listOf(
            "Ward 14 - OT Road / Phandi Chhak",
            "Ward 12 - Cinema Chhak",
            "Ward 4 - Sahadevkhunta Bus Stand",
            "Ward 1 - Azimabad / FM University",
            "Ward 7 - Motiganj Market",
            "Ward 9 - Station Bazaar",
            "Ward 18 - Sovarampur",
            "Ward 21 - Proof Road / Chandipur Link",
            "Chandipur Coastal Beach Road",
            "Remuna Golei / Khirachora Temple Area",
            "Soro Municipality Main Road",
            "Jaleswar Town Market",
            "Nilagiri Sub-division / College Road"
        )
    }

    // Camera & Multi-Photo Picker Evidence Launchers (FileProvider TakePicture + PickMultipleVisualMedia)
    // Persisted via rememberSaveable so captured photos survive rotation/process recreation while Camera is open
    var pendingCameraPhotoUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var cameraPermissionDeniedMessage by remember { mutableStateOf<String?>(null) }
    var showFullPhotoPreview by remember { mutableStateOf(false) }

    val reencodeAttachedPhotos: (List<Bitmap>) -> Unit = { bitmaps ->
        coroutineScope.launch {
            isEncodingPhoto = true
            attachedPhotoBase64 = CivicEyeMediaAndLocationHelper.encodeBitmapsForFirestore(bitmaps)
            isEncodingPhoto = false
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = CivicPhotoCodec.MAX_PHOTOS)
    ) { uris ->
        if (uris.isNotEmpty()) {
            cameraPermissionDeniedMessage = null
            val remainingSlots = (CivicPhotoCodec.MAX_PHOTOS - attachedPhotoUris.size).coerceAtLeast(0)
            val chosen = uris.take(remainingSlots)
            if (chosen.isEmpty()) {
                Toast.makeText(
                    context,
                    if (isOdia) "ସର୍ବାଧିକ ${CivicPhotoCodec.MAX_PHOTOS} ଫଟୋ ଯୋଡ଼ାଯାଇପାରିବ" else "Maximum ${CivicPhotoCodec.MAX_PHOTOS} photos attached",
                    Toast.LENGTH_SHORT
                ).show()
                return@rememberLauncherForActivityResult
            }
            coroutineScope.launch {
                isEncodingPhoto = true
                val newUris = attachedPhotoUris.toMutableList()
                val newBitmaps = attachedPhotoBitmaps.toMutableList()
                for (uri in chosen) {
                    val uriStr = uri.toString()
                    if (uriStr !in newUris && newUris.size < CivicPhotoCodec.MAX_PHOTOS) {
                        val bmp = CivicEyeMediaAndLocationHelper.decodeSampledBitmap(context, uri = uri)
                        newUris.add(uriStr)
                        if (bmp != null) {
                            newBitmaps.add(bmp)
                        }
                    }
                }
                attachedPhotoUris = newUris
                attachedPhotoBitmaps = newBitmaps
                attachedPhotoBase64 = CivicEyeMediaAndLocationHelper.encodeBitmapsForFirestore(newBitmaps)
                isEncodingPhoto = false
            }
        }
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val capturedUri = pendingCameraPhotoUriString?.let { Uri.parse(it) }
        val capturedFile = pendingCameraPhotoPath?.let { File(it) }
        if (saved && capturedUri != null) {
            cameraPermissionDeniedMessage = null
            val uriStr = capturedUri.toString()
            coroutineScope.launch {
                isEncodingPhoto = true
                val bmp = CivicEyeMediaAndLocationHelper.decodeSampledBitmap(
                    context = context,
                    file = capturedFile,
                    uri = capturedUri
                )
                val nextUris = (attachedPhotoUris + uriStr).distinct().take(CivicPhotoCodec.MAX_PHOTOS)
                val nextBitmaps = if (bmp != null) {
                    (attachedPhotoBitmaps + bmp).take(CivicPhotoCodec.MAX_PHOTOS)
                } else {
                    attachedPhotoBitmaps
                }
                attachedPhotoUris = nextUris
                attachedPhotoBitmaps = nextBitmaps
                attachedPhotoBase64 = CivicEyeMediaAndLocationHelper.encodeBitmapsForFirestore(nextBitmaps)
                isEncodingPhoto = false
            }
            Toast.makeText(
                context,
                if (isOdia) "ଫଟୋ ସଂଲଗ୍ନ ହୋଇଛି!" else "Photo captured and added to report gallery!",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            runCatching { capturedFile?.delete() }
        }
        pendingCameraPhotoUriString = null
        pendingCameraPhotoPath = null
    }

    val launchCameraCapture: () -> Unit = {
        val output = CivicEyeMediaAndLocationHelper.createDurableCameraPhotoOutput(context)
        if (output != null) {
            pendingCameraPhotoPath = output.first.absolutePath
            pendingCameraPhotoUriString = output.second.toString()
            val launched = runCatching {
                cameraCaptureLauncher.launch(output.second)
            }.isSuccess
            if (!launched) {
                runCatching { output.first.delete() }
                pendingCameraPhotoPath = null
                pendingCameraPhotoUriString = null
                Toast.makeText(
                    context,
                    context.getString(R.string.civic_eye_camera_unavailable),
                    Toast.LENGTH_LONG
                ).show()
            }
        } else {
            Toast.makeText(
                context,
                if (isOdia) "କ୍ୟାମେରା ଫାଇଲ୍ ପ୍ରସ୍ତୁତ ହୋଇପାରିଲା ନାହିଁ" else "Could not prepare camera capture file.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraPermissionDeniedMessage = null
            launchCameraCapture()
        } else {
            cameraPermissionDeniedMessage = if (isOdia) {
                "କ୍ୟାମେରା ଅନୁମତି ନାକଚ ହୋଇଛି। ଆପଣ ଗ୍ୟାଲେରୀରୁ ଫଟୋ ବାଛିପାରିବେ କିମ୍ବା ସେଟିଂସରେ କ୍ୟାମେରା ଅନ୍ କରନ୍ତୁ।"
            } else {
                "Camera permission denied. Enable camera access in Settings or choose a photo from gallery."
            }
            Toast.makeText(
                context,
                if (isOdia) "କ୍ୟାମେରା ଅନୁମତି ଆବଶ୍ୟକ" else "Camera permission is required to take a photo",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val requestCameraAndCapture: () -> Unit = {
        BalasoreHapticHelper.vibrateButtonClick(context)
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("civic_eye_component")
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
        // TOP HEADER
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF0284C7), Color(0xFF0369A1))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = "Civic Eye",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isOdia) "ନାଗରିକ ଦୃଷ୍ଟି (Civic Eye)" else "Civic Eye",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 18.sp
                                    )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = Color(0xFFDCFCE7),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "ROOM DB • SYNC QUEUE",
                                        color = Color(0xFF15803D),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (isOdia) "ଖାଲ-ଖମା, ଷ୍ଟ୍ରିଟ୍ ଲାଇଟ୍ ଓ ଜଳ ଯୋଗାଣ ସମସ୍ୟା • Room DB ସିଙ୍କ୍" else "Potholes, lighting & water supply • Room DB sync-when-online queue",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.5.sp
                                )
                            )
                        }
                    }

                    if (onClose != null) {
                        IconButton(
                            onClick = {
                                BalasoreHapticHelper.vibrateButtonClick(context)
                                onClose()
                            },
                            modifier = Modifier.testTag("civic_eye_close_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // PRIMARY NAVIGATION TABS
                PrimaryTabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Tab(
                        selected = selectedTabIndex == 0,
                        onClick = {
                            BalasoreHapticHelper.vibrateButtonClick(context)
                            selectedTabIndex = 0
                        },
                        text = {
                            Text(
                                text = if (isOdia) "ସମସ୍ୟା ଦାଖଲ" else "Submit Report",
                                fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        icon = { Icon(Icons.Default.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("civic_eye_tab_submit")
                    )

                    Tab(
                        selected = selectedTabIndex == 1,
                        onClick = {
                            BalasoreHapticHelper.vibrateButtonClick(context)
                            selectedTabIndex = 1
                            onRefreshFirestore()
                        },
                        text = {
                            Text(
                                text = if (isOdia) "ଫିଡ୍ (${allCombinedReports.size})" else "Live Feed (${allCombinedReports.size})",
                                fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        icon = { Icon(Icons.Default.CloudQueue, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("civic_eye_tab_feed")
                    )

                    Tab(
                        selected = selectedTabIndex == 2,
                        onClick = {
                            BalasoreHapticHelper.vibrateButtonClick(context)
                            selectedTabIndex = 2
                            onRefreshFirestore()
                        },
                        text = {
                            Text(
                                text = if (isOdia) "ମାନଚିତ୍ର ପିନ୍" else "Map Pins",
                                fontWeight = if (selectedTabIndex == 2) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        icon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("civic_eye_tab_map")
                    )
                }
            }
        }

        // CONTENT SECTION
        if (selectedTabIndex == 0) {
            // SUBMIT FORM TAB
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(top = 14.dp, bottom = 32.dp)
            ) {
                // HONEST SUBMISSION RESULT BANNER (Firestore Synced / Offline Queued / Error)
                if (submitStatus !is CivicEyeSubmitStatus.Idle && submitStatus !is CivicEyeSubmitStatus.Submitting) {
                    item {
                        CivicEyeSubmitStatusBanner(
                            status = submitStatus,
                            isOdia = isOdia,
                            onViewFeed = {
                                selectedTabIndex = 1
                                onClearSubmitStatus()
                                onRefreshFirestore()
                            },
                            onDismiss = onClearSubmitStatus,
                            onViewOnMap = { reportId ->
                                focusedMapReportId = reportId
                                selectedTabIndex = 2
                                onClearSubmitStatus()
                                onRefreshFirestore()
                            }
                        )
                    }
                }

                // GOOGLE SIGN-IN AUTH GATE FOR FIRESTORE PERSISTENCE
                item {
                    CivicEyeAuthGateCard(
                        firebaseUser = firebaseUser,
                        isSigningIn = isSigningInWithGoogle,
                        onSignInClick = {
                            BalasoreHapticHelper.vibrateButtonClick(context)
                            coroutineScope.launch {
                                isSigningInWithGoogle = true
                                val authManager = FirebaseAuthManager(context)
                                val result = authManager.signInWithGoogle(context)
                                isSigningInWithGoogle = false
                                result.onSuccess { user ->
                                    firebaseUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
                                    onClearSubmitStatus()
                                    Toast.makeText(
                                        context,
                                        "Signed in as ${user.fullName}. Ready to save to Firestore!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "Google Sign-In failed.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    )
                }

                // 0. ROOM DB & SYNC-WHEN-ONLINE QUEUE CONTROL CARD
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (queueWhenOnlineMode) Color(0xFFFFFBEB) else Color(0xFFF0F9FF),
                        border = BorderStroke(
                            1.dp,
                            if (queueWhenOnlineMode) Color(0xFFF59E0B) else Color(0xFF38BDF8)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("civic_eye_sync_queue_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (queueWhenOnlineMode) Icons.Default.CloudQueue else Icons.Default.Storage,
                                        contentDescription = "Room Database Queue",
                                        tint = if (queueWhenOnlineMode) Color(0xFFD97706) else Color(0xFF0284C7),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = if (isOdia) {
                                                "Room DB 'Sync-When-Online' କ୍ୟୁ (${queuedSyncReports.size} ବକେୟା)"
                                            } else {
                                                "Room DB Sync-When-Online Queue (${queuedSyncReports.size} Queued)"
                                            },
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.5.sp,
                                            color = Color(0xFF0F172A)
                                        )
                                        Text(
                                            text = if (queueWhenOnlineMode) {
                                                "Offline Queue Active: Reports & photos save to Room SQLite and sync when online"
                                            } else {
                                                "${myReports.size} reports stored in Room DB • Toggle to queue offline before syncing"
                                            },
                                            fontSize = 11.sp,
                                            color = Color(0xFF475569)
                                        )
                                    }
                                }
                                Switch(
                                    checked = queueWhenOnlineMode,
                                    onCheckedChange = { queueWhenOnlineMode = it },
                                    modifier = Modifier.testTag("civic_eye_offline_queue_switch")
                                )
                            }

                            if (queuedSyncReports.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "⏳ ${queuedSyncReports.size} report(s) waiting in Room 'sync-when-online' queue",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFB45309),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            BalasoreHapticHelper.vibrateSuccess(context)
                                            val count = onFlushSyncQueue?.invoke() ?: queuedSyncReports.size
                                            onRefreshFirestore()
                                            Toast.makeText(
                                                context,
                                                "Synced $count queued Room DB report(s) to cloud!",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("civic_eye_sync_queue_now_btn")
                                    ) {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Sync Queue Now", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // 1. INCIDENT CATEGORY DROPDOWN MENU (STORED IN FIRESTORE)
                item {
                    CivicEyeCategoryDropdown(
                        selectedCategory = reportCategory,
                        onCategorySelected = { reportCategory = it },
                        language = language
                    )
                }

                // 2. QUICK SMART PROMPTS
                item {
                    Text(
                        text = if (isOdia) "ଦ୍ରୁତ ଉଦାହରଣ (Quick Fill)" else "Quick Suggestion Prompts",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val prompts = listOf(
                            "Deep pothole cluster on OT Road" to ("Pothole" to "Deep crater on OT Road causing two-wheelers to skid during monsoon."),
                            "Heavy waterlogging near Cinema Chhak" to ("Drainage" to "Monsoon runoff overflowing drain onto storefronts and blocking road."),
                            "Uncollected garbage Nuabazar Mandi" to ("Garbage" to "Solid waste spillover blocking pedestrian passage."),
                            "Streetlights dark near FM College" to ("Street Light" to "Streetlights not turning on for last 3 nights."),
                            "Pipeline water leak near Phandi Chhak" to ("Water Supply" to "Main WATCO pipeline leaking potable water onto road.")
                        )
                        prompts.forEach { (label, details) ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .clickable {
                                        BalasoreHapticHelper.vibrateButtonClick(context)
                                        issueTitle = label
                                        reportCategory = details.first
                                        issueDescription = details.second
                                    }
                            ) {
                                Text(
                                    text = "✍️ $label",
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // 3. TITLE INPUT
                item {
                    OutlinedTextField(
                        value = issueTitle,
                        onValueChange = { issueTitle = it },
                        label = { Text(if (isOdia) "ସମସ୍ୟାର ଶୀର୍ଷକ" else "Issue Headline / Title *") },
                        placeholder = { Text("e.g. Deep crater pothole near Phandi Chhak") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("civic_eye_input_title"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }

                // 4. WARD & LOCALITY PICKER
                item {
                    var expanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedWard,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(if (isOdia) "ୱାର୍ଡ୍ / ସ୍ଥାନ ଚୟନ" else "Ward / Locality in Balasore *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                                .testTag("civic_eye_input_ward"),
                            shape = RoundedCornerShape(12.dp)
                        )
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            wardList.forEach { ward ->
                                DropdownMenuItem(
                                    text = { Text(ward, fontSize = 13.sp) },
                                    onClick = {
                                        selectedWard = ward
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // 5. DESCRIPTION TEXT FIELD WITH VOICE-TO-TEXT INPUT
                item {
                    CivicEyeVoiceDescriptionField(
                        value = issueDescription,
                        onValueChange = { issueDescription = it },
                        language = language
                    )
                }

                // 6. URGENCY LEVEL
                item {
                    Text(
                        text = if (isOdia) "ଜରୁରୀ ସ୍ତର (Urgency Level)" else "Urgency Level",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val urgencies = listOf(
                            "LOW" to ("🟢 Low" to Color(0xFF16A34A)),
                            "MEDIUM" to ("🟡 Medium" to Color(0xFFD97706)),
                            "HIGH" to ("🟠 High" to Color(0xFFEA580C)),
                            "EMERGENCY" to ("🔴 Emergency" to Color(0xFFDC2626))
                        )
                        urgencies.forEach { (level, pair) ->
                            val isSelected = selectedUrgency == level
                            val (label, color) = pair
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) color.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) color else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        BalasoreHapticHelper.vibrateButtonClick(context)
                                        selectedUrgency = level
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) color else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // 7. REAL DEVICE GPS COORDINATES TILE
                item {
                    CivicEyeLiveGpsCard(
                        gpsFix = gpsFix,
                        isAcquiringGps = isAcquiringGps,
                        locationPermissionDenied = locationPermissionDenied,
                        onCaptureGps = requestLocationAndAcquire
                    )
                }

                // 8. MULTI-PHOTO CAMERA & GALLERY EVIDENCE CAPTURE (Up to 4 Photos)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isOdia) "ଫଟୋ ଅପଲୋଡ୍ (ସର୍ବାଧିକ ୪ ଫଟୋ)" else stringResource(R.string.civic_eye_photo_upload_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (isOdia) "ଖାଲଖମା, ଆବର୍ଜନା କିମ୍ବା ନାଳ ସମସ୍ୟାର ଏକାଧିକ ଫଟୋ କ୍ୟାମେରା କିମ୍ବା ଗ୍ୟାଲେରୀରୁ ଯୋଡ଼ନ୍ତୁ" else stringResource(R.string.civic_eye_multi_photo_hint),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (attachedPhotoUris.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFDCFCE7)
                            ) {
                                Text(
                                    text = "${attachedPhotoUris.size} / ${CivicPhotoCodec.MAX_PHOTOS} Photos",
                                    color = Color(0xFF15803D),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    if (!cameraPermissionDeniedMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .testTag("civic_eye_camera_permission_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = cameraPermissionDeniedMessage ?: "",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        val settingsIntent = Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.fromParts("package", context.packageName, null)
                                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                        runCatching { context.startActivity(settingsIntent) }
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("civic_eye_open_camera_settings_btn")
                                ) {
                                    Text(
                                        text = stringResource(R.string.civic_eye_camera_open_settings),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    if (attachedPhotoUris.isNotEmpty()) {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("civic_eye_attached_photo_card")
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                CivicReportPhotoGallery(
                                    photos = attachedPhotoUris,
                                    reportId = "draft_preview",
                                    reportTitle = issueTitle.ifBlank { stringResource(R.string.civic_eye_camera_preview_title) },
                                    wardLocation = selectedWard,
                                    height = 176.dp
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // Individual photo thumbnail strip with per-photo delete button
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("civic_eye_attached_photo_strip")
                                ) {
                                    items(attachedPhotoUris.size) { index ->
                                        val uriStr = attachedPhotoUris[index]
                                        val bmp = attachedPhotoBitmaps.getOrNull(index)
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outlineVariant,
                                                    RoundedCornerShape(10.dp)
                                                )
                                        ) {
                                            if (bmp != null) {
                                                androidx.compose.foundation.Image(
                                                    bitmap = bmp.asImageBitmap(),
                                                    contentDescription = "Attached photo ${index + 1}",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                AsyncImage(
                                                    model = uriStr,
                                                    contentDescription = "Attached photo ${index + 1}",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.72f),
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(3.dp)
                                                    .size(22.dp)
                                                    .clickable {
                                                        BalasoreHapticHelper.vibrateButtonClick(context)
                                                        val nextUris = attachedPhotoUris.filterIndexed { i, _ -> i != index }
                                                        val nextBmps = attachedPhotoBitmaps.filterIndexed { i, _ -> i != index }
                                                        attachedPhotoUris = nextUris
                                                        attachedPhotoBitmaps = nextBmps
                                                        if (nextBmps.isEmpty()) {
                                                            attachedPhotoBase64 = null
                                                        } else {
                                                            reencodeAttachedPhotos(nextBmps)
                                                        }
                                                    }
                                                    .testTag("civic_eye_remove_photo_btn_$index")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Remove photo ${index + 1}",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (attachedPhotoUris.size < CivicPhotoCodec.MAX_PHOTOS) {
                                        OutlinedButton(
                                            onClick = requestCameraAndCapture,
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("civic_eye_add_camera_photo_btn"),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Default.CameraAlt, contentDescription = "Add camera photo", modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (isOdia) "+ କ୍ୟାମେରା" else "+ Camera", fontSize = 12.sp)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                BalasoreHapticHelper.vibrateButtonClick(context)
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("civic_eye_add_gallery_photo_btn"),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Add gallery photos", modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (isOdia) "+ ଗ୍ୟାଲେରୀ" else "+ Gallery", fontSize = 12.sp)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            BalasoreHapticHelper.vibrateButtonClick(context)
                                            attachedPhotoBitmaps = emptyList()
                                            attachedPhotoUris = emptyList()
                                            attachedPhotoBase64 = null
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("civic_eye_clear_photo_btn"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Clear all photos", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = requestCameraAndCapture,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("civic_eye_camera_btn"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = "Take Photo with Camera", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isOdia) "କ୍ୟାମେରା ଫଟୋ" else "Take Photo", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = {
                                    BalasoreHapticHelper.vibrateButtonClick(context)
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("civic_eye_gallery_btn"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Image, contentDescription = "Choose Photos from Gallery", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isOdia) "ଫଟୋ ବାଛନ୍ତୁ" else "Choose Photos", fontSize = 12.5.sp)
                            }
                        }
                    }
                }

                // 9. SUBMIT BUTTON (SUPPORTS DIRECT FIRESTORE SYNC OR ROOM 'SYNC-WHEN-ONLINE' QUEUE)
                item {
                    val isCurrentlySubmitting = submitStatus is CivicEyeSubmitStatus.Submitting
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            if (issueTitle.isBlank()) {
                                Toast.makeText(
                                    context,
                                    if (isOdia) "ଦୟାକରି ଶୀର୍ଷକ ଲେଖନ୍ତୁ" else "Please enter a title for the issue",
                                    Toast.LENGTH_SHORT
                                ).show()
                                return@Button
                            }
                            if (!queueWhenOnlineMode && firebaseUser == null) {
                                Toast.makeText(
                                    context,
                                    "Please tap 'Sign in with Google' above to save incidents to Firestore.",
                                    Toast.LENGTH_LONG
                                ).show()
                                return@Button
                            }
                            BalasoreHapticHelper.vibrateButtonClick(context)
                            val encodedPhotoUris = CivicPhotoCodec.encodePhotos(attachedPhotoUris)
                            val hasPhoto = attachedPhotoUris.isNotEmpty() || attachedPhotoBitmaps.isNotEmpty() || !attachedPhotoBase64.isNullOrBlank()
                            val activeFix = gpsFix

                            if (queueWhenOnlineMode && onQueueReportOffline != null) {
                                onQueueReportOffline(
                                    issueTitle,
                                    reportCategory,
                                    selectedWard,
                                    issueDescription.ifBlank { "Reported via Civic Eye (Queued for Sync-When-Online)" },
                                    selectedUrgency,
                                    hasPhoto,
                                    attachedPhotoBase64 ?: encodedPhotoUris
                                )
                            } else {
                                onSubmitReport(
                                    issueTitle,
                                    reportCategory,
                                    selectedWard,
                                    issueDescription.ifBlank { "Reported via Civic Eye" },
                                    selectedUrgency,
                                    hasPhoto,
                                    encodedPhotoUris,
                                    attachedPhotoBase64,
                                    activeFix?.latitude,
                                    activeFix?.longitude,
                                    activeFix?.geoAddress ?: selectedWard,
                                    firebaseUser?.uid.orEmpty(),
                                    firebaseUser?.displayName ?: firebaseUser?.email ?: "Baleswari Citizen"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("civic_eye_submit_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (queueWhenOnlineMode) Color(0xFFD97706) else Color(0xFF0284C7)
                        ),
                        enabled = !isCurrentlySubmitting && !isEncodingPhoto
                    ) {
                        if (isCurrentlySubmitting || isEncodingPhoto) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isEncodingPhoto) "Preparing Photo…" else "Saving to Firestore…",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        } else {
                            Icon(
                                imageVector = if (queueWhenOnlineMode) Icons.Default.CloudQueue else Icons.Default.CloudUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (queueWhenOnlineMode) {
                                    if (isOdia) "Room DB 'Sync-When-Online' କ୍ୟୁରେ ସେଭ୍ କରନ୍ତୁ" else "Save to Room DB (Sync-When-Online Queue)"
                                } else {
                                    if (isOdia) "Firestore ରେ ଦାଖଲ କରନ୍ତୁ" else stringResource(R.string.civic_eye_submit_firestore_cta)
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        } else if (selectedTabIndex == 1) {
            // LIVE FEED TAB
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(10.dp))

                // SEARCH & CLOUD SYNC BAR
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search pothole, street light, drainage...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("civic_eye_feed_search"),
                        shape = RoundedCornerShape(10.dp),
                        singleLine = true
                    )

                    CivicSortDropdownButton(
                        selectedSort = feedSortOrder,
                        onSortSelected = {
                            BalasoreHapticHelper.vibrateButtonClick(context)
                            feedSortOrder = it
                        },
                        language = language
                    )

                    // Quick Switch to Map Pin View
                    Surface(
                        color = Color(0xFF0284C7).copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.35f)),
                        modifier = Modifier
                            .height(50.dp)
                            .clickable {
                                BalasoreHapticHelper.vibrateButtonClick(context)
                                selectedTabIndex = 2
                            }
                            .testTag("civic_eye_switch_to_map_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Place, contentDescription = "Map Pins", tint = Color(0xFF0284C7), modifier = Modifier.size(18.dp))
                            Text(if (isOdia) "ମାନଚିତ୍ର" else "Map", color = Color(0xFF0284C7), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Filter Bottom Sheet button
                    val hasActiveFeedFilters = feedCategoryFilter != "ALL" || feedStatusFilter != "ALL" || feedUrgencyFilter != "ALL"
                    Surface(
                        color = if (hasActiveFeedFilters) Color(0xFF0284C7) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (hasActiveFeedFilters) Color(0xFF0284C7) else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .size(50.dp)
                            .clickable {
                                BalasoreHapticHelper.vibrateButtonClick(context)
                                showFeedFilterSheet = !showFeedFilterSheet
                            }
                            .testTag("civic_eye_feed_filter_sheet_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = "Filters",
                                tint = if (hasActiveFeedFilters) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            BalasoreHapticHelper.vibrateButtonClick(context)
                            onRefreshFirestore()
                        },
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("civic_eye_refresh_feed_btn")
                    ) {
                        if (isFirestoreLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = "Sync", modifier = Modifier.size(20.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Quick Keyword Search Chips ('pothole', 'street light', 'drainage', etc.)
                CivicKeywordQuickChips(
                    currentQuery = searchQuery,
                    onKeywordSelected = { kw ->
                        BalasoreHapticHelper.vibrateButtonClick(context)
                        searchQuery = kw
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))

                // ROOM DB SYNC-WHEN-ONLINE QUEUE BAR IN LIST VIEW
                if (queuedSyncReports.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("civic_feed_sync_queue_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudQueue,
                                    contentDescription = "Sync Queue",
                                    tint = Color(0xFFD97706),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isOdia) {
                                        "${queuedSyncReports.size} ରିପୋର୍ଟ Room DB 'Sync-When-Online' କ୍ୟୁରେ ଅଛି"
                                    } else {
                                        "${queuedSyncReports.size} report(s) in Room DB 'Sync-When-Online' queue"
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF92400E)
                                )
                            }
                            TextButton(
                                onClick = {
                                    BalasoreHapticHelper.vibrateSuccess(context)
                                    val count = onFlushSyncQueue?.invoke() ?: queuedSyncReports.size
                                    onRefreshFirestore()
                                    Toast.makeText(
                                        context,
                                        "Synced $count queued report(s) from Room DB!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("civic_feed_sync_now_btn")
                            ) {
                                Text("Sync Now →", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0284C7))
                            }
                        }
                    }
                }

                // CATEGORY FILTER CHIPS FOR LIST VIEW ('Potholes', 'Lighting', 'Water Supply', 'Waterlogging', 'Waste')
                val potholeCount = remember(allCombinedReports) { allCombinedReports.count { it.matchesCategoryFilter("POTHOLE") } }
                val lightingCount = remember(allCombinedReports) { allCombinedReports.count { it.matchesCategoryFilter("LIGHTING") } }
                val waterSupplyCount = remember(allCombinedReports) { allCombinedReports.count { it.matchesCategoryFilter("WATER_SUPPLY") } }
                val waterloggingCount = remember(allCombinedReports) { allCombinedReports.count { it.matchesCategoryFilter("WATERLOGGING") } }
                val wasteCount = remember(allCombinedReports) { allCombinedReports.count { it.matchesCategoryFilter("WASTE") } }

                val feedCategories = listOf(
                    "ALL" to (if (isOdia) "ସବୁ (${allCombinedReports.size})" else "All (${allCombinedReports.size})"),
                    "POTHOLE" to (if (isOdia) "🕳️ ଖାଲ-ଖମା ($potholeCount)" else "🕳️ Potholes ($potholeCount)"),
                    "LIGHTING" to (if (isOdia) "💡 ଷ୍ଟ୍ରିଟ୍ ଲାଇଟ୍ ($lightingCount)" else "💡 Lighting ($lightingCount)"),
                    "WATER_SUPPLY" to (if (isOdia) "🚰 ଜଳ ଯୋଗାଣ ($waterSupplyCount)" else "🚰 Water Supply ($waterSupplyCount)"),
                    "WATERLOGGING" to (if (isOdia) "💧 ଜଳବନ୍ଦୀ ($waterloggingCount)" else "💧 Waterlogging ($waterloggingCount)"),
                    "WASTE" to (if (isOdia) "🗑️ ଆବର୍ଜନା ($wasteCount)" else "🗑️ Waste ($wasteCount)"),
                    "ELECTRICITY" to (if (isOdia) "⚡ ବିଦ୍ୟୁତ୍" else "⚡ Electricity"),
                    "ROAD" to (if (isOdia) "🚧 ରାସ୍ତା" else "🚧 Damaged Road")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    feedCategories.forEach { (catKey, label) ->
                        val isSelected = feedCategoryFilter == catKey
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                BalasoreHapticHelper.vibrateButtonClick(context)
                                feedCategoryFilter = catKey
                            },
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.testTag("civic_feed_cat_${catKey.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // STATUS & SYNC QUEUE FILTER CHIPS
                val statusFilters = listOf("ALL", "SYNC_QUEUE", "PENDING", "IN_PROGRESS", "RESOLVED")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    statusFilters.forEach { status ->
                        val isSelected = feedStatusFilter == status
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                BalasoreHapticHelper.vibrateButtonClick(context)
                                feedStatusFilter = status
                            },
                            label = {
                                Text(
                                    text = when (status) {
                                        "SYNC_QUEUE" -> "⏳ Sync Queue (${queuedSyncReports.size})"
                                        "PENDING" -> "Pending"
                                        "IN_PROGRESS" -> "In Progress"
                                        "RESOLVED" -> "Resolved"
                                        else -> "All Status"
                                    },
                                    fontSize = 11.sp
                                )
                            },
                            modifier = Modifier.testTag("civic_feed_status_${status.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // FILTERED & SORTED LIST
                val combinedReports = remember(
                    allCombinedReports,
                    searchQuery,
                    feedStatusFilter,
                    feedCategoryFilter,
                    feedUrgencyFilter,
                    feedSortOrder
                ) {
                    val q = searchQuery.trim()
                    val filtered = allCombinedReports.filter { report ->
                        val matchesSearch = q.isBlank() ||
                                report.title.contains(q, ignoreCase = true) ||
                                report.description.contains(q, ignoreCase = true) ||
                                report.wardLocation.contains(q, ignoreCase = true) ||
                                report.category.contains(q, ignoreCase = true)

                        val matchesStatus = when (feedStatusFilter) {
                            "ALL" -> true
                            "SYNC_QUEUE" -> report.isQueuedForSync
                            "PENDING" -> report.status.equals("PENDING", ignoreCase = true) ||
                                report.status.equals("SUBMITTED", ignoreCase = true) ||
                                report.status.equals("DRAFT", ignoreCase = true)
                            else -> report.status.equals(feedStatusFilter, ignoreCase = true)
                        }

                        val matchesCategory = report.matchesCategoryFilter(feedCategoryFilter)

                        val matchesUrgency = when (feedUrgencyFilter) {
                            "ALL" -> true
                            else -> report.urgency.equals(feedUrgencyFilter, ignoreCase = true)
                        }

                        matchesSearch && matchesStatus && matchesCategory && matchesUrgency
                    }
                    sortCivicReports(filtered, feedSortOrder)
                }

                if (combinedReports.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 40.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(text = "🔍", fontSize = 42.sp)
                            Text(
                                text = if (isOdia) "କୌଣସି ରିପୋର୍ଟ ମିଳିଲା ନାହିଁ" else "No matching reports found",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Try clearing search filters or submit a new report.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = { selectedTabIndex = 0 },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Submit New Report")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
                    ) {
                        item(key = "civic_eye_status_push_card") {
                            CivicStatusPushNotificationCard(
                                reports = allCombinedReports,
                                language = language,
                                onAdvanceReportStatus = onAdvanceStatus,
                                onFocusReportOnMap = { reportId ->
                                    focusedMapReportId = reportId
                                    selectedTabIndex = 2
                                }
                            )
                        }
                        item(key = "civic_eye_status_bar_chart") {
                            CivicStatusBarChartCard(
                                reports = allCombinedReports,
                                activeStatusFilter = feedStatusFilter,
                                onSelectStatusFilter = { feedStatusFilter = it },
                                language = language
                            )
                        }
                        item(key = "civic_eye_trends_line_chart") {
                            CivicTrendsLineChartCard(
                                reports = allCombinedReports,
                                language = language
                            )
                        }
                        items(combinedReports, key = { it.id }) { report ->
                            CivicReportCardItem(
                                report = report,
                                onAdvanceStatus = { onAdvanceStatus(report.id) },
                                onDelete = { onDeleteReport(report.id) },
                                onUpvote = { onUpvoteReport(report.id) },
                                onViewOnMap = {
                                    focusedMapReportId = report.id
                                    selectedTabIndex = 2
                                }
                            )
                        }
                        item(key = "civic_eye_admob_banner") {
                            com.example.ui.components.AdMobBannerCard(
                                adUnitId = com.example.data.admob.AdMobManager.AD_UNIT_BANNER_CIVIC_EYE
                            )
                        }
                    }
                }
            }
        } else {
            // TAB 2: INTERACTIVE OSMDROID INCIDENT MAP VIEW
            CivicEyeMapPinView(
                reports = allCombinedReports,
                language = language,
                focusedReportId = focusedMapReportId,
                onFocusedReportHandled = { focusedMapReportId = null },
                onUpvoteReport = onUpvoteReport,
                onAdvanceStatus = onAdvanceStatus,
                onReportNewIssue = { selectedTabIndex = 0 },
                onRefreshReports = onRefreshFirestore,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

        // Live Feed Filter Bottom Sheet
        val feedMatchingCount = remember(allCombinedReports, feedCategoryFilter, feedStatusFilter, feedUrgencyFilter) {
            allCombinedReports.count { report ->
                val matchesCategory = report.matchesCategoryFilter(feedCategoryFilter)
                val matchesStatus = when (feedStatusFilter) {
                    "ALL" -> true
                    "SYNC_QUEUE" -> report.isQueuedForSync
                    "PENDING" -> report.status.equals("PENDING", ignoreCase = true) ||
                        report.status.equals("SUBMITTED", ignoreCase = true) ||
                        report.status.equals("DRAFT", ignoreCase = true)
                    else -> report.status.equals(feedStatusFilter, ignoreCase = true)
                }
                val matchesUrgency = when (feedUrgencyFilter) {
                    "ALL" -> true
                    else -> report.urgency.equals(feedUrgencyFilter, ignoreCase = true)
                }
                matchesCategory && matchesStatus && matchesUrgency
            }
        }

        CivicFilterBottomSheet(
            visible = showFeedFilterSheet,
            onDismiss = { showFeedFilterSheet = false },
            selectedCategory = feedCategoryFilter,
            onSelectCategory = { feedCategoryFilter = it },
            selectedStatus = feedStatusFilter,
            onSelectStatus = { feedStatusFilter = it },
            selectedUrgency = feedUrgencyFilter,
            onSelectUrgency = { feedUrgencyFilter = it },
            matchingCount = feedMatchingCount,
            onResetFilters = {
                feedCategoryFilter = "ALL"
                feedStatusFilter = "ALL"
                feedUrgencyFilter = "ALL"
            },
            language = language,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun CivicReportCardItem(
    report: CivicReportEntity,
    onAdvanceStatus: () -> Unit,
    onDelete: () -> Unit,
    onUpvote: () -> Unit,
    onViewOnMap: () -> Unit
) {
    val context = LocalContext.current
    var upvoteCount by remember(report.id) { mutableIntStateOf(report.upvotesCount) }

    val statusColor = when (report.status.uppercase()) {
        "RESOLVED" -> Color(0xFF16A34A) // Green
        "IN_PROGRESS" -> Color(0xFF0284C7) // Blue
        else -> Color(0xFFD97706) // Amber/Pending
    }

    val urgencyColor = when (report.urgency.uppercase()) {
        "CRITICAL", "EMERGENCY" -> Color(0xFFDC2626)
        "HIGH" -> Color(0xFFEA580C)
        "MEDIUM" -> Color(0xFFD97706)
        else -> Color(0xFF16A34A)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("civic_report_card_${report.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // TOP ROW: ID, Category & Urgency Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = report.id,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Surface(
                        color = urgencyColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = report.urgency,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = urgencyColor,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }

                    // ROOM DB SYNC QUEUE STATUS BADGE
                    Surface(
                        color = if (report.isQueuedForSync) Color(0xFFFEF3C7) else Color(0xFFE0F2FE),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (report.isQueuedForSync) "⏳ QUEUED FOR SYNC" else "✓ ROOM DB SYNCED",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (report.isQueuedForSync) Color(0xFFB45309) else Color(0xFF0369A1),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                // STATUS PILL
                Surface(
                    color = statusColor.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when (report.status.uppercase()) {
                                "RESOLVED" -> "RESOLVED"
                                "IN_PROGRESS" -> "IN PROGRESS"
                                else -> "PENDING"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // CATEGORY CHIP + TITLE
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            ) {
                Text(
                    text = normalizeCivicEyeCategory(report.category),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // TITLE
            Text(
                text = report.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            // REAL-TIME FIRESTORE STATUS INDICATOR (Pending -> In Progress -> Resolved)
            CivicReportStatusProgressIndicator(
                status = report.status,
                isSyncedWithFirestore = !report.isQueuedForSync
            )

            Spacer(modifier = Modifier.height(4.dp))

            // DESCRIPTION
            Text(
                text = report.description,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp
                ),
                maxLines = 3
            )

            Spacer(modifier = Modifier.height(8.dp))

            // WARD & LIVE GPS COORDINATES
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = "Incident location",
                    tint = Color(0xFFEF4444),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = report.geoAddress?.takeIf { it.isNotBlank() } ?: report.wardLocation,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                )
            }
            if (report.latitude != null && report.longitude != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = "GPS coordinates",
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = String.format(
                            Locale.US,
                            "GPS: %.5f°, %.5f°",
                            report.latitude,
                            report.longitude
                        ),
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // SWIPEABLE MULTI-PHOTO GALLERY (or single tap-to-zoom preview) IF PHOTOS ATTACHED
            val galleryPhotos = remember(report.photoUri) { report.attachedPhotos }
            if (report.hasPhotoAttached && galleryPhotos.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                CivicReportPhotoGallery(
                    photos = galleryPhotos,
                    reportId = report.id,
                    reportTitle = report.title,
                    wardLocation = report.geoAddress?.takeIf { it.isNotBlank() } ?: report.wardLocation,
                    height = 184.dp
                )
            }

            // RESOLUTION NOTES IF IN_PROGRESS OR RESOLVED
            if (!report.resolutionNotes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = report.resolutionNotes,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // BOTTOM ACTIONS: Upvote, Share, Advance Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // UPVOTE / ENDORSE
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                        modifier = Modifier.clickable {
                            BalasoreHapticHelper.vibrateButtonClick(context)
                            upvoteCount++
                            onUpvote()
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ThumbUp, contentDescription = "Upvote", tint = Color(0xFF0284C7), modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Upvote ($upvoteCount)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0284C7)
                            )
                        }
                    }

                    // VIEW ON OSMDROID MAP
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFE0F2FE),
                        border = BorderStroke(1.dp, Color(0xFF7DD3FC)),
                        modifier = Modifier
                            .clickable {
                                BalasoreHapticHelper.vibrateButtonClick(context)
                                onViewOnMap()
                            }
                            .testTag("civic_report_map_btn_${report.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Place, contentDescription = "View on Map", tint = Color(0xFF0369A1), modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Map",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0369A1)
                            )
                        }
                    }

                    // SHARE
                    IconButton(
                        onClick = {
                            BalasoreHapticHelper.vibrateButtonClick(context)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Civic Eye Alert: ${report.title} at ${report.wardLocation}. Status: ${report.status}. Track on Baleshwar 360 app.")
                            }
                            val chooser = Intent.createChooser(sendIntent, "Share Civic Eye Alert").apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(chooser)
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                    }
                }

                // ADVANCE STATUS (Municipal Progression Simulation)
                TextButton(
                    onClick = {
                        BalasoreHapticHelper.vibrateButtonClick(context)
                        onAdvanceStatus()
                    },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (report.status == "RESOLVED") "Marked Resolved ✓" else "Advance Status →",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (report.status == "RESOLVED") Color(0xFF16A34A) else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
