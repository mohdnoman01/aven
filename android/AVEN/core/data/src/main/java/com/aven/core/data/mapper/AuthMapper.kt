package com.aven.core.data.mapper

import com.aven.core.model.User
import com.aven.core.network.supabase.SupabaseUser

fun SupabaseUser.toDomain(): User = User(
    id = id,
    username = username ?: "user_${id.take(8)}",
    email = email.orEmpty()
)
