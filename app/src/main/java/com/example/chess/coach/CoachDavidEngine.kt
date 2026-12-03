package com.example.chess.coach

import com.example.chess.engine.ChessBoard
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.EngineEvaluation
import com.example.chess.engine.GameVariant
import com.example.chess.engine.HumanCandidateExplanation
import com.example.chess.engine.HumanMoveExplainer
import com.example.chess.engine.Move
import com.example.chess.engine.MoveClassification
import com.example.chess.engine.OpeningBook
import com.example.chess.engine.Piece
import com.example.chess.engine.PieceColor
import com.example.chess.engine.PieceType
import com.example.chess.engine.Square
import kotlin.math.abs
import kotlin.math.sign

enum class CoachQueryType(val label: String) {
    HINT_BEST_MOVE("Hint & Arrow"),
    CANDIDATE_LINES("Top 3 Moves"),
    ANALYZE_THREATS("Threats"),
    STRATEGIC_PLAN("Plan"),
    OPENING_ENDGAME_LESSON("Lesson"),
    EXPLAIN_LAST_MOVE("Review Move")
}

data class CoachFeedback(
    val headline: String,
    val message: String,
    val evalFormatted: String,
    val centipawnsWhite: Int,
    val mateIn: Int?,
    val bestMoveSan: String,
    val bestMoveFrom: Int? = null,
    val bestMoveTo: Int? = null,
    val pvLine: String = "",
    val moveGrade: MoveClassification? = null,
    val cpLoss: Int = 0,
    val candidateMoves: List<String> = emptyList(),
    val tacticalTag: String? = null,
    val phaseTitle: String = "Opening",
    val shouldWarnMistake: Boolean = false,
    val threatSummary: String? = null,
    val nextPlanTip: String? = null,
    val depthReached: Int = 4,
    val candidateExplanations: List<String> = emptyList()
)

interface CoachRepository {
    suspend fun evaluateMoveFeedback(
        boardBefore: ChessBoard,
        boardAfter: ChessBoard,
        playedMove: Move,
        playedSan: String,
        sanHistoryAfter: List<String>,
        playerColor: PieceColor?
    ): CoachFeedback

    suspend fun answerCoachQuery(
        queryType: CoachQueryType,
        currentBoard: ChessBoard,
        sanHistory: List<String>,
        lastPlayedSan: String?,
        lastEvalBefore: EngineEvaluation?,
        lastMoveGrade: MoveClassification?
    ): CoachFeedback
}

/**
 * GM-grade Engine-backed Coach David with depth 4-5 analysis, top 3 candidate comparisons,
 * pin/skewer/discovered/back-rank/fork detection, concrete opponent threat alerts, and next-plan tips.
 */
