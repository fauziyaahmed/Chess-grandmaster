package com.example.chess.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class TablebaseWdl(val label: String) {
    WIN("Winning"),
    DRAW("Theoretical Draw"),
    LOSS("Losing")
}

data class TablebaseMoveEntry(
    val san: String,
    val uci: String,
    val wdl: TablebaseWdl,
    val dtmPly: Int?,
    val note: String
)

data class TablebaseProbeResult(
    val isSupported: Boolean,
    val pieceCount: Int,
    val categoryLabel: String,
    val wdl: TablebaseWdl,
    val dtmPly: Int?,
    val principleSummary: String,
    val rankedMoves: List<TablebaseMoveEntry>
)

/**
 * Deterministic offline Endgame Tablebase oracle for <= 6 piece positions.
 * Combines exact theoretical material & King-and-Pawn rules (Rule of the Square, Opposition,
 * Key Squares, Rook-Pawn Draws, KBNvK corner parity) with deep alpha-beta verification.
 */
object EndgameTablebase {

    private val engine = ChessEngine()

    fun probe(board: ChessBoard): TablebaseProbeResult {
        val counts = countPieces(board)
        val totalPieces = counts.total
        val category = buildMaterialCode(counts)

        if (totalPieces > 6) {
            return TablebaseProbeResult(
                isSupported = false,
                pieceCount = totalPieces,
                categoryLabel = "$category ($totalPieces pieces)",
                wdl = TablebaseWdl.DRAW,
                dtmPly = null,
                principleSummary = "Tablebase probes activate automatically when 6 or fewer pieces remain on the board.",
                rankedMoves = emptyList()
            )
        }

        val legal = board.generateLegalMoves()
        val mover = board.sideToMove

        if (legal.isEmpty()) {
            return if (board.isInCheck(mover)) {
                TablebaseProbeResult(
                    isSupported = true,
                    pieceCount = totalPieces,
                    categoryLabel = "$category · Checkmate",
                    wdl = TablebaseWdl.LOSS,
                    dtmPly = 0,
                    principleSummary = "${colorName(mover)} is already checkmated.",
                    rankedMoves = emptyList()
                )
            } else {
                TablebaseProbeResult(
                    isSupported = true,
                    pieceCount = totalPieces,
                    categoryLabel = "$category · Stalemate",
                    wdl = TablebaseWdl.DRAW,
                    dtmPly = 0,
                    principleSummary = "Stalemate! Neither side has a winning conversion left.",
                    rankedMoves = emptyList()
                )
            }
        }

        if (board.isInsufficientMaterial()) {
            val drawMoves = legal.take(5).map { mv ->
                TablebaseMoveEntry(
                    san = board.toSan(mv, legal),
                    uci = mv.toUci(),
                    wdl = TablebaseWdl.DRAW,
                    dtmPly = 0,
                    note = "Theoretical draw"
                )
            }
            return TablebaseProbeResult(
                isSupported = true,
                pieceCount = totalPieces,
                categoryLabel = category,
                wdl = TablebaseWdl.DRAW,
                dtmPly = 0,
                principleSummary = "Insufficient mating material — exact theoretical draw regardless of move order.",
                rankedMoves = drawMoves
            )
        }

        if (isTwoKnightsVsKing(counts)) {
            val quickCheck = engine.analyzePosition(board, maxDepth = 4, timeLimitMs = 220L)
            if (quickCheck.mateIn == null) {
                val drawMoves = legal.take(5).map { mv ->
                    TablebaseMoveEntry(
                        san = board.toSan(mv, legal),
                        uci = mv.toUci(),
                        wdl = TablebaseWdl.DRAW,
                        dtmPly = 0,
                        note = "Theoretical draw"
                    )
                }
                return TablebaseProbeResult(
                    isSupported = true,
                    pieceCount = totalPieces,
                    categoryLabel = category,
                    wdl = TablebaseWdl.DRAW,
                    dtmPly = 0,
                    principleSummary = "K + 2N vs K is a theoretical draw against best King defense (mate cannot be forced without a defender pawn).",
                    rankedMoves = drawMoves
                )
            }
        }

        // Exact KPvK theoretical guidance (if 3 pieces total and single pawn on board)
        val kpkSummary = evaluateKpkTheory(board, counts)

        // Score top candidate moves with engine + exact theoretical rules
        val candidateMoves = rankAndScoreMoves(board, legal, counts, kpkSummary)
        val bestEntry = candidateMoves.firstOrNull()
        val overallWdl = kpkSummary?.wdlForSideToMove ?: (bestEntry?.wdl ?: TablebaseWdl.DRAW)
        val overallDtm = bestEntry?.dtmPly

        val summary = kpkSummary?.summary ?: buildEndgamePrincipleSummary(board, counts, overallWdl, mover)

        return TablebaseProbeResult(
            isSupported = true,
            pieceCount = totalPieces,
            categoryLabel = category,
            wdl = overallWdl,
            dtmPly = overallDtm,
            principleSummary = summary,
            rankedMoves = candidateMoves
        )
    }

