package com.aven.core.data.mapper

import com.aven.core.model.Interest
import com.aven.core.model.ProfileSuggestion
import com.aven.core.network.supabase.SupabaseInterest
import com.aven.core.network.supabase.SupabaseProfileSuggestion

fun SupabaseInterest.toDomain(): Interest = Interest(
    id = id,
    name = label,
    category = ""
)

fun SupabaseProfileSuggestion.toDomain(): ProfileSuggestion = ProfileSuggestion(
    id = id,
    username = username,
    bio = bio,
    sharedInterestCount = sharedInterestCount,
    avatarUrl = avatarUrl
)
