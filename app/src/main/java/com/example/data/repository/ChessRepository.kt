package com.example.data.repository

import com.example.chess.engine.Chess960
import com.example.chess.engine.ChessBoard
import com.example.chess.engine.GameResult
import com.example.chess.engine.GameVariant
import com.example.chess.engine.PieceColor
import com.example.chess.engine.PuzzleDifficulty
import com.example.chess.engine.TimeControl
import com.example.chess.engine.TimeControlCategory
import com.example.data.AchievementItem
import com.example.data.RatingCalculator
import com.example.data.local.AnnouncementEntity
import com.example.data.local.ChessDao
import com.example.data.local.ClubMemberEntity
import com.example.data.local.MatchHistoryEntity
import com.example.data.local.ModerationReportEntity
import com.example.data.local.OngoingGameEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.PuzzleAttemptEntity
import com.example.data.local.RatingSnapshotEntity
import com.example.data.local.TournamentEntity
import com.example.data.local.TournamentMatchEntity
import com.example.data.local.TournamentParticipantEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import kotlin.math.roundToInt

class ChessRepository(private val dao: ChessDao) {

    val profileFlow: Flow<PlayerProfileEntity?> = dao.observeProfile()
    val allMatchesFlow: Flow<List<MatchHistoryEntity>> = dao.observeAllMatches()
    val fischerMatchesFlow: Flow<List<MatchHistoryEntity>> = dao.observeFischerMatches()
    val favouriteMatchesFlow: Flow<List<MatchHistoryEntity>> = dao.observeFavouriteMatches()
    val ratingSnapshotsFlow: Flow<List<RatingSnapshotEntity>> = dao.observeRatingSnapshots()
    val puzzleAttemptsFlow: Flow<List<PuzzleAttemptEntity>> = dao.observePuzzleAttempts()
    val tournamentsFlow: Flow<List<TournamentEntity>> = dao.observeTournaments()
    val clubMembersFlow: Flow<List<ClubMemberEntity>> = dao.observeClubMembers()
    val reportsFlow: Flow<List<ModerationReportEntity>> = dao.observeReports()
    val announcementsFlow: Flow<List<AnnouncementEntity>> = dao.observeAnnouncements()

    suspend fun setMatchFavourite(matchId: Long, isFavourite: Boolean) {
        dao.updateMatchFavourite(matchId, isFavourite)
    }

    fun observeTournamentParticipants(tournamentId: Long): Flow<List<TournamentParticipantEntity>> =
        dao.observeTournamentParticipants(tournamentId)

    fun observeTournamentMatches(tournamentId: Long): Flow<List<TournamentMatchEntity>> =
        dao.observeTournamentMatches(tournamentId)

    suspend fun getMatchById(matchId: Long): MatchHistoryEntity? = dao.getMatchById(matchId)

    suspend fun getOngoingGameOnce(): OngoingGameEntity? = dao.getOngoingGameOnce()

    suspend fun saveOngoingGame(game: OngoingGameEntity) = dao.upsertOngoingGame(game)

    suspend fun clearOngoingGame() = dao.clearOngoingGame()

    suspend fun getProfileOnce(): PlayerProfileEntity? = dao.getProfileOnce()

    suspend fun getTournamentParticipantsOnce(tournamentId: Long): List<TournamentParticipantEntity> =
        dao.getTournamentParticipantsOnce(tournamentId)

    suspend fun applyCloudProfileSnapshot(cloudProfile: PlayerProfileEntity) {
        dao.upsertProfile(cloudProfile.copy(id = 1))
    }

    suspend fun mergeCloudMatches(cloudMatches: List<MatchHistoryEntity>) {
        if (cloudMatches.isEmpty()) return
        val existingTimestamps = dao.observeAllMatches().first().map { it.timestampMs }.toHashSet()
        for (m in cloudMatches) {
            val byId = if (m.id > 0L) dao.getMatchById(m.id) else null
            if (byId == null && m.timestampMs !in existingTimestamps) {
                dao.insertMatch(m.copy(id = if (m.id > 0L) m.id else 0L))
                existingTimestamps.add(m.timestampMs)
            }
        }
    }

    suspend fun ensureSeeded() {
        val existing = dao.getProfileOnce()
        if (existing == null) {
            dao.upsertProfile(PlayerProfileEntity())
            val now = System.currentTimeMillis()
            listOf("BULLET", "BLITZ", "RAPID", "CLASSICAL", "FISCHER960", "PUZZLE").forEach { fmt ->
                dao.insertRatingSnapshot(RatingSnapshotEntity(formatKey = fmt, rating = 1200, timestampMs = now))
            }
        }
        val members = dao.observeClubMembers().first()
        if (members.isEmpty()) {
            dao.insertClubMembers(defaultClubRoster())
        }
        val tournaments = dao.observeTournaments().first()
        if (tournaments.isEmpty()) {
            seedDefaultTournaments()
        }
        val announcements = dao.observeAnnouncements().first()
        if (announcements.isEmpty()) {
            dao.insertAnnouncement(
                AnnouncementEntity(
                    title = "Grandmaster Autumn Swiss & Chess960 Championship",
                    body = "Welcome to Grandmaster! Compete in Standard & Fischer Random (Chess960) tournaments, solve daily tactical puzzles, and analyze every match with our deep alpha-beta engine.",
                    priority = "HIGH"
                )
            )
            dao.insertAnnouncement(
                AnnouncementEntity(
                    title = "Cloud Firestore Server & 1v1 Multiplayer Live",
                    body = "Your ratings, match archive, favourites, global leaderboard, tournaments, and real-time 1v1 multiplayer rooms sync securely with Cloud Firestore.",
                    priority = "NORMAL"
                )
            )
        }
    }

    suspend fun updateProfileDetails(username: String, countryCode: String, bio: String) {
        val cur = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(
            cur.copy(
                username = username.trim().ifBlank { cur.username }.take(28),
                countryCode = countryCode.uppercase().take(2),
                bio = bio.trim().take(160)
            )
        )
    }