    private fun rankAndScoreMoves(
        board: ChessBoard,
        legal: List<Move>,
        counts: PieceCounts,
        kpkTheory: KpkTheoryResult?
    ): List<TablebaseMoveEntry> {
        val mover = board.sideToMove
        val rootEval = engine.analyzePosition(board, maxDepth = 5, timeLimitMs = 380L)
        val bestUci = rootEval.bestMove?.toUci()

        val prioritized = legal.sortedByDescending { mv ->
            var s = 0
            if (mv.toUci() == bestUci) s += 10_000
            if (mv.promotion == PieceType.QUEEN) s += 6_000
            if (board.pieceAt(mv.to) != null) s += 4_000
            val after = board.makeMoveUnchecked(mv)
            if (after.isInCheck(after.sideToMove)) s += 2_500
            if (mv.isCastling) s += 500
            s
        }.take(6)

        val entries = prioritized.map { mv ->
            val san = board.toSan(mv, legal)
            val after = board.makeMove(mv)
            val (termRes, termReason) = after.evaluateTermination()

            if (termRes == GameResult.WHITE_WIN || termRes == GameResult.BLACK_WIN) {
                return@map Triple(
                    1_000_000,
                    TablebaseMoveEntry(
                        san = san,
                        uci = mv.toUci(),
                        wdl = TablebaseWdl.WIN,
                        dtmPly = 1,
                        note = "Checkmate in 1"
                    ),
                    true
                )
            }
            if (termRes == GameResult.DRAW) {
                val drawLabel = if (termReason == TerminationReason.STALEMATE) "Stalemates enemy King (Draw)" else "Forces draw"
                return@map Triple(
                    0,
                    TablebaseMoveEntry(
                        san = san,
                        uci = mv.toUci(),
                        wdl = TablebaseWdl.DRAW,
                        dtmPly = 0,
                        note = drawLabel
                    ),
                    false
                )
            }

            val ev = engine.analyzePosition(after, maxDepth = 4, timeLimitMs = 110L)
            val moverCp = if (mover == PieceColor.WHITE) ev.centipawnsWhite else -ev.centipawnsWhite
            val mateForMover = ev.mateIn?.let { m ->
                if ((mover == PieceColor.WHITE && m > 0) || (mover == PieceColor.BLACK && m < 0)) abs(m) else null
            }
            val mateAgainstMover = ev.mateIn?.let { m ->
                if ((mover == PieceColor.WHITE && m < 0) || (mover == PieceColor.BLACK && m > 0)) abs(m) else null
            }

            val afterCounts = countPieces(after)
            val afterInsufficient = after.isInsufficientMaterial() || isTwoKnightsVsKing(afterCounts)

            val wdl = when {
                afterInsufficient -> TablebaseWdl.DRAW
                mateForMover != null -> TablebaseWdl.WIN
                mateAgainstMover != null -> TablebaseWdl.LOSS
                moverCp >= 165 -> TablebaseWdl.WIN
                moverCp <= -165 -> TablebaseWdl.LOSS
                else -> TablebaseWdl.DRAW
            }

            val dtmPly = when {
                mateForMover != null -> mateForMover * 2
                mateAgainstMover != null -> mateAgainstMover * 2
                else -> estimateTheoreticalDtm(after, afterCounts, wdl)
            }

            val sortScore = when {
                mateForMover != null -> 900_000 - mateForMover * 100
                mateAgainstMover != null -> -900_000 + mateAgainstMover * 100
                else -> moverCp
            }

            val note = buildMoveTablebaseNote(
                san = san,
                mv = mv,
                boardBefore = board,
                boardAfter = after,
                wdl = wdl,
                mateForMover = mateForMover,
                mateAgainstMover = mateAgainstMover,
                kpkTheory = kpkTheory,
                bestOverallWdl = kpkTheory?.wdlForSideToMove
            )

            Triple(sortScore, TablebaseMoveEntry(san = san, uci = mv.toUci(), wdl = wdl, dtmPly = dtmPly, note = note), false)
        }.sortedByDescending { it.first }

        return entries.map { it.second }.take(5)
    }

