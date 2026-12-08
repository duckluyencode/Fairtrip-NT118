package com.tripfair.app.ui.screens.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tripfair.app.R
import com.tripfair.app.ui.components.AvatarButton
import com.tripfair.app.ui.components.MainTab
import com.tripfair.app.ui.components.MainTabBar
import com.tripfair.app.ui.components.PlaceCard
import com.tripfair.app.ui.components.SectionHeader
import com.tripfair.app.ui.components.TripFairTopBar
import com.tripfair.app.ui.sample.SampleData
import com.tripfair.app.data.places.HistoryEntryDto
import com.tripfair.app.data.places.PlaceSummaryDto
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
    recentSearches: List<HistoryEntryDto>,
    onSearch: () -> Unit,
    onRecentSearch: (query: String) -> Unit,
    onSos: () -> Unit,
    onCamera: () -> Unit,
    onTrip: (TripSummaryDto) -> Unit,
    onSeeAllSuggestions: () -> Unit,
    onPlace: (placeId: Int) -> Unit,
    onHistory: () -> Unit,
    onTabSelect: (MainTab) -> Unit,
    onUseLocationForSuggestions: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val sectionStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
    val topSurface = lerp(colors.background, colors.primaryContainer, 0.46f)

    Scaffold(
        containerColor = topSurface,
        topBar = {
            TripFairTopBar(title = stringResource(R.string.home_greeting, userName), tinted = false) {
                AvatarButton(onClick = { onTabSelect(MainTab.Profile) })
            }
        },
        bottomBar = { MainTabBar(selected = MainTab.Explore, onSelect = onTabSelect) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to topSurface,
                        0.5f to colors.background,
                        1f to lerp(colors.background, colors.tertiaryContainer, 0.27f),
                    ),
                )
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            SearchEntry(onClick = onSearch)
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickAction(
                    title = stringResource(R.string.home_sos_title),
                    subtitle = stringResource(R.string.home_sos_subtitle),
                    icon = R.drawable.ic_alert_circle,
                    iconTint = colors.error,
                    iconBackground = colors.errorContainer,
                    background = MaterialTheme.extendedColors.errorSurface,
                    border = MaterialTheme.extendedColors.errorBorder,
                    onClick = onSos,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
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
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            upcomingTrip?.let { trip -> UpcomingTripCard(trip = trip, onClick = { onTrip(trip) }) }
            // Shown only when the backend has places to suggest (around the user, or the catalog).
            if (suggestions.isNotEmpty()) {
                SectionHeader(
                    title = stringResource(R.string.home_group_suggestions),
                    titleStyle = sectionStyle,
                    actionLabel = stringResource(R.string.home_see_all),
                    onAction = onSeeAllSuggestions,
                )
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val gap = 12.dp
                    val cardWidth = when (suggestions.size) {
                        1 -> maxWidth
                        2 -> (maxWidth - gap) / 2
                        else -> (maxWidth - gap * 2 - 16.dp) / 2
                    }
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        items(suggestions, key = { it.id }) { place ->
                            val category = stringResource(categoryLabel(place.category))
                            PlaceCard(
                                name = place.name,
                                detail = place.rating?.let {
                                    stringResource(R.string.place_card_detail, ratingText(it), category)
                                } ?: category,
                                category = place.category,
                                imageUrl = place.imageUrl,
                                onClick = { onPlace(place.id) },
                                modifier = Modifier.width(cardWidth),
                            )
                        }
                    }
                }
            } else if (onUseLocationForSuggestions != null) {
                SectionHeader(
                    title = stringResource(R.string.home_group_suggestions),
                    titleStyle = sectionStyle,
                )
                TextButton(onClick = onUseLocationForSuggestions) {
                    Text(stringResource(R.string.home_suggestions_nearby))
                }
            }
            RecentSearches(
                entries = recentSearches,
                onSearch = onSearch,
                onRecentSearch = onRecentSearch,
                onHistory = onHistory,
            )
        }
    }
}