    suspend fun adjustPlayerFormatRating(formatKey: String, delta: Int): Int {
        val cur = dao.getProfileOnce() ?: PlayerProfileEntity()
        val key = formatKey.uppercase()
        val currentRating = when (key) {
            "BULLET" -> cur.bulletRating
            "BLITZ" -> cur.blitzRating
            "RAPID" -> cur.rapidRating
            "CLASSICAL" -> cur.classicalRating
            "PUZZLE" -> cur.puzzleRating
            else -> cur.fischerRating
        }
        val newRating = (currentRating + delta).coerceIn(800, 2600)
        val updated = when (key) {
            "BULLET" -> cur.copy(bulletRating = newRating, bulletPeak = maxOf(cur.bulletPeak, newRating))
            "BLITZ" -> cur.copy(blitzRating = newRating, blitzPeak = maxOf(cur.blitzPeak, newRating))
            "RAPID" -> cur.copy(rapidRating = newRating, rapidPeak = maxOf(cur.rapidPeak, newRating))
            "CLASSICAL" -> cur.copy(classicalRating = newRating, classicalPeak = maxOf(cur.classicalPeak, newRating))
            "PUZZLE" -> cur.copy(puzzleRating = newRating, puzzlePeak = maxOf(cur.puzzlePeak, newRating))
            else -> cur.copy(fischerRating = newRating, fischerPeak = maxOf(cur.fischerPeak, newRating))
        }
        dao.upsertProfile(updated)
        dao.insertRatingSnapshot(RatingSnapshotEntity(formatKey = key, rating = newRating))
        return newRating
    }

    suspend fun claimDailyLoginReward(): Int? {
        val cur = dao.getProfileOnce() ?: return null
        val todayEpoch = LocalDate.now().toEpochDay()
        if (cur.lastDailyClaimEpochDay == todayEpoch) return null
        val newStreak = if (cur.lastDailyClaimEpochDay == todayEpoch - 1L) cur.dailyLoginStreak + 1 else 1
        val rewardXp = 50 + (newStreak.coerceAtMost(7) * 15)
        dao.upsertProfile(
            cur.copy(
                xp = cur.xp + rewardXp,
                dailyLoginStreak = newStreak,
                lastDailyClaimEpochDay = todayEpoch
            )
        )
        return rewardXp
    }

    /**
     * Records a completed game, updates exact ratings & streaks, and returns the saved MatchHistoryEntity ID.
     */
    suspend fun recordCompletedMatch(
        whiteName: String,
        blackName: String,
        opponentRating: Int,
        playerSide: PieceColor?, // null = Pass & Play (both local)
        variant: GameVariant,
        category: TimeControlCategory,
        timeControlLabel: String,
        chess960Position: Int,
        result: GameResult,
        termination: String,
        openingEco: String,
        openingName: String,
        movesSan: List<String>,
        startFen: String,
        finalFen: String,
        durationSeconds: Long,
        accuracyPercent: Double,
        pgnText: String,
        isRated: Boolean = true,
        existingMatchId: Long? = null
    ): Long {
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val formatKey = if (variant == GameVariant.FISCHER960) "FISCHER960" else category.name

        val currentRating = when (formatKey) {
            "BULLET" -> profile.bulletRating
            "BLITZ" -> profile.blitzRating
            "RAPID" -> profile.rapidRating
            "CLASSICAL" -> profile.classicalRating
            else -> profile.fischerRating
        }
        val formatGames = when (formatKey) {
            "BULLET" -> profile.bulletWins + profile.bulletLosses + profile.bulletDraws
            "BLITZ" -> profile.blitzWins + profile.blitzLosses + profile.blitzDraws
            "RAPID" -> profile.rapidWins + profile.rapidLosses + profile.rapidDraws
            "CLASSICAL" -> profile.classicalWins + profile.classicalLosses + profile.classicalDraws
            else -> profile.fischerWins + profile.fischerLosses + profile.fischerDraws
        }

        val playerScore = when {
            result == GameResult.IN_PROGRESS -> null
            playerSide == null -> null
            result == GameResult.DRAW -> 0.5
            result == GameResult.WHITE_WIN && playerSide == PieceColor.WHITE -> 1.0
            result == GameResult.BLACK_WIN && playerSide == PieceColor.BLACK -> 1.0
            else -> 0.0
        }

        val newRating = if (isRated && playerScore != null) {
            RatingCalculator.calculateNewRating(currentRating, opponentRating, playerScore, formatGames)
        } else {
            currentRating
        }

        val whiteBefore = if (playerSide == PieceColor.WHITE) currentRating else opponentRating
        val whiteAfter = if (playerSide == PieceColor.WHITE) newRating else opponentRating
        val blackBefore = if (playerSide == PieceColor.BLACK) currentRating else opponentRating
        val blackAfter = if (playerSide == PieceColor.BLACK) newRating else opponentRating

        val preserveFav = if (existingMatchId != null && existingMatchId > 0L) {
            dao.getMatchById(existingMatchId)?.isFavourite ?: false
        } else false

        val insertedId = dao.insertMatch(
            MatchHistoryEntity(
                id = existingMatchId ?: 0L,
                whiteName = whiteName,
                blackName = blackName,
                whiteRatingBefore = whiteBefore,
                whiteRatingAfter = whiteAfter,
                blackRatingBefore = blackBefore,
                blackRatingAfter = blackAfter,
                playerSide = playerSide?.name ?: "BOTH",
                variant = variant.name,
                category = category.name,
                timeControlLabel = timeControlLabel,
                chess960Position = chess960Position,
                result = result.name,
                termination = termination,
                openingEco = openingEco,
                openingName = openingName,
                movesSanCsv = movesSan.joinToString("|"),
                startFen = startFen,
                finalFen = finalFen,
                moveCount = (movesSan.size + 1) / 2,
                durationSeconds = durationSeconds,
                accuracyPercent = accuracyPercent,
                pgnText = pgnText,
                isFavourite = preserveFav
            )
        )
        val matchId = if (existingMatchId != null && existingMatchId > 0L) existingMatchId else insertedId

        if (playerSide != null && playerScore != null) {
            val isWin = playerScore == 1.0
            val isLoss = playerScore == 0.0
            val isDraw = playerScore == 0.5
            val xpGain = when {
                isWin -> 45
                isDraw -> 25
                else -> 15
            }
            val nextWinStreak = if (isWin) profile.currentWinStreak + 1 else if (isLoss) 0 else profile.currentWinStreak
            val bestWinStreak = maxOf(profile.longestWinStreak, nextWinStreak)

            val updatedProfile = when (formatKey) {
                "BULLET" -> profile.copy(
                    bulletRating = newRating,
                    bulletPeak = maxOf(profile.bulletPeak, newRating),
                    bulletWins = profile.bulletWins + if (isWin) 1 else 0,
                    bulletLosses = profile.bulletLosses + if (isLoss) 1 else 0,
                    bulletDraws = profile.bulletDraws + if (isDraw) 1 else 0
                )
                "BLITZ" -> profile.copy(
                    blitzRating = newRating,
                    blitzPeak = maxOf(profile.blitzPeak, newRating),
                    blitzWins = profile.blitzWins + if (isWin) 1 else 0,
                    blitzLosses = profile.blitzLosses + if (isLoss) 1 else 0,
                    blitzDraws = profile.blitzDraws + if (isDraw) 1 else 0
                )
                "RAPID" -> profile.copy(
                    rapidRating = newRating,
                    rapidPeak = maxOf(profile.rapidPeak, newRating),
                    rapidWins = profile.rapidWins + if (isWin) 1 else 0,
                    rapidLosses = profile.rapidLosses + if (isLoss) 1 else 0,
                    rapidDraws = profile.rapidDraws + if (isDraw) 1 else 0
                )
                "CLASSICAL" -> profile.copy(
                    classicalRating = newRating,
                    classicalPeak = maxOf(profile.classicalPeak, newRating),
                    classicalWins = profile.classicalWins + if (isWin) 1 else 0,
                    classicalLosses = profile.classicalLosses + if (isLoss) 1 else 0,
                    classicalDraws = profile.classicalDraws + if (isDraw) 1 else 0
                )
                else -> profile.copy(
                    fischerRating = newRating,
                    fischerPeak = maxOf(profile.fischerPeak, newRating),
                    fischerWins = profile.fischerWins + if (isWin) 1 else 0,
                    fischerLosses = profile.fischerLosses + if (isLoss) 1 else 0,
                    fischerDraws = profile.fischerDraws + if (isDraw) 1 else 0
                )
            }.copy(
                xp = profile.xp + xpGain,
                totalPlayTimeSeconds = profile.totalPlayTimeSeconds + durationSeconds,
                currentWinStreak = nextWinStreak,
                longestWinStreak = bestWinStreak
            )
            dao.upsertProfile(updatedProfile)
            if (isRated) {
                dao.insertRatingSnapshot(RatingSnapshotEntity(formatKey = formatKey, rating = newRating))
            }
        } else {
            dao.upsertProfile(
                profile.copy(
                    xp = profile.xp + 20,
                    totalPlayTimeSeconds = profile.totalPlayTimeSeconds + durationSeconds
                )
            )
        }
        return matchId
    }

