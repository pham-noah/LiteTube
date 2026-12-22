package com.litetube.app

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser
import com.litetube.app.player.CenteredSubtitleParserFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * YouTube's auto-generated captions carry `align:start position:0%` on every cue, which pinned the
 * captions to the left edge of the screen. The player's parser factory drops that positioning for
 * the app's own caption tracks — and only for those.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class CenteredSubtitleParserTest {

    // The first cues of a real YouTube auto-caption VTT (format=vtt), verbatim.
    private val youTubeVtt = """
        WEBVTT
        Kind: captions
        Language: en

        00:00:00.160 --> 00:00:01.829 align:start position:0%
         
        Bro<00:00:00.480><c> had</c><00:00:00.719><c> to</c><00:00:00.880><c> shut</c><00:00:01.120><c> down.</c>

        00:00:01.829 --> 00:00:03.429 align:start position:0%
        Bro had to shut down.
    """.trimIndent()

    private fun format(id: String? = null, mime: String = MimeTypes.TEXT_VTT): Format =
        Format.Builder().apply { if (id != null) setId(id); setSampleMimeType(mime) }.build()

    private fun cues(parser: SubtitleParser, vtt: String): List<Cue> {
        val out = ArrayList<CuesWithTiming>()
        parser.parse(vtt.toByteArray(), SubtitleParser.OutputOptions.allCues()) { out.add(it) }
        return out.flatMap { it.cues }
    }

    @Test fun rawYouTubeVttIsLeftPinned() {
        // Sanity check for the fixture: the stock parser does carry YouTube's positioning.
        val raw = cues(DefaultSubtitleParserFactory().create(format()), youTubeVtt)
        assertTrue(raw.isNotEmpty())
        assertEquals(0f, raw.first().position, 0.0001f)
    }

    @Test fun youTubeCaptionsAreRecentered() {
        val parser = CenteredSubtitleParserFactory().create(format())
        val fixed = cues(parser, youTubeVtt)
        assertTrue(fixed.isNotEmpty())
        for (cue in fixed) {
            assertEquals(Cue.DIMEN_UNSET, cue.position, 0f)
            assertEquals(Cue.TYPE_UNSET, cue.positionAnchor)
            assertEquals(Cue.DIMEN_UNSET, cue.size, 0f)
            assertEquals(Cue.DIMEN_UNSET, cue.line, 0f)
            assertEquals(Cue.TYPE_UNSET, cue.lineAnchor)
            assertNull(cue.textAlignment)
        }
    }

    @Test fun recentredCueStillHasItsText() {
        val parser = CenteredSubtitleParserFactory().create(format())
        val fixed = cues(parser, youTubeVtt)
        assertTrue(fixed.any { it.text?.toString()?.contains("Bro had to shut down") == true })
    }

    @Test fun externalSubtitleFileKeepsItsLayout() {
        val parser = CenteredSubtitleParserFactory().create(format(id = "external-caption"))
        val kept = cues(parser, youTubeVtt)
        assertTrue(kept.isNotEmpty())
        assertEquals(0f, kept.first().position, 0.0001f)
        assertFalse(kept.first().position == Cue.DIMEN_UNSET)
    }

    @Test fun otherFormatsAreDelegated() {
        val factory = CenteredSubtitleParserFactory()
        assertTrue(factory.supportsFormat(format(mime = MimeTypes.TEXT_VTT)))
        assertTrue(factory.supportsFormat(format(mime = MimeTypes.APPLICATION_SUBRIP)))
    }
}
