package com.sargam.player.domain

import com.sargam.player.data.remote.source.AccountHomeParser
import com.sargam.player.domain.model.AccountShelfKind
import com.sargam.player.domain.model.HomeSectionContent
import com.sargam.player.domain.model.HomeSectionId
import com.sargam.player.domain.model.HomeSectionState
import com.sargam.player.domain.util.HomeFeedDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Step S3 evidence tests:
 * 1. Parsing a saved sample FEmusic_home JSON into shelves (Quick picks, Listen again,
 *    Mixed for you, Daily discover, More like <artist>, extra shelves, New releases).
 * 2. Verifying Bhojpuri/devotional filtering applies to account shelves.
 * 3. Verifying extra shelves cap at 3 with real titles & Quick picks snapshot stability.
 */
class AccountHomeParserTest {

    private val sampleFeMusicHomeJson = """
    {
      "contents": {
        "singleColumnBrowseResultsRenderer": {
          "tabs": [
            {
              "tabRenderer": {
                "content": {
                  "sectionListRenderer": {
                    "contents": [
                      {
                        "musicCarouselShelfRenderer": {
                          "header": {
                            "musicCarouselShelfBasicHeaderRenderer": {
                              "title": { "runs": [ { "text": "Quick picks" } ] }
                            }
                          },
                          "contents": [
                            {
                              "musicResponsiveListItemRenderer": {
                                "thumbnail": {
                                  "musicThumbnailRenderer": {
                                    "thumbnail": { "thumbnails": [ { "url": "https://lh3.googleusercontent.com/qp1=w120-h120", "width": 120, "height": 120 } ] }
                                  }
                                },
                                "flexColumns": [
                                  {
                                    "musicResponsiveListItemFlexColumnRenderer": {
                                      "text": { "runs": [ { "text": "Kesariya", "navigationEndpoint": { "watchEndpoint": { "videoId": "BddP6PYo2gs" } } } ] }
                                    }
                                  },
                                  {
                                    "musicResponsiveListItemFlexColumnRenderer": {
                                      "text": {
                                        "runs": [
                                          { "text": "Pritam", "navigationEndpoint": { "browseEndpoint": { "browseId": "UC_pritam" } } },
                                          { "text": ", " },
                                          { "text": "Arijit Singh", "navigationEndpoint": { "browseEndpoint": { "browseId": "UC_arijit" } } },
                                          { "text": " • " },
                                          { "text": "Brahmastra", "navigationEndpoint": { "browseEndpoint": { "browseId": "MPREb_brahma" } } }
                                        ]
                                      }
                                    }
                                  }
                                ]
                              }
                            },
                            {
                              "musicResponsiveListItemRenderer": {
                                "thumbnail": {
                                  "musicThumbnailRenderer": {
                                    "thumbnail": { "thumbnails": [ { "url": "https://lh3.googleusercontent.com/qp2=w120-h120" } ] }
                                  }
                                },
                                "flexColumns": [
                                  {
                                    "musicResponsiveListItemFlexColumnRenderer": {
                                      "text": { "runs": [ { "text": "Blinding Lights", "navigationEndpoint": { "watchEndpoint": { "videoId": "4NRXx6U8ABQ" } } } ] }
                                    }
                                  },
                                  {
                                    "musicResponsiveListItemFlexColumnRenderer": {
                                      "text": { "runs": [ { "text": "The Weeknd", "navigationEndpoint": { "browseEndpoint": { "browseId": "UC_weeknd" } } } ] }
                                    }
                                  }
                                ]
                              }
                            },
                            {
                              "musicResponsiveListItemRenderer": {
                                "flexColumns": [
                                  {
                                    "musicResponsiveListItemFlexColumnRenderer": {
                                      "text": { "runs": [ { "text": "Hanuman Chalisa", "navigationEndpoint": { "watchEndpoint": { "videoId": "dev_1" } } } ] }
                                    }
                                  },
                                  {
                                    "musicResponsiveListItemFlexColumnRenderer": {
                                      "text": { "runs": [ { "text": "Gulshan Kumar" } ] }
                                    }
                                  }
                                ]
                              }
                            },
                            {
                              "musicResponsiveListItemRenderer": {
                                "flexColumns": [
                                  {
                                    "musicResponsiveListItemFlexColumnRenderer": {
                                      "text": { "runs": [ { "text": "Piyawa Se Pahile Bhojpuri", "navigationEndpoint": { "watchEndpoint": { "videoId": "bhoj_1" } } } ] }
                                    }
                                  },
                                  {
                                    "musicResponsiveListItemFlexColumnRenderer": {
                                      "text": { "runs": [ { "text": "Khesari Lal Yadav" } ] }
                                    }
                                  }
                                ]
                              }
                            }
                          ]
                        }
                      },
                      {
                        "musicCarouselShelfRenderer": {
                          "header": {
                            "musicCarouselShelfBasicHeaderRenderer": {
                              "title": { "runs": [ { "text": "Listen again" } ] }
                            }
                          },
                          "contents": [
                            {
                              "musicTwoRowItemRenderer": {
                                "title": { "runs": [ { "text": "Apna Bana Le" } ] },
                                "subtitle": { "runs": [ { "text": "Song" }, { "text": " • " }, { "text": "Arijit Singh", "navigationEndpoint": { "browseEndpoint": { "browseId": "UC_arijit" } } } ] },
                                "navigationEndpoint": { "watchEndpoint": { "videoId": "ElZfdU54Cp8" } },
                                "thumbnailRenderer": { "musicThumbnailRenderer": { "thumbnail": { "thumbnails": [ { "url": "https://lh3.googleusercontent.com/la1=w226-h226" } ] } } }
                              }
                            }
                          ]
                        }
                      },
                      {
                        "musicCarouselShelfRenderer": {
                          "header": {
                            "musicCarouselShelfBasicHeaderRenderer": {
                              "title": { "runs": [ { "text": "Mixed for you" } ] }
                            }
                          },
                          "contents": [
                            {
                              "musicTwoRowItemRenderer": {
                                "title": { "runs": [ { "text": "My Supermix" } ] },
                                "subtitle": { "runs": [ { "text": "Pritam, Arijit Singh, Vishal Mishra" } ] },
                                "navigationEndpoint": {
                                  "browseEndpoint": {
                                    "browseId": "VLRDTMAK5uy_super",
                                    "browseEndpointContextSupportedConfigs": {
                                      "browseEndpointContextMusicConfig": { "pageType": "MUSIC_PAGE_TYPE_PLAYLIST" }
                                    }
                                  }
                                },
                                "thumbnailRenderer": { "musicThumbnailRenderer": { "thumbnail": { "thumbnails": [ { "url": "https://lh3.googleusercontent.com/mix0=w544-h544" } ] } } }
                              }
                            },
                            {
                              "musicTwoRowItemRenderer": {
                                "title": { "runs": [ { "text": "My Mix 1" } ] },
                                "subtitle": { "runs": [ { "text": "The Weeknd, Dua Lipa" } ] },
                                "navigationEndpoint": {
                                  "browseEndpoint": {
                                    "browseId": "VLRDTMAK5uy_mix1",
                                    "browseEndpointContextSupportedConfigs": {
                                      "browseEndpointContextMusicConfig": { "pageType": "MUSIC_PAGE_TYPE_PLAYLIST" }
                                    }
                                  }
                                },
                                "thumbnailRenderer": { "musicThumbnailRenderer": { "thumbnail": { "thumbnails": [ { "url": "https://lh3.googleusercontent.com/mix1=w544-h544" } ] } } }
                              }
                            }
                          ]
                        }
                      },
                      {
                        "musicCarouselShelfRenderer": {
                          "header": {
                            "musicCarouselShelfBasicHeaderRenderer": {
                              "title": { "runs": [ { "text": "Your daily discover" } ] }
                            }
                          },
                          "contents": [
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Shayad" } ] }, "subtitle": { "runs": [ { "text": "Arijit Singh" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "dd_1" } } } },
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Raataan Lambiyan" } ] }, "subtitle": { "runs": [ { "text": "Jubin Nautiyal" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "dd_2" } } } },
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Starboy" } ] }, "subtitle": { "runs": [ { "text": "The Weeknd" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "dd_3" } } } }
                          ]
                        }
                      },
                      {
                        "musicCarouselShelfRenderer": {
                          "header": {
                            "musicCarouselShelfBasicHeaderRenderer": {
                              "title": { "runs": [ { "text": "More like Arijit Singh" } ] }
                            }
                          },
                          "contents": [
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Khairiyat" } ] }, "subtitle": { "runs": [ { "text": "Pritam" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "ml_1" } } } },
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Agar Tum Saath Ho" } ] }, "subtitle": { "runs": [ { "text": "Alka Yagnik" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "ml_2" } } } },
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Channa Mereya" } ] }, "subtitle": { "runs": [ { "text": "Arijit Singh" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "ml_3" } } } }
                          ]
                        }
                      },
                      {
                        "musicCarouselShelfRenderer": {
                          "header": {
                            "musicCarouselShelfBasicHeaderRenderer": {
                              "title": { "runs": [ { "text": "Forgotten favourites" } ] }
                            }
                          },
                          "contents": [
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Kun Faya Kun" } ] }, "subtitle": { "runs": [ { "text": "A.R. Rahman" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "ff_1" } } } },
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Nadaan Parinde" } ] }, "subtitle": { "runs": [ { "text": "Mohit Chauhan" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "ff_2" } } } },
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Phir Se Ud Chala" } ] }, "subtitle": { "runs": [ { "text": "Mohit Chauhan" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "ff_3" } } } }
                          ]
                        }
                      },
                      {
                        "musicCarouselShelfRenderer": {
                          "header": {
                            "musicCarouselShelfBasicHeaderRenderer": {
                              "title": { "runs": [ { "text": "Late night chill" } ] }
                            }
                          },
                          "contents": [
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Midnight City" } ] }, "subtitle": { "runs": [ { "text": "M83" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "ln_1" } } } },
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Levitating" } ] }, "subtitle": { "runs": [ { "text": "Dua Lipa" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "ln_2" } } } },
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Yellow" } ] }, "subtitle": { "runs": [ { "text": "Coldplay" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "ln_3" } } } }
                          ]
                        }
                      },
                      {
                        "musicCarouselShelfRenderer": {
                          "header": {
                            "musicCarouselShelfBasicHeaderRenderer": {
                              "title": { "runs": [ { "text": "Fourth extra shelf" } ] }
                            }
                          },
                          "contents": [
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Track A" } ] }, "subtitle": { "runs": [ { "text": "Artist A" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "ex_1" } } } },
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Track B" } ] }, "subtitle": { "runs": [ { "text": "Artist B" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "ex_2" } } } },
                            { "musicTwoRowItemRenderer": { "title": { "runs": [ { "text": "Track C" } ] }, "subtitle": { "runs": [ { "text": "Artist C" } ] }, "navigationEndpoint": { "watchEndpoint": { "videoId": "ex_3" } } } }
                          ]
                        }
                      },
                      {
                        "musicCarouselShelfRenderer": {
                          "header": {
                            "musicCarouselShelfBasicHeaderRenderer": {
                              "title": { "runs": [ { "text": "New releases" } ] }
                            }
                          },
                          "contents": [
                            {
                              "musicTwoRowItemRenderer": {
                                "title": { "runs": [ { "text": "New Horizon" } ] },
                                "subtitle": { "runs": [ { "text": "Album • Artist X • 2026" } ] },
                                "navigationEndpoint": { "browseEndpoint": { "browseId": "MPREb_new_horizon" } },
                                "thumbnailRenderer": { "musicThumbnailRenderer": { "thumbnail": { "thumbnails": [ { "url": "https://lh3.googleusercontent.com/nr1=w544-h544" } ] } } }
                              }
                            }
                          ]
                        }
                      }
                    ]
                  }
                }
              }
            }
          ]
        }
      }
    }
    """.trimIndent()

