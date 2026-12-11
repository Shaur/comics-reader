package com.home.reader.ui.issues.component

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.home.reader.component.dto.IssueDto
import com.home.reader.ui.catalogue.component.ItemSize
import com.home.reader.ui.reader.configuration.ReaderConfig

@Composable
fun IssueItem(
    issue: IssueDto,
    isCached: Boolean,
    downloadProgress: Float,
    onClick: (config: ReaderConfig) -> Unit,
    onLongClock: (issue: IssueDto?) -> Unit
) {

    val size = ItemSize.BIG

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(3.dp)
            .combinedClickable(
                onClick = {
                    val config = ReaderConfig(
                        id = issue.id,
                        externalId = issue.externalId,
                        currentPage = issue.currentPage,
                        lastPage = issue.pagesCount - 1
                    )
                    onClick(config)
                },
                onLongClick = { onLongClock(issue) }
            )
    ) {
        Box(modifier = Modifier.height(size.height)) {
            AsyncImage(
                model = issue.coverPath,
                contentDescription = "Cover",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(size.width)
                    .height(size.height)
                    .clip(RoundedCornerShape(12.dp))
            )

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .align(Alignment.TopEnd)
            ) {
                if (isCached) {
                    Icon(
                        imageVector = Icons.Default.DownloadDone,
                        contentDescription = "",
                        tint = Color.Yellow,
                        modifier = Modifier
                            .size(28.dp)
                            .align(Alignment.TopEnd)
                            .clip(RoundedCornerShape(0.dp, 12.dp, 0.dp, 0.dp))
                            .background(Color.Black.copy(alpha = 0.5f))
                    )
                } else if (downloadProgress > 0f) {
                    CircularProgressIndicator(
                        progress = { downloadProgress },
                        modifier = Modifier
                            .size(30.dp)
                            .align(Alignment.TopEnd)
                    )
                }
            }


            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .width(size.width)
                    .height(size.height / 3)
                    .clip(RoundedCornerShape(0.dp, 0.dp, 12.dp, 12.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.7f)
                            )
                        )
                    )
            ) {
                LinearProgressIndicator(
                    progress = { issue.currentPage / (issue.pagesCount - 1).toFloat() },
                    modifier = Modifier
                        .width(size.width)
                        .align(Alignment.BottomCenter)
                )

                Text(
                    text = "#${issue.issue}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    modifier = Modifier
                        .width(size.width)
                        .padding(10.dp)
                        .align(Alignment.BottomStart)
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun Preview() {
    val dto = IssueDto(id = 1L, seriesName = "Good, bad and ugly", issue = "5")
    MaterialTheme {
        Row {
            IssueItem(
                issue = dto,
                isCached = true,
                downloadProgress = 0f,
                onClick = { _ -> },
                onLongClock = { _ -> }
            )

            IssueItem(
                issue = dto,
                isCached = false,
                downloadProgress = 0.42f,
                onClick = { _ -> },
                onLongClock = { _ -> }
            )
        }
    }
}