    /**
     * Auto-saves an active in-progress match into match_history using a single stable row ID,
     * keeping the player's history preserved across minimize / app switches without mutating ratings.
     */
    suspend fun upsertAutoSavedMatch(
        existingMatchId: Long?,
        whiteName: String,
        blackName: String,
        whiteRating: Int,
        blackRating: Int,
        playerSide: PieceColor?,
        variant: GameVariant,
        category: TimeControlCategory,
        timeControlLabel: String,
        chess960Position: Int,
        openingEco: String,
        openingName: String,
        movesSan: List<String>,
        startFen: String,
        finalFen: String,
        durationSeconds: Long,
        pgnText: String
    ): Long {
        val insertedId = dao.insertMatch(
            MatchHistoryEntity(
                id = existingMatchId ?: 0L,
                whiteName = whiteName,
                blackName = blackName,
                whiteRatingBefore = whiteRating,
                whiteRatingAfter = whiteRating,
                blackRatingBefore = blackRating,
                blackRatingAfter = blackRating,
                playerSide = playerSide?.name ?: "BOTH",
                variant = variant.name,
                category = category.name,
                timeControlLabel = timeControlLabel,
                chess960Position = chess960Position,
                result = GameResult.IN_PROGRESS.name,
                termination = "Auto-Saved (In Progress)",
                openingEco = openingEco,
                openingName = openingName,
                movesSanCsv = movesSan.joinToString("|"),
                startFen = startFen,
                finalFen = finalFen,
                moveCount = (movesSan.size + 1) / 2,
                durationSeconds = durationSeconds,
                accuracyPercent = 0.0,
                pgnText = pgnText
            )
        )
        return if (existingMatchId != null && existingMatchId > 0L) existingMatchId else insertedId
    }

    suspend fun deleteMatch(matchId: Long) {
        val existing = dao.getMatchById(matchId)
        dao.deleteMatchById(matchId)
        val ongoing = dao.getOngoingGameOnce()
        if (ongoing != null && ongoing.autoSavedHistoryId == matchId) {
            if (existing?.result == GameResult.IN_PROGRESS.name) {
                dao.clearOngoingGame()
            } else {
                dao.upsertOngoingGame(ongoing.copy(autoSavedHistoryId = null))
            }
        }
    }

    suspend fun recordPuzzleResult(
        puzzleId: String,
        puzzleTitle: String,
        difficulty: PuzzleDifficulty,
        puzzleRating: Int,
        isDaily: Boolean,
        solved: Boolean,
        hintsUsed: Int
    ): Int {
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val dateKey = LocalDate.now().toString()
        val score = if (solved) if (hintsUsed > 0) 0.7 else 1.0 else 0.0
        val newRating = RatingCalculator.calculateNewRating(
            playerRating = profile.puzzleRating,
            opponentRating = puzzleRating,
            score = score,
            gamesPlayed = profile.puzzlesAttempted
        )
        val nextStreak = if (solved && hintsUsed == 0) profile.puzzleStreak + 1 else if (!solved) 0 else profile.puzzleStreak
        val bonusXp = if (solved) (if (isDaily) 60 else 30) else 5

        dao.insertPuzzleAttempt(
            PuzzleAttemptEntity(
                puzzleId = puzzleId,
                puzzleTitle = puzzleTitle,
                difficulty = difficulty.label,
                dateKey = dateKey,
                isDailyChallenge = isDaily,
                solved = solved,
                hintsUsed = hintsUsed,
                ratingBefore = profile.puzzleRating,
                ratingAfter = newRating
            )
        )
        dao.upsertProfile(
            profile.copy(
                puzzleRating = newRating,
                puzzlePeak = maxOf(profile.puzzlePeak, newRating),
                puzzlesSolved = profile.puzzlesSolved + if (solved) 1 else 0,
                puzzlesAttempted = profile.puzzlesAttempted + 1,
                puzzleStreak = nextStreak,
                bestPuzzleStreak = maxOf(profile.bestPuzzleStreak, nextStreak),
                xp = profile.xp + bonusXp
            )
        )
        dao.insertRatingSnapshot(RatingSnapshotEntity(formatKey = "PUZZLE", rating = newRating))
        return newRating - profile.puzzleRating
    }

