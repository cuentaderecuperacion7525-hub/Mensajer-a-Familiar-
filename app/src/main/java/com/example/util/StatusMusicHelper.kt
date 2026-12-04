package com.example.util

import android.util.LruCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class StatusMusicTrack(
    val trackId: String,
    val title: String,
    val artist: String,
    val artworkUrl: String = "",
    val previewUrl: String,
    val durationSec: Int = 30,
    val muteOriginalVideo: Boolean = false,
    val trimStartSec: Int = 0,
    val trimDurationSec: Int = 30
)

enum class MusicBrowseCategory(val label: String, val defaultQuery: String) {
    SUGGESTIONS("Sugerencias", "exitos latinos 2025"),
    MOOD("Estado de ánimo", "musica alegre romantica"),
    GENRE("Género", "regional mexicano pop cumbia"),
    FAMILY("Cumpleaños y familia", "las mananitas cumpleanos"),
    FAVORITES("Favoritas", "")
}

object StatusMusicCodec {
    private const val PREFIX = "fmusic:"
    private const val SEP = "|fmusic:"
    private const val LAYER_PREFIX = "flayer:"
    private const val LAYER_SEP = "|flayer:"

    fun encodeTrack(track: StatusMusicTrack): String {
        val obj = JSONObject()
        obj.put("id", track.trackId.take(40))
        obj.put("t", track.title.take(80))
        obj.put("a", track.artist.take(70))
        obj.put("img", track.artworkUrl.take(260))
        obj.put("url", track.previewUrl.take(360))
        obj.put("d", track.durationSec.coerceIn(5, 90))
        if (track.muteOriginalVideo) {
            obj.put("mv", true)
        }
        if (track.trimStartSec > 0) {
            obj.put("s", track.trimStartSec.coerceIn(0, 85))
        }
        if (track.trimDurationSec != 30) {
            obj.put("td", track.trimDurationSec.coerceIn(5, 30))
        }
        return obj.toString()
    }

    fun decodeTrack(rawJson: String?): StatusMusicTrack? {
        if (rawJson.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(rawJson)
            val url = obj.optString("url", "").trim()
            val title = obj.optString("t", "").trim()
            if (url.isBlank() || title.isBlank()) return null
            val dur = obj.optInt("d", 30).coerceIn(5, 90)
            StatusMusicTrack(
                trackId = obj.optString("id", "").trim().ifBlank { url.hashCode().toString() },
                title = title,
                artist = obj.optString("a", "").trim().ifBlank { "Música" },
                artworkUrl = obj.optString("img", "").trim(),
                previewUrl = url,
                durationSec = dur,
                muteOriginalVideo = obj.optBoolean("mv", false),
                trimStartSec = obj.optInt("s", 0).coerceIn(0, (dur - 5).coerceAtLeast(0)),
                trimDurationSec = obj.optInt("td", 30).coerceIn(5, 30)
            )
        }.getOrNull()
    }

    fun encodeTrackList(tracks: List<StatusMusicTrack>): String {
        val arr = JSONArray()
        tracks.take(40).forEach { track ->
            runCatching { JSONObject(encodeTrack(track)) }.getOrNull()?.let { arr.put(it) }
        }
        return arr.toString()
    }

    fun decodeTrackList(rawJson: String?): List<StatusMusicTrack> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    decodeTrack(obj.toString())?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Packs music metadata into existing Firestore-approved status fields (`mediaData` / `videoThumbnailData`)
     * so no extra top-level Firestore document keys are required.
     */
    fun packStatusFields(
        mediaType: String,
        rawMediaData: String?,
        rawVideoThumbnailData: String?,
        musicTrack: StatusMusicTrack?
    ): Pair<String?, String?> = packFullStatusFields(
        mediaType = mediaType,
        rawMediaData = rawMediaData,
        rawVideoThumbnailData = rawVideoThumbnailData,
        musicTrack = musicTrack,
        overlayBundle = null
    )

    private const val MAX_VIDEO_THUMB_CHARS = 150_000

