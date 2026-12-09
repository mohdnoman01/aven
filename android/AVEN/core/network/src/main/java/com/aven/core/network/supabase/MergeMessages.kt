package com.aven.core.network.supabase

internal fun mergeMessages(
    current: List<SupabaseMessage>,
    incoming: List<SupabaseMessage>
): List<SupabaseMessage> = (incoming + current)
    .distinctBy { it.id }
    .sortedBy { it.createdAt }
