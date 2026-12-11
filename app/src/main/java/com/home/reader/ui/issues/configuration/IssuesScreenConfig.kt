package com.home.reader.ui.issues.configuration

import kotlinx.serialization.Serializable

@Serializable
data class IssuesScreenConfig(
    val seriesId: Long,
    val seriesName: String,
    val subscribed: Boolean,
    val mode: Mode
) {
   enum class Mode {
       LOCAL, REMOTE
   }
}
