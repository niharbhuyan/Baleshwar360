package com.example.ui.features.transit

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TripOrigin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.R
import com.example.data.model.AppLanguage
import com.example.ui.theme.BentoAmberBg
import com.example.ui.theme.BentoAmberText
import com.example.ui.theme.BentoBlueLight
import com.example.ui.theme.BentoBlueText
import com.example.ui.theme.BentoBorder
import com.example.ui.theme.BentoCanvas
import com.example.ui.theme.BentoCardWhite
import com.example.ui.theme.BentoGreenBg
import com.example.ui.theme.BentoGreenText
import com.example.ui.theme.BentoSlate100
import com.example.ui.theme.BentoSlate400
import com.example.ui.theme.BentoSlate500
import com.example.ui.theme.BentoSlate600
import com.example.ui.theme.BentoSlate700
import com.example.ui.theme.BentoSlate900
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark

/**
 * Full-screen searchable Balasore District Hub-to-Hub Local Bus Schedule Explorer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BalasoreHubBusScheduleFullScreen(
    language: AppLanguage = AppLanguage.ENGLISH,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier,
    scheduleViewModel: BalasoreBusScheduleSearchViewModel = viewModel()
) {
    BackHandler { onClose() }
    val state by scheduleViewModel.uiState.collectAsStateWithLifecycle()
    val isOdia = language == AppLanguage.ODIA

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("balasore_hub_bus_schedule_screen"),
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = BentoCanvas,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isOdia) "ବାଲେଶ୍ୱର ବସ୍ ସମୟ ସାରଣୀ" else stringResource(R.string.bus_schedule_screen_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = BentoSlate900
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isOdia) "ପ୍ରମୁଖ ଜିଲ୍ଲା ବସ୍ ଷ୍ଟାଣ୍ଡ ମଧ୍ୟରେ ପ୍ରସ୍ଥାନ ଓ ଆଗମନ ସମୟ" else stringResource(R.string.bus_schedule_screen_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = BentoSlate500,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bus_schedule_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.bus_schedule_back_cd),
                            tint = BentoSlate900
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BentoCardWhite)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .testTag("bus_schedule_results_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "bus_schedule_search_header") {
                BalasoreHubScheduleQueryCard(
                    state = state,
                    isOdia = isOdia,
                    onSelectOrigin = scheduleViewModel::selectOrigin,
                    onSelectDestination = scheduleViewModel::selectDestination,
                    onSwapHubs = scheduleViewModel::swapHubs,
                    onQueryChange = scheduleViewModel::updateQuery,
                    onSelectTimeWindow = scheduleViewModel::selectTimeWindow,
                    onSelectCategory = scheduleViewModel::selectCategory,
                    onToggleUpcomingOnly = scheduleViewModel::toggleUpcomingOnly,
                    onApplyPopular = scheduleViewModel::applyPopularCorridor
                )
            }

            item(key = "bus_schedule_result_summary") {
                BusScheduleResultsSummaryBar(
                    state = state,
                    isOdia = isOdia
                )
            }

            if (state.results.isEmpty()) {
                item(key = "bus_schedule_empty") {
                    BusScheduleEmptyStateCard(
                        isOdia = isOdia,
                        onSwapDirection = scheduleViewModel::swapHubs,
                        onResetFilters = scheduleViewModel::resetFilters
                    )
                }
            } else {
                items(state.results, key = { it.tripId }) { match ->
                    HubBusScheduleTripCard(
                        match = match,
                        isNextDeparture = match.tripId == state.nextDepartureTripId,
                        isOdia = isOdia
                    )
                }
            }
        }
    }
}

/**
 * Embeddable searchable Hub-to-Hub Bus Schedule panel for use inside LocalTransportScreen's
 * Route Schedules tab.
 */
