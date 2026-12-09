package com.home.reader.ui.series.viewmodel

import android.content.Context
import android.net.Uri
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
import com.home.reader.async.ImportComicsWorker
import com.home.reader.async.ImportComicsWorker.Companion.IMPORT_WORKER_SERIES_ID_KEY
import com.home.reader.async.SeriesPagingSource
import com.home.reader.component.dto.SeriesDto
import com.home.reader.api.dto.SeriesDto as RemoteSeriesDto
import com.home.reader.persistence.entity.Issue
import com.home.reader.persistence.entity.Series
import com.home.reader.persistence.entity.User
import com.home.reader.persistence.repository.IssueRepository
import com.home.reader.persistence.repository.SeriesRepository
import com.home.reader.persistence.repository.UserRepository
import com.home.reader.utils.Constants.DEFAULT_PAGE_SIZE
import com.home.reader.utils.coversPath
import com.home.reader.utils.toNormalizedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.io.path.absolutePathString

class SeriesViewModel(
    context: Context,
    private val api: ApiHandler,
    private val repository: SeriesRepository,
    private val issueRepository: IssueRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    var localSeriesState = mutableStateOf(listOf<SeriesDto>())

    var unreadOnly = mutableStateOf(true)

    var subscribedSeriesState: Flow<PagingData<RemoteSeriesDto>> = Pager(
        config = PagingConfig(
            pageSize = DEFAULT_PAGE_SIZE,
            enablePlaceholders = true
        ),
        pagingSourceFactory = {
            SeriesPagingSource { limit, next ->
                api.getSubscribedSeries(limit, next, unreadOnly.value)
            }
        },
    )
        .flow
        .cachedIn(viewModelScope)
    var loginState = mutableStateOf<User?>(null)

    private val workerManager = WorkManager.getInstance(context)

    private val coversDir = context.coversPath()

    private var knownSucceededJobs: Set<UUID>? = null

    private val importResults by lazy {
        workerManager.getWorkInfosByTagLiveData(ImportComicsWorker.IMPORT_WORKER_TAG)
    }

    private val importResultsObserver: Observer<List<WorkInfo>> = Observer { infos ->
        val succeeded = infos.filter { it.state == WorkInfo.State.SUCCEEDED }
        val known = knownSucceededJobs
        knownSucceededJobs = succeeded.map { it.id }.toSet()

        if (known == null) return@Observer

        val fresh = succeeded.filter { it.id !in known }
        for (info in fresh) {
            val seriesId = info.outputData.getLong(IMPORT_WORKER_SERIES_ID_KEY, -1L)
            if (seriesId != -1L) {
                insertSeries(seriesId)
            }
        }
    }

    init {
        viewModelScope.launch {
            loginState.value = userRepository.get()
        }

        importResults.observeForever(importResultsObserver)
    }

    fun loadIssues(uris: List<Uri>) {
        for (uri in uris) {
            val data = Data.Builder()
                .putString(ImportComicsWorker.IMPORT_WORKER_URI_KEY, uri.toString())
                .build()

            val importComicsWorkerRequest = OneTimeWorkRequestBuilder<ImportComicsWorker>()
                .setInputData(data)
                .addTag(ImportComicsWorker.IMPORT_WORKER_TAG)
                .build()

            workerManager.enqueue(importComicsWorkerRequest)
        }
    }

    private fun insertSeries(seriesId: Long) {
        viewModelScope.launch {
            val (series, issues) = repository.getSeriesById(seriesId)
            val existsSeries = localSeriesState.value.find { it.id == seriesId }
            localSeriesState.value = buildList {
                if (existsSeries == null) {
                    add(convert(series, issues))
                    addAll(localSeriesState.value)
                } else {
                    add(convert(series, issues))
                    addAll(localSeriesState.value - existsSeries)
                }
            }
        }
    }

    fun updateCompletedIssue(seriesId: Long) {
        viewModelScope.launch {
            val existsSeries = localSeriesState.value.find { it.id == seriesId }
            localSeriesState.value = buildList {
                if (existsSeries != null) {
                    add(existsSeries.copy(completedIssues = existsSeries.completedIssues + 1))
                    addAll(localSeriesState.value - existsSeries)
                }
            }
        }
    }

    fun coverRequest(url: String, size: String = "ORIGINAL"): String = api.buildImageUrl(url, size)

    private fun convert(series: Series, issues: List<Issue>): SeriesDto {
        val sortedIssues = issues.sortedWith(
            compareBy<Issue> { it.issue.length }.then(naturalOrder())
        )
        return SeriesDto(
            id = series.id!!,
            name = series.name,
            issuesCount = issues.count(),
            completedIssues = issues.count { it.isRead() },
            coverPath = coversDir.resolve("${sortedIssues.last().id}.jpg").absolutePathString()
        )
    }

    fun refresh() {
        viewModelScope.launch {
            val all = repository.getAll()
                .filter { (_, issues) -> issues.isNotEmpty() }
                .map { (series, issues) -> convert(series, issues) }

            localSeriesState.value = all
        }
    }

    fun renameSeries(id: Long, name: String) {
        viewModelScope.launch {
            val series = repository.getSeriesByNormalizeName(name.toNormalizedName())
            if (series == null) {
                repository.updateSeriesName(id, name)
            } else {
                issueRepository.changeSeriesId(id, series.id!!)
                repository.deleteById(id)
            }

            val resolveId = series?.id ?: id
            val resolveSeries = repository.getSeriesById(resolveId)

            val ss = localSeriesState.value.filter { it.id != id || it.id != series?.id }
            localSeriesState.value = buildList {
                addAll(ss)
                add(convert(resolveSeries.series, resolveSeries.issues))
            }
        }

    }

    suspend fun updateSubscription(seriesId: Long, subscribed: Boolean): Boolean {
        return api.updateSubscription(seriesId, subscribed)
    }

    override fun onCleared() {
        importResults.removeObserver(importResultsObserver)
    }

}