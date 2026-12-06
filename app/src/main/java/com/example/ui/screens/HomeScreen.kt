package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.chess.engine.DailyPuzzleStreakLogic
import com.example.chess.engine.GameVariant
import com.example.chess.engine.PieceColor
import com.example.chess.engine.PuzzleLibrary
import com.example.data.RatingCalculator
import com.example.data.local.AnnouncementEntity
import com.example.data.local.MatchHistoryEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.TournamentEntity
import com.example.data.preferences.AccountMode
import com.example.data.preferences.UserSettings
import com.example.ui.components.CountryFlag
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PieceStyle
import com.example.ui.viewmodel.GameSetupConfig
import com.example.ui.viewmodel.PlayOpponentMode
import java.time.LocalDate

@Suppress("UNUSED_PARAMETER")
@Composable
fun HomeScreen(
    profile: PlayerProfileEntity,
    settings: UserSettings = UserSettings(),
    recentMatches: List<MatchHistoryEntity>,
    announcements: List<AnnouncementEntity>,
    dailyRewardBannerXp: Int?,
    onClaimDailyReward: () -> Unit,
    onDismissRewardBanner: () -> Unit,
    onStartGame: (GameSetupConfig) -> Unit,
    onOpenFischerHub: () -> Unit,
    onOpenDailyPuzzle: () -> Unit,
    onOpenDailyStreak: () -> Unit = onOpenDailyPuzzle,
    onOpenMatchAnalysis: (Long) -> Unit,
    onOpenCompete: () -> Unit,
    onOpenHistory: () -> Unit = {},
    onOpenAccountChoice: () -> Unit = {},
    onOpenThemeStudio: (Int) -> Unit = {},
    onOpenBluetoothLobby: () -> Unit = {},
    onOpenEndgameTrainer: () -> Unit = {},
    onOpenLogicalGraphs: () -> Unit = {},
    onOpenOpeningExplorer: () -> Unit = {},
    onDeleteMatch: (Long) -> Unit = {},
    onSaveTimeControlPreference: (Boolean, String, Int, Int, Int) -> Unit = { _, _, _, _, _ -> },
    onSetCoachDavidDefault: (Boolean) -> Unit = {},
    onImportAndReviewFen: (String) -> Unit = {},
    onPlayFromFen: (String) -> Unit = {},
    onOpenChessTimer: () -> Unit = {},
    onAdjustUserRating: (String, Int) -> Unit = { _, _ -> },
    onOpenSettings: () -> Unit = {},
    onOpenBoardEditor: () -> Unit = {},
    onOpenPuzzlesHub: () -> Unit = onOpenDailyPuzzle,
    tournaments: List<TournamentEntity> = emptyList(),
    onOpenOnlineLobby: () -> Unit = {},
    isCloudConnected: Boolean = false,
    cloudSyncStatus: String = ""
) {
    val dailyPuzzle = PuzzleLibrary.puzzleForDate(LocalDate.now())
    val todayClaimed = profile.lastDailyClaimEpochDay == LocalDate.now().toEpochDay()
    val level = RatingCalculator.levelForXp(profile.xp)

    var matchPendingDelete by remember { mutableStateOf<MatchHistoryEntity?>(null) }

    val activeTimeControl = remember(
        settings.useCustomTimeDefault,
        settings.selectedTimeControlLabel,
        settings.customMinutes,
        settings.customSeconds,
        settings.customIncrementSec
    ) { settings.effectiveTimeControl() }

    val activeFormatKey = if (settings.defaultVariant == GameVariant.FISCHER960) {
        "FISCHER960"
    } else {
        activeTimeControl.category.name
    }
    val activeUserRating = remember(profile, activeFormatKey) {
        when (activeFormatKey) {
            "BULLET" -> profile.bulletRating
            "BLITZ" -> profile.blitzRating
            "CLASSICAL" -> profile.classicalRating
            "FISCHER960" -> profile.fischerRating
            else -> profile.rapidRating
        }
    }
    val preferredSide = remember(settings.preferredColor) {
        when (settings.preferredColor.uppercase()) {
            "WHITE" -> PieceColor.WHITE
            "BLACK" -> PieceColor.BLACK
            else -> null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("home_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Clean Player Hero & Quick Play Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_chess_hero_banner),
                    contentDescription = "Grandmaster Arena Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x55070B12),
                                    Color(0xE0070B12)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = EmeraldPrimary.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f, fill = false).clickable(onClick = onOpenAccountChoice)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isCloudConnected) Icons.Filled.CloudDone else Icons.Filled.AccountCircle,
                                    contentDescription = "Account Mode",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${CountryFlag.emoji(profile.countryCode)} ${profile.username} · ${
                                        if (isCloudConnected) "Cloud Synced"
                                        else if (settings.accountMode == AccountMode.GUEST) "Guest"
                                        else "Account"
                                    }",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = ChampionshipGold.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "Lv.$level · $activeUserRating",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ChampionshipGold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                color = Color(0x660F172A),
                                shape = CircleShape
                            ) {
                                IconButton(
                                    onClick = onOpenSettings,
                                    modifier = Modifier.size(40.dp).testTag("home_open_settings_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = "Open Game Settings",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "GRANDMASTER",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        val colorText = settings.preferredColor.lowercase().replaceFirstChar { it.uppercase() }
                        Text(
                            text = "${activeTimeControl.label} · Lv.${settings.defaultAiSkill} (${settings.defaultOpponentElo} Elo) · Play $colorText",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    onStartGame(
                                        GameSetupConfig(
                                            opponentMode = PlayOpponentMode.VS_AI,
                                            variant = settings.defaultVariant,
                                            timeControl = activeTimeControl,
                                            aiSkillLevel = settings.defaultAiSkill,
                                            chosenColor = preferredSide,
                                            customOpponentRating = settings.defaultOpponentElo,
                                            coachDavidEnabled = settings.coachDavidDefault
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1.35f).testTag("home_quick_play_btn")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Play ${activeTimeControl.label}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = onOpenChessTimer,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("home_open_timer_btn")
                            ) {
                                Icon(Icons.Filled.Timer, contentDescription = "Open OTB Chess Clock", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Clock")
                            }
                            FilledTonalButton(
                                onClick = onOpenSettings,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("home_open_game_settings_chip")
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = "Game Settings", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Options")
                            }
                        }
                    }
                }
            }
        }

        // 2. Clean 2-Column Activity Hub Grid
        item {
            HomeSectionHeader(
                title = "Play & Train",
                subtitle = "Everything organized cleanly in one tap"
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArenaModeTile(
                        title = "Advance Puzzles",
                        subtitle = "Rush 3:00 · Survival 3♥",
                        icon = Icons.Filled.Extension,
                        accent = EmeraldPrimary,
                        modifier = Modifier.weight(1f).testTag("home_puzzles_tile"),
                        onClick = onOpenPuzzlesHub
                    )
                    ArenaModeTile(
                        title = "Board & PGN Editor",
                        subtitle = "FEN, PGN & SAN/UCI",
                        icon = Icons.Filled.Edit,
                        accent = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f).testTag("home_open_board_editor_btn"),
                        onClick = onOpenBoardEditor
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val featuredTournament = tournaments.firstOrNull { it.status == "ACTIVE" } ?: tournaments.firstOrNull()
                    ArenaModeTile(
                        title = "Tournaments",
                        subtitle = featuredTournament?.let { "Rd ${it.currentRound}/${it.maxRounds} · Auto-Pair" }
                            ?: "Swiss, Leaderboard & History",
                        icon = Icons.Filled.EmojiEvents,
                        accent = ChampionshipGold,
                        modifier = Modifier.weight(1f).testTag("home_tournaments_card"),
                        onClick = onOpenCompete
                    )
                    ArenaModeTile(
                        title = "Endgames & Tablebase",
                        subtitle = "<=6-Piece Exact Oracle",
                        icon = Icons.Filled.School,
                        accent = Color(0xFFF59E0B),
                        modifier = Modifier.weight(1f).testTag("mode_endgame_trainer"),
                        onClick = onOpenEndgameTrainer
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArenaModeTile(
                        title = "Analyze & Explorer",
                        subtitle = "Openings, PGN & Eval",
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        accent = ElectricBlue,
                        modifier = Modifier.weight(1f).testTag("mode_opening_explorer"),
                        onClick = onOpenOpeningExplorer
                    )
                    ArenaModeTile(
                        title = "Fischer 960",
                        subtitle = "All 960 Starting Grids",
                        icon = Icons.Filled.Casino,
                        accent = ChampionshipGold,
                        modifier = Modifier.weight(1f).testTag("mode_fischer960"),
                        onClick = onOpenFischerHub
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArenaModeTile(
                        title = "Pass & Play",
                        subtitle = "${activeTimeControl.label} · Same Device",
                        icon = Icons.Filled.Groups,
                        accent = ElectricBlue,
                        modifier = Modifier.weight(1f).testTag("mode_pass_play"),
                        onClick = {
                            onStartGame(
                                GameSetupConfig(
                                    opponentMode = PlayOpponentMode.PASS_AND_PLAY,
                                    timeControl = activeTimeControl,
                                    coachDavidEnabled = settings.coachDavidDefault
                                )
                            )
                        }
                    )
                    ArenaModeTile(
                        title = "Bluetooth Friend",
                        subtitle = "Wireless Nearby Match",
                        icon = Icons.Filled.Bluetooth,
                        accent = Color(0xFF8B5CF6),
                        modifier = Modifier.weight(1f).testTag("mode_bluetooth_friend"),
                        onClick = onOpenBluetoothLobby
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArenaModeTile(
                        title = "Blind Audio Chess",
                        subtitle = "Voice & TalkBack Mode",
                        icon = Icons.Filled.AccessibilityNew,
                        accent = Color(0xFF22D3EE),
                        modifier = Modifier.weight(1f).testTag("mode_blind_chess"),
                        onClick = {
                            onStartGame(
                                GameSetupConfig(
                                    opponentMode = PlayOpponentMode.VS_AI,
                                    timeControl = activeTimeControl,
                                    aiSkillLevel = settings.defaultAiSkill,
                                    customOpponentRating = settings.defaultOpponentElo,
                                    coachDavidEnabled = true,
                                    isBlindMode = true
                                )
                            )
                        }
                    )
                    ArenaModeTile(
                        title = "Logical Graphs",
                        subtitle = "Rating & Accuracy Trends",
                        icon = Icons.Filled.Hub,
                        accent = Color(0xFFA855F7),
                        modifier = Modifier.weight(1f).testTag("mode_logical_graphs"),
                        onClick = onOpenLogicalGraphs
                    )
                }
                if (isCloudConnected) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = EmeraldPrimary.copy(alpha = 0.14f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenOnlineLobby)
                            .testTag("mode_online_cloud")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(EmeraldPrimary.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Public, contentDescription = null, tint = EmeraldPrimary)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Online 1v1 Cloud Room",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = cloudSyncStatus.ifBlank { "Create a room code or join live online opponents" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            FilledTonalButton(onClick = onOpenOnlineLobby) {
                                Text("Play Live")
                            }
                        }
                    }
                }
            }
        }

        // 3. Daily Chess Puzzle & Streak Card
        item {
            val todayEpoch = LocalDate.now().toEpochDay()
            val dailyStreakDays = DailyPuzzleStreakLogic.effectiveStreak(
                storedStreak = settings.dailyPuzzleStreak,
                lastEpochDay = settings.lastDailyPuzzleEpochDay,
                todayEpochDay = todayEpoch
            )
            val solvedDailyToday = DailyPuzzleStreakLogic.isSolvedToday(
                lastEpochDay = settings.lastDailyPuzzleEpochDay,
                completedEpochDays = settings.dailyPuzzleCompletedEpochDays,
                todayEpochDay = todayEpoch
            )
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenDailyPuzzle)
                    .testTag("home_daily_puzzle_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EmeraldPrimary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Extension, contentDescription = null, tint = EmeraldPrimary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "DAILY PUZZLE · ${dailyPuzzle.difficulty.label.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldPrimary
                                )
                                Text(
                                    text = dailyPuzzle.title,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${dailyPuzzle.theme} · Rated ${dailyPuzzle.rating} · ${if (solvedDailyToday) "Cleared Today ✓" else "Daily Streak ${dailyStreakDays}d"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Open Daily Puzzle")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = onOpenDailyPuzzle,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (solvedDailyToday) "Replay Daily" else "Solve Daily")
                        }
                        Button(
                            onClick = onOpenDailyStreak,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF97316)),
                            modifier = Modifier.weight(1f).testTag("home_daily_streak_btn")
                        ) {
                            Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Daily Streak (${dailyStreakDays}d)")
                        }
                    }
                }
            }
        }

        // 4. Daily Login XP Bonus
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(ChampionshipGold.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ChampionshipGold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (dailyRewardBannerXp != null) "Claimed +$dailyRewardBannerXp XP!"
                                else "Daily Training Streak: ${profile.dailyLoginStreak}d",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (todayClaimed) "Today's XP bonus collected · ${profile.xp} total XP"
                                else "Tap to collect today's streak XP bonus",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!todayClaimed) {
                        Button(
                            onClick = onClaimDailyReward,
                            modifier = Modifier.testTag("claim_daily_reward_btn")
                        ) {
                            Text("Claim")
                        }
                    } else if (dailyRewardBannerXp != null) {
                        FilledTonalButton(onClick = onDismissRewardBanner) {
                            Text("Nice")
                        }
                    }
                }
            }
        }

        // 5. Theme Studio Shortcut
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Themes, Pieces & Studio", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${settings.appTheme.displayName} · ${settings.boardTheme.displayName} · ${PieceStyle.entries.size} Piece Sets",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onOpenThemeStudio(0) },
                            modifier = Modifier.weight(1f).testTag("home_open_theme_studio_btn")
                        ) {
                            Icon(Icons.Filled.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Themes & BG")
                        }
                        FilledTonalButton(
                            onClick = { onOpenThemeStudio(1) },
                            modifier = Modifier.weight(1f).testTag("home_compare_themes_btn")
                        ) {
                            Icon(Icons.Filled.Compare, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Compare")
                        }
                    }
                }
            }
        }

        // 6. Recent & Starred Matches
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Matches (${recentMatches.size})", style = MaterialTheme.typography.titleLarge)
                TextButton(
                    onClick = onOpenHistory,
                    modifier = Modifier.testTag("home_view_all_history_btn")
                ) {
                    Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("All History")
                }
            }
            Spacer(Modifier.height(6.dp))
            if (recentMatches.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "No matches completed yet. Finished or saved games appear here and can be starred to Favourites.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentMatches.take(5).forEach { m ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenMatchAnalysis(m.id) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (m.isFavourite) {
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = "Favourite Match",
                                                tint = ChampionshipGold,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = "${m.whiteName} vs ${m.blackName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${m.variant} · ${m.timeControlLabel} · ${m.openingName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = when (m.result) {
                                            "WHITE_WIN" -> "1-0"
                                            "BLACK_WIN" -> "0-1"
                                            "DRAW" -> "½-½"
                                            else -> "*"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { matchPendingDelete = m },
                                    modifier = Modifier.testTag("home_delete_match_btn_${m.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete Match",
                                        tint = Color(0xFFEF4444)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Announcements
        if (announcements.isNotEmpty()) {
            item {
                HomeSectionHeader(
                    title = "Platform Bulletins",
                    subtitle = "Club updates & upcoming competitive events"
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    announcements.take(2).forEach { ann ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Filled.Campaign,
                                    contentDescription = null,
                                    tint = ChampionshipGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(ann.title, style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        ann.body,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    matchPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { matchPendingDelete = null },
            title = { Text("Delete Match History?") },
            text = {
                Text("Remove \"${target.whiteName} vs ${target.blackName}\" (${target.openingName}) from your history?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMatch(target.id)
                        matchPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                    modifier = Modifier.testTag("confirm_home_delete_match_btn")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { matchPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HomeSectionHeader(
    title: String,
    subtitle: String
) {
    Column {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ArenaModeTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent)
            }
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
