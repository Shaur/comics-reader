package com.home.reader.component.dto

data class IssueDto(
    val id: Long?,
    val issue: String,
    val seriesName: String,
    val externalId: Long? = null,
    val pagesCount: Int = 0,
    val currentPage: Int = 0,
    val coverPath: String = ""
) {
    fun getStatus(isCached: (id: Long) -> Boolean): IssueStatus {
        return if (id != null && externalId == null) {
            IssueStatus.LOCAL
        } else if (externalId != null && isCached(externalId)) {
            IssueStatus.CACHED
        } else {
            IssueStatus.REMOTE
        }
    }
}
