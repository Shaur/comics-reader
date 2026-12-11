package com.home.reader.ui.issues.viewmodel

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.home.reader.api.ApiHandler
import com.home.reader.async.DownloadIssueWorker
import com.home.reader.component.dto.IssueDto
import com.home.reader.persistence.entity.Issue
import com.home.reader.persistence.repository.IssueRepository
import com.home.reader.ui.issues.configuration.IssuesScreenConfig
import com.home.reader.ui.issues.configuration.IssuesScreenConfig.Mode
import com.home.reader.utils.coversPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.collections.plus
import kotlin.io.path.absolutePathString

class IssuesViewModel(
    context: Context,
    private val api: ApiHandler,
    private val repository: IssueRepository
) : ViewModel() {

    var state = mutableStateOf(listOf<IssueDto>())

    var stateConfig = mutableStateOf(
        IssuesScreenConfig(0L, "", false, Mode.LOCAL)
    )

    private val coversDir = context.coversPath()
    private val dataDir = context.filesDir

    var downloadProgress = mutableStateOf<Map<Long, Float>>(mapOf())
    var cached = mutableStateOf<Set<Long>>(setOf())

    private val workerManager = WorkManager.getInstance(context)

    fun initState(config: IssuesScreenConfig) {
        stateConfig.value = config
    }

    fun removeIssue(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.delete(id)
            dataDir.resolve(id.toString()).deleteRecursively()
            refresh(stateConfig.value.seriesId)
        }
    }

    fun removeDownloaded(externalId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val issue = repository.getCached(setOf(externalId))
                .firstOrNull() ?: return@launch

            removeIssue(issue.id!!)
        }
    }

    suspend fun refresh(seriesId: Long) {
        if (stateConfig.value.mode == Mode.REMOTE) {
            refreshRemote(seriesId)
        } else {
            refreshLocal(seriesId)
        }
    }

    private suspend fun refreshRemote(seriesId: Long) {
        state.value = api.getIssues(seriesId)
            .map { item ->
                IssueDto(
                    id = null,
                    externalId = item.id,
                    issue = item.number,
                    seriesName = stateConfig.value.seriesName,
                    pagesCount = item.pagesCount,
                    currentPage = item.currentPage,
                    coverPath = api.buildImageUrl("/pages/${item.id}/0", "SMALL")
                )
            }

        val externalIds = state.value.mapNotNull { it.externalId }.toSet()
        cached.value = repository.getCached(externalIds).mapNotNull { it.externalId }.toSet()
    }

    private suspend fun refreshLocal(seriesId: Long) {
        val (series, issues) = repository.findAllBySeriesId(seriesId)
        val name = series.name

        val comparator = compareBy<Issue> { it.issue.length }.then(naturalOrder())
        state.value = issues.sortedWith(comparator).map {
            IssueDto(
                id = it.id!!,
                externalId = it.externalId,
                issue = it.issue,
                seriesName = name,
                pagesCount = it.pagesCount,
                currentPage = it.currentPage,
                coverPath = coversDir.resolve("${it.id!!}.jpg").absolutePathString()
            )
        }
    }

    fun renameIssue(id: Long, issue: String) {
        viewModelScope.launch {
            val issueDto = state.value.first { it.id == id }
            if (issueDto.issue == issue) return@launch

            repository.updateIssue(id, issue)

            val filtered = state.value.filter { it.id != id }
            state.value = buildList {
                addAll(filtered)
                add(issueDto.copy(issue = issue))
            }
        }
    }

    fun download(issueId: Long) {
        val data = Data.Builder()
            .putLong(DownloadIssueWorker.DOWNLOAD_WORKER_SERIES_ID, stateConfig.value.seriesId)
            .putLong(DownloadIssueWorker.DOWNLOAD_WORKER_ISSUE_ID, issueId)
            .build()

        val downloadIssueWorkerRequest = OneTimeWorkRequestBuilder<DownloadIssueWorker>()
            .setInputData(data)
            .build()

        val liveData = workerManager.getWorkInfoByIdLiveData(downloadIssueWorkerRequest.id)

        val observer = DownloadIssueObserver(
            onFinish = { issueId, instance ->
                liveData.removeObserver(instance)
                viewModelScope.launch {
                    val issue = repository.findById(issueId) ?: return@launch

                    cached.value += issue.externalId!!
                    downloadProgress.value -= issue.externalId!!
                }
            },
            onProgress = { issueId, progress ->
                downloadProgress.value += (issueId to progress)
            }
        )

        liveData.observeForever(observer)

        workerManager.enqueue(downloadIssueWorkerRequest)
    }

    suspend fun updateSubscription(seriesId: Long, subscribed: Boolean): Boolean {
        return api.updateSubscription(seriesId, subscribed)
    }

    private class DownloadIssueObserver(
        private val onFinish: (issueId: Long, observer: Observer<WorkInfo?>) -> Unit,
        private val onProgress: (issue: Long, progress: Float) -> Unit
    ) : Observer<WorkInfo?> {

        override fun onChanged(value: WorkInfo?) {
            if (value == null) return

            if (value.state == WorkInfo.State.RUNNING) {
                val issueId = value.progress.getLong(DownloadIssueWorker.DOWNLOAD_WORKER_ISSUE_ID, 0)
                val progress = value.progress.getFloat(DownloadIssueWorker.DOWNLOAD_WORKER_PROGRESS, 0f)

                onProgress(issueId, progress)
            }

            if (value.state == WorkInfo.State.SUCCEEDED) {
                val finishedIssueId = value.outputData.getLong(DownloadIssueWorker.DOWNLOAD_WORKER_ISSUE_ID, 0)
                onFinish(finishedIssueId, this)
            }
        }

    }

}