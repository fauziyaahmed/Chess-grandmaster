package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.coach.VoiceMoveParser
import com.example.chess.engine.ChessBoard
import com.example.chess.engine.ChessPuzzle
import com.example.chess.engine.GameResult
import com.example.chess.engine.Move
import com.example.chess.engine.PieceColor
import com.example.chess.engine.PieceType
import com.example.chess.engine.PuzzleDifficulty
import com.example.chess.engine.PuzzleLibrary
import com.example.chess.engine.Square
import com.example.chess.engine.TacticalThemeFilter
import com.example.data.ChessSoundPlayer
import com.example.data.SoundEffect
import com.example.data.SoundPack
import com.example.data.repository.ChessRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

import kotlinx.coroutines.Job

enum class PuzzleStatus {
    SOLVING,
    WRONG_TRY,
    SOLVED
}

enum class PuzzleTrainerMode(val label: String) {
    ADAPTIVE("Adaptive"),
    PUZZLE_RUSH("Rush 3:00"),
    SURVIVAL("Survival 3♥"),
    DAILY_STREAK("Streak Ladder"),
    THEME_DRILLS("Theme Drills")
}

data class PuzzleUiState(
    val trainerMode: PuzzleTrainerMode = PuzzleTrainerMode.ADAPTIVE,
    val currentPuzzle: ChessPuzzle = PuzzleLibrary.puzzleForDate(),
    val isDailyChallenge: Boolean = true,
    val selectedDifficultyFilter: PuzzleDifficulty? = null,
    val selectedThemeFilter: TacticalThemeFilter = TacticalThemeFilter.ALL,
    val board: ChessBoard = ChessBoard.fromFen(PuzzleLibrary.puzzleForDate().fen),
    val stepIndex: Int = 0,
    val sanHistory: List<String> = emptyList(),
    val uciHistory: List<String> = emptyList(),
    val selectedSquare: Int? = null,
    val legalMovesForSelected: List<Move> = emptyList(),
    val lastMoveFrom: Int? = null,
    val lastMoveTo: Int? = null,
    val hintFrom: Int? = null,
    val hintTo: Int? = null,
    val hintsUsed: Int = 0,
    val status: PuzzleStatus = PuzzleStatus.SOLVING,
    val ratingDelta: Int? = null,
    val showHintText: Boolean = false,
    val playerSide: PieceColor = PieceColor.WHITE,
    val isDailyStreakMode: Boolean = false,
    val streakRunCurrent: Int = 0,
    val streakRunTotal: Int = 0,
    val streakRunIndex: Int = 0,
    val streakRunEnded: Boolean = false,
    val rushTimeRemainingSec: Int = 180,
    val isRushActive: Boolean = false,
    val rushEnded: Boolean = false,
    val rushScore: Int = 0,
    val rushStrikes: Int = 0,
    val survivalLivesRemaining: Int = 3,
    val survivalEnded: Boolean = false,
    val survivalScore: Int = 0,
    val comboStreak: Int = 0,
    val isReplayingSolution: Boolean = false
)

