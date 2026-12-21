package com.streamtube.app

import com.streamtube.app.data.account.parseChannels
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The channel switcher parser (PR #569, ported from desktop): own channel + its
 * brand accounts are listed; other Google accounts in the same browser are not.
 */
@RunWith(RobolectricTestRunner::class)
class ChannelSwitchTest {

    private fun item(name: String, handle: String, datasync: String, pageId: String?, selected: Boolean): JsonObject {
        val tokens = mutableListOf<kotlinx.serialization.json.JsonElement>(
            buildJsonObject { put("accountStateToken", buildJsonObject { put("hasChannel", JsonPrimitive(true)) }) },
            buildJsonObject { put("datasyncIdToken", buildJsonObject { put("datasyncIdToken", datasync) }) },
        )
        if (pageId != null) tokens += buildJsonObject { put("pageIdToken", buildJsonObject { put("pageId", pageId) }) }
        return buildJsonObject {
            put("accountItem", buildJsonObject {
                put("accountName", buildJsonObject { put("simpleText", name) })
                put("channelHandle", buildJsonObject { put("simpleText", handle) })
                put("accountPhoto", buildJsonObject {
                    put("thumbnails", kotlinx.serialization.json.buildJsonArray {
                        add(buildJsonObject {
                            put("url", "https://yt3.example/photo.jpg"); put("width", 88); put("height", 88)
                        })
                    })
                })
                put("isSelected", JsonPrimitive(selected))
                put("serviceEndpoint", buildJsonObject {
                    put("selectActiveIdentityEndpoint", buildJsonObject {
                        put("supportedTokens", kotlinx.serialization.json.buildJsonArray { tokens.forEach { add(it) } })
                    })
                })
            })
        }
    }

    private fun list(items: List<kotlinx.serialization.json.JsonElement>) =
        buildJsonObject { put("contents", kotlinx.serialization.json.buildJsonArray { items.forEach { add(it) } }) }

    @Test fun listsTheOwnChannelAndItsBrandAccounts() {
        val channels = parseChannels(list(listOf(
            item("Noah", "@noah", "1000||", null, true),
            item("Aistina", "@aistina_ber", "2000||1000", "11111111111111111111", false),
            item("Work", "@work", "3000||", null, false),
        )))
        assertEquals(listOf("Noah", "Aistina"), channels.map { it.name })
        assertEquals(null, channels[0].pageId)
        assertEquals("11111111111111111111", channels[1].pageId)
        assertEquals("@aistina_ber", channels[1].handle)
        assertEquals("https://yt3.example/photo.jpg", channels[1].avatar)
        assertEquals("Aistina  ·  @aistina_ber", channels[1].label)
    }

    @Test fun aBrandAccountOfAnotherLoginIsLeftOut() {
        val channels = parseChannels(list(listOf(
            item("Noah", "@noah", "1000||", null, true),
            item("Someone else's", "@other", "4000||9000", "22222222222222222222", false),
        )))
        assertEquals(1, channels.size)
    }

    @Test fun withoutTheOwnChannelNothingIsListed() {
        assertTrue(parseChannels(list(listOf(
            item("Aistina", "@aistina_ber", "2000||1000", "11111111111111111111", false),
        ))).isEmpty())
        assertTrue(parseChannels(buildJsonObject { put("contents", kotlinx.serialization.json.buildJsonArray {}) }).isEmpty())
    }

    @Test fun labelWithoutHandleIsJustTheName() {
        assertEquals("Noah", com.streamtube.app.data.account.Channel("Noah").label)
    }
}
