package com.home.reader.ui.catalogue.component

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.home.reader.api.dto.SeriesDto
import com.home.reader.utils.Constants.Sizes.BIG_COVER_HEIGHT
import com.home.reader.utils.Constants.Sizes.BIG_COVER_WIDTH
import com.home.reader.utils.Constants.Sizes.COVER_HEIGHT
import com.home.reader.utils.Constants.Sizes.COVER_WIDTH
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

enum class ItemSize(val width: Dp, val height: Dp) {
    MEDIUM(COVER_WIDTH, COVER_HEIGHT),
    BIG(BIG_COVER_WIDTH, BIG_COVER_HEIGHT)
}

@Composable
fun CatalogueSeriesItem(
    item: SeriesDto,
    coverUrl: String,
    size: ItemSize = ItemSize.MEDIUM,
    onSubscriptionChange: suspend (Long, Boolean) -> Boolean,
    onClick: () -> Unit
) {

    var subscribeState by remember(item.id, item.subscribed) { mutableStateOf(item.subscribed) }
    val scope = rememberCoroutineScope()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(3.dp)
            .combinedClickable(
                onClick = onClick
            )
    ) {
        Box(modifier = Modifier.height(size.height)) {
            AsyncImage(
                model = coverUrl,
                contentDescription = "Cover",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(size.width)
                    .height(size.height)
                    .clip(RoundedCornerShape(12.dp))
            )

            IconButton(
                onClick = {
                    subscribeState = !subscribeState
                    scope.launch(Dispatchers.IO) {
                        val ok = onSubscriptionChange(item.id, subscribeState)
                        if (!ok) {
                            subscribeState = !subscribeState
                        }
                    }
                },
                modifier = Modifier.size(30.dp)
                    .align(Alignment.TopEnd)
            ) {
                Icon(
                    imageVector = if (subscribeState) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "",
                    tint = Color.Yellow,
                    modifier = Modifier.size(28.dp)
                        .align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(0.dp, 12.dp, 0.dp, 0.dp))
                        .background(Color.Black.copy(alpha = 0.5f))
                )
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
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    modifier = Modifier
                        .width(size.width)
                        .padding(10.dp)
                        .align(Alignment.BottomStart)
                )
            }
        }

//        Text(
//            text = "${item.completedIssuesCount}/${item.issuesCount}",
//            fontSize = 12.sp,
//            lineHeight = 13.sp
//        )
    }
}