@Composable
fun BalasoreHubBusScheduleEmbeddedSection(
    language: AppLanguage = AppLanguage.ENGLISH,
    onOpenFullSchedule: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    scheduleViewModel: BalasoreBusScheduleSearchViewModel = viewModel()
) {
    val state by scheduleViewModel.uiState.collectAsStateWithLifecycle()
    val isOdia = language == AppLanguage.ODIA
    var showAllMatches by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("embedded_bus_hub_schedule_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BalasoreHubScheduleQueryCard(
            state = state,
            isOdia = isOdia,
            onSelectOrigin = scheduleViewModel::selectOrigin,
            onSelectDestination = scheduleViewModel::selectDestination,
            onSwapHubs = scheduleViewModel::swapHubs,
            onQueryChange = scheduleViewModel::updateQuery,
            onSelectTimeWindow = scheduleViewModel::selectTimeWindow,
            onSelectCategory = scheduleViewModel::selectCategory,
            onToggleUpcomingOnly = scheduleViewModel::toggleUpcomingOnly,
            onApplyPopular = scheduleViewModel::applyPopularCorridor
        )

        BusScheduleResultsSummaryBar(
            state = state,
            isOdia = isOdia
        )

        if (state.results.isEmpty()) {
            BusScheduleEmptyStateCard(
                isOdia = isOdia,
                onSwapDirection = scheduleViewModel::swapHubs,
                onResetFilters = scheduleViewModel::resetFilters
            )
        } else {
            val visibleTrips = if (showAllMatches) state.results else state.results.take(6)
            visibleTrips.forEach { trip ->
                HubBusScheduleTripCard(
                    match = trip,
                    isNextDeparture = trip.tripId == state.nextDepartureTripId,
                    isOdia = isOdia
                )
            }

            if (state.results.size > 6 || onOpenFullSchedule != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.results.size > 6) {
                        OutlinedButton(
                            onClick = { showAllMatches = !showAllMatches },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("bus_schedule_toggle_all_btn"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, OceanBlue)
                        ) {
                            Text(
                                text = if (showAllMatches) {
                                    if (isOdia) "କମ୍ ଦେଖାନ୍ତୁ" else "Show Fewer"
                                } else {
                                    if (isOdia) "ସମସ୍ତ ${state.results.size} ବସ୍ ଦେଖନ୍ତୁ" else "Show All ${state.results.size} Departures"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = OceanBlue
                            )
                        }
                    }
                    if (onOpenFullSchedule != null) {
                        Button(
                            onClick = onOpenFullSchedule,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("bus_schedule_open_full_btn"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = OceanBlue)
                        ) {
                            Text(
                                text = if (isOdia) "ପୂର୍ଣ୍ଣ ସୂଚୀ" else "Full Timetable",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BalasoreHubScheduleQueryCard(
    state: BusScheduleSearchUiState,
    isOdia: Boolean,
    onSelectOrigin: (String?) -> Unit,
    onSelectDestination: (String?) -> Unit,
    onSwapHubs: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectTimeWindow: (BusTimeWindow) -> Unit,
    onSelectCategory: (BusServiceCategory) -> Unit,
    onToggleUpcomingOnly: () -> Unit,
    onApplyPopular: (PopularBusCorridor) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bus_schedule_query_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BentoCardWhite),
        border = BorderStroke(1.dp, BentoBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Coastal Transit Header Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(BentoSlate900, OceanBlueDark, OceanBlue)
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isOdia) "ଜିଲ୍ଲା ବସ୍ ସମୟ ସନ୍ଧାନ" else "District Hub-to-Hub Schedule Finder",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.5.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isOdia) "୧୨ ପ୍ରମୁଖ ବାଲେଶ୍ୱର ବସ୍ ଷ୍ଟାଣ୍ଡ ମଧ୍ୟରେ ସିଧା ବସ୍ ସମୟ" else "Query departure & arrival times across 12 Balasore transit hubs",
                            color = Color(0xFFE0F2FE),
                            fontSize = 11.5.sp
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.DirectionsBus,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Origin & Destination Hub Selectors with Swap Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HubDropdownSelector(
                    label = if (isOdia) "ପ୍ରସ୍ଥାନ (From)" else stringResource(R.string.bus_schedule_from_label),
                    selectedHubId = state.originHubId,
                    isOdia = isOdia,
                    isOrigin = true,
                    onSelect = onSelectOrigin,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bus_origin_hub_selector")
                )

                Surface(
                    shape = CircleShape,
                    color = BentoBlueLight,
                    border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onSwapHubs() }
                        .testTag("bus_schedule_swap_hubs_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = stringResource(R.string.bus_schedule_swap_cd),
                            tint = OceanBlueDark,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                HubDropdownSelector(
                    label = if (isOdia) "ଗନ୍ତବ୍ୟ (To)" else stringResource(R.string.bus_schedule_to_label),
                    selectedHubId = state.destinationHubId,
                    isOdia = isOdia,
                    isOrigin = false,
                    onSelect = onSelectDestination,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bus_destination_hub_selector")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Free-text Search Input
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bus_hub_schedule_search_input"),
                placeholder = {
                    Text(
                        text = if (isOdia) "ବସ୍ ନମ୍ବର, ରୁଟ୍ କିମ୍ବା ଷ୍ଟପ୍ ଖୋଜନ୍ତୁ..." else stringResource(R.string.bus_schedule_search_placeholder),
                        fontSize = 12.5.sp,
                        color = BentoSlate400,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = OceanBlue,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = stringResource(R.string.bus_schedule_clear_search_cd),
                                tint = BentoSlate500,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = OceanBlue,
                    unfocusedBorderColor = BentoBorder,
                    focusedContainerColor = BentoCanvas,
                    unfocusedContainerColor = BentoCanvas
                ),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Time of Day + Upcoming Filter Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(BusTimeWindow.entries) { window ->
                    val selected = state.selectedTimeWindow == window
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTimeWindow(window) },
                        modifier = Modifier.testTag("bus_time_window_${window.name.lowercase()}"),
                        label = {
                            Text(
                                text = if (isOdia) window.labelOd else window.labelEn,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = OceanBlue,
                            selectedLabelColor = Color.White,
                            containerColor = BentoCanvas,
                            labelColor = BentoSlate700
                        )
                    )
                }

                item(key = "upcoming_only_chip") {
                    FilterChip(
                        selected = state.upcomingOnly,
                        onClick = onToggleUpcomingOnly,
                        modifier = Modifier.testTag("bus_upcoming_only_chip"),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (isOdia) "ଆଗାମୀ ବସ୍" else stringResource(R.string.bus_schedule_upcoming_only),
                                fontSize = 11.5.sp,
                                fontWeight = if (state.upcomingOnly) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BentoGreenBg,
                            selectedLabelColor = BentoGreenText,
                            selectedLeadingIconColor = BentoGreenText,
                            containerColor = BentoCanvas,
                            labelColor = BentoSlate700
                        )
                    )
                }
            }

            // Bus Service Type Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(BusServiceCategory.entries) { category ->
                    val selected = state.selectedCategory == category
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(category) },
                        modifier = Modifier.testTag("bus_service_cat_${category.name.lowercase()}"),
                        label = {
                            Text(
                                text = if (isOdia) category.labelOd else category.labelEn,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BentoSlate900,
                            selectedLabelColor = Color.White,
                            containerColor = BentoCardWhite,
                            labelColor = BentoSlate600
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Quick Popular Corridors
            Text(
                text = if (isOdia) "ଲୋକପ୍ରିୟ ଜିଲ୍ଲା ରୁଟ୍:" else stringResource(R.string.bus_schedule_popular_corridors),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = BentoSlate500
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BalasoreHubBusScheduleEngine.POPULAR_CORRIDORS, key = { it.id }) { pop ->
                    val isSelected = state.originHubId == pop.fromHubId && state.destinationHubId == pop.toHubId
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isSelected) BentoBlueLight else BentoSlate100,
                        border = BorderStroke(1.dp, if (isSelected) OceanBlue else BentoBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onApplyPopular(pop) }
                            .testTag("bus_popular_corridor_${pop.id}")
                    ) {
                        Text(
                            text = if (isOdia) pop.labelOd else pop.labelEn,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isSelected) BentoBlueText else BentoSlate700,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HubDropdownSelector(
    label: String,
    selectedHubId: String?,
    isOdia: Boolean,
    isOrigin: Boolean,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedHub = remember(selectedHubId) { BalasoreHubBusScheduleEngine.hubById(selectedHubId) }
    val anyLabel = if (isOdia) "ଯେକୌଣସି ହବ୍" else stringResource(R.string.bus_schedule_any_hub)

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = BentoCanvas,
            border = BorderStroke(1.dp, if (expanded) OceanBlue else BentoBorder),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .clickable { expanded = true }
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isOrigin) Icons.Default.TripOrigin else Icons.Default.Place,
                            contentDescription = null,
                            tint = if (isOrigin) OceanBlue else BentoGreenText,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoSlate500
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = BentoSlate500,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = selectedHub?.let { if (isOdia) it.nameOd else it.shortName } ?: anyLabel,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = BentoSlate900,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = anyLabel,
                        fontWeight = if (selectedHubId == null) FontWeight.Bold else FontWeight.Normal,
                        color = if (selectedHubId == null) OceanBlue else BentoSlate900
                    )
                },
                onClick = {
                    onSelect(null)
                    expanded = false
                }
            )
            HorizontalDivider(color = BentoBorder)
            BalasoreHubBusScheduleEngine.HUBS.forEach { hub ->
                val isSelected = hub.id == selectedHubId
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                text = if (isOdia) hub.nameOd else hub.nameEn,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (isSelected) OceanBlue else BentoSlate900
                            )
                            Text(
                                text = hub.zone,
                                fontSize = 10.5.sp,
                                color = BentoSlate500
                            )
                        }
                    },
                    onClick = {
                        onSelect(hub.id)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun BusScheduleResultsSummaryBar(
    state: BusScheduleSearchUiState,
    isOdia: Boolean
) {
    val originName = BalasoreHubBusScheduleEngine.hubById(state.originHubId)?.let {
        if (isOdia) it.nameOd else it.shortName
    } ?: (if (isOdia) "ସମସ୍ତ ହବ୍" else "All Hubs")
    val destName = BalasoreHubBusScheduleEngine.hubById(state.destinationHubId)?.let {
        if (isOdia) it.nameOd else it.shortName
    } ?: (if (isOdia) "ସମସ୍ତ ଗନ୍ତବ୍ୟ" else "All Destinations")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$originName ➔ $destName",
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = BentoSlate900,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = BentoBlueLight
        ) {
            Text(
                text = if (isOdia) "${state.results.size} ଟି ବସ୍" else "${state.results.size} Scheduled",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = BentoBlueText,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun HubBusScheduleTripCard(
    match: BalasoreBusScheduleMatch,
    isNextDeparture: Boolean,
    isOdia: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    val liveBadge = remember(match.departureMinutesOfDay) {
        BalasoreHubBusScheduleEngine.evaluateLiveBadge(match.departureMinutesOfDay)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bus_trip_card_${match.tripId}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isNextDeparture) Color(0xFFF0F9FF) else BentoCardWhite
        ),
        border = BorderStroke(
            width = if (isNextDeparture) 1.5.dp else 1.dp,
            color = if (isNextDeparture) OceanBlue else BentoBorder
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isNextDeparture) 3.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Top Row: Route Number, Operator Type, Fare & Next Bus / Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when (match.category) {
                            BusServiceCategory.MO_BUS -> OceanBlue
                            BusServiceCategory.OSRTC -> Color(0xFF0F766E)
                            else -> BentoSlate900
                        }
                    ) {
                        Text(
                            text = match.routeNumber,
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = BentoSlate100
                    ) {
                        Text(
                            text = "${match.busTypeLabel} • ${match.bayPlatform}",
                            color = BentoSlate700,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isNextDeparture) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = BentoGreenBg
                        ) {
                            Text(
                                text = if (isOdia) "ପରବର୍ତ୍ତୀ" else "NEXT BUS",
                                color = BentoGreenText,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.5.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    } else if (liveBadge == DepartureLiveBadge.BOARDING_NOW) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = BentoAmberBg
                        ) {
                            Text(
                                text = if (isOdia) "ବୋର୍ଡିଂ" else "BOARDING",
                                color = BentoAmberText,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.5.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = BentoGreenBg
                    ) {
                        Text(
                            text = "₹${match.fareInr}",
                            color = BentoGreenText,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Departure -> Duration -> Arrival Visual Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = match.departureTimeFormatted,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = BentoSlate900
                    )
                    Text(
                        text = if (isOdia) match.originHub.nameOd else match.originHub.shortName,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BentoSlate600,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = match.formattedDuration,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = OceanBlueDark
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(OceanBlue, CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(2.dp)
                                .background(OceanBlue.copy(alpha = 0.45f))
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = OceanBlue,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = when (match.intermediateStopsCount) {
                            0 -> if (isOdia) "ସିଧା ବସ୍" else "Non-stop"
                            1 -> if (isOdia) "୧ ମଧ୍ୟବର୍ତ୍ତୀ ଷ୍ଟପ୍" else "1 hub stop"
                            else -> if (isOdia) "${match.intermediateStopsCount} ମଧ୍ୟବର୍ତ୍ତୀ ଷ୍ଟପ୍" else "${match.intermediateStopsCount} hub stops"
                        },
                        fontSize = 10.sp,
                        color = BentoSlate500
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = match.arrivalTimeFormatted,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = BentoSlate900
                    )
                    Text(
                        text = if (isOdia) match.destinationHub.nameOd else match.destinationHub.shortName,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BentoSlate600,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Service Name + Expand Stops Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${if (isOdia) match.serviceNameOd else match.serviceNameEn} • ${match.frequencyLabel}",
                    fontSize = 11.sp,
                    color = BentoSlate500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("bus_trip_expand_${match.tripId}")
                ) {
                    Text(
                        text = if (expanded) stringResource(R.string.bus_schedule_stops_collapse) else stringResource(R.string.bus_schedule_stops_expand),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = OceanBlue
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = OceanBlue,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BentoCanvas)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    match.stopTimings.forEach { stop ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(
                                            color = when {
                                                stop.isOrigin -> OceanBlue
                                                stop.isDestination -> BentoGreenText
                                                else -> BentoSlate400
                                            },
                                            shape = CircleShape
                                        )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isOdia) stop.hub.nameOd else stop.hub.nameEn,
                                    fontSize = 12.sp,
                                    fontWeight = if (stop.isOrigin || stop.isDestination) FontWeight.Bold else FontWeight.Normal,
                                    color = if (stop.isOrigin || stop.isDestination) BentoSlate900 else BentoSlate700,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stop.formattedTime,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (stop.isOrigin || stop.isDestination) OceanBlueDark else BentoSlate600
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BusScheduleEmptyStateCard(
    isOdia: Boolean,
    onSwapDirection: () -> Unit,
    onResetFilters: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bus_schedule_empty_state"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = BentoCardWhite),
        border = BorderStroke(1.dp, BentoBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = BentoBlueLight,
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.DirectionsBus,
                        contentDescription = null,
                        tint = OceanBlue,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (isOdia) "କୌଣସି ସିଧା ବସ୍ ମିଳିଲା ନାହିଁ" else stringResource(R.string.bus_schedule_empty_title),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = BentoSlate900
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isOdia) "ଅନ୍ୟ ସମୟ ବାଛନ୍ତୁ କିମ୍ବା ଦିଗ ବଦଳାନ୍ତୁ।" else stringResource(R.string.bus_schedule_empty_desc),
                fontSize = 12.sp,
                color = BentoSlate500
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onSwapDirection,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (isOdia) "ଦିଗ ବଦଳାନ୍ତୁ" else stringResource(R.string.bus_schedule_swap_direction),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = onResetFilters,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OceanBlue)
                ) {
                    Text(
                        text = if (isOdia) "ଫିଲ୍ଟର୍ ରିସେଟ୍" else stringResource(R.string.bus_schedule_reset_filters),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