    @Test
    fun parseFeMusicHome_extractsAllShelvesAndAppliesQualityFilter() {
        val parsed = AccountHomeParser.parse(sampleFeMusicHomeJson)
        assertEquals(9, parsed.shelves.size)
        assertEquals("Quick picks", parsed.shelves[0].title)
        assertEquals(4, parsed.shelves[0].songs.size)

        val snapshot = parsed.toSnapshot()

        // 1. Quick picks parsed + filtered (Hanuman Chalisa devotional + Bhojpuri dropped)
        assertEquals(2, snapshot.quickPicks.size)
        assertEquals("BddP6PYo2gs", snapshot.quickPicks[0].id)
        assertEquals("Kesariya", snapshot.quickPicks[0].title)
        assertEquals("Pritam, Arijit Singh", snapshot.quickPicks[0].artist)
        assertEquals("Brahmastra", snapshot.quickPicks[0].album)
        assertTrue(snapshot.quickPicks[0].artworkUri?.contains("w544-h544") == true)
        assertFalse(snapshot.quickPicks.any { it.id == "dev_1" || it.id == "bhoj_1" })

        // 2. Listen again parsed
        assertEquals(1, snapshot.listenAgain.size)
        assertEquals("ElZfdU54Cp8", snapshot.listenAgain[0].id)
        assertEquals("Apna Bana Le", snapshot.listenAgain[0].title)
        assertEquals("Arijit Singh", snapshot.listenAgain[0].artist)

        // 3. Mixed for you parsed as mix items with browseId + cover
        assertEquals(2, snapshot.mixes.size)
        assertEquals("VLRDTMAK5uy_super", snapshot.mixes[0].browseId)
        assertEquals("My Supermix", snapshot.mixes[0].title)
        assertEquals("https://lh3.googleusercontent.com/mix0=w544-h544", snapshot.mixes[0].coverCollage.first())
        assertEquals("VLRDTMAK5uy_mix1", snapshot.mixes[1].browseId)

        // 4. Daily discover & New releases parsed
        assertEquals(3, snapshot.dailyDiscover.size)
        assertEquals(1, snapshot.newReleasesAlbums.size)
        assertEquals("MPREb_new_horizon", snapshot.newReleasesAlbums[0].id)

        // 5. Extra shelves capped at 3 with real titles ("More like Arijit Singh" prioritized)
        assertEquals(3, snapshot.extraShelves.size)
        assertEquals(
            listOf("More like Arijit Singh", "Forgotten favourites", "Late night chill"),
            snapshot.extraShelves.map { it.title }
        )
        assertEquals(AccountShelfKind.SONGS, snapshot.extraShelves[0].kind)
    }

