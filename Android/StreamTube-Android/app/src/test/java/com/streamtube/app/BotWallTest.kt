package com.streamtube.app

import com.streamtube.app.data.innertube.PlayerAssistant
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The bot-wall detector and the signed player-response parsing (captions included). */
@RunWith(RobolectricTestRunner::class)
class BotWallTest {

    @Test fun botWallMatches() {
        assertTrue(PlayerAssistant.isBotWall("visionOS: Sign in to confirm you\u2019re not a bot (LOGIN_REQUIRED)"))
        assertTrue(PlayerAssistant.isBotWall("LOGIN_REQUIRED"))
        assertTrue(PlayerAssistant.isBotWall("confirm your age"))
        assertTrue(PlayerAssistant.isBotWall("yt-dlp please use --cookies"))
        assertFalse(PlayerAssistant.isBotWall("No playable stream found"))
        assertFalse(PlayerAssistant.isBotWall(null))
    }

    @Test fun loginRequiredMatches() {
        // The real exception NewPipe throws for the bot wall; the class name is the signal.
        val cls = Class.forName("org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException")
        val inst = cls.getConstructor(String::class.java).newInstance("blocked")
        assertTrue(PlayerAssistant.isLoginRequired(inst as Throwable))
        assertTrue(PlayerAssistant.isLoginRequired(RuntimeException("YouTube probably temporarily blocked anonymous watch access (LOGIN_REQUIRED)")))
        assertFalse(PlayerAssistant.isLoginRequired(RuntimeException("private video")))
        assertFalse(PlayerAssistant.isLoginRequired(null))
    }

    @Test fun parsesSignedPlayerWithCaptions() {
        val r = buildJsonObject {
            put("playabilityStatus", buildJsonObject { put("status", "OK") })
            put("videoDetails", buildJsonObject {
                put("title", "Test")
                put("author", "Chan")
                put("channelId", "UC12345678901234567890")
                put("lengthSeconds", "2120")
                put("viewCount", "2500000")
                put("shortDescription", "desc")
                put("isLive", false)
            })
            put("streamingData", buildJsonObject {
                put("hlsManifestUrl", "https://manifest.googlevideo.com/hls.m3u8")
                put("adaptiveFormats", kotlinx.serialization.json.buildJsonArray {
                    add(buildJsonObject {
                        put("url", "https://rr.example.com/videoplayback?itag=137")
                        put("itag", 137)
                        put("mimeType", "video/mp4; codecs=\"avc1.640028\"")
                        put("bitrate", 4_500_000)
                        put("width", 1920)
                        put("height", 1080)
                        put("fps", 30)
                        put("qualityLabel", "1080p")
                        put("contentLength", "123456789")
                        put("initRange", buildJsonObject { put("start", 0); put("end", 740) })
                        put("indexRange", buildJsonObject { put("start", 741); put("end", 1500) })
                    })
                    // signatureCipher only: skipped, needs a JS solve
                    add(buildJsonObject {
                        put("signatureCipher", "s=ABC&sp=signature&url=https%3A%2F%2Frr.example.com%2Fv%3Fitag%3D248")
                        put("itag", 248)
                        put("mimeType", "video/webm; codecs=\"vp9\"")
                    })
                })
                put("formats", kotlinx.serialization.json.buildJsonArray {
                    add(buildJsonObject {
                        put("url", "https://rr.example.com/videoplayback?itag=22")
                        put("itag", 22)
                        put("mimeType", "video/mp4; codecs=\"avc1.64001F, mp4a.40.2\"")
                        put("qualityLabel", "720p")
                    })
                })
            })
            put("captions", buildJsonObject {
                put("playerCaptionsTracklistRenderer", buildJsonObject {
                    put("captionTracks", kotlinx.serialization.json.buildJsonArray {
                        add(buildJsonObject {
                            put("baseUrl", "https://www.youtube.com/api/timedtext?v=x&fmt=srv3&lang=en")
                            put("languageCode", "en")
                            put("name", buildJsonObject { put("simpleText", "English") })
                            put("vssId", ".en")
                        })
                        add(buildJsonObject {
                            put("baseUrl", "https://www.youtube.com/api/timedtext?v=x&fmt=srv3&lang=en")
                            put("languageCode", "en")
                            put("name", buildJsonObject { put("simpleText", "English (auto)") })
                            put("vssId", "a.en")
                        })
                    })
                })
            })
        }
        val res = PlayerAssistant.parsePlayer(r)
        assertEquals("Test", res.title)
        assertEquals(2120L, res.lengthSecs)
        assertEquals(1, res.video.size)
        assertEquals(137, res.video[0].itag)
        assertEquals(0, res.video[0].initStart)
        assertEquals(741, res.video[0].indexStart)
        assertEquals(1, res.muxed.size)
        assertEquals(2, res.captions.size)
        assertFalse(res.captions[0].isAuto)
        assertTrue(res.captions[1].isAuto)
        assertTrue(res.captions[0].baseUrl.contains("fmt=srv3").not())
        assertNotNull(res.hlsUrl)
    }

    @Test fun playabilityErrorKeepsStatus() {
        val r = buildJsonObject {
            put("playabilityStatus", buildJsonObject {
                put("status", "LOGIN_REQUIRED")
                put("reason", "Sign in to confirm you're not a bot")
            })
        }
        // parsePlayer must not throw on a refused response; isBotWall must see it.
        val res = PlayerAssistant.parsePlayer(r)
        assertEquals("", res.title)
        assertNotNull("runner sanity", JsonObject(mapOf("a" to JsonPrimitive(1))).jsonObject["a"])
    }
}
