package com.sargam.player.ui.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamCardShape
import com.sargam.player.core.designsystem.SargamPageTitleStyle
import com.sargam.player.core.designsystem.SargamSectionHeadingStyle
import com.sargam.player.core.designsystem.SargamSpacing
import com.sargam.player.core.designsystem.sargamBackground

/**
 * ExploreScreen renders 11 mood and genre categories in a 2-column grid,
 * ending with a full-width Rock tile. Tapping opens the dedicated ExploreDetailScreen.
 */
@Composable
fun ExploreScreen(
    onCategoryClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    scrollToTopTrigger: Long = 0L
) {
    val categories = ExploreCategoryRegistry.categories
    val gridCategories = categories.filter { !it.isFullWidth }
    val fullWidthCategories = categories.filter { it.isFullWidth }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    androidx.compose.runtime.LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0L) {
            listState.animateScrollToItem(0)
        }
    }

    val colors = LocalSargamColors.current
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .sargamBackground(),
        contentPadding = SargamSpacing.screenContentPadding(additionalBottom = 48.dp)
    ) {
        item {
            Text(
                text = "Explore",
                style = SargamPageTitleStyle,
                color = colors.textPrimary,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            )
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Moods & Genres",
                style = SargamSectionHeadingStyle,
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 0.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 2-column grid for the first 10 tiles + full-width Rock tile
        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                gridCategories.chunked(2).forEach { rowCategories ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowCategories.forEach { category ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(96.dp)
                                    .clip(SargamCardShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(category.gradientStart, category.gradientEnd)
                                        )
                                    )
                                    .clickable { onCategoryClick(category.title) }
                                    .padding(16.dp),
                                contentAlignment = Alignment.BottomStart
                            ) {
                                Text(
                                    text = category.title,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Full-width Rock tile
                fullWidthCategories.forEach { category ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(96.dp)
                            .clip(SargamCardShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(category.gradientStart, category.gradientEnd)
                                )
                            )
                            .clickable { onCategoryClick(category.title) }
                            .padding(16.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Text(
                            text = category.title,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