class PuzzleViewModel(
    private val repository: ChessRepository,
    private val soundPlayer: ChessSoundPlayer
) : ViewModel() {

    private val _state = MutableStateFlow(PuzzleUiState())
    val state: StateFlow<PuzzleUiState> = _state.asStateFlow()

    private val _dailySolvedEvents = MutableSharedFlow<Long>(extraBufferCapacity = 4)
    val dailySolvedEvents: SharedFlow<Long> = _dailySolvedEvents.asSharedFlow()

    private val _streakRunScoreEvents = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val streakRunScoreEvents: SharedFlow<Int> = _streakRunScoreEvents.asSharedFlow()

    private val _rushScoreEvents = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val rushScoreEvents: SharedFlow<Int> = _rushScoreEvents.asSharedFlow()

    private val _survivalScoreEvents = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val survivalScoreEvents: SharedFlow<Int> = _survivalScoreEvents.asSharedFlow()

    private var soundEnabled = true
    private var hasRecordedAttemptForCurrent = false
    private var streakQueue: List<ChessPuzzle> = emptyList()
    private var rushQueue: List<ChessPuzzle> = emptyList()
    private var rushIndex: Int = 0
    private var survivalQueue: List<ChessPuzzle> = emptyList()
    private var survivalIndex: Int = 0
    private var rushTimerJob: Job? = null
    private var autoAdvanceJob: Job? = null
    private var replayJob: Job? = null

    init {
        loadDailyPuzzle()
    }

    fun syncSound(
        enabled: Boolean,
        volume: Float = 0.85f,
        pack: SoundPack = SoundPack.CLASSIC_WOOD,
        vibration: Boolean = true
    ) {
        soundEnabled = enabled
        soundPlayer.configure(volume, pack, vibration)
    }

    fun selectTrainerMode(mode: PuzzleTrainerMode) {
        when (mode) {
            PuzzleTrainerMode.ADAPTIVE -> {
                rushTimerJob?.cancel()
                autoAdvanceJob?.cancel()
                replayJob?.cancel()
                val cur = _state.value
                val pool = PuzzleLibrary.filterPuzzles(cur.selectedDifficultyFilter, cur.selectedThemeFilter)
                    .ifEmpty { PuzzleLibrary.ALL_PUZZLES }
                val next = pool.firstOrNull { it.id != cur.currentPuzzle.id } ?: pool.first()
                loadPuzzleInternal(next, isDaily = false, mode = PuzzleTrainerMode.ADAPTIVE)
            }
            PuzzleTrainerMode.PUZZLE_RUSH -> startPuzzleRush()
            PuzzleTrainerMode.SURVIVAL -> startSurvivalMode()
            PuzzleTrainerMode.DAILY_STREAK -> startDailyStreakRun()
            PuzzleTrainerMode.THEME_DRILLS -> {
                rushTimerJob?.cancel()
                autoAdvanceJob?.cancel()
                replayJob?.cancel()
                val theme = if (_state.value.selectedThemeFilter == TacticalThemeFilter.ALL) {
                    TacticalThemeFilter.FORK
                } else {
                    _state.value.selectedThemeFilter
                }
                val pool = PuzzleLibrary.filterPuzzles(null, theme).ifEmpty { PuzzleLibrary.ALL_PUZZLES }
                _state.update { it.copy(selectedThemeFilter = theme, selectedDifficultyFilter = null) }
                loadPuzzleInternal(pool.first(), isDaily = false, mode = PuzzleTrainerMode.THEME_DRILLS)
            }
        }
    }

    fun loadDailyPuzzle() {
        loadPuzzle(PuzzleLibrary.puzzleForDate(), isDaily = true)
    }

    fun startDailyStreakRun() {
        rushTimerJob?.cancel()
        autoAdvanceJob?.cancel()
        replayJob?.cancel()
        val ladder = PuzzleLibrary.streakLadderForDate()
        streakQueue = ladder
        val firstPuzzle = ladder.first()
        hasRecordedAttemptForCurrent = false
        val startBoard = ChessBoard.fromFen(firstPuzzle.fen)
        _state.value = PuzzleUiState(
            trainerMode = PuzzleTrainerMode.DAILY_STREAK,
            currentPuzzle = firstPuzzle,
            isDailyChallenge = true,
            selectedDifficultyFilter = null,
            board = startBoard,
            stepIndex = 0,
            playerSide = startBoard.sideToMove,
            isDailyStreakMode = true,
            streakRunCurrent = 0,
            streakRunTotal = ladder.size,
            streakRunIndex = 0,
            streakRunEnded = false
        )
    }

    fun startPuzzleRush(durationSec: Int = 180) {
        rushTimerJob?.cancel()
        autoAdvanceJob?.cancel()
        replayJob?.cancel()
        rushQueue = PuzzleLibrary.ALL_PUZZLES.sortedBy { it.rating }
        rushIndex = 0
        val firstPuzzle = rushQueue.first()
        hasRecordedAttemptForCurrent = false
        val startBoard = ChessBoard.fromFen(firstPuzzle.fen)
        _state.value = PuzzleUiState(
            trainerMode = PuzzleTrainerMode.PUZZLE_RUSH,
            currentPuzzle = firstPuzzle,
            isDailyChallenge = false,
            board = startBoard,
            stepIndex = 0,
            playerSide = startBoard.sideToMove,
            rushTimeRemainingSec = durationSec.coerceIn(30, 300),
            isRushActive = true,
            rushEnded = false,
            rushScore = 0,
            rushStrikes = 0,
            comboStreak = 0
        )
        rushTimerJob = viewModelScope.launch {
            while (_state.value.isRushActive && !_state.value.rushEnded && _state.value.rushTimeRemainingSec > 0) {
                delay(1000L)
                _state.update { cur ->
                    if (!cur.isRushActive || cur.rushEnded) cur
                    else {
                        val nextSec = (cur.rushTimeRemainingSec - 1).coerceAtLeast(0)
                        if (nextSec == 0) {
                            _rushScoreEvents.tryEmit(cur.rushScore)
                            cur.copy(rushTimeRemainingSec = 0, isRushActive = false, rushEnded = true)
                        } else {
                            cur.copy(rushTimeRemainingSec = nextSec)
                        }
                    }
                }
            }
        }
    }

    fun startSurvivalMode() {
        rushTimerJob?.cancel()
        autoAdvanceJob?.cancel()
        replayJob?.cancel()
        survivalQueue = PuzzleLibrary.ALL_PUZZLES.sortedBy { it.rating }
        survivalIndex = 0
        val firstPuzzle = survivalQueue.first()
        hasRecordedAttemptForCurrent = false
        val startBoard = ChessBoard.fromFen(firstPuzzle.fen)
        _state.value = PuzzleUiState(
            trainerMode = PuzzleTrainerMode.SURVIVAL,
            currentPuzzle = firstPuzzle,
            isDailyChallenge = false,
            board = startBoard,
            stepIndex = 0,
            playerSide = startBoard.sideToMove,
            survivalLivesRemaining = 3,
            survivalEnded = false,
            survivalScore = 0,
            comboStreak = 0
        )
    }

    fun replaySolution() {
        val cur = _state.value
        if (cur.isReplayingSolution) return
        val puzzle = cur.currentPuzzle
        if (puzzle.solutionUci.isEmpty()) return
        replayJob?.cancel()
        replayJob = viewModelScope.launch {
            var board = ChessBoard.fromFen(puzzle.fen)
            val sans = mutableListOf<String>()
            val ucis = mutableListOf<String>()
            _state.update {
                it.copy(
                    board = board,
                    stepIndex = 0,
                    sanHistory = emptyList(),
                    uciHistory = emptyList(),
                    selectedSquare = null,
                    legalMovesForSelected = emptyList(),
                    lastMoveFrom = null,
                    lastMoveTo = null,
                    isReplayingSolution = true,
                    showHintText = true
                )
            }
            for ((idx, uci) in puzzle.solutionUci.withIndex()) {
                delay(620L)
                val legal = board.generateLegalMoves()
                val move = legal.firstOrNull { it.toUci() == uci } ?: break
                val san = board.toSan(move, legal)
                board = board.makeMove(move)
                sans.add(san)
                ucis.add(move.toUci())
                val isCheck = board.isInCheck(board.sideToMove)
                soundPlayer.play(if (isCheck) SoundEffect.CHECK else SoundEffect.MOVE, soundEnabled)
                _state.update {
                    it.copy(
                        board = board,
                        stepIndex = idx + 1,
                        sanHistory = sans.toList(),
                        uciHistory = ucis.toList(),
                        lastMoveFrom = move.from,
                        lastMoveTo = move.to
                    )
                }
            }
            _state.update {
                it.copy(
                    isReplayingSolution = false,
                    status = PuzzleStatus.SOLVED
                )
            }
        }
    }

    fun setDifficultyFilter(difficulty: PuzzleDifficulty?) {
        val currentTheme = _state.value.selectedThemeFilter
        val exactPool = PuzzleLibrary.filterPuzzles(difficulty, currentTheme)
        val effectiveTheme = if (exactPool.isEmpty()) TacticalThemeFilter.ALL else currentTheme
        val pool = if (exactPool.isNotEmpty()) exactPool else PuzzleLibrary.filterPuzzles(difficulty, TacticalThemeFilter.ALL)
        _state.update { it.copy(selectedDifficultyFilter = difficulty, selectedThemeFilter = effectiveTheme) }
        val next = pool.firstOrNull { it.id != _state.value.currentPuzzle.id } ?: pool.first()
        loadPuzzle(next, isDaily = false)
    }

    fun setThemeFilter(theme: TacticalThemeFilter) {
        val currentDifficulty = _state.value.selectedDifficultyFilter
        val exactPool = PuzzleLibrary.filterPuzzles(currentDifficulty, theme)
        val effectiveDifficulty = if (exactPool.isEmpty()) null else currentDifficulty
        val pool = if (exactPool.isNotEmpty()) exactPool else PuzzleLibrary.filterPuzzles(null, theme)
        _state.update { it.copy(selectedThemeFilter = theme, selectedDifficultyFilter = effectiveDifficulty) }
        val curId = _state.value.currentPuzzle.id
        val next = pool.firstOrNull { it.id != curId } ?: pool.firstOrNull() ?: PuzzleLibrary.ALL_PUZZLES.first()
        loadPuzzleInternal(
            next,
            isDaily = false,
            mode = if (_state.value.trainerMode == PuzzleTrainerMode.THEME_DRILLS) PuzzleTrainerMode.THEME_DRILLS else PuzzleTrainerMode.ADAPTIVE
        )
    }

    fun nextTrainingPuzzle() {
        val cur = _state.value
        when (cur.trainerMode) {
            PuzzleTrainerMode.DAILY_STREAK -> {
                if (cur.streakRunEnded) startDailyStreakRun() else advanceStreakPuzzle()
                return
            }
            PuzzleTrainerMode.PUZZLE_RUSH -> {
                if (cur.rushEnded) startPuzzleRush() else advanceRushPuzzle()
                return
            }
            PuzzleTrainerMode.SURVIVAL -> {
                if (cur.survivalEnded) startSurvivalMode() else advanceSurvivalPuzzle()
                return
            }
            else -> {
                val pool = PuzzleLibrary.filterPuzzles(cur.selectedDifficultyFilter, cur.selectedThemeFilter)
                    .ifEmpty { PuzzleLibrary.ALL_PUZZLES }
                val curIdx = pool.indexOfFirst { it.id == cur.currentPuzzle.id }
                val next = pool[(curIdx + 1) % pool.size]
                loadPuzzleInternal(next, isDaily = false, mode = cur.trainerMode)
            }
        }
    }

    private fun advanceRushPuzzle() {
        if (rushQueue.isEmpty()) rushQueue = PuzzleLibrary.ALL_PUZZLES.sortedBy { it.rating }
        rushIndex = (rushIndex + 1) % rushQueue.size
        val nextPuzzle = rushQueue[rushIndex]
        hasRecordedAttemptForCurrent = false
        val startBoard = ChessBoard.fromFen(nextPuzzle.fen)
        _state.update {
            it.copy(
                currentPuzzle = nextPuzzle,
                board = startBoard,
                stepIndex = 0,
                sanHistory = emptyList(),
                uciHistory = emptyList(),
                selectedSquare = null,
                legalMovesForSelected = emptyList(),
                lastMoveFrom = null,
                lastMoveTo = null,
                hintFrom = null,
                hintTo = null,
                hintsUsed = 0,
                status = PuzzleStatus.SOLVING,
                ratingDelta = null,
                showHintText = false,
                playerSide = startBoard.sideToMove
            )
        }
    }

    private fun advanceSurvivalPuzzle() {
        if (survivalQueue.isEmpty()) survivalQueue = PuzzleLibrary.ALL_PUZZLES.sortedBy { it.rating }
        survivalIndex = (survivalIndex + 1) % survivalQueue.size
        val nextPuzzle = survivalQueue[survivalIndex]
        hasRecordedAttemptForCurrent = false
        val startBoard = ChessBoard.fromFen(nextPuzzle.fen)
        _state.update {
            it.copy(
                currentPuzzle = nextPuzzle,
                board = startBoard,
                stepIndex = 0,
                sanHistory = emptyList(),
                uciHistory = emptyList(),
                selectedSquare = null,
                legalMovesForSelected = emptyList(),
                lastMoveFrom = null,
                lastMoveTo = null,
                hintFrom = null,
                hintTo = null,
                hintsUsed = 0,
                status = PuzzleStatus.SOLVING,
                ratingDelta = null,
                showHintText = false,
                playerSide = startBoard.sideToMove
            )
        }
    }

    fun advanceStreakPuzzle() {
        val cur = _state.value
        if (!cur.isDailyStreakMode || streakQueue.isEmpty()) {
            startDailyStreakRun()
            return
        }
        val nextIdx = (cur.streakRunIndex + 1) % streakQueue.size
        val nextPuzzle = streakQueue[nextIdx]
        hasRecordedAttemptForCurrent = false
        val startBoard = ChessBoard.fromFen(nextPuzzle.fen)
        _state.value = PuzzleUiState(
            trainerMode = PuzzleTrainerMode.DAILY_STREAK,
            currentPuzzle = nextPuzzle,
            isDailyChallenge = nextIdx == 0,
            selectedDifficultyFilter = null,
            board = startBoard,
            stepIndex = 0,
            playerSide = startBoard.sideToMove,
            isDailyStreakMode = true,
            streakRunCurrent = cur.streakRunCurrent,
            streakRunTotal = streakQueue.size,
            streakRunIndex = nextIdx,
            streakRunEnded = false,
            comboStreak = cur.comboStreak
        )
    }

    fun loadPuzzle(puzzle: ChessPuzzle, isDaily: Boolean) {
        loadPuzzleInternal(puzzle, isDaily, PuzzleTrainerMode.ADAPTIVE)
    }

    private fun loadPuzzleInternal(puzzle: ChessPuzzle, isDaily: Boolean, mode: PuzzleTrainerMode) {
        rushTimerJob?.cancel()
        autoAdvanceJob?.cancel()
        replayJob?.cancel()
        hasRecordedAttemptForCurrent = false
        val startBoard = ChessBoard.fromFen(puzzle.fen)
        _state.value = PuzzleUiState(
            trainerMode = mode,
            currentPuzzle = puzzle,
            isDailyChallenge = isDaily,
            selectedDifficultyFilter = _state.value.selectedDifficultyFilter,
            selectedThemeFilter = _state.value.selectedThemeFilter,
            board = startBoard,
            stepIndex = 0,
            playerSide = startBoard.sideToMove,
            isDailyStreakMode = false,
            comboStreak = _state.value.comboStreak
        )
    }

    fun retryPuzzle() {
        val cur = _state.value
        when (cur.trainerMode) {
            PuzzleTrainerMode.DAILY_STREAK -> startDailyStreakRun()
            PuzzleTrainerMode.PUZZLE_RUSH -> startPuzzleRush()
            PuzzleTrainerMode.SURVIVAL -> startSurvivalMode()
            else -> loadPuzzleInternal(cur.currentPuzzle, cur.isDailyChallenge, cur.trainerMode)
        }
    }

    fun requestHint() {
        val cur = _state.value
        if (cur.status == PuzzleStatus.SOLVED) return
        val expectedUci = cur.currentPuzzle.solutionUci.getOrNull(cur.stepIndex) ?: return
        val fromSq = Square.fromAlgebraic(expectedUci.substring(0, 2))
        val toSq = Square.fromAlgebraic(expectedUci.substring(2, 4))
        _state.update {
            it.copy(
                hintFrom = fromSq,
                hintTo = toSq,
                hintsUsed = it.hintsUsed + 1,
                showHintText = true
            )
        }
    }

    fun onSquareTapped(sq: Int) {
        val cur = _state.value
        if (cur.status == PuzzleStatus.SOLVED || cur.streakRunEnded || cur.rushEnded || cur.survivalEnded || cur.isReplayingSolution) return
        if (cur.board.sideToMove != cur.playerSide) return

        val selected = cur.selectedSquare
        if (selected != null) {
            val matching = cur.legalMovesForSelected.filter { it.to == sq }
            if (matching.isNotEmpty()) {
                val expectedUci = cur.currentPuzzle.solutionUci.getOrNull(cur.stepIndex) ?: return
                val chosenMove = if (matching.size > 1) {
                    matching.firstOrNull { it.toUci() == expectedUci } ?: matching.first { it.promotion == PieceType.QUEEN }
                } else {
                    matching[0]
                }
                submitMove(chosenMove)
                return
            }
        }

        val piece = cur.board.pieceAt(sq)
        if (piece != null && piece.color == cur.playerSide) {
            _state.update {
                it.copy(
                    selectedSquare = sq,
                    legalMovesForSelected = cur.board.generateLegalMovesFrom(sq),
                    status = PuzzleStatus.SOLVING
                )
            }
        } else {
            _state.update { it.copy(selectedSquare = null, legalMovesForSelected = emptyList()) }
        }
    }

    fun submitNotationMove(rawInput: String): Boolean {
        val cur = _state.value
        if (cur.status == PuzzleStatus.SOLVED || cur.streakRunEnded || cur.rushEnded || cur.survivalEnded || cur.isReplayingSolution) return false
        if (cur.board.sideToMove != cur.playerSide) return false
        val move = VoiceMoveParser.parseSpokenMove(rawInput, cur.board) ?: return false
        submitMove(move)
        return true
    }

    private fun submitMove(move: Move) {
        val cur = _state.value
        val puzzle = cur.currentPuzzle
        val expectedUci = puzzle.solutionUci.getOrNull(cur.stepIndex) ?: return
        val legalBefore = cur.board.generateLegalMoves()
        val san = cur.board.toSan(move, legalBefore)
        val isCapture = cur.board.pieceAt(move.to) != null || move.isEnPassant
        val nextBoard = cur.board.makeMove(move)
        val isCheck = nextBoard.isInCheck(nextBoard.sideToMove)
        val (termRes, termReason) = nextBoard.evaluateTermination()
        val isImmediateMate = (termRes == GameResult.WHITE_WIN && cur.playerSide == PieceColor.WHITE) ||
            (termRes == GameResult.BLACK_WIN && cur.playerSide == PieceColor.BLACK)

        if (move.toUci() == expectedUci || isImmediateMate) {
            val nextStep = cur.stepIndex + 1
            val isComplete = isImmediateMate || nextStep >= puzzle.solutionUci.size

            when {
                isImmediateMate || (isComplete && termReason == com.example.chess.engine.TerminationReason.CHECKMATE) ->
                    soundPlayer.play(SoundEffect.CHECKMATE, soundEnabled)
                isComplete -> soundPlayer.play(SoundEffect.PUZZLE_SUCCESS, soundEnabled)
                isCheck -> soundPlayer.play(SoundEffect.CHECK, soundEnabled)
                move.isCastling -> soundPlayer.play(SoundEffect.CASTLE, soundEnabled)
                move.promotion != null -> soundPlayer.play(SoundEffect.PROMOTE, soundEnabled)
                isCapture -> soundPlayer.play(SoundEffect.CAPTURE, soundEnabled)
                else -> soundPlayer.play(SoundEffect.MOVE, soundEnabled)
            }

            _state.update {
                it.copy(
                    board = nextBoard,
                    stepIndex = nextStep,
                    sanHistory = it.sanHistory + san,
                    uciHistory = it.uciHistory + move.toUci(),
                    selectedSquare = null,
                    legalMovesForSelected = emptyList(),
                    lastMoveFrom = move.from,
                    lastMoveTo = move.to,
                    hintFrom = null,
                    hintTo = null,
                    status = if (isComplete) PuzzleStatus.SOLVED else PuzzleStatus.SOLVING
                )
            }

            if (isComplete) {
                onPuzzleSolved(skipSound = true)
            } else {
                // Play forced opponent reply automatically
                viewModelScope.launch {
                    delay(350L)
                    val afterWait = _state.value
                    val replyUci = puzzle.solutionUci.getOrNull(afterWait.stepIndex) ?: return@launch
                    val replyLegal = afterWait.board.generateLegalMoves()
                    val replyMove = replyLegal.firstOrNull { it.toUci() == replyUci }
                    if (replyMove != null) {
                        val replySan = afterWait.board.toSan(replyMove, replyLegal)
                        val replyCapture = afterWait.board.pieceAt(replyMove.to) != null || replyMove.isEnPassant
                        val b2 = afterWait.board.makeMove(replyMove)
                        val replyCheck = b2.isInCheck(b2.sideToMove)
                        when {
                            replyCheck -> soundPlayer.play(SoundEffect.CHECK, soundEnabled)
                            replyCapture -> soundPlayer.play(SoundEffect.CAPTURE, soundEnabled)
                            else -> soundPlayer.play(SoundEffect.OPPONENT_MOVE, soundEnabled)
                        }
                        _state.update {
                            it.copy(
                                board = b2,
                                stepIndex = it.stepIndex + 1,
                                sanHistory = it.sanHistory + replySan,
                                uciHistory = it.uciHistory + replyMove.toUci(),
                                lastMoveFrom = replyMove.from,
                                lastMoveTo = replyMove.to
                            )
                        }
                    }
                }
            }
        } else {
            soundPlayer.play(SoundEffect.PUZZLE_FAIL, soundEnabled)
            _state.update {
                val nextStrikes = if (it.trainerMode == PuzzleTrainerMode.PUZZLE_RUSH) it.rushStrikes + 1 else it.rushStrikes
                val rushOver = it.trainerMode == PuzzleTrainerMode.PUZZLE_RUSH && nextStrikes >= 3
                val nextLives = if (it.trainerMode == PuzzleTrainerMode.SURVIVAL) (it.survivalLivesRemaining - 1).coerceAtLeast(0) else it.survivalLivesRemaining
                val survOver = it.trainerMode == PuzzleTrainerMode.SURVIVAL && nextLives == 0
                if (rushOver) {
                    rushTimerJob?.cancel()
                    _rushScoreEvents.tryEmit(it.rushScore)
                }
                if (survOver) {
                    _survivalScoreEvents.tryEmit(it.survivalScore)
                }
                it.copy(
                    selectedSquare = null,
                    legalMovesForSelected = emptyList(),
                    status = PuzzleStatus.WRONG_TRY,
                    streakRunEnded = it.isDailyStreakMode,
                    rushStrikes = nextStrikes,
                    isRushActive = if (rushOver) false else it.isRushActive,
                    rushEnded = it.rushEnded || rushOver,
                    survivalLivesRemaining = nextLives,
                    survivalEnded = it.survivalEnded || survOver,
                    comboStreak = 0
                )
            }
            if (!hasRecordedAttemptForCurrent) {
                hasRecordedAttemptForCurrent = true
                viewModelScope.launch {
                    val delta = repository.recordPuzzleResult(
                        puzzleId = puzzle.id,
                        puzzleTitle = puzzle.title,
                        difficulty = puzzle.difficulty,
                        puzzleRating = puzzle.rating,
                        isDaily = cur.isDailyChallenge,
                        solved = false,
                        hintsUsed = cur.hintsUsed
                    )
                    _state.update { it.copy(ratingDelta = delta) }
                }
            }
        }
    }

    private fun onPuzzleSolved(skipSound: Boolean = false) {
        if (!skipSound) {
            soundPlayer.play(SoundEffect.PUZZLE_SUCCESS, soundEnabled)
        }
        val cur = _state.value
        val nextCombo = cur.comboStreak + 1
        if (cur.isDailyChallenge) {
            _dailySolvedEvents.tryEmit(LocalDate.now().toEpochDay())
        }
        when (cur.trainerMode) {
            PuzzleTrainerMode.DAILY_STREAK -> {
                val newStreakScore = cur.streakRunCurrent + 1
                _state.update { it.copy(streakRunCurrent = newStreakScore, comboStreak = nextCombo) }
                _streakRunScoreEvents.tryEmit(newStreakScore)
            }
            PuzzleTrainerMode.PUZZLE_RUSH -> {
                val newRush = cur.rushScore + 1
                _state.update { it.copy(rushScore = newRush, comboStreak = nextCombo) }
                _rushScoreEvents.tryEmit(newRush)
                autoAdvanceJob?.cancel()
                autoAdvanceJob = viewModelScope.launch {
                    delay(420L)
                    if (_state.value.trainerMode == PuzzleTrainerMode.PUZZLE_RUSH && !_state.value.rushEnded) {
                        advanceRushPuzzle()
                    }
                }
            }
            PuzzleTrainerMode.SURVIVAL -> {
                val newSurv = cur.survivalScore + 1
                _state.update { it.copy(survivalScore = newSurv, comboStreak = nextCombo) }
                _survivalScoreEvents.tryEmit(newSurv)
                autoAdvanceJob?.cancel()
                autoAdvanceJob = viewModelScope.launch {
                    delay(450L)
                    if (_state.value.trainerMode == PuzzleTrainerMode.SURVIVAL && !_state.value.survivalEnded) {
                        advanceSurvivalPuzzle()
                    }
                }
            }
            else -> {
                _state.update { it.copy(comboStreak = nextCombo) }
            }
        }
        if (!hasRecordedAttemptForCurrent) {
            hasRecordedAttemptForCurrent = true
            viewModelScope.launch {
                try {
                    val delta = repository.recordPuzzleResult(
                        puzzleId = cur.currentPuzzle.id,
                        puzzleTitle = cur.currentPuzzle.title,
                        difficulty = cur.currentPuzzle.difficulty,
                        puzzleRating = cur.currentPuzzle.rating,
                        isDaily = cur.isDailyChallenge,
                        solved = true,
                        hintsUsed = cur.hintsUsed
                    )
                    _state.update { it.copy(ratingDelta = delta) }
                } catch (_: Throwable) {
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        rushTimerJob?.cancel()
        autoAdvanceJob?.cancel()
        replayJob?.cancel()
    }
}
