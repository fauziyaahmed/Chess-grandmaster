package com.example.data.cloud

import android.util.Log
import androidx.annotation.Keep
import com.example.chess.engine.ChessBoard
import com.example.chess.engine.GameResult
import com.example.chess.engine.GameVariant
import com.example.chess.engine.TimeControlCategory
import com.example.data.local.MatchHistoryEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.TournamentEntity
import com.example.data.local.TournamentParticipantEntity
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class UserCloudProfile(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val username: String = "GrandmasterPlayer",
    val countryCode: String = "US",
    val bio: String = "Tactical strategist & Chess960 competitor",
    val avatarColorIndex: Long = 0L,
    val xp: Long = 120L,
    val dailyLoginStreak: Long = 1L,
    val lastDailyClaimEpochDay: Long = 0L,
    val totalPlayTimeSeconds: Long = 0L,
    val currentWinStreak: Long = 0L,
    val longestWinStreak: Long = 0L,
    val bulletRating: Long = 1200L,
    val bulletPeak: Long = 1200L,
    val bulletWins: Long = 0L,
    val bulletLosses: Long = 0L,
    val bulletDraws: Long = 0L,
    val blitzRating: Long = 1200L,
    val blitzPeak: Long = 1200L,
    val blitzWins: Long = 0L,
    val blitzLosses: Long = 0L,
    val blitzDraws: Long = 0L,
    val rapidRating: Long = 1200L,
    val rapidPeak: Long = 1200L,
    val rapidWins: Long = 0L,
    val rapidLosses: Long = 0L,
    val rapidDraws: Long = 0L,
    val classicalRating: Long = 1200L,
    val classicalPeak: Long = 1200L,
    val classicalWins: Long = 0L,
    val classicalLosses: Long = 0L,
    val classicalDraws: Long = 0L,
    val fischerRating: Long = 1200L,
    val fischerPeak: Long = 1200L,
    val fischerWins: Long = 0L,
    val fischerLosses: Long = 0L,
    val fischerDraws: Long = 0L,
    val puzzleRating: Long = 1200L,
    val puzzlePeak: Long = 1200L,
    val puzzlesSolved: Long = 0L,
    val puzzlesAttempted: Long = 0L,
    val puzzleStreak: Long = 0L,
    val bestPuzzleStreak: Long = 0L,
    val tournamentsPlayed: Long = 0L,
    val tournamentWins: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(existingLocalId: Int = 1): PlayerProfileEntity = PlayerProfileEntity(
        id = existingLocalId,
        username = username.ifBlank { "GrandmasterPlayer" }.take(28),
        countryCode = countryCode.ifBlank { "US" }.take(2),
        bio = bio.take(160),
        avatarColorIndex = avatarColorIndex.toInt().coerceIn(0, 20),
        xp = xp.toInt().coerceAtLeast(0),
        dailyLoginStreak = dailyLoginStreak.toInt().coerceAtLeast(0),
        lastDailyClaimEpochDay = lastDailyClaimEpochDay.coerceAtLeast(0L),
        totalPlayTimeSeconds = totalPlayTimeSeconds.coerceAtLeast(0L),
        currentWinStreak = currentWinStreak.toInt().coerceAtLeast(0),
        longestWinStreak = longestWinStreak.toInt().coerceAtLeast(0),
        bulletRating = bulletRating.toInt().coerceIn(400, 3500),
        bulletPeak = bulletPeak.toInt().coerceIn(400, 3500),
        bulletWins = bulletWins.toInt().coerceAtLeast(0),
        bulletLosses = bulletLosses.toInt().coerceAtLeast(0),
        bulletDraws = bulletDraws.toInt().coerceAtLeast(0),
        blitzRating = blitzRating.toInt().coerceIn(400, 3500),
        blitzPeak = blitzPeak.toInt().coerceIn(400, 3500),
        blitzWins = blitzWins.toInt().coerceAtLeast(0),
        blitzLosses = blitzLosses.toInt().coerceAtLeast(0),
        blitzDraws = blitzDraws.toInt().coerceAtLeast(0),
        rapidRating = rapidRating.toInt().coerceIn(400, 3500),
        rapidPeak = rapidPeak.toInt().coerceIn(400, 3500),
        rapidWins = rapidWins.toInt().coerceAtLeast(0),
        rapidLosses = rapidLosses.toInt().coerceAtLeast(0),
        rapidDraws = rapidDraws.toInt().coerceAtLeast(0),
        classicalRating = classicalRating.toInt().coerceIn(400, 3500),
        classicalPeak = classicalPeak.toInt().coerceIn(400, 3500),
        classicalWins = classicalWins.toInt().coerceAtLeast(0),
        classicalLosses = classicalLosses.toInt().coerceAtLeast(0),
        classicalDraws = classicalDraws.toInt().coerceAtLeast(0),
        fischerRating = fischerRating.toInt().coerceIn(400, 3500),
        fischerPeak = fischerPeak.toInt().coerceIn(400, 3500),
        fischerWins = fischerWins.toInt().coerceAtLeast(0),
        fischerLosses = fischerLosses.toInt().coerceAtLeast(0),
        fischerDraws = fischerDraws.toInt().coerceAtLeast(0),
        puzzleRating = puzzleRating.toInt().coerceIn(400, 3500),
        puzzlePeak = puzzlePeak.toInt().coerceIn(400, 3500),
        puzzlesSolved = puzzlesSolved.toInt().coerceAtLeast(0),
        puzzlesAttempted = puzzlesAttempted.toInt().coerceAtLeast(0),
        puzzleStreak = puzzleStreak.toInt().coerceAtLeast(0),
        bestPuzzleStreak = bestPuzzleStreak.toInt().coerceAtLeast(0),
        tournamentsPlayed = tournamentsPlayed.toInt().coerceAtLeast(0),
        tournamentWins = tournamentWins.toInt().coerceAtLeast(0)
    )

    companion object {
        fun toFirestoreFields(
            uid: String,
            entity: PlayerProfileEntity,
            includeCreatedAt: Boolean
        ): Map<String, Any> {
            val cleanName = entity.username.trim().ifBlank { "GrandmasterPlayer" }
                .let { if (it.length < 2) "Player_$it" else it }.take(30)
            val cleanCountry = entity.countryCode.trim().uppercase().let {
                if (it.length >= 2) it.take(4) else "US"
            }
            val map = linkedMapOf<String, Any>(
                "username" to cleanName,
                "countryCode" to cleanCountry,
                "bio" to entity.bio.take(200),
                "avatarColorIndex" to entity.avatarColorIndex.coerceIn(0, 30).toLong(),
                "xp" to entity.xp.coerceAtLeast(0).toLong(),
                "dailyLoginStreak" to entity.dailyLoginStreak.coerceAtLeast(0).toLong(),
                "lastDailyClaimEpochDay" to entity.lastDailyClaimEpochDay.coerceAtLeast(0L),
                "totalPlayTimeSeconds" to entity.totalPlayTimeSeconds.coerceAtLeast(0L),
                "currentWinStreak" to entity.currentWinStreak.coerceAtLeast(0).toLong(),
                "longestWinStreak" to entity.longestWinStreak.coerceAtLeast(0).toLong(),
                "bulletRating" to entity.bulletRating.coerceIn(400, 3500).toLong(),
                "bulletPeak" to entity.bulletPeak.coerceIn(400, 3500).toLong(),
                "bulletWins" to entity.bulletWins.coerceAtLeast(0).toLong(),
                "bulletLosses" to entity.bulletLosses.coerceAtLeast(0).toLong(),
                "bulletDraws" to entity.bulletDraws.coerceAtLeast(0).toLong(),
                "blitzRating" to entity.blitzRating.coerceIn(400, 3500).toLong(),
                "blitzPeak" to entity.blitzPeak.coerceIn(400, 3500).toLong(),
                "blitzWins" to entity.blitzWins.coerceAtLeast(0).toLong(),
                "blitzLosses" to entity.blitzLosses.coerceAtLeast(0).toLong(),
                "blitzDraws" to entity.blitzDraws.coerceAtLeast(0).toLong(),
                "rapidRating" to entity.rapidRating.coerceIn(400, 3500).toLong(),
                "rapidPeak" to entity.rapidPeak.coerceIn(400, 3500).toLong(),
                "rapidWins" to entity.rapidWins.coerceAtLeast(0).toLong(),
                "rapidLosses" to entity.rapidLosses.coerceAtLeast(0).toLong(),
                "rapidDraws" to entity.rapidDraws.coerceAtLeast(0).toLong(),
                "classicalRating" to entity.classicalRating.coerceIn(400, 3500).toLong(),
                "classicalPeak" to entity.classicalPeak.coerceIn(400, 3500).toLong(),
                "classicalWins" to entity.classicalWins.coerceAtLeast(0).toLong(),
                "classicalLosses" to entity.classicalLosses.coerceAtLeast(0).toLong(),
                "classicalDraws" to entity.classicalDraws.coerceAtLeast(0).toLong(),
                "fischerRating" to entity.fischerRating.coerceIn(400, 3500).toLong(),
                "fischerPeak" to entity.fischerPeak.coerceIn(400, 3500).toLong(),
                "fischerWins" to entity.fischerWins.coerceAtLeast(0).toLong(),
                "fischerLosses" to entity.fischerLosses.coerceAtLeast(0).toLong(),
                "fischerDraws" to entity.fischerDraws.coerceAtLeast(0).toLong(),
                "puzzleRating" to entity.puzzleRating.coerceIn(400, 3500).toLong(),
                "puzzlePeak" to entity.puzzlePeak.coerceIn(400, 3500).toLong(),
                "puzzlesSolved" to entity.puzzlesSolved.coerceAtLeast(0).toLong(),
                "puzzlesAttempted" to entity.puzzlesAttempted.coerceAtLeast(0).toLong(),
                "puzzleStreak" to entity.puzzleStreak.coerceAtLeast(0).toLong(),
                "bestPuzzleStreak" to entity.bestPuzzleStreak.coerceAtLeast(0).toLong(),
                "tournamentsPlayed" to entity.tournamentsPlayed.coerceAtLeast(0).toLong(),
                "tournamentWins" to entity.tournamentWins.coerceAtLeast(0).toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (includeCreatedAt) {
                map["uid"] = uid
                map["createdAt"] = FieldValue.serverTimestamp()
            }
            return map
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CloudMatchRecord(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val localMatchId: Long = 0L,
    val whiteName: String = "White",
    val blackName: String = "Black",
    val whiteRatingBefore: Long = 1200L,
    val whiteRatingAfter: Long = 1200L,
    val blackRatingBefore: Long = 1200L,
    val blackRatingAfter: Long = 1200L,
    val playerSide: String = "WHITE",
    val variant: String = "STANDARD",
    val category: String = "RAPID",
    val timeControlLabel: String = "10+0",
    val chess960Position: Long = 518L,
    val result: String = "IN_PROGRESS",
    val termination: String = "",
    val openingEco: String = "A00",
    val openingName: String = "",
    val movesSanCsv: String = "",
    val startFen: String = ChessBoard.STANDARD_FEN,
    val finalFen: String = ChessBoard.STANDARD_FEN,
    val moveCount: Long = 0L,
    val durationSeconds: Long = 0L,
    val accuracyPercent: Double = 0.0,
    val pgnText: String = "",
    val timestampMs: Long = 0L,
    val favourite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): MatchHistoryEntity = MatchHistoryEntity(
        id = localMatchId,
        whiteName = whiteName,
        blackName = blackName,
        whiteRatingBefore = whiteRatingBefore.toInt().coerceIn(400, 3500),
        whiteRatingAfter = whiteRatingAfter.toInt().coerceIn(400, 3500),
        blackRatingBefore = blackRatingBefore.toInt().coerceIn(400, 3500),
        blackRatingAfter = blackRatingAfter.toInt().coerceIn(400, 3500),
        playerSide = if (playerSide in listOf("WHITE", "BLACK", "BOTH")) playerSide else "WHITE",
        variant = enumValues<GameVariant>().firstOrNull { it.name == variant }?.name ?: GameVariant.STANDARD.name,
        category = enumValues<TimeControlCategory>().firstOrNull { it.name == category }?.name ?: TimeControlCategory.RAPID.name,
        timeControlLabel = timeControlLabel.ifBlank { "10+0" },
        chess960Position = chess960Position.toInt().coerceIn(0, 959),
        result = enumValues<GameResult>().firstOrNull { it.name == result }?.name ?: GameResult.IN_PROGRESS.name,
        termination = termination,
        openingEco = openingEco,
        openingName = openingName,
        movesSanCsv = movesSanCsv,
        startFen = startFen.ifBlank { ChessBoard.STANDARD_FEN },
        finalFen = finalFen.ifBlank { ChessBoard.STANDARD_FEN },
        moveCount = moveCount.toInt().coerceAtLeast(0),
        durationSeconds = durationSeconds.coerceAtLeast(0L),
        accuracyPercent = accuracyPercent.coerceIn(0.0, 100.0),
        pgnText = pgnText,
        timestampMs = timestampMs,
        isFavourite = favourite
    )

    companion object {
        fun toFirestoreFields(
            uid: String,
            match: MatchHistoryEntity,
            includeCreatedAt: Boolean
        ): Map<String, Any> {
            val safeSide = if (match.playerSide in listOf("WHITE", "BLACK", "BOTH")) match.playerSide else "WHITE"
            val safeVariant = enumValues<GameVariant>().firstOrNull { it.name == match.variant }?.name ?: "STANDARD"
            val safeCat = enumValues<TimeControlCategory>().firstOrNull { it.name == match.category }?.name ?: "RAPID"
            val safeResult = enumValues<GameResult>().firstOrNull { it.name == match.result }?.name ?: "IN_PROGRESS"
            val map = linkedMapOf<String, Any>(
                "localMatchId" to match.id.coerceIn(0L, 1_000_000_000L),
                "whiteName" to match.whiteName.ifBlank { "White" }.take(60),
                "blackName" to match.blackName.ifBlank { "Black" }.take(60),
                "whiteRatingBefore" to match.whiteRatingBefore.coerceIn(400, 3500).toLong(),
                "whiteRatingAfter" to match.whiteRatingAfter.coerceIn(400, 3500).toLong(),
                "blackRatingBefore" to match.blackRatingBefore.coerceIn(400, 3500).toLong(),
                "blackRatingAfter" to match.blackRatingAfter.coerceIn(400, 3500).toLong(),
                "playerSide" to safeSide,
                "variant" to safeVariant,
                "category" to safeCat,
                "timeControlLabel" to match.timeControlLabel.ifBlank { "10+0" }.take(24),
                "chess960Position" to match.chess960Position.coerceIn(0, 959).toLong(),
                "result" to safeResult,
                "termination" to match.termination.take(80),
                "openingEco" to match.openingEco.take(12),
                "openingName" to match.openingName.take(100),
                "movesSanCsv" to match.movesSanCsv.take(8000),
                "startFen" to match.startFen.let { if (it.length >= 10) it else ChessBoard.STANDARD_FEN }.take(200),
                "finalFen" to match.finalFen.let { if (it.length >= 10) it else ChessBoard.STANDARD_FEN }.take(200),
                "moveCount" to match.moveCount.coerceIn(0, 2000).toLong(),
                "durationSeconds" to match.durationSeconds.coerceIn(0L, 1_000_000L),
                "accuracyPercent" to match.accuracyPercent.coerceIn(0.0, 100.0),
                "pgnText" to match.pgnText.take(16000),
                "timestampMs" to match.timestampMs.coerceIn(0L, 9_999_999_999_999L),
                "favourite" to match.isFavourite,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (includeCreatedAt) {
                map["userId"] = uid
                map["createdAt"] = FieldValue.serverTimestamp()
            }
            return map
        }
    }
}

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val username: String = "GrandmasterPlayer",
    val countryCode: String = "US",
    val bulletRating: Long = 1200L,
    val blitzRating: Long = 1200L,
    val rapidRating: Long = 1200L,
    val classicalRating: Long = 1200L,
    val fischerRating: Long = 1200L,
    val puzzleRating: Long = 1200L,
    val totalWins: Long = 0L,
    val totalMatches: Long = 0L,
    val listed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        fun toFirestoreFields(
            uid: String,
            entity: PlayerProfileEntity,
            listed: Boolean,
            includeCreatedAt: Boolean
        ): Map<String, Any> {
            val cleanName = entity.username.trim().ifBlank { "GrandmasterPlayer" }
                .let { if (it.length < 2) "Player_$it" else it }.take(30)
            val cleanCountry = entity.countryCode.trim().uppercase().let {
                if (it.length >= 2) it.take(4) else "US"
            }
            val map = linkedMapOf<String, Any>(
                "username" to cleanName,
                "countryCode" to cleanCountry,
                "bulletRating" to entity.bulletRating.coerceIn(400, 3500).toLong(),
                "blitzRating" to entity.blitzRating.coerceIn(400, 3500).toLong(),
                "rapidRating" to entity.rapidRating.coerceIn(400, 3500).toLong(),
                "classicalRating" to entity.classicalRating.coerceIn(400, 3500).toLong(),
                "fischerRating" to entity.fischerRating.coerceIn(400, 3500).toLong(),
                "puzzleRating" to entity.puzzleRating.coerceIn(400, 3500).toLong(),
                "totalWins" to entity.totalWins.coerceAtLeast(0).toLong(),
                "totalMatches" to entity.totalMatches.coerceAtLeast(0).toLong(),
                "listed" to listed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (includeCreatedAt) {
                map["uid"] = uid
                map["createdAt"] = FieldValue.serverTimestamp()
            }
            return map
        }
    }
}

@Keep
@IgnoreExtraProperties
data class OnlineMatchRoom(
    @DocumentId val docId: String = "",
    val roomCode: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val hostRating: Long = 1200L,
    val guestUid: String = "",
    val guestName: String = "",
    val guestRating: Long = 0L,
    val memberUids: List<String> = emptyList(),
    val openLobby: Boolean = true,
    val status: String = "waiting", // "waiting", "active", "finished"
    val variant: String = "STANDARD",
    val chess960Position: Long = 518L,
    val timeControlLabel: String = "10+0",
    val hostColor: String = "WHITE",
    val turnColor: String = "WHITE",
    val startFen: String = ChessBoard.STANDARD_FEN,
    val currentFen: String = ChessBoard.STANDARD_FEN,
    val movesUciCsv: String = "",
    val movesSanCsv: String = "",
    val whiteTimeMs: Long = 600_000L,
    val blackTimeMs: Long = 600_000L,
    val result: String = "IN_PROGRESS",
    val termination: String = "",
    val winnerUid: String = "",
    val lastMoveByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val safeRoomId: String get() = docId.ifBlank { roomCode }
}

@Keep
@IgnoreExtraProperties
data class CloudTournament(
    @DocumentId val docId: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val title: String = "",
    val systemType: String = "SWISS",
    val variant: String = "STANDARD",
    val timeControlLabel: String = "10+0",
    val maxRounds: Long = 5L,
    val currentRound: Long = 0L,
    val status: String = "UPCOMING",
    val scoringMode: String = "CLASSIC",
    val playerCount: Long = 8L,
    val scheduleText: String = "",
    val prizeText: String = "",
    val listedPublic: Boolean = true,
    val topStandings: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        fun toFirestoreFields(
            uid: String,
            ownerName: String,
            tournament: TournamentEntity,
            participants: List<TournamentParticipantEntity>,
            listedPublic: Boolean,
            includeCreatedAt: Boolean
        ): Map<String, Any> {
            val safeSystem = if (tournament.systemType in listOf("SWISS", "ARENA", "ROUND_ROBIN", "WIN_ADVANCE")) {
                tournament.systemType
            } else "SWISS"
            val safeVariant = if (tournament.variant == GameVariant.FISCHER960.name) "FISCHER960" else "STANDARD"
            val safeStatus = if (tournament.status in listOf("UPCOMING", "ACTIVE", "COMPLETED")) {
                tournament.status
            } else "ACTIVE"
            val safeScoring = if (tournament.scoringMode == "WIN_ADVANCE") "WIN_ADVANCE" else "CLASSIC"
            val standings = participants.sortedWith(
                compareByDescending<TournamentParticipantEntity> { it.pointsTimesTwo }
                    .thenByDescending { it.wins }
                    .thenByDescending { it.rating }
            ).take(16).mapIndexed { idx, p ->
                val pts = if (safeScoring == "WIN_ADVANCE") "${p.wins * 3 + p.draws} pts" else "${p.pointsTimesTwo / 2.0} pts"
                "${idx + 1}. ${p.playerName} ($pts)"
            }
            val map = linkedMapOf<String, Any>(
                "currentRound" to tournament.currentRound.coerceIn(0, 12).toLong(),
                "status" to safeStatus,
                "scheduleText" to tournament.scheduleText.take(120),
                "topStandings" to standings,
                "listedPublic" to listedPublic,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (includeCreatedAt) {
                map["ownerUid"] = uid
                map["ownerName"] = ownerName.trim().ifBlank { "Organizer" }.take(40)
                map["title"] = tournament.title.trim().let { if (it.length < 2) "Grandmaster Open" else it }.take(80)
                map["systemType"] = safeSystem
                map["variant"] = safeVariant
                map["timeControlLabel"] = tournament.timeControlLabel.ifBlank { "10+0" }.take(24)
                map["maxRounds"] = tournament.maxRounds.coerceIn(2, 12).toLong()
                map["scoringMode"] = safeScoring
                map["playerCount"] = tournament.playerCount.coerceIn(2, 64).toLong()
                map["prizeText"] = tournament.prizeText.take(120)
                map["createdAt"] = FieldValue.serverTimestamp()
            }
            return map
        }
    }
}
