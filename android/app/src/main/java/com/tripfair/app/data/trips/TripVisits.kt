package com.tripfair.app.data.trips

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.tripVisitsDataStore by preferencesDataStore(name = "trip_visits")

class TripVisits(context: Context) {
    private val store = context.applicationContext.tripVisitsDataStore

    fun visited(tripId: Int, memberId: Int) = store.data.map { preferences ->
        preferences[key(tripId, memberId)].orEmpty()
    }

    suspend fun setVisited(tripId: Int, memberId: Int, stopKey: String, visited: Boolean) {
        val preference = key(tripId, memberId)
        store.edit { values ->
            val current = values[preference].orEmpty()
            values[preference] = if (visited) current + stopKey else current - stopKey
        }
    }

    private fun key(tripId: Int, memberId: Int) = stringSetPreferencesKey("visited_${tripId}_${memberId}")
}