    // Tournaments
    suspend fun createTournament(
        title: String,
        systemType: String,
        variant: GameVariant,
        timeControlLabel: String,
        maxRounds: Int,
        scoringMode: String = if (systemType == "WIN_ADVANCE") "WIN_ADVANCE" else "CLASSIC",
        simultaneousMode: Boolean = false,
        multiPlayerSimul: Boolean = false,
        desiredPlayerCount: Int = 8,
        customPlayers: List<Pair<String, Int>> = emptyList(),
        startDelayMinutes: Int = 0,
        roundIntervalMinutes: Int = 15,
        includeSelf: Boolean = true
    ): Long {
        val now = System.currentTimeMillis()
        val startMs = now + (startDelayMinutes.coerceAtLeast(0) * 60_000L)
        val safeInterval = roundIntervalMinutes.coerceIn(5, 180)
        val effectiveSimul = simultaneousMode || multiPlayerSimul
        val targetCount = desiredPlayerCount.coerceIn(4, 16)

        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val usedNames = mutableSetOf<String>()
        val participantsSpec = mutableListOf<TournamentParticipantEntity>()

        if (includeSelf) {
            usedNames.add(profile.username)
            participantsSpec.add(
                TournamentParticipantEntity(
                    tournamentId = 0L,
                    playerName = profile.username,
                    countryCode = profile.countryCode,
                    rating = if (variant == GameVariant.FISCHER960) profile.fischerRating else profile.rapidRating,
                    isHuman = true
                )
            )
        }

        for ((rawName, rawElo) in customPlayers) {
            val clean = rawName.trim().take(24)
            if (clean.isNotBlank() && usedNames.add(clean) && participantsSpec.size < targetCount) {
                participantsSpec.add(
                    TournamentParticipantEntity(
                        tournamentId = 0L,
                        playerName = clean,
                        countryCode = profile.countryCode,
                        rating = rawElo.coerceIn(600, 2800),
                        isHuman = false
                    )
                )
            }
        }

        val roster = dao.observeClubMembers().first().filter { !it.isBanned }
        for (m in roster) {
            if (participantsSpec.size >= targetCount) break
            if (usedNames.add(m.username)) {
                participantsSpec.add(
                    TournamentParticipantEntity(
                        tournamentId = 0L,
                        playerName = m.username,
                        countryCode = m.countryCode,
                        rating = if (variant == GameVariant.FISCHER960) m.fischerRating else m.rapidRating,
                        isHuman = false
                    )
                )
            }
        }

        var guestIdx = 1
        while (participantsSpec.size < targetCount) {
            val fallbackName = "Club_Player_$guestIdx"
            guestIdx++
            if (usedNames.add(fallbackName)) {
                participantsSpec.add(
                    TournamentParticipantEntity(
                        tournamentId = 0L,
                        playerName = fallbackName,
                        countryCode = "US",
                        rating = 1200 + ((guestIdx * 85) % 900),
                        isHuman = false
                    )
                )
            }
        }

        val scheduleDesc = buildString {
            append("${participantsSpec.size} Players · ${maxRounds.coerceIn(2, 9)} Rds")
            append(" · Every ${safeInterval}m")
            if (scoringMode == "WIN_ADVANCE") append(" · Win-Based")
            if (multiPlayerSimul) append(" · Multi-Board Simul")
            else if (effectiveSimul) append(" · Simultaneous")
        }

        val id = dao.insertTournament(
            TournamentEntity(
                title = title.trim().ifBlank { "Grandmaster Open" },
                systemType = systemType,
                variant = variant.name,
                timeControlLabel = timeControlLabel,
                maxRounds = maxRounds.coerceIn(2, 9),
                currentRound = 0,
                status = "UPCOMING",
                scheduleText = scheduleDesc,
                prizeText = if (scoringMode == "WIN_ADVANCE") {
                    "Winner Trophy + 350 XP (3pts/Win)"
                } else {
                    "Championship Trophy + 250 XP"
                },
                isRegistered = includeSelf,
                scoringMode = scoringMode,
                simultaneousMode = effectiveSimul,
                multiPlayerSimul = multiPlayerSimul,
                playerCount = participantsSpec.size,
                startTimeMs = startMs,
                roundIntervalMinutes = safeInterval
            )
        )

        dao.insertParticipants(participantsSpec.map { it.copy(tournamentId = id) })
        startOrAdvanceTournamentRound(id)
        return id
    }

    suspend fun toggleTournamentRegistration(tournamentId: Long) {
        val t = dao.getTournamentById(tournamentId) ?: return
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        if (t.isRegistered) {
            dao.removeHumanParticipant(tournamentId)
            dao.updateTournament(t.copy(isRegistered = false))
        } else {
            val variant = if (t.variant == GameVariant.FISCHER960.name) GameVariant.FISCHER960 else GameVariant.STANDARD
            val rating = if (variant == GameVariant.FISCHER960) profile.fischerRating else profile.rapidRating
            dao.insertParticipants(
                listOf(
                    TournamentParticipantEntity(
                        tournamentId = tournamentId,
                        playerName = profile.username,
                        countryCode = profile.countryCode,
                        rating = rating,
                        isHuman = true
                    )
                )
            )
            dao.updateTournament(t.copy(isRegistered = true))
            if (t.status == "UPCOMING" || t.currentRound == 0) {
                startOrAdvanceTournamentRound(tournamentId)
            }
        }
    }