    fun packFullStatusFields(
        mediaType: String,
        rawMediaData: String?,
        rawVideoThumbnailData: String?,
        musicTrack: StatusMusicTrack?,
        overlayBundle: StatusOverlayBundle?
    ): Pair<String?, String?> {
        val cleanBundle = overlayBundle?.takeIf {
            !it.isEmptyEdits() || it.audienceMemberIds != null
        }
        val layerJson = cleanBundle?.let { StatusEditorCodec.encodeBundle(it) }
        val musicJson = musicTrack?.let { encodeTrack(it) }
        val isVideo = mediaType.equals("VIDEO", ignoreCase = true)

        var packedMedia = rawMediaData
        var packedThumb: String? = null
        val thumbBase = if (isVideo) rawVideoThumbnailData?.takeIf { it.isNotBlank() } else null

        if (isVideo && packedMedia != null && packedMedia.startsWith("chunked:")) {
            var header = packedMedia.substringBefore(SEP).substringBefore(LAYER_SEP)
            if (!musicJson.isNullOrBlank()) header = "$header$SEP$musicJson"
            if (!layerJson.isNullOrBlank()) header = "$header$LAYER_SEP$layerJson"
            packedMedia = header
            packedThumb = thumbBase?.take(MAX_VIDEO_THUMB_CHARS)
        } else {
            val metaSuffix = buildString {
                if (!musicJson.isNullOrBlank()) append("$SEP$musicJson")
                if (!layerJson.isNullOrBlank()) append("$LAYER_SEP$layerJson")
            }
            val metaStandalone = buildString {
                if (!musicJson.isNullOrBlank()) append("$PREFIX$musicJson")
                if (!layerJson.isNullOrBlank()) {
                    if (isNotEmpty()) append("$LAYER_SEP$layerJson") else append("$LAYER_PREFIX$layerJson")
                }
            }.ifEmpty { null }
            val safeStandalone = when {
                metaStandalone == null -> null
                metaStandalone.length <= MAX_VIDEO_THUMB_CHARS -> metaStandalone
                !layerJson.isNullOrBlank() && (LAYER_PREFIX.length + layerJson.length) <= MAX_VIDEO_THUMB_CHARS ->
                    "$LAYER_PREFIX$layerJson"
                cleanBundle?.audienceMemberIds != null -> {
                    val audienceOnly = StatusEditorCodec.encodeBundle(
                        StatusOverlayBundle(audienceMemberIds = cleanBundle.audienceMemberIds)
                    )
                    "$LAYER_PREFIX$audienceOnly".takeIf { it.length <= MAX_VIDEO_THUMB_CHARS }
                }
                else -> null
            }

            packedThumb = when {
                thumbBase == null -> safeStandalone
                metaSuffix.isEmpty() -> thumbBase.take(MAX_VIDEO_THUMB_CHARS)
                thumbBase.length + metaSuffix.length <= MAX_VIDEO_THUMB_CHARS -> "$thumbBase$metaSuffix"
                else -> safeStandalone
            }
        }

        return packedMedia to packedThumb
    }

    /**
     * Extracts clean `mediaData`, clean `videoThumbnailData`, and optional `StatusMusicTrack`.
     */
    fun unpackStatusFields(
        rawMediaData: String?,
        rawVideoThumbnailData: String?
    ): Triple<String?, String?, StatusMusicTrack?> {
        val full = unpackFullStatusFields(rawMediaData, rawVideoThumbnailData)
        return Triple(full.mediaData, full.videoThumbnailData, full.musicTrack)
    }

    data class UnpackedStatusPayload(
        val mediaData: String?,
        val videoThumbnailData: String?,
        val musicTrack: StatusMusicTrack?,
        val overlayBundle: StatusOverlayBundle?
    )

