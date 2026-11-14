package com.aven.core.network.supabase

class SupabaseAuthException(
    val serverMessage: String?,
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)

class SupabaseNetworkException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)
