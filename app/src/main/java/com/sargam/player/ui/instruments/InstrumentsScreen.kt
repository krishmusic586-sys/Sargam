package com.sargam.player.ui.instruments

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamSpacing
import com.sargam.player.core.designsystem.glass.GlassSurface
import com.sargam.player.core.designsystem.sargamBackground
import com.sargam.player.domain.model.Instrument
import com.sargam.player.ui.home.InstrumentTile

@Composable
fun InstrumentsScreen(
    instruments: List<Instrument>,
    onInstrumentClick: (Instrument) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSargamColors.current
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val tileWidth = (screenWidth - 16.dp - 16.dp - 16.dp) / 2

    Box(
        modifier = modifier
            .fillMaxSize()
            .sargamBackground()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top Bar: only a round glass back button on the left (no title, no subtitle, no "20 instruments" line, no "All")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassSurface(
                    shape = CircleShape,
                    modifier = Modifier
                        .size(44.dp)
                        .clickable(onClick = onBackClick)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.glassContent
                        )
                    }
                }
            }

            // Content starts about 16dp below it
            Spacer(modifier = Modifier.height(16.dp))

            // 2-column grid: 16dp side padding, 16dp gap, same square tiles with same size, radius, labels
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = SargamSpacing.screenContentPadding(additionalBottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                items(instruments, key = { it.id }) { instrument ->
                    InstrumentTile(
                        instrument = instrument,
                        onClick = { onInstrumentClick(instrument) },
                        tileWidth = tileWidth
                    )
                }
            }
        }
    }
}
