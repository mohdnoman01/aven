package com.aven.core.data.error

import com.aven.core.common.result.AppError
import com.aven.core.network.supabase.SupabaseAuthException
import com.aven.core.network.supabase.SupabaseNetworkException

fun Throwable.toAppError(): AppError = when (this) {
    is SupabaseNetworkException -> AppError.NetworkError(
        message = "Could not reach the server. Check your connection and try again."
    )
    is SupabaseAuthException -> AppError.AuthError(
        authMessage(listOfNotNull(serverMessage, message).joinToString(" "))
    )
    else -> AppError.UnknownError(safeUnknownMessage(message))
}

// Unknown throwables never surface raw text: exception messages can embed
// request headers, tokens or signed URLs. Known cases map above; the rest
// use one generic line.
private fun safeUnknownMessage(raw: String?): String = "An unexpected error occurred."

private fun authMessage(raw: String?): String {
    val message = raw.orEmpty().lowercase()
    return when {
        "invalid login credentials" in message -> "Incorrect email or password."
        "email not confirmed" in message -> "Please verify your email before signing in."
        "user already registered" in message || "already registered" in message ->
            "An account with this email already exists."
        "username_taken" in message ||
            ("duplicate key" in message && "username" in message) ->
            "That username is taken. Try another one."
        "duplicate key" in message && "friendship" in message ->
            "Friend request already exists."
        "duplicate key" in message ->
            "Something went wrong on our side. Please try again."
        "invalid_username" in message ->
            "Use 3-24 lowercase letters, numbers or underscores."
        "username_changed_recently" in message ->
            "You can change your username once every 30 days."
        "friendship_required" in message -> "Add them as a friend first."
        "invalid_friend" in message -> "That user is not available."
        "password should be at least" in message || "weak password" in message ->
            "Use a password with at least 8 characters."
        "only request this after" in message || "rate limit" in message || "rate_limit" in message ->
            "Too many attempts. Please wait and try again."
        "create_or_get_direct_room" in message ->
            "Direct messages are temporarily unavailable. Please try again later."
        "invalid_friend_request" in message -> "That request could not be sent."
        "invalid_follow_request" in message -> "That follow could not be sent."
        "target_not_found" in message -> "That content is no longer available."
        "invalid_report" in message -> "That report could not be sent."
        "not_room_admin" in message -> "Only room admins can do that."
        "not_room_owner" in message -> "Only the room owner can do that."
        "platform_room_readonly" in message -> "This room is managed by AVEN."
        "cannot_remove_member" in message || "cannot_ban_member" in message ->
            "That member cannot be removed by you."
        "invalid_role" in message || "invalid_role_change" in message ->
            "That role change is not allowed."
        "invalid_room_description" in message -> "Keep the description under 280 characters."
        "invalid_room_rules" in message -> "Keep the rules under 600 characters."
        "invalid_room_tags" in message -> "Use up to 5 short tags (letters, numbers, underscores)."
        "community_not_found" in message -> "That community is no longer available."
        "message_not_found" in message -> "That message is no longer available."
        "user_not_found" in message -> "That user is no longer available."
        "invalid_room_name" in message -> "Use a room name between 1 and 80 characters."
        "invalid_room_type" in message -> "This room type is not available."
        "invalid_community_name" in message -> "Use 3-60 letters, numbers or underscores."
        "community_name_taken" in message -> "A community with that name already exists."
        "invalid_community" in message -> "Choose a valid interest for this room."
        "create_room" in message ->
            "Rooms are temporarily unavailable. Please try again later."
        "pgrst202" in message || "schema cache" in message || "could not find the function" in message ->
            "Signup is temporarily unavailable. Please try again later."
        "token has expired" in message || "invalid otp" in message ->
            "That code is invalid or expired. Request a new one."
        "signups not allowed" in message -> "New signups are currently disabled."
        "email address is invalid" in message || "unable to validate email" in message ->
            "Enter a valid email address."
        "database error" in message || "error sending confirmation email" in message ->
            "Something went wrong on our side. Please try again."
        else -> "Something went wrong. Please try again."
    }
}
