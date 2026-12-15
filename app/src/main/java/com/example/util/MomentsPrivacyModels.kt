package com.example.util

import com.example.data.model.FamilyStatusEntity
import com.example.data.model.JsonHelpers

enum class MomentsPrivacyMode(val key: String, val label: String) {
    EVERYONE("everyone", "Toda la familia"),
    SELECTED_MEMBERS("selected_members", "Familiares elegidos");

    companion object {
        fun fromKey(raw: String?): MomentsPrivacyMode =
            entries.find { it.key == raw } ?: EVERYONE
    }
}

data class MomentsPrivacyPolicy(
    val mode: MomentsPrivacyMode = MomentsPrivacyMode.EVERYONE,
    val allowedMemberIds: Set<String> = emptySet()
) {
    fun toAudienceMemberIdsOrNull(ownerMemberId: String = ""): List<String>? = when (mode) {
        MomentsPrivacyMode.EVERYONE -> null
        MomentsPrivacyMode.SELECTED_MEMBERS -> allowedMemberIds
            .map { it.trim() }
            .filter { it.isNotBlank() && it != ownerMemberId }
            .distinct()
            .sorted()
    }

    fun summaryLabel(): String = when (mode) {
        MomentsPrivacyMode.EVERYONE -> "Toda la familia"
        MomentsPrivacyMode.SELECTED_MEMBERS -> when (allowedMemberIds.size) {
            0 -> "Solo yo"
            1 -> "1 familiar elegido"
            else -> "${allowedMemberIds.size} familiares elegidos"
        }
    }
}

object MomentsPreferencesCodec {

    fun filterVisibleUnmutedOtherStatuses(
        statuses: List<FamilyStatusEntity>,
        activeMemberId: String,
        mutedAuthorIds: Set<String>
    ): List<FamilyStatusEntity> {
        return statuses.filter { st ->
            st.memberId != activeMemberId &&
                !mutedAuthorIds.contains(st.memberId) &&
                StatusEditorCodec.isStatusVisibleToMember(st, activeMemberId)
        }
    }

    fun countUnviewedFamilyStatuses(
        statuses: List<FamilyStatusEntity>,
        activeMemberId: String,
        mutedAuthorIds: Set<String> = emptySet()
    ): Int {
        return filterVisibleUnmutedOtherStatuses(statuses, activeMemberId, mutedAuthorIds)
            .count { st ->
                !JsonHelpers.decodeStringList(st.viewedByMemberIdsJson).contains(activeMemberId)
            }
    }

    fun decodePrivacyMap(json: String?): Map<String, MomentsPrivacyPolicy> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = SimpleJsonReader(json).readValue() as? Map<*, *> ?: return emptyMap()
            val result = mutableMapOf<String, MomentsPrivacyPolicy>()
            root.forEach { (rawKey, rawVal) ->
                val memberId = (rawKey as? String)?.trim().orEmpty()
                val obj = rawVal as? Map<*, *> ?: return@forEach
                if (memberId.isBlank()) return@forEach
                val mode = MomentsPrivacyMode.fromKey(obj["mode"] as? String)
                val allowed = (obj["allowedIds"] as? List<*>)
                    ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }
                    ?.toSet()
                    .orEmpty()
                result[memberId] = MomentsPrivacyPolicy(mode = mode, allowedMemberIds = allowed)
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun encodePrivacyMap(map: Map<String, MomentsPrivacyPolicy>): String = buildString {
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

    fun decodeMutedMembersMap(json: String?): Map<String, Set<String>> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = SimpleJsonReader(json).readValue() as? Map<*, *> ?: return emptyMap()
            val result = mutableMapOf<String, Set<String>>()
            root.forEach { (rawKey, rawVal) ->
                val ownerId = (rawKey as? String)?.trim().orEmpty()
                val arr = rawVal as? List<*> ?: return@forEach
                if (ownerId.isBlank()) return@forEach
                val set = arr.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }.toSet()
                if (set.isNotEmpty()) {
                    result[ownerId] = set
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun encodeMutedMembersMap(map: Map<String, Set<String>>): String = buildString {
        append('{')
        var firstEntry = true
        map.forEach { (ownerId, mutedSet) ->
            val clean = mutedSet.filter { it.isNotBlank() }.sorted()
            if (ownerId.isNotBlank() && clean.isNotEmpty()) {
                if (!firstEntry) append(',')
                firstEntry = false
                appendJsonString(ownerId)
                append(":[")
                clean.forEachIndexed { idx, id ->
                    if (idx > 0) append(',')
                    appendJsonString(id)
                }
                append(']')
            }
        }
        append('}')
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
            pos++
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
            pos++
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