    @Test
    fun quickPicksSnapshotDoesNotMutateWhenSongPlayed() {
        val snapshot = AccountHomeParser.parse(sampleFeMusicHomeJson).toSnapshot()
        val initialRaw = mapOf(
            HomeSectionId.QUICK_PICKS to HomeSectionState.Success(
                sectionId = HomeSectionId.QUICK_PICKS,
                title = "Quick picks",
                content = HomeSectionContent.Songs(snapshot.quickPicks)
            ),
            HomeSectionId.ACCOUNT_SHELVES to HomeSectionState.Success(
                sectionId = HomeSectionId.ACCOUNT_SHELVES,
                title = "More like Arijit Singh",
                content = HomeSectionContent.AccountShelves(snapshot.extraShelves)
            )
        )

        val before = (HomeFeedDeduplicator.processSections(initialRaw)[HomeSectionId.QUICK_PICKS] as HomeSectionState.Success)
            .content as HomeSectionContent.Songs

        val withResume = initialRaw + (
            HomeSectionId.RESUME to HomeSectionState.Success(
                sectionId = HomeSectionId.RESUME,
                title = "Pick up where you left",
                content = HomeSectionContent.Resume(snapshot.quickPicks[0], 45_000L)
            )
        )
        val after = (HomeFeedDeduplicator.processSections(withResume)[HomeSectionId.QUICK_PICKS] as HomeSectionState.Success)
            .content as HomeSectionContent.Songs

        assertEquals(before.songs.map { it.id }, after.songs.map { it.id })
    }
}
