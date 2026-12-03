package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.engine.Chess960
import com.example.chess.engine.ChessBoard
import com.example.chess.engine.ChessPgnCodec
import com.example.chess.engine.EndgameTablebase
import com.example.chess.engine.GameVariant
import com.example.chess.engine.PgnParseResult
import com.example.chess.engine.Piece
import com.example.chess.engine.PieceColor
import com.example.chess.engine.PieceType
import com.example.chess.engine.Square
import com.example.chess.engine.TablebaseProbeResult
import com.example.data.preferences.UserSettings
import com.example.ui.components.ChessBoardView
import com.example.ui.components.ChessPieceIcon
import com.example.ui.components.EndgameTablebaseCard
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class EditorTool {
    MOVE,
    ERASE,
    PLACE
}

private data class FenQuickPreset(
    val label: String,
    val fen: String
)

private val EDITOR_FEN_PRESETS = listOf(
    FenQuickPreset("Standard", ChessBoard.STANDARD_FEN),
    FenQuickPreset("Lucena K+R+P", "1K1k4/1P6/8/8/8/8/r7/4R3 w - - 0 1"),
    FenQuickPreset("K+P Opposition", "4k3/8/4K3/4P3/8/8/8/8 w - - 0 1"),
    FenQuickPreset("K+B+N Mate", "8/8/8/8/8/4k3/8/4KBN1 w - - 0 1"),
    FenQuickPreset("Scholar Trap", "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4")
)

