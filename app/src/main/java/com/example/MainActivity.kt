package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.chess.coach.CoachVoiceEngine
import com.example.chess.engine.ChessBoard
import com.example.chess.engine.GameResult
import com.example.chess.engine.GameVariant
import com.example.chess.engine.PieceColor
import com.example.data.ChessSoundPlayer
import com.example.data.bluetooth.BluetoothChessManager
import com.example.data.cloud.FirestoreCloudRepository
import com.example.data.cloud.authStateFlow
import com.example.data.cloud.signOutGoogle
import com.example.data.local.ChessDatabase
import com.example.data.notifications.ChessMoveNotifier
import com.example.data.preferences.AccountMode
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.ChessRepository
import kotlinx.coroutines.launch
import com.example.ui.components.AccountChoiceDialog
import com.example.ui.components.ArenaBackgroundLayer
import com.example.ui.components.BluetoothLobbySheet
import com.example.ui.components.ChessTimerSheetContent
import com.example.ui.components.OnlineLobbySheet
import com.example.ui.components.ThemeStudioSheetContent
import com.example.ui.screens.AnalyzeScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BoardEditorScreen
import com.example.ui.screens.CompeteScreen
import com.example.ui.screens.EndgameScreen
import com.example.ui.screens.FischerChessScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlayScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PuzzlesScreen
import com.example.ui.theme.ArenaBackgroundPreset
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.GrandmasterTheme
import com.example.ui.viewmodel.AnalysisViewModel
import com.example.ui.viewmodel.CloudChessViewModel
import com.example.ui.viewmodel.CloudUiState
import com.example.ui.viewmodel.EndgameViewModel
import com.example.ui.viewmodel.GameSetupConfig
import com.example.ui.viewmodel.GameViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.PlayOpponentMode
import com.example.ui.viewmodel.PuzzleViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

