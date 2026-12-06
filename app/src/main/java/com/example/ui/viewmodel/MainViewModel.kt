package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.engine.DailyPuzzleStreakLogic
import com.example.chess.engine.GameVariant
import com.example.data.AchievementItem
import com.example.data.SoundPack
import com.example.data.local.AnnouncementEntity
import com.example.data.local.ClubMemberEntity
import com.example.data.local.MatchHistoryEntity
import com.example.data.local.ModerationReportEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.PuzzleAttemptEntity
import com.example.data.local.RatingSnapshotEntity
import com.example.data.local.TournamentEntity
import com.example.data.local.TournamentMatchEntity
import com.example.data.local.TournamentParticipantEntity
import com.example.data.preferences.AccountMode
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.UserSettings
import com.example.data.repository.ChessRepository
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.ArenaBackgroundPreset
import com.example.ui.theme.BoardPatternStyle
import com.example.ui.theme.BoardTheme
import com.example.ui.theme.PieceStyle
import com.example.ui.theme.ThemeComparisonSetup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MainViewModel(
    private val repository: ChessRepository,
    private val settingsStore: SettingsDataStore
) : ViewModel() {

    val profile: StateFlow<PlayerProfileEntity> = repository.profileFlow
        .combine(MutableStateFlow(Unit)) { p, _ -> p ?: PlayerProfileEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerProfileEntity())

    val settings: StateFlow<UserSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val allMatches: StateFlow<List<MatchHistoryEntity>> = repository.allMatchesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val fischerMatches: StateFlow<List<MatchHistoryEntity>> = repository.fischerMatchesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favouriteMatches: StateFlow<List<MatchHistoryEntity>> = repository.favouriteMatchesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ratingSnapshots: StateFlow<List<RatingSnapshotEntity>> = repository.ratingSnapshotsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val puzzleAttempts: StateFlow<List<PuzzleAttemptEntity>> = repository.puzzleAttemptsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tournaments: StateFlow<List<TournamentEntity>> = repository.tournamentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val clubMembers: StateFlow<List<ClubMemberEntity>> = repository.clubMembersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reports: StateFlow<List<ModerationReportEntity>> = repository.reportsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val announcements: StateFlow<List<AnnouncementEntity>> = repository.announcementsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _dailyRewardBannerXp = MutableStateFlow<Int?>(null)
    val dailyRewardBannerXp: StateFlow<Int?> = _dailyRewardBannerXp.asStateFlow()

    private val _profileTabIndex = MutableStateFlow(0)
    val profileTabIndex: StateFlow<Int> = _profileTabIndex.asStateFlow()

    private val _googleAuthNotice = MutableStateFlow<String?>(null)
    val googleAuthNotice: StateFlow<String?> = _googleAuthNotice.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun openProfileTab(index: Int) {
        _profileTabIndex.value = index.coerceIn(0, 2)
    }

    fun continueAsGuest(customUsername: String? = null) {
        viewModelScope.launch {
            if (!customUsername.isNullOrBlank()) {
                val cur = profile.value
                repository.updateProfileDetails(customUsername.trim(), cur.countryCode, cur.bio)
            }
            settingsStore.updateSettings { it.copy(accountMode = AccountMode.GUEST) }
            _googleAuthNotice.value = null
        }
    }

    fun requestGoogleSignIn() {
        _googleAuthNotice.value =
            "Google Sign-In & Cloud Sync are unavailable because Firebase Authentication setup was declined for this build. Select \"Continue as Guest\" to play all modes, train with Coach David, and save every game locally on your device."
    }

    fun dismissGoogleSignInNotice() {
        _googleAuthNotice.value = null
    }

    fun reopenAccountChoice() {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(accountMode = AccountMode.UNDECIDED) }
        }
    }

    fun saveTimeControlPreference(
        useCustom: Boolean,
        presetLabel: String,
        customMinutes: Int,
        customSeconds: Int,
        customIncrementSec: Int
    ) {
        viewModelScope.launch {
            settingsStore.updateSettings {
                it.copy(
                    useCustomTimeDefault = useCustom,
                    selectedTimeControlLabel = presetLabel,
                    customMinutes = customMinutes.coerceIn(0, 180),
                    customSeconds = customSeconds.coerceIn(0, 59),
                    customIncrementSec = customIncrementSec.coerceIn(0, 60)
                )
            }
        }
    }

    fun setCoachDavidDefault(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(coachDavidDefault = enabled) }
        }
    }

    fun setCoachVoiceEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(coachVoiceEnabled = enabled) }
        }
    }

    fun selectSoundPack(pack: SoundPack) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(soundPack = pack) }
        }
    }

    fun updateSoundVolume(volume: Float) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(soundVolume = volume.coerceIn(0f, 1f)) }
        }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(vibrationEnabled = enabled) }
        }
    }

    fun setBackgroundNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(backgroundNotificationsEnabled = enabled) }
        }
    }

    fun resetAudioAndVibrationSettings() {
        viewModelScope.launch {
            settingsStore.updateSettings {
                it.copy(
                    soundEnabled = true,
                    soundPack = SoundPack.CLASSIC_WOOD,
                    soundVolume = 0.85f,
                    vibrationEnabled = true,
                    backgroundNotificationsEnabled = true
                )
            }
        }
    }

    fun setShowCoordinates(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(showCoordinates = enabled) }
        }
    }

    fun setShowNotationBar(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(showNotationBar = enabled) }
        }
    }

    fun setUseCoordinateNotation(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSettings {
                it.copy(
                    useCoordinateNotation = enabled,
                    notationDisplayMode = if (enabled) "COORD" else "SAN"
                )
            }
        }
    }

    fun setNotationDisplayMode(mode: String) {
        val clean = when (mode.uppercase()) {
            "COORD", "UCI", "SAN" -> mode.uppercase()
            else -> "SAN"
        }
        viewModelScope.launch {
            settingsStore.updateSettings {
                it.copy(
                    notationDisplayMode = clean,
                    useCoordinateNotation = clean != "SAN"
                )
            }
        }
    }

    fun setPreferredColor(color: String) {
        val clean = when (color.uppercase()) {
            "WHITE", "BLACK", "RANDOM" -> color.uppercase()
            else -> "WHITE"
        }
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(preferredColor = clean) }
        }
    }

    fun setDefaultAiSkill(skill: Int, elo: Int) {
        viewModelScope.launch {
            settingsStore.updateSettings {
                it.copy(
                    defaultAiSkill = skill.coerceIn(1, 8),
                    defaultOpponentElo = elo.coerceIn(650, 2400)
                )
            }
        }
    }

    fun setDefaultVariant(variant: GameVariant) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(defaultVariant = variant) }
        }
    }

    fun setHighlightLegalMoves(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(highlightLegalMoves = enabled) }
        }
    }

    fun setShowLastMoveHighlight(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(showLastMoveHighlight = enabled) }
        }
    }

    fun setConfirmMoveBeforeSending(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(confirmMoveBeforeSending = enabled) }
        }
    }

    fun setAutoPromoteQueen(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(autoPromoteQueen = enabled) }
        }
    }

    fun setListedOnLeaderboard(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(listedOnLeaderboard = enabled) }
        }
    }

    fun resetAllGameSettings() {
        viewModelScope.launch {
            settingsStore.updateSettings { cur ->
                cur.copy(
                    preferredColor = "WHITE",
                    defaultAiSkill = 4,
                    defaultOpponentElo = 1400,
                    defaultVariant = GameVariant.STANDARD,
                    useCustomTimeDefault = false,
                    selectedTimeControlLabel = "10+0",
                    customMinutes = 10,
                    customSeconds = 0,
                    customIncrementSec = 5,
                    showCoordinates = true,
                    showNotationBar = false,
                    useCoordinateNotation = false,
                    notationDisplayMode = "SAN",
                    highlightLegalMoves = true,
                    showLastMoveHighlight = true,
                    autoPromoteQueen = false,
                    confirmMoveBeforeSending = false,
                    coachDavidDefault = false,
                    coachVoiceEnabled = true,
                    soundEnabled = true,
                    soundPack = SoundPack.CLASSIC_WOOD,
                    soundVolume = 0.85f,
                    vibrationEnabled = true,
                    backgroundNotificationsEnabled = true
                )
            }
        }
    }

    fun recordEndgameCompletion(drillId: String, stars: Int, movesUsed: Int) {
        viewModelScope.launch {
            settingsStore.updateSettings { current ->
                val prev = current.endgameProgress[drillId]
                val nextStars = maxOf(prev?.stars ?: 0, stars.coerceIn(1, 3))
                val nextBestMoves = if (prev == null) movesUsed else minOf(prev.bestMoves, movesUsed)
                val nextMap = current.endgameProgress.toMutableMap().apply {
                    put(drillId, com.example.data.preferences.EndgameCompletionRecord(nextStars, nextBestMoves))
                }
                current.copy(endgameProgress = nextMap)
            }
        }
    }

    fun recordDailyPuzzleCompleted(epochDay: Long) {
        viewModelScope.launch {
            settingsStore.updateSettings { current ->
                val result = DailyPuzzleStreakLogic.recordCompletion(
                    storedStreak = current.dailyPuzzleStreak,
                    bestStreak = current.bestDailyPuzzleStreak,
                    lastEpochDay = current.lastDailyPuzzleEpochDay,
                    completedEpochDays = current.dailyPuzzleCompletedEpochDays,
                    todayEpochDay = epochDay
                )
                current.copy(
                    dailyPuzzleStreak = result.streak,
                    bestDailyPuzzleStreak = result.bestStreak,
                    lastDailyPuzzleEpochDay = result.lastEpochDay,
                    dailyPuzzleCompletedEpochDays = result.completedEpochDays
                )
            }
        }
    }

    fun recordDailyStreakRun(runScore: Int) {
        if (runScore <= 0) return
        viewModelScope.launch {
            settingsStore.updateSettings { current ->
                current.copy(
                    bestDailyStreakRun = maxOf(current.bestDailyStreakRun, runScore)
                )
            }
        }
    }

    fun recordPuzzleRushScore(score: Int) {
        if (score <= 0) return
        viewModelScope.launch {
            settingsStore.updateSettings { current ->
                current.copy(bestPuzzleRushScore = maxOf(current.bestPuzzleRushScore, score))
            }
        }
    }

    fun recordPuzzleSurvivalScore(score: Int) {
        if (score <= 0) return
        viewModelScope.launch {
            settingsStore.updateSettings { current ->
                current.copy(bestPuzzleSurvivalScore = maxOf(current.bestPuzzleSurvivalScore, score))
            }
        }
    }

    fun selectAppTheme(theme: AppThemeOption) {
        viewModelScope.launch {
            settingsStore.updateSettings {
                it.copy(appTheme = theme, isDarkTheme = theme.isDark)
            }
        }
    }

    fun selectBoardTheme(boardTheme: BoardTheme) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(boardTheme = boardTheme) }
        }
    }

    fun selectBoardPattern(pattern: BoardPatternStyle) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(boardPattern = pattern) }
        }
    }

    fun selectPieceStyle(pieceStyle: PieceStyle) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(pieceStyle = pieceStyle) }
        }
    }

    fun selectBackgroundPreset(preset: ArenaBackgroundPreset) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(backgroundPreset = preset) }
        }
    }

    fun updateCustomGradient(startArgb: Long, endArgb: Long) {
        viewModelScope.launch {
            settingsStore.updateSettings {
                it.copy(
                    backgroundPreset = ArenaBackgroundPreset.CUSTOM_GRADIENT,
                    customGradientStartArgb = startArgb,
                    customGradientEndArgb = endArgb
                )
            }
        }
    }

    fun updateBackgroundDim(alpha: Float) {
        viewModelScope.launch {
            settingsStore.updateSettings {
                it.copy(backgroundDimAlpha = alpha.coerceIn(0.15f, 0.85f))
            }
        }
    }

    fun saveCustomBackgroundFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                try {
                    val outDir = context.filesDir
                    outDir.listFiles { _, name -> name.startsWith("custom_arena_bg_") }
                        ?.forEach { it.delete() }

                    val targetFile = File(outDir, "custom_arena_bg_${System.currentTimeMillis()}.jpg")
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, bounds)
                    }
                    val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                    var sampleSize = 1
                    while (maxDim / sampleSize > 1600) {
                        sampleSize *= 2
                    }
                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, decodeOpts)
                    }
                    if (bitmap != null) {
                        FileOutputStream(targetFile).use { fos ->
                            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                        }
                        bitmap.recycle()
                        targetFile.absolutePath
                    } else {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(targetFile).use { output ->
                                input.copyTo(output)
                            }
                            targetFile.absolutePath
                        }
                    }
                } catch (_: Exception) {
                    null
                }
            }
            if (!savedPath.isNullOrBlank()) {
                settingsStore.updateSettings {
                    it.copy(
                        backgroundPreset = ArenaBackgroundPreset.CUSTOM_IMAGE,
                        customBackgroundImagePath = savedPath
                    )
                }
            }
        }
    }

    fun clearCustomBackgroundImage(context: Context) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                context.filesDir.listFiles { _, name -> name.startsWith("custom_arena_bg_") }
                    ?.forEach { it.delete() }
            }
            settingsStore.updateSettings { s ->
                s.copy(
                    customBackgroundImagePath = null,
                    backgroundPreset = if (s.backgroundPreset == ArenaBackgroundPreset.CUSTOM_IMAGE) {
                        ArenaBackgroundPreset.EMERALD_AURORA
                    } else s.backgroundPreset
                )
            }
        }
    }

    fun applyComparisonSetup(setup: ThemeComparisonSetup) {
        viewModelScope.launch {
            settingsStore.updateSettings { cur ->
                cur.copy(
                    appTheme = setup.appTheme,
                    isDarkTheme = setup.appTheme.isDark,
                    boardTheme = setup.boardTheme,
                    pieceStyle = setup.pieceStyle,
                    backgroundPreset = if (setup.backgroundPreset == ArenaBackgroundPreset.CUSTOM_IMAGE &&
                        setup.customBackgroundImagePath.isNullOrBlank() &&
                        cur.customBackgroundImagePath.isNullOrBlank()
                    ) ArenaBackgroundPreset.EMERALD_AURORA else setup.backgroundPreset,
                    customGradientStartArgb = setup.customGradientStartArgb,
                    customGradientEndArgb = setup.customGradientEndArgb,
                    customBackgroundImagePath = setup.customBackgroundImagePath ?: cur.customBackgroundImagePath,
                    backgroundDimAlpha = setup.backgroundDimAlpha
                )
            }
        }
    }

    fun achievementsFor(p: PlayerProfileEntity): List<AchievementItem> =
        repository.computeAchievements(p)

    fun observeTournamentParticipants(tournamentId: Long): Flow<List<TournamentParticipantEntity>> =
        repository.observeTournamentParticipants(tournamentId)

    fun observeTournamentMatches(tournamentId: Long): Flow<List<TournamentMatchEntity>> =
        repository.observeTournamentMatches(tournamentId)

    fun claimDailyLoginReward() {
        viewModelScope.launch {
            val xp = repository.claimDailyLoginReward()
            if (xp != null) {
                _dailyRewardBannerXp.value = xp
            }
        }
    }

    fun dismissDailyRewardBanner() {
        _dailyRewardBannerXp.value = null
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        viewModelScope.launch {
            settingsStore.updateSettings(transform)
        }
    }

    fun updateProfile(username: String, countryCode: String, bio: String) {
        viewModelScope.launch {
            repository.updateProfileDetails(username, countryCode, bio)
        }
    }

    fun updateUsername(username: String) {
        viewModelScope.launch {
            val cur = profile.value
            repository.updateProfileDetails(username, cur.countryCode, cur.bio)
        }
    }

    fun adjustPlayerFormatRating(formatKey: String, delta: Int) {
        viewModelScope.launch {
            repository.adjustPlayerFormatRating(formatKey, delta)
        }
    }

    fun createTournament(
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
    ) {
        viewModelScope.launch {
            repository.createTournament(
                title = title,
                systemType = systemType,
                variant = variant,
                timeControlLabel = timeControlLabel,
                maxRounds = maxRounds,
                scoringMode = scoringMode,
                simultaneousMode = simultaneousMode,
                multiPlayerSimul = multiPlayerSimul,
                desiredPlayerCount = desiredPlayerCount,
                customPlayers = customPlayers,
                startDelayMinutes = startDelayMinutes,
                roundIntervalMinutes = roundIntervalMinutes,
                includeSelf = includeSelf
            )
        }
    }

    fun toggleTournamentRegistration(tournamentId: Long) {
        viewModelScope.launch {
            repository.toggleTournamentRegistration(tournamentId)
        }
    }

    fun advanceTournamentRound(tournamentId: Long) {
        viewModelScope.launch {
            repository.startOrAdvanceTournamentRound(tournamentId)
        }
    }

    fun resolveTournamentTable(
        tournamentId: Long,
        matchId: Long,
        forcedResult: com.example.chess.engine.GameResult? = null
    ) {
        viewModelScope.launch {
            repository.resolveTournamentTableAsOrganizer(tournamentId, matchId, forcedResult)
        }
    }

    fun resolveAllPendingTablesAndAdvance(tournamentId: Long) {
        viewModelScope.launch {
            repository.resolveAllPendingTablesAndAdvance(tournamentId)
        }
    }

    fun toggleFriend(memberId: Long) {
        viewModelScope.launch { repository.toggleFriend(memberId) }
    }

    fun acceptFriendRequest(memberId: Long) {
        viewModelScope.launch { repository.acceptFriendRequest(memberId) }
    }

    fun toggleFollow(memberId: Long) {
        viewModelScope.launch { repository.toggleFollow(memberId) }
    }

    fun toggleBanMember(memberId: Long) {
        viewModelScope.launch { repository.toggleBanMember(memberId) }
    }

    fun submitReport(targetUsername: String, reason: String, details: String) {
        viewModelScope.launch { repository.submitReport(targetUsername, reason, details) }
    }

    fun updateReportStatus(report: ModerationReportEntity, status: String) {
        viewModelScope.launch { repository.updateReportStatus(report, status) }
    }

    fun publishAnnouncement(title: String, body: String, priority: String) {
        viewModelScope.launch { repository.publishAnnouncement(title, body, priority) }
    }

    fun deleteMatch(matchId: Long) {
        viewModelScope.launch { repository.deleteMatch(matchId) }
    }

    fun toggleMatchFavourite(matchId: Long, isFavourite: Boolean) {
        viewModelScope.launch { repository.setMatchFavourite(matchId, isFavourite) }
    }

    fun deleteAnnouncement(id: Long) {
        viewModelScope.launch { repository.deleteAnnouncement(id) }
    }
}
