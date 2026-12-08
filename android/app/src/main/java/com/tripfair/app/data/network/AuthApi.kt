package com.tripfair.app.data.network

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.PATCH
import retrofit2.http.POST

// Requests and responses of backend/src/auth and backend/src/users (field names match the API).

/** Body of POST /auth/register; [contact] is an email or a phone number. */
@Serializable
data class RegisterRequest(val fullName: String, val contact: String, val password: String)

/** The 6-digit code sent to [contact]. */
@Serializable
data class VerifyCodeRequest(val contact: String, val code: String)

/** [purpose] is `REGISTER` or `RESET_PASSWORD`. */
@Serializable
data class ResendCodeRequest(val contact: String, val purpose: String)

/** Body of POST /auth/login. */
@Serializable
data class LoginRequest(val contact: String, val password: String)

/** Body of POST /auth/password/forgot. */
@Serializable
data class ContactRequest(val contact: String)

/** Body of POST /auth/refresh and /auth/logout. */
@Serializable
data class RefreshRequest(val refreshToken: String)

/** Body of POST /auth/password/reset: the token from the verified code and the new password. */
@Serializable
data class ResetPasswordRequest(val resetToken: String, val password: String)

/** Body of PATCH /me. */
@Serializable
data class UpdateProfileRequest(val fullName: String)

/** Body of DELETE /me: the password, asked again. */
@Serializable
data class DeleteAccountRequest(val password: String)

/** Where a code went: [channel] is `EMAIL` or `SMS`, [sentTo] the normalized contact. */
@Serializable
data class CodeSentResponse(
    val channel: String,
    val sentTo: String,
    val expiresInSeconds: Int,
    val resendInSeconds: Int,
)

/** The signed-in user's account. */
@Serializable
data class UserResponse(
    val id: Int,
    val fullName: String,
    val email: String? = null,
    val phone: String? = null,
)

/** New tokens from a refresh; [expiresIn] is the access token's lifetime in seconds. */
@Serializable
data class TokensResponse(val accessToken: String, val refreshToken: String, val expiresIn: Int)

/** A new session: tokens plus the user. */
@Serializable
data class SessionResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Int,
    val user: UserResponse,
)

/** Short-lived token that allows setting a new password once. */
@Serializable
data class ResetTokenResponse(val resetToken: String, val expiresInSeconds: Int)

/** Routes under `auth/`: no access token needed. */
interface AuthApi {
    /** Starts sign-up and sends a code; the account exists once the code is verified. */
    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): CodeSentResponse

    /** Verifies the sign-up code and signs the user in. */
    @POST("auth/register/verify")
    suspend fun verifyRegistration(@Body body: VerifyCodeRequest): SessionResponse

    /** Sends a new code (allowed once a minute). */
    @POST("auth/code/resend")
    suspend fun resendCode(@Body body: ResendCodeRequest): CodeSentResponse

    /** Signs in with email or phone and password. */
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): SessionResponse

    /** Trades the refresh token for new tokens; the old refresh token stops working. */
    @POST("auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): TokensResponse

    /** Revokes the refresh token. */
    @POST("auth/logout")
    suspend fun logout(@Body body: RefreshRequest)

    /** Sends a reset code to the contact. */
    @POST("auth/password/forgot")
    suspend fun forgotPassword(@Body body: ContactRequest): CodeSentResponse

    /** Verifies the reset code and returns a reset token. */
    @POST("auth/password/verify")
    suspend fun verifyPasswordReset(@Body body: VerifyCodeRequest): ResetTokenResponse

    /** Sets the new password with the reset token. */
    @POST("auth/password/reset")
    suspend fun resetPassword(@Body body: ResetPasswordRequest)
}

/** `/me`: the signed-in user's own account (needs the access token). */
interface MeApi {
    /** The signed-in user. */
    @GET("me")
    suspend fun profile(): UserResponse

    /** Changes the user's name. */
    @PATCH("me")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): UserResponse

    /** Deletes the account; the password is asked again. DELETE with a body needs @HTTP. */
    @HTTP(method = "DELETE", path = "me", hasBody = true)
    suspend fun deleteAccount(@Body body: DeleteAccountRequest)
}