    suspend fun startOrAdvanceTournamentRound(tournamentId: Long) {
        val t = dao.getTournamentById(tournamentId) ?: return
        if (t.currentRound >= t.maxRounds) {
            finalizeTournamentCompletion(t)
            return
        }
        val nextRound = t.currentRound + 1
        val isWinBased = t.scoringMode == "WIN_ADVANCE" || t.systemType == "WIN_ADVANCE"
        val participants = dao.getTournamentParticipantsOnce(tournamentId).sortedWith(
            if (isWinBased) {
                compareByDescending<TournamentParticipantEntity> { it.wins }
                    .thenByDescending { it.pointsTimesTwo }
                    .thenByDescending { it.buchholzTimesTwo }
                    .thenByDescending { it.rating }
            } else {
                compareByDescending<TournamentParticipantEntity> { it.pointsTimesTwo }
                    .thenByDescending { it.buchholzTimesTwo }
                    .thenByDescending { it.rating }
            }
        )
        val priorMatches = dao.getTournamentMatchesOnce(tournamentId)
        val pairedHistory = priorMatches.map { setOf(it.whitePlayer, it.blackPlayer) }.toSet()
        val byeHistory = priorMatches.filter { it.blackPlayer == "BYE" || it.bracketGroup == "BYE" }
            .map { it.whitePlayer }.toSet()
        val whiteCounts = mutableMapOf<String, Int>()
        val blackCounts = mutableMapOf<String, Int>()
        priorMatches.forEach { pm ->
            if (pm.blackPlayer != "BYE") {
                whiteCounts[pm.whitePlayer] = (whiteCounts[pm.whitePlayer] ?: 0) + 1
                blackCounts[pm.blackPlayer] = (blackCounts[pm.blackPlayer] ?: 0) + 1
            }
        }

        fun assignBalancedColors(
            p1: TournamentParticipantEntity,
            p2: TournamentParticipantEntity,
            seedOffset: Int
        ): Pair<TournamentParticipantEntity, TournamentParticipantEntity> {
            val diff1 = (whiteCounts[p1.playerName] ?: 0) - (blackCounts[p1.playerName] ?: 0)
            val diff2 = (whiteCounts[p2.playerName] ?: 0) - (blackCounts[p2.playerName] ?: 0)
            val p1White = when {
                diff1 < diff2 -> true
                diff2 < diff1 -> false
                else -> (nextRound + seedOffset) % 2 == 0
            }
            return if (p1White) p1 to p2 else p2 to p1
        }

        val tc = TimeControl.fromLabel(t.timeControlLabel)
        val initialTimeMs = if (tc.isUntimed) 0L else tc.initialSeconds * 1000L
        val variant = if (t.variant == GameVariant.FISCHER960.name) GameVariant.FISCHER960 else GameVariant.STANDARD
        val startFen = if (variant == GameVariant.FISCHER960) {
            ChessBoard.fischer960(Chess960.randomPositionNumber()).toFen()
        } else {
            ChessBoard.STANDARD_FEN
        }
        val roundScheduledAtMs = (if (t.startTimeMs > 0L) t.startTimeMs else t.createdAtMs) +
            ((nextRound - 1) * t.roundIntervalMinutes.coerceAtLeast(5) * 60_000L)

        val unpaired = participants.toMutableList()
        val roundMatches = mutableListOf<TournamentMatchEntity>()
        val humanPlayer = participants.firstOrNull { it.isHuman }

        if (t.multiPlayerSimul && humanPlayer != null && unpaired.size >= 3) {
            unpaired.remove(humanPlayer)
            val simulOpponentsCount = minOf(3, unpaired.size)
            repeat(simulOpponentsCount) { idx ->
                val oppIdx = unpaired.indexOfFirst { p2 -> setOf(humanPlayer.playerName, p2.playerName) !in pairedHistory }
                    .let { if (it >= 0) it else 0 }
                val opp = unpaired.removeAt(oppIdx)
                val (w, b) = assignBalancedColors(humanPlayer, opp, idx)
                roundMatches.add(
                    TournamentMatchEntity(
                        tournamentId = tournamentId,
                        roundNumber = nextRound,
                        whitePlayer = w.playerName,
                        blackPlayer = b.playerName,
                        whiteRating = w.rating,
                        blackRating = b.rating,
                        result = "PENDING",
                        tableNumber = idx + 1,
                        scheduledAtMs = roundScheduledAtMs,
                        bracketGroup = if (isWinBased && opp.wins >= nextRound - 1) "WINNERS" else "SIMUL",
                        isHumanTable = true,
                        boardFen = startFen,
                        movesSanCsv = "",
                        whiteTimeMs = initialTimeMs,
                        blackTimeMs = initialTimeMs
                    )
                )
            }
            var tableSeq = roundMatches.size + 1
            while (unpaired.size >= 2) {
                val p1 = unpaired.removeAt(0)
                val oppIdx = unpaired.indexOfFirst { p2 -> setOf(p1.playerName, p2.playerName) !in pairedHistory }
                    .let { if (it >= 0) it else 0 }
                val p2 = unpaired.removeAt(oppIdx)
                val (w, b) = assignBalancedColors(p1, p2, tableSeq)
                val bracket = if (isWinBased) {
                    if (w.losses == 0 && b.losses == 0) "WINNERS" else "CONTENDERS"
                } else "MAIN"
                roundMatches.add(
                    TournamentMatchEntity(
                        tournamentId = tournamentId,
                        roundNumber = nextRound,
                        whitePlayer = w.playerName,
                        blackPlayer = b.playerName,
                        whiteRating = w.rating,
                        blackRating = b.rating,
                        result = "PENDING",
                        tableNumber = tableSeq++,
                        scheduledAtMs = roundScheduledAtMs,
                        bracketGroup = bracket,
                        isHumanTable = false,
                        boardFen = startFen,
                        movesSanCsv = "",
                        whiteTimeMs = initialTimeMs,
                        blackTimeMs = initialTimeMs
                    )
                )
            }
        } else {
            // Automatic bye selection if odd number of participants
            var byeRecipient: TournamentParticipantEntity? = null
            if (unpaired.size % 2 == 1 && unpaired.size >= 3) {
                byeRecipient = unpaired.lastOrNull { it.playerName !in byeHistory } ?: unpaired.last()
                unpaired.remove(byeRecipient)
            }

            var tableSeq = 1
            while (unpaired.size >= 2) {
                val p1 = unpaired.removeAt(0)
                val opponentIdx = if (t.systemType == "ROUND_ROBIN") {
                    unpaired.indexOfFirst { p2 -> setOf(p1.playerName, p2.playerName) !in pairedHistory }
                        .let { if (it >= 0) it else 0 }
                } else {
                    // FIDE Swiss: prefer same score group & color alternation without rematch
                    val nonRematches = unpaired.indices.filter { idx ->
                        setOf(p1.playerName, unpaired[idx].playerName) !in pairedHistory
                    }
                    if (nonRematches.isNotEmpty()) {
                        nonRematches.minByOrNull { idx ->
                            val cand = unpaired[idx]
                            val scoreDiff = kotlin.math.abs(p1.pointsTimesTwo - cand.pointsTimesTwo)
                            val diff1 = (whiteCounts[p1.playerName] ?: 0) - (blackCounts[p1.playerName] ?: 0)
                            val diff2 = (whiteCounts[cand.playerName] ?: 0) - (blackCounts[cand.playerName] ?: 0)
                            val sameColorPenalty = if (diff1 != 0 && diff2 != 0 && (diff1 > 0) == (diff2 > 0)) 1 else 0
                            scoreDiff * 10 + sameColorPenalty
                        } ?: 0
                    } else 0
                }
                val p2 = unpaired.removeAt(opponentIdx)
                val (w, b) = assignBalancedColors(p1, p2, tableSeq)
                val bracket = if (isWinBased) {
                    if (w.losses == 0 && b.losses == 0) "WINNERS" else "CONTENDERS"
                } else "MAIN"
                roundMatches.add(
                    TournamentMatchEntity(
                        tournamentId = tournamentId,
                        roundNumber = nextRound,
                        whitePlayer = w.playerName,
                        blackPlayer = b.playerName,
                        whiteRating = w.rating,
                        blackRating = b.rating,
                        result = "PENDING",
                        tableNumber = tableSeq++,
                        scheduledAtMs = roundScheduledAtMs,
                        bracketGroup = bracket,
                        isHumanTable = w.isHuman || b.isHuman,
                        boardFen = startFen,
                        movesSanCsv = "",
                        whiteTimeMs = initialTimeMs,
                        blackTimeMs = initialTimeMs
                    )
                )
            }

            if (byeRecipient != null) {
                val byePts = if (isWinBased) 6 else 2
                dao.updateParticipant(
                    byeRecipient.copy(
                        pointsTimesTwo = byeRecipient.pointsTimesTwo + byePts,
                        wins = byeRecipient.wins + 1
                    )
                )
                roundMatches.add(
                    TournamentMatchEntity(
                        tournamentId = tournamentId,
                        roundNumber = nextRound,
                        whitePlayer = byeRecipient.playerName,
                        blackPlayer = "BYE",
                        whiteRating = byeRecipient.rating,
                        blackRating = 0,
                        result = GameResult.WHITE_WIN.name,
                        tableNumber = tableSeq,
                        scheduledAtMs = roundScheduledAtMs,
                        bracketGroup = "BYE",
                        isHumanTable = false,
                        boardFen = startFen,
                        movesSanCsv = "",
                        whiteTimeMs = initialTimeMs,
                        blackTimeMs = initialTimeMs
                    )
                )
            }
        }

        dao.insertTournamentMatches(roundMatches)
        dao.updateTournament(t.copy(currentRound = nextRound, status = "ACTIVE"))
    }