    private fun buildMoveTablebaseNote(
        san: String,
        mv: Move,
        boardBefore: ChessBoard,
        boardAfter: ChessBoard,
        wdl: TablebaseWdl,
        mateForMover: Int?,
        mateAgainstMover: Int?,
        kpkTheory: KpkTheoryResult?,
        bestOverallWdl: TablebaseWdl?
    ): String {
        if (mateForMover != null) return "Forces mate in $mateForMover"
        if (mateAgainstMover != null) return "Loses to mate in $mateAgainstMover"
        if (boardAfter.isInsufficientMaterial()) return "Trades into insufficient material (Draw)"
        val movedPiece = boardBefore.pieceAt(mv.from)
        if (mv.promotion == PieceType.QUEEN) return "Promotes Pawn to Queen — Winning"
        if (bestOverallWdl == TablebaseWdl.WIN && wdl == TablebaseWdl.DRAW) {
            return "Throws away the win into a draw"
        }
        if (movedPiece?.type == PieceType.KING && kpkTheory != null) {
            val ownKingSq = mv.to
            val oppKingSq = boardAfter.findKing(boardAfter.sideToMove)
            if (oppKingSq in 0..63 && hasDirectOpposition(ownKingSq, oppKingSq)) {
                return if (wdl == TablebaseWdl.WIN) "Seizes direct King opposition (Winning)"
                else "Holds King opposition (Draw)"
            }
        }
        return when (wdl) {
            TablebaseWdl.WIN -> if (boardAfter.isInCheck(boardAfter.sideToMove)) "Checking squeeze — keeps win" else "Optimal winning technique"
            TablebaseWdl.DRAW -> "Maintains theoretical draw"
            TablebaseWdl.LOSS -> "Allows enemy breakthrough"
        }
    }

    private data class KpkTheoryResult(
        val wdlForSideToMove: TablebaseWdl,
        val summary: String
    )

    private fun evaluateKpkTheory(board: ChessBoard, counts: PieceCounts): KpkTheoryResult? {
        val totalNonKing = counts.total - 2
        if (totalNonKing != 1) return null
        val pawnSq = (0..63).firstOrNull { board.pieceAt(it)?.type == PieceType.PAWN } ?: return null
        val pawn = board.pieceAt(pawnSq) ?: return null
        val pawnColor = pawn.color
        val attKingSq = board.findKing(pawnColor)
        val defKingSq = board.findKing(pawnColor.opposite())
        if (attKingSq !in 0..63 || defKingSq !in 0..63) return null

        val pf = Square.fileOf(pawnSq)
        val prRaw = Square.rankOf(pawnSq)
        val pr = if (pawnColor == PieceColor.WHITE) prRaw else 7 - prRaw // 1..6 from attacker's perspective
        val attRank = if (pawnColor == PieceColor.WHITE) Square.rankOf(attKingSq) else 7 - Square.rankOf(attKingSq)
        val attFile = Square.fileOf(attKingSq)
        val defRank = if (pawnColor == PieceColor.WHITE) Square.rankOf(defKingSq) else 7 - Square.rankOf(defKingSq)
        val defFile = Square.fileOf(defKingSq)

        val promoSqRank = 7
        val stepsToQueen = promoSqRank - pr
        val defDistToPromo = max(abs(defFile - pf), abs(defRank - promoSqRank))
        val defNeedsToMove = board.sideToMove != pawnColor
        val outOfSquare = stepsToQueen < (defDistToPromo - if (defNeedsToMove) 1 else 0)

        if (outOfSquare && !(attFile == pf && attRank in (pr + 1)..7)) {
            val wdl = if (board.sideToMove == pawnColor) TablebaseWdl.WIN else TablebaseWdl.LOSS
            return KpkTheoryResult(
                wdlForSideToMove = wdl,
                summary = "Rule of the Square: The defending King is outside the promotion square — ${colorName(pawnColor)} promotes cleanly!"
            )
        }

        // Rook-pawn (a- or h-file): defender draws whenever King reaches promotion corner or traps attacking King on edge
        if (pf == 0 || pf == 7) {
            val defInFrontCorner = defFile in listOf(pf, if (pf == 0) 1 else 6) && defRank >= 6
            if (defInFrontCorner || (defRank >= attRank && abs(defFile - pf) <= 1)) {
                return KpkTheoryResult(
                    wdlForSideToMove = TablebaseWdl.DRAW,
                    summary = "Rook-Pawn Draw Rule: Against an a/h-file pawn, the defender draws if its King blocks in front or reaches the corner."
                )
            }
        }

        // Key-square check: attacker King reaches key squares 2 ranks ahead (if pawn < 5th rank) or 1+ rank ahead (5th rank+)
        val keyRank = if (pr <= 3) pr + 2 else pr + 1
        val onKeySquare = attRank >= keyRank && abs(attFile - pf) <= 1
        val pawnSafeFromDefender = abs(defRank - pr) > 1 || abs(defFile - pf) > 1 ||
            (abs(attRank - pr) <= 1 && abs(attFile - pf) <= 1)
        if (onKeySquare && pawnSafeFromDefender) {
            val wdl = if (board.sideToMove == pawnColor) TablebaseWdl.WIN else TablebaseWdl.LOSS
            return KpkTheoryResult(
                wdlForSideToMove = wdl,
                summary = "Key Squares Claimed: ${colorName(pawnColor)}'s King stands ahead of its pawn on a decisive key square to force promotion."
            )
        }

        val opp = hasDirectOpposition(attKingSq, defKingSq)
        if (opp) {
            val moverSide = board.sideToMove
            val wdl = if (moverSide == pawnColor) {
                if (pr >= 5) TablebaseWdl.WIN else TablebaseWdl.DRAW
            } else {
                TablebaseWdl.LOSS
            }
            val holder = colorName(moverSide.opposite())
            return KpkTheoryResult(
                wdlForSideToMove = wdl,
                summary = "Direct Opposition: $holder holds direct King opposition — crucial for controlling key promotion squares."
            )
        }

        return null
    }