object AppRoutes {
    const val HOME = "home"
    const val PLAY = "play"
    const val FISCHER_960 = "fischer960"
    const val PUZZLES = "puzzles"
    const val ENDGAME = "endgame"
    const val COMPETE = "compete"
    const val ANALYZE = "analyze"
    const val BOARD_EDITOR = "board_editor"
    const val PROFILE = "profile"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val PRIMARY_NAV_ITEMS = listOf(
    NavDestinationItem(AppRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavDestinationItem(AppRoutes.PLAY, "Play", Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports, "nav_play"),
    NavDestinationItem(AppRoutes.FISCHER_960, "960", Icons.Filled.Casino, Icons.Outlined.Casino, "nav_960"),
    NavDestinationItem(AppRoutes.PUZZLES, "Puzzles", Icons.Filled.Extension, Icons.Outlined.Extension, "nav_puzzles"),
    NavDestinationItem(AppRoutes.COMPETE, "Compete", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_compete")
)

private val ALL_RAIL_ITEMS = PRIMARY_NAV_ITEMS + listOf(
    NavDestinationItem(AppRoutes.ENDGAME, "Endgames", Icons.Filled.School, Icons.Outlined.School, "nav_endgame"),
    NavDestinationItem(AppRoutes.ANALYZE, "Analyze", Icons.Filled.Analytics, Icons.Outlined.Analytics, "nav_analyze"),
    NavDestinationItem(AppRoutes.BOARD_EDITOR, "Editor", Icons.Filled.Edit, Icons.Outlined.Edit, "nav_board_editor"),
    NavDestinationItem(AppRoutes.PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
)

class MainActivity : ComponentActivity() {

    private val soundManager by lazy { ChessSoundPlayer() }
    private val moveNotifier by lazy { ChessMoveNotifier(applicationContext) }
    private val settingsStore by lazy { SettingsDataStore(applicationContext) }
    private val chessRepository by lazy {
        ChessRepository(ChessDatabase.getInstance(applicationContext).chessDao())
    }

    private val viewModelFactory by lazy {
        val repository = chessRepository

        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return when {
                    modelClass.isAssignableFrom(MainViewModel::class.java) ->
                        MainViewModel(repository, settingsStore) as T
                    modelClass.isAssignableFrom(GameViewModel::class.java) ->
                        GameViewModel(repository, soundManager, moveNotifier = moveNotifier) as T
                    modelClass.isAssignableFrom(PuzzleViewModel::class.java) ->
                        PuzzleViewModel(repository, soundManager) as T
                    modelClass.isAssignableFrom(EndgameViewModel::class.java) ->
                        EndgameViewModel(soundManager) as T
                    modelClass.isAssignableFrom(AnalysisViewModel::class.java) ->
                        AnalysisViewModel(repository, soundManager) as T
                    else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
        }
    }

    private var bluetoothManager: BluetoothChessManager? = null
    private var coachVoiceEngine: CoachVoiceEngine? = null
    private var openPlayFromNotification by mutableStateOf(false)

    private val mainViewModel: MainViewModel by viewModels { viewModelFactory }
    private val gameViewModel: GameViewModel by viewModels { viewModelFactory }
    private val puzzleViewModel: PuzzleViewModel by viewModels { viewModelFactory }
    private val endgameViewModel: EndgameViewModel by viewModels { viewModelFactory }
    private val analysisViewModel: AnalysisViewModel by viewModels { viewModelFactory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (com.google.firebase.FirebaseApp.getApps(this).isEmpty()) {
            runCatching { com.google.firebase.FirebaseApp.initializeApp(this) }
        }
        if (intent?.getBooleanExtra(ChessMoveNotifier.EXTRA_OPEN_PLAY_ROUTE, false) == true) {
            openPlayFromNotification = true
        }
        soundManager.attachContext(applicationContext)
        val bt = BluetoothChessManager(applicationContext).also { bluetoothManager = it }
        val voice = CoachVoiceEngine(applicationContext).also { coachVoiceEngine = it }
        gameViewModel.attachPlatformServices(bt, voice, moveNotifier)
        endgameViewModel.attachVoiceEngine(voice)

        lifecycleScope.launch {
            settingsStore.settingsFlow.collect { s ->
                soundManager.configure(s.soundVolume, s.soundPack, s.vibrationEnabled)
                moveNotifier.configure(
                    notificationsEnabled = s.backgroundNotificationsEnabled,
                    vibrationEnabled = s.vibrationEnabled
                )
                gameViewModel.syncPreferences(
                    sound = s.soundEnabled,
                    autoQueen = s.autoPromoteQueen,
                    voiceEnabled = s.coachVoiceEnabled,
                    volume = s.soundVolume,
                    pack = s.soundPack,
                    vibration = s.vibrationEnabled,
                    notificationsEnabled = s.backgroundNotificationsEnabled,
                    confirmMove = s.confirmMoveBeforeSending
                )
            }
        }

        setContent {
            val settings by mainViewModel.settings.collectAsStateWithLifecycle()
            val firebaseAuth = remember {
                runCatching {
                    if (com.google.firebase.FirebaseApp.getApps(applicationContext).isEmpty()) {
                        com.google.firebase.FirebaseApp.initializeApp(applicationContext)
                    }
                    Firebase.auth
                }.getOrNull()
            }
            val currentUser by remember(firebaseAuth) {
                firebaseAuth?.authStateFlow() ?: kotlinx.coroutines.flow.flowOf<FirebaseUser?>(null)
            }.collectAsStateWithLifecycle(initialValue = firebaseAuth?.currentUser)

            GrandmasterTheme(
                appTheme = settings.appTheme,
                darkTheme = settings.appTheme.isDark
            ) {
                if (currentUser == null) {
                    LaunchedEffect(Unit) {
                        gameViewModel.attachOnlineRoomBridge(
                            uid = null,
                            onPushMove = { _, _, _, _, _, _, _, _, _, _ -> },
                            onFinishRoom = { _, _, _, _ -> }
                        )
                    }
                    AuthScreen(
                        onAuthSuccess = { }
                    )
                } else {
                    GrandmasterAppShell(
                        mainViewModel = mainViewModel,
                        gameViewModel = gameViewModel,
                        puzzleViewModel = puzzleViewModel,
                        endgameViewModel = endgameViewModel,
                        analysisViewModel = analysisViewModel,
                        bluetoothManager = bt,
                        soundManager = soundManager,
                        moveNotifier = moveNotifier,
                        openPlayFromNotification = openPlayFromNotification,
                        onConsumedNotificationNavigation = { openPlayFromNotification = false },
                        currentUser = currentUser,
                        localRepository = chessRepository
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(ChessMoveNotifier.EXTRA_OPEN_PLAY_ROUTE, false)) {
            openPlayFromNotification = true
        }
    }

    override fun onStart() {
        super.onStart()
        gameViewModel.onAppForegrounded()
    }

    override fun onResume() {
        super.onResume()
        gameViewModel.onAppForegrounded()
    }

    override fun onPause() {
        super.onPause()
        if (isInMultiWindowMode) {
            gameViewModel.onAppBackgrounded()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (isInMultiWindowMode) {
            if (hasFocus) gameViewModel.onAppForegrounded()
            else gameViewModel.onAppBackgrounded()
        }
    }

    override fun onStop() {
        super.onStop()
        gameViewModel.onAppBackgrounded()
    }

    override fun onDestroy() {
        super.onDestroy()
        bluetoothManager?.release()
        coachVoiceEngine?.shutdown()
        soundManager.release()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrandmasterAppShell(
    mainViewModel: MainViewModel,
    gameViewModel: GameViewModel,
    puzzleViewModel: PuzzleViewModel,
    endgameViewModel: EndgameViewModel? = null,
    analysisViewModel: AnalysisViewModel,
    bluetoothManager: BluetoothChessManager? = null,
    soundManager: ChessSoundPlayer? = null,
    moveNotifier: ChessMoveNotifier? = null,
    openPlayFromNotification: Boolean = false,
    onConsumedNotificationNavigation: () -> Unit = {},
    currentUser: FirebaseUser? = null,
    localRepository: ChessRepository? = null
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.HOME

    val profile by mainViewModel.profile.collectAsStateWithLifecycle()
    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val allMatches by mainViewModel.allMatches.collectAsStateWithLifecycle()
    val fischerMatches by mainViewModel.fischerMatches.collectAsStateWithLifecycle()
    val ratingSnapshots by mainViewModel.ratingSnapshots.collectAsStateWithLifecycle()
    val puzzleAttempts by mainViewModel.puzzleAttempts.collectAsStateWithLifecycle()
    val tournaments by mainViewModel.tournaments.collectAsStateWithLifecycle()
    val clubMembers by mainViewModel.clubMembers.collectAsStateWithLifecycle()
    val reports by mainViewModel.reports.collectAsStateWithLifecycle()
    val announcements by mainViewModel.announcements.collectAsStateWithLifecycle()
    val dailyRewardBannerXp by mainViewModel.dailyRewardBannerXp.collectAsStateWithLifecycle()
    val googleAuthNotice by mainViewModel.googleAuthNotice.collectAsStateWithLifecycle()
    val gameState by gameViewModel.state.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val resolvedBtManager = bluetoothManager ?: remember(context) { BluetoothChessManager(context) }
    val resolvedSoundMgr = soundManager ?: remember { ChessSoundPlayer() }
    val resolvedEndgameVm = endgameViewModel ?: remember { EndgameViewModel(resolvedSoundMgr) }
    val resolvedLocalRepo = localRepository ?: remember(context) {
        ChessRepository(ChessDatabase.getInstance(context).chessDao())
    }
    val cloudRepo = remember(context, currentUser?.uid) {
        currentUser?.let { FirestoreCloudRepository(context) }
    }
    val cloudVm: CloudChessViewModel? = if (currentUser != null && cloudRepo != null) {
        viewModel(
            key = "cloud_${currentUser.uid}",
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CloudChessViewModel(
                        cloudRepo = cloudRepo,
                        localRepo = resolvedLocalRepo,
                        currentUserId = currentUser.uid
                    ) as T
                }
            }
        )
    } else null

    val cloudMatchesState = cloudVm?.cloudMatchesState?.collectAsStateWithLifecycle()?.value
    val leaderboardState = cloudVm?.leaderboardState?.collectAsStateWithLifecycle()?.value
    val openRoomsState = cloudVm?.openRoomsState?.collectAsStateWithLifecycle()?.value
    val myRoomsState = cloudVm?.myRoomsState?.collectAsStateWithLifecycle()?.value
    val cloudTournamentsState = cloudVm?.cloudTournamentsState?.collectAsStateWithLifecycle()?.value
    val activeRoomState = cloudVm?.activeRoomState?.collectAsStateWithLifecycle()?.value
    val cloudSyncNotice = cloudVm?.syncNotice?.collectAsStateWithLifecycle()?.value ?: ""
    val isCloudSyncing = cloudVm?.isSyncing?.collectAsStateWithLifecycle()?.value ?: false
    val roomActionError = cloudVm?.roomActionError?.collectAsStateWithLifecycle()?.value
    val isRoomBusy = cloudVm?.isRoomBusy?.collectAsStateWithLifecycle()?.value ?: false

    val credentialManager = remember(context) { CredentialManager.create(context) }
    var lastSyncedMatchDigestMap by remember(currentUser?.uid) { mutableStateOf<Map<Long, String>>(emptyMap()) }
    val cloudMatchDigestById = remember(cloudMatchesState) {
        val list = (cloudMatchesState as? CloudUiState.Success)?.data ?: emptyList()
        list.associate { it.localMatchId to "${it.result}|${it.moveCount}|${it.favourite}|${it.termination}" }
    }
    val cloudSyncedMatchCount = (cloudMatchesState as? CloudUiState.Success)?.data?.size ?: 0

    LaunchedEffect(cloudVm, currentUser?.uid) {
        if (cloudVm != null && currentUser != null) {
            gameViewModel.attachOnlineRoomBridge(
                uid = currentUser.uid,
                onPushMove = { roomId, nextFen, uciCsv, sanCsv, nextTurn, wMs, bMs, result, term, winnerUid ->
                    cloudVm.pushOnlineMove(roomId, nextFen, uciCsv, sanCsv, nextTurn, wMs, bMs, result, term, winnerUid)
                },
                onFinishRoom = { roomId, result, term, winnerUid ->
                    cloudVm.finishOnlineRoom(roomId, result, term, winnerUid)
                }
            )
        }
    }

    LaunchedEffect(activeRoomState, currentUser?.uid) {
        val room = (activeRoomState as? CloudUiState.Success)?.data
        val uid = currentUser?.uid
        if (room != null && uid != null) {
            gameViewModel.onOnlineRoomSnapshotUpdated(room, uid)
        }
    }

    LaunchedEffect(cloudVm, profile, settings.listedOnLeaderboard) {
        cloudVm?.syncProfileNow(profile, settings.listedOnLeaderboard)
    }

    LaunchedEffect(cloudVm, allMatches, cloudMatchesState) {
        if (cloudVm == null || cloudMatchesState !is CloudUiState.Success) return@LaunchedEffect
        allMatches.take(15).forEach { match ->
            val sig = "${match.result}|${match.moveCount}|${match.isFavourite}|${match.termination}"
            if (cloudMatchDigestById[match.id] != sig && lastSyncedMatchDigestMap[match.id] != sig) {
                cloudVm.syncSingleMatch(match)
                lastSyncedMatchDigestMap = lastSyncedMatchDigestMap + (match.id to sig)
            }
        }
    }

    val performGoogleSignOut: () -> Unit = {
        signOutGoogle(
            credentialManager = credentialManager,
            scope = coroutineScope,
            onBeforeSignOut = {
                cloudVm?.selectRoomForPlay(null)
            }
        )
    }

    LaunchedEffect(resolvedBtManager, moveNotifier) {
        gameViewModel.attachPlatformServices(resolvedBtManager, null, moveNotifier)
    }
    LaunchedEffect(settings.soundVolume, settings.soundPack) {
        resolvedSoundMgr.configure(settings.soundVolume, settings.soundPack)
    }
    LaunchedEffect(resolvedEndgameVm) {
        resolvedEndgameVm.completionEvents.collect { evt ->
            mainViewModel.recordEndgameCompletion(evt.drillId, evt.stars, evt.movesUsed)
        }
    }
    LaunchedEffect(puzzleViewModel) {
        puzzleViewModel.dailySolvedEvents.collect { epochDay ->
            mainViewModel.recordDailyPuzzleCompleted(epochDay)
        }
    }
    LaunchedEffect(puzzleViewModel) {
        puzzleViewModel.streakRunScoreEvents.collect { score ->
            mainViewModel.recordDailyStreakRun(score)
        }
    }
    LaunchedEffect(puzzleViewModel) {
        puzzleViewModel.rushScoreEvents.collect { score ->
            mainViewModel.recordPuzzleRushScore(score)
        }
    }
    LaunchedEffect(puzzleViewModel) {
        puzzleViewModel.survivalScoreEvents.collect { score ->
            mainViewModel.recordPuzzleSurvivalScore(score)
        }
    }

    var showThemeStudioSheet by remember { mutableStateOf(false) }
    var showBluetoothLobbySheet by remember { mutableStateOf(false) }
    var showOnlineLobbySheet by remember { mutableStateOf(false) }
    var showChessTimerSheet by remember { mutableStateOf(false) }
    var themeStudioInitialTab by remember { mutableIntStateOf(0) }
    var boardEditorSeedFen by remember { mutableStateOf(ChessBoard.STANDARD_FEN) }
    var boardEditorSeedPgn by remember { mutableStateOf("") }
    val openThemeStudio: (Int) -> Unit = { tabIdx ->
        themeStudioInitialTab = tabIdx.coerceIn(0, 1)
        showThemeStudioSheet = true
    }

    val achievements = remember(profile) { mainViewModel.achievementsFor(profile) }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(openPlayFromNotification) {
        if (openPlayFromNotification) {
            navigateTo(AppRoutes.PLAY)
            onConsumedNotificationNavigation()
        }
    }

    LaunchedEffect(gameState.restoredFromCheckpoint) {
        if (gameState.restoredFromCheckpoint) {
            navigateTo(AppRoutes.PLAY)
            gameViewModel.clearRestoredFlag()
        }
    }

    val openHistory: () -> Unit = {
        mainViewModel.openProfileTab(1)
        navigateTo(AppRoutes.PROFILE)
    }

    val routeTitle = when (currentRoute) {
        AppRoutes.HOME -> stringResource(R.string.app_name)
        AppRoutes.PLAY -> "Play Chess"
        AppRoutes.FISCHER_960 -> "Fischer Chess 960"
        AppRoutes.PUZZLES -> "Advance Puzzles"
        AppRoutes.ENDGAME -> "Endgame & Tablebase"
        AppRoutes.COMPETE -> "Club & Tournaments"
        AppRoutes.ANALYZE -> "Engine Analysis"
        AppRoutes.BOARD_EDITOR -> "Board & PGN Editor"
        AppRoutes.PROFILE -> "Player Profile"
        else -> stringResource(R.string.app_name)
    }

    val isSecondaryRoute = currentRoute == AppRoutes.ANALYZE ||
        currentRoute == AppRoutes.PROFILE ||
        currentRoute == AppRoutes.ENDGAME ||
        currentRoute == AppRoutes.BOARD_EDITOR

    val isCustomBackgroundActive = settings.backgroundPreset != ArenaBackgroundPreset.SOLID_THEME
    val chromeSurfaceColor = if (isCustomBackgroundActive) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        ArenaBackgroundLayer(
            appTheme = settings.appTheme,
            backgroundPreset = settings.backgroundPreset,
            customGradientStartArgb = settings.customGradientStartArgb,
            customGradientEndArgb = settings.customGradientEndArgb,
            customBackgroundImagePath = settings.customBackgroundImagePath,
            backgroundDimAlpha = settings.backgroundDimAlpha,
            modifier = Modifier.fillMaxSize()
        )
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = chromeSurfaceColor
                ) {
                    Spacer(Modifier.size(12.dp))
                    ALL_RAIL_ITEMS.forEach { item ->
                        val selected = backStackEntry?.destination?.hierarchy?.any { it.route == item.route } == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTo(item.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label
                                )
                            },
                            label = {
                                Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                containerColor = if (isCustomBackgroundActive) Color.Transparent else MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = chromeSurfaceColor,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        navigationIcon = {
                            if (!useRail && isSecondaryRoute) {
                                IconButton(
                                    onClick = { navController.popBackStack() },
                                    modifier = Modifier.testTag("top_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Navigate Back"
                                    )
                                }
                            }
                        },
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = routeTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${profile.rapidRating}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ChampionshipGold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { openThemeStudio(0) },
                                modifier = Modifier.testTag("top_theme_studio_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Palette,
                                    contentDescription = "Themes, Backgrounds & Compare",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (!useRail) {
                                IconButton(
                                    onClick = { navigateTo(AppRoutes.ANALYZE) },
                                    modifier = Modifier.testTag("top_analyze_button")
                                ) {
                                    Icon(
                                        imageVector = if (currentRoute == AppRoutes.ANALYZE) Icons.Filled.Analytics else Icons.Outlined.Analytics,
                                        contentDescription = "Engine Analysis",
                                        tint = if (currentRoute == AppRoutes.ANALYZE) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                IconButton(
                                    onClick = { navigateTo(AppRoutes.PROFILE) },
                                    modifier = Modifier.testTag("top_profile_button")
                                ) {
                                    Icon(
                                        imageVector = if (currentRoute == AppRoutes.PROFILE) Icons.Filled.Person else Icons.Outlined.Person,
                                        contentDescription = "Player Profile and History",
                                        tint = if (currentRoute == AppRoutes.PROFILE) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = chromeSurfaceColor
                        ) {
                            PRIMARY_NAV_ITEMS.forEach { item ->
                                val selected = backStackEntry?.destination?.hierarchy?.any { it.route == item.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = item.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.HOME,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(AppRoutes.HOME) {
                            HomeScreen(
                                profile = profile,
                                settings = settings,
                                recentMatches = allMatches,
                                announcements = announcements,
                                dailyRewardBannerXp = dailyRewardBannerXp,
                                onClaimDailyReward = { mainViewModel.claimDailyLoginReward() },
                                onDismissRewardBanner = { mainViewModel.dismissDailyRewardBanner() },
                                onStartGame = { config ->
                                    gameViewModel.startNewGame(config)
                                    navigateTo(AppRoutes.PLAY)
                                },
                                onOpenFischerHub = { navigateTo(AppRoutes.FISCHER_960) },
                                onOpenDailyPuzzle = {
                                    puzzleViewModel.loadDailyPuzzle()
                                    navigateTo(AppRoutes.PUZZLES)
                                },
                                onOpenDailyStreak = {
                                    puzzleViewModel.startDailyStreakRun()
                                    navigateTo(AppRoutes.PUZZLES)
                                },
                                onOpenMatchAnalysis = { matchId ->
                                    analysisViewModel.loadMatchById(matchId)
                                    navigateTo(AppRoutes.ANALYZE)
                                },
                                onOpenCompete = { navigateTo(AppRoutes.COMPETE) },
                                onOpenHistory = openHistory,
                                onOpenAccountChoice = { mainViewModel.reopenAccountChoice() },
                                onOpenThemeStudio = { tabIdx -> openThemeStudio(tabIdx) },
                                onOpenBluetoothLobby = { showBluetoothLobbySheet = true },
                                onOpenEndgameTrainer = { navigateTo(AppRoutes.ENDGAME) },
                                onOpenLogicalGraphs = {
                                    mainViewModel.openProfileTab(0)
                                    navigateTo(AppRoutes.PROFILE)
                                },
                                onOpenOpeningExplorer = {
                                    analysisViewModel.resetStandardBoard()
                                    navigateTo(AppRoutes.ANALYZE)
                                },
                                onDeleteMatch = { matchId ->
                                    mainViewModel.deleteMatch(matchId)
                                    gameViewModel.detachDeletedMatch(matchId)
                                    cloudVm?.deleteCloudMatch(matchId)
                                },
                                onSaveTimeControlPreference = mainViewModel::saveTimeControlPreference,
                                onSetCoachDavidDefault = mainViewModel::setCoachDavidDefault,
                                onImportAndReviewFen = { fen ->
                                    if (analysisViewModel.importAndReviewFen(fen)) {
                                        navigateTo(AppRoutes.ANALYZE)
                                    }
                                },
                                onPlayFromFen = { fen ->
                                    val parsedColor = ChessBoard.validateAndParseFen(fen).board?.sideToMove ?: PieceColor.WHITE
                                    gameViewModel.startNewGame(
                                        GameSetupConfig(
                                            opponentMode = PlayOpponentMode.VS_AI,
                                            timeControl = settings.effectiveTimeControl(),
                                            chosenColor = parsedColor,
                                            coachDavidEnabled = settings.coachDavidDefault,
                                            initialFen = fen,
                                            isRated = false
                                        )
                                    )
                                    navigateTo(AppRoutes.PLAY)
                                },
                                onOpenChessTimer = { showChessTimerSheet = true },
                                onAdjustUserRating = mainViewModel::adjustPlayerFormatRating,
                                onOpenSettings = {
                                    mainViewModel.openProfileTab(2)
                                    navigateTo(AppRoutes.PROFILE)
                                },
                                onOpenBoardEditor = {
                                    boardEditorSeedFen = ChessBoard.STANDARD_FEN
                                    boardEditorSeedPgn = ""
                                    navigateTo(AppRoutes.BOARD_EDITOR)
                                },
                                onOpenPuzzlesHub = { navigateTo(AppRoutes.PUZZLES) },
                                tournaments = tournaments,
                                onOpenOnlineLobby = { showOnlineLobbySheet = true },
                                isCloudConnected = currentUser != null,
                                cloudSyncStatus = cloudSyncNotice
                            )
                        }

                        composable(AppRoutes.PLAY) {
                            PlayScreen(
                                gameViewModel = gameViewModel,
                                settings = settings,
                                onAnalyzeMatch = { matchId ->
                                    analysisViewModel.loadMatchById(matchId)
                                    navigateTo(AppRoutes.ANALYZE)
                                },
                                onOpenHistory = openHistory,
                                onOpenThemeStudio = { openThemeStudio(0) },
                                onOpenBluetoothLobby = { showBluetoothLobbySheet = true },
                                onToggleCoachVoice = mainViewModel::setCoachVoiceEnabled,
                                onToggleSound = { enabled ->
                                    mainViewModel.updateSettings { it.copy(soundEnabled = enabled) }
                                },
                                onToggleVibration = mainViewModel::setVibrationEnabled,
                                onSaveTimeControlPreference = mainViewModel::saveTimeControlPreference,
                                onSetCoachDavidDefault = mainViewModel::setCoachDavidDefault,
                                playerRapidRating = profile.rapidRating,
                                playerProfile = profile,
                                onAdjustUserRating = mainViewModel::adjustPlayerFormatRating,
                                onRenamePlayer = mainViewModel::updateUsername,
                                onOpenTimerSheet = { showChessTimerSheet = true },
                                onToggleNotationBar = mainViewModel::setShowNotationBar,
                                onToggleShowCoordinates = mainViewModel::setShowCoordinates,
                                onToggleCoordinateFormat = mainViewModel::setUseCoordinateNotation,
                                onSelectNotationDisplayMode = mainViewModel::setNotationDisplayMode,
                                onImportAndReviewFen = { fen ->
                                    if (analysisViewModel.importAndReviewFen(fen)) {
                                        navigateTo(AppRoutes.ANALYZE)
                                    }
                                },
                                onOpenOnlineLobby = { showOnlineLobbySheet = true }
                            )
                        }

                        composable(AppRoutes.FISCHER_960) {
                            FischerChessScreen(
                                profile = profile,
                                fischerMatches = fischerMatches,
                                clubMembers = clubMembers,
                                settings = settings,
                                onStartFischerGame = { config ->
                                    gameViewModel.startNewGame(config)
                                    navigateTo(AppRoutes.PLAY)
                                },
                                onAnalyzePositionFen = { fen, pos ->
                                    analysisViewModel.loadFen(fen, GameVariant.FISCHER960, pos)
                                    navigateTo(AppRoutes.ANALYZE)
                                },
                                onOpenMatchAnalysis = { matchId ->
                                    analysisViewModel.loadMatchById(matchId)
                                    navigateTo(AppRoutes.ANALYZE)
                                },
                                onOpenBluetoothLobby = { showBluetoothLobbySheet = true },
                                onSaveTimeControlPreference = mainViewModel::saveTimeControlPreference,
                                onSetCoachDavidDefault = mainViewModel::setCoachDavidDefault,
                                onToggleNotationBar = mainViewModel::setShowNotationBar,
                                onToggleShowCoordinates = mainViewModel::setShowCoordinates,
                                onToggleCoordinateFormat = mainViewModel::setUseCoordinateNotation
                            )
                        }

                        composable(AppRoutes.PUZZLES) {
                            PuzzlesScreen(
                                puzzleViewModel = puzzleViewModel,
                                profile = profile,
                                attempts = puzzleAttempts,
                                clubMembers = clubMembers,
                                settings = settings,
                                onOpenEndgameTrainer = { navigateTo(AppRoutes.ENDGAME) },
                                onToggleNotationBar = mainViewModel::setShowNotationBar,
                                onToggleShowCoordinates = mainViewModel::setShowCoordinates,
                                onToggleCoordinateFormat = mainViewModel::setUseCoordinateNotation,
                                onSelectNotationDisplayMode = mainViewModel::setNotationDisplayMode
                            )
                        }

                        composable(AppRoutes.ENDGAME) {
                            EndgameScreen(
                                endgameViewModel = resolvedEndgameVm,
                                settings = settings,
                                onToggleNotationBar = mainViewModel::setShowNotationBar,
                                onToggleShowCoordinates = mainViewModel::setShowCoordinates,
                                onToggleCoordinateFormat = mainViewModel::setUseCoordinateNotation,
                                onSelectNotationDisplayMode = mainViewModel::setNotationDisplayMode
                            )
                        }

                        composable(AppRoutes.COMPETE) {
                            CompeteScreen(
                                mainViewModel = mainViewModel,
                                profile = profile,
                                settings = settings,
                                tournaments = tournaments,
                                clubMembers = clubMembers,
                                reports = reports,
                                announcements = announcements,
                                matches = allMatches,
                                onStartTournamentOrChallengeGame = { config ->
                                    gameViewModel.startNewGame(config)
                                    navigateTo(AppRoutes.PLAY)
                                },
                                cloudLeaderboard = leaderboardState,
                                cloudTournaments = cloudTournamentsState,
                                onOpenOnlineLobby = { showOnlineLobbySheet = true },
                                onSyncTournamentToCloud = if (cloudVm != null) {
                                    { tournament -> cloudVm.syncTournament(profile.username, tournament) }
                                } else null
                            )
                        }

                        composable(AppRoutes.ANALYZE) {
                            AnalyzeScreen(
                                analysisViewModel = analysisViewModel,
                                settings = settings,
                                onPlayFromFen = { fen ->
                                    val parsedColor = ChessBoard.validateAndParseFen(fen).board?.sideToMove ?: PieceColor.WHITE
                                    gameViewModel.startNewGame(
                                        GameSetupConfig(
                                            opponentMode = PlayOpponentMode.VS_AI,
                                            timeControl = settings.effectiveTimeControl(),
                                            chosenColor = parsedColor,
                                            coachDavidEnabled = settings.coachDavidDefault,
                                            initialFen = fen,
                                            isRated = false
                                        )
                                    )
                                    navigateTo(AppRoutes.PLAY)
                                },
                                onOpenBoardEditor = { fen, pgn ->
                                    boardEditorSeedFen = fen
                                    boardEditorSeedPgn = pgn
                                    navigateTo(AppRoutes.BOARD_EDITOR)
                                },
                                onToggleNotationBar = mainViewModel::setShowNotationBar,
                                onToggleShowCoordinates = mainViewModel::setShowCoordinates,
                                onToggleCoordinateFormat = mainViewModel::setUseCoordinateNotation,
                                onSelectNotationDisplayMode = mainViewModel::setNotationDisplayMode
                            )
                        }

                        composable(AppRoutes.BOARD_EDITOR) {
                            BoardEditorScreen(
                                settings = settings,
                                initialFen = boardEditorSeedFen,
                                initialPgn = boardEditorSeedPgn,
                                onAnalyzePosition = { startFen, sanMoves, variant, title ->
                                    analysisViewModel.loadGameSequence(
                                        title = title,
                                        startFen = startFen,
                                        sanMoves = sanMoves,
                                        variant = variant
                                    )
                                    navigateTo(AppRoutes.ANALYZE)
                                },
                                onPlayFromFen = { fen ->
                                    val parsedColor = ChessBoard.validateAndParseFen(fen).board?.sideToMove ?: PieceColor.WHITE
                                    gameViewModel.startNewGame(
                                        GameSetupConfig(
                                            opponentMode = PlayOpponentMode.VS_AI,
                                            timeControl = settings.effectiveTimeControl(),
                                            aiSkillLevel = settings.defaultAiSkill,
                                            customOpponentRating = settings.defaultOpponentElo,
                                            chosenColor = parsedColor,
                                            coachDavidEnabled = settings.coachDavidDefault,
                                            initialFen = fen,
                                            isRated = false
                                        )
                                    )
                                    navigateTo(AppRoutes.PLAY)
                                }
                            )
                        }

                        composable(AppRoutes.PROFILE) {
                            ProfileScreen(
                                mainViewModel = mainViewModel,
                                profile = profile,
                                matches = allMatches,
                                ratingSnapshots = ratingSnapshots,
                                achievements = achievements,
                                settings = settings,
                                onOpenMatchAnalysis = { matchId ->
                                    analysisViewModel.loadMatchById(matchId)
                                    navigateTo(AppRoutes.ANALYZE)
                                },
                                onResumeMatch = { match ->
                                    if (gameViewModel.resumeFromMatchHistory(match)) {
                                        navigateTo(AppRoutes.PLAY)
                                    }
                                },
                                onDeleteMatch = { matchId ->
                                    mainViewModel.deleteMatch(matchId)
                                    gameViewModel.detachDeletedMatch(matchId)
                                    cloudVm?.deleteCloudMatch(matchId)
                                },
                                onOpenThemeStudio = { tabIdx -> openThemeStudio(tabIdx) },
                                onPreviewSound = { eff -> resolvedSoundMgr.preview(eff) },
                                puzzleAttempts = puzzleAttempts,
                                cloudUserEmail = currentUser?.email,
                                cloudUserUid = currentUser?.uid,
                                cloudSyncNotice = cloudSyncNotice,
                                isCloudSyncing = isCloudSyncing,
                                cloudSyncedMatchCount = cloudSyncedMatchCount,
                                onToggleLeaderboardListing = { listed ->
                                    mainViewModel.setListedOnLeaderboard(listed)
                                    cloudVm?.syncProfileNow(profile, listed)
                                },
                                onBackupNow = {
                                    cloudVm?.forceFullBackup(
                                        profile = profile,
                                        matches = allMatches,
                                        tournaments = tournaments,
                                        listedOnLeaderboard = settings.listedOnLeaderboard
                                    )
                                },
                                onSignOutGoogle = if (currentUser != null) performGoogleSignOut else null
                            )
                        }
                    }
                }
            }
        }
    }

    if (showThemeStudioSheet) {
        ModalBottomSheet(onDismissRequest = { showThemeStudioSheet = false }) {
            ThemeStudioSheetContent(
                settings = settings,
                ownerName = profile.username,
                ownerRating = profile.rapidRating,
                initialTab = themeStudioInitialTab,
                onSelectAppTheme = mainViewModel::selectAppTheme,
                onSelectBoardTheme = mainViewModel::selectBoardTheme,
                onSelectBoardPattern = mainViewModel::selectBoardPattern,
                onSelectPieceStyle = mainViewModel::selectPieceStyle,
                onSelectBackgroundPreset = mainViewModel::selectBackgroundPreset,
                onUpdateCustomGradient = mainViewModel::updateCustomGradient,
                onUpdateBackgroundDim = mainViewModel::updateBackgroundDim,
                onPickCustomImageUri = { uri -> mainViewModel.saveCustomBackgroundFromUri(context, uri) },
                onClearCustomImage = { mainViewModel.clearCustomBackgroundImage(context) },
                onApplyComparisonSetup = mainViewModel::applyComparisonSetup,
                onClose = { showThemeStudioSheet = false }
            )
        }
    }

    if (showBluetoothLobbySheet) {
        ModalBottomSheet(onDismissRequest = { showBluetoothLobbySheet = false }) {
            BluetoothLobbySheet(
                bluetoothManager = resolvedBtManager,
                connectionState = gameState.btConnectionState,
                statusText = gameState.btStatusText,
                connectedPeer = gameState.btPeerName,
                devices = gameState.btDevices,
                settings = settings,
                onRefreshDevices = gameViewModel::refreshBluetoothDevices,
                onStartDiscovery = gameViewModel::startBluetoothDiscovery,
                onHostMatch = { variant, pos, tc, hostColor, isRated, coachEnabled ->
                    gameViewModel.hostBluetoothMatch(
                        variant = variant,
                        chess960Pos = pos,
                        timeControl = tc,
                        hostColor = hostColor,
                        isRated = isRated,
                        coachEnabled = coachEnabled
                    ) {
                        showBluetoothLobbySheet = false
                        navigateTo(AppRoutes.PLAY)
                    }
                },
                onConnectDevice = { address, coachEnabled ->
                    gameViewModel.connectBluetoothFriend(address, coachEnabled) {
                        showBluetoothLobbySheet = false
                        navigateTo(AppRoutes.PLAY)
                    }
                },
                onDisconnect = gameViewModel::disconnectBluetooth,
                onClose = { showBluetoothLobbySheet = false }
            )
        }
    }

    if (showChessTimerSheet) {
        ModalBottomSheet(onDismissRequest = { showChessTimerSheet = false }) {
            ChessTimerSheetContent(
                initialTimeControl = settings.effectiveTimeControl(),
                onPlaySound = { eff -> resolvedSoundMgr.preview(eff) },
                onUpdateCurrentMatchTimer = if (gameState.result == GameResult.IN_PROGRESS) {
                    { tc ->
                        mainViewModel.saveTimeControlPreference(
                            false,
                            tc.label,
                            tc.initialSeconds / 60,
                            tc.initialSeconds % 60,
                            tc.incrementSeconds
                        )
                        gameViewModel.updateTimeControlForActiveMatch(tc)
                        navigateTo(AppRoutes.PLAY)
                    }
                } else null,
                onApplyToNewGame = { tc ->
                    mainViewModel.saveTimeControlPreference(
                        false,
                        tc.label,
                        tc.initialSeconds / 60,
                        tc.initialSeconds % 60,
                        tc.incrementSeconds
                    )
                    val preservedFen = gameState.startFen.takeIf {
                        it != ChessBoard.STANDARD_FEN && gameState.config.variant != GameVariant.FISCHER960
                    }
                    gameViewModel.startNewGame(
                        gameState.config.copy(
                            opponentMode = if (gameState.config.opponentMode == PlayOpponentMode.BLUETOOTH_FRIEND) {
                                PlayOpponentMode.VS_AI
                            } else gameState.config.opponentMode,
                            timeControl = tc,
                            coachDavidEnabled = gameState.config.coachDavidEnabled || settings.coachDavidDefault,
                            initialFen = preservedFen,
                            isRated = if (preservedFen != null) false else gameState.config.isRated
                        )
                    )
                    navigateTo(AppRoutes.PLAY)
                },
                onClose = { showChessTimerSheet = false }
            )
        }
    }

    if (showOnlineLobbySheet && cloudVm != null && currentUser != null) {
        ModalBottomSheet(onDismissRequest = { showOnlineLobbySheet = false }) {
            OnlineLobbySheet(
                currentUserId = currentUser.uid,
                playerName = profile.username,
                playerRating = profile.rapidRating,
                defaultTimeControl = settings.effectiveTimeControl(),
                openRoomsState = openRoomsState ?: CloudUiState.Loading,
                myRoomsState = myRoomsState ?: CloudUiState.Loading,
                isBusy = isRoomBusy,
                errorMessage = roomActionError,
                onCreateRoom = { variant, pos, tc, hostColor ->
                    cloudVm.createOnlineRoom(
                        hostName = profile.username,
                        hostRating = profile.rapidRating,
                        variant = variant,
                        chess960Pos = pos,
                        timeControl = tc,
                        hostColor = hostColor
                    ) { room ->
                        showOnlineLobbySheet = false
                        gameViewModel.startOnlineRoomMatch(room, currentUser.uid, settings.coachDavidDefault)
                        navigateTo(AppRoutes.PLAY)
                    }
                },
                onJoinRoom = { code ->
                    cloudVm.joinOnlineRoom(
                        roomCode = code,
                        guestName = profile.username,
                        guestRating = profile.rapidRating
                    ) { room ->
                        showOnlineLobbySheet = false
                        gameViewModel.startOnlineRoomMatch(room, currentUser.uid, settings.coachDavidDefault)
                        navigateTo(AppRoutes.PLAY)
                    }
                },
                onResumeRoom = { room ->
                    cloudVm.selectRoomForPlay(room.safeRoomId)
                    showOnlineLobbySheet = false
                    gameViewModel.startOnlineRoomMatch(room, currentUser.uid, settings.coachDavidDefault)
                    navigateTo(AppRoutes.PLAY)
                },
                onCancelWaitingRoom = { roomId ->
                    cloudVm.cancelWaitingRoom(roomId)
                },
                onDismissError = { cloudVm.clearRoomError() },
                onClose = { showOnlineLobbySheet = false }
            )
        }
    }

    if (currentUser == null && settings.accountMode == AccountMode.UNDECIDED) {
        AccountChoiceDialog(
            currentUsername = profile.username,
            googleNotice = googleAuthNotice,
            onGoogleSignIn = { mainViewModel.requestGoogleSignIn() },
            onContinueAsGuest = { guestName -> mainViewModel.continueAsGuest(guestName) },
            onDismissNotice = { mainViewModel.dismissGoogleSignInNotice() }
        )
    }
}
