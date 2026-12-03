package com.example.chess.engine

import kotlin.math.abs
import kotlin.math.sign

data class HumanCandidateExplanation(
    val san: String,
    val roleLabel: String,
    val reason: String
)

/**
 * Translates engine moves and board heuristics into warm, plain-language human coaching advice.
 */
object HumanMoveExplainer {

    fun explainCandidateMove(
        boardBefore: ChessBoard,
        move: Move,
        boardAfter: ChessBoard,
        rankIndex: Int,
        evalAfter: EngineEvaluation,
        isCheckBefore: Boolean = boardBefore.isInCheck(boardBefore.sideToMove)
    ): HumanCandidateExplanation {
        val side = boardBefore.sideToMove
        val opp = side.opposite()
        val legalBefore = boardBefore.generateLegalMoves()
        val san = boardBefore.toSan(move, legalBefore)
        val movedPiece = boardBefore.pieceAt(move.from)
        val movedName = movedPiece?.type?.let { pieceName(it) } ?: "piece"
        val destAlg = Square.toAlgebraic(move.to)
        val captured = if (move.isEnPassant) Piece(opp, PieceType.PAWN) else boardBefore.pieceAt(move.to)
        val isMate = boardAfter.isInCheck(opp) && boardAfter.generateLegalMoves().isEmpty()
        val givesCheck = boardAfter.isInCheck(opp)
        val moverMateIn = evalAfter.mateIn?.let { m ->
            if ((side == PieceColor.WHITE && m > 0) || (side == PieceColor.BLACK && m < 0)) abs(m) else null
        }

        val roleLabel = when {
            isMate -> "Winning Mate"
            moverMateIn != null -> "Checkmate Attack"
            rankIndex == 0 -> "Best Choice"
            rankIndex == 1 -> "Safe Option"
            else -> "Active Try"
        }

        val reason = buildReason(
            boardBefore = boardBefore,
            move = move,
            boardAfter = boardAfter,
            side = side,
            opp = opp,
            movedPiece = movedPiece,
            movedName = movedName,
            destAlg = destAlg,
            captured = captured,
            isMate = isMate,
            givesCheck = givesCheck,
            moverMateIn = moverMateIn,
            isCheckBefore = isCheckBefore
        )

        return HumanCandidateExplanation(
            san = san,
            roleLabel = roleLabel,
            reason = reason
        )
    }

