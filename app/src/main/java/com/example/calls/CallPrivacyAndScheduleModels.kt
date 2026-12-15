package com.example.calls

import com.example.data.model.CallType

enum class CallPrivacyMode(val key: String, val label: String) {
    EVERYONE("everyone", "Todos en la familia"),
    ADMINS_ONLY("admins_only", "Solo administradores"),
    SELECTED_MEMBERS("selected_members", "Familiares elegidos");

    companion object {
        fun fromKey(raw: String?): CallPrivacyMode =
            entries.find { it.key == raw } ?: EVERYONE
    }
}

data class CallPrivacyPolicy(
    val mode: CallPrivacyMode = CallPrivacyMode.EVERYONE,
    val allowedMemberIds: Set<String> = emptySet()
) {
    fun isCallerAllowed(callerId: String, callerIsAdmin: Boolean): Boolean = when (mode) {
        CallPrivacyMode.EVERYONE -> true
        CallPrivacyMode.ADMINS_ONLY -> callerIsAdmin
        CallPrivacyMode.SELECTED_MEMBERS -> callerId.isNotBlank() && allowedMemberIds.contains(callerId)
    }

    fun summaryLabel(): String = when (mode) {
        CallPrivacyMode.EVERYONE -> "Todos en la familia"
        CallPrivacyMode.ADMINS_ONLY -> "Solo administradores"
        CallPrivacyMode.SELECTED_MEMBERS -> when (allowedMemberIds.size) {
            0 -> "Nadie seleccionado"
            1 -> "1 familiar elegido"
            else -> "${allowedMemberIds.size} familiares elegidos"
        }
    }
}

data class ScheduledCallItem(
    val id: String,
    val ownerMemberId: String,
    val targetChatId: String,
    val targetTitle: String,
    val targetEmoji: String,
    val targetColorHex: String,
    val callType: CallType,
    val scheduledAtMs: Long,
    val note: String = ""
)

object CallPrivacyAndScheduleCodec {
    fun decodePrivacyMap(json: String?): Map<String, CallPrivacyPolicy> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = SimpleJsonReader(json).readValue() as? Map<*, *> ?: return emptyMap()
            val result = mutableMapOf<String, CallPrivacyPolicy>()
            root.forEach { (rawKey, rawVal) ->
                val memberId = (rawKey as? String)?.trim().orEmpty()
                val obj = rawVal as? Map<*, *> ?: return@forEach
                if (memberId.isBlank()) return@forEach
                val mode = CallPrivacyMode.fromKey(obj["mode"] as? String)
                val allowed = (obj["allowedIds"] as? List<*>)
                    ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }
                    ?.toSet()
                    .orEmpty()
                result[memberId] = CallPrivacyPolicy(mode = mode, allowedMemberIds = allowed)
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun encodePrivacyMap(map: Map<String, CallPrivacyPolicy>): String = buildString {
        append('{')
        var firstEntry = true
        map.forEach { (memberId, policy) ->
            if (memberId.isNotBlank()) {
                if (!firstEntry) append(',')
                firstEntry = false
                appendJsonString(memberId)
                append(':')
                append("{\"mode\":")
                appendJsonString(policy.mode.key)
                append(",\"allowedIds\":[")
                policy.allowedMemberIds.filter { it.isNotBlank() }.sorted().forEachIndexed { idx, id ->
                    if (idx > 0) append(',')
                    appendJsonString(id)
                }
                append("]}")
            }
        }
        append('}')
    }

