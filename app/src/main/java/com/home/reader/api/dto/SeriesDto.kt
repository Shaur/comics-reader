package com.home.reader.api.dto

import com.google.gson.annotations.SerializedName

data class SeriesDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String,
    @SerializedName("publisher") val publisher: String,
    @SerializedName("issuesCount") val issuesCount: Int,
    @SerializedName("completedIssuesCount") val completedIssuesCount: Int,
    @SerializedName("cover") val cover: String,
    @SerializedName("subscribed") val subscribed: Boolean = false
)