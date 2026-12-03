package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.coach.VoiceMoveParser
import com.example.chess.engine.AnalyzedMove
import com.example.chess.engine.Chess960
import com.example.chess.engine.ChessBoard
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.ChessPgnCodec
import com.example.chess.engine.EndgameTablebase
import com.example.chess.engine.EngineEvaluation
import com.example.chess.engine.FenPositionReview
import com.example.chess.engine.GameAnalysisSummary
import com.example.chess.engine.GameVariant
import com.example.chess.engine.Move
import com.example.chess.engine.OpeningBook
import com.example.chess.engine.OpeningExplorer
import com.example.chess.engine.OpeningExplorerPosition
import com.example.chess.engine.TablebaseProbeResult
import com.example.data.ChessSoundPlayer
import com.example.data.SoundEffect
import com.example.data.SoundPack
import com.example.data.local.MatchHistoryEntity
import com.example.data.repository.ChessRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AnalysisUiState(
    val title: String = "Analysis Board",
    val variant: GameVariant = GameVariant.STANDARD,
    val chess960Pos: Int = Chess960.STANDARD_POSITION_NUMBER,
    val startFen: String = ChessBoard.STANDARD_FEN,
    val boards: List<ChessBoard> = listOf(ChessBoard.standard()),
    val sanMoves: List<String> = emptyList(),
    val uciMoves: List<String> = emptyList(),
    val moveSquares: List<Pair<Int, Int>> = emptyList(),
    val currentPly: Int = 0,
    val flipped: Boolean = false,
    val perspectiveSide: com.example.chess.engine.PieceColor = com.example.chess.engine.PieceColor.WHITE,
    val selectedSquare: Int? = null,
    val legalMovesForSelected: List<Move> = emptyList(),
    val liveEval: EngineEvaluation? = null,
    val isEvaluating: Boolean = false,
    val fullAnalysis: GameAnalysisSummary? = null,
    val fullAnalysisProgress: Float? = null,
    val isAutoPlaying: Boolean = false,
    val openingEco: String = "A00",
    val openingName: String = "Starting Position",
    val loadedPgn: String = "",
    val explorerPosition: OpeningExplorerPosition? = null,
    val fenError: String? = null,
    val fenPositionReview: FenPositionReview? = null,
    val isReviewingFen: Boolean = false,
    val tablebaseResult: TablebaseProbeResult? = null,
    val isProbingTablebase: Boolean = false,
    val pgnError: String? = null
)