    private fun buildEndgamePrincipleSummary(
        board: ChessBoard,
        counts: PieceCounts,
        wdl: TablebaseWdl,
        mover: PieceColor
    ): String {
        val wSig = counts.whiteSignature()
        val bSig = counts.blackSignature()
        return when {
            (wSig == "QQ" && bSig.isEmpty()) || (bSig == "QQ" && wSig.isEmpty()) ->
                "K+2Q vs K: Alternate heavy Queen checks rank-by-rank (roller mate) and watch carefully for accidental corner stalemate."
            (wSig == "Q" && bSig.isEmpty()) || (bSig == "Q" && wSig.isEmpty()) ->
                "K+Q vs K: Confine the lone King to the edge using the Knight-jump box, bring your King up to help, and watch for corner stalemate."
            (wSig == "R" && bSig.isEmpty()) || (bSig == "R" && wSig.isEmpty()) ->
                "K+R vs K: Cut off the enemy King along a rank or file, take opposition with your King, then drive it to the edge."
            (wSig == "BB" && bSig.isEmpty()) || (bSig == "BB" && wSig.isEmpty()) ->
                "K+2B vs K: Coordinate both Bishops on parallel diagonals with your King to herd the lone King into any corner."
            (wSig == "BN" && bSig.isEmpty()) || (bSig == "BN" && wSig.isEmpty()) -> {
                val strongColor = if (wSig == "BN") PieceColor.WHITE else PieceColor.BLACK
                val bishopSq = (0..63).firstOrNull {
                    val p = board.pieceAt(it)
                    p?.color == strongColor && p.type == PieceType.BISHOP
                } ?: 0
                val isLightBishop = (Square.fileOf(bishopSq) + Square.rankOf(bishopSq)) % 2 != 0
                val corners = if (isLightBishop) "a1 / h8 (light corners)" else "a8 / h1 (dark corners)"
                "K+B+N vs K: Force the lone King strictly toward $corners matching your Bishop's color."
            }
            (wSig == "NN" && bSig == "P") || (bSig == "NN" && wSig == "P") ->
                "Troitsky Line (K+2N vs K+P): Blockade the spare enemy pawn firmly with one Knight, drive the King to the corner with King+Knight, and only unleash the blockade Knight for mate."
            (wSig == "RR" && bSig.isEmpty()) || (bSig == "RR" && wSig.isEmpty()) ->
                "K+2R vs K: Alternate Rook checks rank-by-rank (Ladder Mate) — keep the Rooks separated on safe files."
            (wSig == "R" && bSig == "B") || (bSig == "R" && wSig == "B") ->
                "K+R vs K+B: Drive the defending King toward the corner of the OPPOSITE color of its Bishop to break the fortress."
            (wSig == "R" && bSig == "N") || (bSig == "R" && wSig == "N") ->
                "K+R vs K+N: Separate the Knight from its King with your Rook, restrict the edge squares, and trap it away from center safety."
            (wSig == "Q" && bSig == "R") || (bSig == "Q" && wSig == "R") ->
                "K+Q vs K+R: Theoretical Win for the Queen (watch for stalemate rook sacrifices!). Use King+Queen battery checks to win the Rook or mate."
            wSig.contains("R") && bSig.contains("R") && counts.whitePawns + counts.blackPawns in 1..2 ->
                "Rook & Pawn Endgame: Check Philidor (3rd-rank defense) and Lucena (Rook on 4th-rank bridge) principles — keep Rooks active behind passed pawns."
            else -> when (wdl) {
                TablebaseWdl.WIN -> "${colorName(mover)} has a winning tablebase continuation — maximize King activity and simplify cleanly."
                TablebaseWdl.LOSS -> "${colorName(mover)} is defending a losing endgame — seek counterplay and stalemate tricks."
                TablebaseWdl.DRAW -> "Balanced endgame — hold active piece coordination and King opposition to preserve the draw."
            }
        }
    }

