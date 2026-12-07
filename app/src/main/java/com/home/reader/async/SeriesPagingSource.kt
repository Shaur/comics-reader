package com.home.reader.async

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.home.reader.api.ApiHandler
import com.home.reader.api.dto.SeriesBatchDto
import com.home.reader.api.dto.SeriesDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SeriesPagingSource(private val loader: suspend (Int, String?) -> SeriesBatchDto) : PagingSource<String, SeriesDto>() {

    override fun getRefreshKey(state: PagingState<String, SeriesDto>): String? {
        return null
    }

    override suspend fun load(params: LoadParams<String>): LoadResult<String, SeriesDto> {
        try {
            val batch = withContext(Dispatchers.IO) {
                loader(params.loadSize, params.key)
            }

            return LoadResult.Page(
                data = batch.items,
                prevKey = null,
                nextKey = batch.next
            )
        } catch (ex: Exception) {
            return LoadResult.Error(ex)
        }
    }

}