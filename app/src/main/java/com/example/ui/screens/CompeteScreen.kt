package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chess.engine.ChessBoard
import com.example.chess.engine.GameResult
import com.example.chess.engine.GameVariant
import com.example.chess.engine.PieceColor
import com.example.chess.engine.PuzzleLibrary
import com.example.chess.engine.TimeControl
import com.example.data.cloud.CloudTournament
import com.example.data.cloud.LeaderboardEntry
import com.example.data.local.AnnouncementEntity
import com.example.data.local.ClubMemberEntity
import com.example.data.local.MatchHistoryEntity
import com.example.data.local.ModerationReportEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.TournamentEntity
import com.example.data.local.TournamentMatchEntity
import com.example.data.local.TournamentParticipantEntity
import com.example.ui.components.CountryFlag
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.CloudUiState
import com.example.ui.viewmodel.GameSetupConfig
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.PlayOpponentMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.TimeZone

@Composable
fun CompeteScreen(
    mainViewModel: MainViewModel,
    profile: PlayerProfileEntity,
    settings: com.example.data.preferences.UserSettings = com.example.data.preferences.UserSettings(),
    tournaments: List<TournamentEntity>,
    clubMembers: List<ClubMemberEntity>,
    reports: List<ModerationReportEntity>,
    announcements: List<AnnouncementEntity>,
    matches: List<MatchHistoryEntity>,
    onStartTournamentOrChallengeGame: (GameSetupConfig) -> Unit,
    cloudLeaderboard: CloudUiState<List<LeaderboardEntry>>? = null,
    cloudTournaments: CloudUiState<List<CloudTournament>>? = null,
    onOpenOnlineLobby: () -> Unit = {},
    onSyncTournamentToCloud: ((TournamentEntity) -> Unit)? = null
) {
    var tab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Tournaments") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Rankings") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Social") })
            Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Admin") })
        }

        when (tab) {
            0 -> TournamentsTab(
                mainViewModel = mainViewModel,
                profile = profile,
                tournaments = tournaments,
                onPlayTournamentMatch = onStartTournamentOrChallengeGame,
                cloudTournaments = cloudTournaments,
                onOpenOnlineLobby = onOpenOnlineLobby,
                onSyncTournamentToCloud = onSyncTournamentToCloud
            )
            1 -> RankingsTab(
                profile = profile,
                clubMembers = clubMembers,
                cloudLeaderboard = cloudLeaderboard,
                onChallengePlayer = { member ->
                    onStartTournamentOrChallengeGame(
                        GameSetupConfig(
                            opponentMode = PlayOpponentMode.VS_AI,
                            timeControl = settings.effectiveTimeControl(),
                            aiSkillLevel = skillForRating(member.rapidRating),
                            customOpponentName = member.username,
                            customOpponentRating = member.rapidRating,
                            coachDavidEnabled = settings.coachDavidDefault
                        )
                    )
                }
            )
            2 -> SocialTab(
                mainViewModel = mainViewModel,
                clubMembers = clubMembers,
                onChallengePlayer = { member ->
                    onStartTournamentOrChallengeGame(
                        GameSetupConfig(
                            opponentMode = PlayOpponentMode.VS_AI,
                            timeControl = settings.effectiveTimeControl(),
                            aiSkillLevel = skillForRating(member.rapidRating),
                            customOpponentName = member.username,
                            customOpponentRating = member.rapidRating,
                            coachDavidEnabled = settings.coachDavidDefault
                        )
                    )
                }
            )
            else -> AdminTab(
                mainViewModel = mainViewModel,
                clubMembers = clubMembers,
                reports = reports,
                announcements = announcements,
                tournaments = tournaments,
                matches = matches
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TournamentsTab(
    mainViewModel: MainViewModel,
    profile: PlayerProfileEntity,
    tournaments: List<TournamentEntity>,
    onPlayTournamentMatch: (GameSetupConfig) -> Unit,
    cloudTournaments: CloudUiState<List<CloudTournament>>? = null,
    onOpenOnlineLobby: () -> Unit = {},
    onSyncTournamentToCloud: ((TournamentEntity) -> Unit)? = null
) {
    var selectedTournamentId by remember { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val selectedTournament = tournaments.firstOrNull { it.id == selectedTournamentId } ?: tournaments.firstOrNull()
    var detailSubTab by remember(selectedTournament?.id) { mutableIntStateOf(0) } // 0 = Live Tables, 1 = Schedule, 2 = Leaderboard, 3 = History
    val selectedParticipants by if (selectedTournament != null) {
        mainViewModel.observeTournamentParticipants(selectedTournament.id).collectAsStateWithLifecycle(emptyList())
    } else {
        remember { mutableStateOf(emptyList()) }
    }
    val selectedMatches by if (selectedTournament != null) {
        mainViewModel.observeTournamentMatches(selectedTournament.id).collectAsStateWithLifecycle(emptyList())
    } else {
        remember { mutableStateOf(emptyList()) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tournaments_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = ElectricBlue.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Tournament Schedule & Simul Arena", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Multi-player schedules · Win-Based advance · Simultaneous Play & Organize · ${ZoneId.systemDefault().id}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.testTag("create_tournament_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Create")
                        }
                        if (cloudTournaments != null) {
                            Button(
                                onClick = onOpenOnlineLobby,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                modifier = Modifier.testTag("compete_open_online_lobby_btn")
                            ) {
                                Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Online 1v1 Lobby")
                            }
                        }
                    }
                }
            }
        }

        items(tournaments) { t ->
            val isSelected = selectedTournament?.id == t.id
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh
                    else MaterialTheme.colorScheme.surfaceContainer
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().clickable { selectedTournamentId = t.id }
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${t.systemType} · ${if (t.variant == GameVariant.FISCHER960.name) "Chess960" else "Standard"} · ${t.timeControlLabel} · Rd ${t.currentRound}/${t.maxRounds}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = t.scheduleText,
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricBlue
                            )
                            Text(
                                "Prize: ${t.prizeText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampionshipGold
                            )
                        }
                        Surface(
                            color = when (t.status) {
                                "ACTIVE" -> EmeraldPrimary.copy(alpha = 0.2f)
                                "COMPLETED" -> ChampionshipGold.copy(alpha = 0.2f)
                                else -> ElectricBlue.copy(alpha = 0.2f)
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = t.status,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                "${t.playerCount} Players",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        if (t.scoringMode == "WIN_ADVANCE") {
                            Surface(color = ChampionshipGold.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    "Win-Based (3 pts/W)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampionshipGold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (t.simultaneousMode) {
                            Surface(color = EmeraldPrimary.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    if (t.multiPlayerSimul) "Simultaneous + Multi-Board Simul" else "Simultaneous Organize + Play",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldPrimary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (t.status != "COMPLETED" || onSyncTournamentToCloud != null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (t.status != "COMPLETED") {
                                if (!t.isRegistered) {
                                    Button(
                                        onClick = {
                                            selectedTournamentId = t.id
                                            mainViewModel.toggleTournamentRegistration(t.id)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                                    ) { Text("Register & Start") }
                                } else {
                                    OutlinedButton(onClick = { mainViewModel.toggleTournamentRegistration(t.id) }) {
                                        Text("Withdraw")
                                    }
                                }
                            }
                            if (onSyncTournamentToCloud != null) {
                                OutlinedButton(
                                    onClick = { onSyncTournamentToCloud(t) },
                                    modifier = Modifier.testTag("sync_tournament_cloud_${t.id}")
                                ) {
                                    Icon(Icons.Filled.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Publish Cloud")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedTournament != null) {
            tournamentDetailItems(
                tournament = selectedTournament,
                profile = profile,
                participants = selectedParticipants,
                matches = selectedMatches,
                allTournaments = tournaments,
                detailSubTab = detailSubTab,
                onSelectSubTab = { detailSubTab = it },
                onSelectTournament = { tId -> selectedTournamentId = tId },
                mainViewModel = mainViewModel,
                onPlayRound = onPlayTournamentMatch
            )
        }

        val completedTournaments = tournaments.filter { it.status == "COMPLETED" }
        if (completedTournaments.isNotEmpty()) {
            item(key = "completed_tournaments_archive_hdr") {
                Surface(
                    color = ChampionshipGold.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("completed_tournaments_section")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = ChampionshipGold)
                        Text(
                            "Tournament History Archive (${completedTournaments.size} Completed)",
                            style = MaterialTheme.typography.titleSmall,
                            color = ChampionshipGold
                        )
                    }
                }
            }
            items(completedTournaments, key = { "completed_arch_${it.id}" }) { ct ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        selectedTournamentId = ct.id
                        detailSubTab = 3
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ct.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${ct.systemType} · ${ct.maxRounds} Rounds · ${ct.playerCount} Players · ${ct.prizeText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(onClick = {
                            selectedTournamentId = ct.id
                            detailSubTab = 3
                        }) {
                            Text("View")
                        }
                    }
                }
            }
        }

        if (cloudTournaments != null) {
            item(key = "cloud_tournaments_hdr") {
                Surface(
                    color = EmeraldPrimary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("cloud_tournaments_section")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.CloudDone, contentDescription = null, tint = EmeraldPrimary)
                        Column {
                            Text("Live Cloud Tournaments (Firestore)", style = MaterialTheme.typography.titleSmall, color = EmeraldPrimary)
                            Text("Public tournament standings synced across players", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            when (cloudTournaments) {
                is CloudUiState.Loading -> {
                    item(key = "cloud_tournaments_loading") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Loading cloud tournaments...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is CloudUiState.Error -> {
                    item(key = "cloud_tournaments_error") {
                        Text(cloudTournaments.message, style = MaterialTheme.typography.bodySmall, color = CrimsonRed)
                    }
                }
                is CloudUiState.Success -> {
                    if (cloudTournaments.data.isEmpty()) {
                        item(key = "cloud_tournaments_empty") {
                            Text(
                                "No cloud tournaments published yet. Tap \"Publish Cloud\" on any tournament above!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(cloudTournaments.data, key = { "cloud_t_${it.docId}" }) { ct ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(ct.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        Surface(color = ChampionshipGold.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                text = ct.status,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ChampionshipGold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Host: ${ct.ownerName} · ${ct.systemType} · ${ct.timeControlLabel} · Rd ${ct.currentRound}/${ct.maxRounds}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (ct.topStandings.isNotEmpty()) {
                                        Text(
                                            text = "Standings: ${ct.topStandings.take(3).joinToString(" | ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldPrimary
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

    if (showCreateDialog) {
        CreateTournamentDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { req ->
                mainViewModel.createTournament(
                    title = req.title,
                    systemType = req.systemType,
                    variant = req.variant,
                    timeControlLabel = req.timeControlLabel,
                    maxRounds = req.maxRounds,
                    scoringMode = req.scoringMode,
                    simultaneousMode = req.simultaneousMode,
                    multiPlayerSimul = req.multiPlayerSimul,
                    desiredPlayerCount = req.playerCount,
                    customPlayers = req.customPlayers,
                    startDelayMinutes = req.startDelayMinutes,
                    roundIntervalMinutes = req.roundIntervalMinutes,
                    includeSelf = true
                )
                showCreateDialog = false
            }
        )
    }
}

private fun launchTournamentTable(
    tournament: TournamentEntity,
    match: TournamentMatchEntity,
    profile: PlayerProfileEntity,
    onPlayRound: (GameSetupConfig) -> Unit
) {
    val isWhite = match.whitePlayer == profile.username
    val oppName = if (isWhite) match.blackPlayer else match.whitePlayer
    val oppRating = if (isWhite) match.blackRating else match.whiteRating
    val tc = TimeControl.fromLabel(tournament.timeControlLabel)
    val variant = if (tournament.variant == GameVariant.FISCHER960.name) GameVariant.FISCHER960 else GameVariant.STANDARD
    val hasLiveProgress = match.movesSanCsv.isNotBlank()
    onPlayRound(
        GameSetupConfig(
            opponentMode = PlayOpponentMode.TOURNAMENT,
            variant = variant,
            timeControl = tc,
            aiSkillLevel = skillForRating(oppRating),
            chosenColor = if (isWhite) PieceColor.WHITE else PieceColor.BLACK,
            customOpponentName = oppName,
            customOpponentRating = oppRating,
            tournamentId = tournament.id,
            tournamentMatchId = match.id,
            initialFen = if (hasLiveProgress || (match.boardFen.isNotBlank() && match.boardFen != ChessBoard.STANDARD_FEN)) {
                match.boardFen
            } else null,
            initialSanMoves = emptyList(),
            initialWhiteTimeMs = if (hasLiveProgress && !tc.isUntimed) match.whiteTimeMs else null,
            initialBlackTimeMs = if (hasLiveProgress && !tc.isUntimed) match.blackTimeMs else null
        )
    )
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.tournamentDetailItems(
    tournament: TournamentEntity,
    profile: PlayerProfileEntity,
    participants: List<TournamentParticipantEntity>,
    matches: List<TournamentMatchEntity>,
    allTournaments: List<TournamentEntity>,
    detailSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    onSelectTournament: (Long) -> Unit,
    mainViewModel: MainViewModel,
    onPlayRound: (GameSetupConfig) -> Unit
) {
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    val currentRoundMatches = matches.filter { it.roundNumber == tournament.currentRound }
    val humanPendingMatches = currentRoundMatches.filter {
        it.result == "PENDING" &&
            (it.isHumanTable || it.whitePlayer == profile.username || it.blackPlayer == profile.username)
    }
    val primaryHumanMatch = humanPendingMatches.firstOrNull()
    val canOrganizeHere = tournament.simultaneousMode || tournament.multiPlayerSimul
    val hasAnyPendingTables = currentRoundMatches.any { it.result == "PENDING" }

    item(key = "t_detail_hdr_${tournament.id}") {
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tournament.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = buildString {
                                append("Rd ${tournament.currentRound}/${tournament.maxRounds}")
                                append(" · ${participants.size} Players")
                                if (tournament.scoringMode == "WIN_ADVANCE") append(" · Win-Based (3 pts/W)")
                                if (tournament.multiPlayerSimul) append(" · Multi-Board Simul")
                                else if (tournament.simultaneousMode) append(" · Simultaneous")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (primaryHumanMatch != null && tournament.status == "ACTIVE") {
                        Button(
                            onClick = { launchTournamentTable(tournament, primaryHumanMatch, profile, onPlayRound) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            modifier = Modifier.testTag("play_tournament_round_btn")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (humanPendingMatches.size > 1) "Play Table #${primaryHumanMatch.tableNumber}"
                                else "Play Rd ${tournament.currentRound}"
                            )
                        }
                    }
                }

                // Detail Sub-tabs: Live Tables | Schedule | Leaderboard | History
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = detailSubTab == 0,
                            onClick = { onSelectSubTab(0) },
                            label = { Text("Tables (${currentRoundMatches.size})") },
                            modifier = Modifier.testTag("tournament_subtab_tables")
                        )
                    }
                    item {
                        FilterChip(
                            selected = detailSubTab == 1,
                            onClick = { onSelectSubTab(1) },
                            label = { Text("Schedule (${tournament.maxRounds} Rds)") },
                            modifier = Modifier.testTag("tournament_subtab_schedule")
                        )
                    }
                    item {
                        FilterChip(
                            selected = detailSubTab == 2,
                            onClick = { onSelectSubTab(2) },
                            label = { Text("Leaderboard") },
                            modifier = Modifier.testTag("tournament_subtab_leaderboard")
                        )
                    }
                    item {
                        FilterChip(
                            selected = detailSubTab == 3,
                            onClick = { onSelectSubTab(3) },
                            label = { Text("History") },
                            modifier = Modifier.testTag("tournament_subtab_history")
                        )
                    }
                }
            }
        }
    }

    when (detailSubTab) {
        0 -> {
            if (tournament.status == "ACTIVE") {
                item(key = "t_autopair_banner_${tournament.id}") {
                    Surface(
                        color = ElectricBlue.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("tournament_tables_section")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (canOrganizeHere) "Simultaneous Organizer & Auto-Pairing" else "Automatic Swiss / Bracket Pairing",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ElectricBlue
                                    )
                                    Text(
                                        text = if (tournament.currentRound >= tournament.maxRounds) {
                                            "Final round active — finish or adjudicate tables to crown the champion."
                                        } else {
                                            "Colors & byes balance automatically when advancing to Round ${tournament.currentRound + 1}."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { mainViewModel.resolveAllPendingTablesAndAdvance(tournament.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                    modifier = Modifier.weight(1f).testTag("tournament_auto_pair_btn")
                                ) {
                                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (tournament.currentRound >= tournament.maxRounds) "Finish & Crown Winner"
                                        else "Auto-Pair & Advance Round"
                                    )
                                }
                                if (canOrganizeHere && hasAnyPendingTables) {
                                    FilledTonalButton(
                                        onClick = { mainViewModel.resolveAllPendingTablesAndAdvance(tournament.id) },
                                        modifier = Modifier.testTag("org_advance_round_btn")
                                    ) {
                                        Icon(Icons.Filled.FastForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Next Rd")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (currentRoundMatches.isEmpty()) {
                item(key = "t_tables_empty_${tournament.id}") {
                    Text(
                        "No pairings active yet. Register or advance round to generate tables.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("tournament_tables_section")
                    )
                }
            } else {
                items(currentRoundMatches, key = { "t_tbl_${it.id}" }) { m ->
                    val isHumanMatch = m.isHumanTable || m.whitePlayer == profile.username || m.blackPlayer == profile.username
                    val isPending = m.result == "PENDING"
                    val schedStr = Instant.ofEpochMilli(m.scheduledAtMs)
                        .atZone(ZoneId.systemDefault())
                        .format(timeFormatter)
                    val movePlies = if (m.movesSanCsv.isBlank()) 0 else m.movesSanCsv.split("|").count { it.isNotBlank() }

                    Surface(
                        color = if (isHumanMatch && isPending) EmeraldPrimary.copy(alpha = 0.11f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("tournament_table_card_${m.tableNumber}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Table #${m.tableNumber}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ChampionshipGold
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(5.dp)
                                    ) {
                                        Text(
                                            text = m.bracketGroup,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = schedStr,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = when (m.result) {
                                        "WHITE_WIN" -> "1-0"
                                        "BLACK_WIN" -> "0-1"
                                        "DRAW" -> "½-½"
                                        else -> if (movePlies > 0) "Paused ($movePlies plies)" else "Live"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isPending) EmeraldPrimary else ChampionshipGold
                                )
                            }

                            Text(
                                text = "${m.whitePlayer} (${m.whiteRating}) vs ${m.blackPlayer} (${m.blackRating})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )

                            if (isPending && tournament.status == "ACTIVE") {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isHumanMatch) {
                                        Button(
                                            onClick = { launchTournamentTable(tournament, m, profile, onPlayRound) },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("play_tournament_table_${m.tableNumber}")
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (movePlies > 0) "Resume Board" else "Play Board #${m.tableNumber}")
                                        }
                                    }
                                    if (canOrganizeHere) {
                                        FilledTonalButton(
                                            onClick = { mainViewModel.resolveTournamentTable(tournament.id, m.id, null) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("org_resolve_auto_${m.id}")
                                        ) { Text("Auto") }
                                        OutlinedButton(
                                            onClick = { mainViewModel.resolveTournamentTable(tournament.id, m.id, GameResult.WHITE_WIN) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("org_resolve_w_${m.id}")
                                        ) { Text("1-0") }
                                        OutlinedButton(
                                            onClick = { mainViewModel.resolveTournamentTable(tournament.id, m.id, GameResult.DRAW) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("org_resolve_d_${m.id}")
                                        ) { Text("½-½") }
                                        OutlinedButton(
                                            onClick = { mainViewModel.resolveTournamentTable(tournament.id, m.id, GameResult.BLACK_WIN) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("org_resolve_b_${m.id}")
                                        ) { Text("0-1") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        1 -> {
            item(key = "t_sched_hdr_${tournament.id}") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("tournament_schedule_section")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                        Text("Tournament Round Schedule (${tournament.maxRounds} Rounds)", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
            val baseStart = if (tournament.startTimeMs > 0L) tournament.startTimeMs else tournament.createdAtMs
            val intervalMs = tournament.roundIntervalMinutes.coerceAtLeast(5) * 60_000L
            items((1..tournament.maxRounds).toList(), key = { "t_sched_${tournament.id}_$it" }) { roundNum ->
                val rdMatches = matches.filter { it.roundNumber == roundNum }
                val rdAtMs = baseStart + ((roundNum - 1) * intervalMs)
                val rdTime = Instant.ofEpochMilli(rdAtMs).atZone(ZoneId.systemDefault()).format(timeFormatter)
                val rdStatus = when {
                    roundNum < tournament.currentRound || (roundNum == tournament.currentRound && tournament.status == "COMPLETED") -> "Completed"
                    roundNum == tournament.currentRound -> "Live Now"
                    else -> "Scheduled"
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("schedule_round_$roundNum")
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                                Text("Round $roundNum · $rdTime", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                text = rdStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = when (rdStatus) {
                                    "Live Now" -> EmeraldPrimary
                                    "Completed" -> ChampionshipGold
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (rdMatches.isEmpty()) {
                            Text(
                                text = "Pairings generated by ${if (tournament.scoringMode == "WIN_ADVANCE") "Win-Based Winners Bracket" else tournament.systemType} after Rd ${roundNum - 1}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            rdMatches.forEach { m ->
                                val resStr = when (m.result) {
                                    "WHITE_WIN" -> "1-0"
                                    "BLACK_WIN" -> "0-1"
                                    "DRAW" -> "½-½"
                                    else -> "Pending"
                                }
                                Text(
                                    text = "T${m.tableNumber} [${m.bracketGroup}]: ${m.whitePlayer} vs ${m.blackPlayer} · $resStr",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }

        2 -> {
            val rankedParticipants = participants.sortedWith(
                compareByDescending<TournamentParticipantEntity> { it.pointsTimesTwo }
                    .thenByDescending { it.wins }
                    .thenByDescending { it.buchholzTimesTwo }
                    .thenByDescending { it.rating }
            )
            item(key = "t_standings_hdr_${tournament.id}") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("tournament_standings_section")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ChampionshipGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (tournament.status == "COMPLETED") "Final Tournament Leaderboard" else "Live Tournament Leaderboard",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
            itemsIndexed(rankedParticipants, key = { _, p -> "t_part_${p.id}" }) { idx, p ->
                val ptsStr = if (p.pointsTimesTwo % 2 == 0) "${p.pointsTimesTwo / 2}" else "${p.pointsTimesTwo / 2}.5"
                val bhStr = if (p.buchholzTimesTwo % 2 == 0) "${p.buchholzTimesTwo / 2}" else "${p.buchholzTimesTwo / 2}.5"
                Surface(
                    color = if (idx == 0) ChampionshipGold.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("leaderboard_row_$idx")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${idx + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (idx < 3) ChampionshipGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(30.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${CountryFlag.emoji(p.countryCode)} ${p.playerName}",
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (p.isHuman) {
                                        Spacer(Modifier.width(6.dp))
                                        Text("(You)", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                                    }
                                }
                                Text(
                                    text = "Elo ${p.rating} · ${p.wins}W-${p.draws}D-${p.losses}L",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "$ptsStr pts · BH $bhStr",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = ChampionshipGold
                        )
                    }
                }
            }
        }

        else -> {
            val completedRounds = matches
                .filter { it.result != "PENDING" }
                .groupBy { it.roundNumber }
                .toSortedMap(compareByDescending { it })

            item(key = "t_hist_hdr_${tournament.id}") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("tournament_history_section")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = ChampionshipGold, modifier = Modifier.size(18.dp))
                        Column {
                            Text("Round-by-Round Match History", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${matches.count { it.result != "PENDING" }} finished boards in ${tournament.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (completedRounds.isEmpty()) {
                item(key = "t_hist_empty_${tournament.id}") {
                    Text(
                        "Complete or adjudicate round boards to build tournament history.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                completedRounds.forEach { (roundNum, roundMatches) ->
                    item(key = "t_hist_rd_${tournament.id}_$roundNum") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Round $roundNum Results",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldPrimary
                                )
                                roundMatches.forEach { m ->
                                    val scoreLabel = when (m.result) {
                                        "WHITE_WIN" -> "1-0"
                                        "BLACK_WIN" -> "0-1"
                                        "DRAW" -> "½-½"
                                        else -> m.result
                                    }
                                    val vsLabel = if (m.blackPlayer == "BYE") {
                                        "${m.whitePlayer} received BYE (1-0)"
                                    } else {
                                        "T${m.tableNumber}: ${m.whitePlayer} vs ${m.blackPlayer} · $scoreLabel"
                                    }
                                    Text(
                                        text = vsLabel,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val otherFinished = allTournaments.filter { it.status == "COMPLETED" && it.id != tournament.id }
            if (otherFinished.isNotEmpty()) {
                item(key = "t_hist_other_${tournament.id}") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Past Completed Events", style = MaterialTheme.typography.labelLarge, color = ChampionshipGold)
                        otherFinished.forEach { past ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().clickable { onSelectTournament(past.id) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${past.title} (${past.maxRounds} Rds)", style = MaterialTheme.typography.bodyMedium)
                                    Text("Inspect", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class TournamentCreateRequest(
    val title: String,
    val systemType: String,
    val scoringMode: String,
    val variant: GameVariant,
    val timeControlLabel: String,
    val maxRounds: Int,
    val playerCount: Int,
    val customPlayers: List<Pair<String, Int>>,
    val simultaneousMode: Boolean,
    val multiPlayerSimul: Boolean,
    val startDelayMinutes: Int,
    val roundIntervalMinutes: Int
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateTournamentDialog(
    onDismiss: () -> Unit,
    onCreate: (TournamentCreateRequest) -> Unit
) {
    var title by remember { mutableStateOf("Grandmaster Open") }
    var system by remember { mutableStateOf("WIN_ADVANCE") }
    var scoringMode by remember { mutableStateOf("WIN_ADVANCE") }
    var variant by remember { mutableStateOf(GameVariant.STANDARD) }
    var tc by remember { mutableStateOf("5+0") }
    var rounds by remember { mutableIntStateOf(4) }
    var playerCount by remember { mutableIntStateOf(6) }
    var startDelayMin by remember { mutableIntStateOf(0) }
    var roundIntervalMin by remember { mutableIntStateOf(15) }
    var simultaneousMode by remember { mutableStateOf(true) }
    var multiPlayerSimul by remember { mutableStateOf(true) }

    var draftPlayerName by remember { mutableStateOf("") }
    var draftPlayerElo by remember { mutableStateOf("1450") }
    val customPlayers = remember { mutableStateListOf<Pair<String, Int>>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Scheduled Tournament") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tournament Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tournament_title_input")
                )

                Text("Format & Win Rules", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = system == "WIN_ADVANCE",
                        onClick = {
                            system = "WIN_ADVANCE"
                            scoringMode = "WIN_ADVANCE"
                        },
                        label = { Text("Win-Advance") },
                        modifier = Modifier.testTag("system_win_advance_chip")
                    )
                    FilterChip(
                        selected = system == "SWISS",
                        onClick = { system = "SWISS" },
                        label = { Text("Swiss") }
                    )
                    FilterChip(
                        selected = system == "ARENA",
                        onClick = { system = "ARENA" },
                        label = { Text("Arena") }
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = scoringMode == "WIN_ADVANCE",
                        onClick = { scoringMode = "WIN_ADVANCE" },
                        label = { Text("Win-Based (3 pts/W)") },
                        modifier = Modifier.testTag("scoring_win_based_chip")
                    )
                    FilterChip(
                        selected = scoringMode == "CLASSIC",
                        onClick = { scoringMode = "CLASSIC" },
                        label = { Text("Classic (1/0.5)") }
                    )
                }

                HorizontalDivider()

                // Simultaneous Play + Organize Options
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Organize & Play Simultaneously", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "Adjudicate other tables while playing your own",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = simultaneousMode,
                        onCheckedChange = {
                            simultaneousMode = it
                            if (!it) multiPlayerSimul = false
                        },
                        modifier = Modifier.testTag("simultaneous_mode_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Play Multi-Opponents at Once (Simul)", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "Face up to 3 different players concurrently",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = multiPlayerSimul,
                        onCheckedChange = {
                            multiPlayerSimul = it
                            if (it) simultaneousMode = true
                        },
                        modifier = Modifier.testTag("multi_opponent_simul_switch")
                    )
                }

                HorizontalDivider()

                // Multi-Player Roster Builder
                Text("Players ($playerCount total · auto-fills remaining)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(4, 6, 8, 12).forEach { cnt ->
                        FilterChip(
                            selected = playerCount == cnt,
                            onClick = { playerCount = cnt },
                            label = { Text("$cnt Players") },
                            modifier = Modifier.testTag("player_count_$cnt")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = draftPlayerName,
                        onValueChange = { if (it.length <= 20) draftPlayerName = it },
                        label = { Text("Player Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f).testTag("custom_player_name_input")
                    )
                    OutlinedTextField(
                        value = draftPlayerElo,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) draftPlayerElo = it },
                        label = { Text("Elo") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f).testTag("custom_player_elo_input")
                    )
                    FilledTonalButton(
                        onClick = {
                            val clean = draftPlayerName.trim()
                            if (clean.isNotEmpty() && customPlayers.size < playerCount - 1) {
                                val elo = draftPlayerElo.toIntOrNull()?.coerceIn(600, 2600) ?: 1400
                                customPlayers.add(clean to elo)
                                draftPlayerName = ""
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.testTag("add_custom_player_btn")
                    ) { Text("Add") }
                }
                if (customPlayers.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        customPlayers.forEachIndexed { idx, (pName, pElo) ->
                            FilterChip(
                                selected = true,
                                onClick = { customPlayers.removeAt(idx) },
                                label = { Text("$pName ($pElo) ✕") }
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Schedule & Time Control
                Text("Schedule & Time Control", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Start Now", 15 to "+15m", 60 to "+1h").forEach { (delayM, lbl) ->
                        FilterChip(
                            selected = startDelayMin == delayM,
                            onClick = { startDelayMin = delayM },
                            label = { Text(lbl) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(10, 15, 30).forEach { intervalM ->
                        FilterChip(
                            selected = roundIntervalMin == intervalM,
                            onClick = { roundIntervalMin = intervalM },
                            label = { Text("Every ${intervalM}m") }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = variant == GameVariant.STANDARD, onClick = { variant = GameVariant.STANDARD }, label = { Text("Standard") })
                    FilterChip(selected = variant == GameVariant.FISCHER960, onClick = { variant = GameVariant.FISCHER960 }, label = { Text("Chess960") })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("3+2", "5+0", "10+0", "Untimed").forEach { preset ->
                        FilterChip(selected = tc == preset, onClick = { tc = preset }, label = { Text(preset) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(3, 4, 5).forEach { r ->
                        FilterChip(selected = rounds == r, onClick = { rounds = r }, label = { Text("$r Rds") })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        TournamentCreateRequest(
                            title = title,
                            systemType = system,
                            scoringMode = scoringMode,
                            variant = variant,
                            timeControlLabel = tc,
                            maxRounds = rounds,
                            playerCount = playerCount,
                            customPlayers = customPlayers.toList(),
                            simultaneousMode = simultaneousMode,
                            multiPlayerSimul = multiPlayerSimul,
                            startDelayMinutes = startDelayMin,
                            roundIntervalMinutes = roundIntervalMin
                        )
                    )
                },
                modifier = Modifier.testTag("launch_tournament_btn")
            ) { Text("Launch") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RankingsTab(
    profile: PlayerProfileEntity,
    clubMembers: List<ClubMemberEntity>,
    cloudLeaderboard: CloudUiState<List<LeaderboardEntry>>? = null,
    onChallengePlayer: (ClubMemberEntity) -> Unit
) {
    var formatFilter by remember { mutableStateOf("RAPID") }
    var periodFilter by remember { mutableStateOf("ALL_TIME") }
    var countryFilter by remember { mutableStateOf("WORLD") }

    val availableCountries = remember(clubMembers) {
        listOf("WORLD") + clubMembers.map { it.countryCode }.distinct().sorted()
    }

    val filtered = remember(clubMembers, formatFilter, periodFilter, countryFilter) {
        clubMembers.filter { !it.isBanned }
            .filter { countryFilter == "WORLD" || it.countryCode == countryFilter }
            .sortedByDescending { m ->
                when (periodFilter) {
                    "WEEKLY" -> m.weeklyGain
                    "MONTHLY" -> m.monthlyGain
                    else -> when (formatFilter) {
                        "BULLET" -> m.bulletRating
                        "BLITZ" -> m.blitzRating
                        "CLASSICAL" -> m.classicalRating
                        "FISCHER960" -> m.fischerRating
                        "PUZZLES" -> m.puzzleRating
                        else -> m.rapidRating
                    }
                }
            }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("BULLET", "BLITZ", "RAPID", "CLASSICAL", "FISCHER960", "PUZZLES")) { fmt ->
                    FilterChip(
                        selected = formatFilter == fmt,
                        onClick = { formatFilter = fmt },
                        label = { Text(fmt.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("ALL_TIME" to "World Rating", "WEEKLY" to "Weekly Gain", "MONTHLY" to "Monthly Gain")) { (k, lbl) ->
                    FilterChip(selected = periodFilter == k, onClick = { periodFilter = k }, label = { Text(lbl) })
                }
                items(availableCountries) { code ->
                    FilterChip(
                        selected = countryFilter == code,
                        onClick = { countryFilter = code },
                        label = { Text(if (code == "WORLD") "Global" else "${CountryFlag.emoji(code)} $code") }
                    )
                }
            }
        }

        if (cloudLeaderboard != null) {
            item(key = "cloud_lb_hdr") {
                Surface(
                    color = EmeraldPrimary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("cloud_leaderboard_section")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Public, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                        Column {
                            Text("Live Global Cloud Leaderboard (Firestore)", style = MaterialTheme.typography.titleSmall, color = EmeraldPrimary)
                            Text("Real players synced from Firebase server", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            when (cloudLeaderboard) {
                is CloudUiState.Loading -> {
                    item(key = "cloud_lb_loading") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Syncing global leaderboard...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is CloudUiState.Error -> {
                    item(key = "cloud_lb_error") {
                        Text(cloudLeaderboard.message, style = MaterialTheme.typography.bodySmall, color = CrimsonRed)
                    }
                }
                is CloudUiState.Success -> {
                    val sortedCloud = cloudLeaderboard.data
                        .filter { countryFilter == "WORLD" || it.countryCode.equals(countryFilter, ignoreCase = true) }
                        .sortedByDescending { entry ->
                            when (formatFilter) {
                                "BULLET" -> entry.bulletRating
                                "BLITZ" -> entry.blitzRating
                                "CLASSICAL" -> entry.classicalRating
                                "FISCHER960" -> entry.fischerRating
                                "PUZZLES" -> entry.puzzleRating
                                else -> entry.rapidRating
                            }
                        }
                    if (sortedCloud.isEmpty()) {
                        item(key = "cloud_lb_empty") {
                            Text(
                                "No public cloud rankings yet for this filter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        itemsIndexed(sortedCloud, key = { _, e -> "cloud_lb_${e.uid}" }) { idx, entry ->
                            val elo = when (formatFilter) {
                                "BULLET" -> entry.bulletRating
                                "BLITZ" -> entry.blitzRating
                                "CLASSICAL" -> entry.classicalRating
                                "FISCHER960" -> entry.fischerRating
                                "PUZZLES" -> entry.puzzleRating
                                else -> entry.rapidRating
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "#${idx + 1}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (idx < 3) ChampionshipGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(34.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "${CountryFlag.emoji(entry.countryCode)} ${entry.username}",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = "${entry.totalWins} wins · ${entry.totalMatches} matches",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = "$elo",
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = EmeraldPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item(key = "club_lb_divider_hdr") {
                Spacer(Modifier.height(4.dp))
                Text("International Club Roster & Bots", style = MaterialTheme.typography.titleSmall, color = ChampionshipGold)
            }
        }

        itemsIndexed(filtered) { idx, m ->
            val scoreVal = when (periodFilter) {
                "WEEKLY" -> "+${m.weeklyGain}"
                "MONTHLY" -> "+${m.monthlyGain}"
                else -> when (formatFilter) {
                    "BULLET" -> "${m.bulletRating}"
                    "BLITZ" -> "${m.blitzRating}"
                    "CLASSICAL" -> "${m.classicalRating}"
                    "FISCHER960" -> "${m.fischerRating}"
                    "PUZZLES" -> "${m.puzzleRating}"
                    else -> "${m.rapidRating}"
                }
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Text(
                            text = "#${idx + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (idx < 3) ChampionshipGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(34.dp)
                        )
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(color = ChampionshipGold.copy(alpha = 0.18f), shape = RoundedCornerShape(4.dp)) {
                                    Text(m.title, style = MaterialTheme.typography.labelSmall, color = ChampionshipGold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                }
                                Text("${CountryFlag.emoji(m.countryCode)} ${m.username}", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                "${m.status} · ${m.gamesPlayed} games",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = scoreVal,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = EmeraldPrimary
                        )
                        FilledTonalButton(onClick = { onChallengePlayer(m) }) {
                            Text("Play")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SocialTab(
    mainViewModel: MainViewModel,
    clubMembers: List<ClubMemberEntity>,
    onChallengePlayer: (ClubMemberEntity) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var reportTarget by remember { mutableStateOf<ClubMemberEntity?>(null) }

    val activeRoster = remember(clubMembers, search) {
        clubMembers.filter { !it.isBanned && (search.isBlank() || it.username.contains(search, ignoreCase = true)) }
    }
    val requests = remember(clubMembers) { clubMembers.filter { it.isFriendRequestPending && !it.isBanned } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search players") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (requests.isNotEmpty()) {
            item {
                Text("Friend Requests (${requests.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(requests) { req ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${CountryFlag.emoji(req.countryCode)} ${req.username} (${req.rapidRating})", style = MaterialTheme.typography.titleMedium)
                        Button(onClick = { mainViewModel.acceptFriendRequest(req.id) }) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Accept")
                        }
                    }
                }
            }
        }

        item {
            Text("International Club Roster", style = MaterialTheme.typography.titleMedium)
        }
        items(activeRoster) { m ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (m.status) {
                                            "ONLINE" -> EmeraldPrimary
                                            "IN_GAME" -> ChampionshipGold
                                            else -> Color.Gray
                                        }
                                    )
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("${CountryFlag.emoji(m.countryCode)} ${m.username}", style = MaterialTheme.typography.titleMedium)
                        }
                        Text("Rapid ${m.rapidRating}", style = MaterialTheme.typography.labelMedium, color = EmeraldPrimary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(onClick = { onChallengePlayer(m) }) {
                            Icon(Icons.Filled.SportsEsports, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Challenge")
                        }
                        OutlinedButton(onClick = { mainViewModel.toggleFriend(m.id) }) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (m.isFriend) "Friend" else "Add")
                        }
                        IconButton(onClick = { mainViewModel.toggleFollow(m.id) }) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = "Follow Player",
                                tint = if (m.isFollowing) ChampionshipGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { reportTarget = m }) {
                            Icon(Icons.Filled.Report, contentDescription = "Report Player", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    reportTarget?.let { target ->
        var reason by remember { mutableStateOf("Engine Assistance Suspicion") }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reportTarget = null },
            title = { Text("Report ${target.username}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Fair-play reports are reviewed cautiously alongside multiple games; no player is flagged automatically on single signals.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    listOf("Engine Assistance Suspicion", "Stalling / Sandbagging", "Abusive Chat").forEach { r ->
                        FilterChip(selected = reason == r, onClick = { reason = r }, label = { Text(r) })
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text("Details (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    mainViewModel.submitReport(target.username, reason, details)
                    reportTarget = null
                }) { Text("Submit Report") }
            },
            dismissButton = {
                TextButton(onClick = { reportTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminTab(
    mainViewModel: MainViewModel,
    clubMembers: List<ClubMemberEntity>,
    reports: List<ModerationReportEntity>,
    announcements: List<AnnouncementEntity>,
    tournaments: List<TournamentEntity>,
    matches: List<MatchHistoryEntity>
) {
    var annTitle by remember { mutableStateOf("") }
    var annBody by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = ChampionshipGold)
                Spacer(Modifier.width(8.dp))
                Text("Administrator & Moderation Console", style = MaterialTheme.typography.titleLarge)
            }
        }

        // System Health & Platform Stats
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("System Health & Metrics", style = MaterialTheme.typography.titleMedium)
                    Text("Database: Room SQLite (Healthy) · Daily Puzzles: ${PuzzleLibrary.ALL_PUZZLES.size} verified", style = MaterialTheme.typography.bodyMedium)
                    Text("Club Players: ${clubMembers.size} · Matches Saved: ${matches.size} · Tournaments: ${tournaments.size}", style = MaterialTheme.typography.bodyMedium)
                    Text("Timezone: ${TimeZone.getDefault().id}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Publish Announcement
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Publish Platform Announcement", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = annTitle, onValueChange = { annTitle = it }, label = { Text("Headline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = annBody, onValueChange = { annBody = it }, label = { Text("Announcement body") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (annTitle.isNotBlank() && annBody.isNotBlank()) {
                                mainViewModel.publishAnnouncement(annTitle, annBody, "HIGH")
                                annTitle = ""
                                annBody = ""
                            }
                        }
                    ) { Text("Publish") }
                }
            }
        }

        if (announcements.isNotEmpty()) {
            item { Text("Active Announcements (${announcements.size})", style = MaterialTheme.typography.titleMedium) }
            items(announcements) { ann ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(ann.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        IconButton(onClick = { mainViewModel.deleteAnnouncement(ann.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete Announcement")
                        }
                    }
                }
            }
        }

        // Fair-Play Reports Queue
        item {
            Text("Fair-Play Moderation Reports (${reports.size})", style = MaterialTheme.typography.titleMedium)
            if (reports.isEmpty()) {
                Text("No pending reports.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(reports) { rep ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${rep.targetUsername} · ${rep.reason}", style = MaterialTheme.typography.titleMedium)
                        Text(rep.status, style = MaterialTheme.typography.labelSmall, color = ChampionshipGold)
                    }
                    if (rep.details.isNotBlank()) {
                        Text(rep.details, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (rep.status == "PENDING") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { mainViewModel.updateReportStatus(rep, "RESOLVED") }) { Text("Resolve") }
                            OutlinedButton(onClick = { mainViewModel.updateReportStatus(rep, "DISMISSED") }) { Text("Dismiss") }
                        }
                    }
                }
            }
        }

        // Account Moderation
        item {
            Text("Account Moderation", style = MaterialTheme.typography.titleMedium)
        }
        items(clubMembers) { m ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${m.username} (${m.rapidRating})" + if (m.isBanned) " [SUSPENDED]" else "",
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (m.isBanned) CrimsonRed else MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedButton(onClick = { mainViewModel.toggleBanMember(m.id) }) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (m.isBanned) "Restore" else "Suspend")
                    }
                }
            }
        }
    }
}

private fun skillForRating(rating: Int): Int = when {
    rating < 800 -> 1
    rating < 1050 -> 2
    rating < 1300 -> 3
    rating < 1550 -> 4
    rating < 1800 -> 5
    rating < 2050 -> 6
    rating < 2250 -> 7
    else -> 8
}
