package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.engine.PieceColor
import com.example.chess.engine.TimeControl
import com.example.data.SoundEffect
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

@Composable
fun ChessTimerSheetContent(
    initialTimeControl: TimeControl = TimeControl.PRESETS[4], // 5+0 default
    onPlaySound: (SoundEffect) -> Unit = {},
    onUpdateCurrentMatchTimer: ((TimeControl) -> Unit)? = null,
    onApplyToNewGame: ((TimeControl) -> Unit)? = null,
    onClose: () -> Unit
) {
    var selectedTc by remember {
        mutableStateOf(if (initialTimeControl.isUntimed) TimeControl.PRESETS[4] else initialTimeControl)
    }
    var customMin by remember { mutableIntStateOf((selectedTc.initialSeconds / 60).coerceAtLeast(1)) }
    var customInc by remember { mutableIntStateOf(selectedTc.incrementSeconds) }

    var whiteTimeMs by remember { mutableLongStateOf(selectedTc.initialSeconds * 1000L) }
    var blackTimeMs by remember { mutableLongStateOf(selectedTc.initialSeconds * 1000L) }
    var activeSide by remember { mutableStateOf<PieceColor?>(null) } // null = ready / not started
    var isPaused by remember { mutableStateOf(false) }
    var whiteMoves by remember { mutableIntStateOf(0) }
    var blackMoves by remember { mutableIntStateOf(0) }
    var flaggedSide by remember { mutableStateOf<PieceColor?>(null) }
    var whiteOnBottom by remember { mutableStateOf(true) }

    fun resetClocks(tc: TimeControl) {
        selectedTc = tc
        customMin = (tc.initialSeconds / 60).coerceAtLeast(1)
        customInc = tc.incrementSeconds
        whiteTimeMs = tc.initialSeconds * 1000L
        blackTimeMs = tc.initialSeconds * 1000L
        activeSide = null
        isPaused = false
        whiteMoves = 0
        blackMoves = 0
        flaggedSide = null
    }

    LaunchedEffect(activeSide, isPaused, flaggedSide) {
        if (activeSide == null || isPaused || flaggedSide != null) return@LaunchedEffect
        var lastMs = System.currentTimeMillis()
        while (true) {
            delay(100L)
            val now = System.currentTimeMillis()
            val dt = (now - lastMs).coerceIn(0L, 500L)
            lastMs = now
            if (activeSide == PieceColor.WHITE) {
                val next = (whiteTimeMs - dt).coerceAtLeast(0L)
                whiteTimeMs = next
                if (next == 0L) {
                    flaggedSide = PieceColor.WHITE
                    onPlaySound(SoundEffect.GAME_END)
                    break
                }
            } else if (activeSide == PieceColor.BLACK) {
                val next = (blackTimeMs - dt).coerceAtLeast(0L)
                blackTimeMs = next
                if (next == 0L) {
                    flaggedSide = PieceColor.BLACK
                    onPlaySound(SoundEffect.GAME_END)
                    break
                }
            }
        }
    }

    fun tapSidePad(side: PieceColor) {
        if (flaggedSide != null) return
        if (activeSide == null) {
            // Tapping your clock starts the opponent's clock
            activeSide = side.opposite()
            isPaused = false
            onPlaySound(SoundEffect.MOVE)
            return
        }
        if (isPaused) {
            isPaused = false
            onPlaySound(SoundEffect.MOVE)
            return
        }
        if (activeSide == side) {
            val incMs = selectedTc.incrementSeconds * 1000L
            if (side == PieceColor.WHITE) {
                whiteTimeMs += incMs
                whiteMoves++
            } else {
                blackTimeMs += incMs
                blackMoves++
            }
            activeSide = side.opposite()
            onPlaySound(SoundEffect.MOVE)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .testTag("otb_chess_timer_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Timer, contentDescription = null, tint = EmeraldPrimary)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Over-the-Board Chess Clock", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${selectedTc.label} · ${selectedTc.category.displayName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldPrimary
                    )
                }
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close Timer")
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(TimeControl.PRESETS.take(7)) { tc ->
                FilterChip(
                    selected = selectedTc.label == tc.label,
                    onClick = { resetClocks(tc) },
                    label = { Text(tc.label) },
                    modifier = Modifier.testTag("otb_preset_${tc.label}")
                )
            }
        }

        // Quick custom minutes & increment adjusters
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val m = (customMin - 1).coerceIn(1, 120)
                            resetClocks(TimeControl.custom(m, 0, customInc))
                        },
                        modifier = Modifier.size(34.dp).testTag("otb_min_minus")
                    ) { Icon(Icons.Filled.Remove, contentDescription = "Decrease Minutes", modifier = Modifier.size(16.dp)) }
                    Text("${customMin}m", style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily))
                    IconButton(
                        onClick = {
                            val m = (customMin + 1).coerceIn(1, 120)
                            resetClocks(TimeControl.custom(m, 0, customInc))
                        },
                        modifier = Modifier.size(34.dp).testTag("otb_min_plus")
                    ) { Icon(Icons.Filled.Add, contentDescription = "Increase Minutes", modifier = Modifier.size(16.dp)) }
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val inc = (customInc - 1).coerceIn(0, 60)
                            resetClocks(TimeControl.custom(customMin, 0, inc))
                        },
                        modifier = Modifier.size(34.dp).testTag("otb_inc_minus")
                    ) { Icon(Icons.Filled.Remove, contentDescription = "Decrease Increment", modifier = Modifier.size(16.dp)) }
                    Text("+${customInc}s", style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily))
                    IconButton(
                        onClick = {
                            val inc = (customInc + 1).coerceIn(0, 60)
                            resetClocks(TimeControl.custom(customMin, 0, inc))
                        },
                        modifier = Modifier.size(34.dp).testTag("otb_inc_plus")
                    ) { Icon(Icons.Filled.Add, contentDescription = "Increase Increment", modifier = Modifier.size(16.dp)) }
                }
            }
        }

        val topSide = if (whiteOnBottom) PieceColor.BLACK else PieceColor.WHITE
        val bottomSide = if (whiteOnBottom) PieceColor.WHITE else PieceColor.BLACK

        ClockPlayerPad(
            side = topSide,
            timeMs = if (topSide == PieceColor.WHITE) whiteTimeMs else blackTimeMs,
            moves = if (topSide == PieceColor.WHITE) whiteMoves else blackMoves,
            isActive = activeSide == topSide && !isPaused && flaggedSide == null,
            isFlagged = flaggedSide == topSide,
            onTap = { tapSidePad(topSide) },
            modifier = Modifier.testTag("otb_pad_${topSide.name.lowercase()}")
        )

        // Middle Control Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = {
                    if (activeSide != null && flaggedSide == null) isPaused = !isPaused
                },
                enabled = activeSide != null && flaggedSide == null,
                modifier = Modifier.weight(1f).testTag("otb_pause_resume_btn")
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(if (isPaused) "Resume" else "Pause")
            }
            FilledTonalButton(
                onClick = { resetClocks(selectedTc) },
                modifier = Modifier.weight(1f).testTag("otb_reset_btn")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset")
            }
            IconButton(
                onClick = { whiteOnBottom = !whiteOnBottom },
                modifier = Modifier.testTag("otb_swap_sides_btn")
            ) {
                Icon(Icons.Filled.SwapVert, contentDescription = "Swap White and Black Clock Sides")
            }
        }

        ClockPlayerPad(
            side = bottomSide,
            timeMs = if (bottomSide == PieceColor.WHITE) whiteTimeMs else blackTimeMs,
            moves = if (bottomSide == PieceColor.WHITE) whiteMoves else blackMoves,
            isActive = activeSide == bottomSide && !isPaused && flaggedSide == null,
            isFlagged = flaggedSide == bottomSide,
            onTap = { tapSidePad(bottomSide) },
            modifier = Modifier.testTag("otb_pad_${bottomSide.name.lowercase()}")
        )

        if (onUpdateCurrentMatchTimer != null) {
            FilledTonalButton(
                onClick = {
                    onUpdateCurrentMatchTimer(selectedTc)
                    onClose()
                },
                modifier = Modifier.fillMaxWidth().testTag("otb_update_active_timer_btn")
            ) {
                Text("Update Current Match Clock (${selectedTc.label})")
            }
        }

        if (onApplyToNewGame != null) {
            Button(
                onClick = {
                    onApplyToNewGame(selectedTc)
                    onClose()
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier.fillMaxWidth().testTag("otb_start_match_with_timer_btn")
            ) {
                Text("Use ${selectedTc.label} for Match")
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun ClockPlayerPad(
    side: PieceColor,
    timeMs: Long,
    moves: Int,
    isActive: Boolean,
    isFlagged: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        isFlagged -> CrimsonRed
        isActive && timeMs < 20_000L -> Color(0xFFD97706)
        isActive -> EmeraldPrimary
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = if (isActive || isFlagged) Color.White else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .clickable(onClick = onTap)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.Center),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (side == PieceColor.WHITE) "WHITE" else "BLACK",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = fgColor
                )
                Text(
                    text = when {
                        isFlagged -> "Flag Fallen · Out of Time"
                        isActive -> "Tap when move finished"
                        else -> "Moves: $moves"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = fgColor.copy(alpha = 0.85f)
                )
            }
            Text(
                text = CountryFlag.formatClockMs(timeMs),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = fgColor
            )
        }
    }
}