    suspend fun getTournamentMatchById(matchId: Long): TournamentMatchEntity? =
        dao.getTournamentMatchById(matchId)

    suspend fun saveTournamentMatchProgress(
        tournamentMatchId: Long,
        boardFen: String,
        movesSan: List<String>,
        whiteTimeMs: Long,
        blackTimeMs: Long
    ) {
        val m = dao.getTournamentMatchById(tournamentMatchId) ?: return
        if (m.result != "PENDING") return
        dao.updateTournamentMatch(
            m.copy(
                boardFen = boardFen,
                movesSanCsv = movesSan.joinToString("|"),
                whiteTimeMs = whiteTimeMs.coerceAtLeast(0L),
                blackTimeMs = blackTimeMs.coerceAtLeast(0L)
            )
        )
    }

    suspend fun resolveTournamentTableAsOrganizer(
        tournamentId: Long,
        matchId: Long,
        forcedResult: GameResult? = null
    ) {
        val t = dao.getTournamentById(tournamentId) ?: return
        val m = dao.getTournamentMatchById(matchId) ?: return
        if (m.result != "PENDING") return
        val finalRes = (forcedResult ?: simulateMatchOutcome(m.whiteRating, m.blackRating)).name
        applySingleMatchResult(t, m, finalRes, m.matchHistoryId)

        val roundMatches = dao.getTournamentMatchesOnce(tournamentId).filter { it.roundNumber == t.currentRound }
        if (roundMatches.all { it.result != "PENDING" }) {
            if (t.currentRound >= t.maxRounds) {
                finalizeTournamentCompletion(t)
            } else {
                startOrAdvanceTournamentRound(tournamentId)
            }
        }
    }

    suspend fun resolveAllPendingTablesAndAdvance(tournamentId: Long) {
        val t = dao.getTournamentById(tournamentId) ?: return
        val roundMatches = dao.getTournamentMatchesOnce(tournamentId).filter { it.roundNumber == t.currentRound }
        for (m in roundMatches) {
            if (m.result == "PENDING") {
                val res = simulateMatchOutcome(m.whiteRating, m.blackRating).name
                applySingleMatchResult(t, m, res, m.matchHistoryId)
            }
        }
        if (t.currentRound >= t.maxRounds) {
            finalizeTournamentCompletion(t)
        } else {
            startOrAdvanceTournamentRound(tournamentId)
        }
    }

    suspend fun completeTournamentMatchAndSimulateRound(
        tournamentId: Long,
        humanMatchId: Long,
        humanResult: GameResult,
        matchHistoryId: Long?
    ) {
        val t = dao.getTournamentById(tournamentId) ?: return
        val allRoundMatches = dao.getTournamentMatchesOnce(tournamentId).filter { it.roundNumber == t.currentRound }
        val targetMatch = allRoundMatches.firstOrNull { it.id == humanMatchId }

        if (targetMatch != null && targetMatch.result == "PENDING") {
            applySingleMatchResult(t, targetMatch, humanResult.name, matchHistoryId)
        }

        // In standard non-simultaneous mode, resolve concurrent AI tables right away.
        // In simultaneous mode, leave non-finished tables open for concurrent play/organizing unless none remain!
        val updatedRoundMatches = dao.getTournamentMatchesOnce(tournamentId).filter { it.roundNumber == t.currentRound }
        if (!t.simultaneousMode) {
            for (m in updatedRoundMatches) {
                if (m.result == "PENDING" && !m.isHumanTable) {
                    applySingleMatchResult(t, m, simulateMatchOutcome(m.whiteRating, m.blackRating).name, m.matchHistoryId)
                }
            }
        }

        val remainingPending = dao.getTournamentMatchesOnce(tournamentId)
            .filter { it.roundNumber == t.currentRound && it.result == "PENDING" }
        if (remainingPending.isEmpty()) {
            if (t.currentRound >= t.maxRounds) {
                finalizeTournamentCompletion(t)
            } else {
                startOrAdvanceTournamentRound(tournamentId)
            }
        }
    }

    private fun simulateMatchOutcome(whiteRating: Int, blackRating: Int): GameResult {
        val diff = (whiteRating - blackRating).toDouble()
        val expectedWhite = 1.0 / (1.0 + Math.pow(10.0, -diff / 400.0))
        val roll = Math.random()
        return when {
            roll < expectedWhite * 0.78 -> GameResult.WHITE_WIN
            roll < expectedWhite * 0.78 + 0.22 -> GameResult.DRAW
            else -> GameResult.BLACK_WIN
        }
    }

