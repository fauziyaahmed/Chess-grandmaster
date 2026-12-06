package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.chess.engine.GameResult
import com.example.chess.engine.GameVariant
import com.example.chess.engine.PieceColor
import com.example.data.local.MatchHistoryEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.TournamentEntity
import com.example.data.local.TournamentParticipantEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class FirestoreCloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun handleStreamError(error: Throwable, op: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    // --- Real-Time Observation Flows ---

    fun observeUserProfile(userId: String): Flow<UserCloudProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserCloudProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> handleStreamError(error, OperationType.GET, path, uid) }
        )
    }

    fun observeUserMatches(userId: String): Flow<List<CloudMatchRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val path = "users/$userId/matches"
        emitAll(
            db.collection("users").document(userId).collection("matches")
                .orderBy("timestampMs", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudMatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeLeaderboard(limitCount: Long = 50L): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereEqualTo("listed", true)
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.rapidRating }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeOpenOnlineRooms(): Flow<List<OnlineMatchRoom>> = flow {
        val uid = requireUserId()
        val path = "online_rooms"
        emitAll(
            db.collection("online_rooms")
                .whereEqualTo("openLobby", true)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OnlineMatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "waiting" }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeMyOnlineRooms(userId: String): Flow<List<OnlineMatchRoom>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user room query." }
        val path = "online_rooms"
        emitAll(
            db.collection("online_rooms")
                .whereArrayContains("memberUids", userId)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OnlineMatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeOnlineRoom(roomId: String): Flow<OnlineMatchRoom?> = flow {
        val uid = requireUserId()
        val cleanId = sanitizeDocId(roomId)
        val path = "online_rooms/$cleanId"
        emitAll(
            db.collection("online_rooms").document(cleanId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(OnlineMatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> handleStreamError(error, OperationType.GET, path, uid) }
        )
    }

    fun observePublicCloudTournaments(): Flow<List<CloudTournament>> = flow {
        val uid = requireUserId()
        val path = "cloud_tournaments"
        emitAll(
            db.collection("cloud_tournaments")
                .whereEqualTo("listedPublic", true)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudTournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    // --- Profile & Leaderboard Sync ---

    suspend fun fetchUserProfileOnce(userId: String): Result<UserCloudProfile?> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
            val snap = db.collection("users").document(userId).get().await()
            val obj = if (snap.exists()) {
                snap.toObject(UserCloudProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(obj)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun syncUserProfileAndLeaderboard(
        userId: String,
        profile: PlayerProfileEntity,
        listedOnLeaderboard: Boolean = true
    ): Result<Unit> {
        val userPath = "users/$userId"
        val lbPath = "leaderboard/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val userRef = db.collection("users").document(userId)
            val existingUser = userRef.get().await()
            if (existingUser.exists()) {
                val updatePayload = UserCloudProfile.toFirestoreFields(uid, profile, includeCreatedAt = false)
                userRef.update(updatePayload).await()
            } else {
                val createPayload = UserCloudProfile.toFirestoreFields(uid, profile, includeCreatedAt = true)
                userRef.set(createPayload).await()
            }

            val lbRef = db.collection("leaderboard").document(userId)
            val existingLb = lbRef.get().await()
            if (existingLb.exists()) {
                val lbUpdate = LeaderboardEntry.toFirestoreFields(uid, profile, listedOnLeaderboard, includeCreatedAt = false)
                lbRef.update(lbUpdate).await()
            } else {
                val lbCreate = LeaderboardEntry.toFirestoreFields(uid, profile, listedOnLeaderboard, includeCreatedAt = true)
                lbRef.set(lbCreate).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$userPath | $lbPath")
            Result.failure(e)
        }
    }

    // --- Cloud Match History & Favourites ---

    suspend fun uploadMatchRecord(userId: String, match: MatchHistoryEntity): Result<Unit> {
        val docId = "match_${match.id.coerceAtLeast(1L)}"
        val path = "users/$userId/matches/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user match write." }
            val ref = db.collection("users").document(userId).collection("matches").document(docId)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(CloudMatchRecord.toFirestoreFields(uid, match, includeCreatedAt = false)).await()
            } else {
                ref.set(CloudMatchRecord.toFirestoreFields(uid, match, includeCreatedAt = true)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMatchFavourite(userId: String, localMatchId: Long, favourite: Boolean): Result<Unit> {
        val docId = "match_${localMatchId.coerceAtLeast(1L)}"
        val path = "users/$userId/matches/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user update." }
            val ref = db.collection("users").document(userId).collection("matches").document(docId)
            if (ref.get().await().exists()) {
                ref.update(
                    mapOf(
                        "favourite" to favourite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudMatch(userId: String, localMatchId: Long): Result<Unit> {
        val docId = "match_${localMatchId.coerceAtLeast(1L)}"
        val path = "users/$userId/matches/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            db.collection("users").document(userId).collection("matches").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Real-Time 1v1 Online Multiplayer Rooms ---

    suspend fun createOnlineRoom(
        userId: String,
        hostName: String,
        hostRating: Int,
        variant: GameVariant,
        chess960Pos: Int,
        timeControlLabel: String,
        hostColor: PieceColor,
        startFen: String,
        initialTimeMs: Long
    ): Result<OnlineMatchRoom> {
        val roomCode = generateRoomCode()
        val path = "online_rooms/$roomCode"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing room create." }
            val cleanHostName = hostName.trim().ifBlank { "Grandmaster" }.take(40)
            val safeRating = hostRating.coerceIn(400, 3500).toLong()
            val safeVariant = if (variant == GameVariant.FISCHER960) "FISCHER960" else "STANDARD"
            val safePos = chess960Pos.coerceIn(0, 959).toLong()
            val safeTc = timeControlLabel.ifBlank { "10+0" }.take(24)
            val safeHostColor = hostColor.name
            val safeFen = startFen.ifBlank { com.example.chess.engine.ChessBoard.STANDARD_FEN }.take(200)
            val safeTime = initialTimeMs.coerceIn(0L, 86_400_000L)

            val payload = linkedMapOf<String, Any>(
                "roomCode" to roomCode,
                "hostUid" to uid,
                "hostName" to cleanHostName,
                "hostRating" to safeRating,
                "guestUid" to "",
                "guestName" to "",
                "guestRating" to 0L,
                "memberUids" to listOf(uid),
                "openLobby" to true,
                "status" to "waiting",
                "variant" to safeVariant,
                "chess960Position" to safePos,
                "timeControlLabel" to safeTc,
                "hostColor" to safeHostColor,
                "turnColor" to "WHITE",
                "startFen" to safeFen,
                "currentFen" to safeFen,
                "movesUciCsv" to "",
                "movesSanCsv" to "",
                "whiteTimeMs" to safeTime,
                "blackTimeMs" to safeTime,
                "result" to "IN_PROGRESS",
                "termination" to "",
                "winnerUid" to "",
                "lastMoveByUid" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("online_rooms").document(roomCode).set(payload).await()
            Result.success(
                OnlineMatchRoom(
                    docId = roomCode,
                    roomCode = roomCode,
                    hostUid = uid,
                    hostName = cleanHostName,
                    hostRating = safeRating,
                    memberUids = listOf(uid),
                    openLobby = true,
                    status = "waiting",
                    variant = safeVariant,
                    chess960Position = safePos,
                    timeControlLabel = safeTc,
                    hostColor = safeHostColor,
                    turnColor = "WHITE",
                    startFen = safeFen,
                    currentFen = safeFen,
                    whiteTimeMs = safeTime,
                    blackTimeMs = safeTime
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinOnlineRoom(
        userId: String,
        rawRoomCode: String,
        guestName: String,
        guestRating: Int
    ): Result<OnlineMatchRoom> {
        val cleanCode = sanitizeDocId(rawRoomCode.trim().uppercase())
        if (cleanCode.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character room code."))
        }
        val path = "online_rooms/$cleanCode"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing room join." }
            val ref = db.collection("online_rooms").document(cleanCode)
            val snap = ref.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Room \"$cleanCode\" was not found."))
            }
            val room = snap.toObject(OnlineMatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Could not parse room \"$cleanCode\"."))

            if (room.hostUid == uid || uid in room.memberUids) {
                return Result.success(room.copy(docId = cleanCode))
            }
            if (room.status != "waiting" || room.guestUid.isNotBlank()) {
                return Result.failure(IllegalStateException("Room \"$cleanCode\" is already active or finished."))
            }

            val cleanGuestName = guestName.trim().ifBlank { "Challenger" }.take(40)
            val safeGuestRating = guestRating.coerceIn(400, 3500).toLong()
            val updatedMembers = listOf(room.hostUid, uid)

            ref.update(
                mapOf(
                    "guestUid" to uid,
                    "guestName" to cleanGuestName,
                    "guestRating" to safeGuestRating,
                    "memberUids" to updatedMembers,
                    "status" to "active",
                    "openLobby" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                room.copy(
                    docId = cleanCode,
                    guestUid = uid,
                    guestName = cleanGuestName,
                    guestRating = safeGuestRating,
                    memberUids = updatedMembers,
                    status = "active",
                    openLobby = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitOnlineMove(
        userId: String,
        roomId: String,
        nextFen: String,
        movesUciCsv: String,
        movesSanCsv: String,
        nextTurnColor: String,
        whiteTimeMs: Long,
        blackTimeMs: Long,
        result: GameResult,
        termination: String,
        winnerUid: String
    ): Result<Unit> {
        val cleanId = sanitizeDocId(roomId)
        val path = "online_rooms/$cleanId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing move write." }
            val nextStatus = if (result == GameResult.IN_PROGRESS) "active" else "finished"
            db.collection("online_rooms").document(cleanId).update(
                mapOf(
                    "currentFen" to nextFen.take(200),
                    "movesUciCsv" to movesUciCsv.take(8000),
                    "movesSanCsv" to movesSanCsv.take(8000),
                    "turnColor" to if (nextTurnColor == "BLACK") "BLACK" else "WHITE",
                    "whiteTimeMs" to whiteTimeMs.coerceIn(0L, 86_400_000L),
                    "blackTimeMs" to blackTimeMs.coerceIn(0L, 86_400_000L),
                    "lastMoveByUid" to uid,
                    "status" to nextStatus,
                    "result" to result.name,
                    "termination" to termination.take(80),
                    "winnerUid" to winnerUid.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun finishOnlineRoom(
        userId: String,
        roomId: String,
        result: GameResult,
        termination: String,
        winnerUid: String
    ): Result<Unit> {
        val cleanId = sanitizeDocId(roomId)
        val path = "online_rooms/$cleanId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing room finish." }
            db.collection("online_rooms").document(cleanId).update(
                mapOf(
                    "status" to "finished",
                    "openLobby" to false,
                    "result" to result.name,
                    "termination" to termination.take(80),
                    "winnerUid" to winnerUid.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelWaitingRoom(userId: String, roomId: String): Result<Unit> {
        val cleanId = sanitizeDocId(roomId)
        val path = "online_rooms/$cleanId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing room delete." }
            db.collection("online_rooms").document(cleanId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Cloud Tournaments ---

    suspend fun syncCloudTournament(
        userId: String,
        ownerName: String,
        tournament: TournamentEntity,
        participants: List<TournamentParticipantEntity>,
        listedPublic: Boolean = true
    ): Result<Unit> {
        val docId = "tourn_${userId.take(12)}_${tournament.id.coerceAtLeast(1L)}"
        val path = "cloud_tournaments/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing tournament sync." }
            val ref = db.collection("cloud_tournaments").document(docId)
            val snap = ref.get().await()
            if (snap.exists()) {
                val existingStatus = snap.getString("status")
                if (existingStatus != "COMPLETED") {
                    ref.update(
                        CloudTournament.toFirestoreFields(
                            uid = uid,
                            ownerName = ownerName,
                            tournament = tournament,
                            participants = participants,
                            listedPublic = listedPublic,
                            includeCreatedAt = false
                        )
                    ).await()
                }
            } else {
                ref.set(
                    CloudTournament.toFirestoreFields(
                        uid = uid,
                        ownerName = ownerName,
                        tournament = tournament,
                        participants = participants,
                        listedPublic = listedPublic,
                        includeCreatedAt = true
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        return "GM$suffix"
    }

    private fun sanitizeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(128).ifBlank { "invalid_id" }
}
