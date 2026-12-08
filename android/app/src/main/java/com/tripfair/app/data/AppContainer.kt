package com.tripfair.app.data

import android.content.Context
import com.tripfair.app.BuildConfig
import com.tripfair.app.data.auth.AuthRepository
import com.tripfair.app.data.auth.RemoteAuthRepository
import com.tripfair.app.data.contacts.DataStoreContactsCache
import com.tripfair.app.data.contacts.EmergencyContactsApi
import com.tripfair.app.data.contacts.EmergencyContactsRepository
import com.tripfair.app.data.contacts.RemoteEmergencyContactsRepository
import com.tripfair.app.data.contacts.contactsDataStore
import com.tripfair.app.data.location.FusedLocationProvider
import com.tripfair.app.data.location.LocationProvider
import com.tripfair.app.data.network.ApiClient
import com.tripfair.app.data.network.AuthApi
import com.tripfair.app.data.network.MeApi
import com.tripfair.app.data.places.PlacesApi
import com.tripfair.app.data.places.PlacesRepository
import com.tripfair.app.data.places.RemotePlacesRepository
import com.tripfair.app.data.recognition.RecognitionApi
import com.tripfair.app.data.recognition.RecognitionRepository
import com.tripfair.app.data.recognition.RemoteRecognitionRepository
import com.tripfair.app.data.session.AuthInterceptor
import com.tripfair.app.data.session.DataStoreSessionStore
import com.tripfair.app.data.session.KeystoreTokenCipher
import com.tripfair.app.data.session.RefreshApi
import com.tripfair.app.data.session.SessionManager
import com.tripfair.app.data.session.TokenAuthenticator
import com.tripfair.app.data.session.SessionState
import com.tripfair.app.data.session.sessionDataStore
import com.tripfair.app.data.trips.RemoteTripsRepository
import com.tripfair.app.data.trips.TripChecklistApi
import com.tripfair.app.data.trips.TripChecklistRepository
import com.tripfair.app.data.trips.TripVisits
import com.tripfair.app.data.trips.TripsApi
import com.tripfair.app.data.trips.TripsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import coil3.ImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit

/**
 * Creates the repositories once for the whole app. Screens get them through their ViewModels.
 * Swapping a sample repository for a backend one only changes this file.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Work that outlives any screen (restoring the session, signing out). */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val session = SessionManager(
        DataStoreSessionStore(appContext.sessionDataStore, KeystoreTokenCipher()),
    )

    // Sign-in routes and the token refresh go without the access token and its refresh logic.
    private val publicRetrofit: Retrofit by lazy {
        ApiClient.retrofit(BuildConfig.API_BASE_URL, ApiClient.httpClient())
    }

    // Everything else: the access token is added, and refreshed on 401.
    private val authedClient: OkHttpClient by lazy {
        ApiClient.httpClient(
            interceptors = listOf(AuthInterceptor(session)),
            authenticator = TokenAuthenticator(session, publicRetrofit.create(RefreshApi::class.java)),
        )
    }
    private val retrofit: Retrofit by lazy { ApiClient.retrofit(BuildConfig.API_BASE_URL, authedClient) }

    /**
     * Loads place photos. The photo route needs the access token; OkHttp drops it when the
     * route redirects to Google, and Coil keeps the images in its memory and disk caches.
     */
    val imageLoader: ImageLoader by lazy {
        ImageLoader.Builder(appContext)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { authedClient })) }
            .build()
    }

    val authApi: AuthApi by lazy { publicRetrofit.create(AuthApi::class.java) }
    val meApi: MeApi by lazy { retrofit.create(MeApi::class.java) }

    val locationProvider: LocationProvider by lazy { FusedLocationProvider(appContext) }

    val placesRepository: PlacesRepository by lazy {
        RemotePlacesRepository(retrofit.create(PlacesApi::class.java), locationProvider)
    }

    val recognitionRepository: RecognitionRepository by lazy {
        RemoteRecognitionRepository(retrofit.create(RecognitionApi::class.java))
    }

    val tripsRepository: TripsRepository by lazy { RemoteTripsRepository(retrofit.create(TripsApi::class.java)) }

    val tripChecklistRepository by lazy { TripChecklistRepository(retrofit.create(TripChecklistApi::class.java)) }
    val tripVisits by lazy { TripVisits(appContext) }

    val emergencyContactsRepository: EmergencyContactsRepository by lazy {
        RemoteEmergencyContactsRepository(
            retrofit.create(EmergencyContactsApi::class.java),
            DataStoreContactsCache(appContext.contactsDataStore, ApiClient.json),
        )
    }

    val authRepository: AuthRepository by lazy { RemoteAuthRepository(authApi, meApi, session, appScope) }

    /**
     * Called once when the app starts: reads the saved session, then loads the account
     * behind it. Offline, the session stays and the account loads on the next request.
     */
    fun start() {
        appScope.launch {
            session.restore()
            if (session.state.value is SessionState.SignedIn) authRepository.refreshAccount()
        }
        // The emergency contacts follow the session: loaded (copy first, then the server)
        // when someone is signed in, removed from the phone when they sign out.
        appScope.launch {
            session.state
                .filter { it !is SessionState.Restoring }
                .map { it is SessionState.SignedIn }
                .distinctUntilChanged()
                .collect { signedIn ->
                    if (signedIn) emergencyContactsRepository.sync() else emergencyContactsRepository.clearLocal()
                }
        }
    }
}
