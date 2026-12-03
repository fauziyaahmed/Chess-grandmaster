package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.engine.ChessBoard
import com.example.chess.engine.FenPositionReview
import com.example.chess.engine.PieceColor
import com.example.data.preferences.UserSettings
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily

data class SampleFenPreset(
    val key: String,
    val label: String,
    val fen: String
)

val SAMPLE_FEN_PRESETS = listOf(
    SampleFenPreset(
        key = "lucena",
        label = "Lucena Endgame",
        fen = "1K1k4/1P6/8/8/8/8/r7/4R3 w - - 0 1"
    ),
    SampleFenPreset(
        key = "greek_gift",
        label = "Greek Gift",
        fen = "r1bq1rk1/pppn1ppp/4pn2/3p4/1b1P4/2NBPN2/PPPB1PPP/R2QK2R w KQ - 4 8"
    ),
    SampleFenPreset(
        key = "back_rank",
        label = "Back-Rank Mate",
        fen = "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1"
    ),
    SampleFenPreset(
        key = "najdorf",
        label = "Sicilian Najdorf",
        fen = "rnbqkb1r/1p2pppp/p2p1n2/8/3NP3/2N5/PPP2PPP/R1BQKB1R w KQkq - 0 6"
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FenImportDialog(
    initialFen: String = ChessBoard.STANDARD_FEN,
    settings: UserSettings = UserSettings(),
    onDismiss: () -> Unit,
    onImportAndReview: (String) -> Unit,
    onPlayFromFen: ((String) -> Unit)? = null
) {
    val clipboard = LocalClipboardManager.current
    var fenText by remember(initialFen) { mutableStateOf(initialFen) }
    val validation = remember(fenText) { ChessBoard.validateAndParseFen(fenText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Import & Review FEN", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("fen_import_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Paste any FEN position to preview, validate, analyze best lines, or play vs AI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(SAMPLE_FEN_PRESETS) { preset ->
                        FilterChip(
                            selected = fenText.trim() == preset.fen,
                            onClick = { fenText = preset.fen },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("sample_fen_${preset.key}")
                        )
                    }
                }

                OutlinedTextField(
                    value = fenText,
                    onValueChange = { fenText = it },
                    label = { Text("FEN String") },
                    trailingIcon = {
                        if (fenText.isNotEmpty()) {
                            IconButton(onClick = { fenText = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear FEN")
                            }
                        }
                    },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("fen_input_field")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let {
                                fenText = it
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("fen_paste_btn")
                    ) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Paste Clipboard")
                    }
                    FilledTonalButton(
                        onClick = { fenText = ChessBoard.STANDARD_FEN },
                        modifier = Modifier.testTag("fen_reset_std_btn")
                    ) {
                        Text("Start FEN")
                    }
                }

                if (!validation.isValid) {
                    Surface(
                        color = CrimsonRed.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("fen_validation_error")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = CrimsonRed, modifier = Modifier.size(18.dp))
                            Text(
                                text = validation.errorMessage ?: "Invalid FEN format.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonRed
                            )
                        }
                    }
                } else if (validation.board != null) {
                    Surface(
                        color = EmeraldPrimary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Valid FEN · ${if (validation.board.sideToMove == PieceColor.WHITE) "White" else "Black"} to move",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldPrimary
                            )
                        }
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        ChessBoardView(
                            board = validation.board,
                            boardTheme = settings.boardTheme,
                            pieceStyle = settings.pieceStyle,
                            flipped = validation.board.sideToMove == PieceColor.BLACK,
                            showCoordinates = false,
                            selectedSquare = null,
                            legalMovesForSelected = emptyList(),
                            lastMoveFrom = null,
                            lastMoveTo = null,
                            interactive = false,
                            boardPattern = settings.boardPattern,
                            modifier = Modifier.width(196.dp).aspectRatio(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onPlayFromFen != null) {
                    FilledTonalButton(
                        onClick = {
                            if (validation.isValid) {
                                onPlayFromFen(validation.normalizedFen)
                            }
                        },
                        enabled = validation.isValid,
                        modifier = Modifier.testTag("confirm_fen_play_btn")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play FEN")
                    }
                }
                Button(
                    onClick = {
                        if (validation.isValid) {
                            onImportAndReview(validation.normalizedFen)
                        }
                    },
                    enabled = validation.isValid,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.testTag("confirm_fen_import_btn")
                ) {
                    Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import & Review")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FenPositionReviewCard(
    review: FenPositionReview?,
    isReviewing: Boolean,
    onRunReview: () -> Unit,
    onPlayCandidateMove: (String) -> Unit,
    onPlayVsAiFromPosition: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth().testTag("fen_position_review_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Position Review & Lines", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = review?.verdict ?: "Evaluate current or imported FEN with top engine continuations",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (review != null) ChampionshipGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = onRunReview,
                    enabled = !isReviewing,
                    modifier = Modifier.testTag("run_fen_position_review_btn")
                ) {
                    Text(if (isReviewing) "Reviewing..." else if (review == null) "Review FEN" else "Refresh")
                }
            }

            if (isReviewing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (review != null) {
                Text(
                    text = review.tacticalSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(color = EmeraldPrimary.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = "Eval ${review.evalScoreText}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = EmeraldPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(color = ElectricBlue.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = review.materialBalanceText,
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = review.kingSafetyText,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Button(
                    onClick = onPlayVsAiFromPosition,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.fillMaxWidth().testTag("play_from_fen_btn")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Play vs AI from This Position")
                }

                if (review.topCandidateLines.isNotEmpty()) {
                    Text("Top 3 Moves — Coach Guide", style = MaterialTheme.typography.labelLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        review.topCandidateLines.forEachIndexed { idx, line ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(10.dp),
                                onClick = { onPlayCandidateMove(line.san) },
                                modifier = Modifier.fillMaxWidth().testTag("fen_candidate_$idx")
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${idx + 1}. ${line.continuationSan.joinToString(" ")}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            color = EmeraldPrimary.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = line.evalScoreText,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = EmeraldPrimary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    if (line.humanGuidance.isNotBlank()) {
                                        Text(
                                            text = line.humanGuidance,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("fen_candidate_guide_$idx")
                                        )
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
