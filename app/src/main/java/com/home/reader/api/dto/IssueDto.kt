package com.home.reader.api.dto

import com.google.gson.annotations.SerializedName
import java.util.Date

data class IssueDto(

    @SerializedName("id") val id: Long,

    @SerializedName("number") val number: String,

    @SerializedName("summary") val summary: String = "",

    @SerializedName("seriesId") val seriesId: Long,

    @SerializedName("pagesCount") val pagesCount: Int,

    @SerializedName("currentPage") val currentPage: Int = 0,

    @SerializedName("publicationDate") val publicationDate: Date
)

