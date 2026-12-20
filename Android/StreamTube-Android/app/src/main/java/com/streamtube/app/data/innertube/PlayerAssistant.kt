package com.streamtube.app.data.innertube

import com.streamtube.app.data.innertube.J.get
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** A player response mapped to the app's models, plus the playability error when YouTube refused it. */
class PlayerResult(val details: PlayerDetails?, val error: String?)

data class PlayerDetails(
    val title: String,
    val author: String,
    val channelId: String,
    val lengthSecs: Long,
    val viewCount: Long?,
    val description: String,
    val isLive: Boolean,
    val hlsUrl: String?,
    val video: List<RawFormat>,
    val audio: List<RawFormat>,
    val muxed: List<RawFormat>,
    val captions: List<RawCaption>,
)

data class RawFormat(
    val url: String,
    val itag: Int,
    val mime: String,
    val codecs: String,
    val bitrate: Int,
    val width: Int,
    val height: Int,
    val fps: Int,
    val quality: String,
    val contentLength: Long?,
    val initStart: Int,
    val initEnd: Int,
    val indexStart: Int,
    val indexEnd: Int,
    val audioTrackId: String?,
    val audioIsDefault: Boolean,
    val audioDisplayName: String?,
)

/** One caption track as YouTube lists it: a baseUrl taking &fmt=vtt / &fmt=json3. */
data class RawCaption(
    val baseUrl: String,
    val languageCode: String,
    val name: String,
    val isAuto: Boolean,
    val isTranslatable: Boolean,
)

/**
 * The assistant that asks YouTube for the video, across the clients the app can speak as
 * (port of the desktop app's streams.rs). The happy path stays anonymous and visionOS-first;
 * when YouTube answers LOGIN_REQUIRED ("Sign in to confirm you're not a bot") the account is
 * asked instead — the TV sign-in's token on the TV client, else the browser session's cookies
 * on WEB — which is the only permanent way past a flagged address: signed-in playback is never
 * refused for being a bot, on any network.
 */
object PlayerAssistant {

    private const val VISION_VERSION = "1.02"
    private const val VISION_UA =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"
    private const val IOS_VERSION = "20.10.4"
    private const val IOS_UA =
        "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
    private const val VR_VERSION = "1.65.10"
    private const val VR_UA =
        "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
    private const val ANDROID_VERSION = "20.10.38"
    private const val ANDROID_UA =
        "com.google.android.youtube/20.10.38 (Linux; U; Android 11) gzip"
    private const val TV_VERSION = "5.20251120"
    private const val TV_UA =
        "Mozilla/5.0 (SMART-TV; Linux; Tizen 2.4.0) AppleWebKit/538.1 (KHTML, like Gecko) Version/2.4.0 TV Safari/538.1"

    /** Whether YouTube refused this caller as a bot / asked for verification. Mirror of the desktop's bot_check + needs_sign_in. */
    fun isBotWall(error: String?): Boolean {
        if (error == null) return false
        val e = error.lowercase()
        return e.contains("not a bot") || e.contains("login_required") ||
            e.contains("confirm your age") || e.contains("age_check_required") ||
            e.contains("sign in to confirm") || e.contains("--cookies")
    }

    /** LOGIN_REQUIRED carrying the bot reason, the shape NewPipe throws SignInConfirmNotBotException for. */
    fun isLoginRequired(error: Throwable?): Boolean {
        val e = error ?: return false
        if (e.javaClass.simpleName.contains("SignInConfirmNotBot")) return true
        val m = (e.message ?: "").lowercase()
        return m.contains("not a bot") || m.contains("login_required")
    }

    private fun playabilityError(r: JsonObject, label: String?): String? {
        val status = J.s(r, "/playabilityStatus/status").orEmpty()
        if (status == "OK" || status.isEmpty()) return null
        val reason = J.s(r, "/playabilityStatus/reason").orEmpty()
        val detail = when {
            reason.isEmpty() -> status
            status.isEmpty() -> reason
            reason.equals(status, ignoreCase = true) -> reason
            else -> "$reason ($status)"
        }
        return if (label != null) "$label: $detail" else detail
    }

    private fun parseFormat(f: JsonElement): RawFormat? {
        val url = J.str(f["url"]) ?: return null
        val mimeFull = J.str(f["mimeType"]).orEmpty()
        val (mime, codecs) = mimeFull.substringBefore(';').trim() to
            mimeFull.substringAfter(';', "").trim().removePrefix("codecs=").trim('"')
        return RawFormat(
            url = url,
            itag = (J.long(f["itag"]) ?: 0).toInt(),
            mime = mime,
            codecs = codecs,
            bitrate = (J.long(f["bitrate"]) ?: 0).toInt(),
            width = (J.long(f["width"]) ?: 0).toInt(),
            height = (J.long(f["height"]) ?: 0).toInt(),
            fps = (J.long(f["fps"]) ?: 0).toInt(),
            quality = J.str(f["qualityLabel"]).orEmpty(),
            contentLength = J.long(f["contentLength"]),
            initStart = (J.long(J.at(f, "/initRange/start")) ?: -1).toInt(),
            initEnd = (J.long(J.at(f, "/initRange/end")) ?: -1).toInt(),
            indexStart = (J.long(J.at(f, "/indexRange/start")) ?: -1).toInt(),
            indexEnd = (J.long(J.at(f, "/indexRange/end")) ?: -1).toInt(),
            audioTrackId = J.s(f, "/audioTrack/id"),
            audioIsDefault = J.bool(f["audioIsDefault"]) ?: J.bool(J.at(f, "/audioTrack/audioIsDefault")) ?: true,
            audioDisplayName = J.s(f, "/audioTrack/displayName"),
        )
    }

