package com.tripfair.app.navigation

import androidx.navigation3.runtime.NavKey
import com.tripfair.app.data.trips.TripDraft
import kotlinx.serialization.Serializable

// One route per screen. @Serializable lets the back stack survive rotation and process death.

// 01 Authentication

/** "Đăng nhập"; the start screen when there is no session. */
@Serializable
data object Login : NavKey

/** "Đăng ký": name, email or phone, and password. */
@Serializable
data object Register : NavKey

/** "Quên mật khẩu": asks where to send the reset code. */
@Serializable
data object ForgotPassword : NavKey

/** Why the code was sent: decides where "Xác thực mã" goes next. */
@Serializable
enum class OtpPurpose { Register, ResetPassword }

/** "Xác thực mã": the 6-digit code sent by email or SMS. */
@Serializable
data class OtpVerification(val purpose: OtpPurpose) : NavKey

/** "Mật khẩu mới", after a reset code was verified. */
@Serializable
data object NewPassword : NavKey

// Main tabs

/** "Trang chủ" tab. */
@Serializable
data object Home : NavKey

/** "Chuyến đi" tab. */
@Serializable
data object Trips : NavKey

/** "Yêu thích" tab. */
@Serializable
data object Favorites : NavKey

/** "Tôi" tab. */
@Serializable
data object Profile : NavKey

// 02 Explore & search

/** Search box with suggestions while typing and recent searches. */
@Serializable
data object Search : NavKey

/** Results of a search for [query]. */
@Serializable
data class SearchResults(val query: String) : NavKey

/** "Lịch sử tìm kiếm". */
@Serializable
data object SearchHistory : NavKey

/** One place. [sessionToken] ends the Autocomplete session that found it, so Google bills them together. */
@Serializable
data class PlaceDetail(
    val placeId: String,
    val sessionToken: String? = null,
    val searchQuery: String? = null,
) : NavKey

/** Google reviews of the place with [placeId]. */
@Serializable
data class PlaceReviews(val placeId: String) : NavKey

// 08 Profile & favorites

/** "Chỉnh sửa hồ sơ". */
@Serializable
data object EditProfile : NavKey

/** "Cài đặt". */
@Serializable
data object Settings : NavKey

/** "Xóa tài khoản", required by Google Play. */
@Serializable
data object DeleteAccount : NavKey

/** "Hỗ trợ": answers to common questions. */
@Serializable
data object Support : NavKey

/** "Chính sách quyền riêng tư". */
@Serializable
data object PrivacyPolicyPage : NavKey

/** "Điều khoản sử dụng". */
@Serializable
data object TermsPage : NavKey

// 03 Groups & members

/** Names the group of a trip drafted in "Tạo chuyến đi". */
@Serializable
data class CreateGroup(val draft: TripDraft) : NavKey

/** "Tham gia nhóm": enter an invite code. */
@Serializable
data object JoinGroup : NavKey

/** Last step of joining: the budget and interests sent with [inviteCode]. */
@Serializable
data class JoinGroupBudget(val inviteCode: String) : NavKey

/** Invite code and share sheet of a group trip. */
@Serializable
data class InviteFriends(val tripId: Int) : NavKey

/** Members, budgets and the next step of a group trip. */
@Serializable
data class GroupPlan(val tripId: Int) : NavKey

/** Change the user's own budget and interests in a trip. */
@Serializable
data class EditBudget(val tripId: Int) : NavKey

// 04 Votes

/** Choose a trip whose ballot the place with [placeId] is added to. */
@Serializable
data class AddToGroupVote(val placeId: String) : NavKey

/** Ballot results of a trip. */
@Serializable
data class VoteList(val tripId: Int) : NavKey

/** Vote on a trip's options and send the ballot. */
@Serializable
data class Ballot(val tripId: Int) : NavKey

/** "Mô tả nhu cầu" of a trip. */
@Serializable
data class Needs(val tripId: Int) : NavKey

/** Owner's trip setup: name, dates, daily window, transport, companions. */
@Serializable
data class TripSettings(val tripId: Int) : NavKey

// 05 Trip & optimization, 10 Solo trip & lodging

/** "Tạo chuyến đi" form. */
@Serializable
data object CreateTrip : NavKey

/** [group] decides where the optimizer goes next: the fairness result or the itinerary. */
@Serializable
data class LodgingChoice(val tripId: Int, val group: Boolean, val revisit: Boolean = false) : NavKey

/** Waits while the planner runs; [group] decides where it goes next. */
@Serializable
data class Optimizing(val tripId: Int, val group: Boolean) : NavKey

/** Fairness result of a group plan: what each member spends and how satisfied they are. */
@Serializable
data class OptimizationResult(val tripId: Int) : NavKey

/** The itinerary, day by day. */
@Serializable
data class DayItinerary(val tripId: Int) : NavKey

@Serializable
data class TravelMode(val tripId: Int) : NavKey

/** Retired route retained so a back stack saved by an earlier build can be restored. */
@Serializable
data class TripChecklist(val tripId: Int) : NavKey

/** Owner edits the order of places (self-designed itinerary). */
@Serializable
data class ItineraryEditor(val tripId: Int) : NavKey

/** Search used to pick a place for the itinerary being edited. */
@Serializable
data class PickPlace(val city: String? = null) : NavKey

// 06 Camera & SOS

/** Take or pick a photo to recognize a landmark. */
@Serializable
data object CameraScan : NavKey

/** Places that match the recognized photo. */
@Serializable
data object RecognitionResult : NavKey

/** SOS: share the location with emergency contacts or call a hotline. */
@Serializable
data object Sos : NavKey

/** "Liên hệ khẩn cấp" list. */
@Serializable
data object EmergencyContacts : NavKey

/** Adds a contact, or edits the one with [contactId]. */
@Serializable
data class ContactForm(val contactId: Int? = null) : NavKey
