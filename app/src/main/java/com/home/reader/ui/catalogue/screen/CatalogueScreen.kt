package com.home.reader.ui.catalogue.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.home.reader.ui.AppViewModelProvider
import com.home.reader.ui.catalogue.component.CatalogueSeriesItem
import com.home.reader.ui.catalogue.component.ItemSize
import com.home.reader.ui.catalogue.viewmodel.CatalogueViewModel
import com.home.reader.ui.issues.configuration.IssuesScreenConfig
import com.home.reader.ui.issues.configuration.IssuesScreenConfig.Mode
import com.home.reader.utils.Constants.Sizes.BIG_COVER_WIDTH

@Composable
fun CatalogueScreen(
    viewModel: CatalogueViewModel = viewModel(factory = AppViewModelProvider.Factory),
    onNavigateToIssuesScreen: (config: IssuesScreenConfig) -> Unit
) {

    val seriesState = viewModel.seriesState.collectAsLazyPagingItems()
    val weeklySeriesState = viewModel.weeklySeries.collectAsLazyPagingItems()

    val seriesGridState = rememberSaveable(saver = LazyGridState.Saver) { LazyGridState() }

    LifecycleResumeEffect(Unit) {
        seriesState.refresh()
        weeklySeriesState.refresh()
        onPauseOrDispose { }
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding)
        ) {

            LazyVerticalGrid(
                columns = GridCells.Adaptive(BIG_COVER_WIDTH),
                state = seriesGridState,
                modifier = Modifier.padding(top = 10.dp)
            ) {

                if (weeklySeriesState.itemCount != 0) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text("Weekly comics", style = MaterialTheme.typography.headlineSmall)
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LazyRow(modifier = Modifier.padding(top = 10.dp)) {
                            items(weeklySeriesState.itemCount) { index ->
                                val item = weeklySeriesState[index]
                                if (item != null) {
                                    CatalogueSeriesItem(
                                        item = item,
                                        coverUrl = viewModel.coverRequest(item.cover, "SMALL"),
                                        onSubscriptionChange = viewModel::updateSubscription,
                                        onClick = {
                                            val config = IssuesScreenConfig(
                                                seriesId = item.id,
                                                seriesName = item.title,
                                                subscribed = item.subscribed,
                                                Mode.REMOTE
                                            )

                                            onNavigateToIssuesScreen(config)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text("Catalogue", style = MaterialTheme.typography.headlineSmall)
                }
                items(seriesState.itemCount) { index ->
                    val item = seriesState[index]
                    if (item != null) {
                        CatalogueSeriesItem(
                            item = item,
                            size = ItemSize.BIG,
                            coverUrl = viewModel.coverRequest(item.cover, "MEDIUM"),
                            onSubscriptionChange = viewModel::updateSubscription,
                            onClick = {
                                val config = IssuesScreenConfig(
                                    seriesId = item.id,
                                    seriesName = item.title,
                                    subscribed = item.subscribed,
                                    Mode.REMOTE
                                )

                                onNavigateToIssuesScreen(config)
                            }
                        )
                    }
                }

                if (seriesState.loadState.append is LoadState.Loading) {
                    item {
                        CircularProgressIndicator(modifier = Modifier.padding(16.dp))
                    }
                }

                if (seriesState.loadState.append is LoadState.Error) {
                    item {
                        Text(
                            text = "Error loading more items",
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
    }
}