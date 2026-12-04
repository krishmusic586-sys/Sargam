package com.sargam.player.domain.repository

import com.sargam.player.domain.model.Instrument
import com.sargam.player.domain.model.Song

interface InstrumentRepository {
    fun getInstruments(): List<Instrument>
    fun getInstrument(id: String): Instrument?
    suspend fun getSongsForInstrument(instrumentId: String): List<Song>
    suspend fun getFirstSongForInstrument(instrumentId: String): Song?
}
