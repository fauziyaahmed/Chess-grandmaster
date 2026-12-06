package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chess.coach.CoachQueryType
import com.example.chess.engine.ChessBoard
import com.example.chess.engine.GameResult
import com.example.chess.engine.GameVariant
import com.example.chess.engine.MoveClassification
import com.example.chess.engine.Piece
import com.example.chess.engine.PieceColor
import com.example.chess.engine.TimeControl
import com.example.data.RatingCalculator
import com.example.data.preferences.UserSettings
import com.example.ui.components.BlindChessPanel
import com.example.ui.components.ChessBoardView
import com.example.ui.components.ChessNotationSection
import com.example.ui.components.ChessPieceIcon
import com.example.ui.components.CoachDavidOptionToggle
import com.example.ui.components.ConditionalMoveSheet
import com.example.ui.components.CountryFlag
import com.example.ui.components.EvaluationBar
import com.example.ui.components.FenImportDialog
import com.example.ui.components.InteractiveMoveHistoryCard
import com.example.ui.components.LogicalEvalFlowGraph
import com.example.ui.components.OpeningExplorerCard
import com.example.ui.components.PromotionPickerDialog
import com.example.ui.components.TimeControlPickerSection
import com.example.ui.theme.BestGreen
import com.example.ui.theme.BlunderRed
import com.example.ui.theme.BrilliantCyan
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ExcellentGreen
import com.example.ui.theme.GoodNeutral
import com.example.ui.theme.InaccuracyYellow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MistakeOrange
import com.example.ui.viewmodel.ActiveGameState
import com.example.ui.viewmodel.GameSetupConfig
import com.example.ui.viewmodel.GameViewModel
import com.example.ui.viewmodel.PlayOpponentMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayScreen(
    gameViewModel: GameViewModel,
    settings: UserSettings,
    onAnalyzeMatch: (Long) -> Unit,
    onOpenHistory: () -> Unit = {},
    onOpenThemeStudio: () -> Unit = {},
    onOpenBluetoothLobby: () -> Unit = {},
    onToggleCoachVoice: (Boolean) -> Unit = {},
    onToggleSound: (Boolean) -> Unit = {},
    onToggleVibration: (Boolean) -> Unit = {},
    onSaveTimeControlPreference: (Boolean, String, Int, Int, Int) -> Unit = { _, _, _, _, _ -> },
    onSetCoachDavidDefault: (Boolean) -> Unit = {},
    playerRapidRating: Int = 1200,
    playerProfile: com.example.data.local.PlayerProfileEntity? = null,
    onAdjustUserRating: (String, Int) -> Unit = { _, _ -> },
    onRenamePlayer: (String) -> Unit = {},
    onOpenTimerSheet: () -> Unit = {},
    onToggleNotationBar: (Boolean) -> Unit = {},
    onToggleShowCoordinates: (Boolean) -> Unit = {},
    onToggleCoordinateFormat: (Boolean) -> Unit = {},
    onSelectNotationDisplayMode: ((String) -> Unit)? = null,
    onImportAndReviewFen: (String) -> Unit = {},
    onOpenOnlineLobby: () -> Unit = {}
) {
    val state by gameViewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showSetupSheet by remember { mutableStateOf(false) }
    var showFenImportDialog by remember { mutableStateOf(false) }
    var showChatSheet by remember { mutableStateOf(false) }
    var showResignConfirm by remember { mutableStateOf(false) }
    var showConditionalSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showQuickSkillDialog by remember { mutableStateOf(false) }
    var showQuickRatingDialog by remember { mutableStateOf(false) }

    val activeFormatKey = if (state.config.variant == GameVariant.FISCHER960) {
        "FISCHER960"
    } else {
        state.config.timeControl.category.name
    }
    val activeUserRating = remember(playerRapidRating, playerProfile, activeFormatKey) {
        when {
            playerProfile == null -> playerRapidRating
            activeFormatKey == "BULLET" -> playerProfile.bulletRating
            activeFormatKey == "BLITZ" -> playerProfile.blitzRating
            activeFormatKey == "RAPID" -> playerProfile.rapidRating
            activeFormatKey == "CLASSICAL" -> playerProfile.classicalRating
            else -> playerProfile.fischerRating
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(
        settings.soundEnabled,
        settings.soundVolume,
        settings.soundPack,
        settings.autoPromoteQueen,
        settings.coachVoiceEnabled,
        settings.vibrationEnabled,
        settings.backgroundNotificationsEnabled,
        settings.confirmMoveBeforeSending
    ) {
        gameViewModel.syncPreferences(
            sound = settings.soundEnabled,
            autoQueen = settings.autoPromoteQueen,
            voiceEnabled = settings.coachVoiceEnabled,
            volume = settings.soundVolume,
            pack = settings.soundPack,
            vibration = settings.vibrationEnabled,
            notificationsEnabled = settings.backgroundNotificationsEnabled,
            confirmMove = settings.confirmMoveBeforeSending
        )
    }

    val displayedBoard = state.displayedBoard
    val materialInfo = remember(displayedBoard) { displayedBoard.materialStats() }

    val topSideColor = if (state.flipped) PieceColor.WHITE else PieceColor.BLACK
    val bottomSideColor = if (state.flipped) PieceColor.BLACK else PieceColor.WHITE
    val topIsHuman = state.playerSide == topSideColor
    val bottomIsHuman = state.playerSide == bottomSideColor || state.config.opponentMode == PlayOpponentMode.PASS_AND_PLAY

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1.1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PlayerBannerRow(
                        name = if (state.flipped) state.whiteName else state.blackName,
                        sideLabel = if (state.flipped) "White" else "Black",
                        isHumanPlayer = topIsHuman,
                        rating = if (state.flipped) state.whiteRating else state.blackRating,
                        timeMs = if (state.flipped) state.whiteTimeMs else state.blackTimeMs,
                        isUntimed = state.config.timeControl.isUntimed,
                        isClockPaused = state.isClockPaused,
                        isActiveTurn = state.result == GameResult.IN_PROGRESS && !state.isReviewingHistory &&
                            displayedBoard.sideToMove == topSideColor,
                        capturedPieces = if (state.flipped) materialInfo.capturedByWhite else materialInfo.capturedByBlack,
                        pieceColor = if (state.flipped) PieceColor.BLACK else PieceColor.WHITE,
                        materialAdv = if (state.flipped) materialInfo.whiteAdvantage else -materialInfo.whiteAdvantage,
                        settings = settings,
                        onEditName = if (topIsHuman) ({ showRenameDialog = true }) else null,
                        modifier = Modifier.testTag("player_banner_top")
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth(settings.boardScale).height(IntrinsicSize.Min)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.isLiveAnalysisEnabled) {
                                EvaluationBar(
                                    centipawnsWhite = state.liveEval?.centipawnsWhite ?: 0,
                                    mateIn = state.liveEval?.mateIn,
                                    flipped = state.flipped,
                                    modifier = Modifier.width(14.dp).fillMaxHeight().testTag("play_live_eval_bar")
                                )
                            }
                            ChessBoardView(
                                board = displayedBoard,
                                boardTheme = settings.boardTheme,
                                pieceStyle = settings.pieceStyle,
                                flipped = state.flipped,
                                showCoordinates = settings.showCoordinates,
                                selectedSquare = if (state.isReviewingHistory) null else state.selectedSquare,
                                legalMovesForSelected = if (state.isReviewingHistory || !settings.highlightLegalMoves) emptyList() else state.legalMovesForSelected,
                                lastMoveFrom = if (settings.showLastMoveHighlight) state.displayedLastMoveFrom else null,
                                lastMoveTo = if (settings.showLastMoveHighlight) state.displayedLastMoveTo else null,
                                bestMoveFrom = if (!state.isReviewingHistory && state.showCoachArrow) state.coachArrowFrom else null,
                                bestMoveTo = if (!state.isReviewingHistory && state.showCoachArrow) state.coachArrowTo else null,
                                castleGuides = if (state.isReviewingHistory) emptyList() else state.castleGuides,
                                boardPattern = settings.boardPattern,
                                interactive = state.result == GameResult.IN_PROGRESS && !state.isClockPaused,
                                hidePiecesForBlindfold = state.blindfoldHidePieces,
                                onSquareTapped = gameViewModel::onSquareTapped,
                                onPieceDraggedMove = gameViewModel::movePiece,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (state.result == GameResult.IN_PROGRESS && state.isClockPaused) {
                            BoardPauseOverlay(
                                state = state,
                                onResume = gameViewModel::toggleClockPaused,
                                onSave = gameViewModel::saveGameToHistoryNow,
                                onRestart = { gameViewModel.startNewGame(state.config) },
                                onResign = { showResignConfirm = true },
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    PlayerBannerRow(
                        name = if (state.flipped) state.blackName else state.whiteName,
                        sideLabel = if (state.flipped) "Black" else "White",
                        isHumanPlayer = bottomIsHuman,
                        rating = if (state.flipped) state.blackRating else state.whiteRating,
                        timeMs = if (state.flipped) state.blackTimeMs else state.whiteTimeMs,
                        isUntimed = state.config.timeControl.isUntimed,
                        isClockPaused = state.isClockPaused,
                        isActiveTurn = state.result == GameResult.IN_PROGRESS && !state.isReviewingHistory &&
                            displayedBoard.sideToMove == bottomSideColor,
                        capturedPieces = if (state.flipped) materialInfo.capturedByBlack else materialInfo.capturedByWhite,
                        pieceColor = if (state.flipped) PieceColor.WHITE else PieceColor.BLACK,
                        materialAdv = if (state.flipped) -materialInfo.whiteAdvantage else materialInfo.whiteAdvantage,
                        settings = settings,
                        onEditName = if (bottomIsHuman) ({ showRenameDialog = true }) else null,
                        modifier = Modifier.testTag("player_banner_bottom")
                    )
                    Spacer(Modifier.height(6.dp))
                    GameControlsBar(
                        state = state,
                        onResign = { showResignConfirm = true },
                        onDraw = gameViewModel::offerDraw,
                        onTogglePause = gameViewModel::toggleClockPaused,
                        onTakeback = gameViewModel::requestTakeback,
                        onConditional = { showConditionalSheet = true },
                        onToggleAnalysis = gameViewModel::toggleLiveAnalysis,
                        onToggleExplorer = gameViewModel::toggleOpeningExplorer,
                        onFlip = gameViewModel::flipBoard,
                        onChat = { showChatSheet = true },
                        onSaveNow = gameViewModel::saveGameToHistoryNow,
                        onRematch = { gameViewModel.startNewGame(state.config) }
                    )
                    state.pendingConfirmMove?.let { pending ->
                        if (state.result == GameResult.IN_PROGRESS) {
                            Spacer(Modifier.height(6.dp))
                            PendingMoveConfirmBar(
                                moveSan = remember(state.board, pending) { state.board.toSan(pending) },
                                onConfirm = gameViewModel::confirmPendingMove,
                                onCancel = gameViewModel::cancelPendingMove
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(0.9f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GameHeaderBar(
                        state = state,
                        onOpenSetup = { showSetupSheet = true },
                        onToggleCoach = gameViewModel::toggleCoachDavid,
                        onToggleBlind = gameViewModel::toggleBlindMode,
                        onOpenHistory = onOpenHistory,
                        onOpenThemeStudio = onOpenThemeStudio
                    )
                    MatchInfoPillsBar(
                        state = state,
                        activeFormatKey = activeFormatKey,
                        userFormatRating = activeUserRating,
                        soundEnabled = settings.soundEnabled,
                        vibrationEnabled = settings.vibrationEnabled,
                        onToggleSound = { onToggleSound(!settings.soundEnabled) },
                        onToggleVibration = { onToggleVibration(!settings.vibrationEnabled) },
                        onOpenSkillDialog = { showQuickSkillDialog = true },
                        onOpenUserRatingDialog = { showQuickRatingDialog = true },
                        onOpenFenDialog = { showFenImportDialog = true },
                        onToggleCastleGuide = gameViewModel::toggleCastleGuide,
                        onOpenBluetoothLobby = onOpenBluetoothLobby,
                        onOpenOnlineLobby = onOpenOnlineLobby,
                        onRespondDrawOffer = gameViewModel::respondToDrawOffer,
                        onOpenConditional = { showConditionalSheet = true }
                    )
                    if (state.result == GameResult.IN_PROGRESS) {
                        TimerControlsBar(
                            state = state,
                            onTogglePause = gameViewModel::toggleClockPaused,
                            onAddBonus15s = { gameViewModel.addBonusClockSeconds(15L) },
                            onOpenOtbClock = onOpenTimerSheet
                        )
                    }
                    AnimatedVisibility(visible = state.config.isBlindMode) {
                        BlindChessPanel(
                            board = displayedBoard,
                            playerSide = state.playerSide,
                            selectedSquare = state.selectedSquare,
                            lastSpokenAnnouncement = state.blindAnnouncement,
                            hidePiecesForBlindfold = state.blindfoldHidePieces,
                            speechRate = state.blindSpeechRate,
                            isInteractiveTurn = state.result == GameResult.IN_PROGRESS && !state.isReviewingHistory &&
                                (state.playerSide == null || displayedBoard.sideToMove == state.playerSide),
                            onToggleHidePieces = gameViewModel::toggleBlindfoldHidePieces,
                            onChangeSpeechRate = gameViewModel::setBlindSpeechRate,
                            onSpeakBoard = gameViewModel::speakBoardSummary,
                            onSpeakLastMove = gameViewModel::speakLastMoveBlind,
                            onSpeakLegalMoves = gameViewModel::speakLegalMovesBlind,
                            onSpeakHint = gameViewModel::speakBlindHint,
                            onSelectPieceSquare = gameViewModel::onSquareTapped,
                            onExecuteBlindMove = gameViewModel::executeBlindMove,
                            onSubmitSpokenOrTypedMove = gameViewModel::submitSpokenOrTypedMove
                        )
                    }
                    ChessNotationSection(
                        showNotationBar = settings.showNotationBar,
                        showCoordinates = settings.showCoordinates,
                        useCoordinateNotation = settings.useCoordinateNotation,
                        onToggleNotationBar = onToggleNotationBar,
                        onToggleShowCoordinates = onToggleShowCoordinates,
                        onToggleCoordinateNotation = onToggleCoordinateFormat,
                        onSubmitNotationMove = gameViewModel::submitNotationMove,
                        isMoveInputEnabled = state.result == GameResult.IN_PROGRESS &&
                            !state.isClockPaused &&
                            !state.isReviewingHistory &&
                            state.config.opponentMode != PlayOpponentMode.SPECTATOR &&
                            (state.playerSide == null || displayedBoard.sideToMove == state.playerSide),
                        notationDisplayMode = settings.notationDisplayMode,
                        onSelectNotationDisplayMode = onSelectNotationDisplayMode
                    )
                    InteractiveMoveHistoryCard(
                        sanMoves = state.sanHistory,
                        displayedPly = state.displayedPly,
                        onJumpToPly = gameViewModel::jumpToMovePly,
                        startingSide = state.boardHistory.firstOrNull()?.sideToMove ?: PieceColor.WHITE,
                        uciMoves = state.moveUciHistory,
                        useCoordinateNotation = settings.useCoordinateNotation,
                        notationDisplayMode = settings.notationDisplayMode
                    )
                    AnimatedVisibility(visible = state.isLiveAnalysisEnabled) {
                        LivePlayAnalysisCard(
                            state = state,
                            onSelectPly = gameViewModel::jumpToMovePly
                        )
                    }
                    AnimatedVisibility(visible = state.showOpeningExplorer) {
                        OpeningExplorerCard(
                            explorer = state.openingExplorerPosition,
                            onPlayMove = gameViewModel::playExplorerMoveInGame
                        )
                    }
                    AnimatedVisibility(visible = state.config.coachDavidEnabled) {
                        CoachDavidPanelCard(
                            state = state,
                            voiceEnabled = settings.coachVoiceEnabled,
                            onToggleVoice = { onToggleCoachVoice(!settings.coachVoiceEnabled) },
                            onSpeakVoice = {
                                if (state.isVoiceSpeaking) gameViewModel.stopCoachVoice()
                                else gameViewModel.speakCurrentCoachMessage()
                            },
                            onUndoMistake = gameViewModel::undoMistakeAndRetry,
                            onPlayBestMove = { gameViewModel.playCoachBestMove() },
                            onQuery = gameViewModel::askCoachDavid,
                            onHideArrow = gameViewModel::hideCoachArrow,
                            onDisableCoach = gameViewModel::toggleCoachDavid
                        )
                    }
                    if (state.result != GameResult.IN_PROGRESS) {
                        PostGameCard(
                            state = state,
                            onRematch = { gameViewModel.startNewGame(state.config) },
                            onAnalyze = { state.savedMatchId?.let(onAnalyzeMatch) },
                            onToggleFavourite = gameViewModel::toggleCurrentMatchFavourite,
                            onOpenHistory = onOpenHistory,
                            onSharePgn = { shareText(context, buildQuickPgn(state)) }
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GameHeaderBar(
                    state = state,
                    onOpenSetup = { showSetupSheet = true },
                    onToggleCoach = gameViewModel::toggleCoachDavid,
                    onToggleBlind = gameViewModel::toggleBlindMode,
                    onOpenHistory = onOpenHistory,
                    onOpenThemeStudio = onOpenThemeStudio
                )

                MatchInfoPillsBar(
                    state = state,
                    activeFormatKey = activeFormatKey,
                    userFormatRating = activeUserRating,
                    soundEnabled = settings.soundEnabled,
                    vibrationEnabled = settings.vibrationEnabled,
                    onToggleSound = { onToggleSound(!settings.soundEnabled) },
                    onToggleVibration = { onToggleVibration(!settings.vibrationEnabled) },
                    onOpenSkillDialog = { showQuickSkillDialog = true },
                    onOpenUserRatingDialog = { showQuickRatingDialog = true },
                    onOpenFenDialog = { showFenImportDialog = true },
                    onToggleCastleGuide = gameViewModel::toggleCastleGuide,
                    onOpenBluetoothLobby = onOpenBluetoothLobby,
                    onOpenOnlineLobby = onOpenOnlineLobby,
                    onRespondDrawOffer = gameViewModel::respondToDrawOffer,
                    onOpenConditional = { showConditionalSheet = true }
                )

                if (state.result == GameResult.IN_PROGRESS) {
                    TimerControlsBar(
                        state = state,
                        onTogglePause = gameViewModel::toggleClockPaused,
                        onAddBonus15s = { gameViewModel.addBonusClockSeconds(15L) },
                        onOpenOtbClock = onOpenTimerSheet
                    )
                }

                if (state.isAiThinking) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
                }

                PlayerBannerRow(
                    name = if (state.flipped) state.whiteName else state.blackName,
                    sideLabel = if (state.flipped) "White" else "Black",
                    isHumanPlayer = topIsHuman,
                    rating = if (state.flipped) state.whiteRating else state.blackRating,
                    timeMs = if (state.flipped) state.whiteTimeMs else state.blackTimeMs,
                    isUntimed = state.config.timeControl.isUntimed,
                    isClockPaused = state.isClockPaused,
                    isActiveTurn = state.result == GameResult.IN_PROGRESS && !state.isReviewingHistory &&
                        displayedBoard.sideToMove == topSideColor,
                    capturedPieces = if (state.flipped) materialInfo.capturedByWhite else materialInfo.capturedByBlack,
                    pieceColor = if (state.flipped) PieceColor.BLACK else PieceColor.WHITE,
                    materialAdv = if (state.flipped) materialInfo.whiteAdvantage else -materialInfo.whiteAdvantage,
                    settings = settings,
                    onEditName = if (topIsHuman) ({ showRenameDialog = true }) else null,
                    modifier = Modifier.testTag("player_banner_top")
                )

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(settings.boardScale)
                            .widthIn(max = 532.dp)
                            .height(IntrinsicSize.Min)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.isLiveAnalysisEnabled) {
                                EvaluationBar(
                                    centipawnsWhite = state.liveEval?.centipawnsWhite ?: 0,
                                    mateIn = state.liveEval?.mateIn,
                                    flipped = state.flipped,
                                    modifier = Modifier.width(12.dp).fillMaxHeight().testTag("play_live_eval_bar")
                                )
                            }
                            ChessBoardView(
                                board = displayedBoard,
                                boardTheme = settings.boardTheme,
                                pieceStyle = settings.pieceStyle,
                                flipped = state.flipped,
                                showCoordinates = settings.showCoordinates,
                                selectedSquare = if (state.isReviewingHistory) null else state.selectedSquare,
                                legalMovesForSelected = if (state.isReviewingHistory || !settings.highlightLegalMoves) emptyList() else state.legalMovesForSelected,
                                lastMoveFrom = if (settings.showLastMoveHighlight) state.displayedLastMoveFrom else null,
                                lastMoveTo = if (settings.showLastMoveHighlight) state.displayedLastMoveTo else null,
                                bestMoveFrom = if (!state.isReviewingHistory && state.showCoachArrow) state.coachArrowFrom else null,
                                bestMoveTo = if (!state.isReviewingHistory && state.showCoachArrow) state.coachArrowTo else null,
                                castleGuides = if (state.isReviewingHistory) emptyList() else state.castleGuides,
                                boardPattern = settings.boardPattern,
                                interactive = state.result == GameResult.IN_PROGRESS && !state.isClockPaused,
                                hidePiecesForBlindfold = state.blindfoldHidePieces,
                                onSquareTapped = gameViewModel::onSquareTapped,
                                onPieceDraggedMove = gameViewModel::movePiece,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (state.result == GameResult.IN_PROGRESS && state.isClockPaused) {
                            BoardPauseOverlay(
                                state = state,
                                onResume = gameViewModel::toggleClockPaused,
                                onSave = gameViewModel::saveGameToHistoryNow,
                                onRestart = { gameViewModel.startNewGame(state.config) },
                                onResign = { showResignConfirm = true },
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    }
                }

                PlayerBannerRow(
                    name = if (state.flipped) state.blackName else state.whiteName,
                    sideLabel = if (state.flipped) "Black" else "White",
                    isHumanPlayer = bottomIsHuman,
                    rating = if (state.flipped) state.blackRating else state.whiteRating,
                    timeMs = if (state.flipped) state.blackTimeMs else state.whiteTimeMs,
                    isUntimed = state.config.timeControl.isUntimed,
                    isClockPaused = state.isClockPaused,
                    isActiveTurn = state.result == GameResult.IN_PROGRESS && !state.isReviewingHistory &&
                        displayedBoard.sideToMove == bottomSideColor,
                    capturedPieces = if (state.flipped) materialInfo.capturedByBlack else materialInfo.capturedByWhite,
                    pieceColor = if (state.flipped) PieceColor.WHITE else PieceColor.BLACK,
                    materialAdv = if (state.flipped) -materialInfo.whiteAdvantage else materialInfo.whiteAdvantage,
                    settings = settings,
                    onEditName = if (bottomIsHuman) ({ showRenameDialog = true }) else null,
                    modifier = Modifier.testTag("player_banner_bottom")
                )

                GameControlsBar(
                    state = state,
                    onResign = { showResignConfirm = true },
                    onDraw = gameViewModel::offerDraw,
                    onTogglePause = gameViewModel::toggleClockPaused,
                    onTakeback = gameViewModel::requestTakeback,
                    onConditional = { showConditionalSheet = true },
                    onToggleAnalysis = gameViewModel::toggleLiveAnalysis,
                    onToggleExplorer = gameViewModel::toggleOpeningExplorer,
                    onFlip = gameViewModel::flipBoard,
                    onChat = { showChatSheet = true },
                    onSaveNow = gameViewModel::saveGameToHistoryNow,
                    onRematch = { gameViewModel.startNewGame(state.config) }
                )

                state.pendingConfirmMove?.let { pending ->
                    if (state.result == GameResult.IN_PROGRESS) {
                        PendingMoveConfirmBar(
                            moveSan = remember(state.board, pending) { state.board.toSan(pending) },
                            onConfirm = gameViewModel::confirmPendingMove,
                            onCancel = gameViewModel::cancelPendingMove
                        )
                    }
                }

                if (state.statusMessage.isNotBlank()) {
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.labelLarge,
                        color = ChampionshipGold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                AnimatedVisibility(visible = state.config.isBlindMode) {
                    BlindChessPanel(
                        board = displayedBoard,
                        playerSide = state.playerSide,
                        selectedSquare = state.selectedSquare,
                        lastSpokenAnnouncement = state.blindAnnouncement,
                        hidePiecesForBlindfold = state.blindfoldHidePieces,
                        speechRate = state.blindSpeechRate,
                        isInteractiveTurn = state.result == GameResult.IN_PROGRESS && !state.isReviewingHistory &&
                            (state.playerSide == null || displayedBoard.sideToMove == state.playerSide),
                        onToggleHidePieces = gameViewModel::toggleBlindfoldHidePieces,
                        onChangeSpeechRate = gameViewModel::setBlindSpeechRate,
                        onSpeakBoard = gameViewModel::speakBoardSummary,
                        onSpeakLastMove = gameViewModel::speakLastMoveBlind,
                        onSpeakLegalMoves = gameViewModel::speakLegalMovesBlind,
                        onSpeakHint = gameViewModel::speakBlindHint,
                        onSelectPieceSquare = gameViewModel::onSquareTapped,
                        onExecuteBlindMove = gameViewModel::executeBlindMove,
                        onSubmitSpokenOrTypedMove = gameViewModel::submitSpokenOrTypedMove
                    )
                }

                ChessNotationSection(
                    showNotationBar = settings.showNotationBar,
                    showCoordinates = settings.showCoordinates,
                    useCoordinateNotation = settings.useCoordinateNotation,
                    onToggleNotationBar = onToggleNotationBar,
                    onToggleShowCoordinates = onToggleShowCoordinates,
                    onToggleCoordinateNotation = onToggleCoordinateFormat,
                    onSubmitNotationMove = gameViewModel::submitNotationMove,
                    isMoveInputEnabled = state.result == GameResult.IN_PROGRESS &&
                        !state.isClockPaused &&
                        !state.isReviewingHistory &&
                        state.config.opponentMode != PlayOpponentMode.SPECTATOR &&
                        (state.playerSide == null || displayedBoard.sideToMove == state.playerSide),
                    notationDisplayMode = settings.notationDisplayMode,
                    onSelectNotationDisplayMode = onSelectNotationDisplayMode
                )

                InteractiveMoveHistoryCard(
                    sanMoves = state.sanHistory,
                    displayedPly = state.displayedPly,
                    onJumpToPly = gameViewModel::jumpToMovePly,
                    startingSide = state.boardHistory.firstOrNull()?.sideToMove ?: PieceColor.WHITE,
                    uciMoves = state.moveUciHistory,
                    useCoordinateNotation = settings.useCoordinateNotation,
                    notationDisplayMode = settings.notationDisplayMode
                )

                AnimatedVisibility(visible = state.isLiveAnalysisEnabled) {
                    LivePlayAnalysisCard(
                        state = state,
                        onSelectPly = gameViewModel::jumpToMovePly
                    )
                }

                AnimatedVisibility(visible = state.showOpeningExplorer) {
                    OpeningExplorerCard(
                        explorer = state.openingExplorerPosition,
                        onPlayMove = gameViewModel::playExplorerMoveInGame
                    )
                }

                AnimatedVisibility(visible = state.config.coachDavidEnabled) {
                    CoachDavidPanelCard(
                        state = state,
                        voiceEnabled = settings.coachVoiceEnabled,
                        onToggleVoice = { onToggleCoachVoice(!settings.coachVoiceEnabled) },
                        onSpeakVoice = {
                            if (state.isVoiceSpeaking) gameViewModel.stopCoachVoice()
                            else gameViewModel.speakCurrentCoachMessage()
                        },
                        onUndoMistake = gameViewModel::undoMistakeAndRetry,
                        onPlayBestMove = { gameViewModel.playCoachBestMove() },
                        onQuery = gameViewModel::askCoachDavid,
                        onHideArrow = gameViewModel::hideCoachArrow,
                        onDisableCoach = gameViewModel::toggleCoachDavid
                    )
                }

                if (state.result != GameResult.IN_PROGRESS) {
                    PostGameCard(
                        state = state,
                        onRematch = { gameViewModel.startNewGame(state.config) },
                        onAnalyze = { state.savedMatchId?.let(onAnalyzeMatch) },
                        onToggleFavourite = gameViewModel::toggleCurrentMatchFavourite,
                        onOpenHistory = onOpenHistory,
                        onSharePgn = { shareText(context, buildQuickPgn(state)) }
                    )
                }
            }
        }
    }

    if (state.pendingPromotion != null) {
        PromotionPickerDialog(
            color = state.board.sideToMove,
            pieceStyle = settings.pieceStyle,
            onSelect = gameViewModel::confirmPromotion,
            onDismiss = gameViewModel::cancelPromotion
        )
    }

    if (showResignConfirm) {
        val stakes = state.preMatchStakes
        val oppName = if (state.playerSide == PieceColor.BLACK) state.whiteName else state.blackName
        AlertDialog(
            onDismissRequest = { showResignConfirm = false },
            title = { Text("Resign Match?") },
            text = {
                Text(
                    if (stakes != null) {
                        "Resigning awards the victory to $oppName, applies rated Elo change (${stakes.lossDelta}), and saves the match to History."
                    } else {
                        "Resigning awards the victory to $oppName and saves the match to your History."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResignConfirm = false
                        gameViewModel.resign()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed),
                    modifier = Modifier.testTag("confirm_resign_btn")
                ) { Text("Resign") }
            },
            dismissButton = {
                TextButton(onClick = { showResignConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showQuickSkillDialog) {
        QuickSkillDialog(
            currentLevel = state.config.aiSkillLevel,
            currentElo = state.config.customOpponentRating ?: RatingCalculator.eloForSkillLevel(state.config.aiSkillLevel),
            onSelectSkill = { lvl, elo ->
                gameViewModel.setAiSkillLevel(lvl, elo)
                showQuickSkillDialog = false
            },
            onDismiss = { showQuickSkillDialog = false }
        )
    }

    if (showQuickRatingDialog) {
        QuickUserRatingDialog(
            formatKey = activeFormatKey,
            currentRating = activeUserRating,
            onAdjustRating = { delta -> onAdjustUserRating(activeFormatKey, delta) },
            onDismiss = { showQuickRatingDialog = false }
        )
    }

    if (showSetupSheet) {
        ModalBottomSheet(onDismissRequest = { showSetupSheet = false }) {
            NewGameSetupSheet(
                currentConfig = state.config,
                activeStartFen = state.startFen,
                playerRating = activeUserRating,
                settings = settings,
                onStart = { cfg ->
                    showSetupSheet = false
                    onSetCoachDavidDefault(cfg.coachDavidEnabled)
                    gameViewModel.startNewGame(cfg)
                },
                onOpenBluetoothLobby = {
                    showSetupSheet = false
                    onOpenBluetoothLobby()
                },
                onOpenOnlineLobby = {
                    showSetupSheet = false
                    onOpenOnlineLobby()
                },
                onSaveTimeControlPreference = onSaveTimeControlPreference
            )
        }
    }

    if (showFenImportDialog) {
        FenImportDialog(
            initialFen = state.board.toFen(),
            settings = settings,
            onDismiss = { showFenImportDialog = false },
            onImportAndReview = { fen ->
                showFenImportDialog = false
                onImportAndReviewFen(fen)
            },
            onPlayFromFen = { fen ->
                showFenImportDialog = false
                val side = ChessBoard.validateAndParseFen(fen).board?.sideToMove ?: PieceColor.WHITE
                gameViewModel.startNewGame(
                    state.config.copy(
                        variant = GameVariant.STANDARD,
                        initialFen = fen,
                        initialSanMoves = emptyList(),
                        chosenColor = side,
                        isRated = false
                    )
                )
            }
        )
    }

    if (showRenameDialog) {
        var nameInput by remember {
            mutableStateOf(
                if (state.playerSide == PieceColor.BLACK) state.blackName else state.whiteName
            )
        }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Edit Player Name") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { if (it.length <= 28) nameInput = it },
                    label = { Text("Your Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("play_rename_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = nameInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onRenamePlayer(trimmed)
                            gameViewModel.applyLivePlayerName(trimmed)
                        }
                        showRenameDialog = false
                    },
                    modifier = Modifier.testTag("play_rename_save_btn")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showConditionalSheet) {
        ModalBottomSheet(onDismissRequest = { showConditionalSheet = false }) {
            ConditionalMoveSheet(
                state = state,
                onAddRule = gameViewModel::addConditionalMove,
                onPlayAndArmRule = gameViewModel::playMoveWithConditional,
                onRemoveRule = gameViewModel::removeConditionalMove,
                onClearAll = gameViewModel::clearConditionalMoves,
                onClose = { showConditionalSheet = false }
            )
        }
    }

    if (showChatSheet) {
        ModalBottomSheet(onDismissRequest = { showChatSheet = false }) {
            GameChatSheet(
                state = state,
                safeFilterEnabled = settings.safeChatFilter,
                onSend = { txt -> gameViewModel.sendChatMessage(txt, settings.safeChatFilter) },
                onClose = { showChatSheet = false }
            )
        }
    }
}

@Composable
private fun GameHeaderBar(
    state: ActiveGameState,
    onOpenSetup: () -> Unit,
    onToggleCoach: () -> Unit,
    onToggleBlind: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenThemeStudio: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val variantBadge = if (state.config.variant == GameVariant.FISCHER960)
                "Chess960 #${state.chess960Pos}" else state.config.timeControl.category.displayName
            Text(
                text = "$variantBadge · ${state.config.timeControl.label}",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "${state.openingEco} ${state.openingName}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onToggleBlind,
                modifier = Modifier.testTag("play_toggle_blind_btn")
            ) {
                Icon(
                    Icons.Filled.AccessibilityNew,
                    contentDescription = "Toggle Blind Audio Chess",
                    tint = if (state.config.isBlindMode) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onOpenThemeStudio,
                modifier = Modifier.testTag("play_theme_studio_btn")
            ) {
                Icon(Icons.Filled.Palette, contentDescription = "Themes & Backgrounds")
            }
            IconButton(
                onClick = onOpenHistory,
                modifier = Modifier.testTag("play_history_btn")
            ) {
                Icon(Icons.Filled.History, contentDescription = "View Match History")
            }
            FilledTonalButton(
                onClick = onToggleCoach,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (state.config.coachDavidEnabled) ElectricBlue.copy(alpha = 0.24f)
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.testTag("play_coach_david_btn")
            ) {
                Icon(
                    Icons.Filled.Psychology,
                    contentDescription = "Coach David",
                    tint = if (state.config.coachDavidEnabled) ElectricBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("David")
            }
            FilledTonalButton(
                onClick = onOpenSetup,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.testTag("open_game_setup_btn")
            ) {
                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Setup")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchInfoPillsBar(
    state: ActiveGameState,
    activeFormatKey: String,
    userFormatRating: Int,
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    onToggleSound: () -> Unit,
    onToggleVibration: () -> Unit,
    onOpenSkillDialog: () -> Unit,
    onOpenUserRatingDialog: () -> Unit,
    onOpenFenDialog: () -> Unit,
    onToggleCastleGuide: () -> Unit,
    onOpenBluetoothLobby: () -> Unit,
    onOpenOnlineLobby: () -> Unit = {},
    onRespondDrawOffer: (Boolean) -> Unit,
    onOpenConditional: () -> Unit
) {
    val formatLabel = activeFormatKey.lowercase().replaceFirstChar { it.uppercase() }
    val hasCustomFen = state.startFen != ChessBoard.STANDARD_FEN && state.config.variant != GameVariant.FISCHER960
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = ChampionshipGold.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .clickable(onClick = onOpenUserRatingDialog)
                    .testTag("play_user_rating_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Filled.TrendingUp, contentDescription = "Your Rating", tint = ChampionshipGold, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Your $formatLabel: $userFormatRating",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = ChampionshipGold
                    )
                }
            }

            Surface(
                color = if (hasCustomFen) ChampionshipGold.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .clickable(onClick = onOpenFenDialog)
                    .testTag("play_custom_fen_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        Icons.Filled.Code,
                        contentDescription = "Load or Edit FEN",
                        tint = if (hasCustomFen) ChampionshipGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (hasCustomFen) "FEN Active" else "Load FEN",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasCustomFen) ChampionshipGold else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.config.opponentMode == PlayOpponentMode.VS_AI && state.result == GameResult.IN_PROGRESS) {
                val aiElo = state.config.customOpponentRating ?: RatingCalculator.eloForSkillLevel(state.config.aiSkillLevel)
                Surface(
                    color = ElectricBlue.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .clickable(onClick = onOpenSkillDialog)
                        .testTag("play_skill_option_chip")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = "AI Skill Option", tint = ElectricBlue, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Skill: Lv.${state.config.aiSkillLevel} ($aiElo)",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = ElectricBlue
                        )
                    }
                }
            }

            val stakes = state.preMatchStakes
            if (stakes != null) {
                Surface(
                    color = EmeraldPrimary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("match_rating_stakes_bar")
                ) {
                    Text(
                        text = "Rated · Win ${stakes.winProbabilityPct}% (${signedInt(stakes.winDelta)}) · Loss ${stakes.lossProbabilityPct}% (${stakes.lossDelta})",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = EmeraldPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            } else if (!state.config.isRated) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("match_rating_stakes_bar")
                ) {
                    Text(
                        text = "Casual Unrated Match",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (state.config.opponentMode == PlayOpponentMode.BLUETOOTH_FRIEND) {
                Surface(
                    color = ElectricBlue.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable(onClick = onOpenBluetoothLobby).testTag("bt_match_status_pill")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.Bluetooth, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "BT: ${state.btConnectionState.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricBlue
                        )
                    }
                }
            }

            if (state.config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE) {
                Surface(
                    color = EmeraldPrimary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable(onClick = onOpenOnlineLobby).testTag("online_match_status_pill")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.Public, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Room ${state.onlineRoomCode ?: "LIVE"} · ${(state.onlineRoomStatus ?: "active").uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = EmeraldPrimary
                        )
                    }
                }
            }

            if (state.conditionalMoves.isNotEmpty()) {
                Surface(
                    color = ChampionshipGold.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable(onClick = onOpenConditional).testTag("conditional_active_pill")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.AltRoute, contentDescription = null, tint = ChampionshipGold, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${state.conditionalMoves.size} Conditional Armed",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampionshipGold
                        )
                    }
                }
            }

            Surface(
                color = if (soundEnabled) EmeraldPrimary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .clickable(onClick = onToggleSound)
                    .testTag("play_sound_toggle_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = if (soundEnabled) "Sound On" else "Sound Muted",
                        tint = if (soundEnabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (soundEnabled) "Sound On" else "Muted",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (soundEnabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = if (vibrationEnabled) ElectricCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .clickable(onClick = onToggleVibration)
                    .testTag("play_vibration_toggle_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Vibration,
                        contentDescription = if (vibrationEnabled) "Vibration On" else "Vibration Off",
                        tint = if (vibrationEnabled) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (vibrationEnabled) "Vibrate On" else "Vibrate Off",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (vibrationEnabled) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (state.config.variant == GameVariant.FISCHER960 && state.result == GameResult.IN_PROGRESS) {
            val targetSide = state.playerSide ?: state.board.sideToMove
            val hasCastled = if (targetSide == PieceColor.WHITE) state.whiteHasCastled else state.blackHasCastled
            Surface(
                color = if (!hasCastled) ChampionshipGold.copy(alpha = 0.14f) else EmeraldPrimary.copy(alpha = 0.12f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().testTag("fischer_castle_guide_banner")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (!hasCastled) {
                            "Castling Guide: Gold King → g/c · Cyan Rook → f/d (Auto-off after castle)"
                        } else {
                            "Castled ✓ Chess960 castling direction turned off"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!hasCastled) ChampionshipGold else EmeraldPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (!hasCastled) {
                        IconButton(
                            onClick = onToggleCastleGuide,
                            modifier = Modifier.size(26.dp).testTag("fischer_castle_toggle_chip")
                        ) {
                            Icon(
                                imageVector = if (state.showCastleGuide) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = "Toggle Chess960 Castling Direction",
                                tint = ChampionshipGold,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        if (state.config.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE &&
            state.onlineRoomStatus == "waiting" &&
            state.result == GameResult.IN_PROGRESS
        ) {
            Surface(
                color = ChampionshipGold.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().testTag("online_waiting_banner")
            ) {
                Text(
                    text = "Room ${state.onlineRoomCode ?: ""} created — Share code with opponent. Moves & clocks unlock when they join.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampionshipGold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        state.conditionalStatusNotice?.let { notice ->
            Text(
                text = notice,
                style = MaterialTheme.typography.labelSmall,
                color = ChampionshipGold
            )
        }

        if (state.drawOfferedByOpponent && state.result == GameResult.IN_PROGRESS) {
            Surface(
                color = ElectricBlue.copy(alpha = 0.18f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Friend offered a draw", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { onRespondDrawOffer(true) },
                            modifier = Modifier.testTag("bt_accept_draw_btn")
                        ) { Text("Accept") }
                        OutlinedButton(
                            onClick = { onRespondDrawOffer(false) },
                            modifier = Modifier.testTag("bt_decline_draw_btn")
                        ) { Text("Decline") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoachDavidPanelCard(
    state: ActiveGameState,
    voiceEnabled: Boolean,
    onToggleVoice: () -> Unit,
    onSpeakVoice: () -> Unit,
    onUndoMistake: () -> Unit,
    onPlayBestMove: () -> Unit,
    onQuery: (CoachQueryType) -> Unit,
    onHideArrow: () -> Unit,
    onDisableCoach: () -> Unit
) {
    val fb = state.coachFeedback
    val canPlayBestMove = state.result == GameResult.IN_PROGRESS &&
        !state.isClockPaused &&
        !state.isReviewingHistory &&
        state.config.opponentMode != PlayOpponentMode.TOURNAMENT &&
        state.config.opponentMode != PlayOpponentMode.BLUETOOTH_FRIEND &&
        state.config.opponentMode != PlayOpponentMode.ONLINE_FIRESTORE &&
        state.config.opponentMode != PlayOpponentMode.SPECTATOR &&
        (state.playerSide == null || state.board.sideToMove == state.playerSide) &&
        fb != null &&
        fb.bestMoveSan.isNotBlank() &&
        fb.bestMoveSan != "-"

    Card(
        colors = CardDefaults.cardColors(containerColor = ElectricBlue.copy(alpha = 0.13f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("coach_david_panel")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(ElectricBlue.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Psychology, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = fb?.headline ?: "Coach David",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (voiceEnabled) "GM Depth ${fb?.depthReached ?: 4} · Voice Active"
                            else "GM Depth ${fb?.depthReached ?: 4} · Muted",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onSpeakVoice,
                        modifier = Modifier.size(32.dp).testTag("coach_speak_btn")
                    ) {
                        Icon(
                            imageVector = if (state.isVoiceSpeaking) Icons.Filled.StopCircle else Icons.Filled.RecordVoiceOver,
                            contentDescription = if (state.isVoiceSpeaking) "Stop Coach Voice" else "Speak Coach Message",
                            tint = if (state.isVoiceSpeaking) ChampionshipGold else ElectricBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleVoice,
                        modifier = Modifier.size(32.dp).testTag("coach_voice_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (voiceEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = if (voiceEnabled) "Mute Coach Voice" else "Enable Coach Voice",
                            tint = if (voiceEnabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (fb != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = fb.evalFormatted,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = EmeraldPrimary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    fb?.moveGrade?.let { grade ->
                        val c = coachClassificationColor(grade)
                        Surface(color = c.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = grade.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = c,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDisableCoach, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Coach David", modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (fb != null && (fb.phaseTitle.isNotBlank() || fb.tacticalTag != null)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = fb.phaseTitle,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    fb.tacticalTag?.let { tag ->
                        Surface(color = ChampionshipGold.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampionshipGold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            if (state.isCoachAnalyzing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
            }

            Text(
                text = fb?.message ?: "Tap Hint & Arrow, Top 3 Moves, Threats, Lesson, or Plan below for Coach David's deep engine breakdown.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (!fb?.threatSummary.isNullOrBlank()) {
                Surface(
                    color = CrimsonRed.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().testTag("coach_threat_alert")
                ) {
                    Text(
                        text = fb?.threatSummary ?: "",
                        style = MaterialTheme.typography.labelMedium,
                        color = CrimsonRed,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (fb != null && fb.pvLine.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Best Line: ${fb.pvLine}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = ElectricCyan,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!fb.nextPlanTip.isNullOrBlank()) {
                                Text(
                                    text = fb.nextPlanTip,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("coach_plan_tip")
                                )
                            }
                        }
                        if (canPlayBestMove) {
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = onPlayBestMove,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = EmeraldPrimary.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier.testTag("coach_play_best_btn")
                            ) {
                                Text("Play ${fb.bestMoveSan}", color = EmeraldPrimary, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            if (fb != null && fb.candidateMoves.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    fb.candidateMoves.forEach { cand ->
                        Surface(
                            color = EmeraldPrimary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = cand,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = EmeraldPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                if (fb.candidateExplanations.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        fb.candidateExplanations.forEachIndexed { idx, tipText ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().testTag("coach_candidate_tip_$idx")
                            ) {
                                Text(
                                    text = tipText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (fb?.shouldWarnMistake == true &&
                state.result == GameResult.IN_PROGRESS &&
                state.config.opponentMode != PlayOpponentMode.TOURNAMENT &&
                state.config.opponentMode != PlayOpponentMode.BLUETOOTH_FRIEND &&
                state.config.opponentMode != PlayOpponentMode.ONLINE_FIRESTORE
            ) {
                FilledTonalButton(
                    onClick = onUndoMistake,
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MistakeOrange.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth().testTag("coach_undo_mistake_btn")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp), tint = MistakeOrange)
                    Spacer(Modifier.width(6.dp))
                    Text("Undo Blunder & Fix Move", color = MistakeOrange)
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AssistChip(
                    onClick = { onQuery(CoachQueryType.HINT_BEST_MOVE) },
                    leadingIcon = { Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Hint & Arrow") },
                    modifier = Modifier.testTag("coach_hint_btn")
                )
                AssistChip(
                    onClick = { onQuery(CoachQueryType.CANDIDATE_LINES) },
                    label = { Text("Top 3 Moves") },
                    modifier = Modifier.testTag("coach_candidates_btn")
                )
                AssistChip(
                    onClick = { onQuery(CoachQueryType.ANALYZE_THREATS) },
                    label = { Text("Threats") },
                    modifier = Modifier.testTag("coach_threats_btn")
                )
                AssistChip(
                    onClick = { onQuery(CoachQueryType.STRATEGIC_PLAN) },
                    label = { Text("Plan") },
                    modifier = Modifier.testTag("coach_plan_btn")
                )
                AssistChip(
                    onClick = { onQuery(CoachQueryType.OPENING_ENDGAME_LESSON) },
                    label = { Text("Lesson") },
                    modifier = Modifier.testTag("coach_lesson_btn")
                )
                AssistChip(
                    onClick = { onQuery(CoachQueryType.EXPLAIN_LAST_MOVE) },
                    label = { Text("Last Move") },
                    modifier = Modifier.testTag("coach_review_btn")
                )
                if (state.showCoachArrow) {
                    AssistChip(
                        onClick = onHideArrow,
                        label = { Text("Hide Arrow") }
                    )
                }
            }
        }
    }
}

private fun coachClassificationColor(cls: MoveClassification): Color = when (cls) {
    MoveClassification.BRILLIANT -> BrilliantCyan
    MoveClassification.BEST -> BestGreen
    MoveClassification.EXCELLENT -> ExcellentGreen
    MoveClassification.GOOD, MoveClassification.BOOK -> GoodNeutral
    MoveClassification.INACCURACY -> InaccuracyYellow
    MoveClassification.MISTAKE -> MistakeOrange
    MoveClassification.BLUNDER -> BlunderRed
}

@Composable
private fun TimerControlsBar(
    state: ActiveGameState,
    onTogglePause: () -> Unit,
    onAddBonus15s: () -> Unit,
    onOpenOtbClock: () -> Unit
) {
    val isUntimed = state.config.timeControl.isUntimed
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("play_timer_controls_bar")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Timer,
                    contentDescription = null,
                    tint = if (state.isClockPaused) ChampionshipGold else EmeraldPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = when {
                        state.isClockPaused && isUntimed -> "Game Paused · Untimed (∞)"
                        state.isClockPaused -> "Clock Paused · ${state.config.timeControl.label}"
                        isUntimed -> "Timer: Untimed (∞)"
                        else -> "Timer: ${state.config.timeControl.label}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.isClockPaused) ChampionshipGold else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = onTogglePause,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (state.isClockPaused) ChampionshipGold.copy(alpha = 0.24f)
                        else MaterialTheme.colorScheme.secondaryContainer
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(36.dp).testTag("timer_pause_resume_btn")
                ) {
                    Icon(
                        imageVector = if (state.isClockPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        contentDescription = if (state.isClockPaused) "Resume Game" else "Pause Game",
                        tint = if (state.isClockPaused) ChampionshipGold else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = if (state.isClockPaused) "Resume" else "Pause",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isClockPaused) ChampionshipGold else MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                if (!isUntimed) {
                    FilledTonalButton(
                        onClick = onAddBonus15s,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(36.dp).testTag("timer_add_15s_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text("15s", style = MaterialTheme.typography.labelSmall)
                    }
                }
                FilledTonalButton(
                    onClick = onOpenOtbClock,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(36.dp).testTag("timer_open_otb_btn")
                ) {
                    Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("OTB", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun BoardPauseOverlay(
    state: ActiveGameState,
    onResume: () -> Unit,
    onSave: () -> Unit,
    onRestart: () -> Unit,
    onResign: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xC209111E))
            .pointerInput(Unit) { detectTapGestures {} }
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(18.dp),
            tonalElevation = 8.dp,
            modifier = Modifier.widthIn(max = 270.dp).testTag("game_paused_overlay")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = ChampionshipGold.copy(alpha = 0.18f),
                    shape = CircleShape,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = "Match Paused",
                            tint = ChampionshipGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = "Match Paused",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${state.sanHistory.size} moves · ${state.openingEco} ${state.openingName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("paused_overlay_resume_btn")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Resume Match")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSave,
                        enabled = state.sanHistory.isNotEmpty() && state.savedMatchId == null,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("paused_overlay_save_btn")
                    ) {
                        Text("Save", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onRestart,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("paused_overlay_restart_btn")
                    ) {
                        Text("Restart", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = onResign,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("paused_overlay_resign_btn")
                ) {
                    Icon(Icons.Filled.Flag, contentDescription = null, tint = CrimsonRed, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Resign Match", color = CrimsonRed)
                }
            }
        }
    }
}

@Composable
private fun PlayerBannerRow(
    name: String,
    sideLabel: String,
    isHumanPlayer: Boolean,
    rating: Int,
    timeMs: Long,
    isUntimed: Boolean = false,
    isClockPaused: Boolean = false,
    isActiveTurn: Boolean,
    capturedPieces: List<com.example.chess.engine.PieceType>,
    pieceColor: PieceColor,
    materialAdv: Int,
    settings: UserSettings,
    onEditName: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isLowTime = !isUntimed && timeMs < 20_000L && isActiveTurn
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isActiveTurn) MaterialTheme.colorScheme.surfaceContainerHigh
            else MaterialTheme.colorScheme.surfaceContainer
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Surface(
                        color = if (sideLabel == "White") Color(0xFFE2E8F0) else Color(0xFF1E293B),
                        shape = RoundedCornerShape(5.dp)
                    ) {
                        Text(
                            text = if (sideLabel == "White") "W" else "B",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (sideLabel == "White") Color(0xFF0F172A) else Color(0xFFF8FAFC),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = if (isHumanPlayer) "$name (You)" else name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "($rating)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (onEditName != null) {
                        IconButton(
                            onClick = onEditName,
                            modifier = Modifier.size(26.dp).testTag("edit_player_name_btn")
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit Player Name",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                if (capturedPieces.isNotEmpty() || materialAdv > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        capturedPieces.take(8).forEach { pt ->
                            ChessPieceIcon(
                                piece = Piece(pieceColor, pt),
                                style = settings.pieceStyle,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (materialAdv > 0) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "+$materialAdv",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary
                            )
                        }
                    }
                }
            }
            Surface(
                color = when {
                    isUntimed -> MaterialTheme.colorScheme.surfaceVariant
                    isClockPaused -> ChampionshipGold.copy(alpha = 0.24f)
                    isLowTime -> CrimsonRed
                    isActiveTurn -> EmeraldPrimary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = if (isUntimed) "∞" else CountryFlag.formatClockMs(timeMs),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = when {
                        isUntimed -> MaterialTheme.colorScheme.onSurface
                        isClockPaused -> ChampionshipGold
                        isActiveTurn || isLowTime -> Color.White
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun GameControlsBar(
    state: ActiveGameState,
    onResign: () -> Unit,
    onDraw: () -> Unit,
    onTogglePause: () -> Unit,
    onTakeback: () -> Unit,
    onConditional: () -> Unit,
    onToggleAnalysis: () -> Unit,
    onToggleExplorer: () -> Unit,
    onFlip: () -> Unit,
    onChat: () -> Unit,
    onSaveNow: () -> Unit,
    onRematch: () -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().testTag("game_controls_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (state.result == GameResult.IN_PROGRESS) {
            item {
                LabeledControlButton(
                    icon = if (state.isClockPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    label = if (state.isClockPaused) "Resume" else "Pause",
                    active = state.isClockPaused,
                    activeTint = ChampionshipGold,
                    onClick = onTogglePause,
                    modifier = Modifier.testTag("game_pause_btn")
                )
            }
            item {
                LabeledControlButton(
                    icon = Icons.AutoMirrored.Filled.Undo,
                    label = "Undo",
                    onClick = onTakeback,
                    enabled = state.sanHistory.isNotEmpty(),
                    modifier = Modifier.testTag("game_takeback_btn")
                )
            }
            item {
                LabeledControlButton(
                    icon = Icons.Filled.Handshake,
                    label = "Draw",
                    onClick = onDraw,
                    modifier = Modifier.testTag("game_draw_btn")
                )
            }
            item {
                LabeledControlButton(
                    icon = Icons.Filled.Flag,
                    label = "Resign",
                    active = true,
                    activeTint = CrimsonRed,
                    onClick = onResign,
                    modifier = Modifier.testTag("game_resign_btn")
                )
            }
            if (state.config.opponentMode != PlayOpponentMode.SPECTATOR) {
                item {
                    LabeledControlButton(
                        icon = Icons.Filled.AltRoute,
                        label = if (state.conditionalMoves.isNotEmpty()) "Cond(${state.conditionalMoves.size})" else "Cond",
                        active = state.conditionalMoves.isNotEmpty(),
                        activeTint = ChampionshipGold,
                        onClick = onConditional,
                        modifier = Modifier.testTag("conditional_move_btn")
                    )
                }
            }
            item {
                LabeledControlButton(
                    icon = Icons.Filled.Analytics,
                    label = "Analysis",
                    active = state.isLiveAnalysisEnabled,
                    activeTint = EmeraldPrimary,
                    onClick = onToggleAnalysis,
                    modifier = Modifier.testTag("play_live_analysis_btn")
                )
            }
            item {
                LabeledControlButton(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    label = "Explorer",
                    active = state.showOpeningExplorer,
                    activeTint = ChampionshipGold,
                    onClick = onToggleExplorer,
                    modifier = Modifier.testTag("play_opening_explorer_btn")
                )
            }
            if (state.sanHistory.isNotEmpty() && state.savedMatchId == null) {
                item {
                    LabeledControlButton(
                        icon = Icons.Filled.BookmarkAdded,
                        label = "Save",
                        onClick = onSaveNow,
                        modifier = Modifier.testTag("game_save_now_btn")
                    )
                }
            }
        } else {
            item {
                LabeledControlButton(
                    icon = Icons.Filled.Refresh,
                    label = "Rematch",
                    active = true,
                    activeTint = EmeraldPrimary,
                    onClick = onRematch,
                    modifier = Modifier.testTag("game_rematch_icon_btn")
                )
            }
            item {
                LabeledControlButton(
                    icon = Icons.Filled.Analytics,
                    label = "Analysis",
                    active = state.isLiveAnalysisEnabled,
                    activeTint = EmeraldPrimary,
                    onClick = onToggleAnalysis,
                    modifier = Modifier.testTag("play_live_analysis_btn")
                )
            }
            item {
                LabeledControlButton(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    label = "Explorer",
                    active = state.showOpeningExplorer,
                    activeTint = ChampionshipGold,
                    onClick = onToggleExplorer,
                    modifier = Modifier.testTag("play_opening_explorer_btn")
                )
            }
        }
        item {
            LabeledControlButton(
                icon = Icons.Filled.Cached,
                label = "Flip",
                onClick = onFlip,
                modifier = Modifier.testTag("game_flip_btn")
            )
        }
        item {
            LabeledControlButton(
                icon = Icons.AutoMirrored.Filled.Chat,
                label = "Chat",
                onClick = onChat,
                modifier = Modifier.testTag("game_chat_btn")
            )
        }
    }
}

@Composable
private fun LabeledControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    active: Boolean = false,
    activeTint: Color = EmeraldPrimary,
    modifier: Modifier = Modifier
) {
    val bgColor = if (active) activeTint.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh
    val fgColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        active -> activeTint
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = fgColor, modifier = Modifier.size(17.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LivePlayAnalysisCard(
    state: ActiveGameState,
    onSelectPly: (Int) -> Unit
) {
    val playerSide = state.playerSide ?: PieceColor.WHITE
    val playerLabel = if (playerSide == PieceColor.WHITE) state.whiteName else state.blackName
    val oppLabel = if (playerSide == PieceColor.WHITE) state.blackName else state.whiteName

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("live_play_analysis_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Live Match Analysis", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (state.liveEval != null) {
                            "Best: ${state.liveEval.bestMoveSan.ifBlank { "-" }} · PV: ${state.liveEval.pvSan.take(4).joinToString(" ")}"
                        } else {
                            "Engine analyzing current position..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = EmeraldPrimary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = state.liveEval?.formattedScore() ?: "0.00",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = EmeraldPrimary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            if (state.isLiveEvalRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
            }
            if (state.liveAnalyzedMoves.isNotEmpty()) {
                LogicalEvalFlowGraph(
                    analyzedMoves = state.liveAnalyzedMoves,
                    currentPly = state.displayedPly,
                    onSelectPly = onSelectPly,
                    perspectiveSide = playerSide,
                    playerLabel = playerLabel,
                    opponentLabel = oppLabel
                )
            } else {
                Text(
                    text = "Play moves to track live Move Comparison & Match-Winning power across every turn.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PendingMoveConfirmBar(
    moveSan: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(
        color = ChampionshipGold.copy(alpha = 0.16f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("pending_move_confirm_bar")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Confirm move: $moveSan",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = ChampionshipGold,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_move_cancel_btn")
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_move_send_btn")
                ) {
                    Text("Confirm Move")
                }
            }
        }
    }
}

@Composable
private fun PostGameCard(
    state: ActiveGameState,
    onRematch: () -> Unit,
    onAnalyze: () -> Unit,
    onToggleFavourite: () -> Unit = {},
    onOpenHistory: () -> Unit,
    onSharePgn: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${state.result.displayLabel} (${state.termination.label})",
                    style = MaterialTheme.typography.titleLarge,
                    color = ChampionshipGold
                )
                if (state.savedMatchId != null) {
                    Surface(color = EmeraldPrimary.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = "Saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Text(
                text = "${state.sanHistory.size} plies · ${state.openingEco} ${state.openingName}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Match Rating & Performance Summary
            if (state.whiteRatingDelta != null || state.postGamePerfRating != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("postgame_rating_card")
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Match Rating & Performance", style = MaterialTheme.typography.titleSmall)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val wDelta = state.whiteRatingDelta ?: 0
                            val bDelta = state.blackRatingDelta ?: 0
                            Column {
                                Text(state.whiteName, style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = "${state.whiteRating + wDelta} (${signedInt(wDelta)})",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (wDelta >= 0) BestGreen else CrimsonRed
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(state.blackName, style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = "${state.blackRating + bDelta} (${signedInt(bDelta)})",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (bDelta >= 0) BestGreen else CrimsonRed
                                )
                            }
                        }
                        if (state.postGamePerfRating != null || state.postGameAccuracy != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Accuracy: ${"%.1f".format(state.postGameAccuracy ?: 0.0)}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan
                                )
                                Text(
                                    text = "Performance: ${state.postGamePerfRating ?: "-"}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = ChampionshipGold
                                )
                            }
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = onToggleFavourite,
                enabled = state.savedMatchId != null,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (state.isCurrentMatchFavourite) ChampionshipGold.copy(alpha = 0.24f)
                    else MaterialTheme.colorScheme.surfaceContainerHighest
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("postgame_favourite_btn")
            ) {
                Icon(
                    imageVector = if (state.isCurrentMatchFavourite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Favourite Match",
                    tint = if (state.isCurrentMatchFavourite) ChampionshipGold else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.isCurrentMatchFavourite) "Saved to Favourites ★" else "Add to Favourites",
                    color = if (state.isCurrentMatchFavourite) ChampionshipGold else MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRematch,
                    modifier = Modifier.weight(1f).testTag("postgame_rematch_btn")
                ) {
                    Text("Rematch")
                }
                FilledTonalButton(
                    onClick = onAnalyze,
                    enabled = state.savedMatchId != null,
                    modifier = Modifier.weight(1f).testTag("postgame_analyze_btn")
                ) {
                    Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Analyze")
                }
                IconButton(onClick = onOpenHistory) {
                    Icon(Icons.Filled.History, contentDescription = "View History")
                }
                IconButton(onClick = onSharePgn) {
                    Icon(Icons.Filled.Share, contentDescription = "Share PGN")
                }
            }
        }
    }
}

private fun signedInt(v: Int): String = if (v >= 0) "+$v" else "$v"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewGameSetupSheet(
    currentConfig: GameSetupConfig,
    activeStartFen: String = ChessBoard.STANDARD_FEN,
    playerRating: Int,
    settings: UserSettings,
    onStart: (GameSetupConfig) -> Unit,
    onOpenBluetoothLobby: () -> Unit,
    onOpenOnlineLobby: () -> Unit = {},
    onSaveTimeControlPreference: (Boolean, String, Int, Int, Int) -> Unit
) {
    val initialCustomFen = remember(currentConfig.initialFen, activeStartFen, currentConfig.variant) {
        currentConfig.initialFen?.takeIf { it.isNotBlank() }
            ?: if (activeStartFen != ChessBoard.STANDARD_FEN && currentConfig.variant != GameVariant.FISCHER960) activeStartFen else ""
    }
    var mode by remember {
        mutableStateOf(
            if (currentConfig.opponentMode == PlayOpponentMode.BLUETOOTH_FRIEND ||
                currentConfig.opponentMode == PlayOpponentMode.ONLINE_FIRESTORE
            ) PlayOpponentMode.VS_AI else currentConfig.opponentMode
        )
    }
    var variant by remember { mutableStateOf(currentConfig.variant) }
    var fenText by remember(initialCustomFen) { mutableStateOf(initialCustomFen) }
    val fenValidation = remember(fenText) {
        if (fenText.isBlank()) null else ChessBoard.validateAndParseFen(fenText)
    }
    var selectedPreset by remember { mutableStateOf(currentConfig.timeControl) }
    var useCustomTime by remember {
        mutableStateOf(!currentConfig.timeControl.isUntimed && TimeControl.PRESETS.none { it.label == currentConfig.timeControl.label })
    }
    var customMinutes by remember {
        mutableIntStateOf((currentConfig.timeControl.initialSeconds / 60).coerceIn(0, 180))
    }
    var customSeconds by remember {
        mutableIntStateOf((currentConfig.timeControl.initialSeconds % 60).coerceIn(0, 59))
    }
    var customIncrement by remember {
        mutableIntStateOf(currentConfig.timeControl.incrementSeconds.coerceIn(0, 60))
    }
    var selectedOppElo by remember {
        mutableIntStateOf(currentConfig.customOpponentRating ?: RatingCalculator.eloForSkillLevel(currentConfig.aiSkillLevel))
    }
    var aiLevel by remember { mutableIntStateOf(RatingCalculator.skillLevelForElo(selectedOppElo)) }
    var chosenColor by remember { mutableStateOf(currentConfig.chosenColor) }
    var customPosText by remember { mutableStateOf("") }
    var coachDavidEnabled by remember { mutableStateOf(currentConfig.coachDavidEnabled || settings.coachDavidDefault) }
    var isRated by remember { mutableStateOf(currentConfig.isRated) }
    var isBlindMode by remember { mutableStateOf(currentConfig.isBlindMode) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Configure Match", style = MaterialTheme.typography.headlineMedium)

        Text("Opponent", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(PlayOpponentMode.VS_AI, PlayOpponentMode.PASS_AND_PLAY, PlayOpponentMode.SPECTATOR).forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { mode = m },
                    label = { Text(m.label) }
                )
            }
            FilledTonalButton(onClick = onOpenBluetoothLobby, modifier = Modifier.testTag("setup_bluetooth_btn")) {
                Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Bluetooth Friend")
            }
            FilledTonalButton(
                onClick = onOpenOnlineLobby,
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = EmeraldPrimary.copy(alpha = 0.2f)),
                modifier = Modifier.testTag("setup_online_cloud_btn")
            ) {
                Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldPrimary)
                Spacer(Modifier.width(4.dp))
                Text("Online 1v1 Cloud", color = EmeraldPrimary)
            }
        }

        Text("Variant", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GameVariant.entries.forEach { v ->
                FilterChip(
                    selected = variant == v,
                    onClick = { variant = v },
                    label = { Text(v.displayName) }
                )
            }
        }

        if (variant == GameVariant.FISCHER960) {
            OutlinedTextField(
                value = customPosText,
                onValueChange = { if (it.length <= 3 && it.all(Char::isDigit)) customPosText = it },
                label = { Text("Chess960 Position # (0–959, blank = random)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Custom FEN Position (optional)", style = MaterialTheme.typography.titleSmall)
                    if (fenText.isNotBlank()) {
                        TextButton(
                            onClick = { fenText = "" },
                            modifier = Modifier.testTag("setup_clear_fen_btn")
                        ) {
                            Text("Use Standard")
                        }
                    }
                }
                OutlinedTextField(
                    value = fenText,
                    onValueChange = { fenText = it },
                    label = { Text("Paste FEN to keep or start from position") },
                    maxLines = 2,
                    isError = fenValidation != null && !fenValidation.isValid,
                    modifier = Modifier.fillMaxWidth().testTag("setup_fen_input")
                )
                if (fenValidation != null) {
                    Text(
                        text = if (fenValidation.isValid) {
                            val sideWord = if (fenValidation.board?.sideToMove == PieceColor.BLACK) "Black" else "White"
                            "Custom FEN preserved ($sideWord to move)"
                        } else {
                            fenValidation.errorMessage ?: "Invalid FEN"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (fenValidation.isValid) EmeraldPrimary else CrimsonRed
                    )
                }
            }
        }

        TimeControlPickerSection(
            selectedPreset = selectedPreset,
            useCustomTime = useCustomTime,
            customMinutes = customMinutes,
            customSeconds = customSeconds,
            customIncrementSec = customIncrement,
            onSelectPreset = { tc ->
                useCustomTime = false
                selectedPreset = tc
            },
            onSelectCustomMode = { useCustomTime = true },
            onCustomChanged = { m, s, inc ->
                customMinutes = m
                customSeconds = s
                customIncrement = inc
                useCustomTime = true
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Rated Match (Updates Elo Rating)", style = MaterialTheme.typography.titleSmall)
            Switch(checked = isRated, onCheckedChange = { isRated = it }, modifier = Modifier.testTag("setup_rated_switch"))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Blind & Audio Accessibility Mode", style = MaterialTheme.typography.titleSmall)
            Switch(checked = isBlindMode, onCheckedChange = { isBlindMode = it }, modifier = Modifier.testTag("setup_blind_switch"))
        }

        CoachDavidOptionToggle(
            enabled = coachDavidEnabled,
            onToggle = { coachDavidEnabled = it }
        )

        if (mode == PlayOpponentMode.VS_AI) {
            Text("AI Skill Level & Elo: Lv.$aiLevel ($selectedOppElo Elo)", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().testTag("setup_skill_row")
            ) {
                (1..8).forEach { lvl ->
                    val tierElo = RatingCalculator.eloForSkillLevel(lvl)
                    val tierLabel = skillTierShortName(lvl)
                    FilterChip(
                        selected = aiLevel == lvl,
                        onClick = {
                            aiLevel = lvl
                            selectedOppElo = tierElo
                        },
                        label = { Text("Lv.$lvl $tierLabel ($tierElo)") },
                        modifier = Modifier.testTag("setup_skill_chip_$lvl")
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = {
                        selectedOppElo = (selectedOppElo - 50).coerceIn(650, 2400)
                        aiLevel = RatingCalculator.skillLevelForElo(selectedOppElo)
                    },
                    modifier = Modifier.testTag("setup_elo_minus_btn")
                ) { Text("-50 Elo") }
                Slider(
                    value = selectedOppElo.toFloat(),
                    onValueChange = {
                        selectedOppElo = ((it / 50f).roundToInt() * 50).coerceIn(650, 2400)
                        aiLevel = RatingCalculator.skillLevelForElo(selectedOppElo)
                    },
                    valueRange = 650f..2400f,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = {
                        selectedOppElo = (selectedOppElo + 50).coerceIn(650, 2400)
                        aiLevel = RatingCalculator.skillLevelForElo(selectedOppElo)
                    },
                    modifier = Modifier.testTag("setup_elo_plus_btn")
                ) { Text("+50 Elo") }
            }

            val forecastStakes = remember(playerRating, selectedOppElo) {
                RatingCalculator.calculateExpectedStakes(playerRating, selectedOppElo, 10)
            }
            val drawProb = (100 - forecastStakes.winProbabilityPct - forecastStakes.lossProbabilityPct).coerceAtLeast(0)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("setup_elo_forecast_card")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Win / Loss Forecast (Your $playerRating vs $selectedOppElo Elo)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Win ${forecastStakes.winProbabilityPct}% (+${forecastStakes.winDelta})",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = BestGreen
                        )
                        Text(
                            text = "Draw $drawProb% (${signedInt(forecastStakes.drawDelta)})",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Loss ${forecastStakes.lossProbabilityPct}% (${forecastStakes.lossDelta})",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = CrimsonRed
                        )
                    }
                }
            }

            Text("Play As", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = chosenColor == PieceColor.WHITE, onClick = { chosenColor = PieceColor.WHITE }, label = { Text("White") })
                FilterChip(selected = chosenColor == null, onClick = { chosenColor = null }, label = { Text("Random") })
                FilterChip(selected = chosenColor == PieceColor.BLACK, onClick = { chosenColor = PieceColor.BLACK }, label = { Text("Black") })
            }
        }

        Button(
            onClick = {
                val tc = if (useCustomTime) {
                    TimeControl.custom(customMinutes, customSeconds, customIncrement)
                } else selectedPreset
                onSaveTimeControlPreference(useCustomTime, selectedPreset.label, customMinutes, customSeconds, customIncrement)
                val pos = customPosText.toIntOrNull()?.coerceIn(0, 959)
                val resolvedFen = if (variant == GameVariant.STANDARD && fenValidation?.isValid == true) {
                    fenValidation.normalizedFen
                } else null
                onStart(
                    GameSetupConfig(
                        opponentMode = mode,
                        variant = variant,
                        timeControl = tc,
                        aiSkillLevel = aiLevel,
                        chosenColor = chosenColor,
                        chess960Position = pos,
                        customOpponentRating = if (mode == PlayOpponentMode.VS_AI) selectedOppElo else null,
                        coachDavidEnabled = coachDavidEnabled,
                        isRated = isRated,
                        isBlindMode = isBlindMode,
                        initialFen = resolvedFen
                    )
                )
            },
            enabled = variant == GameVariant.FISCHER960 || fenValidation == null || fenValidation.isValid,
            modifier = Modifier.fillMaxWidth().testTag("start_configured_game_btn")
        ) {
            Text("Start Match")
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun GameChatSheet(
    state: ActiveGameState,
    safeFilterEnabled: Boolean,
    onSend: (String) -> Unit,
    onClose: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Match Chat", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (safeFilterEnabled) "Safety filter active" else "Safety filter off",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close Chat") }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("Good luck!", "Nice move!", "Well played!", "Thanks for the game!")) { phrase ->
                FilledTonalButton(onClick = { onSend(phrase) }) { Text(phrase) }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(state.chatMessages) { msg ->
                Surface(
                    color = if (msg.isSelf) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "${msg.sender}: ${msg.text}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Send message...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (draft.isNotBlank()) {
                        onSend(draft)
                        draft = ""
                    }
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickSkillDialog(
    currentLevel: Int,
    currentElo: Int,
    onSelectSkill: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select AI Skill Level") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Current: Lv.$currentLevel (${skillTierShortName(currentLevel)} · $currentElo Elo)",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricBlue
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..8).forEach { lvl ->
                        val tierElo = RatingCalculator.eloForSkillLevel(lvl)
                        FilterChip(
                            selected = currentLevel == lvl,
                            onClick = { onSelectSkill(lvl, tierElo) },
                            label = { Text("Lv.$lvl ${skillTierShortName(lvl)} ($tierElo)") },
                            modifier = Modifier.testTag("quick_skill_chip_$lvl")
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun QuickUserRatingDialog(
    formatKey: String,
    currentRating: Int,
    onAdjustRating: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val label = formatKey.lowercase().replaceFirstChar { it.uppercase() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your $label Rating") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Active Rating: $currentRating Elo",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = ChampionshipGold
                )
                Text(
                    text = "Calibrate your personal rating for $label matches or view how Elo updates after wins, draws, and resignations.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onAdjustRating(-50) },
                        modifier = Modifier.weight(1f).testTag("quick_user_rating_minus_btn")
                    ) { Text("-50") }
                    Button(
                        onClick = { onAdjustRating(50) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier.weight(1f).testTag("quick_user_rating_plus_btn")
                    ) { Text("+50 Elo") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private fun skillTierShortName(level: Int): String = when (level.coerceIn(1, 8)) {
    1 -> "Beginner"
    2 -> "Casual"
    3 -> "Club"
    4 -> "Solid"
    5 -> "Strong"
    6 -> "Expert"
    7 -> "Master"
    else -> "GM"
}

private fun buildQuickPgn(state: ActiveGameState): String =
    ChessBoard.buildPgn(
        event = "Grandmaster Arena",
        whiteName = state.whiteName,
        blackName = state.blackName,
        whiteElo = state.whiteRating,
        blackElo = state.blackRating,
        result = state.result,
        variant = state.config.variant,
        startFen = state.startFen,
        sanMoves = state.sanHistory,
        dateStr = "2026.11.23",
        opening = "${state.openingEco} ${state.openingName}"
    )

internal fun shareText(context: android.content.Context, content: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, content)
    }
    context.startActivity(Intent.createChooser(intent, "Share Chess Record"))
}