    fun decodeScheduledCalls(json: String?): List<ScheduledCallItem> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = SimpleJsonReader(json).readValue() as? List<*> ?: return emptyList()
            arr.mapNotNull { raw ->
                val obj = raw as? Map<*, *> ?: return@mapNotNull null
                val id = (obj["id"] as? String)?.trim().orEmpty()
                val ownerMemberId = (obj["ownerMemberId"] as? String)?.trim().orEmpty()
                val targetChatId = (obj["targetChatId"] as? String)?.trim().orEmpty()
                val targetTitle = (obj["targetTitle"] as? String)?.trim().orEmpty()
                if (id.isBlank() || ownerMemberId.isBlank() || targetChatId.isBlank() || targetTitle.isBlank()) {
                    return@mapNotNull null
                }
                val typeName = (obj["callType"] as? String) ?: CallType.VOICE.name
                val callType = runCatching { CallType.valueOf(typeName) }.getOrDefault(CallType.VOICE)
                val scheduledAtMs = (obj["scheduledAtMs"] as? Number)?.toLong() ?: 0L
                val emoji = (obj["targetEmoji"] as? String).orEmpty().ifBlank { "📞" }
                val colorHex = (obj["targetColorHex"] as? String).orEmpty().ifBlank { "#1A73E8" }
                val note = (obj["note"] as? String).orEmpty()
                ScheduledCallItem(
                    id = id,
                    ownerMemberId = ownerMemberId,
                    targetChatId = targetChatId,
                    targetTitle = targetTitle,
                    targetEmoji = emoji,
                    targetColorHex = colorHex,
                    callType = callType,
                    scheduledAtMs = scheduledAtMs,
                    note = note
                )
            }.sortedBy { it.scheduledAtMs }
        }.getOrDefault(emptyList())
    }

    fun encodeScheduledCalls(items: List<ScheduledCallItem>): String = buildString {
        append('[')
        items.sortedBy { it.scheduledAtMs }.forEachIndexed { idx, item ->
            if (idx > 0) append(',')
            append("{\"id\":")
            appendJsonString(item.id)
            append(",\"ownerMemberId\":")
            appendJsonString(item.ownerMemberId)
            append(",\"targetChatId\":")
            appendJsonString(item.targetChatId)
            append(",\"targetTitle\":")
            appendJsonString(item.targetTitle)
            append(",\"targetEmoji\":")
            appendJsonString(item.targetEmoji)
            append(",\"targetColorHex\":")
            appendJsonString(item.targetColorHex)
            append(",\"callType\":")
            appendJsonString(item.callType.name)
            append(",\"scheduledAtMs\":")
            append(item.scheduledAtMs)
            append(",\"note\":")
            appendJsonString(item.note)
            append('}')
        }
        append(']')
    }

    private fun StringBuilder.appendJsonString(value: String) {
        append('"')
        value.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> if (ch.code < 0x20) {
                    append("\\u")
                    append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }

    private class SimpleJsonReader(private val input: String) {
        private var pos = 0

        fun readValue(): Any? {
            skipWhitespace()
            if (pos >= input.length) return null
            return when (val ch = input[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't', 'f' -> readBoolean()
                'n' -> readNull()
                else -> if (ch == '-' || ch.isDigit()) readNumber() else throw IllegalArgumentException("Unexpected '$ch'")
            }
        }

        private fun readObject(): Map<String, Any?> {
            pos++ // '{'
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (pos < input.length && input[pos] == '}') {
                pos++
                return map
            }
            while (pos < input.length) {
                skipWhitespace()
                val key = readString()
                skipWhitespace()
                require(pos < input.length && input[pos] == ':') { "Expected ':'" }
                pos++
                val value = readValue()
                map[key] = value
                skipWhitespace()
                if (pos < input.length && input[pos] == ',') {
                    pos++
                } else if (pos < input.length && input[pos] == '}') {
                    pos++
                    break
                } else {
                    throw IllegalArgumentException("Malformed object")
                }
            }
            return map
        }

        private fun readArray(): List<Any?> {
            pos++ // '['
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (pos < input.length && input[pos] == ']') {
                pos++
                return list
            }
            while (pos < input.length) {
                list.add(readValue())
                skipWhitespace()
                if (pos < input.length && input[pos] == ',') {
                    pos++
                } else if (pos < input.length && input[pos] == ']') {
                    pos++
                    break
                } else {
                    throw IllegalArgumentException("Malformed array")
                }
            }
            return list
        }

        private fun readString(): String {
            require(pos < input.length && input[pos] == '"') { "Expected '\"'" }
            pos++
            val sb = StringBuilder()
            while (pos < input.length) {
                val ch = input[pos++]
                if (ch == '"') return sb.toString()
                if (ch == '\\' && pos < input.length) {
                    when (val esc = input[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'u' -> if (pos + 4 <= input.length) {
                            sb.append(input.substring(pos, pos + 4).toInt(16).toChar())
                            pos += 4
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun readNumber(): Number {
            val start = pos
            if (input[pos] == '-') pos++
            while (pos < input.length && (input[pos].isDigit() || input[pos] in ".eE+-")) {
                pos++
            }
            val raw = input.substring(start, pos)
            return if (raw.contains('.') || raw.contains('e', true)) raw.toDouble() else raw.toLong()
        }

        private fun readBoolean(): Boolean {
            return if (input.startsWith("true", pos)) {
                pos += 4
                true
            } else if (input.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                throw IllegalArgumentException("Malformed boolean")
            }
        }

        private fun readNull(): Any? {
            require(input.startsWith("null", pos)) { "Malformed null" }
            pos += 4
            return null
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }
    }
}
