package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.coach.CoachFeedback
import com.example.chess.coach.CoachQueryType
import com.example.chess.coach.CoachRepository
import com.example.chess.coach.CoachVoiceEngine
import com.example.chess.coach.EngineCoachDavidRepository
import com.example.chess.coach.VoiceMoveParser
import com.example.chess.engine.AnalyzedMove
import com.example.chess.engine.Chess960
import com.example.chess.engine.ChessBoard
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.EngineEvaluation
import com.example.chess.engine.GameResult
import com.example.chess.engine.GameVariant
import com.example.chess.engine.Move
import com.example.chess.engine.MoveClassification
import com.example.chess.engine.OpeningBook
import com.example.chess.engine.OpeningExplorer
import com.example.chess.engine.OpeningExplorerPosition
import com.example.chess.engine.PieceColor
import com.example.chess.engine.PieceType
import com.example.chess.engine.Square
import com.example.chess.engine.TerminationReason
import com.example.chess.engine.TimeControl
import com.example.chess.engine.TimeControlCategory
import com.example.data.ChessSoundPlayer
import com.example.data.MatchStakes
import com.example.data.RatingCalculator
import com.example.data.SoundEffect
import com.example.data.SoundPack
import com.example.data.bluetooth.BluetoothChessManager
import com.example.data.bluetooth.BtConnectionState
import com.example.data.bluetooth.BtDeviceInfo
import com.example.data.bluetooth.BtPacket
import com.example.data.local.MatchHistoryEntity
import com.example.data.local.OngoingGameEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.notifications.ChessMoveNotifier
import com.example.data.repository.ChessRepository
import com.example.ui.components.CastleDirectionGuide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.random.Random

enum class PlayOpponentMode(val label: String) {
    VS_AI("vs Engine AI"),
    PASS_AND_PLAY("Pass & Play Friend"),
    BLUETOOTH_FRIEND("Bluetooth Friend"),
    ONLINE_FIRESTORE("Online 1v1 Cloud"),
    SPECTATOR("Spectate AI Clash"),
    TOURNAMENT("Tournament Round")
}

data class GameSetupConfig(
    val opponentMode: PlayOpponentMode = PlayOpponentMode.VS_AI,
    val variant: GameVariant = GameVariant.STANDARD,
    val timeControl: TimeControl = TimeControl.PRESETS[5], // 10+0 Rapid
    val aiSkillLevel: Int = 4, // 1..8
    val chosenColor: PieceColor? = PieceColor.WHITE, // null = random
    val chess960Position: Int? = null, // null = random 0..959
    val customOpponentName: String? = null,
    val customOpponentRating: Int? = null,
    val tournamentId: Long? = null,
    val tournamentMatchId: Long? = null,
    val coachDavidEnabled: Boolean = false,
    val isRated: Boolean = true,
    val isBlindMode: Boolean = false,
    val initialFen: String? = null,
    val initialSanMoves: List<String> = emptyList(),
    val initialWhiteTimeMs: Long? = null,
    val initialBlackTimeMs: Long? = null,
    val onlineRoomId: String? = null,
    val onlineOpponentUid: String? = null
)

data class ChatMessage(
    val sender: String,
    val text: String,
    val isSelf: Boolean
)

data class PendingPromotion(
    val from: Int,
    val to: Int
)

data class ConditionalMoveRule(
    val id: Long,
    val expectedOpponentUci: String,
    val expectedOpponentSan: String,
    val responseUci: String,
    val responseSan: String
)

data class ActiveGameState(
    val config: GameSetupConfig = GameSetupConfig(),
    val board: ChessBoard = ChessBoard.standard(),
    val startFen: String = ChessBoard.STANDARD_FEN,
    val chess960Pos: Int = Chess960.STANDARD_POSITION_NUMBER,
    val playerSide: PieceColor? = PieceColor.WHITE,
    val whiteName: String = "You",
    val blackName: String = "Engine Lv.4 (1400)",
    val whiteRating: Int = 1200,
    val blackRating: Int = 1400,
    val whiteTimeMs: Long = 600_000L,
    val blackTimeMs: Long = 600_000L,
    val flipped: Boolean = false,
    val selectedSquare: Int? = null,
    val legalMovesForSelected: List<Move> = emptyList(),
    val lastMoveFrom: Int? = null,
    val lastMoveTo: Int? = null,
    val sanHistory: List<String> = emptyList(),
    val boardHistory: List<ChessBoard> = listOf(ChessBoard.standard()),
    val moveSquaresHistory: List<Pair<Int, Int>> = emptyList(),
    val moveUciHistory: List<String> = emptyList(),
    val reviewPly: Int? = null,
    val moveStartTimestampMs: Long = System.currentTimeMillis(),
    val gameStartTimestampMs: Long = System.currentTimeMillis(),
    val result: GameResult = GameResult.IN_PROGRESS,
    val termination: TerminationReason = TerminationReason.NONE,
    val openingEco: String = "A00",
    val openingName: String = "Starting Position",
    val isAiThinking: Boolean = false,
    val statusMessage: String = "",
    val pendingPromotion: PendingPromotion? = null,
    val savedMatchId: Long? = null,
    val autoSavedHistoryId: Long? = null,
    val restoredFromCheckpoint: Boolean = false,
    val chatMessages: List<ChatMessage> = emptyList(),
    val drawOfferedByOpponent: Boolean = false,
    val coachFeedback: CoachFeedback? = null,
    val isCoachAnalyzing: Boolean = false,
    val showCoachArrow: Boolean = false,
    val coachArrowFrom: Int? = null,
    val coachArrowTo: Int? = null,
    // Fischer Chess960 Castling Direction Guide (auto-off after castling)
    val whiteHasCastled: Boolean = false,
    val blackHasCastled: Boolean = false,
    val showCastleGuide: Boolean = true,
    val castleGuides: List<CastleDirectionGuide> = emptyList(),
    // Match Rating Stakes & Post-game Performance
    val preMatchStakes: MatchStakes? = null,
    val whiteRatingDelta: Int? = null,
    val blackRatingDelta: Int? = null,
    val postGameAccuracy: Double? = null,
    val postGamePerfRating: Int? = null,
    // Conditional Moves
    val conditionalMoves: List<ConditionalMoveRule> = emptyList(),
    val conditionalStatusNotice: String? = null,
    // Bluetooth Friend state
    val btConnectionState: BtConnectionState = BtConnectionState.IDLE,
    val btStatusText: String = "Ready for Bluetooth match",
    val btPeerName: String? = null,
    val btDevices: List<BtDeviceInfo> = emptyList(),
    // Coach David Voice & Blind Audio Chess
    val isVoiceSpeaking: Boolean = false,
    val blindfoldHidePieces: Boolean = false,
    val blindAnnouncement: String = "",
    val blindSpeechRate: Float = 1.0f,
    // Live In-Game Analysis & Opening Explorer
    val isLiveAnalysisEnabled: Boolean = false,
    val isLiveEvalRunning: Boolean = false,
    val liveEval: EngineEvaluation? = null,
    val liveAnalyzedMoves: List<AnalyzedMove> = emptyList(),
    val showOpeningExplorer: Boolean = false,
    val openingExplorerPosition: OpeningExplorerPosition? = null,
    val isClockPaused: Boolean = false,
    val isCurrentMatchFavourite: Boolean = false,
    val pendingConfirmMove: Move? = null,
    // Online 1v1 Cloud Room state
    val onlineRoomCode: String? = null,
    val onlineRoomStatus: String? = null
) {
    val displayedPly: Int
        get() = (reviewPly ?: sanHistory.size).coerceIn(0, (boardHistory.size - 1).coerceAtLeast(0))

    val isReviewingHistory: Boolean
        get() = reviewPly != null && reviewPly < sanHistory.size

    val displayedBoard: ChessBoard
        get() = boardHistory.getOrNull(displayedPly) ?: board

    val displayedLastMoveFrom: Int?
        get() = if (displayedPly == 0) null
        else moveSquaresHistory.getOrNull(displayedPly - 1)?.first
            ?: if (!isReviewingHistory) lastMoveFrom else null

    val displayedLastMoveTo: Int?
        get() = if (displayedPly == 0) null
        else moveSquaresHistory.getOrNull(displayedPly - 1)?.second
            ?: if (!isReviewingHistory) lastMoveTo else null
}

