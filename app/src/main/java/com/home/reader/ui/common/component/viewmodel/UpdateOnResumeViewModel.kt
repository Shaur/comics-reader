package com.home.reader.ui.common.component.viewmodel

import android.content.Context
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModel
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.home.reader.async.IssuesUpdatesWorker
import com.home.reader.async.IssuesUpdatesWorker.Companion.UPDATED_COMPLETION
import com.home.reader.async.IssuesUpdatesWorker.Companion.UPDATED_PAGES_COUNT
import com.home.reader.async.IssuesUpdatesWorker.Companion.UPDATED_SERIES_ID

class UpdateOnResumeViewModel(context: Context) : ViewModel() {

    private val workerManager = WorkManager.getInstance(context)

    fun refresh(onUpdate: (seriesId: Long, pagesCount: Int, completed: Boolean) -> Unit) {
        val workRequest = OneTimeWorkRequestBuilder<IssuesUpdatesWorker>()
            .setConstraints(Constraints(NetworkType.CONNECTED))
            .build()

        var updatesObserver: Observer<WorkInfo?>? = null
        updatesObserver = Observer { data ->
            if (data?.state != WorkInfo.State.SUCCEEDED) return@Observer
            onUpdate(
                data.progress.getLong(UPDATED_SERIES_ID, 0L),
                data.progress.getInt(UPDATED_PAGES_COUNT, 0),
                data.progress.getBoolean(UPDATED_COMPLETION, false)
            )

            updatesObserver?.let {
                workerManager.getWorkInfoByIdLiveData(workRequest.id)
                    .removeObserver(it)
            }
        }

        workerManager.getWorkInfoByIdLiveData(workRequest.id)
            .observeForever(updatesObserver)

        workerManager.enqueue(workRequest)
    }
}