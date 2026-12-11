package com.home.reader.ui.issues.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.sharp.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.sharp.Delete
import androidx.compose.material.icons.sharp.Download
import androidx.compose.material.icons.sharp.Edit
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.home.reader.component.dto.IssueDto
import com.home.reader.component.dto.IssueStatus
import com.home.reader.ui.AppViewModelProvider
import com.home.reader.ui.catalogue.component.ItemSize
import com.home.reader.ui.common.component.BottomSheetButton
import com.home.reader.ui.common.component.RemoveDialog
import com.home.reader.ui.common.component.RenameDialog
import com.home.reader.ui.issues.component.IssueItem
import com.home.reader.ui.issues.configuration.IssuesScreenConfig
import com.home.reader.ui.issues.viewmodel.IssuesViewModel
import com.home.reader.ui.reader.configuration.ReaderConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssuesScreen(
    viewModel: IssuesViewModel = viewModel(factory = AppViewModelProvider.Factory),
    config: IssuesScreenConfig,
    onBack: () -> Unit,
    onNavigateToReaderScreen: (config: ReaderConfig) -> Unit
) {
    val state by remember {
        viewModel.initState(config)
        viewModel.state
    }

    var showRemoveDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var selectedIssueState by remember { mutableStateOf<IssueDto?>(null) }
    var subscribed by remember { mutableStateOf(config.subscribed) }
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    val scope = rememberCoroutineScope()

    LifecycleResumeEffect(config.seriesId) {
        lifecycleScope.launch(Dispatchers.IO) {
            viewModel.refresh(config.seriesId)
        }
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(text = config.seriesName) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Sharp.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            subscribed = !subscribed
                            scope.launch(Dispatchers.IO) {
                                val ok = viewModel.updateSubscription(config.seriesId, subscribed)
                                if (!ok) {
                                    subscribed = !subscribed
                                }
                            }
                        },
                        modifier = Modifier.size(48.dp)

                    ) {
                        Icon(
                            imageVector = if (subscribed) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (subscribed) "Subscribed" else "Unsubscribed",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                },
                modifier = Modifier.background(Color.White)
            )
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(ItemSize.BIG.width),
            modifier = Modifier.padding(innerPadding)
        ) {
            items(state) {
                IssueItem(
                    issue = it,
                    downloadProgress = viewModel.downloadProgress.value[it.externalId] ?: 0f,
                    isCached = viewModel.cached.value.contains(it.externalId),
                    onClick = onNavigateToReaderScreen,
                    onLongClock = { id ->
                        selectedIssueState = id
                    }
                )
            }
        }
    }

    if (selectedIssueState != null) {
        val currentState = selectedIssueState!!
        ModalBottomSheet(
            onDismissRequest = { selectedIssueState = null },
            sheetState = sheetState,
            modifier = Modifier.widthIn(200.dp, 300.dp)
        ) {
            val issueStatus = currentState.getStatus(viewModel.cached.value::contains)

            IssueItem(
                issue = currentState,
                isCached = false,
                downloadProgress = 0f,
                onClick = {},
            ) { }

            BottomSheetButton(
                icon = Icons.Sharp.Edit,
                capture = "Edit issue",
                showIf = { issueStatus == IssueStatus.LOCAL }
            ) {
                showRenameDialog = true
            }

            BottomSheetButton(
                icon = Icons.Sharp.Delete,
                capture = "Delete issue",
                showIf = { issueStatus == IssueStatus.LOCAL || issueStatus == IssueStatus.CACHED }
            ) {
                showRemoveDialog = true
            }

            BottomSheetButton(
                icon = Icons.Sharp.Download,
                capture = "Download issue",
                showIf = { issueStatus == IssueStatus.REMOTE }
            ) {
                currentState.externalId?.let { externalId ->
                    viewModel.download(externalId)
                }
                selectedIssueState = null
            }
        }
    }

    if (showRemoveDialog) {
        RemoveDialog(
            title = "Issue remove",
            onDismiss = {
                selectedIssueState = null
                showRemoveDialog = false
            },
            onConfirm = {
                selectedIssueState?.let {
                    if (it.externalId != null) {
                        viewModel.removeDownloaded(it.externalId)
                    } else if (it.id != null) {
                        viewModel.removeIssue(it.id)
                    }
                }

                selectedIssueState = null
                showRemoveDialog = false
            }
        )
    }

    if (showRenameDialog) {
        RenameDialog(
            title = "Rename issue",
            baseText = state.first { it.id == selectedIssueState?.id }.issue,
            onDismiss = {
                selectedIssueState = null
                showRenameDialog = false
            },
            onConfirm = { issueName ->
                selectedIssueState?.id?.let {
                    viewModel.renameIssue(it, issueName)
                }

                selectedIssueState = null
                showRenameDialog = false
            }
        )
    }
}