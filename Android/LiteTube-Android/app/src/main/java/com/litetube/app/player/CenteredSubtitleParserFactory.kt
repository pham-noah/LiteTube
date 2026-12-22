package com.litetube.app.player

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import androidx.media3.common.util.Consumer
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser

/**
 * Media3 parses YouTube's WebVTT captions as-is, and auto-generated ones carry
 * `align:start position:0%` on every cue. The player honours those settings, which pins the
 * caption text to the left edge of the screen instead of centring it (as the YouTube app does).
 *
 * This wraps the default subtitle parsers and drops the positioning from WebVTT captions so
 * Media3 lays them out centred at the bottom. Subtitle files the user added themselves keep
 * whatever layout they carry.
 */
@OptIn(UnstableApi::class)
internal class CenteredSubtitleParserFactory(
    private val delegate: SubtitleParser.Factory = DefaultSubtitleParserFactory(),
) : SubtitleParser.Factory {
    override fun supportsFormat(format: Format): Boolean = delegate.supportsFormat(format)

    override fun getCueReplacementBehavior(format: Format): Int = delegate.getCueReplacementBehavior(format)

    override fun create(format: Format): SubtitleParser {
        val parser = delegate.create(format)
        val isExternalFile = format.id == EXTERNAL_CAPTION_ID
        val isWebVtt = format.sampleMimeType == MimeTypes.TEXT_VTT
        // Only VTT that the app fetched itself (YouTube's caption tracks) is recentred.
        return if (isWebVtt && !isExternalFile) CenteredParser(parser) else parser
    }

    private class CenteredParser(private val inner: SubtitleParser) : SubtitleParser {
        override fun parse(
            data: ByteArray,
            offset: Int,
            length: Int,
            outputOptions: SubtitleParser.OutputOptions,
            output: Consumer<CuesWithTiming>,
        ) {
            inner.parse(data, offset, length, outputOptions) { cues -> output.accept(cues.recentered()) }
        }

        override fun getCueReplacementBehavior(): Int = inner.cueReplacementBehavior

        override fun reset() = inner.reset()
    }

    companion object {
        /** Matches the id [com.litetube.app.player.PlayerManager] gives the "add subtitle file" track. */
        const val EXTERNAL_CAPTION_ID = "external-caption"
    }
}

private fun CuesWithTiming.recentered(): CuesWithTiming {
    val fixed = ArrayList<Cue>(cues.size)
    for (cue in cues) {
        fixed.add(
            cue.buildUpon()
                // Back to the WebVTT defaults: no explicit position/size/line → centred at the bottom.
                .setPosition(Cue.DIMEN_UNSET)
                .setPositionAnchor(Cue.TYPE_UNSET)
                .setSize(Cue.DIMEN_UNSET)
                .setLine(Cue.DIMEN_UNSET, Cue.LINE_TYPE_FRACTION)
                .setLineAnchor(Cue.TYPE_UNSET)
                .setTextAlignment(null)
                .setMultiRowAlignment(null)
                .build()
        )
    }
    return CuesWithTiming(fixed, startTimeUs, durationUs)
}