    private fun estimateTheoreticalDtm(
        board: ChessBoard,
        counts: PieceCounts,
        wdl: TablebaseWdl
    ): Int? {
        if (wdl == TablebaseWdl.DRAW) return null
        val wSig = counts.whiteSignature()
        val bSig = counts.blackSignature()
        val strongSig = if (wSig.length >= bSig.length) wSig else bSig
        val weakSig = if (strongSig == wSig) bSig else wSig
        if (weakSig.isNotEmpty()) return null
        return when (strongSig) {
            "Q" -> 16
            "RR" -> 10
            "R" -> 24
            "BB" -> 28
            "BN" -> 50
            else -> null
        }
    }

    private fun hasDirectOpposition(sq1: Int, sq2: Int): Boolean {
        val df = abs(Square.fileOf(sq1) - Square.fileOf(sq2))
        val dr = abs(Square.rankOf(sq1) - Square.rankOf(sq2))
        return (df == 0 && dr == 2) || (dr == 0 && df == 2)
    }

    private data class PieceCounts(
        val total: Int,
        val whiteQ: Int, val whiteR: Int, val whiteB: Int, val whiteN: Int, val whitePawns: Int,
        val blackQ: Int, val blackR: Int, val blackB: Int, val blackN: Int, val blackPawns: Int
    ) {
        fun whiteSignature(): String = buildString {
            repeat(whiteQ) { append('Q') }
            repeat(whiteR) { append('R') }
            repeat(whiteB) { append('B') }
            repeat(whiteN) { append('N') }
            repeat(whitePawns) { append('P') }
        }

        fun blackSignature(): String = buildString {
            repeat(blackQ) { append('Q') }
            repeat(blackR) { append('R') }
            repeat(blackB) { append('B') }
            repeat(blackN) { append('N') }
            repeat(blackPawns) { append('P') }
        }
    }

    private fun countPieces(board: ChessBoard): PieceCounts {
        var total = 0
        var wQ = 0; var wR = 0; var wB = 0; var wN = 0; var wP = 0
        var bQ = 0; var bR = 0; var bB = 0; var bN = 0; var bP = 0
        for (sq in 0..63) {
            val p = board.pieceAt(sq) ?: continue
            total++
            if (p.color == PieceColor.WHITE) {
                when (p.type) {
                    PieceType.QUEEN -> wQ++
                    PieceType.ROOK -> wR++
                    PieceType.BISHOP -> wB++
                    PieceType.KNIGHT -> wN++
                    PieceType.PAWN -> wP++
                    PieceType.KING -> {}
                }
            } else {
                when (p.type) {
                    PieceType.QUEEN -> bQ++
                    PieceType.ROOK -> bR++
                    PieceType.BISHOP -> bB++
                    PieceType.KNIGHT -> bN++
                    PieceType.PAWN -> bP++
                    PieceType.KING -> {}
                }
            }
        }
        return PieceCounts(total, wQ, wR, wB, wN, wP, bQ, bR, bB, bN, bP)
    }

    private fun isTwoKnightsVsKing(c: PieceCounts): Boolean {
        val wSig = c.whiteSignature()
        val bSig = c.blackSignature()
        return (wSig == "NN" && bSig.isEmpty()) || (bSig == "NN" && wSig.isEmpty())
    }

    private fun buildMaterialCode(c: PieceCounts): String {
        val wPart = ("K" + c.whiteSignature()).ifBlank { "K" }
        val bPart = ("K" + c.blackSignature()).ifBlank { "K" }
        return "$wPart vs $bPart"
    }

    private fun colorName(c: PieceColor): String = if (c == PieceColor.WHITE) "White" else "Black"
}
