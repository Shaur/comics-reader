package com.home.reader.ui.series.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.sharp.Delete
import androidx.compose.material.icons.sharp.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.home.reader.persistence.entity.User
import com.home.reader.ui.AppViewModelProvider
import com.home.reader.ui.catalogue.component.CatalogueSeriesItem
import com.home.reader.ui.catalogue.component.ItemSize
import com.home.reader.ui.common.component.BottomSheetButton
import com.home.reader.ui.common.component.LoadingFailAlert
import com.home.reader.ui.common.component.RenameDialog
import com.home.reader.ui.common.component.UpdateOnResume
import com.home.reader.ui.issues.configuration.IssuesScreenConfig
import com.home.reader.ui.series.component.SeriesItem
import com.home.reader.ui.series.viewmodel.SeriesViewModel
import com.home.reader.utils.Constants.COMICS_MIME_TYPES
import com.home.reader.utils.Constants.Sizes.BIG_COVER_WIDTH

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SeriesScreen(
    viewModel: SeriesViewModel = viewModel(factory = AppViewModelProvider.Factory),
    onNavigateToIssuesScreen: (config: IssuesScreenConfig) -> Unit,
    loginState: MutableState<User?>
) {

    loginState.value = viewModel.loginState.value

    val localState by remember { viewModel.localSeriesState }
    val remoteState = viewModel.subscribedSeriesState.collectAsLazyPagingItems()
    var unreadOnly by remember { viewModel.unreadOnly }
    var showRemoveDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var selectedSeriesState by remember { mutableStateOf<Long?>(null) }
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)

    val storagePermissionState = rememberPermissionState(
        android.Manifest.permission.READ_EXTERNAL_STORAGE
    )

    val notificationPermission = rememberPermissionState(
        android.Manifest.permission.POST_NOTIFICATIONS
    )

    val chooseFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(), viewModel::loadIssues
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
                remoteState.refresh()
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (!notificationPermission.status.isGranted) {
            notificationPermission.launchPermissionRequest()
        }
    }

    UpdateOnResume { _: Long, _: Int, completed: Boolean ->
        if (completed) {
            viewModel.refresh()
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (!storagePermissionState.status.isGranted) {
                        storagePermissionState.launchPermissionRequest()
                    }

                    chooseFileLauncher.launch(COMICS_MIME_TYPES)
                },
                shape = CircleShape,
                modifier = Modifier
                    .width(80.dp)
                    .height(80.dp)
                    .padding(10.dp)
            ) {
                Icon(Icons.Filled.Add, "Added new issue")
            }
        }
    ) { paddings ->

        Column(modifier = Modifier.padding(paddings)) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(BIG_COVER_WIDTH)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text("On device", style = MaterialTheme.typography.titleMedium)
                }

                items(localState) {
                    SeriesItem(
                        series = it,
                        onClick = onNavigateToIssuesScreen,
                        onLongClick = { id -> selectedSeriesState = id }
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Subscribed",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Switch(
                            checked = unreadOnly,
                            onCheckedChange = {
                                unreadOnly = it
                                remoteState.refresh()
                            }
                        )
                    }
                }

                if (remoteState.loadState.hasError) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LoadingFailAlert(
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                            onRefreshClick = { remoteState.refresh() }
                        )
                    }
                    return@LazyVerticalGrid
                }

                items(remoteState.itemCount) { index ->
                    val item = remoteState[index]
                    if (item != null) {
                        CatalogueSeriesItem(
                            item = item,
                            coverUrl = viewModel.coverRequest(item.cover, "MEDIUM"),
                            size = ItemSize.BIG,
                            onSubscriptionChange = { seriesId, subscription ->
                                val ok = viewModel.updateSubscription(seriesId, subscription)
                                if (ok && !subscription) {
                                    remoteState.refresh()
                                }
                                ok
                            },
                            onClick = {
                                val config = IssuesScreenConfig(
                                    seriesId = item.id,
                                    seriesName = item.title,
                                    subscribed = item.subscribed,
                                    mode = IssuesScreenConfig.Mode.REMOTE
                                )
                                onNavigateToIssuesScreen(config)
                            }
                        )
                    }
                }

            }
        }
    }

    if (selectedSeriesState != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedSeriesState = null },
            sheetState = sheetState
        ) {
            BottomSheetButton(icon = Icons.Sharp.Edit, capture = "Edit series") {
                showRenameDialog = true
            }
            BottomSheetButton(icon = Icons.Sharp.Delete, capture = "Delete series") {
                showRemoveDialog = true
            }
        }
    }

    if (showRenameDialog) {
        RenameDialog(
            title = "Rename series",
            baseText = localState.firstOrNull { it.id == selectedSeriesState }?.name ?: return,
            onDismiss = {
                selectedSeriesState = null
                showRenameDialog = false
            },
            onConfirm = { issueName ->
                selectedSeriesState?.let {
                    viewModel.renameSeries(it, issueName)
                }

                selectedSeriesState = null
                showRenameDialog = false
            }
        )
    }

}