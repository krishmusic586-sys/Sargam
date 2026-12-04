package com.sargam.player.data.remote.source

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YtmLibraryParserTest {

    @Test
    fun parseLikedSongsPage_extractsSongsContinuationAndSkipsUnavailable() {
        val page1Json = """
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
                                "musicPlaylistShelfRenderer": {
                                  "contents": [
                                    {
                                      "musicResponsiveListItemRenderer": {
                                        "thumbnail": {
                                          "musicThumbnailRenderer": {
                                            "thumbnail": {
                                              "thumbnails": [
                                                {"url": "https://lh3.googleusercontent.com/cover1=w60-h60-l90-rj", "width": 60, "height": 60},
                                                {"url": "https://lh3.googleusercontent.com/cover1=w226-h226-l90-rj", "width": 226, "height": 226}
                                              ]
                                            }
                                          }
                                        },
                                        "overlay": {
                                          "musicItemThumbnailOverlayRenderer": {
                                            "content": {
                                              "musicPlayButtonRenderer": {
                                                "playNavigationEndpoint": {
                                                  "watchEndpoint": {"videoId": "vid_1"}
                                                }
                                              }
                                            }
                                          }
                                        },
                                        "flexColumns": [
                                          {
                                            "musicResponsiveListItemFlexColumnRenderer": {
                                              "text": {
                                                "runs": [{"text": "Tum Hi Ho", "navigationEndpoint": {"watchEndpoint": {"videoId": "vid_1"}}}]
                                              }
                                            }
                                          },
                                          {
                                            "musicResponsiveListItemFlexColumnRenderer": {
                                              "text": {
                                                "runs": [
                                                  {"text": "Arijit Singh", "navigationEndpoint": {"browseEndpoint": {"browseId": "UCarijit"}}}
                                                ]
                                              }
                                            }
                                          },
                                          {
                                            "musicResponsiveListItemFlexColumnRenderer": {
                                              "text": {
                                                "runs": [
                                                  {"text": "Aashiqui 2", "navigationEndpoint": {"browseEndpoint": {"browseId": "MPREb_aashiqui"}}}
                                                ]
                                              }
                                            }
                                          }
                                        ],
                                        "fixedColumns": [
                                          {
                                            "musicResponsiveListItemFixedColumnRenderer": {
                                              "text": {"runs": [{"text": "4:22"}]}
                                            }
                                          }
                                        ]
                                      }
                                    },
                                    {
                                      "musicResponsiveListItemRenderer": {
                                        "musicItemRendererDisplayPolicy": "MUSIC_ITEM_RENDERER_DISPLAY_POLICY_GREY_OUT",
                                        "overlay": {
                                          "musicItemThumbnailOverlayRenderer": {
                                            "content": {
                                              "musicPlayButtonRenderer": {
                                                "playNavigationEndpoint": {
                                                  "watchEndpoint": {"videoId": "vid_grey"}
                                                }
                                              }
                                            }
                                          }
                                        },
                                        "flexColumns": [
                                          {
                                            "musicResponsiveListItemFlexColumnRenderer": {
                                              "text": {"runs": [{"text": "Unavailable Song"}]}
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
                                              "text": {"runs": [{"text": "[Deleted video]"}]}
                                            }
                                          }
                                        ]
                                      }
                                    }
                                  ],
                                  "continuations": [
                                    {
                                      "nextContinuationData": {
                                        "continuation": "CONT_TOKEN_PAGE_2"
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

        val page2Json = """
            {
              "continuationContents": {
                "musicPlaylistShelfContinuation": {
                  "contents": [
                    {
                      "musicResponsiveListItemRenderer": {
                        "isAvailable": false,
                        "playlistItemData": {"videoId": "vid_unavailable_flag"},
                        "flexColumns": [
                          {
                            "musicResponsiveListItemFlexColumnRenderer": {
                              "text": {"runs": [{"text": "Blocked Track"}]}
                            }
                          }
                        ]
                      }
                    },
                    {
                      "musicResponsiveListItemRenderer": {
                        "thumbnail": {
                          "musicThumbnailRenderer": {
                            "thumbnail": {
                              "thumbnails": [
                                {"url": "https://lh3.googleusercontent.com/cover2=w120-h120-l90-rj", "width": 120, "height": 120}
                              ]
                            }
                          }
                        },
                        "playlistItemData": {"videoId": "vid_2"},
                        "flexColumns": [
                          {
                            "musicResponsiveListItemFlexColumnRenderer": {
                              "text": {"runs": [{"text": "Kesariya"}]}
                            }
                          },
                          {
                            "musicResponsiveListItemFlexColumnRenderer": {
                              "text": {"runs": [{"text": "Pritam"}]}
                            }
                          },
                          {
                            "musicResponsiveListItemFlexColumnRenderer": {
                              "text": {"runs": [{"text": "Brahmastra"}]}
                            }
                          }
                        ],
                        "fixedColumns": [
                          {
                            "musicResponsiveListItemFixedColumnRenderer": {
                              "text": {"runs": [{"text": "4:28"}]}
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val page1 = YtmLibraryParser.parseLikedSongsPage(page1Json)
        assertEquals(1, page1.songs.size)
        val first = page1.songs.first()
        assertEquals("vid_1", first.videoId)
        assertEquals("Tum Hi Ho", first.title)
        assertEquals("Arijit Singh", first.artist)
        assertEquals("UCarijit", first.artistId)
        assertEquals("Aashiqui 2", first.album)
        assertEquals(262_000L, first.durationMs)
        assertEquals("https://lh3.googleusercontent.com/cover1=w1000-h1000-l90-rj", first.artworkUri)
        assertEquals("CONT_TOKEN_PAGE_2", page1.continuationToken)

        val page2 = YtmLibraryParser.parseLikedSongsPage(page2Json)
        assertEquals(1, page2.songs.size)
        assertEquals("vid_2", page2.songs.first().videoId)
        assertEquals("Kesariya", page2.songs.first().title)
        assertNull(page2.continuationToken)
    }

    @Test
    fun parsePlaylistsAlbumsAndArtists_extractsAllAndSkipsAutoYourLikes() {
        val playlistsJson = """
            {
              "contents": {
                "singleColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [{
                            "gridRenderer": {
                              "items": [
                                {
                                  "musicTwoRowItemRenderer": {
                                    "title": {"runs": [{"text": "Your likes"}]},
                                    "subtitle": {"runs": [{"text": "Auto playlist • 120 songs"}]},
                                    "navigationEndpoint": {"browseEndpoint": {"browseId": "VLLM"}},
                                    "thumbnailRenderer": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://lh3.googleusercontent.com/lm=w120-h120", "width": 120, "height": 120}]}}}
                                  }
                                },
                                {
                                  "musicTwoRowItemRenderer": {
                                    "title": {"runs": [{"text": "Late Night Drive"}]},
                                    "subtitle": {"runs": [{"text": "Playlist • Manish • 24 songs"}]},
                                    "navigationEndpoint": {"browseEndpoint": {"browseId": "VLPL12345"}},
                                    "thumbnailRenderer": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://lh3.googleusercontent.com/pl=w544-h544-l90-rj", "width": 544, "height": 544}]}}}
                                  }
                                }
                              ]
                            }
                          }]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """.trimIndent()

        val albumsJson = """
            {
              "contents": {
                "singleColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [{
                            "gridRenderer": {
                              "items": [{
                                "musicTwoRowItemRenderer": {
                                  "title": {"runs": [{"text": "Rockstar"}]},
                                  "subtitle": {"runs": [{"text": "Album • A. R. Rahman • 2011"}]},
                                  "navigationEndpoint": {"browseEndpoint": {"browseId": "MPREb_rockstar"}},
                                  "thumbnailRenderer": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://lh3.googleusercontent.com/alb=w226-h226-l90-rj", "width": 226, "height": 226}]}}}
                                }
                              }]
                            }
                          }]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """.trimIndent()

        val artistsJson = """
            {
              "contents": {
                "singleColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [{
                            "musicShelfRenderer": {
                              "contents": [{
                                "musicResponsiveListItemRenderer": {
                                  "navigationEndpoint": {"browseEndpoint": {"browseId": "UC_shreya"}},
                                  "thumbnail": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://lh3.googleusercontent.com/art=w120-h120", "width": 120, "height": 120}]}}},
                                  "flexColumns": [
                                    {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Shreya Ghoshal"}]}}},
                                    {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "18.5M subscribers"}]}}}
                                  ]
                                }
                              }]
                            }
                          }]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """.trimIndent()

        val playlists = YtmLibraryParser.parsePlaylistsPage(playlistsJson).playlists
        assertEquals(1, playlists.size)
        assertEquals("VLPL12345", playlists.first().browseId)
        assertEquals("Late Night Drive", playlists.first().title)
        assertEquals("Manish", playlists.first().owner)
        assertEquals(24, playlists.first().trackCount)
        assertEquals("https://lh3.googleusercontent.com/pl=w1000-h1000-l90-rj", playlists.first().coverUrl)

        val albums = YtmLibraryParser.parseAlbumsPage(albumsJson).albums
        assertEquals(1, albums.size)
        assertEquals("MPREb_rockstar", albums.first().browseId)
        assertEquals("Rockstar", albums.first().title)
        assertEquals("A. R. Rahman", albums.first().artist)
        assertEquals("2011", albums.first().year)

        val artists = YtmLibraryParser.parseArtistsPage(artistsJson).artists
        assertEquals(1, artists.size)
        assertEquals("UC_shreya", artists.first().browseId)
        assertEquals("Shreya Ghoshal", artists.first().name)
        assertEquals("18.5M subscribers", artists.first().subscriberCount)
        assertTrue(artists.first().photoUrl?.contains("=w1000-h1000") == true)
    }
}
