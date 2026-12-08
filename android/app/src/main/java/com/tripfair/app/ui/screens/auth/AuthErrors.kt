package com.tripfair.app.ui.screens.auth

import androidx.annotation.StringRes
import com.tripfair.app.R
import com.tripfair.app.data.auth.AuthError
import com.tripfair.app.data.auth.AuthValidation

// Field checks shared by the account screens; each returns the message to show, or null if the input is fine.

/** String resource for what is wrong with an email or phone number, or null when it is valid. */
@StringRes
internal fun contactError(contact: String): Int? = when {
    contact.isBlank() -> R.string.auth_error_contact_required
    !AuthValidation.isContact(contact) -> R.string.auth_error_contact_invalid
    else -> null
}

/** Sign-up and password reset send the code by email only, so a phone number is refused here. */
@StringRes
internal fun emailError(email: String): Int? = when {
    email.isBlank() -> R.string.auth_error_email_required
    !AuthValidation.isEmail(email) -> R.string.auth_error_email_invalid
    else -> null
}

/** String resource for a new password that breaks the password rules, or null. */
@StringRes
internal fun newPasswordError(password: String): Int? = when {
    password.isEmpty() -> R.string.auth_error_password_required
    !AuthValidation.isPassword(password) -> R.string.auth_error_password_rule
    else -> null
}

/** String resource when the confirmation is empty or differs from [password], or null. */
@StringRes
internal fun confirmPasswordError(password: String, confirm: String): Int? = when {
    confirm.isEmpty() -> R.string.auth_error_confirm_required
    confirm != password -> R.string.auth_error_password_mismatch
    else -> null
}

/** String resource that explains this error to the user. */
@StringRes
internal fun AuthError.message(): Int = when (this) {
    AuthError.WrongCredentials -> R.string.auth_error_wrong_credentials
    AuthError.AccountExists -> R.string.auth_error_account_exists
    AuthError.AccountNotFound -> R.string.auth_error_account_not_found
    AuthError.WrongCode -> R.string.auth_error_code_wrong
    AuthError.CodeExpired -> R.string.auth_error_code_expired
    AuthError.NoPendingCode -> R.string.auth_error_session
    AuthError.CodeLocked -> R.string.auth_error_code_locked
    AuthError.ResendTooSoon -> R.string.auth_error_resend_too_soon
    AuthError.CodeDeliveryFailed -> R.string.auth_error_code_delivery
    AuthError.TooManyRequests -> R.string.auth_error_too_many
    AuthError.Network -> R.string.error_network
    AuthError.Unexpected -> R.string.error_unexpected
}