    private fun buildReason(
        boardBefore: ChessBoard,
        move: Move,
        boardAfter: ChessBoard,
        side: PieceColor,
        opp: PieceColor,
        movedPiece: Piece?,
        movedName: String,
        destAlg: String,
        captured: Piece?,
        isMate: Boolean,
        givesCheck: Boolean,
        moverMateIn: Int?,
        isCheckBefore: Boolean
    ): String {
        if (isMate) {
            return "Checkmate! Finishes the game right away."
        }
        if (moverMateIn != null && moverMateIn <= 5) {
            return "Starts a forcing checkmate attack against their King in $moverMateIn moves."
        }
        if (move.promotion != null) {
            val promoWord = pieceName(move.promotion)
            return if (givesCheck) {
                "Turns your pawn into a $promoWord with check!"
            } else {
                "Promotes your pawn into a strong new $promoWord."
            }
        }
        if (move.isCastling) {
            return "Tucks your King safely behind pawns and brings your Rook into play."
        }

        val forkTargetsAfter = if (movedPiece != null && movedPiece.type != PieceType.PAWN && movedPiece.type != PieceType.KING) {
            countAttackedHighValueTargets(boardAfter, move.to, side)
        } else 0

        if (givesCheck) {
            val oppKing = boardAfter.findKing(opp)
            val afterPiece = boardAfter.pieceAt(move.to)
            val isDiscovered = oppKing in 0..63 && afterPiece != null &&
                !doesPieceAttackSquare(boardAfter, move.to, afterPiece, oppKing)
            return when {
                isDiscovered -> "Uncovers a surprise check while moving your $movedName to a better spot."
                forkTargetsAfter >= 1 && movedPiece?.type == PieceType.KNIGHT ->
                    "Gives check and forks their other piece at the same time!"
                captured != null ->
                    "Takes their ${pieceName(captured.type)} on $destAlg with check, keeping them on the back foot."
                else ->
                    "Gives check on $destAlg, forcing their King to move or block right now."
            }
        }

        if (isCheckBefore) {
            return if (captured != null) {
                "Gets your King out of check while capturing their ${pieceName(captured.type)}."
            } else {
                "Gets your King safely out of check."
            }
        }

        // Did this move rescue a threatened piece?
        if (movedPiece != null && movedPiece.type != PieceType.PAWN && movedPiece.type != PieceType.KING) {
            val attackedBefore = boardBefore.isSquareAttacked(move.from, opp)
            val defendedBefore = boardBefore.isSquareAttacked(move.from, side)
            val attackedAfter = boardAfter.isSquareAttacked(move.to, opp)
            val defendedAfter = boardAfter.isSquareAttacked(move.to, side)
            if (attackedBefore && !defendedBefore && (!attackedAfter || defendedAfter)) {
                return if (captured != null) {
                    "Saves your attacked $movedName and grabs their ${pieceName(captured.type)} on $destAlg!"
                } else {
                    "Moves your attacked $movedName out of danger onto $destAlg."
                }
            }
        }

        if (captured != null) {
            val capWord = pieceName(captured.type)
            val wasUndefended = !boardBefore.isSquareAttacked(move.to, opp)
            val moverVal = movedPiece?.type?.pieceValueCp ?: 100
            return when {
                wasUndefended -> "Takes their unprotected $capWord on $destAlg for free."
                captured.type.pieceValueCp > moverVal -> "Wins material by trading your $movedName for their stronger $capWord."
                else -> "Captures their $capWord on $destAlg to simplify the board."
            }
        }

        if (forkTargetsAfter >= 2) {
            return "Attacks two of their valuable pieces at once with your $movedName!"
        }

        // Pin detection
        val afterPiece = boardAfter.pieceAt(move.to)
        if (afterPiece != null &&
            (afterPiece.type == PieceType.BISHOP || afterPiece.type == PieceType.ROOK || afterPiece.type == PieceType.QUEEN)
        ) {
            findPinnedPieceName(boardAfter, move.to, afterPiece, side)?.let { pinnedName ->
                return "Pins their $pinnedName so they cannot move it without losing material."
            }
        }

        val toFile = Square.fileOf(move.to)
        val toRank = Square.rankOf(move.to)
        val fromRank = Square.rankOf(move.from)
        val homeBackRank = if (side == PieceColor.WHITE) 0 else 7
        val totalMinorsAndMajors = countNonKingNonPawnPieces(boardBefore)

        // Endgame King activation
        if (movedPiece?.type == PieceType.KING && totalMinorsAndMajors <= 4) {
            return "Brings your King forward to $destAlg to help in the endgame."
        }

        // Passed pawn push
        if (movedPiece?.type == PieceType.PAWN && isPassedPawn(boardAfter, move.to, side)) {
            return "Pushes your passed pawn toward $destAlg, getting closer to promotion."
        }

        // Opening / middlegame minor piece development off back rank
        if ((movedPiece?.type == PieceType.KNIGHT || movedPiece?.type == PieceType.BISHOP) &&
            fromRank == homeBackRank && toRank != homeBackRank
        ) {
            return "Brings your $movedName out into the game toward the center and helps you castle soon."
        }

        // Rook to open or semi-open file
        if (movedPiece?.type == PieceType.ROOK && isOpenOrSemiOpenFile(boardAfter, toFile, side)) {
            return "Places your Rook on an open lane (${'a' + toFile}-file) to put pressure on their side."
        }

        // Central pawn / piece control
        if (toFile in 2..5 && toRank in 2..5) {
            return if (movedPiece?.type == PieceType.PAWN) {
                "Claims space in the center on $destAlg and opens lines for your pieces."
            } else {
                "Moves your $movedName to $destAlg where it controls key middle squares."
            }
        }

        // Defending an attacked friendly piece
        if (movedPiece != null && defendsPreviouslyHangingPiece(boardBefore, boardAfter, side)) {
            return "Protects your vulnerable piece and keeps your position tight."
        }

        return "Improves your $movedName onto $destAlg and keeps a steady, safe position."
    }

    private fun pieceName(type: PieceType): String = when (type) {
        PieceType.KING -> "King"
        PieceType.QUEEN -> "Queen"
        PieceType.ROOK -> "Rook"
        PieceType.BISHOP -> "Bishop"
        PieceType.KNIGHT -> "Knight"
        PieceType.PAWN -> "pawn"
    }

    private fun countNonKingNonPawnPieces(board: ChessBoard): Int {
        var count = 0
        for (sq in 0..63) {
            val p = board.pieceAt(sq) ?: continue
            if (p.type != PieceType.KING && p.type != PieceType.PAWN) count++
        }
        return count
    }

    private fun isOpenOrSemiOpenFile(board: ChessBoard, file: Int, ownColor: PieceColor): Boolean {
        for (r in 0..7) {
            val p = board.pieceAt(Square.of(file, r))
            if (p != null && p.color == ownColor && p.type == PieceType.PAWN) return false
        }
        return true
    }

    private fun defendsPreviouslyHangingPiece(
        before: ChessBoard,
        after: ChessBoard,
        side: PieceColor
    ): Boolean {
        val opp = side.opposite()
        for (sq in 0..63) {
            val p = before.pieceAt(sq) ?: continue
            if (p.color != side || p.type == PieceType.KING) continue
            val hungBefore = before.isSquareAttacked(sq, opp) && !before.isSquareAttacked(sq, side)
            val safeAfter = after.pieceAt(sq)?.color == side && after.isSquareAttacked(sq, side)
            if (hungBefore && safeAfter) return true
        }
        return false
    }

    private fun countAttackedHighValueTargets(board: ChessBoard, fromSq: Int, attackerColor: PieceColor): Int {
        val piece = board.pieceAt(fromSq) ?: return 0
        var count = 0
        for (sq in 0..63) {
            val target = board.pieceAt(sq) ?: continue
            if (target.color != attackerColor && target.type != PieceType.PAWN) {
                if (doesPieceAttackSquare(board, fromSq, piece, sq)) {
                    count++
                }
            }
        }
        return count
    }

    private fun findPinnedPieceName(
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
                            return pieceName(firstEnemy)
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
}
