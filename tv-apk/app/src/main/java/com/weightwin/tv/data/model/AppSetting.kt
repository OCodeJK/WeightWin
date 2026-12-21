package com.weightwin.tv.data.model

import kotlinx.serialization.Serializable

@Serializable
data class AppSetting(
    val key: String,
    val value: String
)
