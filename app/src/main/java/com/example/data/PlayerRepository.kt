package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@SuppressLint("DiscouragedApi")
fun resolveFirestoreDatabaseId(context: Context): String {
    val appCtx = context.applicationContext
    val resId = appCtx.resources.getIdentifier("firestore_database_id", "string", appCtx.packageName)
    return if (resId != 0) appCtx.getString(resId).ifBlank { "(default)" } else "(default)"
}

class PlayerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : PlayerDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(resolveFirestoreDatabaseId(context))
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override fun observeProfile(userId: String): Flow<PlayerProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(PlayerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeMatches(userId: String): Flow<List<MatchRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/matches"
        emitAll(
            db.collection("users").document(uid).collection("matches")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun ensureProfileInitialized(userId: String, displayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val friendCode = PlayerProfile.computeFriendCode(uid)
            if (!snap.exists()) {
                val createMap = PlayerProfile.defaultCreateMap(uid, displayName)
                docRef.set(createMap).await()
                syncFriendCodeIndex(
                    uid = uid,
                    friendCode = friendCode,
                    displayName = displayName.trim().ifEmpty { "Commander" }.take(60),
                    level = 1,
                    equippedChar = "c0",
                    totalWins = 0L,
                    totalKills = 0L
                )
            } else {
                val prof = snap.toObject(PlayerProfile::class.java)
                if (prof != null) {
                    if (prof.friendCode.isBlank()) {
                        docRef.update(
                            mapOf(
                                "friendCode" to friendCode,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    syncFriendCodeIndex(
                        uid = uid,
                        friendCode = prof.resolvedFriendCode(),
                        displayName = prof.displayName,
                        level = prof.accountLevel(),
                        equippedChar = prof.equippedChar,
                        totalWins = prof.totalWins,
                        totalKills = prof.totalKills
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncFriendCodeIndex(
        uid: String,
        friendCode: String,
        displayName: String,
        level: Int,
        equippedChar: String,
        totalWins: Long,
        totalKills: Long
    ) {
        val code = friendCode.trim().uppercase().take(16)
        if (code.length < 3) return
        val payload = mapOf(
            "userId" to uid,
            "friendCode" to code,
            "displayName" to displayName.ifBlank { "Commander" }.take(60),
            "level" to level.coerceIn(1, 100).toLong(),
            "equippedChar" to equippedChar.ifBlank { "c0" }.take(24),
            "totalWins" to totalWins.coerceAtLeast(0L),
            "totalKills" to totalKills.coerceAtLeast(0L),
            "online" to true,
            "activityStatus" to "lobby",
            "currentRoomCode" to "",
            "lastSeenAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        runCatching {
            db.collection("friendCodes").document(code).set(payload, SetOptions.merge()).await()
        }
    }

    override suspend fun updateProfileFields(userId: String, fields: Map<String, Any?>): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val payload = fields.filterValues { it != null }.toMutableMap().apply {
                this["updatedAt"] = FieldValue.serverTimestamp()
            } as Map<String, Any>
            db.collection("users").document(uid).update(payload).await()
            val newName = (fields["displayName"] as? String)?.trim()
            if (!newName.isNullOrBlank()) {
                runCatching {
                    db.collection("friendCodes").document(PlayerProfile.computeFriendCode(uid))
                        .update(
                            mapOf(
                                "displayName" to newName.take(60),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun recordMatchResult(
        userId: String,
        mapIndex: Int,
        difficulty: Int,
        kills: Int,
        rank: Int,
        won: Boolean,
        coinsEarned: Int,
        weaponUsed: String,
        updatedCoins: Long,
        updatedXp: Long,
        updatedZzc: Long,
        updatedTotalKills: Long,
        updatedTotalWins: Long,
        updatedTotalMatches: Long,
        updatedSuitPity: Map<String, Long>?
    ): Result<Unit> {
        val profilePath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val profileRef = db.collection("users").document(uid)
            val matchRef = profileRef.collection("matches").document()

            val batch = db.batch()
            batch.set(
                matchRef,
                mapOf(
                    "mapIndex" to mapIndex.coerceIn(0, 2).toLong(),
                    "difficulty" to difficulty.coerceIn(0, 2).toLong(),
                    "kills" to kills.coerceIn(0, 100).toLong(),
                    "rank" to rank.coerceIn(1, 40).toLong(),
                    "won" to won,
                    "coinsEarned" to coinsEarned.coerceIn(0, 10000).toLong(),
                    "weaponUsed" to weaponUsed.ifBlank { "مسدس" }.take(40),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val profileUpdates = mutableMapOf<String, Any>(
                "coins" to updatedCoins.coerceAtLeast(0L),
                "xp" to updatedXp.coerceAtLeast(0L),
                "zzc" to updatedZzc.coerceAtLeast(0L),
                "totalKills" to updatedTotalKills.coerceAtLeast(0L),
                "totalWins" to updatedTotalWins.coerceAtLeast(0L),
                "totalMatches" to updatedTotalMatches.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (updatedSuitPity != null && updatedSuitPity.size <= 40) {
                profileUpdates["suitPity"] = PlayerProfile.compactLongMap(updatedSuitPity)
            }
            batch.update(profileRef, profileUpdates)
            batch.commit().await()
            val newLevel = (1 + (updatedXp / 250L).toInt()).coerceIn(1, 100)
            runCatching {
                db.collection("friendCodes").document(PlayerProfile.computeFriendCode(uid))
                    .update(
                        mapOf(
                            "level" to newLevel.toLong(),
                            "totalKills" to updatedTotalKills.coerceAtLeast(0L),
                            "totalWins" to updatedTotalWins.coerceAtLeast(0L),
                            "online" to true,
                            "activityStatus" to "lobby",
                            "currentRoomCode" to "",
                            "lastSeenAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }
}