class AnalysisViewModel(
    private val repository: ChessRepository,
    private val soundPlayer: ChessSoundPlayer? = null
) : ViewModel() {

    private val engine = ChessEngine()
    private val _state = MutableStateFlow(AnalysisUiState())
    val state: StateFlow<AnalysisUiState> = _state.asStateFlow()

    private var evalJob: Job? = null
    private var fullAnalysisJob: Job? = null
    private var autoPlayJob: Job? = null
    private var soundEnabled: Boolean = true
    private var vibrationEnabled: Boolean = true

    init {
        evaluateCurrentPosition()
    }

    fun syncSound(
        enabled: Boolean,
        volume: Float = 0.85f,
        pack: SoundPack = SoundPack.CLASSIC_WOOD,
        vibration: Boolean = true
    ) {
        soundEnabled = enabled
        vibrationEnabled = vibration
        soundPlayer?.configure(volume, pack, vibration)
    }

    fun loadMatchById(matchId: Long) {
        viewModelScope.launch {
            val match = repository.getMatchById(matchId) ?: return@launch
            loadMatch(match)
        }
    }

    fun loadMatch(match: MatchHistoryEntity) {
        val variant = if (match.variant == GameVariant.FISCHER960.name) GameVariant.FISCHER960 else GameVariant.STANDARD
        val sanList = if (match.movesSanCsv.isBlank()) emptyList() else match.movesSanCsv.split("|")
        val side = if (match.playerSide == com.example.chess.engine.PieceColor.BLACK.name) {
            com.example.chess.engine.PieceColor.BLACK
        } else {
            com.example.chess.engine.PieceColor.WHITE
        }
        loadGameSequence(
            title = "${match.whiteName} vs ${match.blackName}",
            startFen = match.startFen,
            sanMoves = sanList,
            variant = variant,
            chess960Pos = match.chess960Position,
            pgn = match.pgnText,
            perspectiveSide = side
        )
    }

    fun clearFenError() {
        _state.update { it.copy(fenError = null) }
    }

    fun clearPgnError() {
        _state.update { it.copy(pgnError = null) }
    }

    fun importPgn(rawPgn: String): Boolean {
        val parsed = ChessPgnCodec.parsePgn(rawPgn)
        if (parsed.errorMessage != null) {
            _state.update { it.copy(pgnError = parsed.errorMessage) }
            return false
        }
        val white = parsed.headers["White"]?.takeIf { it.isNotBlank() }
        val black = parsed.headers["Black"]?.takeIf { it.isNotBlank() }
        val event = parsed.headers["Event"]?.takeIf { it.isNotBlank() }
        val title = when {
            white != null && black != null -> "$white vs $black"
            event != null -> event
            else -> "Imported PGN"
        }
        loadGameSequence(
            title = title,
            startFen = parsed.startFen,
            sanMoves = parsed.sanMoves,
            variant = parsed.variant,
            chess960Pos = parsed.chess960Pos,
            pgn = rawPgn.trim()
        )
        _state.update { it.copy(pgnError = null) }
        return true
    }

    fun importAndReviewFen(
        rawFen: String,
        variant: GameVariant = GameVariant.STANDARD,
        chess960Pos: Int = Chess960.STANDARD_POSITION_NUMBER
    ): Boolean {
        val validation = ChessBoard.validateAndParseFen(rawFen, variant, chess960Pos)
        if (!validation.isValid || validation.board == null) {
            _state.update { it.copy(fenError = validation.errorMessage ?: "Invalid FEN string") }
            return false
        }
        loadGameSequence(
            title = if (variant == GameVariant.FISCHER960) "FEN Review · Chess960 #$chess960Pos" else "FEN Position Review",
            startFen = validation.normalizedFen,
            sanMoves = emptyList(),
            variant = variant,
            chess960Pos = chess960Pos,
            pgn = ""
        )
        reviewCurrentPosition()
        return true
    }

    fun loadFen(fen: String, variant: GameVariant = GameVariant.STANDARD, chess960Pos: Int = Chess960.STANDARD_POSITION_NUMBER) {
        importAndReviewFen(fen, variant, chess960Pos)
    }

    fun reviewCurrentPosition() {
        val cur = _state.value
        val board = cur.boards[cur.currentPly]
        viewModelScope.launch {
            _state.update { it.copy(isReviewingFen = true) }
            val review = withContext(Dispatchers.Default) {
                engine.reviewPositionFen(board, topN = 3)
            }
            _state.update { it.copy(fenPositionReview = review, isReviewingFen = false) }
        }
    }

    fun resetStandardBoard() {
        loadGameSequence(
            title = "Analysis Board",
            startFen = ChessBoard.STANDARD_FEN,
            sanMoves = emptyList(),
            variant = GameVariant.STANDARD,
            chess960Pos = Chess960.STANDARD_POSITION_NUMBER,
            pgn = ""
        )
    }

    fun loadGameSequence(
        title: String,
        startFen: String,
        sanMoves: List<String>,
        variant: GameVariant = GameVariant.STANDARD,
        chess960Pos: Int = Chess960.STANDARD_POSITION_NUMBER,
        pgn: String = "",
        perspectiveSide: com.example.chess.engine.PieceColor = com.example.chess.engine.PieceColor.WHITE
    ) {
        fullAnalysisJob?.cancel()
        autoPlayJob?.cancel()

        val startBoard = ChessBoard.fromFen(startFen, variant, chess960Pos)
        val boards = mutableListOf(startBoard)
        val validSans = mutableListOf<String>()
        val validUcis = mutableListOf<String>()
        val squares = mutableListOf<Pair<Int, Int>>()
        var cur = startBoard
        for (san in sanMoves) {
            val m = cur.parseSan(san) ?: break
            validSans.add(cur.toSan(m))
            validUcis.add(m.toUci())
            squares.add(m.from to m.to)
            cur = cur.makeMove(m)
            boards.add(cur)
        }
        val (eco, openName) = OpeningBook.identifyOpening(validSans, variant, chess960Pos)
        val currentBoard = boards.last()
        val explorer = OpeningExplorer.lookup(currentBoard, variant, chess960Pos)
        _state.value = AnalysisUiState(
            title = title,
            variant = variant,
            chess960Pos = chess960Pos,
            startFen = startFen,
            boards = boards,
            sanMoves = validSans,
            uciMoves = validUcis,
            moveSquares = squares,
            currentPly = boards.lastIndex,
            flipped = perspectiveSide == com.example.chess.engine.PieceColor.BLACK,
            perspectiveSide = perspectiveSide,
            openingEco = if (explorer.eco != "A00" && validSans.isEmpty()) explorer.eco else eco,
            openingName = if (validSans.isEmpty()) openName else if (eco == "A00" && explorer.eco != "A00") explorer.openingName else openName,
            loadedPgn = pgn,
            explorerPosition = explorer,
            fenError = null,
            fenPositionReview = null
        )
        evaluateCurrentPosition()
    }

    fun goToPly(ply: Int) {
        val cur = _state.value
        val clamped = ply.coerceIn(0, cur.boards.lastIndex)
        val prevPly = cur.currentPly
        val boardAtPly = cur.boards[clamped]
        val explorer = OpeningExplorer.lookup(boardAtPly, cur.variant, cur.chess960Pos)
        val (eco, openName) = OpeningBook.identifyOpening(cur.sanMoves.take(clamped), cur.variant, cur.chess960Pos)
        if (clamped != prevPly && clamped > 0) {
            val san = cur.sanMoves.getOrNull(clamped - 1) ?: ""
            playAnalysisSanEffect(san, boardAtPly)
        }
        _state.update {
            it.copy(
                currentPly = clamped,
                selectedSquare = null,
                legalMovesForSelected = emptyList(),
                openingEco = if (eco == "A00" && explorer.eco != "A00") explorer.eco else eco,
                openingName = if (clamped == 0) "Starting Position" else if (eco == "A00" && explorer.eco != "A00") explorer.openingName else openName,
                explorerPosition = explorer
            )
        }
        evaluateCurrentPosition()
    }

    fun toggleFlip() {
        _state.update { it.copy(flipped = !it.flipped) }
    }

    fun toggleAutoPlay() {
        val cur = _state.value
        if (cur.isAutoPlaying) {
            autoPlayJob?.cancel()
            _state.update { it.copy(isAutoPlaying = false) }
            return
        }
        autoPlayJob = viewModelScope.launch {
            if (_state.value.currentPly >= _state.value.boards.lastIndex) {
                goToPly(0)
            }
            _state.update { it.copy(isAutoPlaying = true) }
            while (_state.value.currentPly < _state.value.boards.lastIndex) {
                delay(750L)
                goToPly(_state.value.currentPly + 1)
            }
            _state.update { it.copy(isAutoPlaying = false) }
        }
    }

    fun movePiece(fromSq: Int, toSq: Int) {
        if (fromSq == toSq) {
            onSquareTapped(fromSq)
            return
        }
        val cur = _state.value
        val board = cur.boards[cur.currentPly]
        val piece = board.pieceAt(fromSq) ?: return
        if (piece.color != board.sideToMove) return
        val legal = board.generateLegalMovesFrom(fromSq)
        val move = legal.firstOrNull {
            it.to == toSq || (it.isCastling && it.castleRookFrom == toSq)
        } ?: return
        applyAnalysisMove(cur, board, move)
    }

    fun loadOpeningPreset(name: String, sanMoves: List<String>) {
        loadGameSequence(
            title = name,
            startFen = ChessBoard.STANDARD_FEN,
            sanMoves = sanMoves,
            variant = GameVariant.STANDARD,
            chess960Pos = Chess960.STANDARD_POSITION_NUMBER,
            pgn = ""
        )
    }

    fun onSquareTapped(sq: Int) {
        val cur = _state.value
        val board = cur.boards[cur.currentPly]
        val selected = cur.selectedSquare
        if (selected != null) {
            val move = cur.legalMovesForSelected.firstOrNull {
                it.to == sq || (it.isCastling && it.castleRookFrom == sq)
            }
            if (move != null) {
                applyAnalysisMove(cur, board, move)
                return
            }
        }
        val piece = board.pieceAt(sq)
        if (piece != null && piece.color == board.sideToMove) {
            _state.update {
                it.copy(selectedSquare = sq, legalMovesForSelected = board.generateLegalMovesFrom(sq))
            }
        } else {
            _state.update { it.copy(selectedSquare = null, legalMovesForSelected = emptyList()) }
        }
    }

    fun playExplorerMove(san: String) {
        val cur = _state.value
        val board = cur.boards[cur.currentPly]
        val move = board.parseSan(san) ?: return
        applyAnalysisMove(cur, board, move)
    }

    fun playTablebaseMove(uci: String) {
        val cur = _state.value
        val board = cur.boards[cur.currentPly]
        val move = board.generateLegalMoves().firstOrNull { it.toUci() == uci.trim().lowercase() } ?: return
        applyAnalysisMove(cur, board, move)
    }

    fun submitNotationMove(rawInput: String): Boolean {
        val cur = _state.value
        val board = cur.boards[cur.currentPly]
        val move = VoiceMoveParser.parseSpokenMove(rawInput, board) ?: return false
        applyAnalysisMove(cur, board, move)
        return true
    }

    private fun applyAnalysisMove(cur: AnalysisUiState, board: ChessBoard, move: Move) {
        val san = board.toSan(move)
        val nextBoard = board.makeMove(move)
        val prefixBoards = cur.boards.subList(0, cur.currentPly + 1) + nextBoard
        val prefixSans = cur.sanMoves.subList(0, cur.currentPly) + san
        val prefixUcis = cur.uciMoves.subList(0, cur.currentPly.coerceAtMost(cur.uciMoves.size)) + move.toUci()
        val prefixSquares = cur.moveSquares.subList(0, cur.currentPly) + (move.from to move.to)
        val (eco, openName) = OpeningBook.identifyOpening(prefixSans, cur.variant, cur.chess960Pos)
        val explorer = OpeningExplorer.lookup(nextBoard, cur.variant, cur.chess960Pos)
        _state.update {
            it.copy(
                boards = prefixBoards,
                sanMoves = prefixSans,
                uciMoves = prefixUcis,
                moveSquares = prefixSquares,
                currentPly = prefixBoards.lastIndex,
                selectedSquare = null,
                legalMovesForSelected = emptyList(),
                openingEco = if (eco == "A00" && explorer.eco != "A00") explorer.eco else eco,
                openingName = if (eco == "A00" && explorer.eco != "A00") explorer.openingName else openName,
                fullAnalysis = null,
                explorerPosition = explorer
            )
        }
        playAnalysisSanEffect(san, nextBoard)
        evaluateCurrentPosition()
    }

    private fun playAnalysisSanEffect(san: String, boardAfter: ChessBoard) {
        val sp = soundPlayer ?: return
        val eff = when {
            san.endsWith("#") -> SoundEffect.CHECKMATE
            san.endsWith("+") || boardAfter.isInCheck(boardAfter.sideToMove) -> SoundEffect.CHECK
            san.startsWith("O-O") -> SoundEffect.CASTLE
            san.contains("=") -> SoundEffect.PROMOTE
            san.contains("x") -> SoundEffect.CAPTURE
            else -> SoundEffect.MOVE
        }
        sp.play(eff, soundEnabled, vibrate = vibrationEnabled)
    }

    private fun evaluateCurrentPosition() {
        evalJob?.cancel()
        val cur = _state.value
        val board = cur.boards[cur.currentPly]
        val explorer = cur.explorerPosition ?: OpeningExplorer.lookup(board, cur.variant, cur.chess960Pos)
        if (cur.explorerPosition == null) {
            _state.update { it.copy(explorerPosition = explorer) }
        }
        evalJob = viewModelScope.launch {
            _state.update { it.copy(isEvaluating = true, isProbingTablebase = true) }
            val (result, tb) = withContext(Dispatchers.Default) {
                val ev = engine.analyzePosition(board, maxDepth = 5, timeLimitMs = 650L)
                val probe = EndgameTablebase.probe(board)
                ev to probe
            }
            _state.update {
                it.copy(
                    liveEval = result,
                    isEvaluating = false,
                    tablebaseResult = tb,
                    isProbingTablebase = false
                )
            }
        }
    }

    fun runFullGameAnalysis() {
        val cur = _state.value
        if (cur.sanMoves.isEmpty()) return
        fullAnalysisJob?.cancel()
        fullAnalysisJob = viewModelScope.launch {
            _state.update { it.copy(fullAnalysisProgress = 0.05f) }
            val summary = withContext(Dispatchers.Default) {
                engine.analyzeFullGame(
                    sanMoves = cur.sanMoves,
                    startFen = cur.startFen,
                    variant = cur.variant,
                    chess960Pos = cur.chess960Pos,
                    onProgress = { p -> _state.update { it.copy(fullAnalysisProgress = p) } }
                )
            }
            _state.update { it.copy(fullAnalysis = summary, fullAnalysisProgress = null) }
        }
    }

    fun currentAnalyzedMove(): AnalyzedMove? {
        val cur = _state.value
        val summary = cur.fullAnalysis ?: return null
        if (cur.currentPly == 0) return null
        return summary.analyzedMoves.getOrNull(cur.currentPly - 1)
    }

    override fun onCleared() {
        super.onCleared()
        evalJob?.cancel()
        fullAnalysisJob?.cancel()
        autoPlayJob?.cancel()
    }
}
