package com.home.reader.ui.catalogue.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.home.reader.api.ApiHandler
import com.home.reader.api.dto.SeriesDto
import com.home.reader.async.SeriesPagingSource
import com.home.reader.utils.Constants.DEFAULT_PAGE_SIZE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class CatalogueViewModel(
    private val api: ApiHandler
) : ViewModel() {

    val seriesState: Flow<PagingData<SeriesDto>> = Pager(
        config = PagingConfig(
            pageSize = DEFAULT_PAGE_SIZE,
            enablePlaceholders = true
        ),
        pagingSourceFactory = { SeriesPagingSource(api::getAllSeries) },
    )
        .flow
        .cachedIn(viewModelScope)

    val weeklySeries: Flow<PagingData<SeriesDto>> = Pager(
        config = PagingConfig(
            pageSize = DEFAULT_PAGE_SIZE,
            enablePlaceholders = true
        ),
        pagingSourceFactory = { SeriesPagingSource(api::getWeeklySeries) },
    )
        .flow
        .cachedIn(viewModelScope)

    suspend fun updateSubscription(seriesId: Long, subscribed: Boolean): Boolean {
        return api.updateSubscription(seriesId, subscribed)
    }

    fun coverRequest(url: String, size: String = "ORIGINAL"): String = api.buildImageUrl(url, size)


}