@Composable
private fun RecentSearches(
    entries: List<HistoryEntryDto>,
    onSearch: () -> Unit,
    onRecentSearch: (String) -> Unit,
    onHistory: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.home_recent),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onHistory) {
                Text(stringResource(R.string.action_history))
            }
        }
        if (entries.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceContainerLow, shape)
                    .border(1.dp, colors.outlineVariant, shape)
                    .padding(start = 14.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.history_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onSearch) {
                    Text(stringResource(R.string.search_title))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(colors.surfaceContainerLow)
                    .border(1.dp, colors.outlineVariant, shape),
            ) {
                entries.forEachIndexed { index, entry ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 52.dp, end = 12.dp),
                            color = colors.outlineVariant,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button, onClick = { onRecentSearch(entry.query) })
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(colors.primaryContainer, MaterialTheme.shapes.small),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_history),
                                contentDescription = null,
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = entry.query,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            entry.category?.let { category ->
                                Text(
                                    text = stringResource(categoryLabel(category)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = searchedAtLabel(entry),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

/** The search entrance doubles as the home screen's travel-themed header. */
@Composable
private fun SearchEntry(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 82.dp)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(colors.primaryContainer, lerp(colors.primaryContainer, colors.tertiaryContainer, 0.28f)),
                ),
            )
            .border(1.dp, colors.primary.copy(alpha = 0.20f), shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        val routeColor = colors.primary.copy(alpha = 0.52f)
        val contourColor = colors.primary.copy(alpha = 0.15f)
        val markerColor = colors.tertiary
        Canvas(modifier = Modifier.matchParentSize()) {
            val right = size.width
            val bottom = size.height
            val motifWidth = 116.dp.toPx().coerceAtMost(right * 0.34f)
            val left = right - motifWidth

            // Decorative contours and a dotted route, kept to the right of the search label.
            val contours = Path().apply {
                moveTo(left + motifWidth * 0.20f, 0f)
                cubicTo(left + motifWidth * 0.45f, bottom * 0.20f, left + motifWidth * 0.13f, bottom * 0.45f, right, bottom * 0.40f)
                moveTo(left, bottom)
                cubicTo(left + motifWidth * 0.20f, bottom * 0.59f, left + motifWidth * 0.58f, bottom * 0.99f, right, bottom * 0.72f)
            }
            drawPath(contours, contourColor, style = Stroke(width = 1.dp.toPx()))

            val start = Offset(left + motifWidth * 0.16f, bottom * 0.68f)
            val end = Offset(right - motifWidth * 0.19f, bottom * 0.26f)
            val route = Path().apply {
                moveTo(start.x, start.y)
                cubicTo(start.x + motifWidth * 0.43f, bottom * 0.90f, end.x - motifWidth * 0.2f, bottom * 0.18f, end.x, end.y)
            }
            drawPath(
                route,
                routeColor,
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx())),
                ),
            )
            drawCircle(routeColor, radius = 3.dp.toPx(), center = start)
            drawCircle(markerColor.copy(alpha = 0.18f), radius = 10.dp.toPx(), center = end)
            drawCircle(markerColor, radius = 4.dp.toPx(), center = end)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth(0.70f)
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(colors.surfaceContainerLow, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = stringResource(R.string.home_search_placeholder),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onPrimaryContainer,
            )
        }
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
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(lerp(background, iconBackground, 0.42f), background),
                ),
            )
            .border(1.dp, border, shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(size.width - 8.dp.toPx(), 9.dp.toPx())
            val accent = iconTint.copy(alpha = 0.12f)
            drawCircle(accent, 24.dp.toPx(), center, style = Stroke(1.dp.toPx()))
            drawCircle(accent, 36.dp.toPx(), center, style = Stroke(1.dp.toPx()))
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(iconBackground, MaterialTheme.shapes.small),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun UpcomingTripCard(trip: TripSummaryDto, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(colors.primaryContainer)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(colors.surfaceContainerLow, MaterialTheme.shapes.small),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_calendar_large),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = colors.primary,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.home_upcoming_trip, trip.memberCount),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onPrimaryContainer,
            )
            Text(
                text = trip.title(),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (trip.title() == trip.city) tripDatesLine(trip) else
                    stringResource(R.string.home_trip_city_and_dates, trip.city, tripDatesLine(trip)),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onPrimaryContainer,
            )
            Text(
                text = stringResource(
                    if (trip.isPlanned) R.string.home_trip_open_itinerary else R.string.home_trip_continue,
                ),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onPrimaryContainer,
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_arrow_right),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = colors.onPrimaryContainer,
        )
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
