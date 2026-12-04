package com.sargam.player.ui.home

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sargam.player.R
import com.sargam.player.domain.model.Instrument

fun getInstrumentDrawableRes(id: String): Int {
    return when (id.lowercase()) {
        "eguitar" -> R.drawable.ic_instrument_eguitar
        "sitar" -> R.drawable.ic_instrument_sitar
        "tabla" -> R.drawable.ic_instrument_tabla
        "piano" -> R.drawable.ic_instrument_piano
        "bansuri" -> R.drawable.ic_instrument_bansuri
        "aguitar" -> R.drawable.ic_instrument_aguitar
        "sax" -> R.drawable.ic_instrument_sax
        "harmonium" -> R.drawable.ic_instrument_harmonium
        "violin" -> R.drawable.ic_instrument_violin
        "dholak" -> R.drawable.ic_instrument_dholak
        "drums" -> R.drawable.ic_instrument_drums
        "veena" -> R.drawable.ic_instrument_veena
        "synth" -> R.drawable.ic_instrument_synth
        "santoor" -> R.drawable.ic_instrument_santoor
        "bass" -> R.drawable.ic_instrument_bass
        "shehnai" -> R.drawable.ic_instrument_shehnai
        "turntable" -> R.drawable.ic_instrument_turntable
        "sarod" -> R.drawable.ic_instrument_sarod
        "ukulele" -> R.drawable.ic_instrument_ukulele
        "tanpura" -> R.drawable.ic_instrument_tanpura
        else -> R.drawable.ic_instrument_sitar
    }
}

fun parseColorSafe(hex: String, fallback: Long): Color {
    return try {
        Color(AndroidColor.parseColor(hex))
    } catch (e: Exception) {
        Color(fallback)
    }
}

@Composable
fun InstrumentTile(
    instrument: Instrument,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tileWidth: Dp = 160.dp
) {
    val color1 = parseColorSafe(instrument.color1, 0xFF1FBF3A)
    val color2 = parseColorSafe(instrument.color2, 0xFF17A02F)
    val tileShape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier.width(tileWidth),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .size(tileWidth)
                .clip(tileShape)
                .background(Brush.verticalGradient(listOf(color1, color2)))
                .clickable(onClick = onClick)
        ) {
            // Centered instrument art: 60% of the tile, contentScale Fit, aligned to center
            val resId = getInstrumentDrawableRes(instrument.id)
            val painter = runCatching { painterResource(resId) }.getOrNull()
            if (painter != null) {
                Image(
                    painter = painter,
                    contentDescription = instrument.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize(0.60f)
                        .align(Alignment.Center)
                )
            }

            // Top-right corner Sargam logo mark: 20dp tall, 12dp from top and right, white 85% opacity
            val markPainter = runCatching { painterResource(R.drawable.ic_sargam_mark) }.getOrNull()
            if (markPainter != null) {
                Icon(
                    painter = markPainter,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 12.dp)
                        .height(20.dp)
                )
            }
        }

        Text(
            text = instrument.name,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 18.sp,
            color = com.sargam.player.core.designsystem.LocalSargamColors.current.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
fun InstrumentsRow(
    instruments: List<Instrument>,
    onInstrumentClick: (Instrument) -> Unit,
    onShowAllClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val tileWidth = (configuration.screenWidthDp * 0.39f).dp

    Column(modifier = modifier) {
        SectionHeaderWithRail(
            title = "Find your instrument",
            onSeeAllClick = onShowAllClick,
            seeAllText = "Show all"
        )

        LazyRow(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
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
