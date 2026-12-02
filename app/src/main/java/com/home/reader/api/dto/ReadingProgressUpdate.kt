package com.home.reader.api.dto

import com.google.gson.annotations.SerializedName

data class ReadingProgressUpdate(
    @SerializedName("currentPage") val currentPage: Int,
    @SerializedName("updateTime") val updateTime: Long
)
