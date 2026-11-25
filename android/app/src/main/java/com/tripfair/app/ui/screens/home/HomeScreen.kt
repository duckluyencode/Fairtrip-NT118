package com.tripfair.app.ui.screens.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tripfair.app.R
import com.tripfair.app.ui.components.AvatarButton
import com.tripfair.app.ui.components.ErrorState
import com.tripfair.app.ui.components.MainTab
import com.tripfair.app.ui.components.MainTabBar
import com.tripfair.app.ui.components.PlaceCard
import com.tripfair.app.ui.components.SectionHeader
import com.tripfair.app.ui.components.TripFairTopBar
import com.tripfair.app.ui.sample.SampleData
import com.tripfair.app.data.places.HistoryEntryDto
import com.tripfair.app.data.places.PlaceSummaryDto
import com.tripfair.app.ui.screens.explore.HistoryRow
import com.tripfair.app.ui.screens.explore.searchedAtLabel
import java.time.Instant
import com.tripfair.app.data.trips.TripSummaryDto
import com.tripfair.app.ui.screens.trip.title
import com.tripfair.app.ui.screens.trip.tripDatesLine
import com.tripfair.app.ui.screens.explore.categoryLabel
import com.tripfair.app.ui.screens.explore.ratingText
import com.tripfair.app.ui.sample.SampleTrip
import com.tripfair.app.ui.theme.ThemePreviews
import com.tripfair.app.ui.theme.TripFairTheme
import com.tripfair.app.ui.theme.extendedColors

@Composable
fun HomeScreen(
    userName: String,
    suggestions: List<PlaceSummaryDto>,
    upcomingTrip: TripSummaryDto?,
    recentSearches: List<HistoryEntryDto>?,
    @StringRes error: Int?,
    onRetry: () -> Unit,
    onSearch: () -> Unit,
    onRecentSearch: (query: String) -> Unit,
    onSos: () -> Unit,
    onCamera: () -> Unit,
    onTrip: (TripSummaryDto) -> Unit,
    onSeeAllSuggestions: () -> Unit,
    onPlace: (placeId: Int) -> Unit,
    onHistory: () -> Unit,
    onTabSelect: (MainTab) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    // Figma sets the home section titles in regular weight, unlike other screens.
    val sectionStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal)

    Scaffold(
        topBar = {
            TripFairTopBar(title = stringResource(R.string.home_greeting, userName)) {
                AvatarButton(onClick = { onTabSelect(MainTab.Profile) })
            }
        },
        bottomBar = { MainTabBar(selected = MainTab.Explore, onSelect = onTabSelect) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            SearchEntry(onClick = onSearch)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAction(
                    title = stringResource(R.string.home_sos_title),
                    subtitle = stringResource(R.string.home_sos_subtitle),
                    icon = R.drawable.ic_alert_circle,
                    iconTint = colors.error,
                    iconBackground = colors.errorContainer,
                    background = MaterialTheme.extendedColors.errorSurface,
                    border = MaterialTheme.extendedColors.errorBorder,
                    onClick = onSos,
                    modifier = Modifier.weight(1f),
                )
                QuickAction(
                    title = stringResource(R.string.home_camera_title),
                    subtitle = stringResource(R.string.home_camera_subtitle),
                    icon = R.drawable.ic_camera,
                    iconTint = colors.primary,
                    iconBackground = MaterialTheme.extendedColors.primaryIconContainer,
                    background = MaterialTheme.extendedColors.primarySurface,
                    border = MaterialTheme.extendedColors.primaryBorder,
                    onClick = onCamera,
                    modifier = Modifier.weight(1f),
                )
            }
            error?.let { ErrorState(message = stringResource(it), onRetry = onRetry) }
            upcomingTrip?.let { trip -> UpcomingTripCard(trip = trip, onClick = { onTrip(trip) }) }
            // Shown only when the backend has places to suggest (around the user, or the catalog).
            if (suggestions.isNotEmpty()) {
                SectionHeader(
                    title = stringResource(R.string.home_group_suggestions),
                    titleStyle = sectionStyle,
                    actionLabel = stringResource(R.string.home_see_all),
                    onAction = onSeeAllSuggestions,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    suggestions.take(2).forEach { place ->
                        val category = stringResource(categoryLabel(place.category))
                        PlaceCard(
                            name = place.name,
                            detail = place.rating?.let { stringResource(R.string.place_card_detail, ratingText(it), category) } ?: category,
                            category = place.category,
                            imageUrl = place.imageUrl,
                            onClick = { onPlace(place.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            SectionHeader(
                title = stringResource(R.string.home_recent),
                titleStyle = sectionStyle,
                actionLabel = stringResource(R.string.action_history),
                onAction = onHistory,
            )
            if (recentSearches?.isEmpty() == true) {
                Text(
                    text = stringResource(R.string.history_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            } else if (recentSearches != null) {
                Column(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(colors.surfaceContainerLow),
                ) {
                    recentSearches.forEach { entry ->
                        HistoryRow(entry = entry, time = searchedAtLabel(entry), onClick = { onRecentSearch(entry.query) })
                    }
                }
            }
        }
    }
}

/** Looks like a search field but only opens the search screen. */
@Composable
private fun SearchEntry(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(R.string.home_search_placeholder),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun QuickAction(
    title: String,
    subtitle: String,
    @DrawableRes icon: Int,
    iconTint: Color,
    iconBackground: Color,
    background: Color,
    border: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(background)
            .border(BorderStroke(1.dp, border), MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(iconBackground, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painter = painterResource(icon), contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UpcomingTripCard(trip: TripSummaryDto, onClick: () -> Unit) {
    val onImage = Color.White
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(194.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        // The bundled photo is of Đà Nẵng; other cities get a plain teal card.
        if (trip.city.contains("Đà Nẵng", ignoreCase = true)) {
            Image(
                painter = painterResource(R.drawable.sample_trip_da_nang),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.extendedColors.imageScrim),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.home_upcoming_trip, trip.memberCount),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = onImage,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = trip.title(), style = MaterialTheme.typography.headlineMedium, color = onImage)
                Text(text = tripDatesLine(trip), style = MaterialTheme.typography.bodyMedium, color = onImage)
            }
        }
    }
}

@ThemePreviews
@Composable
private fun HomeScreenPreview() {
    TripFairTheme {
        HomeScreen(
            userName = SampleData.USER_NAME,
            suggestions = emptyList(),
            upcomingTrip = SampleTrip.summaries.first(),
            recentSearches = listOf(
                HistoryEntryDto(1, "Cầu Vàng", null, Instant.now().toString()),
                HistoryEntryDto(2, "Mì Quảng", "FOOD", Instant.now().minusSeconds(86_400).toString()),
            ),
            error = null,
            onRetry = {},
            onSearch = {},
            onRecentSearch = {},
            onSos = {},
            onCamera = {},
            onTrip = {},
            onSeeAllSuggestions = {},
            onPlace = {},
            onHistory = {},
            onTabSelect = {},
        )
    }
}
