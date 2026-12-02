package com.home.reader.ui.reader.viewmodel

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.request.ImageRequest
import com.home.reader.api.ApiHandler
import com.home.reader.persistence.repository.IssueRepository
import com.home.reader.ui.reader.configuration.ReaderConfig
import com.home.reader.ui.reader.configuration.ReaderConfig.ReaderMode
import com.home.reader.ui.reader.state.ReaderState
import com.home.reader.utils.resolve
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileNotFoundException

class ReaderViewModel(
    context: Context,
    private val issueRepository: IssueRepository,
    private val api: ApiHandler
) : ViewModel() {

    val state = mutableStateOf(
        ReaderState(currentPage = 0, lastPage = 0)
    )

    private val contentDir = context.filesDir

    private var files: List<File> = listOf()

    private val imageRequestBuilder = ImageRequest.Builder(context)

    private fun loadLocalPage(issueId: Long, page: Int): File {
        val issueDir = contentDir.resolve(issueId)
        if (files.isEmpty()) {
            val comparator = compareBy<File> { it.nameWithoutExtension.length }.then(naturalOrder())
            files = issueDir.listFiles()?.sortedWith(comparator) ?: listOf()
        }

        return files.getOrNull(page) ?: throw FileNotFoundException("File $issueId, $page not found")
    }

    fun requestPage(page: Int): ImageRequest.Builder {
        val issueId = state.value.getFileSourceId()

        if (state.value.mode == ReaderMode.REMOTE) {
            return imageRequestBuilder
                .data(api.buildImageUrl("/pages/$issueId/$page"))
        }

        return imageRequestBuilder
            .data(loadLocalPage(issueId, page))
    }

    fun initState(config: ReaderConfig) {
        val mode = with(config) {
            if (id != null && externalId != null) {
                ReaderMode.CACHED
            } else if (id != null) {
                ReaderMode.LOCAL
            } else {
                ReaderMode.REMOTE
            }
        }

        state.value = ReaderState(
            id = config.id,
            externalId = config.externalId,
            currentPage = config.currentPage,
            lastPage = config.lastPage,
            mode = mode
        )
    }

    fun updateCurrentPage(page: Int) {
        state.value = state.value.copy(currentPage = page)
        viewModelScope.launch(Dispatchers.IO) {
            when (state.value.mode) {
                ReaderMode.REMOTE -> {
                    try {
                        api.updateProgress(state.value.externalId!!, page)
                    } catch (_: Exception) {
                        //TODO save to database and post later
                    }
                }
                ReaderMode.LOCAL -> issueRepository.updateState(state.value.id!!, page)
                ReaderMode.CACHED -> {
                    try {
                        api.updateProgress(state.value.externalId!!, page)
                    } catch (_: Exception) {
                        //TODO save to database and post later
                    }

                    issueRepository.updateState(state.value.id!!, page)
                }
            }
        }
    }

    private fun nextPage(action: (Int) -> Unit) {
        val currentPage = state.value.currentPage
        if (currentPage == state.value.lastPage) return

        state.value = state.value.copy(currentPage = currentPage + 1)
        action(state.value.currentPage)
    }

    private fun prevPage(action: (Int) -> Unit) {
        val currentPage = state.value.currentPage
        if (currentPage == 0) return

        state.value = state.value.copy(currentPage = currentPage - 1)
        action.invoke(state.value.currentPage)
    }

    fun resolveClick(width: Float, x: Float, action: (Int) -> Unit) {
        if (x < width / 2 && state.value.currentPage > 0) {
            prevPage(action)
        } else if (x > width / 2 && state.value.currentPage != state.value.lastPage) {
            nextPage(action)
        }
    }

    fun resolverFiller() {
        if (state.value.filler == ReaderState.Filler.MAX_HEIGHT) {
            state.value = state.value.copy(filler = ReaderState.Filler.MAX_WIDTH)
        } else {
            state.value = state.value.copy(filler = ReaderState.Filler.MAX_HEIGHT)
        }
    }

}