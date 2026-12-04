package com.sargam.player.domain

import com.sargam.player.domain.util.AlbumBrowseIdParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumBrowseIdParserTest {

    @Test
    fun parseAlbumBrowseId_withAlbumInRuns_returnsBrowseId() {
        val sampleJson = """
        {
            "contents": {
                "singleColumnMusicWatchNextResultsRenderer": {
                    "tabbedRenderer": {
                        "watchNextTabbedResultsRenderer": {
                            "tabs": [
                                {
                                    "tabRenderer": {
                                        "content": {
                                            "musicQueueRenderer": {
                                                "content": {
                                                    "playlistPanelRenderer": {
                                                        "contents": [
                                                            {
                                                                "playlistPanelVideoRenderer": {
                                                                    "title": {"runs": [{"text": "Kesariya"}]},
                                                                    "longBylineText": {
                                                                        "runs": [
                                                                            {
                                                                                "text": "Arijit Singh",
                                                                                "navigationEndpoint": {
                                                                                    "browseEndpoint": {
                                                                                        "browseId": "UC_x5XG1OV2P6uZZ5FSM9Ttw"
                                                                                    }
                                                                                }
                                                                            },
                                                                            {
                                                                                "text": "Brahmastra",
                                                                                "navigationEndpoint": {
                                                                                    "browseEndpoint": {
                                                                                        "browseId": "MPREb_92HjkLK349xQ"
                                                                                    }
                                                                                }
                                                                            }
                                                                        ]
                                                                    }
                                                                }
                                                            }
                                                        ]
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            ]
                        }
                    }
                }
            }
        }
        """.trimIndent()

        val parsed = AlbumBrowseIdParser.parseAlbumBrowseId(sampleJson)
        assertEquals("MPREb_92HjkLK349xQ", parsed)
    }

    @Test
    fun parseAlbumBrowseId_withAlbumInMenu_returnsBrowseId() {
        val sampleJson = """
        {
            "playerOverlays": {
                "playerOverlayRenderer": {
                    "actions": [
                        {
                            "menuRenderer": {
                                "items": [
                                    {
                                        "menuNavigationItemRenderer": {
                                            "text": {"runs": [{"text": "View Album"}]},
                                            "navigationEndpoint": {
                                                "browseEndpoint": {
                                                    "browseId": "MPREb_kLx789Pqo"
                                                }
                                            }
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

        val parsed = AlbumBrowseIdParser.parseAlbumBrowseId(sampleJson)
        assertEquals("MPREb_kLx789Pqo", parsed)
    }

    @Test
    fun parseAlbumBrowseId_withoutAlbumEndpoint_returnsNull() {
        val sampleJson = """
        {
            "contents": {
                "singleColumnMusicWatchNextResultsRenderer": {
                    "tabbedRenderer": {
                        "watchNextTabbedResultsRenderer": {
                            "tabs": [
                                {
                                    "tabRenderer": {
                                        "content": {
                                            "playlistPanelVideoRenderer": {
                                                "title": {"runs": [{"text": "Standalone Video Track"}]},
                                                "longBylineText": {
                                                    "runs": [
                                                        {
                                                            "text": "Independent Creator",
                                                            "navigationEndpoint": {
                                                                "browseEndpoint": {
                                                                    "browseId": "UC1234567890abcdef"
                                                                }
                                                            }
                                                        }
                                                    ]
                                                }
                                            }
                                        }
                                    }
                                }
                            ]
                        }
                    }
                }
            }
        }
        """.trimIndent()

        val parsed = AlbumBrowseIdParser.parseAlbumBrowseId(sampleJson)
        assertNull(parsed)
    }

    @Test
    fun parseAlbumBrowseId_emptyOrInvalidJson_returnsNull() {
        assertNull(AlbumBrowseIdParser.parseAlbumBrowseId(null))
        assertNull(AlbumBrowseIdParser.parseAlbumBrowseId(""))
        assertNull(AlbumBrowseIdParser.parseAlbumBrowseId("not a json string"))
        assertNull(AlbumBrowseIdParser.parseAlbumBrowseId("{}"))
    }
}