class GameViewModel(
    private val repository: ChessRepository,
    private val soundPlayer: ChessSoundPlayer,
    private val coachRepository: CoachRepository = EngineCoachDavidRepository(),
    moveNotifier: ChessMoveNotifier? = null
) : ViewModel() {

    private val engine = ChessEngine()
    private val _state = MutableStateFlow(ActiveGameState())
    val state: StateFlow<ActiveGameState> = _state.asStateFlow()

    private var clockJob: Job? = null
    private var aiJob: Job? = null
    private var coachJob: Job? = null
    private var liveEvalJob: Job? = null
    private var conditionalJob: Job? = null
    private var btObserverJob: Job? = null
    private var voiceObserverJob: Job? = null
    private var startGameJob: Job? = null
    private val persistMutex = Mutex()

    @Volatile
    private var isAppInForeground: Boolean = true

    @Volatile
    private var lastClockTickMs: Long = System.currentTimeMillis()

    private var soundEnabled: Boolean = true
    private var soundVolume: Float = 0.85f
    private var soundPack: SoundPack = SoundPack.CLASSIC_WOOD
    private var vibrationEnabled: Boolean = true
    private var backgroundNotificationsEnabled: Boolean = true
    private var autoPromoteQueen: Boolean = false
    private var coachVoiceEnabled: Boolean = true
    private var confirmMoveBeforeSending: Boolean = false
    private var lowTimeAlertedWhite: Boolean = false
    private var lowTimeAlertedBlack: Boolean = false

    private var bluetoothManager: BluetoothChessManager? = null
    private var coachVoiceEngine: CoachVoiceEngine? = null
    private var chessMoveNotifier: ChessMoveNotifier = moveNotifier ?: ChessMoveNotifier()
    private val ruleIdSeq = AtomicLong(1L)

    private var currentOnlineUid: String? = null
    private var onPushOnlineMove: (
        (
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
        ) -> Unit
    )? = null
    private var onFinishOnlineRoom: (
        (
            roomId: String,
            result: GameResult,
            termination: String,
            winnerUid: String
        ) -> Unit
    )? = null

    init {
        initializeOrRestoreSession()
    }

    fun attachPlatformServices(
        bluetooth: BluetoothChessManager?,
        voiceEngine: CoachVoiceEngine?,
        notifier: ChessMoveNotifier? = null
    ) {
        if (notifier != null) {
            chessMoveNotifier = notifier
            notifier.setAppForeground(isAppInForeground)
            notifier.configure(backgroundNotificationsEnabled, vibrationEnabled)
        }
        if (bluetooth != null && bluetoothManager !== bluetooth) {
            bluetoothManager = bluetooth
            btObserverJob?.cancel()
            btObserverJob = viewModelScope.launch {
                launch {
                    bluetooth.connectionState.collect { st ->
                        _state.update { it.copy(btConnectionState = st) }
                    }
                }
                launch {
                    bluetooth.statusText.collect { txt ->
                        _state.update { it.copy(btStatusText = txt) }
                    }
                }
                launch {
                    bluetooth.connectedPeerName.collect { peer ->
                        _state.update { it.copy(btPeerName = peer) }
                    }
                }
                launch {
                    bluetooth.devices.collect { devs ->
                        _state.update { it.copy(btDevices = devs) }
                    }
                }
                launch {
                    bluetooth.incomingPackets.collect { packet ->
                        handleIncomingBluetoothPacket(packet)
                    }
                }
            }
        }

        if (voiceEngine != null && coachVoiceEngine !== voiceEngine) {
            coachVoiceEngine = voiceEngine
            voiceObserverJob?.cancel()
            voiceObserverJob = viewModelScope.launch {
                voiceEngine.isSpeaking.collect { speaking ->
                    _state.update { it.copy(isVoiceSpeaking = speaking) }
                }
            }
        }
    }

    fun attachOnlineRoomBridge(
        uid: String?,
        onPushMove: (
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
        ) -> Unit,
        onFinishRoom: (
            roomId: String,
            result: GameResult,
            termination: String,
            winnerUid: String
        ) -> Unit
    ) {
        currentOnlineUid = uid
        onPushOnlineMove = onPushMove
        onFinishOnlineRoom = onFinishRoom
    }

    fun syncPreferences(
        sound: Boolean,
        autoQueen: Boolean,
        voiceEnabled: Boolean = coachVoiceEnabled,
        volume: Float = soundVolume,
        pack: SoundPack = soundPack,
        vibration: Boolean = vibrationEnabled,
        notificationsEnabled: Boolean = backgroundNotificationsEnabled,
        confirmMove: Boolean = confirmMoveBeforeSending
    ) {
        soundEnabled = sound
        soundVolume = volume
        soundPack = pack
        vibrationEnabled = vibration
        backgroundNotificationsEnabled = notificationsEnabled
        soundPlayer.configure(volume, pack, vibration)
        chessMoveNotifier.configure(notificationsEnabled, vibration)
        autoPromoteQueen = autoQueen
        coachVoiceEnabled = voiceEnabled
        confirmMoveBeforeSending = confirmMove
        if (!voiceEnabled) {
            coachVoiceEngine?.stop()
        }
    }

    private fun initializeOrRestoreSession() {
        startGameJob?.cancel()
        startGameJob = viewModelScope.launch {
            val saved = try {
                repository.getOngoingGameOnce()
            } catch (_: Throwable) {
                null
            }
            if (saved != null && (saved.movesUciCsv.isNotBlank() || saved.startFen != ChessBoard.STANDARD_FEN) && restoreFromOngoingEntity(saved)) {
                return@launch
            }
            launchNewGameInternal(GameSetupConfig())
        }
    }

    private suspend fun restoreFromOngoingEntity(saved: OngoingGameEntity): Boolean {
        val variant = runCatching { GameVariant.valueOf(saved.variant) }.getOrDefault(GameVariant.STANDARD)
        val oppMode = runCatching { PlayOpponentMode.valueOf(saved.opponentMode) }.getOrDefault(PlayOpponentMode.VS_AI)
        val pSide = saved.playerSide?.let { s -> runCatching { PieceColor.valueOf(s) }.getOrNull() }
        val tc = TimeControl.fromLabel(saved.timeControlLabel)

        val startBoard = runCatching { ChessBoard.fromFen(saved.startFen, variant, saved.chess960Pos) }
            .getOrElse {
                if (variant == GameVariant.FISCHER960) ChessBoard.fischer960(saved.chess960Pos) else ChessBoard.standard()
            }

        val uciList = saved.movesUciCsv.split("|").filter { it.isNotBlank() }
        val boards = mutableListOf(startBoard)
        val sans = mutableListOf<String>()
        val squares = mutableListOf<Pair<Int, Int>>()
        var curBoard = startBoard

        for (uci in uciList) {
            val legal = curBoard.generateLegalMoves()
            val move = legal.firstOrNull { it.toUci() == uci } ?: break
            val san = curBoard.toSan(move, legal)
            curBoard = curBoard.makeMove(move)
            boards.add(curBoard)
            sans.add(san)
            squares.add(move.from to move.to)
        }

        val hasCustomStartFen = saved.startFen != ChessBoard.STANDARD_FEN && variant != GameVariant.FISCHER960
        if (sans.isEmpty() && !hasCustomStartFen) return false
        val (termResult, termReason) = curBoard.evaluateTermination()
        if (termResult != GameResult.IN_PROGRESS) {
            repository.clearOngoingGame()
            return false
        }

        val config = GameSetupConfig(
            opponentMode = oppMode,
            variant = variant,
            timeControl = tc,
            aiSkillLevel = saved.aiSkillLevel.coerceIn(1, 8),
            chosenColor = pSide,
            chess960Position = saved.chess960Pos,
            customOpponentName = when (pSide) {
                PieceColor.BLACK -> saved.whiteName
                else -> saved.blackName
            },
            customOpponentRating = when (pSide) {
                PieceColor.BLACK -> saved.whiteRating
                else -> saved.blackRating
            },
            coachDavidEnabled = saved.coachDavidEnabled,
            isRated = saved.isRated,
            isBlindMode = saved.isBlindMode,
            initialFen = saved.startFen.takeIf { hasCustomStartFen }
        )

        val (eco, openName) = OpeningBook.identifyOpening(sans, variant, saved.chess960Pos)
        val wCastled = curBoard.whiteCastleKingsideRookFile < 0 && curBoard.whiteCastleQueensideRookFile < 0
        val bCastled = curBoard.blackCastleKingsideRookFile < 0 && curBoard.blackCastleQueensideRookFile < 0
        val guides = computeCastleGuides(curBoard, wCastled, bCastled, pSide, enabled = true)

        val profile = repository.profileFlow.first() ?: PlayerProfileEntity()
        val formatKey = if (variant == GameVariant.FISCHER960) "FISCHER960" else tc.category.name
        val formatGames = gamesForFormat(profile, formatKey)
        val oppRating = if (pSide == PieceColor.BLACK) saved.whiteRating else saved.blackRating
        val playerRating = if (pSide == PieceColor.BLACK) saved.blackRating else saved.whiteRating
        val stakes = if (saved.isRated && oppMode != PlayOpponentMode.SPECTATOR && oppMode != PlayOpponentMode.PASS_AND_PLAY) {
            RatingCalculator.calculateExpectedStakes(playerRating, oppRating, formatGames)
        } else null

        val existingFav = saved.autoSavedHistoryId?.let { id ->
            try { repository.getMatchById(id)?.isFavourite } catch (_: Throwable) { null }
        } ?: false

        lastClockTickMs = System.currentTimeMillis()
        _state.update { prev ->
            prev.copy(
                config = config,
                board = curBoard,
                startFen = saved.startFen,
                chess960Pos = saved.chess960Pos,
                playerSide = pSide,
                whiteName = saved.whiteName,
                blackName = saved.blackName,
                whiteRating = saved.whiteRating,
                blackRating = saved.blackRating,
                whiteTimeMs = saved.whiteTimeMs.coerceAtLeast(1000L),
                blackTimeMs = saved.blackTimeMs.coerceAtLeast(1000L),
                flipped = saved.flipped,
                selectedSquare = null,
                legalMovesForSelected = emptyList(),
                lastMoveFrom = squares.lastOrNull()?.first,
                lastMoveTo = squares.lastOrNull()?.second,
                sanHistory = sans,
                boardHistory = boards,
                moveSquaresHistory = squares,
                moveUciHistory = uciList.take(sans.size),
                reviewPly = null,
                gameStartTimestampMs = saved.gameStartTimestampMs,
                result = termResult,
                termination = termReason,
                openingEco = eco,
                openingName = openName,
                isAiThinking = false,
                statusMessage = "Resumed open match (${sans.size} moves)",
                pendingPromotion = null,
                pendingConfirmMove = null,
                savedMatchId = null,
                autoSavedHistoryId = saved.autoSavedHistoryId,
                isCurrentMatchFavourite = existingFav,
                restoredFromCheckpoint = true,
                whiteHasCastled = wCastled,
                blackHasCastled = bCastled,
                showCastleGuide = true,
                castleGuides = guides,
                preMatchStakes = stakes,
                isLiveAnalysisEnabled = saved.isLiveAnalysisEnabled,
                chatMessages = listOf(
                    ChatMessage(
                        sender = "Arbiter",
                        text = "Open match restored cleanly (${sans.size} plies · $eco $openName).",
                        isSelf = false
                    )
                )
            )
        }
        startClockLoop()
        maybeTriggerAiTurn()
        if (saved.isLiveAnalysisEnabled) {
            refreshAllLiveAnalysis()
        }
        return true
    }

    fun startNewGame(config: GameSetupConfig) {
        val previous = _state.value
        clockJob?.cancel()
        aiJob?.cancel()
        coachJob?.cancel()
        liveEvalJob?.cancel()
        conditionalJob?.cancel()
        startGameJob?.cancel()
        lowTimeAlertedWhite = false
        lowTimeAlertedBlack = false

        startGameJob = viewModelScope.launch {
            val prevTournamentMatchId = previous.config.tournamentMatchId
            if (previous.result == GameResult.IN_PROGRESS &&
                prevTournamentMatchId != null &&
                previous.sanHistory.isNotEmpty()
            ) {
                try {
                    repository.saveTournamentMatchProgress(
                        tournamentMatchId = prevTournamentMatchId,
                        boardFen = previous.board.toFen(),
                        movesSan = previous.sanHistory,
                        whiteTimeMs = previous.whiteTimeMs,
                        blackTimeMs = previous.blackTimeMs
                    )
                } catch (_: Throwable) {
                }
            } else if (previous.result == GameResult.IN_PROGRESS &&
                previous.sanHistory.isNotEmpty() &&
                previous.savedMatchId == null &&
                previous.config.opponentMode != PlayOpponentMode.SPECTATOR
            ) {
                persistMatchSnapshot(
                    cur = previous,
                    result = GameResult.IN_PROGRESS,
                    terminationLabel = "Saved Early",
                    isRated = false,
                    accuracyPercent = 0.0,
                    existingMatchId = previous.autoSavedHistoryId
                )
            }
            try {
                repository.clearOngoingGame()
            } catch (_: Throwable) {
            }
            launchNewGameInternal(config)
        }
    }

    private suspend fun launchNewGameInternal(config: GameSetupConfig) {

            val profile = try {
                repository.profileFlow.first()
            } catch (_: Throwable) {
                null
            } ?: PlayerProfileEntity()
            val pos960 = if (config.variant == GameVariant.FISCHER960) {
                config.chess960Position?.coerceIn(0, 959) ?: Chess960.randomPositionNumber()
            } else {
                Chess960.STANDARD_POSITION_NUMBER
            }
            val startBoard = if (!config.initialFen.isNullOrBlank()) {
                runCatching { ChessBoard.fromFen(config.initialFen, config.variant, pos960) }
                    .getOrElse {
                        if (config.variant == GameVariant.FISCHER960) ChessBoard.fischer960(pos960) else ChessBoard.standard()
                    }
            } else if (config.variant == GameVariant.FISCHER960) {
                ChessBoard.fischer960(pos960)
            } else {
                ChessBoard.standard()
            }
            val startFen = startBoard.toFen()

            val boardList = mutableListOf(startBoard)
            val validSans = mutableListOf<String>()
            val validSquares = mutableListOf<Pair<Int, Int>>()
            val validUcis = mutableListOf<String>()
            var activeBoard = startBoard
            for (sanToken in config.initialSanMoves) {
                val mv = activeBoard.parseSan(sanToken) ?: break
                validSans.add(activeBoard.toSan(mv))
                validSquares.add(mv.from to mv.to)
                validUcis.add(mv.toUci())
                activeBoard = activeBoard.makeMove(mv)
                boardList.add(activeBoard)
            }

            val humanSide: PieceColor? = when (config.opponentMode) {
                PlayOpponentMode.PASS_AND_PLAY, PlayOpponentMode.SPECTATOR -> null
                PlayOpponentMode.VS_AI,
                PlayOpponentMode.TOURNAMENT,
                PlayOpponentMode.BLUETOOTH_FRIEND,
                PlayOpponentMode.ONLINE_FIRESTORE ->
                    config.chosenColor ?: if (Random.nextBoolean()) PieceColor.WHITE else PieceColor.BLACK
            }

            val formatKey = if (config.variant == GameVariant.FISCHER960) "FISCHER960" else config.timeControl.category.name
            val playerRating = ratingForFormat(profile, formatKey)
            val formatGames = gamesForFormat(profile, formatKey)

            val oppElo = config.customOpponentRating ?: when (config.opponentMode) {
                PlayOpponentMode.BLUETOOTH_FRIEND,
                PlayOpponentMode.ONLINE_FIRESTORE,
                PlayOpponentMode.PASS_AND_PLAY -> playerRating
                else -> RatingCalculator.eloForSkillLevel(config.aiSkillLevel)
            }
            val oppTitle = config.customOpponentName ?: when (config.opponentMode) {
                PlayOpponentMode.BLUETOOTH_FRIEND -> _state.value.btPeerName ?: "Bluetooth Friend"
                PlayOpponentMode.ONLINE_FIRESTORE -> "Online Challenger"
                PlayOpponentMode.PASS_AND_PLAY -> "Local Friend"
                else -> "Grandmaster AI Lv.${config.aiSkillLevel}"
            }

            val (wName, bName, wRating, bRating) = when (config.opponentMode) {
                PlayOpponentMode.PASS_AND_PLAY -> listOf(profile.username, oppTitle, playerRating.toString(), oppElo.toString())
                PlayOpponentMode.SPECTATOR -> listOf("AlphaEngine A", "AlphaEngine B", "2250", "2250")
                PlayOpponentMode.VS_AI,
                PlayOpponentMode.TOURNAMENT,
                PlayOpponentMode.BLUETOOTH_FRIEND,
                PlayOpponentMode.ONLINE_FIRESTORE -> {
                    if (humanSide == PieceColor.WHITE) {
                        listOf(profile.username, oppTitle, playerRating.toString(), oppElo.toString())
                    } else {
                        listOf(oppTitle, profile.username, oppElo.toString(), playerRating.toString())
                    }
                }
            }

            val stakes = if (config.isRated &&
                config.opponentMode != PlayOpponentMode.SPECTATOR &&
                config.opponentMode != PlayOpponentMode.PASS_AND_PLAY
            ) {
                RatingCalculator.calculateExpectedStakes(playerRating, oppElo, formatGames)
            } else null

            val initialMs = if (config.timeControl.isUntimed) 0L else config.timeControl.initialSeconds * 1000L
            val resolvedWhiteMs = config.initialWhiteTimeMs ?: initialMs
            val resolvedBlackMs = config.initialBlackTimeMs ?: initialMs
            val now = System.currentTimeMillis()
            val (eco, openName) = OpeningBook.identifyOpening(validSans, config.variant, pos960)
            val wCastled = activeBoard.whiteCastleKingsideRookFile < 0 && activeBoard.whiteCastleQueensideRookFile < 0
            val bCastled = activeBoard.blackCastleKingsideRookFile < 0 && activeBoard.blackCastleQueensideRookFile < 0
            val initialGuides = computeCastleGuides(
                board = activeBoard,
                whiteHasCastled = wCastled,
                blackHasCastled = bCastled,
                targetSide = humanSide,
                enabled = true
            )

            val initialCoach = if (config.coachDavidEnabled) {
                CoachFeedback(
                    headline = "Coach David Active",
                    message = "Coach David: Training mode on for ${config.variant.displayName} (${config.timeControl.label}). Play a move or tap Hint, Top 3 Moves, Threats, Lesson, or Plan!",
                    evalFormatted = "+0.00",
                    centipawnsWhite = 0,
                    mateIn = null,
                    bestMoveSan = "",
                    phaseTitle = "Opening"
                )
            } else null

            _state.update { prev ->
                prev.copy(
                    config = config,
                    board = activeBoard,
                    startFen = startFen,
                    chess960Pos = pos960,
                    playerSide = humanSide,
                    whiteName = wName,
                    blackName = bName,
                    whiteRating = wRating.toInt(),
                    blackRating = bRating.toInt(),
                    whiteTimeMs = resolvedWhiteMs,
                    blackTimeMs = resolvedBlackMs,
                    flipped = humanSide == PieceColor.BLACK,
                    selectedSquare = null,
                    legalMovesForSelected = emptyList(),
                    lastMoveFrom = validSquares.lastOrNull()?.first,
                    lastMoveTo = validSquares.lastOrNull()?.second,
                    sanHistory = validSans,
                    boardHistory = boardList,
                    moveSquaresHistory = validSquares,
                    moveUciHistory = validUcis,
                    reviewPly = null,
                    moveStartTimestampMs = now,
                    gameStartTimestampMs = now,
                    result = GameResult.IN_PROGRESS,
                    termination = TerminationReason.NONE,
                    openingEco = eco,
                    openingName = openName,
                    isAiThinking = false,
                    statusMessage = if (config.initialFen != null) "Loaded custom FEN position" else "",
                    pendingPromotion = null,
                    pendingConfirmMove = null,
                    savedMatchId = null,
                    autoSavedHistoryId = null,
                    isCurrentMatchFavourite = false,
                    restoredFromCheckpoint = false,
                    drawOfferedByOpponent = false,
                    coachFeedback = initialCoach,
                    isCoachAnalyzing = false,
                    showCoachArrow = false,
                    coachArrowFrom = null,
                    coachArrowTo = null,
                    whiteHasCastled = wCastled,
                    blackHasCastled = bCastled,
                    showCastleGuide = true,
                    castleGuides = initialGuides,
                    preMatchStakes = stakes,
                    whiteRatingDelta = null,
                    blackRatingDelta = null,
                    postGameAccuracy = null,
                    postGamePerfRating = null,
                    conditionalMoves = emptyList(),
                    conditionalStatusNotice = null,
                    isLiveEvalRunning = false,
                    liveEval = null,
                    liveAnalyzedMoves = emptyList(),
                    isClockPaused = false,
                    blindfoldHidePieces = false,
                    onlineRoomCode = if (config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE) {
                        config.onlineRoomId ?: prev.onlineRoomCode
                    } else null,
                    onlineRoomStatus = if (config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE) {
                        if (config.onlineOpponentUid.isNullOrBlank()) "waiting" else "active"
                    } else null,
                    blindAnnouncement = if (config.isBlindMode) {
                        val sideLabel = if (humanSide == PieceColor.BLACK) "Black" else "White"
                        "Blind Audio Chess started. You play $sideLabel against $oppTitle. Use Voice Move, Piece Selector, or tap any square to hear it."
                    } else "",
                    chatMessages = listOf(
                        ChatMessage(
                            sender = "Arbiter",
                            text = when {
                                config.isBlindMode ->
                                    "Blind Audio Chess active (${config.variant.displayName}, ${config.timeControl.label}). Voice narration & TalkBack enabled."
                                config.opponentMode == PlayOpponentMode.TOURNAMENT ->
                                    "Tournament Table live (${config.variant.displayName}, ${config.timeControl.label})."
                                config.opponentMode == PlayOpponentMode.BLUETOOTH_FRIEND ->
                                    "Bluetooth match live (${config.variant.displayName}, ${config.timeControl.label})."
                                config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE ->
                                    if (config.onlineOpponentUid.isNullOrBlank()) {
                                        "Online 1v1 Room ${config.onlineRoomId ?: ""} created. Share code with a friend!"
                                    } else {
                                        "Online 1v1 Room ${config.onlineRoomId ?: ""} connected (${config.variant.displayName}, ${config.timeControl.label})."
                                    }
                                config.variant == GameVariant.FISCHER960 ->
                                    "Chess960 Position #$pos960 initialized. Arrows show castling targets until you castle!"
                                else ->
                                    "${config.timeControl.label} ${if (config.timeControl.isUntimed) "" else config.timeControl.category.displayName} ${if (config.isRated) "Rated" else "Casual"} match started."
                            },
                            isSelf = false
                        )
                    )
                )
            }

            if (config.isBlindMode) {
                coachVoiceEngine?.setSpeechRate(_state.value.blindSpeechRate)
                coachVoiceEngine?.speak(_state.value.blindAnnouncement, skipFormatting = true)
            } else if (initialCoach != null && coachVoiceEnabled) {
                coachVoiceEngine?.speak(initialCoach.message)
            }

            if (config.initialFen != null) {
                scheduleAutoSaveAndCheckpoint(_state.value)
            }
            startClockLoop()
            maybeTriggerAiTurn()
    }

    fun onAppBackgrounded() {
        isAppInForeground = false
        soundPlayer.setAppForeground(false)
        chessMoveNotifier.setAppForeground(false)
        val cur = _state.value
        if (cur.result == GameResult.IN_PROGRESS && (cur.sanHistory.isNotEmpty() || cur.config.initialFen != null)) {
            scheduleAutoSaveAndCheckpoint(cur)
        }
    }

    fun onAppForegrounded() {
        isAppInForeground = true
        soundPlayer.setAppForeground(true)
        chessMoveNotifier.setAppForeground(true)
        lastClockTickMs = System.currentTimeMillis()
        val cur = _state.value
        if (cur.result == GameResult.IN_PROGRESS) {
            if (clockJob?.isActive != true) {
                startClockLoop()
            }
            val aiShouldAct = when (cur.config.opponentMode) {
                PlayOpponentMode.SPECTATOR -> true
                PlayOpponentMode.VS_AI, PlayOpponentMode.TOURNAMENT -> cur.board.sideToMove != cur.playerSide
                else -> false
            }
            if (aiShouldAct && aiJob?.isActive != true && !cur.isClockPaused) {
                _state.update { it.copy(isAiThinking = false) }
                maybeTriggerAiTurn()
            }
        }
    }

    fun clearRestoredFlag() {
        if (_state.value.restoredFromCheckpoint) {
            _state.update { it.copy(restoredFromCheckpoint = false) }
        }
    }

    fun detachDeletedMatch(matchId: Long) {
        _state.update { cur ->
            if (cur.autoSavedHistoryId == matchId || cur.savedMatchId == matchId) {
                cur.copy(
                    autoSavedHistoryId = if (cur.autoSavedHistoryId == matchId) null else cur.autoSavedHistoryId,
                    savedMatchId = if (cur.savedMatchId == matchId) null else cur.savedMatchId
                )
            } else cur
        }
    }

    fun resumeFromMatchHistory(match: MatchHistoryEntity): Boolean {
        if (match.result != GameResult.IN_PROGRESS.name) return false
        val sanTokens = match.movesSanCsv.split("|").filter { it.isNotBlank() }
        if (sanTokens.isEmpty()) return false
        val variant = runCatching { GameVariant.valueOf(match.variant) }.getOrDefault(GameVariant.STANDARD)
        val startBoard = runCatching { ChessBoard.fromFen(match.startFen, variant, match.chess960Position) }
            .getOrElse { ChessBoard.standard() }

        val boards = mutableListOf(startBoard)
        val ucis = mutableListOf<String>()
        val squares = mutableListOf<Pair<Int, Int>>()
        val sans = mutableListOf<String>()
        var curBoard = startBoard

        for (san in sanTokens) {
            val legal = curBoard.generateLegalMoves()
            val cleanTarget = san.trim()
            val found = legal.firstOrNull { curBoard.toSan(it, legal) == cleanTarget } ?: break
            curBoard = curBoard.makeMove(found)
            boards.add(curBoard)
            ucis.add(found.toUci())
            squares.add(found.from to found.to)
            sans.add(cleanTarget)
        }
        if (sans.isEmpty()) return false

        clockJob?.cancel()
        aiJob?.cancel()
        coachJob?.cancel()
        liveEvalJob?.cancel()
        conditionalJob?.cancel()
        startGameJob?.cancel()

        val playerSide = when (match.playerSide) {
            "WHITE" -> PieceColor.WHITE
            "BLACK" -> PieceColor.BLACK
            else -> null
        }
        val oppMode = if (playerSide == null) PlayOpponentMode.PASS_AND_PLAY else PlayOpponentMode.VS_AI
        val tc = TimeControl.fromLabel(match.timeControlLabel)
        val oppRating = if (playerSide == PieceColor.BLACK) match.whiteRatingBefore else match.blackRatingBefore
        val oppName = if (playerSide == PieceColor.BLACK) match.whiteName else match.blackName
        val config = GameSetupConfig(
            opponentMode = oppMode,
            variant = variant,
            timeControl = tc,
            aiSkillLevel = RatingCalculator.skillLevelForElo(oppRating),
            chosenColor = playerSide,
            chess960Position = match.chess960Position,
            customOpponentName = oppName,
            customOpponentRating = oppRating,
            isRated = false,
            initialFen = match.startFen.takeIf { it != ChessBoard.STANDARD_FEN && variant != GameVariant.FISCHER960 }
        )
        val wCastled = curBoard.whiteCastleKingsideRookFile < 0 && curBoard.whiteCastleQueensideRookFile < 0
        val bCastled = curBoard.blackCastleKingsideRookFile < 0 && curBoard.blackCastleQueensideRookFile < 0
        val (termResult, termReason) = curBoard.evaluateTermination()
        lastClockTickMs = System.currentTimeMillis()
        _state.update { prev ->
            prev.copy(
                config = config,
                board = curBoard,
                startFen = match.startFen,
                chess960Pos = match.chess960Position,
                playerSide = playerSide,
                whiteName = match.whiteName,
                blackName = match.blackName,
                whiteRating = match.whiteRatingBefore,
                blackRating = match.blackRatingBefore,
                whiteTimeMs = tc.initialSeconds * 1000L,
                blackTimeMs = tc.initialSeconds * 1000L,
                flipped = playerSide == PieceColor.BLACK,
                selectedSquare = null,
                legalMovesForSelected = emptyList(),
                lastMoveFrom = squares.lastOrNull()?.first,
                lastMoveTo = squares.lastOrNull()?.second,
                sanHistory = sans,
                boardHistory = boards,
                moveSquaresHistory = squares,
                moveUciHistory = ucis,
                reviewPly = null,
                result = termResult,
                termination = termReason,
                openingEco = match.openingEco,
                openingName = match.openingName,
                isAiThinking = false,
                pendingConfirmMove = null,
                savedMatchId = null,
                autoSavedHistoryId = match.id,
                isCurrentMatchFavourite = match.isFavourite,
                restoredFromCheckpoint = false,
                whiteHasCastled = wCastled,
                blackHasCastled = bCastled,
                castleGuides = computeCastleGuides(curBoard, wCastled, bCastled, playerSide, prev.showCastleGuide),
                statusMessage = "Resumed from Match History (${sans.size} moves)"
            )
        }
        scheduleAutoSaveAndCheckpoint(_state.value)
        startClockLoop()
        maybeTriggerAiTurn()
        return true
    }

    fun toggleClockPaused() {
        val cur = _state.value
        if (cur.result != GameResult.IN_PROGRESS) return
        val nextPaused = !cur.isClockPaused
        if (nextPaused) {
            aiJob?.cancel()
            coachVoiceEngine?.stop()
        } else {
            lastClockTickMs = System.currentTimeMillis()
        }
        _state.update { state ->
            state.copy(
                isClockPaused = nextPaused,
                isAiThinking = if (nextPaused) false else state.isAiThinking,
                selectedSquare = if (nextPaused) null else state.selectedSquare,
                legalMovesForSelected = if (nextPaused) emptyList() else state.legalMovesForSelected,
                statusMessage = if (nextPaused) "Game paused — tap Resume to continue" else "Game resumed"
            )
        }
        scheduleAutoSaveAndCheckpoint(_state.value)
        if (!nextPaused) {
            maybeTriggerAiTurn()
        }
    }

    fun setGamePaused(paused: Boolean) {
        if (_state.value.isClockPaused != paused) {
            toggleClockPaused()
        }
    }

    fun addBonusClockSeconds(seconds: Long = 15L) {
        if (seconds <= 0L) return
        _state.update { cur ->
            if (cur.result != GameResult.IN_PROGRESS || cur.config.timeControl.isUntimed) return@update cur
            val targetSide = cur.playerSide ?: cur.board.sideToMove
            if (targetSide == PieceColor.WHITE) {
                cur.copy(
                    whiteTimeMs = cur.whiteTimeMs + seconds * 1000L,
                    statusMessage = "+${seconds}s added to White clock"
                )
            } else {
                cur.copy(
                    blackTimeMs = cur.blackTimeMs + seconds * 1000L,
                    statusMessage = "+${seconds}s added to Black clock"
                )
            }
        }
    }

    fun updateTimeControlForActiveMatch(tc: TimeControl) {
        val cur = _state.value
        if (cur.result != GameResult.IN_PROGRESS) return
        val newMs = if (tc.isUntimed) 0L else tc.initialSeconds * 1000L
        lowTimeAlertedWhite = false
        lowTimeAlertedBlack = false
        lastClockTickMs = System.currentTimeMillis()
        _state.update { state ->
            state.copy(
                config = state.config.copy(timeControl = tc),
                whiteTimeMs = newMs,
                blackTimeMs = newMs,
                isClockPaused = false,
                statusMessage = if (tc.isUntimed) {
                    "Timer updated to Untimed (∞) — current position kept"
                } else {
                    "Timer updated to ${tc.label} — current position kept"
                }
            )
        }
        scheduleAutoSaveAndCheckpoint(_state.value)
        startClockLoop()
        maybeTriggerAiTurn()
    }

    private fun startClockLoop() {
        clockJob?.cancel()
        clockJob = viewModelScope.launch {
            lastClockTickMs = System.currentTimeMillis()
            while (true) {
                delay(100L)
                val now = System.currentTimeMillis()
                val rawElapsed = (now - lastClockTickMs).coerceAtLeast(0L)
                lastClockTickMs = now

                val cur = _state.value
                if (cur.result != GameResult.IN_PROGRESS) break
                if (cur.config.timeControl.isUntimed || cur.isClockPaused) {
                    continue
                }
                if (cur.config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE && cur.onlineRoomStatus == "waiting") {
                    continue
                }
                if (cur.sanHistory.isEmpty() && cur.config.opponentMode != PlayOpponentMode.SPECTATOR) {
                    continue
                }

                // Pause human clock while minimized/using other apps (non-Bluetooth / non-Online) so returning never insta-timeouts
                val isHumanTurn = cur.playerSide == null || cur.board.sideToMove == cur.playerSide
                if (!isAppInForeground && isHumanTurn &&
                    cur.config.opponentMode != PlayOpponentMode.BLUETOOTH_FRIEND &&
                    cur.config.opponentMode != PlayOpponentMode.ONLINE_FIRESTORE
                ) {
                    continue
                }

                // Cap single-tick delta across OS sleep / Doze freeze so returning never wipes out the clock
                val elapsed = if (rawElapsed > 2_500L) 200L else rawElapsed

                if (cur.board.sideToMove == PieceColor.WHITE) {
                    val remaining = (cur.whiteTimeMs - elapsed).coerceAtLeast(0L)
                    _state.update { it.copy(whiteTimeMs = remaining) }
                    if (remaining in 1L..9_999L && !lowTimeAlertedWhite &&
                        (cur.playerSide == null || cur.playerSide == PieceColor.WHITE) &&
                        cur.config.opponentMode != PlayOpponentMode.SPECTATOR
                    ) {
                        lowTimeAlertedWhite = true
                        soundPlayer.play(SoundEffect.LOW_TIME, soundEnabled, vibrate = vibrationEnabled)
                    }
                    if (remaining == 0L) {
                        finishGame(GameResult.BLACK_WIN, TerminationReason.TIMEOUT)
                        break
                    }
                } else {
                    val remaining = (cur.blackTimeMs - elapsed).coerceAtLeast(0L)
                    _state.update { it.copy(blackTimeMs = remaining) }
                    if (remaining in 1L..9_999L && !lowTimeAlertedBlack &&
                        (cur.playerSide == null || cur.playerSide == PieceColor.BLACK) &&
                        cur.config.opponentMode != PlayOpponentMode.SPECTATOR
                    ) {
                        lowTimeAlertedBlack = true
                        soundPlayer.play(SoundEffect.LOW_TIME, soundEnabled, vibrate = vibrationEnabled)
                    }
                    if (remaining == 0L) {
                        finishGame(GameResult.WHITE_WIN, TerminationReason.TIMEOUT)
                        break
                    }
                }
            }
        }
    }

    fun jumpToMovePly(ply: Int) {
        _state.update { cur ->
            val maxPly = cur.sanHistory.size
            val clamped = ply.coerceIn(0, maxPly)
            val boardAtPly = cur.boardHistory.getOrNull(clamped) ?: cur.board
            val nextExplorer = if (cur.showOpeningExplorer) {
                OpeningExplorer.lookup(boardAtPly, cur.config.variant, cur.chess960Pos)
            } else cur.openingExplorerPosition
            cur.copy(
                reviewPly = if (clamped >= maxPly) null else clamped,
                selectedSquare = null,
                legalMovesForSelected = emptyList(),
                openingExplorerPosition = nextExplorer
            )
        }
    }

    fun movePiece(fromSq: Int, toSq: Int) {
        if (fromSq == toSq) {
            onSquareTapped(fromSq)
            return
        }
        val cur = _state.value
        if (cur.isReviewingHistory) {
            _state.update { it.copy(reviewPly = null, selectedSquare = null, legalMovesForSelected = emptyList()) }
        }
        val live = _state.value
        if (live.result != GameResult.IN_PROGRESS) return
        if (live.isClockPaused) {
            _state.update { it.copy(statusMessage = "Game is paused — tap Resume to continue") }
            return
        }
        if (live.pendingPromotion != null) return
        if (live.config.opponentMode == PlayOpponentMode.SPECTATOR) return
        if (live.config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE && live.onlineRoomStatus == "waiting") {
            _state.update { it.copy(statusMessage = "Waiting for opponent to join room ${live.onlineRoomCode ?: ""}...") }
            return
        }
        if (live.playerSide != null && live.board.sideToMove != live.playerSide) return

        val piece = live.board.pieceAt(fromSq) ?: return
        if (piece.color != live.board.sideToMove) return

        val legalFrom = live.board.generateLegalMovesFrom(fromSq)
        val matching = legalFrom.filter {
            it.to == toSq || (it.isCastling && it.castleRookFrom == toSq)
        }
        if (matching.isEmpty()) return

        if (matching.size > 1 && matching.any { it.promotion != null }) {
            if (autoPromoteQueen) {
                val queenMove = matching.first { it.promotion == PieceType.QUEEN }
                submitOrQueueHumanMove(queenMove)
            } else {
                _state.update {
                    it.copy(
                        selectedSquare = fromSq,
                        legalMovesForSelected = legalFrom,
                        pendingPromotion = PendingPromotion(fromSq, matching[0].to)
                    )
                }
            }
        } else {
            submitOrQueueHumanMove(matching[0])
        }
    }

    fun onSquareTapped(sq: Int) {
        val cur = _state.value
        if (cur.isReviewingHistory) {
            _state.update { it.copy(reviewPly = null, selectedSquare = null, legalMovesForSelected = emptyList()) }
            val live = _state.value
            if (live.result == GameResult.IN_PROGRESS && live.config.opponentMode != PlayOpponentMode.SPECTATOR &&
                (live.playerSide == null || live.board.sideToMove == live.playerSide)
            ) {
                val tapped = live.board.pieceAt(sq)
                if (tapped != null && tapped.color == live.board.sideToMove) {
                    _state.update { it.copy(selectedSquare = sq, legalMovesForSelected = live.board.generateLegalMovesFrom(sq)) }
                }
            }
            return
        }
        if (cur.result != GameResult.IN_PROGRESS) return
        if (cur.isClockPaused) {
            _state.update { it.copy(statusMessage = "Game is paused — tap Resume to continue") }
            return
        }
        if (cur.pendingPromotion != null) return
        if (cur.config.opponentMode == PlayOpponentMode.SPECTATOR) return
        if (cur.config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE && cur.onlineRoomStatus == "waiting") {
            _state.update { it.copy(statusMessage = "Waiting for opponent to join room ${cur.onlineRoomCode ?: ""}...") }
            return
        }
        if (cur.playerSide != null && cur.board.sideToMove != cur.playerSide) return

        val selected = cur.selectedSquare
        if (selected != null) {
            val matching = cur.legalMovesForSelected.filter {
                it.to == sq || (it.isCastling && it.castleRookFrom == sq)
            }
            if (matching.isNotEmpty()) {
                if (matching.size > 1 && matching.any { it.promotion != null }) {
                    if (autoPromoteQueen) {
                        val queenMove = matching.first { it.promotion == PieceType.QUEEN }
                        submitOrQueueHumanMove(queenMove)
                    } else {
                        _state.update { it.copy(pendingPromotion = PendingPromotion(selected, matching[0].to)) }
                    }
                } else {
                    submitOrQueueHumanMove(matching[0])
                }
                return
            }
        }

        val tappedPiece = cur.board.pieceAt(sq)
        if (tappedPiece != null && tappedPiece.color == cur.board.sideToMove) {
            val legal = cur.board.generateLegalMovesFrom(sq)
            val blindText = if (cur.config.isBlindMode) {
                VoiceMoveParser.describeSquareForBlind(cur.board, sq, cur.playerSide)
            } else cur.blindAnnouncement
            _state.update {
                it.copy(
                    selectedSquare = sq,
                    legalMovesForSelected = legal,
                    pendingConfirmMove = null,
                    blindAnnouncement = blindText
                )
            }
            if (cur.config.isBlindMode) {
                coachVoiceEngine?.speak(blindText, skipFormatting = true)
            }
        } else {
            val blindText = if (cur.config.isBlindMode) {
                VoiceMoveParser.describeSquareForBlind(cur.board, sq, cur.playerSide)
            } else cur.blindAnnouncement
            _state.update {
                it.copy(
                    selectedSquare = null,
                    legalMovesForSelected = emptyList(),
                    pendingConfirmMove = null,
                    blindAnnouncement = blindText
                )
            }
            if (cur.config.isBlindMode) {
                coachVoiceEngine?.speak(blindText, skipFormatting = true)
            }
        }
    }

    private fun submitOrQueueHumanMove(move: Move) {
        val cur = _state.value
        if (confirmMoveBeforeSending && !cur.config.isBlindMode && cur.playerSide != null) {
            _state.update {
                it.copy(
                    pendingConfirmMove = move,
                    selectedSquare = null,
                    legalMovesForSelected = emptyList()
                )
            }
        } else {
            executeMove(move)
        }
    }

    fun confirmPendingMove() {
        val move = _state.value.pendingConfirmMove ?: return
        _state.update { it.copy(pendingConfirmMove = null) }
        executeMove(move)
    }

    fun cancelPendingMove() {
        _state.update { it.copy(pendingConfirmMove = null, selectedSquare = null, legalMovesForSelected = emptyList()) }
    }

    fun confirmPromotion(pieceType: PieceType) {
        val cur = _state.value
        val pending = cur.pendingPromotion ?: return
        val move = cur.board.generateLegalMovesFrom(pending.from)
            .firstOrNull { it.to == pending.to && it.promotion == pieceType }
        _state.update { it.copy(pendingPromotion = null) }
        if (move != null) submitOrQueueHumanMove(move)
    }

    fun cancelPromotion() {
        _state.update { it.copy(pendingPromotion = null, selectedSquare = null, legalMovesForSelected = emptyList()) }
    }

    private fun executeMove(
        move: Move,
        isRemoteMove: Boolean = false,
        syncedWhiteMs: Long? = null,
        syncedBlackMs: Long? = null
    ) {
        val cur = _state.value
        if (cur.result != GameResult.IN_PROGRESS) return

        val boardBefore = cur.board
        val legal = boardBefore.generateLegalMoves()
        val san = boardBefore.toSan(move, legal)
        val isCapture = boardBefore.pieceAt(move.to) != null || move.isEnPassant
        val nextBoard = boardBefore.makeMove(move)
        val isCheck = nextBoard.isInCheck(nextBoard.sideToMove)

        val incMs = cur.config.timeControl.incrementSeconds * 1000L
        val nextWhiteMs = syncedWhiteMs ?: if (boardBefore.sideToMove == PieceColor.WHITE && cur.sanHistory.isNotEmpty()) cur.whiteTimeMs + incMs else cur.whiteTimeMs
        val nextBlackMs = syncedBlackMs ?: if (boardBefore.sideToMove == PieceColor.BLACK && cur.sanHistory.isNotEmpty()) cur.blackTimeMs + incMs else cur.blackTimeMs

        val newSanHistory = cur.sanHistory + san
        val (eco, openName) = OpeningBook.identifyOpening(newSanHistory, cur.config.variant, cur.chess960Pos)

        // Update castling flags — auto turns OFF Chess960 guide once the player has castled
        val nextWhiteCastled = cur.whiteHasCastled ||
            (move.isCastling && boardBefore.sideToMove == PieceColor.WHITE) ||
            (nextBoard.whiteCastleKingsideRookFile < 0 && nextBoard.whiteCastleQueensideRookFile < 0)
        val nextBlackCastled = cur.blackHasCastled ||
            (move.isCastling && boardBefore.sideToMove == PieceColor.BLACK) ||
            (nextBoard.blackCastleKingsideRookFile < 0 && nextBoard.blackCastleQueensideRookFile < 0)

        val (termResult, termReason) = nextBoard.evaluateTermination()
        val wasOpponentMove = cur.playerSide != null && boardBefore.sideToMove != cur.playerSide

        when {
            termReason == TerminationReason.CHECKMATE ->
                soundPlayer.play(SoundEffect.CHECKMATE, soundEnabled, vibrate = vibrationEnabled)
            termResult == GameResult.DRAW ->
                soundPlayer.play(SoundEffect.DRAW, soundEnabled, vibrate = vibrationEnabled)
            termResult != GameResult.IN_PROGRESS ->
                soundPlayer.play(SoundEffect.GAME_END, soundEnabled, vibrate = vibrationEnabled)
            isCheck ->
                soundPlayer.play(SoundEffect.CHECK, soundEnabled, vibrate = vibrationEnabled)
            move.isCastling ->
                soundPlayer.play(SoundEffect.CASTLE, soundEnabled, vibrate = vibrationEnabled)
            move.promotion != null ->
                soundPlayer.play(SoundEffect.PROMOTE, soundEnabled, vibrate = vibrationEnabled)
            isCapture ->
                soundPlayer.play(SoundEffect.CAPTURE, soundEnabled, vibrate = vibrationEnabled)
            wasOpponentMove ->
                soundPlayer.play(SoundEffect.OPPONENT_MOVE, soundEnabled, vibrate = vibrationEnabled)
            else ->
                soundPlayer.play(SoundEffect.MOVE, soundEnabled, vibrate = vibrationEnabled)
        }

        // Evaluate Conditional Move match if this was the opponent's move
        var triggeredConditional: ConditionalMoveRule? = null
        var nextConditionalList = cur.conditionalMoves
        var nextConditionalNotice = cur.conditionalStatusNotice

        if (wasOpponentMove && cur.conditionalMoves.isNotEmpty()) {
            val matched = cur.conditionalMoves.firstOrNull { it.expectedOpponentUci == move.toUci() }
            if (matched != null) {
                triggeredConditional = matched
                nextConditionalList = emptyList()
                nextConditionalNotice = "Conditional triggered: If $san → ${matched.responseSan}"
            } else {
                nextConditionalList = emptyList()
                nextConditionalNotice = "Opponent played $san — conditional lines cleared"
            }
        }

        val updatedGuides = if (termResult == GameResult.IN_PROGRESS) {
            computeCastleGuides(
                board = nextBoard,
                whiteHasCastled = nextWhiteCastled,
                blackHasCastled = nextBlackCastled,
                targetSide = cur.playerSide,
                enabled = cur.showCastleGuide
            )
        } else emptyList()

        val blindMoveSpoken = if (cur.config.isBlindMode) {
            VoiceMoveParser.describeMoveForBlind(boardBefore, move, nextBoard)
        } else cur.blindAnnouncement

        _state.update {
            it.copy(
                board = nextBoard,
                selectedSquare = null,
                legalMovesForSelected = emptyList(),
                lastMoveFrom = move.from,
                lastMoveTo = move.to,
                sanHistory = newSanHistory,
                boardHistory = it.boardHistory + nextBoard,
                moveSquaresHistory = it.moveSquaresHistory + (move.from to move.to),
                moveUciHistory = it.moveUciHistory + move.toUci(),
                reviewPly = if (wasOpponentMove && it.isReviewingHistory) it.reviewPly else null,
                whiteTimeMs = nextWhiteMs,
                blackTimeMs = nextBlackMs,
                openingEco = eco,
                openingName = openName,
                drawOfferedByOpponent = false,
                showCoachArrow = false,
                coachArrowFrom = null,
                coachArrowTo = null,
                whiteHasCastled = nextWhiteCastled,
                blackHasCastled = nextBlackCastled,
                castleGuides = updatedGuides,
                conditionalMoves = nextConditionalList,
                conditionalStatusNotice = nextConditionalNotice,
                blindAnnouncement = blindMoveSpoken,
                openingExplorerPosition = if (it.showOpeningExplorer) {
                    OpeningExplorer.lookup(nextBoard, cur.config.variant, cur.chess960Pos)
                } else it.openingExplorerPosition,
                statusMessage = when {
                    move.isCastling && cur.config.variant == GameVariant.FISCHER960 ->
                        "Castled! Chess960 castling guide turned off."
                    isCheck && termResult == GameResult.IN_PROGRESS -> "Check!"
                    else -> ""
                }
            )
        }

        val shouldNotify = wasOpponentMove ||
            cur.config.opponentMode == PlayOpponentMode.SPECTATOR ||
            termReason == TerminationReason.CHECKMATE ||
            termResult != GameResult.IN_PROGRESS
        if (shouldNotify) {
            val moverName = if (boardBefore.sideToMove == PieceColor.WHITE) cur.whiteName else cur.blackName
            val nextTurnLabel = if (nextBoard.sideToMove == PieceColor.WHITE) "White" else "Black"
            chessMoveNotifier.notifyOpponentOrEndIfMinimized(
                opponentName = moverName,
                moveSan = san,
                nextTurnLabel = nextTurnLabel,
                isCheck = isCheck,
                gameOverResult = termResult,
                termination = termReason
            )
        }

        if (cur.config.isBlindMode) {
            coachVoiceEngine?.speak(blindMoveSpoken, skipFormatting = true)
        }

        // Send over Bluetooth if this was our local move in BLUETOOTH_FRIEND mode
        if (cur.config.opponentMode == PlayOpponentMode.BLUETOOTH_FRIEND && !isRemoteMove) {
            bluetoothManager?.sendPacket(BtPacket.MoveSync(move.toUci(), nextWhiteMs, nextBlackMs))
        }

        // Push to Cloud Firestore if this was our local move in ONLINE_FIRESTORE mode
        if (cur.config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE && !isRemoteMove) {
            val roomId = cur.config.onlineRoomId
            if (!roomId.isNullOrBlank()) {
                val winnerUid = when {
                    termResult == GameResult.WHITE_WIN ->
                        if (cur.playerSide == PieceColor.WHITE) (currentOnlineUid ?: "") else (cur.config.onlineOpponentUid ?: "")
                    termResult == GameResult.BLACK_WIN ->
                        if (cur.playerSide == PieceColor.BLACK) (currentOnlineUid ?: "") else (cur.config.onlineOpponentUid ?: "")
                    else -> ""
                }
                onPushOnlineMove?.invoke(
                    roomId,
                    nextBoard.toFen(),
                    (cur.moveUciHistory + move.toUci()).joinToString("|"),
                    newSanHistory.joinToString("|"),
                    nextBoard.sideToMove.name,
                    nextWhiteMs,
                    nextBlackMs,
                    termResult,
                    if (termResult == GameResult.IN_PROGRESS) "" else termReason.label,
                    winnerUid
                )
            }
        }

        val wasHumanMove = cur.playerSide == null || boardBefore.sideToMove == cur.playerSide
        if (cur.config.coachDavidEnabled && wasHumanMove && !cur.config.isBlindMode) {
            triggerCoachMoveFeedback(boardBefore, nextBoard, move, san, newSanHistory, cur.playerSide)
        }

        if (_state.value.isLiveAnalysisEnabled) {
            triggerLiveAnalysisUpdate(boardBefore, nextBoard, san, newSanHistory.size)
        }

        if (termResult != GameResult.IN_PROGRESS) {
            finishGame(
                result = termResult,
                reason = termReason,
                playEndSound = false,
                skipOnlineNotify = true
            )
            return
        }

        scheduleAutoSaveAndCheckpoint(_state.value)

        if (triggeredConditional != null) {
            conditionalJob?.cancel()
            conditionalJob = viewModelScope.launch {
                delay(180L)
                val latest = _state.value
                if (latest.result != GameResult.IN_PROGRESS) return@launch
                if (latest.playerSide != null && latest.board.sideToMove != latest.playerSide) return@launch
                val reply = latest.board.generateLegalMoves()
                    .firstOrNull { it.toUci() == triggeredConditional.responseUci }
                if (reply != null) {
                    executeMove(reply)
                }
            }
        } else {
            maybeTriggerAiTurn()
        }
    }

    private fun scheduleAutoSaveAndCheckpoint(snapshot: ActiveGameState) {
        val hasCustomStartFen = snapshot.startFen != ChessBoard.STANDARD_FEN || snapshot.config.initialFen != null
        if (snapshot.result != GameResult.IN_PROGRESS || (snapshot.sanHistory.isEmpty() && !hasCustomStartFen)) return
        viewModelScope.launch(NonCancellable) {
            persistMutex.withLock {
                val latest = _state.value
                val latestCustomStart = latest.startFen != ChessBoard.STANDARD_FEN || latest.config.initialFen != null
                if (latest.result != GameResult.IN_PROGRESS || (latest.sanHistory.isEmpty() && !latestCustomStart)) return@withLock
                val checkpoint = OngoingGameEntity(
                    id = 1,
                    startFen = latest.startFen,
                    movesUciCsv = latest.moveUciHistory.joinToString("|"),
                    movesSanCsv = latest.sanHistory.joinToString("|"),
                    variant = latest.config.variant.name,
                    opponentMode = latest.config.opponentMode.name,
                    chess960Pos = latest.chess960Pos,
                    playerSide = latest.playerSide?.name,
                    whiteName = latest.whiteName,
                    blackName = latest.blackName,
                    whiteRating = latest.whiteRating,
                    blackRating = latest.blackRating,
                    whiteTimeMs = latest.whiteTimeMs,
                    blackTimeMs = latest.blackTimeMs,
                    timeControlLabel = latest.config.timeControl.label,
                    aiSkillLevel = latest.config.aiSkillLevel,
                    isRated = latest.config.isRated,
                    coachDavidEnabled = latest.config.coachDavidEnabled,
                    isBlindMode = latest.config.isBlindMode,
                    isLiveAnalysisEnabled = latest.isLiveAnalysisEnabled,
                    flipped = latest.flipped,
                    autoSavedHistoryId = latest.autoSavedHistoryId,
                    gameStartTimestampMs = latest.gameStartTimestampMs
                )
                try {
                    repository.saveOngoingGame(checkpoint)
                    if (latest.sanHistory.isNotEmpty() && latest.config.opponentMode != PlayOpponentMode.SPECTATOR) {
                        val durationSec = ((System.currentTimeMillis() - latest.gameStartTimestampMs) / 1000L).coerceAtLeast(1L)
                        val pgn = ChessBoard.buildPgn(
                            event = "Grandmaster Auto-Saved",
                            whiteName = latest.whiteName,
                            blackName = latest.blackName,
                            whiteElo = latest.whiteRating,
                            blackElo = latest.blackRating,
                            result = GameResult.IN_PROGRESS,
                            variant = latest.config.variant,
                            startFen = latest.startFen,
                            sanMoves = latest.sanHistory,
                            dateStr = LocalDate.now().toString().replace('-', '.'),
                            opening = "${latest.openingEco} ${latest.openingName}"
                        )
                        val historyId = repository.upsertAutoSavedMatch(
                            existingMatchId = latest.autoSavedHistoryId,
                            whiteName = latest.whiteName,
                            blackName = latest.blackName,
                            whiteRating = latest.whiteRating,
                            blackRating = latest.blackRating,
                            playerSide = latest.playerSide,
                            variant = latest.config.variant,
                            category = latest.config.timeControl.category,
                            timeControlLabel = latest.config.timeControl.label,
                            chess960Position = latest.chess960Pos,
                            openingEco = latest.openingEco,
                            openingName = latest.openingName,
                            movesSan = latest.sanHistory,
                            startFen = latest.startFen,
                            finalFen = latest.board.toFen(),
                            durationSeconds = durationSec,
                            pgnText = pgn
                        )
                        if (latest.autoSavedHistoryId != historyId) {
                            _state.update { it.copy(autoSavedHistoryId = historyId) }
                            repository.saveOngoingGame(checkpoint.copy(autoSavedHistoryId = historyId))
                        }
                    }
                } catch (_: Throwable) {
                    // Ignore DB errors if test database already closed during teardown
                }
            }
        }
    }

    // --- Conditional Moves ---

    fun addConditionalMove(
        expectedOpponentUci: String,
        expectedOpponentSan: String,
        responseUci: String,
        responseSan: String
    ) {
        val rule = ConditionalMoveRule(
            id = ruleIdSeq.getAndIncrement(),
            expectedOpponentUci = expectedOpponentUci,
            expectedOpponentSan = expectedOpponentSan,
            responseUci = responseUci,
            responseSan = responseSan
        )
        _state.update { cur ->
            val filtered = cur.conditionalMoves.filterNot { it.expectedOpponentUci == expectedOpponentUci }
            cur.copy(
                conditionalMoves = filtered + rule,
                conditionalStatusNotice = "Armed: If $expectedOpponentSan → $responseSan"
            )
        }
    }

    fun playMoveWithConditional(
        myMoveUci: String,
        expectedOpponentUci: String,
        expectedOpponentSan: String,
        responseUci: String,
        responseSan: String
    ) {
        val cur = _state.value
        val myMove = cur.board.generateLegalMoves().firstOrNull { it.toUci() == myMoveUci } ?: return
        addConditionalMove(expectedOpponentUci, expectedOpponentSan, responseUci, responseSan)
        executeMove(myMove)
    }

    fun removeConditionalMove(ruleId: Long) {
        _state.update { cur ->
            cur.copy(
                conditionalMoves = cur.conditionalMoves.filterNot { it.id == ruleId },
                conditionalStatusNotice = null
            )
        }
    }

    fun clearConditionalMoves() {
        _state.update { it.copy(conditionalMoves = emptyList(), conditionalStatusNotice = null) }
    }

    // --- Chess960 Castling Direction Toggle ---

    fun toggleCastleGuide() {
        _state.update { cur ->
            val nextEnabled = !cur.showCastleGuide
            cur.copy(
                showCastleGuide = nextEnabled,
                castleGuides = computeCastleGuides(
                    board = cur.board,
                    whiteHasCastled = cur.whiteHasCastled,
                    blackHasCastled = cur.blackHasCastled,
                    targetSide = cur.playerSide,
                    enabled = nextEnabled
                )
            )
        }
    }

    // --- Coach David + Voice ---

    private fun triggerCoachMoveFeedback(
        boardBefore: ChessBoard,
        boardAfter: ChessBoard,
        move: Move,
        san: String,
        sanHistoryAfter: List<String>,
        playerColor: PieceColor?
    ) {
        coachJob?.cancel()
        coachJob = viewModelScope.launch {
            _state.update { it.copy(isCoachAnalyzing = true) }
            val feedback = withContext(Dispatchers.Default) {
                coachRepository.evaluateMoveFeedback(boardBefore, boardAfter, move, san, sanHistoryAfter, playerColor)
            }
            _state.update {
                it.copy(
                    coachFeedback = feedback,
                    isCoachAnalyzing = false
                )
            }
            if (coachVoiceEnabled) {
                coachVoiceEngine?.speak(feedback.message)
            }
        }
    }

    fun toggleCoachDavid() {
        val cur = _state.value
        val nextEnabled = !cur.config.coachDavidEnabled
        if (!nextEnabled) {
            coachVoiceEngine?.stop()
        }
        _state.update {
            it.copy(
                config = it.config.copy(coachDavidEnabled = nextEnabled),
                showCoachArrow = if (!nextEnabled) false else it.showCoachArrow,
                coachArrowFrom = if (!nextEnabled) null else it.coachArrowFrom,
                coachArrowTo = if (!nextEnabled) null else it.coachArrowTo,
                    coachFeedback = if (nextEnabled && it.coachFeedback == null) {
                    CoachFeedback(
                        headline = "Coach David Joined",
                        message = "Coach David: I'm analyzing live alongside you at GM depth. Ask for a Hint, Top 3 Moves, Threats, Lesson, or Strategic Plan anytime!",
                        evalFormatted = "+0.00",
                        centipawnsWhite = 0,
                        mateIn = null,
                        bestMoveSan = ""
                    )
                } else it.coachFeedback
            )
        }
        if (nextEnabled) {
            askCoachDavid(CoachQueryType.STRATEGIC_PLAN)
        }
    }

    fun askCoachDavid(queryType: CoachQueryType) {
        val cur = _state.value
        coachJob?.cancel()
        coachJob = viewModelScope.launch {
            _state.update { it.copy(isCoachAnalyzing = true) }
            val feedback = withContext(Dispatchers.Default) {
                coachRepository.answerCoachQuery(
                    queryType = queryType,
                    currentBoard = cur.board,
                    sanHistory = cur.sanHistory,
                    lastPlayedSan = cur.sanHistory.lastOrNull(),
                    lastEvalBefore = null,
                    lastMoveGrade = cur.coachFeedback?.moveGrade
                )
            }
            val showArrow = queryType == CoachQueryType.HINT_BEST_MOVE && feedback.bestMoveFrom != null
            _state.update {
                it.copy(
                    coachFeedback = feedback,
                    isCoachAnalyzing = false,
                    showCoachArrow = showArrow,
                    coachArrowFrom = if (showArrow) feedback.bestMoveFrom else null,
                    coachArrowTo = if (showArrow) feedback.bestMoveTo else null
                )
            }
            if (coachVoiceEnabled) {
                coachVoiceEngine?.speak(feedback.message)
            }
        }
    }

    fun playCoachBestMove(): Boolean {
        val cur = _state.value
        if (cur.result != GameResult.IN_PROGRESS || cur.isClockPaused || cur.isReviewingHistory) return false
        if (cur.config.opponentMode == PlayOpponentMode.TOURNAMENT ||
            cur.config.opponentMode == PlayOpponentMode.BLUETOOTH_FRIEND ||
            cur.config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE ||
            cur.config.opponentMode == PlayOpponentMode.SPECTATOR
        ) return false
        if (cur.playerSide != null && cur.board.sideToMove != cur.playerSide) return false

        val fb = cur.coachFeedback ?: return false
        val legal = cur.board.generateLegalMoves()
        val move = when {
            fb.bestMoveFrom != null && fb.bestMoveTo != null ->
                legal.firstOrNull { it.from == fb.bestMoveFrom && it.to == fb.bestMoveTo }
            fb.bestMoveSan.isNotBlank() ->
                cur.board.parseSan(fb.bestMoveSan)
            else -> null
        } ?: return false
        executeMove(move)
        return true
    }

    fun setAiSkillLevel(skillLevel: Int, customElo: Int? = null) {
        val clampedSkill = skillLevel.coerceIn(1, 8)
        val resolvedElo = (customElo ?: RatingCalculator.eloForSkillLevel(clampedSkill)).coerceIn(600, 2450)
        val newOppName = "Grandmaster AI Lv.$clampedSkill"

        viewModelScope.launch {
            val profile = try {
                repository.profileFlow.first()
            } catch (_: Throwable) {
                null
            } ?: PlayerProfileEntity()

            _state.update { cur ->
                val formatKey = if (cur.config.variant == GameVariant.FISCHER960) "FISCHER960"
                else cur.config.timeControl.category.name
                val playerRating = ratingForFormat(profile, formatKey)
                val formatGames = gamesForFormat(profile, formatKey)
                val updatedStakes = if (cur.config.isRated &&
                    cur.config.opponentMode != PlayOpponentMode.SPECTATOR &&
                    cur.config.opponentMode != PlayOpponentMode.PASS_AND_PLAY
                ) {
                    RatingCalculator.calculateExpectedStakes(playerRating, resolvedElo, formatGames)
                } else cur.preMatchStakes

                val updatedWhiteName = if (cur.playerSide == PieceColor.BLACK) newOppName else cur.whiteName
                val updatedBlackName = if (cur.playerSide == PieceColor.WHITE) newOppName else cur.blackName
                val updatedWhiteRating = if (cur.playerSide == PieceColor.BLACK) resolvedElo else cur.whiteRating
                val updatedBlackRating = if (cur.playerSide == PieceColor.WHITE) resolvedElo else cur.blackRating

                cur.copy(
                    config = cur.config.copy(
                        aiSkillLevel = clampedSkill,
                        customOpponentRating = resolvedElo,
                        customOpponentName = newOppName
                    ),
                    whiteName = updatedWhiteName,
                    blackName = updatedBlackName,
                    whiteRating = updatedWhiteRating,
                    blackRating = updatedBlackRating,
                    preMatchStakes = updatedStakes,
                    statusMessage = "AI Skill updated to Lv.$clampedSkill ($resolvedElo Elo)"
                )
            }
        }
    }

    fun speakCurrentCoachMessage() {
        val msg = _state.value.coachFeedback?.message ?: return
        coachVoiceEngine?.speak(msg)
    }

    fun stopCoachVoice() {
        coachVoiceEngine?.stop()
    }

    fun undoMistakeAndRetry() {
        requestTakeback()
        _state.update {
            it.copy(statusMessage = "Mistake undone — try Coach David's stronger idea!")
        }
        askCoachDavid(CoachQueryType.HINT_BEST_MOVE)
    }

    fun hideCoachArrow() {
        _state.update { it.copy(showCoachArrow = false, coachArrowFrom = null, coachArrowTo = null) }
    }

    // --- Blind Audio Chess Controls ---

    fun toggleBlindMode() {
        val next = !_state.value.config.isBlindMode
        val announcement = if (next) {
            "Blind Audio Chess enabled. " + VoiceMoveParser.describeBoardForBlind(_state.value.board, _state.value.playerSide)
        } else {
            ""
        }
        _state.update {
            it.copy(
                config = it.config.copy(isBlindMode = next),
                blindfoldHidePieces = if (!next) false else it.blindfoldHidePieces,
                blindAnnouncement = announcement
            )
        }
        if (next) {
            coachVoiceEngine?.speak(announcement, skipFormatting = true)
        }
    }

    fun toggleBlindfoldHidePieces() {
        val next = !_state.value.blindfoldHidePieces
        val msg = if (next) "Pure Blindfold view active: board pieces hidden." else "Board pieces visible."
        _state.update { it.copy(blindfoldHidePieces = next, blindAnnouncement = msg) }
        coachVoiceEngine?.speak(msg, skipFormatting = true)
    }

    fun setBlindSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 1.8f)
        _state.update { it.copy(blindSpeechRate = clamped) }
        coachVoiceEngine?.setSpeechRate(clamped)
    }

    fun speakBoardSummary() {
        val cur = _state.value
        val summary = VoiceMoveParser.describeBoardForBlind(cur.board, cur.playerSide)
        _state.update { it.copy(blindAnnouncement = summary) }
        coachVoiceEngine?.speak(summary, skipFormatting = true)
    }

    fun speakLastMoveBlind() {
        val cur = _state.value
        val idx = cur.sanHistory.lastIndex
        val msg = if (idx < 0 || cur.boardHistory.size < 2) {
            "No moves played yet. ${VoiceMoveParser.colorWord(cur.board.sideToMove)} to move."
        } else {
            val prevBoard = cur.boardHistory[idx]
            val curBoard = cur.boardHistory[idx + 1]
            val sqs = cur.moveSquaresHistory.getOrNull(idx)
            val m = if (sqs != null) {
                prevBoard.generateLegalMoves().firstOrNull { it.from == sqs.first && it.to == sqs.second }
            } else null
            if (m != null) VoiceMoveParser.describeMoveForBlind(prevBoard, m, curBoard)
            else "Last move played was ${cur.sanHistory[idx]}."
        }
        _state.update { it.copy(blindAnnouncement = msg) }
        coachVoiceEngine?.speak(msg, skipFormatting = true)
    }

    fun speakLegalMovesBlind() {
        val cur = _state.value
        val selected = cur.selectedSquare
        val msg = if (selected != null) {
            val group = VoiceMoveParser.movablePiecesForBlind(cur.board).firstOrNull { it.square == selected }
            if (group != null) {
                "Legal moves for ${group.pieceName} on ${group.squareAlgebraic}: " +
                    group.legalOptions.joinToString(", ") { it.spokenLabel }
            } else {
                "No legal moves from selected square."
            }
        } else {
            val groups = VoiceMoveParser.movablePiecesForBlind(cur.board)
            "Movable pieces: " + groups.joinToString(", ") { "${it.pieceName} on ${it.squareAlgebraic} (${it.legalOptions.size})" }
        }
        _state.update { it.copy(blindAnnouncement = msg) }
        coachVoiceEngine?.speak(msg, skipFormatting = true)
    }

    fun speakBlindHint() {
        val cur = _state.value
        if (cur.result != GameResult.IN_PROGRESS) return
        viewModelScope.launch {
            val eval = withContext(Dispatchers.Default) {
                engine.analyzePosition(cur.board, maxDepth = 4, timeLimitMs = 450L)
            }
            val best = eval.bestMove
            val msg = if (best != null) {
                val after = cur.board.makeMove(best)
                "Suggested move: " + VoiceMoveParser.describeMoveForBlind(cur.board, best, after)
            } else {
                "No legal moves available."
            }
            _state.update { it.copy(blindAnnouncement = msg) }
            coachVoiceEngine?.speak(msg, skipFormatting = true)
        }
    }

    fun executeBlindMove(move: Move) {
        val cur = _state.value
        if (cur.result != GameResult.IN_PROGRESS || cur.isClockPaused) return
        if (cur.playerSide != null && cur.board.sideToMove != cur.playerSide) return
        val legal = cur.board.generateLegalMoves()
        val resolved = legal.firstOrNull { it.toUci() == move.toUci() } ?: return
        executeMove(resolved)
    }

    fun submitSpokenOrTypedMove(transcript: String): Boolean {
        val cur = _state.value
        if (cur.result != GameResult.IN_PROGRESS || cur.isClockPaused) return false
        if (cur.config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE && cur.onlineRoomStatus == "waiting") return false
        if (cur.playerSide != null && cur.board.sideToMove != cur.playerSide) return false
        val move = VoiceMoveParser.parseSpokenMove(transcript, cur.board)
        if (move != null) {
            executeMove(move)
            return true
        }
        val errMsg = "Unrecognized or illegal move: $transcript"
        _state.update { it.copy(blindAnnouncement = errMsg) }
        coachVoiceEngine?.speak(errMsg, skipFormatting = true)
        return false
    }

    fun submitNotationMove(rawInput: String): Boolean {
        val cur = _state.value
        if (cur.result != GameResult.IN_PROGRESS || cur.isClockPaused || cur.isReviewingHistory) return false
        if (cur.config.opponentMode == PlayOpponentMode.SPECTATOR) return false
        if (cur.config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE && cur.onlineRoomStatus == "waiting") {
            _state.update { it.copy(statusMessage = "Waiting for opponent to join room ${cur.onlineRoomCode ?: ""}...") }
            return false
        }
        if (cur.playerSide != null && cur.board.sideToMove != cur.playerSide) return false
        val move = VoiceMoveParser.parseSpokenMove(rawInput, cur.board)
        if (move != null) {
            executeMove(move)
            return true
        }
        val errMsg = "Invalid or illegal move: ${rawInput.trim()}"
        _state.update {
            it.copy(
                statusMessage = errMsg,
                blindAnnouncement = if (it.config.isBlindMode) errMsg else it.blindAnnouncement
            )
        }
        if (cur.config.isBlindMode) {
            coachVoiceEngine?.speak(errMsg, skipFormatting = true)
        }
        return false
    }

    // --- Bluetooth Match Setup & Handlers ---

    fun refreshBluetoothDevices() {
        bluetoothManager?.refreshPairedDevices()
    }

    fun startBluetoothDiscovery() {
        bluetoothManager?.startDiscovery()
    }

    fun disconnectBluetooth() {
        bluetoothManager?.disconnect()
    }

    fun hostBluetoothMatch(
        variant: GameVariant,
        chess960Pos: Int?,
        timeControl: TimeControl,
        hostColor: PieceColor?,
        isRated: Boolean,
        coachEnabled: Boolean,
        onMatchReady: () -> Unit
    ) {
        val bt = bluetoothManager ?: return
        viewModelScope.launch {
            val profile = repository.profileFlow.first() ?: PlayerProfileEntity()
            val pos = if (variant == GameVariant.FISCHER960) {
                chess960Pos?.coerceIn(0, 959) ?: Chess960.randomPositionNumber()
            } else Chess960.STANDARD_POSITION_NUMBER
            val hostPlaysWhite = (hostColor ?: PieceColor.WHITE) == PieceColor.WHITE
            val myRating = if (variant == GameVariant.FISCHER960) profile.fischerRating else profile.rapidRating

            bt.hostMatch { peerName ->
                bt.sendPacket(
                    BtPacket.StartMatch(
                        variant = variant,
                        chess960Pos = pos,
                        timeControlLabel = timeControl.label,
                        hostPlaysWhite = hostPlaysWhite,
                        hostName = profile.username,
                        hostRating = myRating,
                        isRated = isRated
                    )
                )
                startNewGame(
                    GameSetupConfig(
                        opponentMode = PlayOpponentMode.BLUETOOTH_FRIEND,
                        variant = variant,
                        timeControl = timeControl,
                        chosenColor = if (hostPlaysWhite) PieceColor.WHITE else PieceColor.BLACK,
                        chess960Position = pos,
                        customOpponentName = peerName,
                        customOpponentRating = myRating,
                        isRated = isRated,
                        coachDavidEnabled = coachEnabled
                    )
                )
                onMatchReady()
            }
        }
    }

    fun connectBluetoothFriend(
        address: String,
        fallbackCoachEnabled: Boolean,
        onMatchReady: () -> Unit
    ) {
        val bt = bluetoothManager ?: return
        bt.connectToFriend(address) {
            if (_state.value.config.opponentMode != PlayOpponentMode.BLUETOOTH_FRIEND) {
                _state.update {
                    it.copy(config = it.config.copy(coachDavidEnabled = fallbackCoachEnabled))
                }
            }
            onMatchReady()
        }
    }

    internal fun onIncomingBluetoothPacketForTest(packet: BtPacket) {
        handleIncomingBluetoothPacket(packet)
    }

    private fun handleIncomingBluetoothPacket(packet: BtPacket) {
        when (packet) {
            is BtPacket.StartMatch -> {
                val tc = TimeControl.fromLabel(packet.timeControlLabel)
                val mySide = if (packet.hostPlaysWhite) PieceColor.BLACK else PieceColor.WHITE
                startNewGame(
                    GameSetupConfig(
                        opponentMode = PlayOpponentMode.BLUETOOTH_FRIEND,
                        variant = packet.variant,
                        timeControl = tc,
                        chosenColor = mySide,
                        chess960Position = packet.chess960Pos,
                        customOpponentName = packet.hostName,
                        customOpponentRating = packet.hostRating,
                        isRated = packet.isRated,
                        coachDavidEnabled = _state.value.config.coachDavidEnabled
                    )
                )
            }

            is BtPacket.MoveSync -> {
                val cur = _state.value
                if (cur.result != GameResult.IN_PROGRESS) return
                if (cur.config.opponentMode != PlayOpponentMode.BLUETOOTH_FRIEND) return
                val move = cur.board.generateLegalMoves().firstOrNull { it.toUci() == packet.uci } ?: return
                executeMove(
                    move = move,
                    isRemoteMove = true,
                    syncedWhiteMs = packet.whiteMs,
                    syncedBlackMs = packet.blackMs
                )
            }

            is BtPacket.ResignSync -> {
                val cur = _state.value
                if (cur.result != GameResult.IN_PROGRESS) return
                val winner = when (cur.playerSide) {
                    PieceColor.WHITE -> GameResult.WHITE_WIN
                    PieceColor.BLACK -> GameResult.BLACK_WIN
                    null -> GameResult.WHITE_WIN
                }
                _state.update {
                    it.copy(
                        chatMessages = it.chatMessages + ChatMessage(packet.senderName, "I resign. Good game!", isSelf = false)
                    )
                }
                finishGame(winner, TerminationReason.RESIGNATION, skipBtNotify = true)
            }

            BtPacket.DrawOfferSync -> {
                _state.update {
                    it.copy(
                        drawOfferedByOpponent = true,
                        statusMessage = "Bluetooth friend offered a draw"
                    )
                }
            }

            BtPacket.DrawAcceptSync -> {
                finishGame(GameResult.DRAW, TerminationReason.AGREED_DRAW, skipBtNotify = true)
            }

            is BtPacket.ChatSync -> {
                _state.update {
                    it.copy(
                        chatMessages = (it.chatMessages + ChatMessage(packet.sender, packet.text, isSelf = false)).takeLast(40)
                    )
                }
            }
        }
    }

    fun respondToDrawOffer(accept: Boolean) {
        val cur = _state.value
        if (!cur.drawOfferedByOpponent || cur.result != GameResult.IN_PROGRESS) return
        _state.update { it.copy(drawOfferedByOpponent = false) }
        if (accept) {
            if (cur.config.opponentMode == PlayOpponentMode.BLUETOOTH_FRIEND) {
                bluetoothManager?.sendPacket(BtPacket.DrawAcceptSync)
            }
            finishGame(GameResult.DRAW, TerminationReason.AGREED_DRAW, skipBtNotify = true)
        } else {
            _state.update { it.copy(statusMessage = "Draw offer declined") }
        }
    }

    // --- Online 1v1 Cloud Room Sync ---

    fun startOnlineRoomMatch(
        room: com.example.data.cloud.OnlineMatchRoom,
        currentUid: String,
        coachEnabled: Boolean = false
    ) {
        currentOnlineUid = currentUid
        val isHost = room.hostUid == currentUid
        val hostColor = if (room.hostColor == "BLACK") PieceColor.BLACK else PieceColor.WHITE
        val mySide = if (isHost) hostColor else hostColor.opposite()
        val opponentName = if (isHost) {
            room.guestName.ifBlank { "Waiting for challenger..." }
        } else {
            room.hostName.ifBlank { "Online Host" }
        }
        val opponentRating = (if (isHost) {
            if (room.guestRating > 0L) room.guestRating else room.hostRating
        } else {
            room.hostRating
        }).toInt().coerceIn(400, 3500)
        val opponentUid = if (isHost) room.guestUid.ifBlank { null } else room.hostUid
        val variant = if (room.variant == GameVariant.FISCHER960.name) GameVariant.FISCHER960 else GameVariant.STANDARD
        val tc = TimeControl.fromLabel(room.timeControlLabel)
        val existingSans = room.movesSanCsv.split("|").filter { it.isNotBlank() }

        startNewGame(
            GameSetupConfig(
                opponentMode = PlayOpponentMode.ONLINE_FIRESTORE,
                variant = variant,
                timeControl = tc,
                chosenColor = mySide,
                chess960Position = room.chess960Position.toInt(),
                customOpponentName = opponentName,
                customOpponentRating = opponentRating,
                coachDavidEnabled = coachEnabled,
                isRated = room.guestUid.isNotBlank(),
                initialFen = room.startFen.takeIf { it != ChessBoard.STANDARD_FEN && variant != GameVariant.FISCHER960 },
                initialSanMoves = existingSans,
                initialWhiteTimeMs = if (tc.isUntimed) 0L else room.whiteTimeMs,
                initialBlackTimeMs = if (tc.isUntimed) 0L else room.blackTimeMs,
                onlineRoomId = room.safeRoomId,
                onlineOpponentUid = opponentUid
            )
        )
    }

    fun onOnlineRoomSnapshotUpdated(
        room: com.example.data.cloud.OnlineMatchRoom,
        currentUid: String
    ) {
        val cur = _state.value
        if (cur.config.opponentMode != PlayOpponentMode.ONLINE_FIRESTORE) return
        if (cur.config.onlineRoomId != room.safeRoomId) return

        val isHost = room.hostUid == currentUid
        val oppUid = if (isHost) room.guestUid.ifBlank { null } else room.hostUid
        val oppName = if (isHost) {
            room.guestName.ifBlank { "Waiting for challenger..." }
        } else {
            room.hostName.ifBlank { "Online Host" }
        }
        val oppRating = (if (isHost) {
            if (room.guestRating > 0L) room.guestRating else room.hostRating
        } else {
            room.hostRating
        }).toInt().coerceIn(400, 3500)

        val wasWaiting = cur.onlineRoomStatus == "waiting"
        if (cur.onlineRoomStatus != room.status ||
            cur.config.onlineOpponentUid != oppUid ||
            (room.guestUid.isNotBlank() && cur.config.customOpponentName != oppName)
        ) {
            _state.update { prev ->
                val isWhiteOpp = prev.playerSide == PieceColor.BLACK
                prev.copy(
                    config = prev.config.copy(
                        customOpponentName = oppName,
                        customOpponentRating = oppRating,
                        onlineOpponentUid = oppUid,
                        isRated = room.guestUid.isNotBlank()
                    ),
                    whiteName = if (isWhiteOpp) oppName else prev.whiteName,
                    blackName = if (!isWhiteOpp) oppName else prev.blackName,
                    whiteRating = if (isWhiteOpp) oppRating else prev.whiteRating,
                    blackRating = if (!isWhiteOpp) oppRating else prev.blackRating,
                    onlineRoomCode = room.roomCode,
                    onlineRoomStatus = room.status,
                    statusMessage = if (wasWaiting && room.status == "active" && room.guestName.isNotBlank()) {
                        "${room.guestName} joined room ${room.roomCode}! Game is live."
                    } else prev.statusMessage
                )
            }
        }

        // Apply any remote moves not yet in local history
        val roomUcis = room.movesUciCsv.split("|").filter { it.isNotBlank() }
        if (roomUcis.size > _state.value.moveUciHistory.size && _state.value.result == GameResult.IN_PROGRESS) {
            val startIdx = _state.value.moveUciHistory.size
            for (i in startIdx until roomUcis.size) {
                val liveState = _state.value
                if (liveState.result != GameResult.IN_PROGRESS) break
                val targetUci = roomUcis[i]
                val move = liveState.board.generateLegalMoves().firstOrNull { it.toUci() == targetUci } ?: break
                val isFinalMove = (i == roomUcis.lastIndex)
                executeMove(
                    move = move,
                    isRemoteMove = true,
                    syncedWhiteMs = if (isFinalMove && !liveState.config.timeControl.isUntimed) room.whiteTimeMs else null,
                    syncedBlackMs = if (isFinalMove && !liveState.config.timeControl.isUntimed) room.blackTimeMs else null
                )
            }
        }

        // Handle remote resignation / timeout / draw termination
        val afterMoves = _state.value
        if (room.status == "finished" && afterMoves.result == GameResult.IN_PROGRESS && room.result != "IN_PROGRESS") {
            val remoteResult = enumValues<GameResult>().firstOrNull { it.name == room.result } ?: GameResult.DRAW
            val remoteReason = TerminationReason.entries.firstOrNull { it.label == room.termination }
                ?: if (remoteResult == GameResult.DRAW) TerminationReason.AGREED_DRAW else TerminationReason.RESIGNATION
            finishGame(
                result = remoteResult,
                reason = remoteReason,
                skipBtNotify = true,
                playEndSound = true,
                skipOnlineNotify = true
            )
        }
    }

    // --- Persistence & Match Control ---

    fun saveGameToHistoryNow() {
        val cur = _state.value
        if (cur.sanHistory.isEmpty()) {
            _state.update { it.copy(statusMessage = "Play at least 1 move before saving to history.") }
            return
        }
        if (cur.savedMatchId != null) {
            _state.update { it.copy(statusMessage = "Game already saved to Match History!") }
            return
        }
        viewModelScope.launch {
            val id = persistMutex.withLock {
                persistMatchSnapshot(
                    cur = cur,
                    result = cur.result,
                    terminationLabel = if (cur.result == GameResult.IN_PROGRESS) "Saved In Progress" else cur.termination.label,
                    isRated = false,
                    accuracyPercent = 0.0,
                    existingMatchId = cur.autoSavedHistoryId
                )
            }
            _state.update {
                it.copy(
                    savedMatchId = id,
                    autoSavedHistoryId = id,
                    statusMessage = "Match saved to History (#$id)"
                )
            }
        }
    }

    fun toggleCurrentMatchFavourite() {
        val cur = _state.value
        val nextFav = !cur.isCurrentMatchFavourite
        val targetId = cur.savedMatchId ?: cur.autoSavedHistoryId
        _state.update {
            it.copy(
                isCurrentMatchFavourite = nextFav,
                statusMessage = if (nextFav) "Match added to Favourites ★" else "Removed from Favourites"
            )
        }
        viewModelScope.launch(NonCancellable) {
            try {
                val resolvedId = targetId ?: persistMutex.withLock {
                    persistMatchSnapshot(
                        cur = cur,
                        result = cur.result,
                        terminationLabel = if (cur.result == GameResult.IN_PROGRESS) "Saved In Progress" else cur.termination.label,
                        isRated = false,
                        accuracyPercent = cur.postGameAccuracy ?: 0.0,
                        existingMatchId = null
                    )
                }
                if (targetId == null) {
                    _state.update { it.copy(savedMatchId = resolvedId, autoSavedHistoryId = resolvedId) }
                }
                repository.setMatchFavourite(resolvedId, nextFav)
            } catch (_: Throwable) {
            }
        }
    }

    private fun maybeTriggerAiTurn() {
        val cur = _state.value
        if (cur.result != GameResult.IN_PROGRESS || cur.isClockPaused) return
        val shouldAiMove = when (cur.config.opponentMode) {
            PlayOpponentMode.PASS_AND_PLAY,
            PlayOpponentMode.BLUETOOTH_FRIEND,
            PlayOpponentMode.ONLINE_FIRESTORE -> false
            PlayOpponentMode.SPECTATOR -> true
            PlayOpponentMode.VS_AI, PlayOpponentMode.TOURNAMENT -> cur.board.sideToMove != cur.playerSide
        }
        if (!shouldAiMove) return

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _state.update { it.copy(isAiThinking = true) }
            val delayMs = if (cur.config.opponentMode == PlayOpponentMode.SPECTATOR) 550L else 220L
            delay(delayMs)
            val snapshot = _state.value
            if (snapshot.result != GameResult.IN_PROGRESS || snapshot.isClockPaused) {
                _state.update { it.copy(isAiThinking = false) }
                return@launch
            }
            val skill = if (snapshot.config.opponentMode == PlayOpponentMode.SPECTATOR) 6 else snapshot.config.aiSkillLevel
            val best = withContext(Dispatchers.Default) {
                engine.chooseMoveForSkill(snapshot.board, skill, timeLimitMs = 850L)
            }
            _state.update { it.copy(isAiThinking = false) }
            if (best != null && !_state.value.isClockPaused) {
                executeMove(best)
            }
        }
    }

    fun resign() {
        val cur = _state.value
        if (cur.result != GameResult.IN_PROGRESS) return
        val winner = when {
            cur.playerSide != null -> if (cur.playerSide == PieceColor.WHITE) GameResult.BLACK_WIN else GameResult.WHITE_WIN
            cur.board.sideToMove == PieceColor.WHITE -> GameResult.BLACK_WIN
            else -> GameResult.WHITE_WIN
        }
        if (cur.config.opponentMode == PlayOpponentMode.BLUETOOTH_FRIEND) {
            val sender = if (cur.playerSide == PieceColor.WHITE) cur.whiteName else cur.blackName
            bluetoothManager?.sendPacket(BtPacket.ResignSync(sender))
        }
        finishGame(
            result = winner,
            reason = TerminationReason.RESIGNATION,
            skipBtNotify = true,
            skipOnlineNotify = false
        )
    }

    fun offerDraw() {
        val cur = _state.value
        if (cur.result != GameResult.IN_PROGRESS) return
        if (cur.config.opponentMode == PlayOpponentMode.PASS_AND_PLAY ||
            cur.config.opponentMode == PlayOpponentMode.SPECTATOR
        ) {
            finishGame(GameResult.DRAW, TerminationReason.AGREED_DRAW)
            return
        }
        if (cur.config.opponentMode == PlayOpponentMode.BLUETOOTH_FRIEND) {
            bluetoothManager?.sendPacket(BtPacket.DrawOfferSync)
            _state.update { it.copy(statusMessage = "Draw offer sent to friend...") }
            return
        }
        if (cur.config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE) {
            _state.update { it.copy(statusMessage = "Online Cloud rooms finish on checkmate, stalemate, timeout, or resignation.") }
            return
        }
        viewModelScope.launch {
            val eval = withContext(Dispatchers.Default) {
                engine.analyzePosition(cur.board, maxDepth = 3, timeLimitMs = 220L)
            }
            val aiIsWhite = cur.playerSide == PieceColor.BLACK
            val aiAdvantageCp = if (aiIsWhite) eval.centipawnsWhite else -eval.centipawnsWhite
            if (aiAdvantageCp <= 75 && cur.sanHistory.size >= 6) {
                finishGame(GameResult.DRAW, TerminationReason.AGREED_DRAW)
            } else {
                val msg = if (cur.sanHistory.size < 6) {
                    "Play at least 3 moves each before AI considers a draw"
                } else {
                    val advPawns = aiAdvantageCp / 100.0
                    "Engine declined draw (AI ahead ${if (advPawns >= 0) "+" else ""}${"%.1f".format(advPawns)})"
                }
                _state.update {
                    it.copy(
                        statusMessage = msg,
                        chatMessages = it.chatMessages + ChatMessage(cur.blackName, msg, isSelf = false)
                    )
                }
            }
        }
    }

    fun requestTakeback() {
        val cur = _state.value
        if (cur.result != GameResult.IN_PROGRESS) return
        if (cur.config.opponentMode == PlayOpponentMode.TOURNAMENT ||
            cur.config.opponentMode == PlayOpponentMode.BLUETOOTH_FRIEND ||
            cur.config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE
        ) {
            _state.update { it.copy(statusMessage = "Takebacks disabled in ${cur.config.opponentMode.label}") }
            return
        }
        if (cur.sanHistory.isEmpty()) {
            _state.update { it.copy(statusMessage = "No moves to undo yet") }
            return
        }
        aiJob?.cancel()
        conditionalJob?.cancel()
        val stepsBack = if (cur.config.opponentMode == PlayOpponentMode.VS_AI) {
            if (cur.board.sideToMove == cur.playerSide && cur.sanHistory.size >= 2) 2 else 1
        } else 1
        if (cur.sanHistory.size < stepsBack) return

        val newBoardHistory = cur.boardHistory.dropLast(stepsBack)
        val newSanHistory = cur.sanHistory.dropLast(stepsBack)
        val newMoveSquares = cur.moveSquaresHistory.dropLast(stepsBack)
        val newMoveUcis = cur.moveUciHistory.dropLast(stepsBack)
        val rolledBoard = newBoardHistory.last()
        val (eco, openName) = OpeningBook.identifyOpening(newSanHistory, cur.config.variant, cur.chess960Pos)

        val wCastled = rolledBoard.whiteCastleKingsideRookFile < 0 && rolledBoard.whiteCastleQueensideRookFile < 0
        val bCastled = rolledBoard.blackCastleKingsideRookFile < 0 && rolledBoard.blackCastleQueensideRookFile < 0

        _state.update {
            it.copy(
                board = rolledBoard,
                boardHistory = newBoardHistory,
                sanHistory = newSanHistory,
                moveSquaresHistory = newMoveSquares,
                moveUciHistory = newMoveUcis,
                liveAnalyzedMoves = cur.liveAnalyzedMoves.take(newSanHistory.size),
                reviewPly = null,
                selectedSquare = null,
                legalMovesForSelected = emptyList(),
                lastMoveFrom = newMoveSquares.lastOrNull()?.first,
                lastMoveTo = newMoveSquares.lastOrNull()?.second,
                isAiThinking = false,
                openingEco = eco,
                openingName = openName,
                showCoachArrow = false,
                coachArrowFrom = null,
                coachArrowTo = null,
                whiteHasCastled = wCastled,
                blackHasCastled = bCastled,
                castleGuides = computeCastleGuides(rolledBoard, wCastled, bCastled, cur.playerSide, cur.showCastleGuide),
                conditionalMoves = emptyList(),
                statusMessage = "Undo applied (${newSanHistory.size} plies)"
            )
        }
        if (newSanHistory.isEmpty()) {
            viewModelScope.launch(NonCancellable) {
                persistMutex.withLock {
                    try { repository.clearOngoingGame() } catch (_: Throwable) {}
                }
            }
        } else {
            scheduleAutoSaveAndCheckpoint(_state.value)
        }
        if (cur.isLiveAnalysisEnabled) {
            refreshAllLiveAnalysis()
        }
        if (cur.showOpeningExplorer) {
            _state.update {
                it.copy(openingExplorerPosition = OpeningExplorer.lookup(rolledBoard, cur.config.variant, cur.chess960Pos))
            }
        }
    }

    fun toggleOpeningExplorer() {
        _state.update { cur ->
            val nextShow = !cur.showOpeningExplorer
            val explorer = if (nextShow) {
                OpeningExplorer.lookup(cur.displayedBoard, cur.config.variant, cur.chess960Pos)
            } else cur.openingExplorerPosition
            cur.copy(showOpeningExplorer = nextShow, openingExplorerPosition = explorer)
        }
    }

    fun playExplorerMoveInGame(san: String) {
        val cur = _state.value
        if (cur.result != GameResult.IN_PROGRESS || cur.isReviewingHistory || cur.isClockPaused) return
        if (cur.config.opponentMode == PlayOpponentMode.SPECTATOR) return
        if (cur.playerSide != null && cur.board.sideToMove != cur.playerSide) return
        val move = cur.board.parseSan(san) ?: return
        executeMove(move)
    }

    fun toggleLiveAnalysis() {
        val nextEnabled = !_state.value.isLiveAnalysisEnabled
        if (!nextEnabled) {
            liveEvalJob?.cancel()
            _state.update { it.copy(isLiveAnalysisEnabled = false, isLiveEvalRunning = false) }
        } else {
            _state.update { it.copy(isLiveAnalysisEnabled = true) }
            refreshAllLiveAnalysis()
        }
    }

    private fun refreshAllLiveAnalysis() {
        liveEvalJob?.cancel()
        liveEvalJob = viewModelScope.launch {
            _state.update { it.copy(isLiveEvalRunning = true) }
            val snapshot = _state.value
            val evaluatedMoves = withContext(Dispatchers.Default) {
                val existing = snapshot.liveAnalyzedMoves.toMutableList()
                if (existing.size > snapshot.sanHistory.size) {
                    while (existing.size > snapshot.sanHistory.size) existing.removeAt(existing.lastIndex)
                }
                for (i in existing.size until snapshot.sanHistory.size) {
                    val before = snapshot.boardHistory.getOrNull(i) ?: break
                    val after = snapshot.boardHistory.getOrNull(i + 1) ?: break
                    val san = snapshot.sanHistory[i]
                    existing.add(analyzeSingleLivePly(i + 1, san, before, after))
                }
                existing.toList()
            }
            val currentEval = withContext(Dispatchers.Default) {
                engine.analyzePosition(snapshot.board, maxDepth = 3, timeLimitMs = 260L)
            }
            _state.update {
                if (!it.isLiveAnalysisEnabled) it
                else it.copy(
                    liveAnalyzedMoves = evaluatedMoves,
                    liveEval = currentEval,
                    isLiveEvalRunning = false
                )
            }
        }
    }

    private fun triggerLiveAnalysisUpdate(
        boardBefore: ChessBoard,
        boardAfter: ChessBoard,
        san: String,
        ply: Int
    ) {
        liveEvalJob?.cancel()
        liveEvalJob = viewModelScope.launch {
            _state.update { it.copy(isLiveEvalRunning = true) }
            val (analyzedMove, currentEval) = withContext(Dispatchers.Default) {
                val mv = analyzeSingleLivePly(ply, san, boardBefore, boardAfter)
                val ev = engine.analyzePosition(boardAfter, maxDepth = 3, timeLimitMs = 240L)
                mv to ev
            }
            _state.update { cur ->
                if (!cur.isLiveAnalysisEnabled) cur
                else {
                    val updatedList = cur.liveAnalyzedMoves.take((ply - 1).coerceAtLeast(0)) + analyzedMove
                    cur.copy(
                        liveAnalyzedMoves = updatedList,
                        liveEval = currentEval,
                        isLiveEvalRunning = false
                    )
                }
            }
        }
    }

    private fun analyzeSingleLivePly(
        ply: Int,
        san: String,
        boardBefore: ChessBoard,
        boardAfter: ChessBoard
    ): AnalyzedMove {
        val moverIsWhite = boardBefore.sideToMove == PieceColor.WHITE
        val evalBefore = engine.analyzePosition(boardBefore, maxDepth = 2, timeLimitMs = 55L)
        val evalAfter = engine.analyzePosition(boardAfter, maxDepth = 2, timeLimitMs = 55L)
        val bestMoverCp = if (moverIsWhite) evalBefore.centipawnsWhite else -evalBefore.centipawnsWhite
        val playedMoverCp = if (moverIsWhite) evalAfter.centipawnsWhite else -evalAfter.centipawnsWhite
        val cpLoss = (bestMoverCp - playedMoverCp).coerceAtLeast(0)
        val isBest = evalBefore.bestMoveSan == san || cpLoss <= 15
        val cls = when {
            isBest && (playedMoverCp - bestMoverCp) >= 40 -> MoveClassification.BRILLIANT
            isBest -> MoveClassification.BEST
            cpLoss <= 40 -> MoveClassification.EXCELLENT
            cpLoss <= 85 -> MoveClassification.GOOD
            cpLoss <= 165 -> MoveClassification.INACCURACY
            cpLoss <= 300 -> MoveClassification.MISTAKE
            else -> MoveClassification.BLUNDER
        }
        return AnalyzedMove(
            plyIndex = (ply - 1).coerceAtLeast(0),
            moveNumber = (ply + 1) / 2,
            isWhite = moverIsWhite,
            playedSan = san,
            bestSan = evalBefore.bestMoveSan.ifBlank { san },
            evalBeforeCp = evalBefore.centipawnsWhite,
            evalAfterCp = evalAfter.centipawnsWhite,
            mateBefore = evalBefore.mateIn,
            mateAfter = evalAfter.mateIn,
            cpLoss = cpLoss,
            classification = cls,
            fenAfter = boardAfter.toFen()
        )
    }

    fun applyLivePlayerName(newName: String) {
        val clean = newName.trim().take(28)
        if (clean.isBlank()) return
        _state.update { cur ->
            when (cur.config.opponentMode) {
                PlayOpponentMode.SPECTATOR -> cur
                PlayOpponentMode.PASS_AND_PLAY -> cur.copy(whiteName = clean)
                else -> if (cur.playerSide == PieceColor.BLACK) cur.copy(blackName = clean)
                else cur.copy(whiteName = clean)
            }
        }
    }

    fun flipBoard() {
        _state.update { it.copy(flipped = !it.flipped) }
    }

    fun sendChatMessage(rawText: String, safeFilterEnabled: Boolean) {
        val clean = rawText.trim()
        if (clean.isBlank()) return
        val filtered = if (safeFilterEnabled) sanitizeChat(clean) else clean
        val cur = _state.value
        if (cur.config.opponentMode == PlayOpponentMode.BLUETOOTH_FRIEND) {
            val sender = if (cur.playerSide == PieceColor.WHITE) cur.whiteName else cur.blackName
            bluetoothManager?.sendPacket(BtPacket.ChatSync(sender, filtered))
        }
        _state.update {
            it.copy(
                chatMessages = (it.chatMessages + ChatMessage("You", filtered, isSelf = true)).takeLast(40)
            )
        }
    }

    private fun sanitizeChat(input: String): String {
        val blocked = listOf("idiot", "stupid", "cheat", "hacker", "trash", "noob")
        var text = input
        blocked.forEach { w -> text = text.replace(Regex("\\b$w\\b", RegexOption.IGNORE_CASE), "***") }
        return text
    }

    private fun finishGame(
        result: GameResult,
        reason: TerminationReason,
        skipBtNotify: Boolean = false,
        playEndSound: Boolean = true,
        skipOnlineNotify: Boolean = false
    ) {
        clockJob?.cancel()
        aiJob?.cancel()
        conditionalJob?.cancel()
        if (playEndSound) {
            val endSound = if (result == GameResult.DRAW) SoundEffect.DRAW else SoundEffect.GAME_END
            soundPlayer.play(endSound, soundEnabled, vibrate = vibrationEnabled)
        }

        val cur = _state.value
        if (cur.result != GameResult.IN_PROGRESS) return
        if (!isAppInForeground && playEndSound) {
            val oppName = when (cur.playerSide) {
                PieceColor.WHITE -> cur.blackName
                PieceColor.BLACK -> cur.whiteName
                null -> cur.blackName
            }
            chessMoveNotifier.notifyOpponentOrEndIfMinimized(
                opponentName = oppName,
                moveSan = cur.sanHistory.lastOrNull() ?: "",
                nextTurnLabel = "",
                isCheck = false,
                gameOverResult = result,
                termination = reason
            )
        }
        if (!skipBtNotify && cur.config.opponentMode == PlayOpponentMode.BLUETOOTH_FRIEND && reason == TerminationReason.RESIGNATION) {
            val sender = if (cur.playerSide == PieceColor.WHITE) cur.whiteName else cur.blackName
            bluetoothManager?.sendPacket(BtPacket.ResignSync(sender))
        }
        if (!skipOnlineNotify && cur.config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE) {
            val roomId = cur.config.onlineRoomId
            if (!roomId.isNullOrBlank()) {
                val winnerUid = when {
                    result == GameResult.WHITE_WIN ->
                        if (cur.playerSide == PieceColor.WHITE) (currentOnlineUid ?: "") else (cur.config.onlineOpponentUid ?: "")
                    result == GameResult.BLACK_WIN ->
                        if (cur.playerSide == PieceColor.BLACK) (currentOnlineUid ?: "") else (cur.config.onlineOpponentUid ?: "")
                    else -> ""
                }
                onFinishOnlineRoom?.invoke(roomId, result, reason.label, winnerUid)
            }
        }

        _state.update {
            it.copy(
                result = result,
                termination = reason,
                isAiThinking = false,
                castleGuides = emptyList(),
                conditionalMoves = emptyList(),
                onlineRoomStatus = if (cur.config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE) "finished" else it.onlineRoomStatus,
                statusMessage = "${result.displayLabel} · ${reason.label}"
            )
        }

        viewModelScope.launch(NonCancellable) {
            try {
                val isRatedGame = cur.config.isRated &&
                    cur.config.opponentMode != PlayOpponentMode.SPECTATOR &&
                    cur.config.opponentMode != PlayOpponentMode.PASS_AND_PLAY

                val accuracy = withContext(Dispatchers.Default) {
                    estimateMatchAccuracy(cur.boardHistory, cur.sanHistory, cur.playerSide)
                }

                val matchId = persistMutex.withLock {
                    try { repository.clearOngoingGame() } catch (_: Throwable) {}
                    persistMatchSnapshot(
                        cur = cur,
                        result = result,
                        terminationLabel = reason.label,
                        isRated = isRatedGame,
                        accuracyPercent = accuracy,
                        existingMatchId = cur.autoSavedHistoryId
                    )
                }
                val saved = withContext(NonCancellable) { repository.getMatchById(matchId) }
                val wDelta = saved?.let { it.whiteRatingAfter - it.whiteRatingBefore }
                val bDelta = saved?.let { it.blackRatingAfter - it.blackRatingBefore }

                val oppRating = if (cur.playerSide == PieceColor.WHITE) cur.blackRating else cur.whiteRating
                val score = when {
                    cur.playerSide == null -> null
                    result == GameResult.DRAW -> 0.5
                    (result == GameResult.WHITE_WIN && cur.playerSide == PieceColor.WHITE) ||
                        (result == GameResult.BLACK_WIN && cur.playerSide == PieceColor.BLACK) -> 1.0
                    else -> 0.0
                }
                val perfRating = if (score != null && cur.sanHistory.isNotEmpty()) {
                    RatingCalculator.performanceRating(oppRating, score, accuracy)
                } else null

                _state.update {
                    it.copy(
                        savedMatchId = matchId,
                        autoSavedHistoryId = matchId,
                        whiteRatingDelta = wDelta,
                        blackRatingDelta = bDelta,
                        postGameAccuracy = if (cur.sanHistory.isNotEmpty()) accuracy else null,
                        postGamePerfRating = perfRating
                    )
                }

                val tId = cur.config.tournamentId
                val tMatchId = cur.config.tournamentMatchId
                if (tId != null && tMatchId != null) {
                    withContext(NonCancellable) {
                        repository.completeTournamentMatchAndSimulateRound(tId, tMatchId, result, matchId)
                    }
                }
            } catch (_: Throwable) {
                // Ignore DB errors if test database already closed during teardown
            }
        }
    }

    private fun estimateMatchAccuracy(
        boards: List<ChessBoard>,
        sanMoves: List<String>,
        playerSide: PieceColor?
    ): Double {
        if (sanMoves.isEmpty() || boards.size < 2) return 0.0
        val sampleIndices = sanMoves.indices.filter { idx ->
            val moverIsWhite = idx % 2 == 0
            playerSide == null || (playerSide == PieceColor.WHITE && moverIsWhite) || (playerSide == PieceColor.BLACK && !moverIsWhite)
        }.takeLast(10)
        if (sampleIndices.isEmpty()) return 75.0

        var totalAcc = 0.0
        var counted = 0
        for (i in sampleIndices) {
            val before = boards.getOrNull(i) ?: continue
            val after = boards.getOrNull(i + 1) ?: continue
            val evalBefore = engine.analyzePosition(before, maxDepth = 2, timeLimitMs = 35L)
            val evalAfter = engine.analyzePosition(after, maxDepth = 2, timeLimitMs = 35L)
            val isWhiteMove = before.sideToMove == PieceColor.WHITE
            val bestCp = if (isWhiteMove) evalBefore.centipawnsWhite else -evalBefore.centipawnsWhite
            val playedCp = if (isWhiteMove) evalAfter.centipawnsWhite else -evalAfter.centipawnsWhite
            val cpLoss = (bestCp - playedCp).coerceIn(0, 600)
            val moveAcc = (103.0 - (cpLoss * 0.22)).coerceIn(30.0, 99.5)
            totalAcc += moveAcc
            counted++
        }
        return if (counted == 0) 75.0 else (totalAcc / counted).coerceIn(25.0, 99.5)
    }

    private suspend fun persistMatchSnapshot(
        cur: ActiveGameState,
        result: GameResult,
        terminationLabel: String,
        isRated: Boolean,
        accuracyPercent: Double,
        existingMatchId: Long? = null
    ): Long = withContext(NonCancellable) {
        val durationSec = ((System.currentTimeMillis() - cur.gameStartTimestampMs) / 1000L).coerceAtLeast(1L)
        val pgn = ChessBoard.buildPgn(
            event = when (cur.config.opponentMode) {
                PlayOpponentMode.TOURNAMENT -> "Grandmaster Tournament"
                PlayOpponentMode.BLUETOOTH_FRIEND -> "Grandmaster Bluetooth Match"
                PlayOpponentMode.ONLINE_FIRESTORE -> "Grandmaster Online 1v1"
                else -> if (isRated) "Grandmaster Rated Match" else "Grandmaster Casual Match"
            },
            whiteName = cur.whiteName,
            blackName = cur.blackName,
            whiteElo = cur.whiteRating,
            blackElo = cur.blackRating,
            result = result,
            variant = cur.config.variant,
            startFen = cur.startFen,
            sanMoves = cur.sanHistory,
            dateStr = LocalDate.now().toString().replace('-', '.'),
            opening = "${cur.openingEco} ${cur.openingName}"
        )
        val opponentRating = if (cur.playerSide == PieceColor.WHITE) cur.blackRating else cur.whiteRating
        repository.recordCompletedMatch(
            whiteName = cur.whiteName,
            blackName = cur.blackName,
            opponentRating = opponentRating,
            playerSide = cur.playerSide,
            variant = cur.config.variant,
            category = cur.config.timeControl.category,
            timeControlLabel = cur.config.timeControl.label,
            chess960Position = cur.chess960Pos,
            result = result,
            termination = terminationLabel,
            openingEco = cur.openingEco,
            openingName = cur.openingName,
            movesSan = cur.sanHistory,
            startFen = cur.startFen,
            finalFen = cur.board.toFen(),
            durationSeconds = durationSec,
            accuracyPercent = accuracyPercent,
            pgnText = pgn,
            isRated = isRated,
            existingMatchId = existingMatchId
        )
    }

    override fun onCleared() {
        super.onCleared()
        startGameJob?.cancel()
        clockJob?.cancel()
        aiJob?.cancel()
        coachJob?.cancel()
        liveEvalJob?.cancel()
        conditionalJob?.cancel()
        btObserverJob?.cancel()
        voiceObserverJob?.cancel()
        coachVoiceEngine?.stop()
    }

    companion object {
        fun computeCastleGuides(
            board: ChessBoard,
            whiteHasCastled: Boolean,
            blackHasCastled: Boolean,
            targetSide: PieceColor?,
            enabled: Boolean
        ): List<CastleDirectionGuide> {
            if (!enabled || board.variant != GameVariant.FISCHER960) return emptyList()
            val side = targetSide ?: board.sideToMove
            val alreadyCastled = if (side == PieceColor.WHITE) whiteHasCastled else blackHasCastled
            if (alreadyCastled) return emptyList()

            val backRank = if (side == PieceColor.WHITE) 0 else 7
            val kingSq = board.findKing(side)
            if (kingSq !in 0..63 || Square.rankOf(kingSq) != backRank) return emptyList()

            val ksRookFile = if (side == PieceColor.WHITE) board.whiteCastleKingsideRookFile else board.blackCastleKingsideRookFile
            val qsRookFile = if (side == PieceColor.WHITE) board.whiteCastleQueensideRookFile else board.blackCastleQueensideRookFile
            val legalMoves = if (board.sideToMove == side) board.generateLegalMoves() else emptyList()

            val guides = mutableListOf<CastleDirectionGuide>()
            if (ksRookFile in 0..7) {
                guides.add(
                    CastleDirectionGuide(
                        fromKingSq = kingSq,
                        toKingSq = Square.of(6, backRank),
                        fromRookSq = Square.of(ksRookFile, backRank),
                        toRookSq = Square.of(5, backRank),
                        isKingside = true,
                        isCurrentlyLegal = legalMoves.any { it.isCastling && it.castleKingside }
                    )
                )
            }
            if (qsRookFile in 0..7) {
                guides.add(
                    CastleDirectionGuide(
                        fromKingSq = kingSq,
                        toKingSq = Square.of(2, backRank),
                        fromRookSq = Square.of(qsRookFile, backRank),
                        toRookSq = Square.of(3, backRank),
                        isKingside = false,
                        isCurrentlyLegal = legalMoves.any { it.isCastling && !it.castleKingside }
                    )
                )
            }
            return guides
        }

        private fun ratingForFormat(profile: PlayerProfileEntity, formatKey: String): Int = when (formatKey) {
            "BULLET" -> profile.bulletRating
            "BLITZ" -> profile.blitzRating
            "RAPID" -> profile.rapidRating
            "CLASSICAL" -> profile.classicalRating
            else -> profile.fischerRating
        }

        private fun gamesForFormat(profile: PlayerProfileEntity, formatKey: String): Int = when (formatKey) {
            "BULLET" -> profile.bulletWins + profile.bulletLosses + profile.bulletDraws
            "BLITZ" -> profile.blitzWins + profile.blitzLosses + profile.blitzDraws
            "RAPID" -> profile.rapidWins + profile.rapidLosses + profile.rapidDraws
            "CLASSICAL" -> profile.classicalWins + profile.classicalLosses + profile.classicalDraws
            else -> profile.fischerWins + profile.fischerLosses + profile.fischerDraws
        }
    }
}
