package com.sargam.player.data.remote.api

import com.sargam.player.data.remote.dto.DeezerAlbumsResponse
import com.sargam.player.data.remote.dto.DeezerArtistDetail
import com.sargam.player.data.remote.dto.DeezerArtistSearchResponse
import com.sargam.player.data.remote.dto.DeezerPlaylistSearchResponse
import com.sargam.player.data.remote.dto.DeezerTopTracksResponse
import com.sargam.player.data.remote.dto.ItunesSearchResponse
import com.sargam.player.data.remote.dto.LastFmArtistInfoResponse
import com.sargam.player.data.remote.dto.LrcLibResponse
import com.sargam.player.data.remote.dto.MusicBrainzArtistSearchResponse
import com.sargam.player.data.remote.dto.MusicBrainzReleaseGroupResponse
import com.sargam.player.data.remote.dto.TheAudioDbArtistResponse
import com.sargam.player.data.remote.dto.WikipediaSummaryResponse
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface DeezerApi {
    @GET("search/artist")
    suspend fun searchArtist(
        @Query("q") query: String,
        @Query("limit") limit: Int = 10
    ): DeezerArtistSearchResponse

    @GET("artist/{id}")
    suspend fun getArtist(@Path("id") artistId: Long): DeezerArtistDetail

    @GET("artist/{id}/top")
    suspend fun getArtistTopTracks(
        @Path("id") artistId: Long,
        @Query("limit") limit: Int = 10
    ): DeezerTopTracksResponse

    @GET("artist/{id}/albums")
    suspend fun getArtistAlbums(
        @Path("id") artistId: Long,
        @Query("limit") limit: Int = 50
    ): DeezerAlbumsResponse

    @GET("artist/{id}/related")
    suspend fun getArtistRelated(
        @Path("id") artistId: Long,
        @Query("limit") limit: Int = 10
    ): DeezerArtistSearchResponse

    @GET("search/album")
    suspend fun searchAlbum(
        @Query("q") query: String,
        @Query("limit") limit: Int = 10
    ): DeezerAlbumsResponse

    @GET("album/{id}/tracks")
    suspend fun getAlbumTracks(
        @Path("id") albumId: Long,
        @Query("limit") limit: Int = 50
    ): DeezerTopTracksResponse

    @GET("search")
    suspend fun searchTrack(
        @Query("q") query: String,
        @Query("limit") limit: Int = 10
    ): DeezerTopTracksResponse

    @GET("search/playlist")
    suspend fun searchPlaylist(
        @Query("q") query: String,
        @Query("limit") limit: Int = 10
    ): DeezerPlaylistSearchResponse

    @GET("chart/0/tracks")
    suspend fun getChartTracks(
        @Query("limit") limit: Int = 10
    ): DeezerTopTracksResponse

    @GET("chart/0/albums")
    suspend fun getChartAlbums(
        @Query("limit") limit: Int = 10
    ): DeezerAlbumsResponse

    @GET("chart/0/playlists")
    suspend fun getChartPlaylists(
        @Query("limit") limit: Int = 10
    ): DeezerPlaylistSearchResponse

    @GET("playlist/{id}/tracks")
    suspend fun getPlaylistTracks(
        @Path("id") playlistId: Long,
        @Query("limit") limit: Int = 50
    ): DeezerTopTracksResponse
}

interface ItunesApi {
    @GET("search")
    suspend fun search(
        @Query("term") term: String,
        @Query("entity") entity: String = "musicArtist",
        @Query("limit") limit: Int = 5
    ): ItunesSearchResponse

    @GET("search")
    suspend fun searchAlbum(
        @Query("term") term: String,
        @Query("entity") entity: String = "album",
        @Query("limit") limit: Int = 5
    ): ItunesSearchResponse
}

interface MusicBrainzApi {
    @GET("ws/2/artist/")
    suspend fun searchArtist(
        @Query("query") query: String,
        @Query("fmt") format: String = "json"
    ): MusicBrainzArtistSearchResponse

    @GET("ws/2/release-group/")
    suspend fun getReleaseGroups(
        @Query("artist") artistMbid: String,
        @Query("fmt") format: String = "json"
    ): MusicBrainzReleaseGroupResponse

    @GET("ws/2/release-group/")
    suspend fun searchReleaseGroup(
        @Query("query") query: String,
        @Query("fmt") format: String = "json"
    ): MusicBrainzReleaseGroupResponse
}

interface WikipediaApi {
    @GET("api/rest_v1/page/summary/{title}")
    suspend fun getSummary(@Path("title") title: String): WikipediaSummaryResponse
}

interface LastFmApi {
    @GET("2.0/")
    suspend fun getArtistInfo(
        @Query("artist") artist: String,
        @Query("api_key") apiKey: String,
        @Query("method") method: String = "artist.getinfo",
        @Query("format") format: String = "json"
    ): LastFmArtistInfoResponse
}

interface TheAudioDbApi {
    @GET("api/v1/json/{key}/search.php")
    suspend fun searchArtist(
        @Path("key") apiKey: String,
        @Query("s") artist: String
    ): TheAudioDbArtistResponse
}

interface LrcLibApi {
    @GET("api/get")
    suspend fun getLyrics(
        @Query("artist_name") artistName: String,
        @Query("track_name") trackName: String,
        @Query("album_name") albumName: String? = null,
        @Query("duration") duration: Int? = null
    ): LrcLibResponse

    @GET("api/search")
    suspend fun searchLyrics(
        @Query("q") query: String
    ): List<LrcLibResponse>

    @GET("api/search")
    suspend fun searchLyricsDetailed(
        @Query("track_name") trackName: String,
        @Query("artist_name") artistName: String? = null
    ): List<LrcLibResponse>
}