private const val SAMPLE_PGN_TEXT = """[Event "Immortal Short Game"]
[White "Paul Morphy"]
[Black "Consultants"]
[Result "1-0"]

1. e4 e5 2. Nf3 d6 3. d4 Bg4 4. dxe5 Bxf3 5. Qxf3 dxe5 6. Bc4 Nf6 7. Qb3 Qe7 8. Nc3 c6 9. Bg5 b5 10. Nxb5 cxb5 11. Bxb5+ Nbd7 12. O-O-O Rd8 13. Rxd7 Rxd7 14. Rd1 Qe6 15. Bxd7+ Nxd7 16. Qb8+ Nxb8 17. Rd8# 1-0"""

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoardEditorScreen(
    settings: UserSettings,
    initialFen: String = ChessBoard.STANDARD_FEN,
    initialPgn: String = "",
    onAnalyzePosition: (startFen: String, sanMoves: List<String>, variant: GameVariant, title: String) -> Unit,
    onPlayFromFen: (fen: String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Board, 1 = FEN, 2 = PGN & SAN/UCI

    // Board Editor State
    var squares by remember { mutableStateOf(parseSquaresFromFen(initialFen)) }
    var sideToMove by remember { mutableStateOf(ChessBoard.validateAndParseFen(initialFen).board?.sideToMove ?: PieceColor.WHITE) }
    var castleWK by remember { mutableStateOf(true) }
    var castleWQ by remember { mutableStateOf(true) }
    var castleBK by remember { mutableStateOf(true) }
    var castleBQ by remember { mutableStateOf(true) }
    var flipped by remember { mutableStateOf(false) }
    var activeTool by remember { mutableStateOf(EditorTool.PLACE) }
    var selectedPalettePiece by remember { mutableStateOf(Piece(PieceColor.WHITE, PieceType.QUEEN)) }
    var moveSourceSquare by remember { mutableStateOf<Int?>(null) }

    var tablebaseResult by remember { mutableStateOf<TablebaseProbeResult?>(null) }
    var isProbingTablebase by remember { mutableStateOf(false) }

    // FEN Editor State
    var fenDraft by remember { mutableStateOf(initialFen.ifBlank { ChessBoard.STANDARD_FEN }) }
    var fenApplyFeedback by remember { mutableStateOf<String?>(null) }

    // PGN & SAN/UCI State
    var pgnInput by remember { mutableStateOf(initialPgn.ifBlank { SAMPLE_PGN_TEXT }) }
    var pgnParseResult by remember { mutableStateOf<PgnParseResult?>(null) }
    var pgnPreviewPly by remember { mutableIntStateOf(0) }
    var pgnNotationMode by remember { mutableStateOf("BOTH") } // SAN, UCI, BOTH

    fun loadFenIntoBoardEditor(rawFen: String) {
        val parsed = ChessBoard.validateAndParseFen(rawFen)
        val board = parsed.board ?: return
        squares = board.squares.copyOf()
        sideToMove = board.sideToMove
        castleWK = board.whiteCastleKingsideRookFile >= 0
        castleWQ = board.whiteCastleQueensideRookFile >= 0
        castleBK = board.blackCastleKingsideRookFile >= 0
        castleBQ = board.blackCastleQueensideRookFile >= 0
        moveSourceSquare = null
        fenDraft = parsed.normalizedFen
    }

    LaunchedEffect(initialFen) {
        if (initialFen.isNotBlank()) {
            loadFenIntoBoardEditor(initialFen)
        }
    }

    LaunchedEffect(initialPgn) {
        if (initialPgn.isNotBlank()) {
            pgnInput = initialPgn
            val parsed = ChessPgnCodec.parsePgn(initialPgn)
            pgnParseResult = parsed
            pgnPreviewPly = parsed.boards.lastIndex.coerceAtLeast(0)
        } else if (pgnParseResult == null) {
            val parsed = ChessPgnCodec.parsePgn(SAMPLE_PGN_TEXT)
            pgnParseResult = parsed
            pgnPreviewPly = parsed.boards.lastIndex.coerceAtLeast(0)
        }
    }

    val liveFen = remember(squares, sideToMove, castleWK, castleWQ, castleBK, castleBQ) {
        buildFenFromEditor(squares, sideToMove, castleWK, castleWQ, castleBK, castleBQ)
    }
    val liveBoard = remember(liveFen) {
        ChessBoard.fromFen(liveFen)
    }
    val fenValidation = remember(liveFen) {
        ChessBoard.validateAndParseFen(liveFen)
    }
    val opponentKingInCheck = remember(liveBoard, fenValidation) {
        fenValidation.isValid && liveBoard.isInCheck(liveBoard.sideToMove.opposite())
    }
    val isPlayablePosition = fenValidation.isValid && !opponentKingInCheck
    val totalPiecesOnBoard = remember(squares) { squares.count { it != null } }

    LaunchedEffect(liveFen, isPlayablePosition, totalPiecesOnBoard) {
        if (isPlayablePosition && totalPiecesOnBoard in 2..6) {
            isProbingTablebase = true
            val probed = withContext(Dispatchers.Default) {
                EndgameTablebase.probe(liveBoard)
            }
            tablebaseResult = probed
            isProbingTablebase = false
        } else if (totalPiecesOnBoard > 6) {
            tablebaseResult = null
            isProbingTablebase = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = activeTab,
            modifier = Modifier.testTag("board_editor_tabs")
        ) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                text = { Text("Board Editor") },
                modifier = Modifier.testTag("editor_tab_board")
            )
            Tab(
                selected = activeTab == 1,
                onClick = {
                    fenDraft = liveFen
                    activeTab = 1
                },
                text = { Text("FEN Editor") },
                modifier = Modifier.testTag("editor_tab_fen")
            )
            Tab(
                selected = activeTab == 2,
                onClick = { activeTab = 2 },
                text = { Text("PGN & SAN/UCI") },
                modifier = Modifier.testTag("editor_tab_pgn")
            )
        }

        when (activeTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("board_editor_list"),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            ChessBoardView(
                                board = liveBoard,
                                boardTheme = settings.boardTheme,
                                pieceStyle = settings.pieceStyle,
                                flipped = flipped,
                                showCoordinates = settings.showCoordinates,
                                selectedSquare = moveSourceSquare,
                                legalMovesForSelected = emptyList(),
                                lastMoveFrom = null,
                                lastMoveTo = null,
                                boardPattern = settings.boardPattern,
                                interactive = true,
                                onSquareTapped = { sq ->
                                    val updated = squares.copyOf()
                                    when (activeTool) {
                                        EditorTool.ERASE -> {
                                            updated[sq] = null
                                            squares = updated
                                            moveSourceSquare = null
                                        }
                                        EditorTool.PLACE -> {
                                            updated[sq] = if (updated[sq] == selectedPalettePiece) null else selectedPalettePiece
                                            squares = updated
                                            moveSourceSquare = null
                                        }
                                        EditorTool.MOVE -> {
                                            val src = moveSourceSquare
                                            if (src == null) {
                                                if (updated[sq] != null) moveSourceSquare = sq
                                            } else if (src == sq) {
                                                moveSourceSquare = null
                                            } else {
                                                updated[sq] = updated[src]
                                                updated[src] = null
                                                squares = updated
                                                moveSourceSquare = null
                                            }
                                        }
                                    }
                                    fenDraft = buildFenFromEditor(squares, sideToMove, castleWK, castleWQ, castleBK, castleBQ)
                                },
                                modifier = Modifier
                                    .fillMaxWidth(settings.boardScale)
                                    .widthIn(max = 460.dp)
                            )
                        }
                    }

                    // Piece Placement Palette & Tools
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Piece Palette & Tools", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = when (activeTool) {
                                            EditorTool.MOVE -> "Tap source then destination"
                                            EditorTool.ERASE -> "Tap any square to clear"
                                            EditorTool.PLACE -> "Tap board to place piece"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPrimary
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = activeTool == EditorTool.MOVE,
                                        onClick = {
                                            activeTool = EditorTool.MOVE
                                            moveSourceSquare = null
                                        },
                                        leadingIcon = { Icon(Icons.Filled.OpenWith, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text("Move") },
                                        modifier = Modifier.testTag("editor_tool_move")
                                    )
                                    FilterChip(
                                        selected = activeTool == EditorTool.ERASE,
                                        onClick = {
                                            activeTool = EditorTool.ERASE
                                            moveSourceSquare = null
                                        },
                                        leadingIcon = { Icon(Icons.Filled.Backspace, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text("Eraser") },
                                        modifier = Modifier.testTag("editor_tool_erase")
                                    )
                                }

                                // White Pieces Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PALETTE_TYPES.forEach { (type, code) ->
                                        val piece = Piece(PieceColor.WHITE, type)
                                        val isSelected = activeTool == EditorTool.PLACE && selectedPalettePiece == piece
                                        Surface(
                                            color = if (isSelected) EmeraldPrimary.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            border = if (isSelected) BorderStroke(1.5.dp, EmeraldPrimary) else null,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    activeTool = EditorTool.PLACE
                                                    selectedPalettePiece = piece
                                                    moveSourceSquare = null
                                                }
                                                .testTag("editor_palette_W$code")
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                ChessPieceIcon(
                                                    piece = piece,
                                                    style = settings.pieceStyle,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Black Pieces Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PALETTE_TYPES.forEach { (type, code) ->
                                        val piece = Piece(PieceColor.BLACK, type)
                                        val isSelected = activeTool == EditorTool.PLACE && selectedPalettePiece == piece
                                        Surface(
                                            color = if (isSelected) EmeraldPrimary.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            border = if (isSelected) BorderStroke(1.5.dp, EmeraldPrimary) else null,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    activeTool = EditorTool.PLACE
                                                    selectedPalettePiece = piece
                                                    moveSourceSquare = null
                                                }
                                                .testTag("editor_palette_B$code")
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                ChessPieceIcon(
                                                    piece = piece,
                                                    style = settings.pieceStyle,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Side to Move, Castling & Board Utility Controls
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = true,
                                        onClick = {
                                            sideToMove = sideToMove.opposite()
                                            fenDraft = buildFenFromEditor(squares, sideToMove, castleWK, castleWQ, castleBK, castleBQ)
                                        },
                                        label = { Text(if (sideToMove == PieceColor.WHITE) "White to Move" else "Black to Move") },
                                        modifier = Modifier.testTag("editor_side_toggle")
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            squares = arrayOfNulls(64)
                                            castleWK = false; castleWQ = false; castleBK = false; castleBQ = false
                                            moveSourceSquare = null
                                            fenDraft = buildFenFromEditor(squares, sideToMove, false, false, false, false)
                                        },
                                        modifier = Modifier.testTag("editor_clear_btn")
                                    ) {
                                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Clear")
                                    }
                                    FilledTonalButton(
                                        onClick = { loadFenIntoBoardEditor(ChessBoard.STANDARD_FEN) },
                                        modifier = Modifier.testTag("editor_standard_btn")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Standard")
                                    }
                                    FilledTonalButton(
                                        onClick = { flipped = !flipped },
                                        modifier = Modifier.testTag("editor_flip_btn")
                                    ) {
                                        Icon(Icons.Filled.Cached, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Flip")
                                    }
                                }

                                Text("Castling Rights", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = castleWK, onClick = { castleWK = !castleWK }, label = { Text("W O-O") })
                                    FilterChip(selected = castleWQ, onClick = { castleWQ = !castleWQ }, label = { Text("W O-O-O") })
                                    FilterChip(selected = castleBK, onClick = { castleBK = !castleBK }, label = { Text("B O-O") })
                                    FilterChip(selected = castleBQ, onClick = { castleBQ = !castleBQ }, label = { Text("B O-O-O") })
                                }
                            }
                        }
                    }

                    // Live FEN Status & Launch Actions
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(
                                            imageVector = if (isPlayablePosition) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                            contentDescription = null,
                                            tint = if (isPlayablePosition) EmeraldPrimary else CrimsonRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = when {
                                                opponentKingInCheck -> "Invalid: Side not to move is already in check"
                                                !fenValidation.isValid -> fenValidation.errorMessage ?: "Invalid Position"
                                                else -> "Valid Position ($totalPiecesOnBoard pieces)"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isPlayablePosition) EmeraldPrimary else CrimsonRed
                                        )
                                    }
                                    IconButton(
                                        onClick = { clipboard.setText(AnnotatedString(liveFen)) },
                                        modifier = Modifier.testTag("editor_copy_fen_btn")
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Live FEN", modifier = Modifier.size(18.dp))
                                    }
                                }

                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = liveFen,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        modifier = Modifier.padding(10.dp).testTag("editor_live_fen_text")
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            val normalized = fenValidation.normalizedFen.ifBlank { liveFen }
                                            onAnalyzePosition(normalized, emptyList(), GameVariant.STANDARD, "Edited Position")
                                        },
                                        enabled = isPlayablePosition,
                                        modifier = Modifier.weight(1f).testTag("editor_analyze_btn")
                                    ) {
                                        Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Analyze")
                                    }
                                    Button(
                                        onClick = {
                                            val normalized = fenValidation.normalizedFen.ifBlank { liveFen }
                                            onPlayFromFen(normalized)
                                        },
                                        enabled = isPlayablePosition,
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                        modifier = Modifier.weight(1f).testTag("editor_play_btn")
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Play vs AI")
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            isProbingTablebase = true
                                            val probed = withContext(Dispatchers.Default) {
                                                EndgameTablebase.probe(liveBoard)
                                            }
                                            tablebaseResult = probed
                                            isProbingTablebase = false
                                        }
                                    },
                                    enabled = isPlayablePosition,
                                    modifier = Modifier.fillMaxWidth().testTag("editor_probe_tb_btn")
                                ) {
                                    Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Probe Endgame Tablebase (≤6 pieces)")
                                }
                            }
                        }
                    }

                    if (tablebaseResult != null || isProbingTablebase) {
                        item {
                            EndgameTablebaseCard(
                                result = tablebaseResult,
                                isProbing = isProbingTablebase,
                                onMoveClick = { uci ->
                                    val mv = liveBoard.generateLegalMoves().firstOrNull { it.toUci() == uci }
                                    if (mv != null) {
                                        val next = liveBoard.makeMove(mv)
                                        loadFenIntoBoardEditor(next.toFen())
                                    }
                                }
                            )
                        }
                    }
                }
            }

            1 -> {
                val draftValidation = remember(fenDraft) { ChessBoard.validateAndParseFen(fenDraft) }
                val previewBoard = draftValidation.board ?: liveBoard
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("fen_editor_list"),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("FEN Position Editor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = fenDraft,
                                    onValueChange = {
                                        fenDraft = it
                                        fenApplyFeedback = null
                                    },
                                    label = { Text("Paste or edit full FEN string") },
                                    maxLines = 3,
                                    isError = !draftValidation.isValid,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    modifier = Modifier.fillMaxWidth().testTag("editor_fen_input")
                                )
                                Text(
                                    text = if (draftValidation.isValid) {
                                        val turnStr = if (previewBoard.sideToMove == PieceColor.WHITE) "White" else "Black"
                                        "Valid FEN · $turnStr to move"
                                    } else {
                                        draftValidation.errorMessage ?: "Invalid FEN"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (draftValidation.isValid) EmeraldPrimary else CrimsonRed
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            if (draftValidation.isValid) {
                                                loadFenIntoBoardEditor(draftValidation.normalizedFen)
                                                fenApplyFeedback = "Applied to Board Editor ✓"
                                                activeTab = 0
                                            }
                                        },
                                        enabled = draftValidation.isValid,
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                        modifier = Modifier.weight(1f).testTag("editor_apply_fen_btn")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Apply to Board")
                                    }
                                    FilledTonalButton(
                                        onClick = { clipboard.setText(AnnotatedString(fenDraft)) },
                                        modifier = Modifier.testTag("editor_fen_copy_btn")
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Copy")
                                    }
                                }
                                if (fenApplyFeedback != null) {
                                    Text(
                                        text = fenApplyFeedback ?: "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPrimary
                                    )
                                }
                                Text("Quick Presets", style = MaterialTheme.typography.labelLarge)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(EDITOR_FEN_PRESETS) { preset ->
                                        FilterChip(
                                            selected = draftValidation.normalizedFen == preset.fen,
                                            onClick = { fenDraft = preset.fen },
                                            label = { Text(preset.label) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            ChessBoardView(
                                board = previewBoard,
                                boardTheme = settings.boardTheme,
                                pieceStyle = settings.pieceStyle,
                                flipped = false,
                                showCoordinates = settings.showCoordinates,
                                selectedSquare = null,
                                legalMovesForSelected = emptyList(),
                                lastMoveFrom = null,
                                lastMoveTo = null,
                                boardPattern = settings.boardPattern,
                                interactive = false,
                                modifier = Modifier.fillMaxWidth(0.88f).widthIn(max = 420.dp)
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    onAnalyzePosition(
                                        draftValidation.normalizedFen,
                                        emptyList(),
                                        GameVariant.STANDARD,
                                        "FEN Review"
                                    )
                                },
                                enabled = draftValidation.isValid,
                                modifier = Modifier.weight(1f).testTag("editor_fen_analyze_btn")
                            ) {
                                Text("Analyze FEN")
                            }
                            Button(
                                onClick = { onPlayFromFen(draftValidation.normalizedFen) },
                                enabled = draftValidation.isValid,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                modifier = Modifier.weight(1f).testTag("editor_fen_play_btn")
                            ) {
                                Text("Play vs AI")
                            }
                        }
                    }
                }
            }

            else -> {
                val parsed = pgnParseResult
                val previewBoard = parsed?.boards?.getOrNull(pgnPreviewPly.coerceIn(0, (parsed.boards.size - 1).coerceAtLeast(0)))
                    ?: ChessBoard.standard()
                val numberedSan = remember(parsed) {
                    if (parsed == null || parsed.sanMoves.isEmpty()) ""
                    else ChessPgnCodec.formatNumberedSan(parsed.sanMoves, resultToken = parsed.resultToken)
                }
                val uciSeq = remember(parsed) {
                    parsed?.uciMoves?.joinToString(" ").orEmpty()
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("pgn_editor_list"),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("PGN Editor & SAN ⇄ UCI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            pgnInput = SAMPLE_PGN_TEXT
                                            val res = ChessPgnCodec.parsePgn(SAMPLE_PGN_TEXT)
                                            pgnParseResult = res
                                            pgnPreviewPly = res.boards.lastIndex.coerceAtLeast(0)
                                        },
                                        label = { Text("Load Sample") }
                                    )
                                }
                                OutlinedTextField(
                                    value = pgnInput,
                                    onValueChange = { pgnInput = it },
                                    label = { Text("Paste PGN, SAN moves (1. e4 e5), or UCI (e2e4 e7e5)") },
                                    maxLines = 6,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp).testTag("editor_pgn_input")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val res = ChessPgnCodec.parsePgn(pgnInput)
                                            pgnParseResult = res
                                            pgnPreviewPly = res.boards.lastIndex.coerceAtLeast(0)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                        modifier = Modifier.weight(1f).testTag("editor_pgn_parse_btn")
                                    ) {
                                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Parse & Convert")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            pgnInput = ""
                                            pgnParseResult = null
                                            pgnPreviewPly = 0
                                        },
                                        modifier = Modifier.testTag("editor_pgn_clear_btn")
                                    ) {
                                        Text("Clear")
                                    }
                                }
                                if (parsed?.errorMessage != null) {
                                    Text(
                                        text = parsed.errorMessage,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CrimsonRed,
                                        modifier = Modifier.testTag("editor_pgn_error")
                                    )
                                }
                            }
                        }
                    }

                    if (parsed != null && parsed.errorMessage == null) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    val eventTitle = parsed.headers["Event"]?.takeIf { it.isNotBlank() } ?: "Parsed Game"
                                    Text(
                                        text = "$eventTitle · ${parsed.sanMoves.size} plies (${parsed.resultToken})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ChampionshipGold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        val lastSq = if (pgnPreviewPly > 0) parsed.moveSquares.getOrNull(pgnPreviewPly - 1) else null
                                        ChessBoardView(
                                            board = previewBoard,
                                            boardTheme = settings.boardTheme,
                                            pieceStyle = settings.pieceStyle,
                                            flipped = false,
                                            showCoordinates = settings.showCoordinates,
                                            selectedSquare = null,
                                            legalMovesForSelected = emptyList(),
                                            lastMoveFrom = lastSq?.first,
                                            lastMoveTo = lastSq?.second,
                                            boardPattern = settings.boardPattern,
                                            interactive = false,
                                            modifier = Modifier.fillMaxWidth(0.84f).widthIn(max = 380.dp)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { pgnPreviewPly = 0 }) {
                                            Icon(Icons.Filled.FirstPage, contentDescription = "First Move")
                                        }
                                        IconButton(onClick = { pgnPreviewPly = (pgnPreviewPly - 1).coerceAtLeast(0) }) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous Move")
                                        }
                                        Text(
                                            text = "Ply $pgnPreviewPly / ${parsed.sanMoves.size}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                                        )
                                        IconButton(onClick = { pgnPreviewPly = (pgnPreviewPly + 1).coerceAtMost(parsed.boards.lastIndex) }) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next Move")
                                        }
                                        IconButton(onClick = { pgnPreviewPly = parsed.boards.lastIndex.coerceAtLeast(0) }) {
                                            Icon(Icons.Filled.LastPage, contentDescription = "Last Move")
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("BOTH" to "SAN + UCI", "SAN" to "SAN Only", "UCI" to "UCI Only").forEach { (k, lbl) ->
                                            FilterChip(
                                                selected = pgnNotationMode == k,
                                                onClick = { pgnNotationMode = k },
                                                label = { Text(lbl) },
                                                modifier = if (k == "BOTH") Modifier.testTag("editor_notation_toggle") else Modifier
                                            )
                                        }
                                    }

                                    if (pgnNotationMode != "UCI") {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("SAN Notation", style = MaterialTheme.typography.labelMedium, color = EmeraldPrimary)
                                                    IconButton(
                                                        onClick = { clipboard.setText(AnnotatedString(numberedSan)) },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy SAN", modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                                Text(
                                                    text = numberedSan.ifBlank { "(No moves)" },
                                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                    modifier = Modifier.testTag("editor_san_output")
                                                )
                                            }
                                        }
                                    }

                                    if (pgnNotationMode != "SAN") {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("UCI Sequence", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                                                    IconButton(
                                                        onClick = { clipboard.setText(AnnotatedString(uciSeq)) },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy UCI", modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                                Text(
                                                    text = uciSeq.ifBlank { "(No moves)" },
                                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                    modifier = Modifier.testTag("editor_uci_output")
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                val title = parsed.headers["White"]?.let { w ->
                                                    val b = parsed.headers["Black"] ?: "?"
                                                    "$w vs $b"
                                                } ?: "Imported PGN"
                                                onAnalyzePosition(parsed.startFen, parsed.sanMoves, parsed.variant, title)
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                            modifier = Modifier.weight(1f).testTag("editor_open_pgn_analyze_btn")
                                        ) {
                                            Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Open in Analyzer")
                                        }
                                        FilledTonalButton(
                                            onClick = { onPlayFromFen(previewBoard.toFen()) },
                                            modifier = Modifier.weight(1f).testTag("editor_play_pgn_end_btn")
                                        ) {
                                            Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Play Position")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val PALETTE_TYPES = listOf(
    PieceType.KING to "K",
    PieceType.QUEEN to "Q",
    PieceType.ROOK to "R",
    PieceType.BISHOP to "B",
    PieceType.KNIGHT to "N",
    PieceType.PAWN to "P"
)

private fun parseSquaresFromFen(fen: String): Array<Piece?> {
    val valid = ChessBoard.validateAndParseFen(fen)
    return valid.board?.squares?.copyOf() ?: ChessBoard.standard().squares.copyOf()
}

private fun buildFenFromEditor(
    squares: Array<Piece?>,
    sideToMove: PieceColor,
    castleWK: Boolean,
    castleWQ: Boolean,
    castleBK: Boolean,
    castleBQ: Boolean
): String {
    val placement = StringBuilder()
    for (rank in 7 downTo 0) {
        var empty = 0
        for (file in 0..7) {
            val piece = squares[Square.of(file, rank)]
            if (piece == null) {
                empty++
            } else {
                if (empty > 0) {
                    placement.append(empty)
                    empty = 0
                }
                placement.append(piece.toFenChar())
            }
        }
        if (empty > 0) placement.append(empty)
        if (rank > 0) placement.append('/')
    }

    val sbCastle = StringBuilder()
    val wKing = squares[Square.of(4, 0)] == Piece(PieceColor.WHITE, PieceType.KING)
    val bKing = squares[Square.of(4, 7)] == Piece(PieceColor.BLACK, PieceType.KING)
    if (castleWK && wKing && squares[Square.of(7, 0)] == Piece(PieceColor.WHITE, PieceType.ROOK)) sbCastle.append('K')
    if (castleWQ && wKing && squares[Square.of(0, 0)] == Piece(PieceColor.WHITE, PieceType.ROOK)) sbCastle.append('Q')
    if (castleBK && bKing && squares[Square.of(7, 7)] == Piece(PieceColor.BLACK, PieceType.ROOK)) sbCastle.append('k')
    if (castleBQ && bKing && squares[Square.of(0, 7)] == Piece(PieceColor.BLACK, PieceType.ROOK)) sbCastle.append('q')
    val castleField = if (sbCastle.isEmpty()) "-" else sbCastle.toString()
    val turnField = if (sideToMove == PieceColor.WHITE) "w" else "b"
    return "$placement $turnField $castleField - 0 1"
}