    /** VideoDetails out of a player response. formats whose URL is a signatureCipher are skipped (no JS solver delivers them). */
    fun parsePlayer(r: JsonObject): PlayerDetails {
        val vd = r["videoDetails"] ?: JsonObject(emptyMap())
        val sd = r["streamingData"] ?: JsonObject(emptyMap())
        val video = ArrayList<RawFormat>()
        val audio = ArrayList<RawFormat>()
        val muxed = ArrayList<RawFormat>()
        for (f in J.arr(sd["adaptiveFormats"])) {
            parseFormat(f)?.let { if (it.mime.startsWith("audio")) audio.add(it) else video.add(it) }
        }
        for (f in J.arr(sd["formats"])) {
            parseFormat(f)?.let { muxed.add(it) }
        }
        val captions = ArrayList<RawCaption>()
        for (t in J.arr(J.at(r, "/captions/playerCaptionsTracklistRenderer/captionTracks"))) {
            val base = J.str(t["baseUrl"]) ?: continue
            val vss = J.str(t["vssId"]).orEmpty()
            captions.add(
                RawCaption(
                    baseUrl = base.replace("&fmt=srv3", ""),
                    languageCode = J.str(t["languageCode"]).orEmpty(),
                    name = J.text(t["name"]),
                    isAuto = vss.startsWith("a."),
                    isTranslatable = J.bool(t["isTranslatable"]) ?: true,
                )
            )
        }
        return PlayerDetails(
            title = J.str(vd["title"]).orEmpty(),
            author = J.str(vd["author"]).orEmpty(),
            channelId = J.str(vd["channelId"]).orEmpty(),
            lengthSecs = J.str(vd["lengthSeconds"])?.toLongOrNull() ?: J.long(vd["lengthSeconds"]) ?: 0,
            viewCount = J.str(vd["viewCount"])?.toLongOrNull(),
            description = J.str(vd["shortDescription"]).orEmpty(),
            isLive = J.bool(vd["isLive"]) ?: false,
            hlsUrl = J.str(sd["hlsManifestUrl"]),
            video = video, audio = audio, muxed = muxed, captions = captions,
        )
    }

    /**
     * One anonymous player call. [client] is a VISIONOS / IOS / ANDROID_VR / ANDROID name.
     * Returns the parsed details, or an error string with the playability reason when refused.
     */
    suspend fun player(
        videoId: String,
        client: String,
        visitorData: String?,
        auth: InnerTubeAuth? = null,
        extraClient: Map<String, String> = emptyMap(),
    ): PlayerResult {
        val (name, version, id, ua, device) = when (client) {
            "IOS" -> ClientSpec("IOS", IOS_VERSION, "5", IOS_UA, mapOf(
                "deviceMake" to "Apple", "deviceModel" to "iPhone16,2",
                "osName" to "iPhone", "osVersion" to "18.3.2.22D82"))
            "ANDROID_VR" -> ClientSpec("ANDROID_VR", VR_VERSION, "28", VR_UA, mapOf(
                "deviceMake" to "Oculus", "deviceModel" to "Quest 3",
                "androidSdkVersion" to "32", "osName" to "Android", "osVersion" to "12L"))
            "ANDROID" -> ClientSpec("ANDROID", ANDROID_VERSION, "3", ANDROID_UA, mapOf(
                "androidSdkVersion" to "30", "osName" to "Android", "osVersion" to "11"))
            "TVHTML5" -> ClientSpec("TVHTML5", TV_VERSION, "7", TV_UA, mapOf(
                "deviceMake" to "Samsung", "deviceModel" to "UKS9800",
                "osName" to "Tizen", "osVersion" to "2.4.0", "userAgent" to TV_UA))
            else -> ClientSpec("VISIONOS", VISION_VERSION, "101", VISION_UA, mapOf(
                "deviceMake" to "Apple", "deviceModel" to "RealityDevice17,1",
                "osName" to "visionOS", "osVersion" to "26.5.23O471"))
        }
        val r = InnerTube.callRaw(
            "player",
            extraHeaders = listOf(
                "User-Agent" to ua,
                "X-YouTube-Client-Name" to id,
                "X-YouTube-Client-Version" to version,
                "Origin" to "https://www.youtube.com",
            ) + listOfNotNull(visitorData?.takeIf { it.isNotEmpty() }?.let { "X-Goog-Visitor-Id" to it }),
            auth = auth,
        ) {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", name)
                    put("clientVersion", version)
                    put("hl", InnerTube.language)
                    put("gl", InnerTube.region)
                    device.forEach { (k, v) -> put(k, v) }
                    extraClient.forEach { (k, v) -> put(k, v) }
                    if (!visitorData.isNullOrEmpty()) put("visitorData", visitorData)
                }
            }
        }
        val err = playabilityError(r, name)
        return if (err != null) PlayerResult(null, err) else PlayerResult(parsePlayer(r), null)
    }

    private data class ClientSpec(
        val name: String,
        val version: String,
        val id: String,
        val ua: String,
        val device: Map<String, String>,
    )
}