    private suspend fun applySingleMatchResult(
        t: TournamentEntity,
        m: TournamentMatchEntity,
        finalRes: String,
        matchHistoryId: Long?
    ) {
        dao.updateTournamentMatch(
            m.copy(
                result = finalRes,
                matchHistoryId = matchHistoryId ?: m.matchHistoryId
            )
        )
        val participants = dao.getTournamentParticipantsOnce(t.id).associateBy { it.playerName }.toMutableMap()
        val isWinAdvance = t.scoringMode == "WIN_ADVANCE" || t.systemType == "WIN_ADVANCE"
        val w = participants[m.whitePlayer]
        val b = participants[m.blackPlayer]
        if (w != null && b != null) {
            val (wPts, bPts) = when (finalRes) {
                GameResult.WHITE_WIN.name -> if (isWinAdvance) 6 to 0 else 2 to 0
                GameResult.BLACK_WIN.name -> if (isWinAdvance) 0 to 6 else 0 to 2
                else -> if (isWinAdvance) 2 to 2 else 1 to 1
            }
            val wWon = finalRes == GameResult.WHITE_WIN.name
            val bWon = finalRes == GameResult.BLACK_WIN.name
            val isDraw = finalRes == GameResult.DRAW.name
            val streakBonusW = if (t.systemType == "ARENA" && wWon && w.streak >= 2) 1 else 0
            val streakBonusB = if (t.systemType == "ARENA" && bWon && b.streak >= 2) 1 else 0

            participants[w.playerName] = w.copy(
                pointsTimesTwo = w.pointsTimesTwo + wPts + streakBonusW,
                wins = w.wins + if (wWon) 1 else 0,
                draws = w.draws + if (isDraw) 1 else 0,
                losses = w.losses + if (bWon) 1 else 0,
                streak = if (wWon) w.streak + 1 else 0
            )
            participants[b.playerName] = b.copy(
                pointsTimesTwo = b.pointsTimesTwo + bPts + streakBonusB,
                wins = b.wins + if (bWon) 1 else 0,
                draws = b.draws + if (isDraw) 1 else 0,
                losses = b.losses + if (wWon) 1 else 0,
                streak = if (bWon) b.streak + 1 else 0
            )
        }

        val allTournamentMatches = dao.getTournamentMatchesOnce(t.id)
        for ((name, p) in participants) {
            val opponents = allTournamentMatches
                .filter { it.result != "PENDING" && (it.whitePlayer == name || it.blackPlayer == name) }
                .map { if (it.whitePlayer == name) it.blackPlayer else it.whitePlayer }
            val buchholz = opponents.sumOf { opp -> participants[opp]?.pointsTimesTwo ?: 0 }
            dao.updateParticipant(p.copy(buchholzTimesTwo = buchholz))
        }
    }

    private suspend fun finalizeTournamentCompletion(t: TournamentEntity) {
        if (t.status == "COMPLETED") return
        dao.updateTournament(t.copy(status = "COMPLETED"))
        val isWinBased = t.scoringMode == "WIN_ADVANCE" || t.systemType == "WIN_ADVANCE"
        val participants = dao.getTournamentParticipantsOnce(t.id)
        val sorted = participants.sortedWith(
            if (isWinBased) {
                compareByDescending<TournamentParticipantEntity> { it.wins }
                    .thenByDescending { it.pointsTimesTwo }
                    .thenByDescending { it.buchholzTimesTwo }
            } else {
                compareByDescending<TournamentParticipantEntity> { it.pointsTimesTwo }
                    .thenByDescending { it.buchholzTimesTwo }
            }
        )
        val profile = dao.getProfileOnce()
        if (profile != null) {
            val won = sorted.firstOrNull()?.isHuman == true
            dao.upsertProfile(
                profile.copy(
                    tournamentsPlayed = profile.tournamentsPlayed + 1,
                    tournamentWins = profile.tournamentWins + if (won) 1 else 0,
                    xp = profile.xp + if (won) 250 else 80
                )
            )
        }
    }

    // Social & Admin
    suspend fun toggleFriend(memberId: Long) {
        val m = dao.getClubMemberById(memberId) ?: return
        dao.updateClubMember(
            m.copy(
                isFriend = !m.isFriend,
                isFriendRequestPending = false
            )
        )
    }

    suspend fun acceptFriendRequest(memberId: Long) {
        val m = dao.getClubMemberById(memberId) ?: return
        dao.updateClubMember(m.copy(isFriend = true, isFriendRequestPending = false))
    }

    suspend fun toggleFollow(memberId: Long) {
        val m = dao.getClubMemberById(memberId) ?: return
        dao.updateClubMember(m.copy(isFollowing = !m.isFollowing))
    }

    suspend fun toggleBanMember(memberId: Long) {
        val m = dao.getClubMemberById(memberId) ?: return
        dao.updateClubMember(m.copy(isBanned = !m.isBanned))
    }

    suspend fun submitReport(targetUsername: String, reason: String, details: String) {
        dao.insertReport(
            ModerationReportEntity(
                targetUsername = targetUsername.trim(),
                reason = reason,
                details = details.trim().take(300)
            )
        )
    }

    suspend fun updateReportStatus(report: ModerationReportEntity, newStatus: String) {
        dao.updateReport(report.copy(status = newStatus))
    }

    suspend fun publishAnnouncement(title: String, body: String, priority: String) {
        dao.insertAnnouncement(
            AnnouncementEntity(
                title = title.trim(),
                body = body.trim(),
                priority = priority
            )
        )
    }

    suspend fun deleteAnnouncement(id: Long) {
        dao.deleteAnnouncement(id)
    }

    fun computeAchievements(profile: PlayerProfileEntity): List<AchievementItem> = listOf(
        AchievementItem("ach_first", "First Victory", "Win your first rated or AI match", profile.totalWins >= 1, "${profile.totalWins.coerceAtMost(1)}/1"),
        AchievementItem("ach_streak3", "On Fire", "Reach a 3-game winning streak", profile.longestWinStreak >= 3, "${profile.longestWinStreak.coerceAtMost(3)}/3"),
        AchievementItem("ach_960", "Fischer Pioneer", "Complete 3 Chess960 matches", (profile.fischerWins + profile.fischerLosses + profile.fischerDraws) >= 3, "${(profile.fischerWins + profile.fischerLosses + profile.fischerDraws).coerceAtMost(3)}/3"),
        AchievementItem("ach_puz5", "Tactician", "Solve 5 chess puzzles", profile.puzzlesSolved >= 5, "${profile.puzzlesSolved.coerceAtMost(5)}/5"),
        AchievementItem("ach_puz_streak", "Sharp Eye", "Achieve a 5-puzzle solving streak", profile.bestPuzzleStreak >= 5, "${profile.bestPuzzleStreak.coerceAtMost(5)}/5"),
        AchievementItem("ach_1500", "Club Master", "Reach 1500 rating in any format", profile.highestRating >= 1500, "${profile.highestRating.coerceAtMost(1500)}/1500"),
        AchievementItem("ach_tourney", "Arena Contender", "Complete an official tournament", profile.tournamentsPlayed >= 1, "${profile.tournamentsPlayed.coerceAtMost(1)}/1"),
        AchievementItem("ach_ten", "Veteran Competitor", "Play 10 total chess games", profile.totalMatches >= 10, "${profile.totalMatches.coerceAtMost(10)}/10")
    )

