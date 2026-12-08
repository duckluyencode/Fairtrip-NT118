package com.tripfair.app.ui.screens.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.tripfair.app.R
import com.tripfair.app.data.places.PlaceReviewDto
import com.tripfair.app.data.places.PlaceReviewsDto
import com.tripfair.app.ui.AppViewModelProvider
import com.tripfair.app.ui.components.EmptyState
import com.tripfair.app.ui.components.ErrorState
import com.tripfair.app.ui.components.LoadingState
import com.tripfair.app.ui.components.TripFairTopBar
import com.tripfair.app.ui.theme.extendedColors
import kotlin.math.roundToInt

/** Loads the reviews of [placeId] and shows them. */
@Composable
fun PlaceReviewsRoute(
    placeId: String,
    onBack: () -> Unit,
    viewModel: PlaceReviewsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    LaunchedEffect(placeId) { viewModel.start(placeId) }
    val uriHandler = LocalUriHandler.current
    PlaceReviewsScreen(
        state = viewModel.state,
        onBack = onBack,
        onRetry = viewModel::retry,
        onOpenAuthor = { uri -> uriHandler.openUri(uri) },
    )
}

/** "Đánh giá địa điểm": the Google rating and up to five reviews Google picks. */
@Composable
fun PlaceReviewsScreen(
    state: PlaceReviewsUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenAuthor: (String) -> Unit,
) {
    Scaffold(
        topBar = { TripFairTopBar(title = stringResource(R.string.reviews_title), onBack = onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val reviews = state.reviews
            when {
                state.loading -> LoadingState()
                reviews == null -> ErrorState(
                    message = stringResource(state.error ?: R.string.error_unexpected),
                    onRetry = onRetry,
                )
                else -> ReviewsContent(reviews, onOpenAuthor)
            }
        }
    }
}

@Composable
private fun ReviewsContent(reviews: PlaceReviewsDto, onOpenAuthor: (String) -> Unit) {
    reviews.rating?.let { RatingSummary(rating = it, count = reviews.ratingCount ?: 0) }
    Text(
        text = stringResource(R.string.reviews_section),
        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
    )
    Text(
        text = stringResource(R.string.reviews_source_note, reviews.attribution),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (reviews.items.isEmpty()) {
        EmptyState(text = stringResource(R.string.reviews_empty))
    } else {
        reviews.items.forEach { ReviewCard(review = it, onOpenAuthor = onOpenAuthor) }
    }
}

@Composable
private fun RatingSummary(rating: Double, count: Int) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerLow, MaterialTheme.shapes.small)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = ratingText(rating),
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = 0.sp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stars(rating.roundToInt()),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                color = MaterialTheme.extendedColors.rating,
            )
            Text(
                text = stringResource(R.string.reviews_google_count, countText(count)),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReviewCard(review: PlaceReviewDto, onOpenAuthor: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerLow, MaterialTheme.shapes.small)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Google's terms require crediting the author, linked to their Google Maps profile.
        val authorUri = review.authorUri
        Row(
            modifier = if (authorUri != null) {
                Modifier.clickable(role = Role.Button) { onOpenAuthor(authorUri) }
            } else {
                Modifier
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.surface),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = review.authorName.take(1).uppercase(),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.onSurfaceVariant,
                )
                review.authorPhotoUri?.let {
                    AsyncImage(
                        model = it,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = review.authorName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    review.rating?.let {
                        Text(text = stars(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.extendedColors.rating)
                    }
                    review.relativeTime?.let {
                        Text(text = it, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
        review.text?.let { Text(text = it, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp)) }
    }
}

/** Five star characters, [filled] of them solid. */
private fun stars(filled: Int): String {
    val solid = filled.coerceIn(0, 5)
    return "★".repeat(solid) + "☆".repeat(5 - solid)
}
