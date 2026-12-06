package com.example.util

import com.example.data.model.CallRecordEntity
import com.example.data.model.ChatThreadEntity
import com.example.data.model.ChatType
import com.example.data.model.FamilyMemberEntity
import com.example.data.model.FamilyStatusEntity
import com.example.data.model.JsonHelpers

import java.security.MessageDigest

object MemberVisibilityHelper {

    private const val ISOLATED_CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val ISOLATED_CODE_LENGTH = 6

    fun isMemberRestricted(member: FamilyMemberEntity?): Boolean =
        member?.restrictedToMemberId?.trim()?.isNotEmpty() == true

    /**
     * Profiles marked as isolated ([FamilyMemberEntity.restrictedToMemberId] non-blank)
     * must NEVER appear on the shared "¿Quién eres?" profile selector cards.
     * They enter strictly via their private access code.
     */
    fun isMemberEligibleForPublicSelector(member: FamilyMemberEntity): Boolean =
        !isMemberRestricted(member)

    fun normalizeAccessCodeInput(rawInput: String): String =
        rawInput.trim()
            .uppercase()
            .replace("-", "")
            .replace(" ", "")

    /**
     * Deterministic 6-character uppercase access code derived from (familyId, memberId, restrictedToMemberId).
     * Shared across devices via Firestore metadata without needing extra member document fields.
     */
    fun computeIsolatedAccessCode(
        familyId: String,
        memberId: String,
        restrictedToMemberId: String
    ): String {
        val fid = familyId.trim()
        val mid = memberId.trim()
        val targetId = restrictedToMemberId.trim()
        if (fid.isEmpty() || mid.isEmpty() || targetId.isEmpty()) return ""
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("FamiChatIsoCodeV1:$fid:$mid:$targetId".toByteArray(Charsets.UTF_8))
        return buildString(ISOLATED_CODE_LENGTH) {
            for (i in 0 until ISOLATED_CODE_LENGTH) {
                val idx = (digest[i].toInt() and 0xFF) % ISOLATED_CODE_ALPHABET.length
                append(ISOLATED_CODE_ALPHABET[idx])
            }
        }
    }

    fun matchesIsolatedAccessCode(
        familyId: String,
        member: FamilyMemberEntity,
        rawInput: String
    ): Boolean {
        if (!isMemberRestricted(member)) return false
        val expected = computeIsolatedAccessCode(
            familyId = familyId,
            memberId = member.id,
            restrictedToMemberId = member.restrictedToMemberId
        )
        val candidate = normalizeAccessCodeInput(rawInput)
        if (expected.isEmpty() || candidate.length != expected.length) return false
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            candidate.toByteArray(Charsets.UTF_8)
        )
    }

    /**
     * Symmetric isolation rule:
     * - A member always sees themselves.
     * - If [viewer] is restricted to a specific contact ID, they ONLY interact with that contact.
     * - If [target] is restricted to a specific contact ID, ONLY that specific contact can see/interact with [target]
     *   (other non-assigned family members cannot see [target] either).
     */
    fun canMembersInteract(viewer: FamilyMemberEntity, target: FamilyMemberEntity): Boolean {
        if (viewer.id == target.id) return true
        val viewerAllowedId = viewer.restrictedToMemberId.trim()
        if (viewerAllowedId.isNotEmpty()) {
            return target.id == viewerAllowedId
        }
        val targetAllowedId = target.restrictedToMemberId.trim()
        if (targetAllowedId.isNotEmpty()) {
            return viewer.id == targetAllowedId
        }
        return true
    }

    /**
     * Admin panel visibility & management rule for isolated profiles:
     * - Non-admins cannot manage members.
     * - Normal members are manageable by any admin.
     * - Isolated profiles (with [FamilyMemberEntity.restrictedToMemberId] set) are ONLY visible
     *   and manageable by the original family owner ([isCallerFamilyOwner] == true) or the
     *   specific assigned admin ([caller.id] == restrictedTo). Secondary admins cannot see,
     *   edit, release devices, or delete them.
     */
    fun canManageMemberInAdmin(
        caller: FamilyMemberEntity?,
        target: FamilyMemberEntity,
        isCallerFamilyOwner: Boolean
    ): Boolean {
        if (caller == null || !caller.isAdmin) return false
        val restrictedTo = target.restrictedToMemberId.trim()
        if (restrictedTo.isEmpty()) return true
        return isCallerFamilyOwner || caller.id == restrictedTo
    }

    fun isChatAllowedForMember(
        chat: ChatThreadEntity,
        viewer: FamilyMemberEntity,
        membersById: Map<String, FamilyMemberEntity>
    ): Boolean {
        val participants = JsonHelpers.decodeStringList(chat.participantIdsJson)
        if (!participants.contains(viewer.id)) return false

        val viewerAllowedId = viewer.restrictedToMemberId.trim()
        if (viewerAllowedId.isNotEmpty()) {
            if (chat.type != ChatType.DIRECT) return false
            val others = participants.filter { it != viewer.id }
            return others.size == 1 && others.first() == viewerAllowedId
        }

        if (chat.type == ChatType.DIRECT) {
            val others = participants.filter { it != viewer.id }
            return others.all { otherId ->
                val other = membersById[otherId] ?: return@all true
                canMembersInteract(viewer, other)
            }
        }

        return true
    }

    fun isCallAllowedForMember(
        call: CallRecordEntity,
        viewer: FamilyMemberEntity,
        membersById: Map<String, FamilyMemberEntity>
    ): Boolean {
        val targets = JsonHelpers.decodeStringList(call.targetMemberIdsJson)
        val viewerAllowedId = viewer.restrictedToMemberId.trim()
        if (viewerAllowedId.isNotEmpty()) {
            val outgoingToAllowed = call.callerId == viewer.id &&
                targets.size == 1 && targets.first() == viewerAllowedId
            val incomingFromAllowed = call.callerId == viewerAllowedId &&
                targets.contains(viewer.id) &&
                targets.all { it == viewer.id || it == viewerAllowedId }
            return outgoingToAllowed || incomingFromAllowed
        }

        if (call.callerId != viewer.id) {
            val caller = membersById[call.callerId]
            if (caller != null && !canMembersInteract(viewer, caller)) {
                return false
            }
        } else if (targets.isNotEmpty()) {
            val anyVisibleTarget = targets.any { tId ->
                val target = membersById[tId] ?: return@any true
                canMembersInteract(viewer, target)
            }
            if (!anyVisibleTarget) return false
        }
        return true
    }

    fun isStatusAllowedForMember(
        status: FamilyStatusEntity,
        viewer: FamilyMemberEntity,
        membersById: Map<String, FamilyMemberEntity>
    ): Boolean {
        if (status.memberId == viewer.id) return true
        val author = membersById[status.memberId] ?: return false
        if (!canMembersInteract(viewer, author)) return false
        return StatusEditorCodec.isStatusVisibleToMember(status, viewer.id)
    }

    fun effectiveStatusAudienceForMember(
        viewer: FamilyMemberEntity?,
        requestedAudience: List<String>?
    ): List<String>? {
        val allowedId = viewer?.restrictedToMemberId?.trim().orEmpty()
        return if (allowedId.isNotEmpty()) listOf(allowedId) else requestedAudience
    }
}