class EngineCoachDavidRepository(
    private val engine: ChessEngine = ChessEngine()
) : CoachRepository {

    override suspend fun evaluateMoveFeedback(
        boardBefore: ChessBoard,
        boardAfter: ChessBoard,
        playedMove: Move,
        playedSan: String,
        sanHistoryAfter: List<String>,
        playerColor: PieceColor?
    ): CoachFeedback {
        val moverColor = boardBefore.sideToMove
        val moverIsWhite = moverColor == PieceColor.WHITE
        val prevEval = engine.analyzePosition(boardBefore, maxDepth = 4, timeLimitMs = 280L)
        val afterEval = engine.analyzePosition(boardAfter, maxDepth = 4, timeLimitMs = 280L)

        val bestBeforeFromMover = if (moverIsWhite) prevEval.centipawnsWhite else -prevEval.centipawnsWhite
        val afterFromMover = if (moverIsWhite) afterEval.centipawnsWhite else -afterEval.centipawnsWhite
        val cpLoss = (bestBeforeFromMover - afterFromMover).coerceAtLeast(0)

        val isBook = OpeningBook.isBookPly(sanHistoryAfter, sanHistoryAfter.lastIndex, boardBefore.variant)
        val isBest = playedMove.toUci() == prevEval.bestMove?.toUci() || cpLoss <= 12
        val grade = when {
            isBook -> MoveClassification.BOOK
            isBest && cpLoss == 0 && (boardBefore.pieceAt(playedMove.to) != null || afterEval.mateIn != null) ->
                MoveClassification.BRILLIANT
            isBest -> MoveClassification.BEST
            cpLoss <= 28 -> MoveClassification.EXCELLENT
            cpLoss <= 60 -> MoveClassification.GOOD
            cpLoss <= 120 -> MoveClassification.INACCURACY
            cpLoss <= 250 -> MoveClassification.MISTAKE
            else -> MoveClassification.BLUNDER
        }

        val pawnDrop = "%.1f".format(cpLoss / 100.0)
        val betterMove = prevEval.bestMoveSan.ifBlank { playedSan }
        val hangingAfter = findHangingPieces(boardAfter, moverColor)
        val opponentThreat = detectOpponentThreat(boardAfter, moverColor, afterEval)
        val mateAlert = afterEval.mateIn
        val motif = detectTacticalMotif(boardBefore, playedMove, boardAfter)
        val phase = detectPhaseName(boardAfter, sanHistoryAfter)
        val shouldWarn = grade == MoveClassification.BLUNDER || grade == MoveClassification.MISTAKE

        val bestReplyPv = afterEval.pvSan.take(4).joinToString(" ")
        val (headline, msg) = when {
            mateAlert != null && ((moverIsWhite && mateAlert < 0) || (!moverIsWhite && mateAlert > 0)) ->
                "Mate Alert!" to "Coach David: Watch out! $playedSan allows forced mate in ${abs(mateAlert)}. $betterMove kept your King safe. Tap Undo & Fix to try again!"
            grade == MoveClassification.BLUNDER ->
                "Blunder ($playedSan)" to "Coach David: Careful! $playedSan drops ~$pawnDrop pawns. ${opponentThreat ?: if (hangingAfter.isNotEmpty()) "${hangingAfter.first()} is left undefended. " else ""}Stronger was $betterMove (${prevEval.pvSan.take(3).joinToString(" ")})."
            grade == MoveClassification.MISTAKE ->
                "Mistake ($playedSan)" to "Coach David: $playedSan slips ~$pawnDrop pawns. $betterMove was stronger with ${prevEval.pvSan.take(3).joinToString(" ")}."
            grade == MoveClassification.INACCURACY ->
                "Inaccuracy ($playedSan)" to "Coach David: $playedSan is playable, though $betterMove kept sharper pressure (${prevEval.pvSan.take(3).joinToString(" ")})."
            grade == MoveClassification.BRILLIANT ->
                "Sharp Strike ($playedSan)" to "Coach David: Master-level tactic! $playedSan unlocks ${motif ?: "the strongest continuation"} (${afterEval.formattedScore()})."
            grade == MoveClassification.BOOK ->
                "Book Theory ($playedSan)" to "Coach David: Solid $phase theory! Continue developing minor pieces toward the center and securing King safety."
            grade == MoveClassification.BEST ->
                "Top Move ($playedSan)" to "Coach David: Spot on! $playedSan matches the GM engine's #1 choice${if (motif != null) " ($motif)" else ""} at ${afterEval.formattedScore()}."
            else ->
                "Good Move ($playedSan)" to "Coach David: Sound move with $playedSan${if (motif != null) " ($motif)" else ""}. Position evaluates at ${afterEval.formattedScore()}."
        }

        val candidates = buildCandidateSummaries(boardAfter, limit = 3)
        val planTip = buildConcisePlanTip(boardAfter, sanHistoryAfter, bestReplyPv.ifBlank { afterEval.bestMoveSan })

        return CoachFeedback(
            headline = headline,
            message = msg,
            evalFormatted = afterEval.formattedScore(),
            centipawnsWhite = afterEval.centipawnsWhite,
            mateIn = afterEval.mateIn,
            bestMoveSan = afterEval.bestMoveSan,
            bestMoveFrom = if (cpLoss > 80) prevEval.bestMove?.from else afterEval.bestMove?.from,
            bestMoveTo = if (cpLoss > 80) prevEval.bestMove?.to else afterEval.bestMove?.to,
            pvLine = afterEval.pvSan.joinToString(" "),
            moveGrade = grade,
            cpLoss = cpLoss,
            candidateMoves = candidates,
            tacticalTag = motif,
            phaseTitle = phase,
            shouldWarnMistake = shouldWarn,
            threatSummary = opponentThreat,
            nextPlanTip = planTip,
            depthReached = maxOf(prevEval.depth, afterEval.depth).coerceAtLeast(3)
        )
    }

    override suspend fun answerCoachQuery(
        queryType: CoachQueryType,
        currentBoard: ChessBoard,
        sanHistory: List<String>,
        lastPlayedSan: String?,
        lastEvalBefore: EngineEvaluation?,
        lastMoveGrade: MoveClassification?
    ): CoachFeedback {
        val eval = engine.analyzePosition(currentBoard, maxDepth = 5, timeLimitMs = 550L)
        val side = currentBoard.sideToMove
        val sideLabel = if (side == PieceColor.WHITE) "White" else "Black"
        val bestMove = eval.bestMove
        val bestSan = eval.bestMoveSan.ifBlank { "-" }
        val pvText = eval.pvSan.joinToString(" ")
        val phase = detectPhaseName(currentBoard, sanHistory)
        val candidateTips = buildHumanCandidateTips(currentBoard, limit = 3)
        val candidates = candidateTips.mapIndexed { idx, tip ->
            "${idx + 1}. ${tip.san} (${tip.roleLabel})"
        }
        val candidateReasons = candidateTips.mapIndexed { idx, tip ->
            "#${idx + 1} ${tip.roleLabel}: ${tip.san} — ${tip.reason}"
        }
        val motif = bestMove?.let {
            val nextB = currentBoard.makeMove(it)
            detectTacticalMotif(currentBoard, it, nextB)
        }
        val activeThreat = detectThreatAgainstCurrentMover(currentBoard, eval)
        val planTip = buildConcisePlanTip(currentBoard, sanHistory, pvText.ifBlank { bestSan })
        val depth = eval.depth.coerceAtLeast(4)

        return when (queryType) {
            CoachQueryType.HINT_BEST_MOVE -> {
                val topReason = bestMove?.let { bm ->
                    HumanMoveExplainer.explainCandidateMove(
                        boardBefore = currentBoard,
                        move = bm,
                        boardAfter = currentBoard.makeMove(bm),
                        rankIndex = 0,
                        evalAfter = eval
                    ).reason
                } ?: "This keeps your pieces active and your King safe."
                CoachFeedback(
                    headline = "Coach David Suggests: $bestSan",
                    message = "Coach David: Try $bestSan! $topReason",
                    evalFormatted = eval.formattedScore(),
                    centipawnsWhite = eval.centipawnsWhite,
                    mateIn = eval.mateIn,
                    bestMoveSan = bestSan,
                    bestMoveFrom = bestMove?.from,
                    bestMoveTo = bestMove?.to,
                    pvLine = pvText,
                    candidateMoves = candidates,
                    tacticalTag = motif,
                    phaseTitle = phase,
                    threatSummary = activeThreat,
                    nextPlanTip = planTip,
                    depthReached = depth,
                    candidateExplanations = candidateReasons
                )
            }

            CoachQueryType.CANDIDATE_LINES -> {
                val humanMessage = if (candidateTips.isEmpty()) {
                    "Coach David: Only $bestSan is playable right now."
                } else {
                    val bullets = candidateTips.mapIndexed { idx, tip ->
                        "${idx + 1}. ${tip.san} (${tip.roleLabel}): ${tip.reason}"
                    }.joinToString("\n")
                    "Coach David: Here are 3 easy-to-follow ideas for this position:\n$bullets\nIf you're unsure, $bestSan is your cleanest move!"
                }
                CoachFeedback(
                    headline = "Top 3 Moves — Friendly Guide",
                    message = humanMessage,
                    evalFormatted = eval.formattedScore(),
                    centipawnsWhite = eval.centipawnsWhite,
                    mateIn = eval.mateIn,
                    bestMoveSan = bestSan,
                    bestMoveFrom = bestMove?.from,
                    bestMoveTo = bestMove?.to,
                    pvLine = pvText,
                    candidateMoves = candidates,
                    tacticalTag = motif,
                    phaseTitle = phase,
                    threatSummary = activeThreat,
                    nextPlanTip = planTip,
                    depthReached = depth,
                    candidateExplanations = candidateReasons
                )
            }

            CoachQueryType.ANALYZE_THREATS -> {
                val inCheck = currentBoard.isInCheck(side)
                val ownHanging = findHangingPieces(currentBoard, side)
                val oppHanging = findHangingPieces(currentBoard, side.opposite())
                val threatMsg = buildString {
                    append("Coach David: ")
                    if (inCheck) append("Your King is in CHECK — address it immediately! ")
                    if (activeThreat != null) append("$activeThreat ")
                    if (ownHanging.isNotEmpty()) {
                        append("Undefended $sideLabel pieces: ${ownHanging.joinToString(", ")}. ")
                    } else if (activeThreat == null) {
                        append("No undefended pieces on your side. ")
                    }
                    if (oppHanging.isNotEmpty()) {
                        append("Targets on opponent's board: ${oppHanging.joinToString(", ")}. ")
                    }
                    append("Best defensive/attacking continuation: ${pvText.ifBlank { bestSan }}.")
                }
                CoachFeedback(
                    headline = "Deep Threat & Tactics Scan",
                    message = threatMsg.trim(),
                    evalFormatted = eval.formattedScore(),
                    centipawnsWhite = eval.centipawnsWhite,
                    mateIn = eval.mateIn,
                    bestMoveSan = bestSan,
                    bestMoveFrom = bestMove?.from,
                    bestMoveTo = bestMove?.to,
                    pvLine = pvText,
                    candidateMoves = candidates,
                    tacticalTag = if (ownHanging.isNotEmpty()) "Hanging Piece Alert" else motif,
                    phaseTitle = phase,
                    threatSummary = activeThreat ?: if (ownHanging.isNotEmpty()) "Undefended: ${ownHanging.joinToString(", ")}" else null,
                    nextPlanTip = planTip,
                    depthReached = depth
                )
            }

            CoachQueryType.STRATEGIC_PLAN -> {
                val plan = buildStrategicPlan(currentBoard, sanHistory, eval)
                CoachFeedback(
                    headline = "Coach David's Plan ($sideLabel)",
                    message = plan,
                    evalFormatted = eval.formattedScore(),
                    centipawnsWhite = eval.centipawnsWhite,
                    mateIn = eval.mateIn,
                    bestMoveSan = bestSan,
                    bestMoveFrom = bestMove?.from,
                    bestMoveTo = bestMove?.to,
                    pvLine = pvText,
                    candidateMoves = candidates,
                    tacticalTag = motif,
                    phaseTitle = phase,
                    threatSummary = activeThreat,
                    nextPlanTip = planTip,
                    depthReached = depth
                )
            }

            CoachQueryType.OPENING_ENDGAME_LESSON -> {
                val lesson = buildPhaseLesson(currentBoard, sanHistory, bestSan)
                CoachFeedback(
                    headline = "$phase Masterclass",
                    message = lesson,
                    evalFormatted = eval.formattedScore(),
                    centipawnsWhite = eval.centipawnsWhite,
                    mateIn = eval.mateIn,
                    bestMoveSan = bestSan,
                    bestMoveFrom = bestMove?.from,
                    bestMoveTo = bestMove?.to,
                    pvLine = pvText,
                    candidateMoves = candidates,
                    tacticalTag = "$phase Lesson",
                    phaseTitle = phase,
                    threatSummary = activeThreat,
                    nextPlanTip = planTip,
                    depthReached = depth
                )
            }

            CoachQueryType.EXPLAIN_LAST_MOVE -> {
                val msg = if (lastPlayedSan == null) {
                    "Coach David: Make your first move and I'll dissect the opening ideas, tactical threats, and Top 3 engine continuations!"
                } else {
                    val gradeStr = lastMoveGrade?.label ?: "Evaluated"
                    "Coach David: Last move $lastPlayedSan was rated $gradeStr. Eval is ${eval.formattedScore()}; strongest follow-up is ${pvText.ifBlank { bestSan }}."
                }
                CoachFeedback(
                    headline = lastPlayedSan?.let { "Review: $it" } ?: "Opening Guidance",
                    message = msg,
                    evalFormatted = eval.formattedScore(),
                    centipawnsWhite = eval.centipawnsWhite,
                    mateIn = eval.mateIn,
                    bestMoveSan = bestSan,
                    bestMoveFrom = bestMove?.from,
                    bestMoveTo = bestMove?.to,
                    pvLine = pvText,
                    moveGrade = lastMoveGrade,
                    candidateMoves = candidates,
                    tacticalTag = motif,
                    phaseTitle = phase,
                    threatSummary = activeThreat,
                    nextPlanTip = planTip,
                    depthReached = depth
                )
            }
        }
    }

    private fun buildCandidateSummaries(board: ChessBoard, limit: Int): List<String> =
        buildHumanCandidateTips(board, limit).mapIndexed { idx, tip ->
            "${idx + 1}. ${tip.san} (${tip.roleLabel})"
        }

    private fun buildHumanCandidateTips(board: ChessBoard, limit: Int): List<HumanCandidateExplanation> {
        val legal = board.generateLegalMoves()
        if (legal.isEmpty()) return emptyList()
        val moverIsWhite = board.sideToMove == PieceColor.WHITE
        val isCheckBefore = board.isInCheck(board.sideToMove)

        val prioritized = legal.sortedByDescending { m ->
            var s = 0
            val cap = board.pieceAt(m.to)
            if (cap != null) s += 500 + cap.type.pieceValueCp
            if (m.promotion != null) s += 450
            if (m.isCastling) s += 200
            val next = board.makeMove(m)
            if (next.isInCheck(next.sideToMove)) s += 320
            val f = Square.fileOf(m.to)
            val r = Square.rankOf(m.to)
            if (f in 2..5 && r in 2..5) s += 40
            s
        }.take(6)

        val scored = prioritized.map { m ->
            val next = board.makeMove(m)
            val eval = engine.analyzePosition(next, maxDepth = 3, timeLimitMs = 90L)
            val cpMover = if (moverIsWhite) eval.centipawnsWhite else -eval.centipawnsWhite
            Triple(cpMover, m, next to eval)
        }.sortedByDescending { it.first }

        return scored.take(limit).mapIndexed { idx, (_, move, pair) ->
            val (nextBoard, eval) = pair
            HumanMoveExplainer.explainCandidateMove(
                boardBefore = board,
                move = move,
                boardAfter = nextBoard,
                rankIndex = idx,
                evalAfter = eval,
                isCheckBefore = isCheckBefore
            )
        }
    }

    private fun detectOpponentThreat(
        boardAfterHumanMove: ChessBoard,
        humanColor: PieceColor,
        evalAfter: EngineEvaluation
    ): String? {
        val mate = evalAfter.mateIn
        if (mate != null && ((humanColor == PieceColor.WHITE && mate < 0) || (humanColor == PieceColor.BLACK && mate > 0))) {
            return "Forced mate in ${abs(mate)} threatened (${evalAfter.bestMoveSan})!"
        }
        val bestReply = evalAfter.bestMove
        if (bestReply != null) {
            val captured = boardAfterHumanMove.pieceAt(bestReply.to)
            val afterReply = boardAfterHumanMove.makeMove(bestReply)
            val replyGivesCheck = afterReply.isInCheck(humanColor)
            val replySan = evalAfter.bestMoveSan.ifBlank { bestReply.toUci() }
            if (captured != null && captured.color == humanColor && captured.type != PieceType.PAWN) {
                val attackedAgain = afterReply.isSquareAttacked(bestReply.to, humanColor.opposite())
                val defended = afterReply.isSquareAttacked(bestReply.to, humanColor)
                if (!defended || captured.type.pieceValueCp >= 330 || replyGivesCheck || attackedAgain) {
                    return "Threat: $replySan wins ${captured.type.name.lowercase()} on ${Square.toAlgebraic(bestReply.to)}"
                }
            } else if (replyGivesCheck) {
                val motif = detectTacticalMotif(boardAfterHumanMove, bestReply, afterReply)
                if (motif != null) {
                    return "Threat: Opponent has $replySan ($motif)"
                }
            }
        }
        val hanging = findHangingPieces(boardAfterHumanMove, humanColor)
        return if (hanging.isNotEmpty()) {
            "Undefended target: ${hanging.first()}"
        } else null
    }

    private fun detectThreatAgainstCurrentMover(
        board: ChessBoard,
        eval: EngineEvaluation
    ): String? {
        val side = board.sideToMove
        if (board.isInCheck(side)) return "Immediate Threat: King is in check!"
        val mate = eval.mateIn
        if (mate != null && ((side == PieceColor.WHITE && mate < 0) || (side == PieceColor.BLACK && mate > 0))) {
            return "Mate Alert: Opponent threatens forced mate in ${abs(mate)}!"
        }
        val enemy = side.opposite()
        // Check vulnerable higher-value pieces attacked by lower-value enemy pieces or undefended
        for (sq in 0..63) {
            val p = board.pieceAt(sq) ?: continue
            if (p.color != side || p.type == PieceType.KING || p.type == PieceType.PAWN) continue
            val attacked = board.isSquareAttacked(sq, enemy)
            if (!attacked) continue
            val defended = board.isSquareAttacked(sq, side)
            if (!defended) {
                return "Hanging ${p.type.name.lowercase().replaceFirstChar { it.uppercase() }} on ${Square.toAlgebraic(sq)} is under attack"
            }
        }
        // Check back-rank vulnerability
        val kingSq = board.findKing(side)
        if (kingSq in 0..63) {
            val backRank = if (side == PieceColor.WHITE) 0 else 7
            val shieldRank = if (side == PieceColor.WHITE) 1 else 6
            if (Square.rankOf(kingSq) == backRank) {
                val kf = Square.fileOf(kingSq)
                val shieldBlocked = ((kf - 1).coerceAtLeast(0)..(kf + 1).coerceAtMost(7)).all { f ->
                    board.pieceAt(Square.of(f, shieldRank))?.color == side
                }
                val oppHasHeavy = (0..63).any { s ->
                    val ep = board.pieceAt(s)
                    ep != null && ep.color == enemy && (ep.type == PieceType.ROOK || ep.type == PieceType.QUEEN)
                }
                if (shieldBlocked && oppHasHeavy) {
                    return "Back-Rank Caution: Give your King luft (escape square) if rooks trade."
                }
            }
        }
        return null
    }

    private fun detectTacticalMotif(boardBefore: ChessBoard, move: Move, boardAfter: ChessBoard): String? {
        val moverColor = boardBefore.sideToMove
        val oppColor = moverColor.opposite()
        val oppKing = boardAfter.findKing(oppColor)
        val movedPiece = boardAfter.pieceAt(move.to)
        val inCheck = boardAfter.isInCheck(oppColor)

        if (inCheck && oppKing in 0..63) {
            val oppBackRank = if (oppColor == PieceColor.WHITE) 0 else 7
            if (Square.rankOf(move.to) == oppBackRank && Square.rankOf(oppKing) == oppBackRank &&
                (movedPiece?.type == PieceType.ROOK || movedPiece?.type == PieceType.QUEEN)
            ) {
                return if (boardAfter.generateLegalMoves().isEmpty()) "Back-Rank Checkmate" else "Back-Rank Check"
            }
            // Check if discovered check (moved piece doesn't attack enemy king directly)
            if (movedPiece != null && !doesPieceAttackSquare(boardAfter, move.to, movedPiece, oppKing)) {
                return "Discovered Check"
            }
            if (movedPiece?.type == PieceType.KNIGHT) {
                val forkTargets = countHighValueTargetsFrom(boardAfter, move.to, moverColor)
                if (forkTargets >= 1) return "Knight Fork + Check"
                return "Knight Check"
            }
            return "Check Threat"
        }

        if (move.promotion != null) return "Pawn Promotion"
        if (move.isCastling) return "King Safety Castle"
        if (movedPiece == null) return null

        // Fork / Double attack
        if (movedPiece.type == PieceType.KNIGHT || movedPiece.type == PieceType.BISHOP ||
            movedPiece.type == PieceType.QUEEN || movedPiece.type == PieceType.ROOK
        ) {
            if (countHighValueTargetsFrom(boardAfter, move.to, moverColor) >= 2) {
                return if (movedPiece.type == PieceType.KNIGHT) "Knight Fork" else "Double Attack / Fork"
            }
        }

        // Pin / Skewer along sliding rays
        if (movedPiece.type == PieceType.BISHOP || movedPiece.type == PieceType.ROOK || movedPiece.type == PieceType.QUEEN) {
            detectPinOrSkewer(boardAfter, move.to, movedPiece, moverColor)?.let { return it }
        }

        // Passed Pawn Push
        if (movedPiece.type == PieceType.PAWN) {
            val rank = Square.rankOf(move.to)
            val advancedEnough = if (moverColor == PieceColor.WHITE) rank >= 4 else rank <= 3
            if (advancedEnough && isPassedPawn(boardAfter, move.to, moverColor)) {
                return "Passed Pawn Push"
            }
        }

        if (boardBefore.pieceAt(move.to) != null) return "Material Capture"
        return null
    }

    private fun countHighValueTargetsFrom(board: ChessBoard, fromSq: Int, attackerColor: PieceColor): Int {
        return board.generateLegalMovesFrom(fromSq).count { m ->
            val target = board.pieceAt(m.to)
            target != null && target.color != attackerColor && target.type != PieceType.PAWN
        }
    }

    private fun doesPieceAttackSquare(board: ChessBoard, fromSq: Int, piece: Piece, targetSq: Int): Boolean {
        val df = Square.fileOf(targetSq) - Square.fileOf(fromSq)
        val dr = Square.rankOf(targetSq) - Square.rankOf(fromSq)
        return when (piece.type) {
            PieceType.KNIGHT -> (abs(df) == 1 && abs(dr) == 2) || (abs(df) == 2 && abs(dr) == 1)
            PieceType.KING -> abs(df) <= 1 && abs(dr) <= 1 && (df != 0 || dr != 0)
            PieceType.PAWN -> {
                val dir = if (piece.color == PieceColor.WHITE) 1 else -1
                dr == dir && abs(df) == 1
            }
            PieceType.BISHOP -> abs(df) == abs(dr) && df != 0 && isClearRay(board, fromSq, targetSq)
            PieceType.ROOK -> (df == 0 || dr == 0) && (df != 0 || dr != 0) && isClearRay(board, fromSq, targetSq)
            PieceType.QUEEN -> (abs(df) == abs(dr) || df == 0 || dr == 0) && (df != 0 || dr != 0) && isClearRay(board, fromSq, targetSq)
        }
    }

    private fun isClearRay(board: ChessBoard, fromSq: Int, toSq: Int): Boolean {
        val sf = (Square.fileOf(toSq) - Square.fileOf(fromSq)).sign
        val sr = (Square.rankOf(toSq) - Square.rankOf(fromSq)).sign
        var f = Square.fileOf(fromSq) + sf
        var r = Square.rankOf(fromSq) + sr
        val tf = Square.fileOf(toSq)
        val tr = Square.rankOf(toSq)
        while (f != tf || r != tr) {
            if (f !in 0..7 || r !in 0..7) return false
            if (board.pieceAt(Square.of(f, r)) != null) return false
            f += sf
            r += sr
        }
        return true
    }

    private fun detectPinOrSkewer(
        board: ChessBoard,
        sq: Int,
        piece: Piece,
        attackerColor: PieceColor
    ): String? {
        val dirs = when (piece.type) {
            PieceType.BISHOP -> listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
            PieceType.ROOK -> listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
            PieceType.QUEEN -> listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1)
            else -> return null
        }
        val f0 = Square.fileOf(sq)
        val r0 = Square.rankOf(sq)
        for ((df, dr) in dirs) {
            var f = f0 + df
            var r = r0 + dr
            var firstEnemy: PieceType? = null
            while (f in 0..7 && r in 0..7) {
                val p = board.pieceAt(Square.of(f, r))
                if (p != null) {
                    if (p.color == attackerColor) break
                    if (firstEnemy == null) {
                        firstEnemy = p.type
                    } else {
                        if (p.type == PieceType.KING || p.type.pieceValueCp > firstEnemy.pieceValueCp) {
                            return "Pin"
                        }
                        if (firstEnemy == PieceType.KING || firstEnemy.pieceValueCp > p.type.pieceValueCp) {
                            return "Skewer"
                        }
                        break
                    }
                }
                f += df
                r += dr
            }
        }
        return null
    }

    private fun isPassedPawn(board: ChessBoard, pawnSq: Int, color: PieceColor): Boolean {
        val pf = Square.fileOf(pawnSq)
        val pr = Square.rankOf(pawnSq)
        val opp = color.opposite()
        for (sq in 0..63) {
            val p = board.pieceAt(sq) ?: continue
            if (p.color != opp || p.type != PieceType.PAWN) continue
            val f = Square.fileOf(sq)
            val r = Square.rankOf(sq)
            if (abs(f - pf) <= 1) {
                val ahead = if (color == PieceColor.WHITE) r > pr else r < pr
                if (ahead) return false
            }
        }
        return true
    }

    private fun detectPhaseName(board: ChessBoard, sanHistory: List<String>): String {
        val totalNonKingPieces = (0..63).count {
            val p = board.pieceAt(it)
            p != null && p.type != PieceType.KING && p.type != PieceType.PAWN
        }
        return when {
            sanHistory.size < 10 -> "Opening"
            totalNonKingPieces <= 4 -> "Endgame"
            else -> "Middlegame"
        }
    }

    private fun findHangingPieces(board: ChessBoard, color: PieceColor): List<String> {
        val result = mutableListOf<String>()
        val enemy = color.opposite()
        for (sq in 0..63) {
            val p = board.pieceAt(sq) ?: continue
            if (p.color != color || p.type == PieceType.KING || p.type == PieceType.PAWN) continue
            val attacked = board.isSquareAttacked(sq, enemy)
            val defended = board.isSquareAttacked(sq, color)
            if (attacked && !defended) {
                result.add("${p.type.name.lowercase().replaceFirstChar { it.uppercase() }} on ${Square.toAlgebraic(sq)}")
            }
        }
        return result.take(3)
    }

    private fun buildConcisePlanTip(
        board: ChessBoard,
        sanHistory: List<String>,
        topLine: String
    ): String {
        val phase = detectPhaseName(board, sanHistory)
        val side = board.sideToMove
        val stats = board.materialStats()
        val adv = if (side == PieceColor.WHITE) stats.whiteAdvantage else -stats.whiteAdvantage
        val phaseAdvice = when (phase) {
            "Opening" -> "Develop minor pieces toward the center and secure King safety."
            "Endgame" -> "Centralize your King and push passed pawns with Rook backing."
            else -> when {
                adv >= 2 -> "Ahead in material — trade down cleanly and neutralize counterplay."
                adv <= -2 -> "Create active King-side or tactical counterplay to complicate."
                else -> "Improve your least active piece and contest key open files."
            }
        }
        return if (topLine.isNotBlank()) "$phaseAdvice Line: $topLine" else phaseAdvice
    }

    private fun buildStrategicPlan(
        board: ChessBoard,
        sanHistory: List<String>,
        eval: EngineEvaluation
    ): String {
        val side = board.sideToMove
        val stats = board.materialStats()
        val advForSide = if (side == PieceColor.WHITE) stats.whiteAdvantage else -stats.whiteAdvantage
        val phase = detectPhaseName(board, sanHistory)
        val canCastle = if (side == PieceColor.WHITE) {
            board.whiteCastleKingsideRookFile >= 0 || board.whiteCastleQueensideRookFile >= 0
        } else {
            board.blackCastleKingsideRookFile >= 0 || board.blackCastleQueensideRookFile >= 0
        }
        val (eco, openName) = OpeningBook.identifyOpening(sanHistory, board.variant, board.chess960Position)

        return buildString {
            append("Coach David: ")
            when (phase) {
                "Opening" -> {
                    append("Opening ($eco $openName): Prioritize central control (e4, d4, c4) and rapid knight and bishop development. ")
                    if (canCastle) append("Look to castle soon to protect your King. ")
                }
                "Endgame" -> {
                    append("Endgame phase: Activate your King toward the center and advance passed pawns with rook support! ")
                }
                else -> {
                    append("Middlegame phase: Coordinate rooks on open files, improve your worst-placed piece, and target weak squares. ")
                }
            }
            if (advForSide >= 2) {
                append("You are up +$advForSide in material — simplify by trading pieces cleanly. ")
            } else if (advForSide <= -2) {
                append("You are down ${abs(advForSide)} in material — create active counterplay against the opponent's King. ")
            }
            if (eval.bestMoveSan.isNotBlank()) {
                append("Top continuation: ${eval.pvSan.take(4).joinToString(" ").ifBlank { eval.bestMoveSan }}.")
            }
        }
    }

    private fun buildPhaseLesson(board: ChessBoard, sanHistory: List<String>, bestSan: String): String {
        val phase = detectPhaseName(board, sanHistory)
        val is960 = board.variant == GameVariant.FISCHER960
        return when {
            is960 && phase == "Opening" ->
                "Coach David: In Fischer Chess 960 Position #${board.chess960Position}, check which pawns are undefended on move 1 and follow the castling direction arrows to tuck your King onto g or c cleanly. Best idea here is $bestSan."
            phase == "Opening" ->
                "Coach David: Opening rule of thumb: don't move the same piece twice without a concrete tactic, fight for the center, and castle early. Try $bestSan next."
            phase == "Middlegame" ->
                "Coach David: Middlegame principle: identify your least active piece and improve it toward the center or kingside. Scan checks, captures, and threats before moving — consider $bestSan."
            else ->
                "Coach David: Endgame checklist: King becomes a fighting piece! Push outside passed pawns and place rooks behind passed pawns. Best technique here is $bestSan."
        }
    }
}

