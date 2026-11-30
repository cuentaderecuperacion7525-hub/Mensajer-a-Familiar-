package com.example.util

import org.json.JSONObject
import java.util.Locale

enum class StatusReplyKind {
    PHOTO,
    VIDEO,
    TEXT
}

data class StatusReplyPayload(
    val statusId: String,
    val ownerMemberId: String,
    val ownerName: String,
    val kind: StatusReplyKind,
    val snippet: String = "",
    val backgroundHex: String = "#128C7E",
    val videoDurationSec: Int = 0
)

data class DecodedStatusReply(
    val payload: StatusReplyPayload,
    val replyText: String,
    val thumbnailData: String?
)

/**
 * Encodes and decodes status replies inside existing Firestore-approved `ChatMessageEntity`
 * (`type = TEXT`, `text` <= 4000 chars, optional `videoThumbnailData` <= 150,000 chars).
 */
object StatusReplyCodec {
    private const val PREFIX = "fstatusreply:"
    private const val MAX_TEXT_FIELD_LEN = 4000

    fun isStatusReply(rawText: String?): Boolean = rawText?.startsWith(PREFIX) == true

    fun encode(payload: StatusReplyPayload, replyText: String): String {
        val cleanReply = replyText.trim()
        val obj = JSONObject().apply {
            put("sid", payload.statusId.take(48))
            put("oid", payload.ownerMemberId.take(48))
            put("on", payload.ownerName.trim().ifBlank { "Familiar" }.take(60))
            put("k", payload.kind.name)
            if (payload.snippet.isNotBlank()) {
                put("sn", payload.snippet.trim().take(120))
            }
            if (payload.backgroundHex.isNotBlank()) {
                put("bg", payload.backgroundHex.trim().take(16))
            }
            if (payload.videoDurationSec > 0) {
                put("vd", payload.videoDurationSec.coerceAtLeast(0))
            }
        }
        val header = "$PREFIX$obj"
        if (cleanReply.isEmpty()) return header.take(MAX_TEXT_FIELD_LEN)
        val remaining = (MAX_TEXT_FIELD_LEN - header.length - 1).coerceAtLeast(0)
        return if (remaining == 0) header.take(MAX_TEXT_FIELD_LEN)
        else "$header\n${cleanReply.take(remaining)}"
    }

    fun decode(rawText: String?, thumbnailData: String? = null): DecodedStatusReply? {
        if (rawText.isNullOrBlank() || !rawText.startsWith(PREFIX)) return null
        val afterPrefix = rawText.removePrefix(PREFIX)
        val nlIdx = afterPrefix.indexOf('\n')
        val jsonPart = (if (nlIdx >= 0) afterPrefix.substring(0, nlIdx) else afterPrefix).trim()
        val bodyPart = if (nlIdx >= 0 && nlIdx + 1 <= afterPrefix.length) {
            afterPrefix.substring(nlIdx + 1)
        } else {
            ""
        }
        return runCatching {
            val obj = JSONObject(jsonPart)
            val kind = runCatching {
                StatusReplyKind.valueOf(obj.optString("k", StatusReplyKind.TEXT.name).uppercase(Locale.US))
            }.getOrDefault(StatusReplyKind.TEXT)
            val payload = StatusReplyPayload(
                statusId = obj.optString("sid", ""),
                ownerMemberId = obj.optString("oid", ""),
                ownerName = obj.optString("on", "Familiar").ifBlank { "Familiar" },
                kind = kind,
                snippet = obj.optString("sn", ""),
                backgroundHex = obj.optString("bg", "#128C7E").ifBlank { "#128C7E" },
                videoDurationSec = obj.optInt("vd", 0).coerceAtLeast(0)
            )
            DecodedStatusReply(
                payload = payload,
                replyText = bodyPart,
                thumbnailData = thumbnailData?.takeIf { it.isNotBlank() }
            )
        }.getOrNull()
    }

    fun extractDisplayText(rawText: String?): String {
        val raw = rawText ?: return ""
        return decode(raw)?.replyText ?: raw
    }

    fun preservePrefixOnEdit(existingRawText: String?, newCleanDisplayText: String): String {
        val clean = newCleanDisplayText.trim()
        if (existingRawText.isNullOrBlank() || !existingRawText.startsWith(PREFIX)) return clean
        val nlIdx = existingRawText.indexOf('\n')
        val header = if (nlIdx >= 0) existingRawText.substring(0, nlIdx) else existingRawText
        if (clean.isEmpty()) return header.take(MAX_TEXT_FIELD_LEN)
        val remaining = (MAX_TEXT_FIELD_LEN - header.length - 1).coerceAtLeast(0)
        return if (remaining == 0) header.take(MAX_TEXT_FIELD_LEN)
        else "$header\n${clean.take(remaining)}"
    }

    fun formatQuoteHeaderTitle(payload: StatusReplyPayload, activeMemberId: String): String {
        return if (activeMemberId.isNotBlank() && payload.ownerMemberId == activeMemberId) {
            "Tú • Momento"
        } else {
            "${payload.ownerName.ifBlank { "Familiar" }} • Momento"
        }
    }

    fun formatCompactDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    fun formatQuoteSubtitle(payload: StatusReplyPayload): String {
        return when (payload.kind) {
            StatusReplyKind.VIDEO -> {
                val base = if (payload.videoDurationSec > 0) {
                    "Video (${formatCompactDuration(payload.videoDurationSec)})"
                } else {
                    "Video"
                }
                if (payload.snippet.isNotBlank()) "$base · ${payload.snippet}" else base
            }
            StatusReplyKind.PHOTO -> {
                if (payload.snippet.isNotBlank()) "Foto · ${payload.snippet}" else "Foto"
            }
            StatusReplyKind.TEXT -> {
                payload.snippet.ifBlank { "Momento de texto" }
            }
        }
    }
}
