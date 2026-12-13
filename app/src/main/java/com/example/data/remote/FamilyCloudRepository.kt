package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.CallIceCandidateEntity
import com.example.data.model.CallRecordEntity
import com.example.data.model.CallSignalStatus
import com.example.data.model.ChatMessageEntity
import com.example.data.model.ChatThreadEntity
import com.example.data.model.ChatType
import com.example.data.model.FamilyEventEntity
import com.example.data.model.FamilyMemberEntity
import com.example.data.model.FamilyNoteEntity
import com.example.data.model.FamilySpace
import com.example.data.model.FamilyStatusEntity
import com.example.data.model.JsonHelpers
import com.example.data.model.MediaChunkEntity
import com.example.data.model.MessageStatus
import com.example.data.model.PollOption
import com.example.data.model.PresenceStatus
import com.example.data.model.ShoppingItemEntity
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.TransactionOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

sealed class DeviceClaimResult {
    data object Claimed : DeviceClaimResult()
    data class Occupied(
        val activeDeviceId: String,
        val activeDeviceLabel: String
    ) : DeviceClaimResult()
}

class FamilyCloudRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun familyRef(familyId: String) = db.collection("families").document(familyId)

    // --- Real-Time Observation Streams ---

    fun observeMyFamilies(uid: String): Flow<List<FamilySpace>> =
        db.collection("families")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull(FirestoreMappers::toFamilySpace) }

    suspend fun fetchMyFamiliesOnce(uid: String): List<FamilySpace> = try {
        val query = db.collection("families").whereArrayContains("memberUids", uid)
        val snap = runCatching { query.get(Source.SERVER).await() }
            .getOrElse { query.get().await() }
        snap.documents.mapNotNull(FirestoreMappers::toFamilySpace)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    fun observeFamily(familyId: String): Flow<FamilySpace?> =
        familyRef(familyId)
            .snapshots()
            .map { FirestoreMappers.toFamilySpace(it) }

    fun observeMembers(familyId: String, uid: String): Flow<List<FamilyMemberEntity>> =
        familyRef(familyId).collection("members")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(FirestoreMappers::toMember).sortedBy { it.createdAt }
            }

    fun observeChats(familyId: String, uid: String): Flow<List<ChatThreadEntity>> =
        familyRef(familyId).collection("chats")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(FirestoreMappers::toChatThread).sortedByDescending { it.updatedAt }
            }

    fun observeMessages(familyId: String, uid: String): Flow<List<ChatMessageEntity>> =
        familyRef(familyId).collection("messages")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(FirestoreMappers::toChatMessage).sortedBy { it.timestamp }
            }

    fun observeCalls(familyId: String, uid: String): Flow<List<CallRecordEntity>> =
        familyRef(familyId).collection("calls")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(FirestoreMappers::toCallRecord).sortedByDescending { it.timestamp }
            }

    fun observeShoppingItems(familyId: String, uid: String): Flow<List<ShoppingItemEntity>> =
        familyRef(familyId).collection("shoppingItems")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(FirestoreMappers::toShoppingItem)
                    .sortedWith(compareBy<ShoppingItemEntity> { it.isChecked }.thenByDescending { it.createdAt })
            }

    fun observeEvents(familyId: String, uid: String): Flow<List<FamilyEventEntity>> =
        familyRef(familyId).collection("events")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(FirestoreMappers::toFamilyEvent).sortedByDescending { it.createdAt }
            }

    fun observeNotes(familyId: String, uid: String): Flow<List<FamilyNoteEntity>> =
        familyRef(familyId).collection("notes")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(FirestoreMappers::toFamilyNote)
                    .sortedWith(compareByDescending<FamilyNoteEntity> { it.isPinned }.thenByDescending { it.createdAt })
            }

    fun observeStatuses(familyId: String, uid: String): Flow<List<FamilyStatusEntity>> =
        familyRef(familyId).collection("statuses")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(FirestoreMappers::toFamilyStatus)
                    .sortedBy { it.createdAt }
            }

    // --- Family Lifecycle (Create / Join / Backfill) ---

    suspend fun createFamily(
        uid: String,
        familyName: String,
        adminName: String,
        adminEmoji: String = "👨🏽",
        adminColorHex: String = "#1A73E8",
        defaultMasterPin: String = "7525",
        defaultSwitchPin: String = "2580",
        customInviteCode: String? = null,
        autoCreateAdminMember: Boolean = true
    ): Result<Pair<String, String>> {
        val cleanFamName = familyName.trim().take(50).ifEmpty { "Mi Familia" }
        val cleanAdminName = adminName.trim().take(40).ifEmpty { "Administrador" }
        val familyId = "fam_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val inviteCode = customInviteCode?.trim()?.uppercase() ?: generateInviteCode()
        val adminMemberId = "member_${UUID.randomUUID().toString().replace("-", "").take(8)}"
        val mainChatId = "chat_familia_${UUID.randomUUID().toString().replace("-", "").take(6)}"
        val memberUids = listOf(uid)
        val now = System.currentTimeMillis()

        val batch = db.batch()
        val fRef = familyRef(familyId)
        val invRef = db.collection("familyInvites").document(inviteCode)

        val masterPinStored = if (com.example.data.local.PreferencesManager.isSaltedPinHash(defaultMasterPin)) {
            defaultMasterPin
        } else {
            com.example.data.local.PreferencesManager.hashPinWithSalt(defaultMasterPin)
        }
        val switchPinStored = if (com.example.data.local.PreferencesManager.isSaltedPinHash(defaultSwitchPin)) {
            defaultSwitchPin
        } else {
            com.example.data.local.PreferencesManager.hashPinWithSalt(defaultSwitchPin)
        }

        batch.set(
            fRef,
            mapOf(
                "ownerUid" to uid,
                "name" to cleanFamName,
                "inviteCode" to inviteCode,
                "memberUids" to memberUids,
                "adminUids" to memberUids,
                "masterPin" to masterPinStored,
                "switchPin" to switchPinStored,
                "updateRepoSlug" to "",
                "turnUrl" to "",
                "turnUsername" to "",
                "turnCredential" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            invRef,
            mapOf(
                "inviteCode" to inviteCode,
                "familyId" to familyId,
                "familyName" to cleanFamName,
                "ownerUid" to uid,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        return try {
            batch.commit().await()

            val initialMemberIds = if (autoCreateAdminMember) {
                val adminMember = FamilyMemberEntity(
                    id = adminMemberId,
                    name = cleanAdminName,
                    roleLabel = "Administrador",
                    isAdmin = true,
                    avatarColorHex = adminColorHex,
                    avatarEmoji = adminEmoji,
                    isOnline = true,
                    lastSeenText = "En línea",
                    createdAt = now,
                    liveStatus = PresenceStatus.ONLINE,
                    liveChatId = null,
                    liveStatusAt = now,
                    linkedAuthUid = uid,
                    authorUid = uid
                )
                fRef.collection("members").document(adminMemberId)
                    .set(FirestoreMappers.memberToMap(adminMember, memberUids, uid, isCreate = true))
                    .await()
                listOf(adminMemberId)
            } else {
                emptyList()
            }

            val mainChat = ChatThreadEntity(
                id = mainChatId,
                type = ChatType.GROUP,
                title = cleanFamName,
                avatarColorHex = "#1A73E8",
                avatarEmoji = "🏡",
                participantIdsJson = JsonHelpers.encodeStringList(initialMemberIds),
                updatedAt = now,
                authorUid = uid
            )
            fRef.collection("chats").document(mainChatId)
                .set(FirestoreMappers.chatToMap(mainChat, memberUids, uid, isCreate = true))
                .await()

            fRef.collection("meta").document("bootstrap").set(
                mapOf(
                    "ownerUid" to uid,
                    "memberIds" to initialMemberIds,
                    "chatIds" to listOf(mainChatId),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(familyId to (if (autoCreateAdminMember) adminMemberId else ""))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, fRef.path)
            Result.failure(e)
        }
    }

    suspend fun ensureFixedFamily(
        uid: String,
        fixedCode: String = "NIDO01",
        syncMembersInline: Boolean = true
    ): Result<String> {
        val code = fixedCode.trim().uppercase()
        val invRef = db.collection("familyInvites").document(code)
        return try {
            val invSnap = withTimeoutOrNull(8_000L) { invRef.get(Source.SERVER).await() }
                ?: return Result.failure(IllegalStateException("Tiempo de espera agotado al buscar la familia."))
            if (invSnap.exists() && invSnap.getBoolean("active") == true) {
                joinFamilyByInviteCode(
                    uid = uid,
                    rawCode = code,
                    prefetchedFamilyId = invSnap.getString("familyId"),
                    syncMembersInline = syncMembersInline
                )
            } else {
                val created = createFamily(
                    uid = uid,
                    familyName = "Mi Familia",
                    adminName = "Administrador",
                    customInviteCode = code,
                    autoCreateAdminMember = false
                ).map { it.first }
                if (created.isSuccess) {
                    created
                } else {
                    val retrySnap = runCatching { withTimeoutOrNull(6_000L) { invRef.get(Source.SERVER).await() } }.getOrNull()
                    if (retrySnap != null && retrySnap.exists() && retrySnap.getBoolean("active") == true) {
                        joinFamilyByInviteCode(
                            uid = uid,
                            rawCode = code,
                            prefetchedFamilyId = retrySnap.getString("familyId"),
                            syncMembersInline = syncMembersInline
                        )
                    } else {
                        created
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun joinFamilyByInviteCode(
        uid: String,
        rawCode: String,
        prefetchedFamilyId: String? = null,
        syncMembersInline: Boolean = true
    ): Result<String> {
        val code = rawCode.trim().uppercase()
        if (code.length < 6 || !code.all { it.isLetterOrDigit() }) {
            return Result.failure(IllegalArgumentException("Ingresa un código familiar válido (6 caracteres)."))
        }
        val invRef = db.collection("familyInvites").document(code)
        var currentPath = invRef.path
        return try {
            val familyId = if (!prefetchedFamilyId.isNullOrBlank()) {
                prefetchedFamilyId
            } else {
                val invSnap = withTimeoutOrNull(8_000L) { invRef.get(Source.SERVER).await() }
                    ?: return Result.failure(IllegalStateException("Tiempo de espera agotado al verificar el código."))
                if (!invSnap.exists() || invSnap.getBoolean("active") != true) {
                    return Result.failure(IllegalArgumentException("Código familiar no encontrado o inactivo."))
                }
                invSnap.getString("familyId")
                    ?: return Result.failure(IllegalStateException("Invitación inválida."))
            }
            val fRef = familyRef(familyId)
            currentPath = fRef.path

            // Commit the join via a direct online unary transaction RPC rather than fRef.update().
            // fRef.update() enqueues into the persistent offline WriteStream, which backs off
            // silently on non-permanent errors (e.g. RESOURCE_EXHAUSTED, UNAVAILABLE, stalled
            // HTTP/2 streams) and causes an 8s timeout instead of completing or reporting the error.
            // If uid is already in memberUids, Firestore rules return PERMISSION_DENIED immediately
            // and we verify membership once.
            try {
                val txOptions = TransactionOptions.Builder().setMaxAttempts(2).build()
                val joined = withTimeoutOrNull(8_000L) {
                    db.runTransaction(txOptions) { tx ->
                        tx.update(
                            fRef,
                            mapOf(
                                "memberUids" to FieldValue.arrayUnion(uid),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        true
                    }.await()
                }
                if (joined != true) {
                    return Result.failure(IllegalStateException("Tiempo de espera agotado al unirse a la familia."))
                }
            } catch (updateErr: Exception) {
                if (updateErr is CancellationException) throw updateErr
                val errCode = updateErr.unwrapFirestoreException()?.code
                if (errCode != FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                    errCode != FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
                ) {
                    throw updateErr
                }
                val alreadyMember = runCatching {
                    val existingUids = (withTimeoutOrNull(6_000L) {
                        runCatching { fRef.get(Source.SERVER).await() }
                            .getOrElse { fRef.get().await() }
                    }?.get("memberUids") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?: emptyList()
                    uid in existingUids
                }.getOrDefault(false)
                if (!alreadyMember) throw updateErr
            }

            if (syncMembersInline) {
                // Sync joining UID onto existing members and chats in parallel when requested synchronously
                val bootstrap = runCatching {
                    withTimeoutOrNull(6_000L) { fRef.collection("meta").document("bootstrap").get().await() }
                }.getOrNull()
                val memberIds = (bootstrap?.get("memberIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val chatIds = (bootstrap?.get("chatIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

                if (memberIds.isNotEmpty() || chatIds.isNotEmpty()) {
                    coroutineScope {
                        val jobs = memberIds.map { mId ->
                            async {
                                runCatching {
                                    withTimeoutOrNull(5_000L) {
                                        trySyncMemberUidIfMissing(fRef.collection("members").document(mId), uid)
                                    }
                                }
                            }
                        } + chatIds.map { cId ->
                            async {
                                runCatching {
                                    withTimeoutOrNull(5_000L) {
                                        trySyncMemberUidIfMissing(fRef.collection("chats").document(cId), uid)
                                    }
                                }
                            }
                        }
                        jobs.awaitAll()
                    }
                }
            }
            Result.success(familyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun syncJoiningChats(familyId: String, uid: String) {
        if (familyId.isBlank() || uid.isBlank()) return
        val fam = fetchFamilyByIdOnce(familyId)
        if (fam != null && uid !in fam.memberUids) return
        val fRef = familyRef(familyId)
        val bootstrap = runCatching {
            withTimeoutOrNull(6_000L) { fRef.collection("meta").document("bootstrap").get().await() }
        }.getOrNull() ?: return
        val chatIds = (bootstrap.get("chatIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        if (chatIds.isEmpty()) return
        coroutineScope {
            chatIds.map { cId ->
                async {
                    runCatching {
                        withTimeoutOrNull(5_000L) {
                            trySyncMemberUidIfMissing(fRef.collection("chats").document(cId), uid)
                        }
                    }
                }
            }.awaitAll()
        }
    }

    suspend fun syncJoiningMembers(familyId: String, uid: String) {
        if (familyId.isBlank() || uid.isBlank()) return
        val fam = fetchFamilyByIdOnce(familyId)
        if (fam != null && uid !in fam.memberUids) return
        val fRef = familyRef(familyId)
        val bootstrap = runCatching {
            withTimeoutOrNull(6_000L) { fRef.collection("meta").document("bootstrap").get().await() }
        }.getOrNull() ?: return
        val memberIds = (bootstrap.get("memberIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        if (memberIds.isEmpty()) return
        coroutineScope {
            memberIds.map { mId ->
                async {
                    runCatching {
                        withTimeoutOrNull(5_000L) {
                            trySyncMemberUidIfMissing(fRef.collection("members").document(mId), uid)
                        }
                    }
                }
            }.awaitAll()
        }
    }

    suspend fun fetchMembersFromCache(familyId: String, uid: String): List<FamilyMemberEntity> {
        if (familyId.isBlank() || uid.isBlank()) return emptyList()
        return try {
            val snap = withTimeoutOrNull(800L) {
                familyRef(familyId).collection("members")
                    .whereArrayContains("memberUids", uid)
                    .get(Source.CACHE)
                    .await()
            } ?: return emptyList()
            snap.documents.mapNotNull(FirestoreMappers::toMember).sortedBy { it.createdAt }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchMembersOnceFromServer(familyId: String, uid: String): List<FamilyMemberEntity> {
        if (familyId.isBlank() || uid.isBlank()) return emptyList()
        return try {
            val snap = withTimeoutOrNull(6_000L) {
                familyRef(familyId).collection("members")
                    .whereArrayContains("memberUids", uid)
                    .get(Source.SERVER)
                    .await()
            } ?: return emptyList()
            snap.documents.mapNotNull(FirestoreMappers::toMember).sortedBy { it.createdAt }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchBootstrapMembersById(familyId: String): List<FamilyMemberEntity> {
        if (familyId.isBlank()) return emptyList()
        return try {
            val fRef = familyRef(familyId)
            val bootstrap = withTimeoutOrNull(6_000L) {
                runCatching { fRef.collection("meta").document("bootstrap").get(Source.SERVER).await() }
                    .getOrElse { fRef.collection("meta").document("bootstrap").get().await() }
            } ?: return emptyList()
            val memberIds = (bootstrap.get("memberIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            if (memberIds.isEmpty()) return emptyList()
            coroutineScope {
                memberIds.map { mId ->
                    async {
                        runCatching {
                            withTimeoutOrNull(5_000L) {
                                runCatching { fRef.collection("members").document(mId).get(Source.SERVER).await() }
                                    .getOrElse { fRef.collection("members").document(mId).get().await() }
                            }?.let(FirestoreMappers::toMember)
                        }.getOrNull()
                    }
                }.awaitAll().filterNotNull().sortedBy { it.createdAt }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchFamilyByIdOnce(familyId: String): FamilySpace? {
        if (familyId.isBlank()) return null
        return try {
            val fRef = familyRef(familyId)
            val snap = withTimeoutOrNull(4_000L) {
                runCatching { fRef.get(Source.SERVER).await() }
                    .getOrElse { fRef.get().await() }
            } ?: return null
            FirestoreMappers.toFamilySpace(snap)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun trySyncMemberUidIfMissing(
        docRef: DocumentReference,
        uid: String
    ): Boolean {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) return false
        val snap = runCatching {
            withTimeoutOrNull(3_000L) { docRef.get(Source.SERVER).await() }
        }.getOrNull() ?: runCatching { docRef.get().await() }.getOrNull()
        if (snap != null) {
            if (!snap.exists()) return false
            val existingUids = (snap.get("memberUids") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            if (cleanUid in existingUids) {
                return false
            }
        }
        return runCatching {
            docRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(cleanUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            true
        }.getOrDefault(false)
    }

    suspend fun syncSingleMemberUid(familyId: String, memberId: String, uid: String) {
        if (familyId.isBlank() || memberId.isBlank() || uid.isBlank()) return
        trySyncMemberUidIfMissing(
            docRef = familyRef(familyId).collection("members").document(memberId),
            uid = uid
        )
    }

    suspend fun fetchMemberByIdFromServer(familyId: String, memberId: String): FamilyMemberEntity? {
        if (familyId.isBlank() || memberId.isBlank()) return null
        return try {
            val snap = withTimeoutOrNull(6_000L) {
                familyRef(familyId).collection("members").document(memberId)
                    .get(Source.SERVER)
                    .await()
            } ?: return null
            if (!snap.exists()) null else FirestoreMappers.toMember(snap)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Returns true ONLY when the Firestore server positively confirms the member profile
     * no longer exists (absent from both the member document/bootstrap list and server members).
     * Never returns true on offline/timeout/permission errors so a valid saved profile is never wiped.
     */
    suspend fun isMemberConfirmedDeletedOnServer(
        familyId: String,
        memberId: String,
        uid: String
    ): Boolean {
        if (familyId.isBlank() || memberId.isBlank()) return false
        return try {
            val directMember = fetchMemberByIdFromServer(familyId, memberId)
            if (directMember != null) return false

            val bootstrapSnap = withTimeoutOrNull(6_000L) {
                familyRef(familyId).collection("meta").document("bootstrap")
                    .get(Source.SERVER)
                    .await()
            } ?: return false
            if (!bootstrapSnap.exists()) return false
            val bootstrapIds = (bootstrapSnap.get("memberIds") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            if (bootstrapIds.isEmpty() || memberId in bootstrapIds) return false

            val serverMembers = fetchMembersOnceFromServer(familyId, uid)
            serverMembers.isNotEmpty() && serverMembers.none { it.id == memberId }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun syncMemberUidsAcrossExistingDocs(familyId: String, allFamilyUids: List<String>, myUid: String) {
        if (allFamilyUids.isEmpty() || myUid.isBlank()) return
        val fam = fetchFamilyByIdOnce(familyId) ?: return
        val isOwner = fam.ownerUid == myUid
        val isAdmin = isOwner || myUid in fam.adminUids
        if (!isAdmin) return
        val fRef = familyRef(familyId)
        val collectionCaps = listOf(
            "members" to Int.MAX_VALUE,
            "chats" to Int.MAX_VALUE,
            "shoppingItems" to 100,
            "events" to 100,
            "notes" to 100,
            "statuses" to 30,
            "calls" to 40,
            "messages" to 120
        )
        for ((colName, maxDocs) in collectionCaps) {
            try {
                val docs = fRef.collection(colName).whereArrayContains("memberUids", myUid).get().await()
                val candidates = docs.documents.filter { doc ->
                    if (colName == "members" && !isOwner && !doc.getString("restrictedToMemberId").isNullOrBlank()) {
                        return@filter false
                    }
                    if (colName == "statuses") {
                        val explicitRestricted = doc.getBoolean("isAudienceRestricted") == true
                        val unpackedAudience = com.example.util.StatusMusicCodec.unpackFullStatusFields(
                            doc.getString("mediaData"),
                            doc.getString("videoThumbnailData")
                        ).overlayBundle?.audienceMemberIds != null
                        if (explicitRestricted || unpackedAudience) return@filter false
                    }
                    val existingUids = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    allFamilyUids.any { it !in existingUids }
                }
                if (candidates.isEmpty()) continue
                val prioritized = if (candidates.size > maxDocs) {
                    candidates.sortedByDescending { doc ->
                        (doc.get("timestamp") as? Number)?.toLong() ?: 0L
                    }.take(maxDocs)
                } else {
                    candidates
                }
                for (chunk in prioritized.chunked(400)) {
                    val batch = db.batch()
                    for (doc: DocumentSnapshot in chunk) {
                        val existingUids = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                        val missing = allFamilyUids.filter { it !in existingUids }
                        if (missing.isNotEmpty()) {
                            batch.update(
                                doc.reference,
                                mapOf(
                                    "memberUids" to (existingUids + missing).distinct().take(500),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    batch.commit().await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e.unwrapFirestoreException()?.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED) {
                    return
                }
            }
        }
    }

    // --- Family Settings ---

    suspend fun updateFamilySettings(
        familyId: String,
        fields: Map<String, Any>
    ): Result<Unit> {
        val docRef = familyRef(familyId)
        return try {
            val payload = fields.toMutableMap().apply {
                this["updatedAt"] = FieldValue.serverTimestamp()
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Members ---

    suspend fun upsertMember(
        familyId: String,
        member: FamilyMemberEntity,
        memberUids: List<String>,
        callerUid: String,
        isCreate: Boolean,
        clearRestrictedTo: Boolean = false
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("members").document(member.id)
        return try {
            if (isCreate) {
                docRef.set(
                    FirestoreMappers.memberToMap(
                        member = member,
                        memberUids = memberUids,
                        authorUid = callerUid,
                        isCreate = true,
                        clearRestrictedTo = false
                    )
                ).await()
                runCatching {
                    familyRef(familyId).collection("meta").document("bootstrap").update(
                        mapOf(
                            "memberIds" to FieldValue.arrayUnion(member.id),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                val updates = FirestoreMappers.memberToMap(
                    member = member,
                    memberUids = memberUids,
                    authorUid = member.authorUid.ifBlank { callerUid },
                    isCreate = false,
                    clearRestrictedTo = clearRestrictedTo
                ).filterKeys { it != "authorUid" && it != "createdAtMs" }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMemberPresence(
        familyId: String,
        memberId: String,
        isOnline: Boolean,
        lastSeenText: String,
        liveStatus: PresenceStatus,
        liveChatId: String?,
        liveStatusAt: Long,
        linkedAuthUid: String? = null,
        showLastSeen: Boolean? = null,
        callerUid: String? = null
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("members").document(memberId)
        val payload = mutableMapOf<String, Any>(
            "isOnline" to isOnline,
            "lastSeenText" to lastSeenText.take(80),
            "liveStatus" to liveStatus.name,
            "liveChatId" to (liveChatId?.take(128) ?: FieldValue.delete()),
            "liveStatusAt" to liveStatusAt,
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (showLastSeen != null) {
            payload["showLastSeen"] = showLastSeen
        }
        if (!linkedAuthUid.isNullOrBlank()) {
            payload["linkedAuthUid"] = linkedAuthUid.take(128)
        }
        return try {
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val fsErr = e.unwrapFirestoreException()
            val uidToSync = callerUid?.takeIf { it.isNotBlank() } ?: linkedAuthUid?.takeIf { it.isNotBlank() }
            if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && !uidToSync.isNullOrBlank()) {
                val synced = trySyncMemberUidIfMissing(docRef, uidToSync)
                if (synced) {
                    val healed = runCatching { docRef.update(payload).await() }
                    if (healed.isSuccess) return Result.success(Unit)
                }
            }
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMemberProfileDetails(
        familyId: String,
        memberId: String,
        fields: Map<String, Any>,
        callerUid: String? = null
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("members").document(memberId)
        val payload = fields.toMutableMap().apply {
            this["updatedAt"] = FieldValue.serverTimestamp()
        }
        return try {
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val fsErr = e.unwrapFirestoreException()
            val uidToSync = callerUid?.takeIf { it.isNotBlank() }
            if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && !uidToSync.isNullOrBlank()) {
                val synced = trySyncMemberUidIfMissing(docRef, uidToSync)
                if (synced) {
                    val healed = runCatching { docRef.update(payload).await() }
                    if (healed.isSuccess) return Result.success(Unit)
                }
            }
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun registerMemberFcmToken(
        familyId: String,
        memberId: String,
        token: String,
        callerUid: String? = null
    ): Result<Unit> {
        val cleanToken = token.trim()
        if (cleanToken.isBlank()) return Result.success(Unit)
        val docRef = familyRef(familyId).collection("members").document(memberId)

        suspend fun attemptRegister(): Result<Unit> {
            val serverSnap = runCatching {
                withTimeoutOrNull(5_000L) { docRef.get(Source.SERVER).await() }
            }.getOrNull()
            val snap = serverSnap ?: docRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val existingMemberUids = (snap.get("memberUids") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val cleanCallerUid = callerUid?.trim().orEmpty()
            if (cleanCallerUid.isNotEmpty() && cleanCallerUid !in existingMemberUids) {
                val fam = fetchFamilyByIdOnce(familyId)
                if (fam == null || cleanCallerUid !in fam.memberUids) {
                    return Result.failure(
                        FirebaseFirestoreException(
                            if (fam == null) {
                                "No se pudo verificar la pertenencia a la familia para registrar notificaciones."
                            } else {
                                "El dispositivo aún no pertenece a la familia para registrar notificaciones."
                            },
                            if (fam == null) {
                                FirebaseFirestoreException.Code.UNAVAILABLE
                            } else {
                                FirebaseFirestoreException.Code.PERMISSION_DENIED
                            }
                        )
                    )
                }
            }
            val existingTokens = (snap.get("fcmTokens") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            if (serverSnap != null && existingTokens.contains(cleanToken) && existingTokens.size <= 10) {
                return Result.success(Unit)
            }
            val updatedTokens = (existingTokens.filter { it != cleanToken }.takeLast(9) + cleanToken)
            docRef.update(
                mapOf(
                    "fcmTokens" to updatedTokens,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            return Result.success(Unit)
        }

        return try {
            attemptRegister()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val fsErr = e.unwrapFirestoreException()
            if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && !callerUid.isNullOrBlank()) {
                val synced = trySyncMemberUidIfMissing(docRef, callerUid)
                if (synced) {
                    val healed = runCatching { attemptRegister().getOrThrow() }
                    if (healed.isSuccess) return Result.success(Unit)
                }
            }
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun unregisterMemberFcmToken(
        familyId: String,
        memberId: String,
        token: String,
        suppressPermissionDeniedLog: Boolean = false
    ): Result<Unit> {
        val cleanToken = token.trim()
        if (familyId.isBlank() || memberId.isBlank() || cleanToken.isBlank()) return Result.success(Unit)
        val docRef = familyRef(familyId).collection("members").document(memberId)
        return try {
            val serverSnap = runCatching {
                withTimeoutOrNull(4_000L) { docRef.get(Source.SERVER).await() }
            }.getOrNull()
            val snap = serverSnap ?: docRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val existingTokens = (snap.get("fcmTokens") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            if (cleanToken !in existingTokens && existingTokens.size <= 10) {
                return Result.success(Unit)
            }
            val updatedTokens = existingTokens.filter { it != cleanToken }.takeLast(10)
            docRef.update(
                mapOf(
                    "fcmTokens" to updatedTokens,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val code = e.unwrapFirestoreException()?.code
            if (!(suppressPermissionDeniedLog && code == FirebaseFirestoreException.Code.PERMISSION_DENIED)) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            }
            Result.failure(e)
        }
    }

    suspend fun claimMemberDevice(
        familyId: String,
        memberId: String,
        deviceId: String,
        deviceLabel: String,
        forceRebind: Boolean = false,
        callerUid: String? = null
    ): Result<DeviceClaimResult> {
        if (familyId.isBlank() || memberId.isBlank() || deviceId.isBlank()) {
            return Result.success(DeviceClaimResult.Claimed)
        }
        val docRef = familyRef(familyId).collection("members").document(memberId)
        val txOptions = TransactionOptions.Builder().setMaxAttempts(2).build()

        suspend fun runClaimTx(): DeviceClaimResult {
            val res = withTimeoutOrNull(15_000L) {
                db.runTransaction(txOptions) { tx ->
                    val snap = tx.get(docRef)
                    if (!snap.exists()) return@runTransaction DeviceClaimResult.Claimed
                    val existingDeviceId = (snap.getString("activeDeviceId") ?: "").trim()
                    val existingLabel = (snap.getString("activeDeviceLabel") ?: "").trim()
                    val existingLinkedUid = (snap.getString("linkedAuthUid") ?: "").trim()
                    val isAdminMember = snap.getBoolean("isAdmin") ?: false
                    if (!forceRebind && !isAdminMember) {
                        if (existingDeviceId.isNotBlank() && existingDeviceId != deviceId) {
                            return@runTransaction DeviceClaimResult.Occupied(existingDeviceId, existingLabel)
                        }
                        if (existingLinkedUid.isNotBlank() && !callerUid.isNullOrBlank() && existingLinkedUid != callerUid) {
                            return@runTransaction DeviceClaimResult.Occupied(
                                activeDeviceId = existingDeviceId.ifBlank { existingLinkedUid },
                                activeDeviceLabel = existingLabel
                            )
                        }
                    }
                    val payload = mutableMapOf<String, Any>(
                        "activeDeviceId" to deviceId.take(128),
                        "activeDeviceLabel" to deviceLabel.take(80),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!callerUid.isNullOrBlank()) {
                        payload["linkedAuthUid"] = callerUid.take(128)
                    }
                    tx.update(docRef, payload)
                    DeviceClaimResult.Claimed
                }.await()
            } ?: throw IllegalStateException("Tiempo de espera agotado al vincular este perfil.")
            return res
        }

        return try {
            Result.success(runClaimTx())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val fsErr = e.unwrapFirestoreException()
            if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && !callerUid.isNullOrBlank()) {
                val synced = trySyncMemberUidIfMissing(docRef, callerUid)
                if (synced) {
                    val healed = runCatching { runClaimTx() }
                    if (healed.isSuccess) return Result.success(healed.getOrThrow())
                }
            }
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun releaseMemberDevice(
        familyId: String,
        memberId: String,
        expectedDeviceId: String? = null,
        callerUid: String? = null,
        isCallerAdmin: Boolean = false
    ): Result<Unit> {
        if (familyId.isBlank() || memberId.isBlank()) return Result.success(Unit)
        val docRef = familyRef(familyId).collection("members").document(memberId)
        return try {
            if (expectedDeviceId != null) {
                val txOptions = TransactionOptions.Builder().setMaxAttempts(2).build()
                withTimeoutOrNull(8_000L) {
                    db.runTransaction(txOptions) { tx ->
                        val snap = tx.get(docRef)
                        if (!snap.exists()) return@runTransaction null
                        val current = (snap.getString("activeDeviceId") ?: "").trim()
                        val currentLinkedUid = (snap.getString("linkedAuthUid") ?: "").trim()
                        val isAdminMember = snap.getBoolean("isAdmin") ?: false
                        val expectedClean = expectedDeviceId.trim()
                        if (expectedClean.isBlank() || current != expectedClean) {
                            return@runTransaction null
                        }
                        if (!isCallerAdmin) {
                            val cleanUid = callerUid?.trim().orEmpty()
                            if (currentLinkedUid.isNotBlank() && cleanUid.isNotBlank() && currentLinkedUid != cleanUid) {
                                return@runTransaction null
                            }
                            if (isAdminMember && cleanUid.isNotBlank() && currentLinkedUid != cleanUid) {
                                return@runTransaction null
                            }
                        }
                        val releaseFields = mutableMapOf<String, Any>(
                            "activeDeviceId" to "",
                            "activeDeviceLabel" to "",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (!isAdminMember) {
                            releaseFields["linkedAuthUid"] = ""
                        }
                        tx.update(docRef, releaseFields)
                        null
                    }.await()
                }
            } else {
                docRef.update(
                    mapOf(
                        "linkedAuthUid" to "",
                        "activeDeviceId" to "",
                        "activeDeviceLabel" to "",
                        "isOnline" to false,
                        "lastSeenText" to "Dispositivo liberado",
                        "liveStatus" to PresenceStatus.LAST_SEEN.name,
                        "liveChatId" to FieldValue.delete(),
                        "fcmTokens" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun fetchFamilyUidsOnce(familyId: String): List<String> {
        return try {
            val snap = familyRef(familyId).get().await()
            (snap.get("memberUids") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.distinct()
                ?: emptyList()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchMembersOnce(
        familyId: String,
        uid: String,
        fromServer: Boolean = false
    ): List<FamilyMemberEntity> {
        return try {
            val query = familyRef(familyId).collection("members")
                .whereArrayContains("memberUids", uid)
            val snap = if (fromServer) {
                runCatching { withTimeoutOrNull(6_000L) { query.get(Source.SERVER).await() } }.getOrNull()
                    ?: query.get().await()
            } else {
                query.get().await()
            }
            snap.documents.mapNotNull(FirestoreMappers::toMember)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchChatsOnce(
        familyId: String,
        uid: String,
        fromServer: Boolean = false
    ): List<ChatThreadEntity> {
        return try {
            val query = familyRef(familyId).collection("chats")
                .whereArrayContains("memberUids", uid)
            val snap = if (fromServer) {
                runCatching { withTimeoutOrNull(6_000L) { query.get(Source.SERVER).await() } }.getOrNull()
                    ?: query.get().await()
            } else {
                query.get().await()
            }
            snap.documents.mapNotNull(FirestoreMappers::toChatThread)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchMessagesOnce(
        familyId: String,
        uid: String,
        fromServer: Boolean = false
    ): List<ChatMessageEntity> {
        return try {
            val query = familyRef(familyId).collection("messages")
                .whereArrayContains("memberUids", uid)
            val snap = if (fromServer) {
                runCatching { withTimeoutOrNull(6_000L) { query.get(Source.SERVER).await() } }.getOrNull()
                    ?: query.get().await()
            } else {
                query.get().await()
            }
            snap.documents
                .mapNotNull(FirestoreMappers::toChatMessage)
                .sortedBy { it.timestamp }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchCallsOnce(
        familyId: String,
        uid: String,
        fromServer: Boolean = false
    ): List<CallRecordEntity> {
        return try {
            val query = familyRef(familyId).collection("calls")
                .whereArrayContains("memberUids", uid)
            val snap = if (fromServer) {
                runCatching { withTimeoutOrNull(6_000L) { query.get(Source.SERVER).await() } }.getOrNull()
                    ?: query.get().await()
            } else {
                query.get().await()
            }
            snap.documents
                .mapNotNull(FirestoreMappers::toCallRecord)
                .sortedByDescending { it.timestamp }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun deleteMember(familyId: String, memberId: String): Result<Unit> {
        val docRef = familyRef(familyId).collection("members").document(memberId)
        return try {
            docRef.delete().await()
            runCatching {
                familyRef(familyId).collection("meta").document("bootstrap").update(
                    mapOf(
                        "memberIds" to FieldValue.arrayRemove(memberId),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Chats ---

    suspend fun upsertChat(
        familyId: String,
        chat: ChatThreadEntity,
        memberUids: List<String>,
        callerUid: String,
        isCreate: Boolean
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("chats").document(chat.id)
        return try {
            if (isCreate) {
                docRef.set(FirestoreMappers.chatToMap(chat, memberUids, callerUid, true)).await()
                runCatching {
                    familyRef(familyId).collection("meta").document("bootstrap").update(
                        mapOf(
                            "chatIds" to FieldValue.arrayUnion(chat.id),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                val updates = FirestoreMappers.chatToMap(chat, memberUids, chat.authorUid.ifBlank { callerUid }, false)
                    .filterKeys { it != "authorUid" && it != "type" }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteChat(familyId: String, chatId: String): Result<Unit> {
        val docRef = familyRef(familyId).collection("chats").document(chatId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePinnedMessage(familyId: String, chatId: String, messageId: String?) {
        val docRef = familyRef(familyId).collection("chats").document(chatId)
        try {
            val valOrDelete: Any = messageId ?: FieldValue.delete()
            docRef.update(
                mapOf(
                    "pinnedMessageId" to valOrDelete,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
        }
    }

    // --- Messages ---

    suspend fun createMessage(
        familyId: String,
        message: ChatMessageEntity,
        memberUids: List<String>,
        callerUid: String
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("messages").document(message.id)
        return try {
            docRef.set(FirestoreMappers.messageToMap(message, memberUids, callerUid, true)).await()
            runCatching {
                familyRef(familyId).collection("chats").document(message.chatId).update(
                    mapOf(
                        "lastMessageAt" to message.timestamp,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMessageFields(
        familyId: String,
        messageId: String,
        fields: Map<String, Any>
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("messages").document(messageId)
        return try {
            val payload = fields.toMutableMap().apply {
                this["updatedAt"] = FieldValue.serverTimestamp()
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun hideMessagesForMember(
        familyId: String,
        messageIds: List<String>,
        memberId: String
    ): Result<Unit> {
        val uniqueIds = messageIds.distinct().filter { it.isNotBlank() }
        if (uniqueIds.isEmpty() || memberId.isBlank()) return Result.success(Unit)
        val messagesCol = familyRef(familyId).collection("messages")
        var lastError: Exception? = null
        uniqueIds.chunked(200).forEach { chunk ->
            try {
                val batch = db.batch()
                chunk.forEach { msgId ->
                    batch.update(
                        messagesCol.document(msgId),
                        mapOf(
                            "hiddenForMemberIds" to FieldValue.arrayUnion(memberId),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // If a single legacy or deleted document aborts the batch, fall back to parallel per-doc updates
                // so every valid message in the chunk still gets hidden on Firestore.
                val fallbackErrors = coroutineScope {
                    chunk.map { msgId ->
                        async {
                            val docRef = messagesCol.document(msgId)
                            try {
                                docRef.update(
                                    mapOf(
                                        "hiddenForMemberIds" to FieldValue.arrayUnion(memberId),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                                null
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (docErr: Exception) {
                                val isNotFound = (docErr as? FirebaseFirestoreException)?.code ==
                                    FirebaseFirestoreException.Code.NOT_FOUND
                                if (isNotFound) {
                                    null
                                } else {
                                    handleFirestoreError(docErr, OperationType.UPDATE, docRef.path)
                                    docErr
                                }
                            }
                        }
                    }.awaitAll()
                }.filterNotNull()
                if (fallbackErrors.isNotEmpty()) {
                    lastError = fallbackErrors.last()
                }
            }
        }
        return if (lastError == null) Result.success(Unit) else Result.failure(lastError!!)
    }

    suspend fun deleteMediaChunksForMessage(
        familyId: String,
        messageId: String,
        totalChunks: Int,
        callerUid: String? = null
    ) {
        if (familyId.isBlank() || messageId.isBlank()) return
        val chunksRef = familyRef(familyId).collection("media_chunks")
        val idsToDelete = mutableSetOf<String>()
        val safeTotal = totalChunks.coerceIn(0, 25)
        for (idx in 0 until safeTotal) {
            idsToDelete.add("${messageId}_c$idx")
            idsToDelete.add("${messageId}_$idx")
        }
        if (safeTotal == 0 && !callerUid.isNullOrBlank()) {
            runCatching {
                val snap = chunksRef
                    .whereArrayContains("memberUids", callerUid)
                    .get()
                    .await()
                snap.documents.forEach { doc ->
                    if (doc.getString("messageId") == messageId) {
                        idsToDelete.add(doc.id)
                    }
                }
            }
        }
        coroutineScope {
            idsToDelete.map { chunkId ->
                async {
                    try {
                        chunksRef.document(chunkId).delete().await()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        // Ignore missing chunk documents
                    }
                }
            }.awaitAll()
        }
    }

    suspend fun deleteMessage(familyId: String, messageId: String): Result<Unit> {
        val docRef = familyRef(familyId).collection("messages").document(messageId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markMessageReadByMember(
        familyId: String,
        messageId: String,
        memberId: String
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("messages").document(messageId)
        return try {
            docRef.update(
                mapOf(
                    "status" to MessageStatus.READ.name,
                    "readByMemberIds" to FieldValue.arrayUnion(memberId),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markMessageDeliveredToRecipient(
        familyId: String,
        messageId: String
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("messages").document(messageId)
        return try {
            docRef.update(
                mapOf(
                    "status" to MessageStatus.DELIVERED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun markMessageVoicePlayedByMember(
        familyId: String,
        messageId: String,
        memberId: String
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("messages").document(messageId)
        return try {
            docRef.update(
                mapOf(
                    "playedByMemberIds" to FieldValue.arrayUnion(memberId),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun uploadMediaChunk(
        familyId: String,
        chunk: MediaChunkEntity,
        memberUids: List<String>,
        callerUid: String
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("media_chunks").document(chunk.id)
        return try {
            docRef.set(FirestoreMappers.mediaChunkToMap(chunk, memberUids, callerUid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun fetchMediaChunks(
        familyId: String,
        messageId: String,
        totalChunks: Int,
        onProgress: (Float) -> Unit = {},
        callerUid: String? = null
    ): Result<String> {
        return try {
            val chunksRef = familyRef(familyId).collection("media_chunks")

            suspend fun fetchSingleChunk(docId: String): MediaChunkEntity? {
                return try {
                    val snap = chunksRef.document(docId).get().await()
                    FirestoreMappers.toMediaChunk(snap)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }

            suspend fun fetchAllChunksByMemberQuery(): List<MediaChunkEntity> {
                if (callerUid.isNullOrBlank()) return emptyList()
                return try {
                    val snap = chunksRef
                        .whereArrayContains("memberUids", callerUid)
                        .get()
                        .await()
                    snap.documents
                        .mapNotNull(FirestoreMappers::toMediaChunk)
                        .filter { it.messageId == messageId }
                        .sortedBy { it.chunkIndex }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyList()
                }
            }

            if (totalChunks <= 0) {
                val queried = fetchAllChunksByMemberQuery()
                if (queried.isEmpty()) {
                    return Result.failure(IllegalStateException("Video o archivo no encontrado en la nube."))
                }
                val expectedTotal = queried.first().totalChunks.coerceIn(1, 25)
                val byIdx = queried.associateBy { it.chunkIndex }
                val sb = StringBuilder()
                for (idx in 0 until expectedTotal) {
                    val chunk = byIdx[idx]
                        ?: return Result.failure(IllegalStateException("Fragmento #$idx no encontrado en la nube."))
                    sb.append(chunk.data)
                    onProgress((idx + 1).toFloat() / expectedTotal.toFloat())
                }
                return Result.success(sb.toString())
            }

            val sb = StringBuilder()
            val safeTotal = totalChunks.coerceIn(1, 25)
            var fallbackMap: Map<Int, MediaChunkEntity>? = null

            for (idx in 0 until safeTotal) {
                // Check both <messageId>_c<idx> (current standard & tests) and <messageId>_<idx> (legacy uploads)
                var chunk = fetchSingleChunk("${messageId}_c$idx")
                    ?: fetchSingleChunk("${messageId}_$idx")

                if (chunk == null) {
                    if (fallbackMap == null) {
                        fallbackMap = fetchAllChunksByMemberQuery().associateBy { it.chunkIndex }
                    }
                    chunk = fallbackMap[idx]
                }

                if (chunk == null) {
                    return Result.failure(IllegalStateException("Fragmento #$idx no encontrado en la nube."))
                }
                sb.append(chunk.data)
                onProgress((idx + 1).toFloat() / safeTotal.toFloat())
            }
            Result.success(sb.toString())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Calls ---

    suspend fun createCall(
        familyId: String,
        call: CallRecordEntity,
        memberUids: List<String>,
        callerUid: String
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("calls").document(call.id)
        return try {
            docRef.set(FirestoreMappers.callToMap(call, memberUids, callerUid, true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    private suspend fun isCallAlreadyTerminalOrMissing(familyId: String, callId: String): Boolean {
        return try {
            val snap = familyRef(familyId).collection("calls").document(callId).get().await()
            if (!snap.exists()) return true
            val status = snap.getString("callStatus").orEmpty()
            status == CallSignalStatus.ENDED.name ||
                status == CallSignalStatus.DECLINED.name ||
                status == CallSignalStatus.MISSED.name
        } catch (_: Exception) {
            false
        }
    }

    suspend fun updateCallStatus(
        familyId: String,
        callId: String,
        signalStatus: CallSignalStatus,
        durationSec: Int? = null,
        connectedAt: Long? = null,
        directionName: String? = null
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("calls").document(callId)
        return try {
            val payload = mutableMapOf<String, Any>(
                "callStatus" to signalStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (durationSec != null) payload["durationSec"] = durationSec
            if (connectedAt != null) payload["connectedAt"] = connectedAt
            if (directionName != null) payload["direction"] = directionName
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val fsCode = e.unwrapFirestoreException()?.code
            val isRaceError = fsCode == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                fsCode == FirebaseFirestoreException.Code.NOT_FOUND
            if (isRaceError && isCallAlreadyTerminalOrMissing(familyId, callId)) {
                return Result.success(Unit)
            }
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateCallSdpOffer(
        familyId: String,
        callId: String,
        offerSdp: String
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("calls").document(callId)
        return try {
            docRef.update(
                mapOf(
                    "offerSdp" to offerSdp.take(32_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val fsCode = e.unwrapFirestoreException()?.code
            val isRaceError = fsCode == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                fsCode == FirebaseFirestoreException.Code.NOT_FOUND
            if (isRaceError && isCallAlreadyTerminalOrMissing(familyId, callId)) {
                return Result.success(Unit)
            }
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateCallSdpAnswer(
        familyId: String,
        callId: String,
        answerSdp: String
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("calls").document(callId)
        return try {
            docRef.update(
                mapOf(
                    "answerSdp" to answerSdp.take(32_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val fsCode = e.unwrapFirestoreException()?.code
            val isRaceError = fsCode == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                fsCode == FirebaseFirestoreException.Code.NOT_FOUND
            if (isRaceError && isCallAlreadyTerminalOrMissing(familyId, callId)) {
                return Result.success(Unit)
            }
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addCallIceCandidate(
        familyId: String,
        callId: String,
        candidate: CallIceCandidateEntity,
        memberUids: List<String>,
        callerUid: String
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("calls").document(callId)
            .collection("candidates").document(candidate.id)
        return try {
            docRef.set(FirestoreMappers.iceCandidateToMap(candidate, memberUids, callerUid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val fsCode = e.unwrapFirestoreException()?.code
            val isRaceError = fsCode == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                fsCode == FirebaseFirestoreException.Code.NOT_FOUND
            if (isRaceError && isCallAlreadyTerminalOrMissing(familyId, callId)) {
                return Result.success(Unit)
            }
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeCallIceCandidates(
        familyId: String,
        callId: String,
        uid: String
    ): Flow<List<CallIceCandidateEntity>> =
        familyRef(familyId).collection("calls").document(callId)
            .collection("candidates")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(FirestoreMappers::toIceCandidate).sortedBy { it.createdAtMs }
            }

    suspend fun deleteCall(familyId: String, callId: String): Result<Unit> {
        val docRef = familyRef(familyId).collection("calls").document(callId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Board (Shopping / Events / Notes) ---

    suspend fun upsertShoppingItem(
        familyId: String,
        item: ShoppingItemEntity,
        memberUids: List<String>,
        callerUid: String,
        isCreate: Boolean
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("shoppingItems").document(item.id)
        return try {
            if (isCreate) {
                docRef.set(
                    mapOf(
                        "memberUids" to memberUids,
                        "authorUid" to callerUid,
                        "name" to item.name.take(80),
                        "quantity" to item.quantity.take(40),
                        "category" to item.category.take(40),
                        "isChecked" to item.isChecked,
                        "addedById" to item.addedById,
                        "timestamp" to item.createdAt,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "isChecked" to item.isChecked,
                        "name" to item.name.take(80),
                        "quantity" to item.quantity.take(40),
                        "category" to item.category.take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteShoppingItem(familyId: String, itemId: String): Result<Unit> {
        val docRef = familyRef(familyId).collection("shoppingItems").document(itemId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun createEvent(
        familyId: String,
        event: FamilyEventEntity,
        memberUids: List<String>,
        callerUid: String
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("events").document(event.id)
        return try {
            docRef.set(
                mapOf(
                    "memberUids" to memberUids,
                    "authorUid" to callerUid,
                    "title" to event.title.take(80),
                    "dateLabel" to event.dateLabel.take(40),
                    "timeLabel" to event.timeLabel.take(40),
                    "description" to event.description.take(300),
                    "assignedMemberId" to event.assignedMemberId,
                    "colorHex" to event.colorHex.take(16),
                    "timestamp" to event.createdAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateEventAssignedMember(
        familyId: String,
        eventId: String,
        assignedMemberId: String
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("events").document(eventId)
        return try {
            docRef.update(
                mapOf(
                    "assignedMemberId" to assignedMemberId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteEvent(familyId: String, eventId: String): Result<Unit> {
        val docRef = familyRef(familyId).collection("events").document(eventId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun upsertNote(
        familyId: String,
        note: FamilyNoteEntity,
        memberUids: List<String>,
        callerUid: String,
        isCreate: Boolean
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("notes").document(note.id)
        return try {
            if (isCreate) {
                docRef.set(
                    mapOf(
                        "memberUids" to memberUids,
                        "authorUid" to callerUid,
                        "title" to note.title.take(80),
                        "content" to note.content.take(1000),
                        "authorId" to note.authorId,
                        "colorHex" to note.colorHex.take(16),
                        "isPinned" to note.isPinned,
                        "timestamp" to note.createdAt,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to note.title.take(80),
                        "content" to note.content.take(1000),
                        "colorHex" to note.colorHex.take(16),
                        "isPinned" to note.isPinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(familyId: String, noteId: String): Result<Unit> {
        val docRef = familyRef(familyId).collection("notes").document(noteId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- 24h Family Statuses / Stories ---

    suspend fun createStatus(
        familyId: String,
        status: FamilyStatusEntity,
        memberUids: List<String>,
        callerUid: String
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("statuses").document(status.id)
        return try {
            docRef.set(FirestoreMappers.statusToMap(status, memberUids, callerUid, isCreate = true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(
        familyId: String,
        statusId: String,
        viewerMemberId: String
    ): Result<Unit> {
        val docRef = familyRef(familyId).collection("statuses").document(statusId)
        return try {
            docRef.update(
                mapOf(
                    "viewedByMemberIds" to FieldValue.arrayUnion(viewerMemberId),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun deleteStatus(familyId: String, statusId: String): Result<Unit> {
        val docRef = familyRef(familyId).collection("statuses").document(statusId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    private fun generateInviteCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { alphabet.random() }.joinToString("")
    }
}
