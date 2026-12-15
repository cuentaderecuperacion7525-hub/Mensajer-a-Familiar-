package com.example.calls

import com.example.data.model.CallType
import org.json.JSONArray
import org.json.JSONObject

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
            val root = JSONObject(json)
            val result = mutableMapOf<String, CallPrivacyPolicy>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val memberId = keys.next().trim()
                if (memberId.isBlank()) continue
                val obj = root.optJSONObject(memberId) ?: continue
                val mode = CallPrivacyMode.fromKey(obj.optString("mode", CallPrivacyMode.EVERYONE.key))
                val arr = obj.optJSONArray("allowedIds")
                val allowed = mutableSetOf<String>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val id = arr.optString(i, "").trim()
                        if (id.isNotBlank()) allowed.add(id)
                    }
                }
                result[memberId] = CallPrivacyPolicy(mode = mode, allowedMemberIds = allowed)
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun encodePrivacyMap(map: Map<String, CallPrivacyPolicy>): String {
        val root = JSONObject()
        map.forEach { (memberId, policy) ->
            if (memberId.isNotBlank()) {
                val obj = JSONObject()
                obj.put("mode", policy.mode.key)
                val arr = JSONArray()
                policy.allowedMemberIds.filter { it.isNotBlank() }.sorted().forEach { arr.put(it) }
                obj.put("allowedIds", arr)
                root.put(memberId, obj)
            }
        }
        return root.toString()
    }

    fun decodeScheduledCalls(json: String?): List<ScheduledCallItem> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val ownerMemberId = obj.optString("ownerMemberId", "").trim()
                    val targetChatId = obj.optString("targetChatId", "").trim()
                    val targetTitle = obj.optString("targetTitle", "").trim()
                    if (id.isBlank() || ownerMemberId.isBlank() || targetChatId.isBlank() || targetTitle.isBlank()) {
                        continue
                    }
                    val typeName = obj.optString("callType", CallType.VOICE.name)
                    val callType = runCatching { CallType.valueOf(typeName) }.getOrDefault(CallType.VOICE)
                    add(
                        ScheduledCallItem(
                            id = id,
                            ownerMemberId = ownerMemberId,
                            targetChatId = targetChatId,
                            targetTitle = targetTitle,
                            targetEmoji = obj.optString("targetEmoji", "📞").ifBlank { "📞" },
                            targetColorHex = obj.optString("targetColorHex", "#1A73E8").ifBlank { "#1A73E8" },
                            callType = callType,
                            scheduledAtMs = obj.optLong("scheduledAtMs", 0L),
                            note = obj.optString("note", "")
                        )
                    )
                }
            }.sortedBy { it.scheduledAtMs }
        }.getOrDefault(emptyList())
    }

    fun encodeScheduledCalls(items: List<ScheduledCallItem>): String {
        val arr = JSONArray()
        items.sortedBy { it.scheduledAtMs }.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("ownerMemberId", item.ownerMemberId)
            obj.put("targetChatId", item.targetChatId)
            obj.put("targetTitle", item.targetTitle)
            obj.put("targetEmoji", item.targetEmoji)
            obj.put("targetColorHex", item.targetColorHex)
            obj.put("callType", item.callType.name)
            obj.put("scheduledAtMs", item.scheduledAtMs)
            obj.put("note", item.note)
            arr.put(obj)
        }
        return arr.toString()
    }
}
