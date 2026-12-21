package com.weightwin.tv.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PlaylistItem(
    val id: String = "",
    @SerialName("image_url") val imageUrl: String,
    @SerialName("duration_seconds") val durationSeconds: Int = 10,
    val order: Int = 0
)
