package com.home.reader.api.dto

import com.google.gson.annotations.SerializedName

data class SeriesBatchDto(
    @SerializedName("items") val items: List<SeriesDto>,
    @SerializedName("next") val next: String?
)
