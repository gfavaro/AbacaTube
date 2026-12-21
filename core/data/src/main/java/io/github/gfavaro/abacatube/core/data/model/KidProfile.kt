package io.github.gfavaro.abacatube.core.data.model

data class KidProfile(
    val id: String,
    val parentAccountId: String,
    val name: String,
    val avatarUrl: String?,
    val dailyLimitMinutes: Int?,
    val sleepPlaylistId: String?,
    val createdAt: Long
)