    fun unpackFullStatusFields(
        rawMediaData: String?,
        rawVideoThumbnailData: String?
    ): UnpackedStatusPayload {
        var cleanMedia = rawMediaData
        var cleanThumb = rawVideoThumbnailData
        var extractedMusic: StatusMusicTrack? = null
        var extractedBundle: StatusOverlayBundle? = null

        if (cleanMedia != null && cleanMedia.contains(LAYER_SEP)) {
            val layerPart = cleanMedia.substringAfterLast(LAYER_SEP)
            cleanMedia = cleanMedia.substringBeforeLast(LAYER_SEP)
            extractedBundle = StatusEditorCodec.decodeBundle(layerPart)
        }

        if (cleanMedia != null && cleanMedia.contains(SEP)) {
            extractedMusic = decodeTrack(cleanMedia.substringAfterLast(SEP))
            cleanMedia = cleanMedia.substringBeforeLast(SEP)
        }

        if (cleanThumb != null) {
            if (cleanThumb.startsWith(LAYER_PREFIX)) {
                extractedBundle = extractedBundle ?: StatusEditorCodec.decodeBundle(cleanThumb.removePrefix(LAYER_PREFIX))
                cleanThumb = null
            } else if (cleanThumb.contains(LAYER_SEP)) {
                val layerPart = cleanThumb.substringAfterLast(LAYER_SEP)
                cleanThumb = cleanThumb.substringBeforeLast(LAYER_SEP)
                extractedBundle = extractedBundle ?: StatusEditorCodec.decodeBundle(layerPart)
            }
        }

        if (cleanThumb != null) {
            when {
                cleanThumb.startsWith(PREFIX) -> {
                    if (extractedMusic == null) {
                        extractedMusic = decodeTrack(cleanThumb.removePrefix(PREFIX))
                    }
                    cleanThumb = null
                }
                cleanThumb.contains(SEP) -> {
                    if (extractedMusic == null) {
                        extractedMusic = decodeTrack(cleanThumb.substringAfterLast(SEP))
                    }
                    cleanThumb = cleanThumb.substringBeforeLast(SEP)
                }
            }
        }

        return UnpackedStatusPayload(
            mediaData = cleanMedia,
            videoThumbnailData = cleanThumb,
            musicTrack = extractedMusic,
            overlayBundle = extractedBundle
        )
    }
}

object StatusMusicCatalog {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val queryCache = LruCache<String, List<StatusMusicTrack>>(50)

    suspend fun searchTracks(query: String): Result<List<StatusMusicTrack>> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim().ifBlank { MusicBrowseCategory.SUGGESTIONS.defaultQuery }
        val cacheKey = cleanQuery.lowercase()
        queryCache.get(cacheKey)?.let { cached ->
            if (cached.isNotEmpty()) return@withContext Result.success(cached)
        }

        try {
            val encodedTerm = URLEncoder.encode(cleanQuery, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encodedTerm&media=music&entity=song&limit=25&country=MX"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("No se pudo consultar el catálogo (${response.code}).")
                }
                val bodyStr = response.body?.string().orEmpty()
                val parsed = parseItunesSearchJson(bodyStr)
                if (parsed.isNotEmpty()) {
                    queryCache.put(cacheKey, parsed)
                }
                Result.success(parsed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    internal fun parseItunesSearchJson(jsonText: String): List<StatusMusicTrack> {
        if (jsonText.isBlank()) return emptyList()
        val root = JSONObject(jsonText)
        val arr = root.optJSONArray("results") ?: return emptyList()
        val seenIds = HashSet<String>()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val title = item.optString("trackName", "").trim()
                val artist = item.optString("artistName", "").trim()
                val rawPreview = item.optString("previewUrl", "").trim()
                if (title.isBlank() || rawPreview.isBlank()) continue
                val previewUrl = if (rawPreview.startsWith("http://")) {
                    "https://${rawPreview.removePrefix("http://")}"
                } else {
                    rawPreview
                }
                if (!previewUrl.startsWith("https://")) continue

                val rawArtwork = item.optString("artworkUrl100", "").trim()
                val artworkUrl = when {
                    rawArtwork.startsWith("http://") -> "https://${rawArtwork.removePrefix("http://")}"
                    rawArtwork.startsWith("https://") -> rawArtwork
                    else -> ""
                }
                val idVal = item.optLong("trackId", 0L)
                val trackId = if (idVal > 0L) idVal.toString() else previewUrl.hashCode().toString()
                if (!seenIds.add(trackId)) continue

                add(
                    StatusMusicTrack(
                        trackId = trackId,
                        title = title,
                        artist = artist.ifBlank { "Artista" },
                        artworkUrl = artworkUrl,
                        previewUrl = previewUrl,
                        durationSec = 30
                    )
                )
            }
        }
    }
}
