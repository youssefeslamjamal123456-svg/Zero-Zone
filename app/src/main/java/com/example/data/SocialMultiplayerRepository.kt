package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.random.Random

interface SocialMultiplayerDataSource {
    val isOnlineAvailable: Boolean
    fun observeFriendships(userId: String): Flow<List<Friendship>>
    suspend fun lookupFriendByCode(code: String): Result<FriendLookup?>
    suspend fun sendFriendRequest(myProfile: PlayerProfile, target: FriendLookup): Result<Unit>
    suspend fun acceptFriendRequest(pairId: String): Result<Unit>
    suspend fun removeFriendship(pairId: String): Result<Unit>
    suspend fun sendRoomInvite(pairId: String, roomCode: String): Result<Unit>
    suspend fun updatePresence(
        profile: PlayerProfile,
        online: Boolean,
        activityStatus: String,
        roomCode: String = ""
    ): Result<Unit>
    suspend fun fetchFriendsPresence(friendCodes: List<String>): Map<String, FriendLookup>

    fun observeOpenRooms(): Flow<List<OnlineRoom>>
    fun observeRoom(roomCode: String): Flow<OnlineRoom?>
    fun observeRoomPlayers(roomCode: String): Flow<List<RoomPlayerState>>
    fun observeIncomingHits(roomCode: String, myUid: String): Flow<List<RoomHitEvent>>

    suspend fun createRoom(
        profile: PlayerProfile,
        roomName: String,
        mode: String,
        mapIndex: Int,
        fillBots: Boolean,
        publicRoom: Boolean,
        maxPlayers: Int
    ): Result<String>

    suspend fun joinRoom(profile: PlayerProfile, roomCode: String): Result<OnlineRoom>
    suspend fun quickMatchmaking(profile: PlayerProfile, mode: String, mapIndex: Int): Result<String>
    suspend fun leaveRoom(roomCode: String, userId: String): Result<Unit>
    suspend fun setPlayerReady(roomCode: String, userId: String, ready: Boolean): Result<Unit>
    suspend fun startRoomMatch(roomCode: String): Result<Unit>
    suspend fun publishPlayerState(roomCode: String, profile: PlayerProfile, state: LiveRoomSyncPayload): Result<Unit>
    suspend fun sendPvpHit(
        roomCode: String,
        attackerUid: String,
        attackerName: String,
        targetUid: String,
        damage: Int,
        headshot: Boolean,
        weaponName: String
    ): Result<Unit>
}

data class LiveRoomSyncPayload(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val hp: Float,
    val weaponId: Int,
    val kills: Int,
    val alive: Boolean,
    val crouching: Boolean,
    val prone: Boolean,
    val firing: Boolean
)

class OfflineSocialMultiplayerRepository : SocialMultiplayerDataSource {
    override val isOnlineAvailable: Boolean = false
    override fun observeFriendships(userId: String): Flow<List<Friendship>> = flowOf(emptyList())
    override suspend fun lookupFriendByCode(code: String): Result<FriendLookup?> =
        Result.failure(IllegalStateException("الاتصال السحابي غير مفعّل في هذا البناء"))
    override suspend fun sendFriendRequest(myProfile: PlayerProfile, target: FriendLookup): Result<Unit> =
        Result.failure(IllegalStateException("الاتصال السحابي غير مفعّل"))
    override suspend fun acceptFriendRequest(pairId: String): Result<Unit> = Result.success(Unit)
    override suspend fun removeFriendship(pairId: String): Result<Unit> = Result.success(Unit)
    override suspend fun sendRoomInvite(pairId: String, roomCode: String): Result<Unit> = Result.success(Unit)
    override suspend fun updatePresence(
        profile: PlayerProfile,
        online: Boolean,
        activityStatus: String,
        roomCode: String
    ): Result<Unit> = Result.success(Unit)
    override suspend fun fetchFriendsPresence(friendCodes: List<String>): Map<String, FriendLookup> = emptyMap()
    override fun observeOpenRooms(): Flow<List<OnlineRoom>> = flowOf(emptyList())
    override fun observeRoom(roomCode: String): Flow<OnlineRoom?> = flowOf(null)
    override fun observeRoomPlayers(roomCode: String): Flow<List<RoomPlayerState>> = flowOf(emptyList())
    override fun observeIncomingHits(roomCode: String, myUid: String): Flow<List<RoomHitEvent>> = flowOf(emptyList())
    override suspend fun createRoom(
        profile: PlayerProfile, roomName: String, mode: String, mapIndex: Int,
        fillBots: Boolean, publicRoom: Boolean, maxPlayers: Int
    ): Result<String> = Result.failure(IllegalStateException("الرومات الأونلاين تحتاج تشغيل النسخة المرتبطة بالسحابة"))
    override suspend fun joinRoom(profile: PlayerProfile, roomCode: String): Result<OnlineRoom> =
        Result.failure(IllegalStateException("الرومات الأونلاين تحتاج تشغيل النسخة المرتبطة بالسحابة"))
    override suspend fun quickMatchmaking(profile: PlayerProfile, mode: String, mapIndex: Int): Result<String> =
        Result.failure(IllegalStateException("اللعب الأونلاين يحتاج تشغيل النسخة المرتبطة بالسحابة"))
    override suspend fun leaveRoom(roomCode: String, userId: String): Result<Unit> = Result.success(Unit)
    override suspend fun setPlayerReady(roomCode: String, userId: String, ready: Boolean): Result<Unit> = Result.success(Unit)
    override suspend fun startRoomMatch(roomCode: String): Result<Unit> = Result.success(Unit)
    override suspend fun publishPlayerState(roomCode: String, profile: PlayerProfile, state: LiveRoomSyncPayload): Result<Unit> = Result.success(Unit)
    override suspend fun sendPvpHit(
        roomCode: String, attackerUid: String, attackerName: String,
        targetUid: String, damage: Int, headshot: Boolean, weaponName: String
    ): Result<Unit> = Result.success(Unit)
}

class FirestoreSocialMultiplayerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : SocialMultiplayerDataSource {
    override val isOnlineAvailable: Boolean = true

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("يجب تسجيل الدخول أولاً")

    private fun pairId(uidA: String, uidB: String): String =
        if (uidA < uidB) "${uidA}_$uidB" else "${uidB}_$uidA"

    override fun observeFriendships(userId: String): Flow<List<Friendship>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("friendships")
                .whereArrayContains("users", uid)
                .snapshots()
                .map { snap -> snap.toObjects(Friendship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    override suspend fun lookupFriendByCode(code: String): Result<FriendLookup?> {
        val clean = code.trim().uppercase().replace(Regex("[^A-Z0-9_\\-]"), "")
        if (clean.length < 3 || clean.length > 16) {
            return Result.failure(IllegalArgumentException("كود الصديق غير صحيح"))
        }
        return try {
            requireUid()
            val doc = db.collection("friendCodes").document(clean).get().await()
            if (!doc.exists()) Result.success(null)
            else Result.success(doc.toObject(FriendLookup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "friendCodes/$clean")
            Result.failure(e)
        }
    }

    override suspend fun sendFriendRequest(myProfile: PlayerProfile, target: FriendLookup): Result<Unit> {
        return try {
            val uid = requireUid()
            if (target.userId == uid) return Result.failure(IllegalArgumentException("لا يمكنك إضافة نفسك"))
            val sortedUsers = if (uid < target.userId) listOf(uid, target.userId) else listOf(target.userId, uid)
            val id = pairId(uid, target.userId)
            val payload = mapOf(
                "users" to sortedUsers,
                "requesterUid" to uid,
                "targetUid" to target.userId,
                "requesterName" to myProfile.displayName.ifBlank { "Commander" }.take(60),
                "targetName" to target.displayName.ifBlank { "Player" }.take(60),
                "requesterCode" to myProfile.resolvedFriendCode(),
                "targetCode" to target.friendCode,
                "status" to "pending",
                "roomInviteCode" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("friendships").document(id).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "friendships")
            Result.failure(e)
        }
    }

    override suspend fun acceptFriendRequest(pairId: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("friendships").document(pairId).update(
                mapOf(
                    "status" to "accepted",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "friendships/$pairId")
            Result.failure(e)
        }
    }

    override suspend fun removeFriendship(pairId: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("friendships").document(pairId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "friendships/$pairId")
            Result.failure(e)
        }
    }

    override suspend fun sendRoomInvite(pairId: String, roomCode: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("friendships").document(pairId).update(
                mapOf(
                    "roomInviteCode" to roomCode.trim().uppercase().take(16),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "friendships/$pairId")
            Result.failure(e)
        }
    }

    override suspend fun updatePresence(
        profile: PlayerProfile,
        online: Boolean,
        activityStatus: String,
        roomCode: String
    ): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val code = profile.resolvedFriendCode().trim().uppercase().take(16)
            if (code.length < 3) return Result.success(Unit)
            val safeStatus = when (activityStatus) {
                "playing", "lobby", "offline" -> activityStatus
                else -> if (online) "lobby" else "offline"
            }
            val payload = mapOf(
                "userId" to uid,
                "friendCode" to code,
                "displayName" to profile.displayName.ifBlank { "Commander" }.take(60),
                "level" to profile.accountLevel().coerceIn(1, 100).toLong(),
                "equippedChar" to profile.equippedChar.ifBlank { "c0" }.take(24),
                "totalWins" to profile.totalWins.coerceAtLeast(0L),
                "totalKills" to profile.totalKills.coerceAtLeast(0L),
                "online" to online,
                "activityStatus" to safeStatus,
                "currentRoomCode" to roomCode.trim().uppercase().take(16),
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("friendCodes").document(code).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun fetchFriendsPresence(friendCodes: List<String>): Map<String, FriendLookup> {
        if (auth.currentUser == null) return emptyMap()
        val validCodes = friendCodes
            .map { it.trim().uppercase().replace(Regex("[^A-Z0-9_\\-]"), "") }
            .filter { it.length in 3..16 }
            .distinct()
            .take(40)
        if (validCodes.isEmpty()) return emptyMap()
        return coroutineScope {
            validCodes.map { code ->
                async {
                    try {
                        val snap = db.collection("friendCodes").document(code).get().await()
                        if (snap.exists()) {
                            snap.toObject(FriendLookup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.let { code to it }
                        } else null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                }
            }.awaitAll().filterNotNull().toMap()
        }
    }

    override fun observeOpenRooms(): Flow<List<OnlineRoom>> = flow {
        requireUid()
        emitAll(
            db.collection("rooms")
                .whereEqualTo("publicRoom", true)
                .whereEqualTo("status", "waiting")
                .limit(20)
                .snapshots()
                .map { snap -> snap.toObjects(OnlineRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    override fun observeRoom(roomCode: String): Flow<OnlineRoom?> = flow {
        requireUid()
        emitAll(
            db.collection("rooms").document(roomCode)
                .snapshots()
                .map { snap -> if (snap.exists()) snap.toObject(OnlineRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) else null }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(null)
                }
        )
    }

    override fun observeRoomPlayers(roomCode: String): Flow<List<RoomPlayerState>> = flow {
        requireUid()
        emitAll(
            db.collection("rooms").document(roomCode).collection("players")
                .snapshots()
                .map { snap -> snap.toObjects(RoomPlayerState::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    override fun observeIncomingHits(roomCode: String, myUid: String): Flow<List<RoomHitEvent>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("rooms").document(roomCode).collection("hits")
                .whereEqualTo("targetUid", uid)
                .snapshots()
                .map { snap -> snap.toObjects(RoomHitEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    override suspend fun createRoom(
        profile: PlayerProfile,
        roomName: String,
        mode: String,
        mapIndex: Int,
        fillBots: Boolean,
        publicRoom: Boolean,
        maxPlayers: Int
    ): Result<String> {
        return try {
            val uid = requireUid()
            val code = "ZZ" + (1000 + Random.nextInt(9000))
            val safeMode = if (mode == "arena") "arena" else "classic"
            val roomRef = db.collection("rooms").document(code)
            val payload = mapOf(
                "hostUid" to uid,
                "hostName" to profile.displayName.ifBlank { "Commander" }.take(60),
                "roomName" to roomName.trim().ifBlank { "روم ${profile.displayName.take(15)}" }.take(50),
                "mode" to safeMode,
                "mapIndex" to mapIndex.coerceIn(0, 2).toLong(),
                "fillBots" to fillBots,
                "publicRoom" to publicRoom,
                "maxPlayers" to maxPlayers.coerceIn(2, 40).toLong(),
                "playerCount" to 1L,
                "memberUids" to listOf(uid),
                "status" to "waiting",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(payload).await()
            writeInitialPlayerDoc(code, uid, profile, ready = true)
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "rooms")
            Result.failure(e)
        }
    }

    override suspend fun joinRoom(profile: PlayerProfile, roomCode: String): Result<OnlineRoom> {
        val code = roomCode.trim().uppercase().replace(Regex("[^A-Z0-9_\\-]"), "")
        if (code.length < 3 || code.length > 20) {
            return Result.failure(IllegalArgumentException("كود الروم غير صحيح"))
        }
        return try {
            val uid = requireUid()
            val roomRef = db.collection("rooms").document(code)
            val snap = roomRef.get().await()
            val room = snap.toObject(OnlineRoom::class.java)
                ?: return Result.failure(IllegalStateException("الروم غير موجود"))
            if (room.status != "waiting" && !room.memberUids.contains(uid)) {
                return Result.failure(IllegalStateException("المباراة بدأت بالفعل في هذا الروم"))
            }
            if (!room.memberUids.contains(uid)) {
                if (room.memberUids.size >= room.maxPlayers) {
                    return Result.failure(IllegalStateException("الروم ممتلئ"))
                }
                val newMembers = (room.memberUids + uid).distinct().take(40)
                roomRef.update(
                    mapOf(
                        "memberUids" to newMembers,
                        "playerCount" to newMembers.size.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            writeInitialPlayerDoc(code, uid, profile, ready = false)
            Result.success(room.copy(id = code))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$code")
            Result.failure(e)
        }
    }

    override suspend fun quickMatchmaking(profile: PlayerProfile, mode: String, mapIndex: Int): Result<String> {
        val safeMode = if (mode == "arena") "arena" else "classic"
        return try {
            val uid = requireUid()
            val waitingRooms = db.collection("rooms")
                .whereEqualTo("publicRoom", true)
                .whereEqualTo("status", "waiting")
                .limit(10)
                .get()
                .await()
                .toObjects(OnlineRoom::class.java)

            val candidate = waitingRooms.firstOrNull {
                it.mode == safeMode && it.playerCount < it.maxPlayers && !it.memberUids.contains(uid)
            }
            if (candidate != null) {
                joinRoom(profile, candidate.id).map { candidate.id }
            } else {
                createRoom(
                    profile = profile,
                    roomName = if (safeMode == "arena") "مستودع سريع" else "باتل رويال أونلاين",
                    mode = safeMode,
                    mapIndex = mapIndex,
                    fillBots = true,
                    publicRoom = true,
                    maxPlayers = if (safeMode == "arena") 12 else 40
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "rooms")
            Result.failure(e)
        }
    }

    override suspend fun leaveRoom(roomCode: String, userId: String): Result<Unit> {
        return try {
            val uid = requireUid()
            val roomRef = db.collection("rooms").document(roomCode)
            runCatching { roomRef.collection("players").document(uid).delete().await() }
            val snap = roomRef.get().await()
            val room = snap.toObject(OnlineRoom::class.java) ?: return Result.success(Unit)
            val remaining = room.memberUids.filter { it != uid }
            if (remaining.isEmpty() || room.hostUid == uid) {
                if (room.hostUid == uid) {
                    roomRef.delete().await()
                }
            } else {
                roomRef.update(
                    mapOf(
                        "memberUids" to remaining,
                        "playerCount" to remaining.size.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun setPlayerReady(roomCode: String, userId: String, ready: Boolean): Result<Unit> {
        return try {
            val uid = requireUid()
            db.collection("rooms").document(roomCode).collection("players").document(uid)
                .update(
                    mapOf(
                        "ready" to ready,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun startRoomMatch(roomCode: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "status" to "playing",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomCode")
            Result.failure(e)
        }
    }

    override suspend fun publishPlayerState(
        roomCode: String,
        profile: PlayerProfile,
        state: LiveRoomSyncPayload
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            val payload = mapOf(
                "userId" to uid,
                "displayName" to profile.displayName.ifBlank { "Player" }.take(60),
                "charSkinId" to profile.equippedChar.ifBlank { "c0" }.take(24),
                "weaponId" to state.weaponId.coerceIn(0, 48).toLong(),
                "level" to profile.accountLevel().toLong(),
                "ready" to true,
                "alive" to state.alive,
                "kills" to state.kills.coerceIn(0, 200).toLong(),
                "x" to state.x.toDouble().coerceIn(0.0, 300.0),
                "y" to state.y.toDouble().coerceIn(-5.0, 200.0),
                "z" to state.z.toDouble().coerceIn(0.0, 300.0),
                "yaw" to state.yaw.toDouble().coerceIn(-10.0, 10.0),
                "hp" to state.hp.toDouble().coerceIn(0.0, 100.0),
                "crouching" to state.crouching,
                "prone" to state.prone,
                "firing" to state.firing,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(roomCode).collection("players").document(uid)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendPvpHit(
        roomCode: String,
        attackerUid: String,
        attackerName: String,
        targetUid: String,
        damage: Int,
        headshot: Boolean,
        weaponName: String
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            if (targetUid == uid) return Result.success(Unit)
            val hitId = "hit_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val payload = mapOf(
                "attackerUid" to uid,
                "attackerName" to attackerName.ifBlank { "Player" }.take(60),
                "targetUid" to targetUid,
                "damage" to damage.coerceIn(1, 150).toLong(),
                "headshot" to headshot,
                "weaponName" to weaponName.ifBlank { "سلاح" }.take(40),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(roomCode).collection("hits").document(hitId)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun writeInitialPlayerDoc(
        roomCode: String,
        uid: String,
        profile: PlayerProfile,
        ready: Boolean
    ) {
        val payload = mapOf(
            "userId" to uid,
            "displayName" to profile.displayName.ifBlank { "Player" }.take(60),
            "charSkinId" to profile.equippedChar.ifBlank { "c0" }.take(24),
            "weaponId" to profile.selectedStartWeapon.coerceIn(0L, 48L),
            "level" to profile.accountLevel().toLong(),
            "ready" to ready,
            "alive" to true,
            "kills" to 0L,
            "x" to 150.0,
            "y" to 0.0,
            "z" to 150.0,
            "yaw" to 0.0,
            "hp" to 100.0,
            "crouching" to false,
            "prone" to false,
            "firing" to false,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("rooms").document(roomCode).collection("players").document(uid)
            .set(payload).await()
    }
}
