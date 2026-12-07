package com.home.reader.ui.catalogue.viewmodel

import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.home.reader.api.ApiHandler
import com.home.reader.api.dto.IssueDto
import com.home.reader.api.dto.SeriesDto
import com.home.reader.async.DownloadIssueWorker
import com.home.reader.async.SeriesPagingSource
import com.home.reader.persistence.repository.IssueRepository
import com.home.reader.utils.Constants.DEFAULT_PAGE_SIZE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class CatalogueViewModel(
    context: Context,
    private val api: ApiHandler,
    private val issueRepository: IssueRepository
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

    var issuesState = mutableStateOf<List<IssueDto>>(listOf())

    var stale = mutableStateOf(false)

    var completedIssuesCount = mutableStateOf<Int?>(null)
    var downloadProgress = mutableStateOf<Map<Long, Float>>(mapOf())
    var cached = mutableStateOf<Map<Long, Boolean>>(mapOf())

    private val workerManager = WorkManager.getInstance(context)

    fun refreshIssuesState(seriesId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            issuesState.value = try {
                api.getIssues(seriesId)
            } catch (_: Exception) {
                listOf()
            }

            val ids = issuesState.value.map { it.id }.toSet()
            cached.value = issueRepository.getCached(ids).associate { it.externalId!! to true }
        }
    }

    fun coverRequest(url: String, size: String = "ORIGINAL"): String = api.buildImageUrl(url, size)

    fun checkStale(seriesId: Long, callback: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val newState = api.getSeries(seriesId)
                stale.value = completedIssuesCount.value != newState.completedIssuesCount
            } catch (e: Exception) {
                Log.w("CatalogueViewModel", "Stale check failed", e)
            } finally {
                callback()
            }
        }
    }

    fun download(seriesId: Long, issueId: Long) {
        val data = Data.Builder()
            .putLong(DownloadIssueWorker.DOWNLOAD_WORKER_SERIES_ID, seriesId)
            .putLong(DownloadIssueWorker.DOWNLOAD_WORKER_ISSUE_ID, issueId)
            .build()

        val downloadIssueWorkerRequest = OneTimeWorkRequestBuilder<DownloadIssueWorker>()
            .setInputData(data)
            .build()

        val liveData = workerManager.getWorkInfoByIdLiveData(downloadIssueWorkerRequest.id)

        val observer = DownloadIssueObserver(
            onFinish = { instance ->
                liveData
                    .removeObserver(instance)
            },
            onProgress = { issueId, progress, isFinished ->
                if (isFinished) {
                    cached.value += (issueId to true)
                }

                downloadProgress.value += (issueId to progress)
            }
        )

        liveData.observeForever(observer)

        workerManager.enqueue(downloadIssueWorkerRequest)
    }

    private class DownloadIssueObserver(
        private val onFinish: (observer: Observer<WorkInfo?>) -> Unit,
        private val onProgress: (issue: Long, progress: Float, isFinished: Boolean) -> Unit
    ) : Observer<WorkInfo?> {

        override fun onChanged(value: WorkInfo?) {
            if (value == null) return

            val issueId = value.progress.getLong(DownloadIssueWorker.DOWNLOAD_WORKER_ISSUE_ID, 0)
            val progress = value.progress.getFloat(DownloadIssueWorker.DOWNLOAD_WORKER_PROGRESS, 0f)

            onProgress(issueId, progress, false)
            Log.i("Downloading", "$issueId $progress ${value.state}")
            if (value.state == WorkInfo.State.SUCCEEDED) {
                onProgress(issueId, 1f, true)
                onFinish(this)
            }
        }

    }

}