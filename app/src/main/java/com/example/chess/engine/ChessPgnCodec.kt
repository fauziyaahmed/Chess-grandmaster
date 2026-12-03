package com.example.chess.engine

data class PgnParseResult(
    val headers: Map<String, String> = emptyMap(),
    val startFen: String = ChessBoard.STANDARD_FEN,
    val variant: GameVariant = GameVariant.STANDARD,
    val chess960Pos: Int = Chess960.STANDARD_POSITION_NUMBER,
    val sanMoves: List<String> = emptyList(),
    val uciMoves: List<String> = emptyList(),
    val boards: List<ChessBoard> = emptyList(),
    val moveSquares: List<Pair<Int, Int>> = emptyList(),
    val resultToken: String = "*",
    val errorMessage: String? = null
)

data class SanUciConversionResult(
    val sanMoves: List<String> = emptyList(),
    val uciMoves: List<String> = emptyList(),
    val formattedSanText: String = "",
    val formattedUciText: String = "",
    val boards: List<ChessBoard> = emptyList(),
    val moveSquares: List<Pair<Int, Int>> = emptyList(),
    val errorMessage: String? = null
)

/**
 * Pure-Kotlin PGN parser and bidirectional SAN <-> UCI move sequence converter.
 */
object ChessPgnCodec {

    private val HEADER_REGEX = Regex("""^\s*\[([A-Za-z0-9_]+)\s+"(.*)"\]\s*$""")
    private val RESULT_TOKENS = setOf("1-0", "0-1", "1/2-1/2", "*")

    fun parsePgn(rawPgn: String): PgnParseResult {
        val trimmed = rawPgn.trim()
        if (trimmed.isEmpty()) {
            return PgnParseResult(errorMessage = "Enter or paste PGN text.")
        }

        val headers = linkedMapOf<String, String>()
        val bodyLines = mutableListOf<String>()
        trimmed.lineSequence().forEach { line ->
            val match = HEADER_REGEX.matchEntire(line)
            if (match != null) {
                headers[match.groupValues[1]] = match.groupValues[2]
            } else {
                bodyLines.add(line)
            }
        }

        val variantHeader = headers["Variant"].orEmpty()
        val is960 = variantHeader.contains("960", ignoreCase = true) ||
            variantHeader.contains("Fischer", ignoreCase = true)
        val variant = if (is960) GameVariant.FISCHER960 else GameVariant.STANDARD

        val rawFen = headers["FEN"]?.trim()?.takeIf { it.isNotBlank() }
        val startFen: String
        val chess960Pos: Int

        if (rawFen != null) {
            val validation = ChessBoard.validateAndParseFen(rawFen, variant, Chess960.STANDARD_POSITION_NUMBER)
            if (!validation.isValid || validation.board == null) {
                return PgnParseResult(
                    headers = headers,
                    errorMessage = "Invalid FEN header in PGN: ${validation.errorMessage ?: "bad FEN"}"
                )
            }
            startFen = validation.normalizedFen
            chess960Pos = Chess960.STANDARD_POSITION_NUMBER
        } else {
            startFen = ChessBoard.STANDARD_FEN
            chess960Pos = Chess960.STANDARD_POSITION_NUMBER
        }

        val movetext = bodyLines.joinToString("\n").ifBlank { trimmed.takeIf { headers.isEmpty() }.orEmpty() }
        val extracted = extractMoveAndResultTokens(movetext)
        val conv = convertTokens(
            tokens = extracted.moves,
            startFen = startFen,
            variant = variant,
            chess960Pos = chess960Pos
        )
        if (conv.errorMessage != null) {
            return PgnParseResult(
                headers = headers,
                startFen = startFen,
                variant = variant,
                chess960Pos = chess960Pos,
                errorMessage = conv.errorMessage
            )
        }

        val finalResult = extracted.resultToken
            ?: headers["Result"]?.takeIf { it in RESULT_TOKENS }
            ?: "*"

        return PgnParseResult(
            headers = headers,
            startFen = startFen,
            variant = variant,
            chess960Pos = chess960Pos,
            sanMoves = conv.sanMoves,
            uciMoves = conv.uciMoves,
            boards = conv.boards,
            moveSquares = conv.moveSquares,
            resultToken = finalResult,
            errorMessage = null
        )
    }

