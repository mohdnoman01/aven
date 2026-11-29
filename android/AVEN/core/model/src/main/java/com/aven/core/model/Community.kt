package com.aven.core.model

data class Community(
    val id: String,
    val name: String,
    val description: String,
    val imageUrl: String? = null,
    val memberCount: Int = 0,
    val isPrivate: Boolean = false,
    val interests: List<String> = emptyList()
)