    private suspend fun seedDefaultTournaments() {
        val now = System.currentTimeMillis()
        val t1 = dao.insertTournament(
            TournamentEntity(
                title = "World Rapid Swiss Cup",
                systemType = "SWISS",
                variant = GameVariant.STANDARD.name,
                timeControlLabel = "10+0",
                maxRounds = 5,
                currentRound = 0,
                status = "UPCOMING",
                scheduleText = "8 Players · 5 Rounds · Every 20m",
                prizeText = "Gold Crown + 250 XP",
                isRegistered = false,
                scoringMode = "CLASSIC",
                simultaneousMode = false,
                multiPlayerSimul = false,
                playerCount = 8,
                startTimeMs = now,
                roundIntervalMinutes = 20
            )
        )
        val t2 = dao.insertTournament(
            TournamentEntity(
                title = "Win-Advance Multi-Table Simul Cup",
                systemType = "WIN_ADVANCE",
                variant = GameVariant.STANDARD.name,
                timeControlLabel = "5+0",
                maxRounds = 4,
                currentRound = 0,
                status = "UPCOMING",
                scheduleText = "8 Players · Win-Based (3pts) · Multi-Table Simul",
                prizeText = "Champion Crest + 350 XP",
                isRegistered = false,
                scoringMode = "WIN_ADVANCE",
                simultaneousMode = true,
                multiPlayerSimul = true,
                playerCount = 8,
                startTimeMs = now,
                roundIntervalMinutes = 15
            )
        )
        val t3 = dao.insertTournament(
            TournamentEntity(
                title = "Fischer960 Blitz Arena",
                systemType = "ARENA",
                variant = GameVariant.FISCHER960.name,
                timeControlLabel = "3+2",
                maxRounds = 5,
                currentRound = 0,
                status = "UPCOMING",
                scheduleText = "8 Players · 5 Rounds · Arena Streak",
                prizeText = "960 Master Badge + 300 XP",
                isRegistered = false,
                scoringMode = "CLASSIC",
                simultaneousMode = true,
                multiPlayerSimul = false,
                playerCount = 8,
                startTimeMs = now,
                roundIntervalMinutes = 10
            )
        )
        val roster = dao.observeClubMembers().first()
        dao.insertParticipants(
            roster.take(7).map { m ->
                TournamentParticipantEntity(
                    tournamentId = t1,
                    playerName = m.username,
                    countryCode = m.countryCode,
                    rating = m.rapidRating
                )
            }
        )
        dao.insertParticipants(
            roster.drop(1).take(7).map { m ->
                TournamentParticipantEntity(
                    tournamentId = t2,
                    playerName = m.username,
                    countryCode = m.countryCode,
                    rating = m.blitzRating
                )
            }
        )
        dao.insertParticipants(
            roster.drop(2).take(7).map { m ->
                TournamentParticipantEntity(
                    tournamentId = t3,
                    playerName = m.username,
                    countryCode = m.countryCode,
                    rating = m.fischerRating
                )
            }
        )
    }

    private fun defaultClubRoster(): List<ClubMemberEntity> = listOf(
        ClubMemberEntity(username = "GM_Valkyrie", title = "GM", countryCode = "NO", bulletRating = 2580, blitzRating = 2610, rapidRating = 2595, classicalRating = 2620, fischerRating = 2540, puzzleRating = 2680, weeklyGain = 34, monthlyGain = 82, status = "ONLINE", isFollowing = true),
        ClubMemberEntity(username = "Aarav_Viswa", title = "IM", countryCode = "IN", bulletRating = 2420, blitzRating = 2465, rapidRating = 2490, classicalRating = 2450, fischerRating = 2410, puzzleRating = 2520, weeklyGain = 28, monthlyGain = 64, status = "IN_GAME", isFriend = true),
        ClubMemberEntity(username = "Hikaru_Tactics", title = "GM", countryCode = "US", bulletRating = 2640, blitzRating = 2620, rapidRating = 2530, classicalRating = 2490, fischerRating = 2585, puzzleRating = 2710, weeklyGain = 41, monthlyGain = 95, status = "ONLINE"),
        ClubMemberEntity(username = "Elena_Endgame", title = "FM", countryCode = "DE", bulletRating = 2190, blitzRating = 2240, rapidRating = 2295, classicalRating = 2310, fischerRating = 2210, puzzleRating = 2340, weeklyGain = 19, monthlyGain = 48, status = "ONLINE", isFriend = true),
        ClubMemberEntity(username = "Mateo_Gambit", title = "CM", countryCode = "ES", bulletRating = 1980, blitzRating = 2040, rapidRating = 2085, classicalRating = 2050, fischerRating = 2015, puzzleRating = 2140, weeklyGain = 22, monthlyGain = 55, status = "OFFLINE", isFriendRequestPending = true),
        ClubMemberEntity(username = "Sakura_K960", title = "FM", countryCode = "JP", bulletRating = 2260, blitzRating = 2310, rapidRating = 2280, classicalRating = 2250, fischerRating = 2445, puzzleRating = 2390, weeklyGain = 37, monthlyGain = 79, status = "ONLINE"),
        ClubMemberEntity(username = "Lucas_Blitz", title = "Class A", countryCode = "FR", bulletRating = 1890, blitzRating = 1940, rapidRating = 1860, classicalRating = 1820, fischerRating = 1875, puzzleRating = 1990, weeklyGain = 15, monthlyGain = 38, status = "IN_GAME", isFriendRequestPending = true),
        ClubMemberEntity(username = "Sofia_Sicilian", title = "IM", countryCode = "UA", bulletRating = 2350, blitzRating = 2390, rapidRating = 2430, classicalRating = 2460, fischerRating = 2370, puzzleRating = 2480, weeklyGain = 26, monthlyGain = 71, status = "ONLINE"),
        ClubMemberEntity(username = "Karim_Cairo", title = "Class A", countryCode = "EG", bulletRating = 1720, blitzRating = 1765, rapidRating = 1810, classicalRating = 1840, fischerRating = 1750, puzzleRating = 1880, weeklyGain = 31, monthlyGain = 62, status = "OFFLINE"),
        ClubMemberEntity(username = "Chloe_London", title = "Club", countryCode = "GB", bulletRating = 1480, blitzRating = 1540, rapidRating = 1595, classicalRating = 1610, fischerRating = 1520, puzzleRating = 1640, weeklyGain = 14, monthlyGain = 41, status = "ONLINE"),
        ClubMemberEntity(username = "Rafael_Rio", title = "CM", countryCode = "BR", bulletRating = 2050, blitzRating = 2090, rapidRating = 2120, classicalRating = 2145, fischerRating = 2070, puzzleRating = 2180, weeklyGain = 18, monthlyGain = 47, status = "OFFLINE"),
        ClubMemberEntity(username = "Minho_Seoul", title = "Club", countryCode = "KR", bulletRating = 1360, blitzRating = 1410, rapidRating = 1465, classicalRating = 1480, fischerRating = 1390, puzzleRating = 1510, weeklyGain = 29, monthlyGain = 53, status = "ONLINE")
    )
}
