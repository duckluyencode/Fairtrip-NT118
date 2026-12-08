package com.tripfair.app.data.contacts

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

/** The user's emergency contacts. */
@Serializable
data class EmergencyContactListDto(
    val items: List<EmergencyContact>,
    /** Most contacts the account can keep. */
    val limit: Int = 5,
)

/** Only the fields that are set are changed (nulls are left out of the JSON). */
@Serializable
data class ContactPatch(
    val name: String? = null,
    val relation: String? = null,
    val phone: String? = null,
    val receivesSos: Boolean? = null,
)

/** Routes under `me/emergency-contacts`, all with the access token. */
interface EmergencyContactsApi {
    /** Every contact of the user. */
    @GET("me/emergency-contacts")
    suspend fun list(): EmergencyContactListDto

    /** Adds a contact; the server rejects a sixth one. */
    @POST("me/emergency-contacts")
    suspend fun create(@Body body: ContactInput): EmergencyContact

    /** Changes the fields set in [body]. */
    @PATCH("me/emergency-contacts/{id}")
    suspend fun update(@Path("id") id: Int, @Body body: ContactPatch): EmergencyContact

    /** Removes a contact. */
    @DELETE("me/emergency-contacts/{id}")
    suspend fun delete(@Path("id") id: Int)
}
