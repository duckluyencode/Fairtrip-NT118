package com.tripfair.app.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tripfair.app.TripFairApplication
import com.tripfair.app.data.AppContainer
import com.tripfair.app.ui.screens.auth.ForgotPasswordViewModel
import com.tripfair.app.ui.screens.camera.RecognitionViewModel
import com.tripfair.app.ui.screens.auth.LoginViewModel
import com.tripfair.app.ui.screens.auth.NewPasswordViewModel
import com.tripfair.app.ui.screens.auth.OtpViewModel
import com.tripfair.app.ui.screens.auth.RegisterViewModel
import com.tripfair.app.ui.screens.explore.PlaceDetailViewModel
import com.tripfair.app.ui.screens.explore.PlaceReviewsViewModel
import com.tripfair.app.ui.screens.explore.SearchHistoryViewModel
import com.tripfair.app.ui.screens.explore.SearchResultsViewModel
import com.tripfair.app.ui.screens.explore.SearchViewModel
import com.tripfair.app.ui.screens.home.HomeViewModel
import com.tripfair.app.ui.screens.profile.DeleteAccountViewModel
import com.tripfair.app.ui.screens.profile.FavoritesViewModel
import com.tripfair.app.ui.screens.profile.EditProfileViewModel
import com.tripfair.app.ui.screens.sos.ContactFormViewModel
import com.tripfair.app.ui.screens.vote.AddToVoteViewModel
import com.tripfair.app.ui.screens.vote.VotesViewModel
import com.tripfair.app.ui.screens.vote.NeedsViewModel
import com.tripfair.app.ui.screens.trip.TripSettingsViewModel
import com.tripfair.app.ui.screens.group.CreateGroupViewModel
import com.tripfair.app.ui.screens.group.EditBudgetViewModel
import com.tripfair.app.ui.screens.group.TripDetailViewModel
import com.tripfair.app.ui.screens.group.TripsViewModel
import com.tripfair.app.ui.screens.trip.CreateTripViewModel
import com.tripfair.app.ui.screens.trip.ItineraryViewModel
import com.tripfair.app.ui.screens.trip.LodgingViewModel
import com.tripfair.app.ui.screens.trip.OptimizingViewModel
import com.tripfair.app.ui.screens.trip.TripChecklistViewModel
import com.tripfair.app.ui.screens.sos.EmergencyContactsViewModel
import com.tripfair.app.ui.screens.expenses.ExpensesViewModel

/** Creates every ViewModel with the repositories it needs from the [AppContainer]. */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { LoginViewModel(container().authRepository) }
        initializer { RegisterViewModel(container().authRepository) }
        initializer { ForgotPasswordViewModel(container().authRepository) }
        initializer { OtpViewModel(container().authRepository) }
        initializer { NewPasswordViewModel(container().authRepository) }
        initializer { EditProfileViewModel(container().authRepository) }
        initializer { DeleteAccountViewModel(container().authRepository) }
        initializer { HomeViewModel(container().placesRepository, container().tripsRepository) }
        initializer { SearchViewModel(container().placesRepository) }
        initializer { SearchResultsViewModel(container().placesRepository) }
        initializer { PlaceDetailViewModel(container().placesRepository) }
        initializer { PlaceReviewsViewModel(container().placesRepository) }
        initializer { SearchHistoryViewModel(container().placesRepository) }
        initializer { FavoritesViewModel(container().placesRepository) }
        initializer { EmergencyContactsViewModel(container().emergencyContactsRepository) }
        initializer { ContactFormViewModel(container().emergencyContactsRepository) }
        initializer { TripsViewModel(container().tripsRepository) }
        initializer { CreateTripViewModel(container().tripsRepository) }
        initializer { CreateGroupViewModel(container().tripsRepository) }
        initializer { TripDetailViewModel(container().tripsRepository) }
        initializer { EditBudgetViewModel(container().tripsRepository) }
        initializer { VotesViewModel(container().tripsRepository) }
        initializer { NeedsViewModel(container().tripsRepository) }
        initializer { TripSettingsViewModel(container().tripsRepository) }
        initializer { RecognitionViewModel(container().recognitionRepository) }
        initializer { AddToVoteViewModel(container().placesRepository, container().tripsRepository) }
        initializer { LodgingViewModel(container().tripsRepository) }
        initializer { OptimizingViewModel(container().tripsRepository) }
        initializer { ItineraryViewModel(container().tripsRepository) }
        initializer { TripChecklistViewModel(container().tripChecklistRepository) }
        initializer { ExpensesViewModel(container().tripsRepository, container().placesRepository) }
    }
}

private fun CreationExtras.container(): AppContainer = (this[APPLICATION_KEY] as TripFairApplication).container