    fun convertMoveSequence(
        rawText: String,
        startFen: String = ChessBoard.STANDARD_FEN,
        variant: GameVariant = GameVariant.STANDARD,
        chess960Pos: Int = Chess960.STANDARD_POSITION_NUMBER
    ): SanUciConversionResult {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) {
            val base = ChessBoard.fromFen(startFen, variant, chess960Pos)
            return SanUciConversionResult(boards = listOf(base))
        }
        val extracted = extractMoveAndResultTokens(cleaned)
        return convertTokens(
            tokens = extracted.moves,
            startFen = startFen,
            variant = variant,
            chess960Pos = chess960Pos
        )
    }

    fun convertTokens(
        tokens: List<String>,
        startFen: String = ChessBoard.STANDARD_FEN,
        variant: GameVariant = GameVariant.STANDARD,
        chess960Pos: Int = Chess960.STANDARD_POSITION_NUMBER
    ): SanUciConversionResult {
        val startBoard = runCatching { ChessBoard.fromFen(startFen, variant, chess960Pos) }.getOrNull()
            ?: return SanUciConversionResult(errorMessage = "Invalid starting FEN.")

        val boards = mutableListOf(startBoard)
        val sanMoves = mutableListOf<String>()
        val uciMoves = mutableListOf<String>()
        val moveSquares = mutableListOf<Pair<Int, Int>>()

        var cur = startBoard
        for ((idx, token) in tokens.withIndex()) {
            val move = parseSanOrUciToken(cur, token)
                ?: return SanUciConversionResult(
                    sanMoves = sanMoves,
                    uciMoves = uciMoves,
                    formattedSanText = formatNumberedSan(sanMoves, startBoard.sideToMove),
                    formattedUciText = uciMoves.joinToString(" "),
                    boards = boards,
                    moveSquares = moveSquares,
                    errorMessage = "Illegal or unrecognized move '${token}' at ply ${idx + 1}."
                )
            val legal = cur.generateLegalMoves()
            val san = cur.toSan(move, legal)
            sanMoves.add(san)
            uciMoves.add(move.toUci())
            moveSquares.add(move.from to move.to)
            cur = cur.makeMove(move)
            boards.add(cur)
        }

        return SanUciConversionResult(
            sanMoves = sanMoves,
            uciMoves = uciMoves,
            formattedSanText = formatNumberedSan(sanMoves, startBoard.sideToMove),
            formattedUciText = uciMoves.joinToString(" "),
            boards = boards,
            moveSquares = moveSquares,
            errorMessage = null
        )
    }

    fun formatNumberedSan(
        sanMoves: List<String>,
        startingSide: PieceColor = PieceColor.WHITE,
        resultToken: String? = null
    ): String {
        if (sanMoves.isEmpty()) return ""
        val parts = mutableListOf<String>()
        var idx = 0
        var moveNum = 1
        if (startingSide == PieceColor.BLACK) {
            parts.add("$moveNum... ${sanMoves[0]}")
            idx = 1
            moveNum = 2
        }
        while (idx < sanMoves.size) {
            val w = sanMoves[idx]
            val b = sanMoves.getOrNull(idx + 1)
            if (b != null) {
                parts.add("$moveNum. $w $b")
            } else {
                parts.add("$moveNum. $w")
            }
            idx += 2
            moveNum++
        }
        if (!resultToken.isNullOrBlank() && resultToken != "*") {
            parts.add(resultToken)
        }
        return parts.joinToString(" ")
    }

    private fun parseSanOrUciToken(board: ChessBoard, rawToken: String): Move? {
        val clean = rawToken.trim().trimEnd('+', '#', '!', '?')
        if (clean.isEmpty()) return null
        board.parseSan(clean)?.let { return it }
        // Support dash-separated coordinate moves like "e2-e4" or "e7-e8=Q"
        val compactCoord = clean.replace("-", "").replace("=", "").lowercase()
        return board.generateLegalMoves().firstOrNull { it.toUci() == compactCoord }
    }

    private data class ExtractedTokens(
        val moves: List<String>,
        val resultToken: String?
    )

    private fun extractMoveAndResultTokens(rawText: String): ExtractedTokens {
        // Strip {comments}, ;line comments, and nested (variations)
        val stripped = StringBuilder(rawText.length)
        var i = 0
        var braceDepth = 0
        var parenDepth = 0
        while (i < rawText.length) {
            val c = rawText[i]
            when {
                braceDepth > 0 -> {
                    if (c == '}') braceDepth--
                }
                c == '{' -> {
                    braceDepth++
                    stripped.append(' ')
                }
                c == ';' -> {
                    while (i < rawText.length && rawText[i] != '\n') i++
                    stripped.append(' ')
                }
                c == '(' -> {
                    parenDepth++
                    stripped.append(' ')
                }
                c == ')' -> {
                    if (parenDepth > 0) parenDepth--
                    stripped.append(' ')
                }
                parenDepth == 0 -> stripped.append(c)
            }
            i++
        }

        val moves = mutableListOf<String>()
        var foundResult: String? = null
        val rawTokens = stripped.toString().split(Regex("\\s+")).filter { it.isNotBlank() }
        for (tok in rawTokens) {
            if (tok in RESULT_TOKENS) {
                foundResult = tok
                continue
            }
            if (tok.startsWith("$")) continue // NAG e.g. $1
            // Strip inline move number prefix such as "1." or "12..."
            val withoutNum = tok.replace(Regex("""^\d+\.+"""), "")
            if (withoutNum.isBlank()) continue
            if (withoutNum in RESULT_TOKENS) {
                foundResult = withoutNum
                continue
            }
            // Strip trailing punctuation like "..." if leftover
            if (withoutNum == "..." || withoutNum == ".") continue
            moves.add(withoutNum)
        }
        return ExtractedTokens(moves = moves, resultToken = foundResult)
    }
}
