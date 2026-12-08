package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.chess.engine.Chess960
import com.example.chess.engine.ChessBoard
import com.example.chess.engine.GameResult
import com.example.chess.engine.GameVariant
import com.example.chess.engine.PieceColor
import com.example.chess.engine.PuzzleDifficulty
import com.example.chess.engine.TimeControlCategory
import com.example.data.local.ChessDatabase
import com.example.data.local.PlayerProfileEntity
import com.example.data.repository.ChessRepository
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.GrandmasterTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ChessDatabase
    private lateinit var repository: ChessRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ChessDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ChessRepository(db.chessDao())
    }

    @After
    fun tearDown() {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        Thread.sleep(25)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        db.close()
    }

    @Test
    fun `app name matches Grandmaster branding`() {
        assertEquals("Grandmaster", context.getString(R.string.app_name))
    }

    @Test
    fun `repository seeds data and persists matches across formats`() = runBlocking {
        repository.ensureSeeded()

        val initialProfile = repository.profileFlow.first()!!
        assertEquals(1200, initialProfile.rapidRating)
        assertEquals(1200, initialProfile.fischerRating)

        // Record a Rapid win
        val rapidId = repository.recordCompletedMatch(
            whiteName = initialProfile.username,
            blackName = "Grandmaster AI Lv.4",
            opponentRating = 1400,
            playerSide = PieceColor.WHITE,
            variant = GameVariant.STANDARD,
            category = TimeControlCategory.RAPID,
            timeControlLabel = "10+0",
            chess960Position = 518,
            result = GameResult.WHITE_WIN,
            termination = "Checkmate",
            openingEco = "C20",
            openingName = "King's Pawn Game",
            movesSan = listOf("e4", "e5", "Qh5", "Nc6", "Bc4", "Nf6", "Qxf7#"),
            startFen = ChessBoard.STANDARD_FEN,
            finalFen = ChessBoard.STANDARD_FEN,
            durationSeconds = 95,
            accuracyPercent = 91.5,
            pgnText = "[Event \"Test\"]\n\n1. e4 e5 1-0"
        )
        assertTrue(rapidId > 0)

        // Record a Fischer Chess960 win
        val pos = 42
        val fischerId = repository.recordCompletedMatch(
            whiteName = initialProfile.username,
            blackName = "Fischer Bot",
            opponentRating = 1350,
            playerSide = PieceColor.WHITE,
            variant = GameVariant.FISCHER960,
            category = TimeControlCategory.BLITZ,
            timeControlLabel = "5+3",
            chess960Position = pos,
            result = GameResult.WHITE_WIN,
            termination = "Resignation",
            openingEco = "960",
            openingName = "Fischer960 #$pos",
            movesSan = listOf("e4", "e5"),
            startFen = Chess960.startingFen(pos),
            finalFen = Chess960.startingFen(pos),
            durationSeconds = 120,
            accuracyPercent = 84.0,
            pgnText = "[Variant \"Chess960\"]\n\n1. e4 e5 1-0"
        )
        assertTrue(fischerId > rapidId)

        val updated = repository.profileFlow.first()!!
        assertTrue("Rapid rating should increase after win", updated.rapidRating > 1200)
        assertTrue("Fischer rating should increase after Chess960 win", updated.fischerRating > 1200)
        assertEquals(2, updated.currentWinStreak)
        assertEquals(1, updated.rapidWins)
        assertEquals(1, updated.fischerWins)

        val allMatches = repository.allMatchesFlow.first()
        assertEquals(2, allMatches.size)
        val fischerOnly = repository.fischerMatchesFlow.first()
        assertEquals(1, fischerOnly.size)
        assertEquals(42, fischerOnly[0].chess960Position)
        assertNotNull(repository.getMatchById(rapidId))
    }

    @Test
    fun `puzzle results and swiss tournament progression work end to end`() = runBlocking {
        repository.ensureSeeded()

        val delta = repository.recordPuzzleResult(
            puzzleId = "puz_001",
            puzzleTitle = "Back Rank Thunder",
            difficulty = PuzzleDifficulty.BEGINNER,
            puzzleRating = 850,
            isDaily = true,
            solved = true,
            hintsUsed = 0
        )
        assertTrue(delta > 0)

        val p = repository.profileFlow.first()!!
        assertEquals(1, p.puzzlesSolved)
        assertEquals(1, p.puzzleStreak)
        assertTrue(p.puzzleRating > 1200)

        val tournaments = repository.tournamentsFlow.first()
        assertTrue(tournaments.isNotEmpty())
        val firstT = tournaments.first()
        repository.startOrAdvanceTournamentRound(firstT.id)
        val matches = repository.observeTournamentMatches(firstT.id).first()
        assertTrue("Tournament pairings must be generated for round 1", matches.isNotEmpty())
    }

    @Test
    fun `home screen renders streamlined primary entry points and shortcuts`() {
        var openedSettings = false
        var openedBoardEditor = false
        var openedPuzzlesHub = false
        composeRule.setContent {
            GrandmasterTheme(darkTheme = true) {
                HomeScreen(
                    profile = PlayerProfileEntity(),
                    recentMatches = emptyList(),
                    announcements = emptyList(),
                    dailyRewardBannerXp = null,
                    onClaimDailyReward = {},
                    onDismissRewardBanner = {},
                    onStartGame = {},
                    onOpenFischerHub = {},
                    onOpenDailyPuzzle = {},
                    onOpenMatchAnalysis = {},
                    onOpenCompete = {},
                    onOpenSettings = { openedSettings = true },
                    onOpenBoardEditor = { openedBoardEditor = true },
                    onOpenPuzzlesHub = { openedPuzzlesHub = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_quick_play_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("home_open_settings_btn").assertIsDisplayed().performClick()
        assertTrue(openedSettings)
        composeRule.onNodeWithTag("home_open_game_settings_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("home_puzzles_tile").performClick()
        assertTrue(openedPuzzlesHub)
        composeRule.onNodeWithTag("home_open_board_editor_btn").performClick()
        assertTrue(openedBoardEditor)
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("home_open_theme_studio_btn"))
        composeRule.onNodeWithTag("home_open_theme_studio_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("home_compare_themes_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("mode_bluetooth_friend"))
        composeRule.onNodeWithTag("mode_bluetooth_friend").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("mode_endgame_trainer"))
        composeRule.onNodeWithTag("mode_endgame_trainer").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("mode_fischer960"))
        composeRule.onNodeWithTag("mode_fischer960").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("home_daily_puzzle_card"))
        composeRule.onNodeWithTag("home_daily_puzzle_card").assertIsDisplayed()
    }

    @Test
    fun `early saved matches persist to history without distorting player ratings`() = runBlocking {
        repository.ensureSeeded()
        val before = repository.profileFlow.first()!!

        val savedId = repository.recordCompletedMatch(
            whiteName = before.username,
            blackName = "Grandmaster AI Lv.4",
            opponentRating = 1400,
            playerSide = PieceColor.WHITE,
            variant = GameVariant.STANDARD,
            category = TimeControlCategory.RAPID,
            timeControlLabel = "7:30+5",
            chess960Position = 518,
            result = GameResult.IN_PROGRESS,
            termination = "Saved Early",
            openingEco = "C20",
            openingName = "King's Pawn Game",
            movesSan = listOf("e4", "e5"),
            startFen = ChessBoard.STANDARD_FEN,
            finalFen = ChessBoard.STANDARD_FEN,
            durationSeconds = 30,
            accuracyPercent = 0.0,
            pgnText = "[Event \"Saved\"]\n\n1. e4 e5 *",
            isRated = false
        )
        assertTrue(savedId > 0)

        val after = repository.profileFlow.first()!!
        assertEquals(before.rapidRating, after.rapidRating)
        assertEquals(0, after.totalMatches)
        val allMatches = repository.allMatchesFlow.first()
        assertEquals(1, allMatches.size)
        assertEquals("7:30+5", allMatches.first().timeControlLabel)
        assertEquals("Saved Early", allMatches.first().termination)
    }

    @Test
    fun `account choice dialog renders Google login and Guest options`() {
        composeRule.setContent {
            GrandmasterTheme(darkTheme = true) {
                com.example.ui.components.AccountChoiceDialog(
                    currentUsername = "GuestPlayer",
                    googleNotice = null,
                    onGoogleSignIn = {},
                    onContinueAsGuest = {},
                    onDismissNotice = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_login_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("continue_as_guest_btn").assertIsDisplayed()
    }

    @Test
    fun `theme studio renders themes custom background picker and side by side compare`() {
        var appliedSetupTitle: String? = null
        composeRule.setContent {
            val settings = com.example.data.preferences.UserSettings()
            GrandmasterTheme(appTheme = settings.appTheme, darkTheme = settings.appTheme.isDark) {
                com.example.ui.components.ThemeStudioSheetContent(
                    settings = settings,
                    ownerName = "PlayerOne",
                    ownerRating = 1450,
                    initialTab = 0,
                    onSelectAppTheme = {},
                    onSelectBoardTheme = {},
                    onSelectBoardPattern = {},
                    onSelectPieceStyle = {},
                    onSelectBackgroundPreset = {},
                    onUpdateCustomGradient = { _, _ -> },
                    onUpdateBackgroundDim = {},
                    onPickCustomImageUri = {},
                    onClearCustomImage = {},
                    onApplyComparisonSetup = { appliedSetupTitle = it.title },
                    onClose = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_theme_card_GRANDMASTER_EMERALD").assertIsDisplayed()
        composeRule.onNodeWithTag("pick_custom_bg_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("board_pattern_row").performScrollTo()
        composeRule.onNodeWithTag("board_pattern_row").performScrollToNode(hasTestTag("board_pattern_chip_TOURNAMENT_BORDER"))
        composeRule.onNodeWithTag("board_pattern_chip_TOURNAMENT_BORDER").assertIsDisplayed()

        // Switch to Compare With Others tab
        composeRule.onNodeWithTag("theme_compare_tab").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("compare_arena_row").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("apply_compare_b_btn").performScrollTo().performClick()
        assertNotNull("Applying setup B should invoke onApplyComparisonSetup", appliedSetupTitle)
    }

    @Test
    fun `theme options 16 boards 4 patterns 8 piece sets and comparison presets are valid`() {
        assertEquals(6, com.example.ui.theme.AppThemeOption.entries.size)
        assertEquals(16, com.example.ui.theme.BoardTheme.entries.size)
        assertEquals(4, com.example.ui.theme.BoardPatternStyle.entries.size)
        assertEquals(8, com.example.ui.theme.PieceStyle.entries.size)
        assertEquals(10, com.example.ui.theme.ArenaBackgroundPreset.entries.size)
        assertTrue(com.example.ui.theme.COMMUNITY_THEME_PRESETS.size >= 5)

        com.example.ui.theme.AppThemeOption.entries.forEach { theme ->
            val scheme = com.example.ui.theme.colorSchemeForTheme(theme)
            assertNotNull(scheme.primary)
            assertNotNull(scheme.background)
        }

        val settings = com.example.data.preferences.UserSettings(
            appTheme = com.example.ui.theme.AppThemeOption.CRIMSON_GRAND_PRIX,
            boardTheme = com.example.ui.theme.BoardTheme.ROSEWOOD_GOLD,
            boardPattern = com.example.ui.theme.BoardPatternStyle.TOURNAMENT_BORDER,
            pieceStyle = com.example.ui.theme.PieceStyle.OBSIDIAN_PEARL,
            backgroundPreset = com.example.ui.theme.ArenaBackgroundPreset.COSMIC_NEBULA
        )
        val setup = settings.toComparisonSetup("AlexGM", 1850)
        assertEquals("AlexGM", setup.authorLabel)
        assertEquals(com.example.ui.theme.AppThemeOption.CRIMSON_GRAND_PRIX, setup.appTheme)
        assertEquals(com.example.ui.theme.ArenaBackgroundPreset.COSMIC_NEBULA, setup.backgroundPreset)
    }

    @Test
    fun `conditional move executes automatically and match rating updates on finish`() = runBlocking {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val vm = com.example.ui.viewmodel.GameViewModel(repository, com.example.data.ChessSoundPlayer())
        vmStore.put("condVm", vm)
        try {
            // Start a Pass & Play conditional-testable match OR Bluetooth-style fixed white match
            vm.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.BLUETOOTH_FRIEND,
                    chosenColor = PieceColor.WHITE,
                    isRated = true
                )
            )
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(25))
                val s = vm.state.value
                if (s.config.opponentMode == com.example.ui.viewmodel.PlayOpponentMode.BLUETOOTH_FRIEND && s.preMatchStakes != null) {
                    return@repeat
                }
                Thread.sleep(15)
            }
            assertEquals(com.example.ui.viewmodel.PlayOpponentMode.BLUETOOTH_FRIEND, vm.state.value.config.opponentMode)
            assertNotNull("Rated match should display pre-match Elo stakes", vm.state.value.preMatchStakes)

            // Play White 1.e4 & arm conditional: If Black plays e7e5 (e5) -> Auto-play g1f3 (Nf3)
            vm.playMoveWithConditional(
                myMoveUci = "e2e4",
                expectedOpponentUci = "e7e5",
                expectedOpponentSan = "e5",
                responseUci = "g1f3",
                responseSan = "Nf3"
            )
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            assertEquals(listOf("e4"), vm.state.value.sanHistory)
            assertEquals(1, vm.state.value.conditionalMoves.size)

            // Simulate Black playing e7e5 over Bluetooth and verify Nf3 auto-executes conditionally
            vm.onIncomingBluetoothPacketForTest(com.example.data.bluetooth.BtPacket.MoveSync("e7e5", 599_000L, 598_000L))
            repeat(20) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(40))
                if (vm.state.value.sanHistory.size >= 3) return@repeat
                Thread.sleep(15)
            }
            assertEquals(listOf("e4", "e5", "Nf3"), vm.state.value.sanHistory)
            assertTrue(vm.state.value.conditionalMoves.isEmpty())

            vm.resign()
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(30))
                if (vm.state.value.whiteRatingDelta != null && vm.state.value.postGamePerfRating != null) return@repeat
                Thread.sleep(20)
            }
            assertTrue("Resignation loss should compute negative whiteRatingDelta", (vm.state.value.whiteRatingDelta ?: 0) < 0)
            assertNotNull("Post-game performance rating should be calculated", vm.state.value.postGamePerfRating)
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `main activity cold start initializes UserSettings and ViewModel cleanly`() {
        val defaultSettings = com.example.data.preferences.UserSettings()
        assertEquals(com.example.ui.theme.AppThemeOption.GRANDMASTER_EMERALD, defaultSettings.appTheme)
        assertTrue(com.example.ui.theme.COMMUNITY_THEME_PRESETS.isNotEmpty())

        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            val activity = controller.get()
            assertNotNull(activity)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        } finally {
            controller.pause().stop().destroy()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `endgame trainer screen renders categories drills and checkmate completes with 3 stars`() {
        val vmStore = androidx.lifecycle.ViewModelStore()
        val vm = com.example.ui.viewmodel.EndgameViewModel(com.example.data.ChessSoundPlayer())
        vmStore.put("endgameVm", vm)
        try {
            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.EndgameScreen(
                        endgameViewModel = vm,
                        settings = com.example.data.preferences.UserSettings()
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("endgame_trainer_list").assertIsDisplayed()
            composeRule.onNodeWithTag("endgame_category_row")
                .performScrollToNode(hasTestTag("endgame_cat_ROOK_ENDGAMES"))
            composeRule.onNodeWithTag("endgame_cat_ROOK_ENDGAMES").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("endgame_category_row")
                .performScrollToNode(hasTestTag("endgame_cat_BASIC_MATES"))
            composeRule.onNodeWithTag("endgame_cat_BASIC_MATES").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("endgame_trainer_list").performScrollToNode(hasTestTag("endgame_box_toggle_btn"))
            composeRule.onNodeWithTag("endgame_box_toggle_btn").assertIsDisplayed()

            // Load K+Q vs K corner edge drill ("3k4/8/3K4/8/2Q5/8/8/8 w - - 0 1") and deliver Qg8# checkmate!
            val cornerDrill = com.example.chess.engine.EndgameLibrary.ALL_DRILLS.first { it.id == "eg_kq_corner" }
            vm.loadDrill(cornerDrill)
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("endgame_trainer_list").performScrollToNode(hasTestTag("square_c4"))
            composeRule.onNodeWithTag("square_c4").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("endgame_trainer_list").performScrollToNode(hasTestTag("square_g8"))
            composeRule.onNodeWithTag("square_g8").performClick()
            composeRule.waitForIdle()

            assertEquals(com.example.ui.viewmodel.EndgameStatus.CHECKMATED_WIN, vm.state.value.status)
            assertEquals(3, vm.state.value.earnedStars)
            composeRule.onNodeWithTag("endgame_trainer_list").performScrollToNode(hasTestTag("endgame_win_card"))
            composeRule.onNodeWithTag("endgame_win_card").assertIsDisplayed()
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `sound effect manager triggers distinct audio clips for move capture and checkmate`() = runBlocking {
        repository.ensureSeeded()
        val soundMgr = com.example.data.SoundEffectManager()
        soundMgr.attachContext(context)
        val vmStore = androidx.lifecycle.ViewModelStore()
        val vm = com.example.ui.viewmodel.GameViewModel(repository, soundMgr)
        vmStore.put("sfxGameVm", vm)
        try {
            vm.syncPreferences(
                sound = true,
                autoQueen = true,
                voiceEnabled = false,
                volume = 0.9f,
                pack = com.example.data.SoundPack.CRYSTAL_GLASS
            )
            vm.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY,
                    isRated = false
                )
            )
            repeat(30) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(20))
                if (vm.state.value.config.opponentMode == com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY) return@repeat
                Thread.sleep(10)
            }
            soundMgr.clearRecordedEvents()

            fun playSquares(fromAlg: String, toAlg: String) {
                vm.onSquareTapped(com.example.chess.engine.Square.fromAlgebraic(fromAlg))
                vm.onSquareTapped(com.example.chess.engine.Square.fromAlgebraic(toAlg))
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            }

            // 1. e4 e5 2. d4 exd4 (CAPTURE) 3. Bc4 Nc6 4. Qh5 Nf6 5. Qxf7# (CHECKMATE)
            playSquares("e2", "e4")
            playSquares("e7", "e5")
            playSquares("d2", "d4")
            playSquares("e5", "d4")
            playSquares("f1", "c4")
            playSquares("b8", "c6")
            playSquares("d1", "h5")
            playSquares("g8", "f6")
            playSquares("h5", "f7")

            assertEquals(GameResult.WHITE_WIN, vm.state.value.result)
            val events = soundMgr.recentEvents.value
            assertTrue("Expected MOVE clip in $events", events.contains(com.example.data.SoundEffect.MOVE))
            assertTrue("Expected CAPTURE clip in $events", events.contains(com.example.data.SoundEffect.CAPTURE))
            assertEquals(
                "Checkmate must trigger CHECKMATE without overlapping GAME_END",
                com.example.data.SoundEffect.CHECKMATE,
                events.lastOrNull()
            )
            assertEquals(1, events.count { it == com.example.data.SoundEffect.CHECKMATE })
            repeat(30) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (repository.allMatchesFlow.first().any { it.result == "WHITE_WIN" }) return@repeat
                Thread.sleep(15)
            }
        } finally {
            soundMgr.release()
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `move history list displays algebraic notation and tapping moves navigates game state`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val vm = com.example.ui.viewmodel.GameViewModel(repository, com.example.data.SoundEffectManager())
        vmStore.put("historyVm", vm)
        try {
            vm.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY,
                    isRated = false
                )
            )
            repeat(30) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(20))
                if (vm.state.value.config.opponentMode == com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY) return@repeat
                Thread.sleep(10)
            }

            fun playSquares(fromAlg: String, toAlg: String) {
                vm.onSquareTapped(com.example.chess.engine.Square.fromAlgebraic(fromAlg))
                vm.onSquareTapped(com.example.chess.engine.Square.fromAlgebraic(toAlg))
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            }

            playSquares("e2", "e4")
            playSquares("e7", "e5")
            playSquares("g1", "f3")
            assertEquals(listOf("e4", "e5", "Nf3"), vm.state.value.sanHistory)

            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PlayScreen(
                        gameViewModel = vm,
                        settings = com.example.data.preferences.UserSettings(),
                        onAnalyzeMatch = {}
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("move_history_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("move_ply_1").assertIsDisplayed()
            composeRule.onNodeWithTag("move_ply_2").assertIsDisplayed()
            composeRule.onNodeWithTag("move_ply_3").assertIsDisplayed()

            // Tap ply 1 (e4): board rewinds to after 1. e4
            composeRule.onNodeWithTag("move_ply_1").performClick()
            composeRule.waitForIdle()
            assertEquals(1, vm.state.value.displayedPly)
            assertTrue(vm.state.value.isReviewingHistory)
            assertNotNull(vm.state.value.displayedBoard.pieceAt(com.example.chess.engine.Square.fromAlgebraic("e4")))
            assertEquals(null, vm.state.value.displayedBoard.pieceAt(com.example.chess.engine.Square.fromAlgebraic("f3")))
            composeRule.onNodeWithTag("move_history_live_btn").assertIsDisplayed()

            // Tap ply 2 (e5): board advances to after 1... e5
            composeRule.onNodeWithTag("move_ply_2").performClick()
            composeRule.waitForIdle()
            assertEquals(2, vm.state.value.displayedPly)
            assertNotNull(vm.state.value.displayedBoard.pieceAt(com.example.chess.engine.Square.fromAlgebraic("e5")))

            // Tap Start (ply 0): initial board
            composeRule.onNodeWithTag("move_ply_0").performClick()
            composeRule.waitForIdle()
            assertEquals(0, vm.state.value.displayedPly)
            assertEquals(ChessBoard.STANDARD_FEN, vm.state.value.displayedBoard.toFen())

            // Tap Live button: snaps back to latest state after 2. Nf3
            composeRule.onNodeWithTag("move_history_live_btn").performClick()
            composeRule.waitForIdle()
            assertEquals(3, vm.state.value.displayedPly)
            assertTrue(!vm.state.value.isReviewingHistory)
            assertNotNull(vm.state.value.displayedBoard.pieceAt(com.example.chess.engine.Square.fromAlgebraic("f3")))

            // Expand into 2-column algebraic scoresheet view
            composeRule.onNodeWithTag("move_history_expand_btn").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("move_history_scoresheet").assertIsDisplayed()
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `opening explorer displays master moves in analysis mode and tapping plays move`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val analysisVm = com.example.ui.viewmodel.AnalysisViewModel(repository)
        vmStore.put("explorerVm", analysisVm)
        try {
            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.AnalyzeScreen(
                        analysisViewModel = analysisVm,
                        settings = com.example.data.preferences.UserSettings()
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("analyze_list")
                .performScrollToNode(hasTestTag("opening_explorer_card"))
            composeRule.onNodeWithTag("opening_explorer_card").assertIsDisplayed()
            composeRule.onNodeWithTag("explorer_move_e4").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("explorer_move_d4").performScrollTo().assertIsDisplayed()

            // Tap 1. e4 in Opening Explorer -> updates board and refreshes replies (c5, e5, e6, c6)
            composeRule.onNodeWithTag("explorer_move_e4").performScrollTo().performClick()
            composeRule.waitForIdle()

            assertEquals(listOf("e4"), analysisVm.state.value.sanMoves)
            assertEquals(1, analysisVm.state.value.currentPly)
            val replies = analysisVm.state.value.explorerPosition?.moves?.map { it.san }.orEmpty()
            assertTrue("Expected Sicilian c5 and e5 after 1. e4, got $replies", replies.containsAll(listOf("c5", "e5")))
            composeRule.onNodeWithTag("explorer_move_c5").performScrollTo().assertIsDisplayed()
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `daily puzzle streak card launches streak run and increments score when solved`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val puzzleVm = com.example.ui.viewmodel.PuzzleViewModel(repository, com.example.data.SoundEffectManager())
        vmStore.put("puzzle", puzzleVm)
        val solvedEpochs = mutableListOf<Long>()
        val streakScores = mutableListOf<Int>()
        val dailyJob = launch(kotlinx.coroutines.Dispatchers.Unconfined) {
            puzzleVm.dailySolvedEvents.collect { solvedEpochs.add(it) }
        }
        val scoreJob = launch(kotlinx.coroutines.Dispatchers.Unconfined) {
            puzzleVm.streakRunScoreEvents.collect { streakScores.add(it) }
        }

        try {
            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PuzzlesScreen(
                        puzzleViewModel = puzzleVm,
                        profile = PlayerProfileEntity(),
                        attempts = emptyList(),
                        clubMembers = emptyList(),
                        settings = com.example.data.preferences.UserSettings()
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("daily_puzzle_streak_card").assertIsDisplayed()
            composeRule.onNodeWithTag("daily_streak_7day_strip").assertIsDisplayed()
            composeRule.onNodeWithTag("puzzle_daily_streak_btn").performClick()
            composeRule.waitForIdle()

            assertTrue(puzzleVm.state.value.isDailyStreakMode)
            composeRule.onNodeWithTag("puzzles_tactics_list")
                .performScrollToNode(hasTestTag("daily_streak_active_banner"))
            composeRule.onNodeWithTag("daily_streak_active_banner").assertIsDisplayed()

            // Play out solution steps of the active streak puzzle (deterministic mate/tactic)
            var guard = 0
            while (puzzleVm.state.value.status != com.example.ui.viewmodel.PuzzleStatus.SOLVED && guard++ < 12) {
                val st = puzzleVm.state.value
                if (st.board.sideToMove == st.playerSide) {
                    val nextUci = st.currentPuzzle.solutionUci[st.stepIndex]
                    val fromSq = com.example.chess.engine.Square.fromAlgebraic(nextUci.substring(0, 2))
                    val toSq = com.example.chess.engine.Square.fromAlgebraic(nextUci.substring(2, 4))
                    puzzleVm.onSquareTapped(fromSq)
                    puzzleVm.onSquareTapped(toSq)
                }
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(450))
            }
            composeRule.waitForIdle()

            assertEquals(com.example.ui.viewmodel.PuzzleStatus.SOLVED, puzzleVm.state.value.status)
            assertEquals(1, puzzleVm.state.value.streakRunCurrent)
            assertTrue("Expected daily solved epoch emitted", solvedEpochs.isNotEmpty())
            assertEquals(listOf(1), streakScores)

            // Drain asynchronous puzzle result write before @After closes the in-memory DB
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (repository.puzzleAttemptsFlow.first().isNotEmpty()) return@repeat
                Thread.sleep(15)
            }
        } finally {
            dailyJob.cancel()
            scoreJob.cancel()
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `logical graphs render radar color outcomes and progression in profile dashboard`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val dataStore = com.example.data.preferences.SettingsDataStore(context)
        val vmStore = androidx.lifecycle.ViewModelStore()
        val mainVm = com.example.ui.viewmodel.MainViewModel(repository, dataStore)
        vmStore.put("main", mainVm)
        try {
            mainVm.openProfileTab(0)
            val profile = PlayerProfileEntity(
                username = "GraphGM",
                rapidRating = 1540,
                blitzRating = 1490,
                puzzleRating = 1620,
                longestWinStreak = 5
            )
            val snapshots = listOf(
                com.example.data.local.RatingSnapshotEntity(formatKey = "RAPID", rating = 1450),
                com.example.data.local.RatingSnapshotEntity(formatKey = "RAPID", rating = 1540)
            )
            val sampleMatches = listOf(
                com.example.data.local.MatchHistoryEntity(
                    whiteName = "GraphGM", blackName = "Engine",
                    whiteRatingBefore = 1500, whiteRatingAfter = 1540,
                    blackRatingBefore = 1500, blackRatingAfter = 1460,
                    playerSide = "WHITE", variant = "STANDARD", category = "RAPID",
                    timeControlLabel = "10+0", chess960Position = 518,
                    result = "WHITE_WIN", termination = "Checkmate",
                    openingEco = "C50", openingName = "Italian",
                    movesSanCsv = "e4,e5", startFen = ChessBoard.STANDARD_FEN, finalFen = ChessBoard.STANDARD_FEN,
                    moveCount = 30, durationSeconds = 250, accuracyPercent = 91.0, pgnText = ""
                )
            )

            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.ProfileScreen(
                        mainViewModel = mainVm,
                        profile = profile,
                        matches = sampleMatches,
                        ratingSnapshots = snapshots,
                        achievements = emptyList(),
                        settings = com.example.data.preferences.UserSettings(dailyPuzzleStreak = 2),
                        onOpenMatchAnalysis = {}
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("profile_dashboard_list")
                .performScrollToNode(hasTestTag("logical_progression_graph"))
            composeRule.onNodeWithTag("logical_progression_graph").assertIsDisplayed()

            composeRule.onNodeWithTag("profile_dashboard_list")
                .performScrollToNode(hasTestTag("logical_radar_graph"))
            composeRule.onNodeWithTag("logical_radar_graph").assertIsDisplayed()

            composeRule.onNodeWithTag("profile_dashboard_list")
                .performScrollToNode(hasTestTag("logical_color_outcome_graph"))
            composeRule.onNodeWithTag("logical_color_outcome_graph").assertIsDisplayed()
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `blind audio chess mode plays spoken moves via piece selector and command bar`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val vm = com.example.ui.viewmodel.GameViewModel(repository, com.example.data.SoundEffectManager())
        vmStore.put("blindVm", vm)
        try {
            vm.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY,
                    isBlindMode = true
                )
            )
            repeat(60) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.state.value.config.isBlindMode &&
                    vm.state.value.config.opponentMode == com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY
                ) return@repeat
                Thread.sleep(10)
            }

            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PlayScreen(
                        gameViewModel = vm,
                        settings = com.example.data.preferences.UserSettings(),
                        onAnalyzeMatch = {}
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("blind_chess_panel").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("blind_spoken_banner").assertIsDisplayed()

            // Step 1 & 2: Play 1. e4 through accessible piece selector & legal move buttons
            composeRule.onNodeWithTag("blind_piece_selector")
                .performScrollTo()
                .performScrollToNode(hasTestTag("blind_piece_e2"))
            composeRule.onNodeWithTag("blind_piece_e2").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("blind_move_e2e4").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals(listOf("e4"), vm.state.value.sanHistory)

            // Spoken/Typed natural command for Black reply 1... c5
            composeRule.onNodeWithTag("blind_move_input").performScrollTo().performTextInput("c5")
            composeRule.onNodeWithTag("blind_voice_submit_btn").performClick()
            composeRule.waitForIdle()
            assertEquals(listOf("e4", "c5"), vm.state.value.sanHistory)

            // Toggle Blindfold hide pieces switch
            composeRule.onNodeWithTag("blind_hide_pieces_toggle").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertTrue(vm.state.value.blindfoldHidePieces)
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `tactical themes filter switches daily puzzles between pin fork skewer and discovery`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val puzzleVm = com.example.ui.viewmodel.PuzzleViewModel(repository, com.example.data.SoundEffectManager())
        vmStore.put("themeFilterVm", puzzleVm)
        try {
            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PuzzlesScreen(
                        puzzleViewModel = puzzleVm,
                        profile = PlayerProfileEntity(),
                        attempts = emptyList(),
                        clubMembers = emptyList(),
                        settings = com.example.data.preferences.UserSettings()
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("puzzles_tactics_list")
                .performScrollToNode(hasTestTag("tactical_themes_filter_row"))
            composeRule.onNodeWithTag("tactical_themes_filter_row").assertIsDisplayed()

            // Filter by SKEWER and verify Skewer puzzle loads
            composeRule.onNodeWithTag("tactical_themes_filter_row")
                .performScrollToNode(hasTestTag("theme_filter_SKEWER"))
            composeRule.onNodeWithTag("theme_filter_SKEWER").performClick()
            composeRule.waitForIdle()
            assertEquals(com.example.chess.engine.TacticalThemeFilter.SKEWER, puzzleVm.state.value.selectedThemeFilter)
            assertTrue(puzzleVm.state.value.currentPuzzle.theme.contains("Skewer", ignoreCase = true))

            // Filter by BRILLIANT and verify Brilliant Move (!!) badge appears
            composeRule.onNodeWithTag("tactical_themes_filter_row")
                .performScrollToNode(hasTestTag("theme_filter_BRILLIANT"))
            composeRule.onNodeWithTag("theme_filter_BRILLIANT").performClick()
            composeRule.waitForIdle()
            assertEquals(com.example.chess.engine.TacticalThemeFilter.BRILLIANT, puzzleVm.state.value.selectedThemeFilter)
            assertTrue(puzzleVm.state.value.currentPuzzle.isBrilliant)
            composeRule.onNodeWithTag("puzzles_tactics_list")
                .performScrollToNode(hasTestTag("puzzle_brilliant_badge"))
            composeRule.onNodeWithTag("puzzle_brilliant_badge").assertIsDisplayed()

            // Filter by MIDDLEGAME and verify Middlegame puzzle + badge appear
            composeRule.onNodeWithTag("puzzles_tactics_list")
                .performScrollToNode(hasTestTag("tactical_themes_filter_row"))
            composeRule.onNodeWithTag("tactical_themes_filter_row")
                .performScrollToNode(hasTestTag("theme_filter_MIDDLEGAME"))
            composeRule.onNodeWithTag("theme_filter_MIDDLEGAME").performClick()
            composeRule.waitForIdle()
            assertEquals(com.example.chess.engine.TacticalThemeFilter.MIDDLEGAME, puzzleVm.state.value.selectedThemeFilter)
            assertTrue(puzzleVm.state.value.currentPuzzle.isMiddlegame)
            composeRule.onNodeWithTag("puzzles_tactics_list")
                .performScrollToNode(hasTestTag("puzzle_middlegame_badge"))
            composeRule.onNodeWithTag("puzzle_middlegame_badge").assertIsDisplayed()

            // Filter by DISCOVERY and verify Discovery puzzle loads
            composeRule.onNodeWithTag("puzzles_tactics_list")
                .performScrollToNode(hasTestTag("tactical_themes_filter_row"))
            composeRule.onNodeWithTag("tactical_themes_filter_row")
                .performScrollToNode(hasTestTag("theme_filter_DISCOVERY"))
            composeRule.onNodeWithTag("theme_filter_DISCOVERY").performClick()
            composeRule.waitForIdle()
            assertEquals(com.example.chess.engine.TacticalThemeFilter.DISCOVERY, puzzleVm.state.value.selectedThemeFilter)
            assertTrue(
                com.example.chess.engine.TacticalThemeFilter.DISCOVERY.matches(puzzleVm.state.value.currentPuzzle)
            )
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `play screen provides labeled undo draw cond analysis controls and live eval graph`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val vm = com.example.ui.viewmodel.GameViewModel(repository, com.example.data.SoundEffectManager())
        vmStore.put("game", vm)
        try {
            vm.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY
                )
            )
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.state.value.config.opponentMode == com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY) return@repeat
                Thread.sleep(10)
            }

            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PlayScreen(
                        gameViewModel = vm,
                        settings = com.example.data.preferences.UserSettings(),
                        onAnalyzeMatch = {},
                        playerRapidRating = 1350
                    )
                }
            }
            composeRule.waitForIdle()

            // Banners show White/Black names cleanly
            composeRule.onNodeWithTag("player_banner_top").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("player_banner_bottom").performScrollTo().assertIsDisplayed()

            // Make a move 1. e4
            vm.onSquareTapped(com.example.chess.engine.Square.of(4, 1)) // e2
            vm.onSquareTapped(com.example.chess.engine.Square.of(4, 3)) // e4
            composeRule.waitForIdle()
            assertEquals(listOf("e4"), vm.state.value.sanHistory)

            // Toggle Live Analysis ON while playing
            composeRule.onNodeWithTag("game_controls_bar")
                .performScrollTo()
                .performScrollToNode(hasTestTag("play_live_analysis_btn"))
            composeRule.onNodeWithTag("play_live_analysis_btn").performClick()
            repeat(60) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.state.value.liveAnalyzedMoves.isNotEmpty()) return@repeat
                Thread.sleep(15)
            }
            composeRule.waitForIdle()
            assertTrue(vm.state.value.isLiveAnalysisEnabled)
            composeRule.onNodeWithTag("live_play_analysis_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("logical_eval_flow_graph").performScrollTo().assertIsDisplayed()

            // Test Undo button below board
            composeRule.onNodeWithTag("game_controls_bar")
                .performScrollTo()
                .performScrollToNode(hasTestTag("game_takeback_btn"))
            composeRule.onNodeWithTag("game_takeback_btn").performClick()
            composeRule.waitForIdle()
            assertTrue(vm.state.value.sanHistory.isEmpty())

            // Test Draw button in Pass & Play
            composeRule.onNodeWithTag("game_controls_bar")
                .performScrollToNode(hasTestTag("game_draw_btn"))
            composeRule.onNodeWithTag("game_draw_btn").performClick()
            composeRule.waitForIdle()
            assertEquals(com.example.chess.engine.GameResult.DRAW, vm.state.value.result)

            // Drain asynchronous match persistence before @After closes the in-memory DB
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (repository.allMatchesFlow.first().any { it.result == "DRAW" }) return@repeat
                Thread.sleep(15)
            }
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `settings tab elo booster and game options update opponent elo and board toggles`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val settingsStore = com.example.data.preferences.SettingsDataStore(context)
        val vmStore = androidx.lifecycle.ViewModelStore()
        val mainVm = com.example.ui.viewmodel.MainViewModel(repository, settingsStore)
        vmStore.put("settingsEloVm", mainVm)
        try {
            mainVm.openProfileTab(2)
            composeRule.setContent {
                val liveProfile by mainVm.profile.collectAsState()
                val liveSettings by mainVm.settings.collectAsState()
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.ProfileScreen(
                        mainViewModel = mainVm,
                        profile = liveProfile,
                        matches = emptyList(),
                        ratingSnapshots = emptyList(),
                        achievements = emptyList(),
                        settings = liveSettings,
                        onOpenMatchAnalysis = {}
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("profile_settings_list")
                .performScrollToNode(hasTestTag("settings_opp_elo_plus_btn"))
            composeRule.onNodeWithText("Default Opponent Elo: 1400").performScrollTo().assertIsDisplayed()

            // Increase default opponent Elo by +50 twice -> 1500
            composeRule.onNodeWithTag("settings_opp_elo_plus_btn").performScrollTo().performClick()
            repeat(30) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (settingsStore.settingsFlow.first().defaultOpponentElo == 1450) return@repeat
                Thread.sleep(10)
            }
            composeRule.onNodeWithTag("settings_opp_elo_plus_btn").performScrollTo().performClick()
            repeat(30) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (settingsStore.settingsFlow.first().defaultOpponentElo == 1500) return@repeat
                Thread.sleep(10)
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Default Opponent Elo: 1500").performScrollTo().assertIsDisplayed()
            assertEquals(1500, settingsStore.settingsFlow.first().defaultOpponentElo)
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `drag and drop piece movement on chessboard executes legal move`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val vm = com.example.ui.viewmodel.GameViewModel(repository, com.example.data.SoundEffectManager())
        vmStore.put("drag", vm)
        try {
            vm.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY,
                    isRated = false
                )
            )
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.state.value.config.opponentMode == com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY) return@repeat
                Thread.sleep(10)
            }

            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PlayScreen(
                        gameViewModel = vm,
                        settings = com.example.data.preferences.UserSettings(),
                        onAnalyzeMatch = {}
                    )
                }
            }
            composeRule.waitForIdle()

            val boardNode = composeRule.onNodeWithTag("chess_board_view")
            boardNode.performScrollTo().assertIsDisplayed()
            val boardRect = boardNode.fetchSemanticsNode().boundsInRoot
            val e2Center = composeRule.onNodeWithTag("square_e2").fetchSemanticsNode().boundsInRoot.center
            val e4Center = composeRule.onNodeWithTag("square_e4").fetchSemanticsNode().boundsInRoot.center

            val startLocal = Offset(e2Center.x - boardRect.left, e2Center.y - boardRect.top)
            val endLocal = Offset(e4Center.x - boardRect.left, e4Center.y - boardRect.top)

            boardNode.performTouchInput {
                swipe(start = startLocal, end = endLocal, durationMillis = 200)
            }
            composeRule.waitForIdle()

            assertEquals(listOf("e4"), vm.state.value.sanHistory)
            assertNotNull(vm.state.value.board.pieceAt(com.example.chess.engine.Square.fromAlgebraic("e4")))

            // Drain DB checkpoint write before closing DB
            repeat(30) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (repository.allMatchesFlow.first().isNotEmpty()) return@repeat
                Thread.sleep(15)
            }
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `minimized app plays move and checkmate sounds and fires notifications on opponent move`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val soundMgr = com.example.data.SoundEffectManager()
        soundMgr.attachContext(context)
        val notifier = com.example.data.notifications.ChessMoveNotifier(context)
        val vm = com.example.ui.viewmodel.GameViewModel(
            repository = repository,
            soundPlayer = soundMgr,
            moveNotifier = notifier
        )
        vmStore.put("bgNotify", vm)

        try {
            vm.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.BLUETOOTH_FRIEND,
                    chosenColor = PieceColor.WHITE,
                    isRated = false
                )
            )
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.state.value.config.opponentMode == com.example.ui.viewmodel.PlayOpponentMode.BLUETOOTH_FRIEND) return@repeat
                Thread.sleep(10)
            }

            // Play 1. f3 (White) then minimize app!
            vm.movePiece(
                com.example.chess.engine.Square.fromAlgebraic("f2"),
                com.example.chess.engine.Square.fromAlgebraic("f3")
            )
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            soundMgr.clearRecordedEvents()

            // User switches to another app (minimizes Grandmaster)
            vm.onAppBackgrounded()
            assertTrue(!soundMgr.isAppForeground)
            assertTrue(!notifier.isAppForeground)

            // Opponent moves 1... e5 while app is minimized
            vm.onIncomingBluetoothPacketForTest(com.example.data.bluetooth.BtPacket.MoveSync("e7e5", 599_000L, 598_000L))
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

            assertTrue(
                "Sound must play while app is minimized",
                soundMgr.backgroundPlayCount.value >= 1
            )
            val firstAlert = notifier.lastAlert.value
            assertNotNull("Opponent move alert should trigger while minimized", firstAlert)
            assertEquals("e5", firstAlert?.san)
            assertTrue(firstAlert?.isCheckmate == false)

            // Foreground momentarily to play 2. g4, then minimize again and receive 2... Qh4# checkmate!
            vm.onAppForegrounded()
            vm.movePiece(
                com.example.chess.engine.Square.fromAlgebraic("g2"),
                com.example.chess.engine.Square.fromAlgebraic("g4")
            )
            vm.onAppBackgrounded()
            vm.onIncomingBluetoothPacketForTest(com.example.data.bluetooth.BtPacket.MoveSync("d8h4", 597_000L, 596_000L))
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

            assertEquals(GameResult.BLACK_WIN, vm.state.value.result)
            assertEquals(com.example.data.SoundEffect.CHECKMATE, soundMgr.lastPlayedEffect.value)
            assertTrue("Background play count should increment on checkmate too", soundMgr.backgroundPlayCount.value >= 2)
            val mateAlert = notifier.lastAlert.value
            assertNotNull(mateAlert)
            assertEquals("Qh4#", mateAlert?.san)
            assertTrue("Checkmate notification flag should be set", mateAlert?.isCheckmate == true)

            repeat(30) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (repository.allMatchesFlow.first().any { it.result == "BLACK_WIN" }) return@repeat
                Thread.sleep(15)
            }
        } finally {
            soundMgr.release()
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `minimized ongoing match auto saves single history row and restores across restart`() = runBlocking<Unit> {
        repository.ensureSeeded()

        // Session 1: Play 1. e4 e5 2. Nf3, minimize, and verify checkpoint + auto-saved history row
        val vmStore1 = androidx.lifecycle.ViewModelStore()
        val vm1 = com.example.ui.viewmodel.GameViewModel(repository, com.example.data.SoundEffectManager())
        vmStore1.put("s1", vm1)
        try {
            vm1.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY,
                    isRated = false
                )
            )
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm1.state.value.config.opponentMode == com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY) return@repeat
                Thread.sleep(10)
            }

            vm1.movePiece(com.example.chess.engine.Square.fromAlgebraic("e2"), com.example.chess.engine.Square.fromAlgebraic("e4"))
            vm1.movePiece(com.example.chess.engine.Square.fromAlgebraic("e7"), com.example.chess.engine.Square.fromAlgebraic("e5"))
            vm1.movePiece(com.example.chess.engine.Square.fromAlgebraic("g1"), com.example.chess.engine.Square.fromAlgebraic("f3"))
            vm1.onAppBackgrounded()

            // Drain Room ongoing checkpoint + single IN_PROGRESS history row
            repeat(60) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                val checkpoint = repository.getOngoingGameOnce()
                val matches = repository.allMatchesFlow.first()
                if (checkpoint != null && matches.size == 1 && matches.first().movesSanCsv == "e4|e5|Nf3") return@repeat
                Thread.sleep(15)
            }

            val savedMatches = repository.allMatchesFlow.first()
            assertEquals("Auto-save must keep exactly 1 in-progress history row", 1, savedMatches.size)
            assertEquals("IN_PROGRESS", savedMatches.first().result)
            assertEquals(2, savedMatches.first().moveCount)
            assertEquals("e4|e5|Nf3", savedMatches.first().movesSanCsv)
            assertNotNull("Checkpoint must exist while minimized", repository.getOngoingGameOnce())
        } finally {
            vmStore1.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }

        // Session 2: Fresh ViewModel simulating returning after Android killed background process
        val vmStore2 = androidx.lifecycle.ViewModelStore()
        val vm2 = com.example.ui.viewmodel.GameViewModel(repository, com.example.data.SoundEffectManager())
        vmStore2.put("s2", vm2)
        try {
            repeat(50) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm2.state.value.sanHistory.size == 3 && vm2.state.value.restoredFromCheckpoint) return@repeat
                Thread.sleep(15)
            }

            assertTrue("Session 2 must restore ongoing match checkpoint", vm2.state.value.restoredFromCheckpoint)
            assertEquals(listOf("e4", "e5", "Nf3"), vm2.state.value.sanHistory)
            assertEquals(GameResult.IN_PROGRESS, vm2.state.value.result)

            // Foreground & continue playing 2... Nc6, then finish with draw
            vm2.onAppForegrounded()
            vm2.movePiece(com.example.chess.engine.Square.fromAlgebraic("b8"), com.example.chess.engine.Square.fromAlgebraic("c6"))
            assertEquals(listOf("e4", "e5", "Nf3", "Nc6"), vm2.state.value.sanHistory)
            vm2.offerDraw()

            repeat(50) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                val matches = repository.allMatchesFlow.first()
                if (matches.size == 1 && matches.first().result == "DRAW" && repository.getOngoingGameOnce() == null) {
                    return@repeat
                }
                Thread.sleep(15)
            }

            val finalMatches = repository.allMatchesFlow.first()
            assertEquals("Finishing auto-saved game must update row without duplicating", 1, finalMatches.size)
            assertEquals("DRAW", finalMatches.first().result)
            assertEquals(2, finalMatches.first().moveCount)
            assertEquals("e4|e5|Nf3|Nc6", finalMatches.first().movesSanCsv)
            assertEquals(null, repository.getOngoingGameOnce())
        } finally {
            vmStore2.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `delete particular match removes only targeted match from history after confirmation`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val dataStore = com.example.data.preferences.SettingsDataStore(context)
        val vmStore = androidx.lifecycle.ViewModelStore()
        val mainVm = com.example.ui.viewmodel.MainViewModel(repository, dataStore)
        vmStore.put("delHistory", mainVm)
        try {
            val mistakeId = repository.recordCompletedMatch(
                whiteName = "Player", blackName = "MistakeBot",
                opponentRating = 1200, playerSide = PieceColor.WHITE,
                variant = GameVariant.STANDARD, category = TimeControlCategory.RAPID,
                timeControlLabel = "10+0", chess960Position = 518,
                result = GameResult.BLACK_WIN, termination = "Resignation",
                openingEco = "C20", openingName = "Mistake Game",
                movesSan = listOf("f3", "e5"),
                startFen = ChessBoard.STANDARD_FEN, finalFen = ChessBoard.STANDARD_FEN,
                durationSeconds = 12, accuracyPercent = 50.0, pgnText = "", isRated = false
            )
            val keeperId = repository.recordCompletedMatch(
                whiteName = "Player", blackName = "KeeperBot",
                opponentRating = 1400, playerSide = PieceColor.WHITE,
                variant = GameVariant.STANDARD, category = TimeControlCategory.RAPID,
                timeControlLabel = "10+0", chess960Position = 518,
                result = GameResult.WHITE_WIN, termination = "Checkmate",
                openingEco = "C50", openingName = "Keeper Win",
                movesSan = listOf("e4", "e5"),
                startFen = ChessBoard.STANDARD_FEN, finalFen = ChessBoard.STANDARD_FEN,
                durationSeconds = 90, accuracyPercent = 93.0, pgnText = "", isRated = false
            )

            mainVm.openProfileTab(1)
            val currentMatches = repository.allMatchesFlow.first()
            assertEquals(2, currentMatches.size)

            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    val liveMatches by repository.allMatchesFlow.collectAsState(initial = currentMatches)
                    com.example.ui.screens.ProfileScreen(
                        mainViewModel = mainVm,
                        profile = PlayerProfileEntity(),
                        matches = liveMatches,
                        ratingSnapshots = emptyList(),
                        achievements = emptyList(),
                        settings = com.example.data.preferences.UserSettings(),
                        onOpenMatchAnalysis = {},
                        onDeleteMatch = { id -> mainVm.deleteMatch(id) }
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("delete_match_btn_$mistakeId").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("confirm_delete_match_btn").performClick()

            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (repository.allMatchesFlow.first().size == 1) return@repeat
                Thread.sleep(15)
            }

            val remaining = repository.allMatchesFlow.first()
            assertEquals(1, remaining.size)
            assertEquals(keeperId, remaining.first().id)
            assertEquals("KeeperBot", remaining.first().blackName)
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `opening explorer is accessible from home play and analyze presets`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val gameVm = com.example.ui.viewmodel.GameViewModel(repository, com.example.data.SoundEffectManager())
        val analysisVm = com.example.ui.viewmodel.AnalysisViewModel(repository)
        vmStore.put("expGame", gameVm)
        vmStore.put("expAna", analysisVm)
        try {
            gameVm.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY,
                    isRated = false
                )
            )
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (gameVm.state.value.config.opponentMode == com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY) return@repeat
                Thread.sleep(10)
            }

            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PlayScreen(
                        gameViewModel = gameVm,
                        settings = com.example.data.preferences.UserSettings(),
                        onAnalyzeMatch = {}
                    )
                }
            }
            composeRule.waitForIdle()

            // Toggle Opening Explorer inside PlayScreen and tap e4 book move
            composeRule.onNodeWithTag("game_controls_bar")
                .performScrollTo()
                .performScrollToNode(hasTestTag("play_opening_explorer_btn"))
            composeRule.onNodeWithTag("play_opening_explorer_btn").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("opening_explorer_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("explorer_move_e4").performScrollTo().performClick()
            composeRule.waitForIdle()

            assertEquals(listOf("e4"), gameVm.state.value.sanHistory)
            val replyMoves = gameVm.state.value.openingExplorerPosition?.moves?.map { it.san }.orEmpty()
            assertTrue("Expected Sicilian c5 reply in live Opening Explorer, got $replyMoves", replyMoves.contains("c5"))

            // Preset chips in AnalysisViewModel load Sicilian opening cleanly
            analysisVm.loadOpeningPreset("Sicilian", listOf("e4", "c5"))
            assertEquals(listOf("e4", "c5"), analysisVm.state.value.sanMoves)
            assertTrue(analysisVm.state.value.explorerPosition?.moves?.any { it.san == "Nf3" } == true)

            repeat(30) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (repository.allMatchesFlow.first().isNotEmpty()) return@repeat
                Thread.sleep(15)
            }
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `fen import validates malformed strings and runs position review with candidate lines`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val invalid = ChessBoard.validateAndParseFen("8/8/8/8/8/8/8/8 w - - 0 1")
        assertTrue(!invalid.isValid)
        assertNotNull(invalid.errorMessage)

        val valid = ChessBoard.validateAndParseFen("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1")
        assertTrue(valid.isValid)
        assertNotNull(valid.board)

        val vmStore = androidx.lifecycle.ViewModelStore()
        val analysisVm = com.example.ui.viewmodel.AnalysisViewModel(repository)
        vmStore.put("fenAna", analysisVm)
        var launchedPlayFen: String? = null
        try {
            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.AnalyzeScreen(
                        analysisViewModel = analysisVm,
                        settings = com.example.data.preferences.UserSettings(),
                        onPlayFromFen = { fen -> launchedPlayFen = fen }
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("analyze_list")
                .performScrollToNode(hasTestTag("analyze_import_fen_btn"))
            composeRule.onNodeWithTag("analyze_import_fen_btn").performClick()
            composeRule.waitForIdle()

            // Verify invalid FEN disables Import & Review and shows error banner
            composeRule.onNodeWithTag("fen_input_field").performTextClearance()
            composeRule.onNodeWithTag("fen_input_field").performTextInput("invalid_fen")
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("fen_validation_error").assertIsDisplayed()
            composeRule.onNodeWithTag("confirm_fen_import_btn").assertIsNotEnabled()

            // Tap Back-Rank Mate sample preset and import
            composeRule.onNodeWithTag("sample_fen_back_rank").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("confirm_fen_import_btn").assertIsEnabled().performClick()

            repeat(60) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (analysisVm.state.value.fenPositionReview != null) return@repeat
                Thread.sleep(20)
            }
            composeRule.waitForIdle()

            val review = analysisVm.state.value.fenPositionReview
            assertNotNull("FEN position review must populate", review)
            assertTrue(review!!.topCandidateLines.isNotEmpty())

            composeRule.onNodeWithTag("analyze_list")
                .performScrollToNode(hasTestTag("play_from_fen_btn"))
            composeRule.onNodeWithTag("fen_candidate_0").assertIsDisplayed()
            composeRule.onNodeWithTag("play_from_fen_btn").performClick()
            composeRule.waitForIdle()
            assertEquals("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1", launchedPlayFen)
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `untimed mode in-game timer controls and otb dual clock sheet work cleanly`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val gameVm = com.example.ui.viewmodel.GameViewModel(repository, com.example.data.SoundEffectManager())
        vmStore.put("timerVm", gameVm)
        try {
            // Timed game: test Pause/Resume and +15s bonus
            gameVm.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY,
                    timeControl = com.example.chess.engine.TimeControl.PRESETS[4], // 5+0
                    isRated = false
                )
            )
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (gameVm.state.value.config.opponentMode == com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY) return@repeat
                Thread.sleep(10)
            }
            val initialWhiteMs = gameVm.state.value.whiteTimeMs
            var otbOpened = false

            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PlayScreen(
                        gameViewModel = gameVm,
                        settings = com.example.data.preferences.UserSettings(),
                        onAnalyzeMatch = {},
                        onOpenTimerSheet = { otbOpened = true }
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("play_timer_controls_bar").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("timer_pause_resume_btn").performClick()
            composeRule.waitForIdle()
            assertTrue(gameVm.state.value.isClockPaused)

            composeRule.onNodeWithTag("timer_add_15s_btn").performClick()
            composeRule.waitForIdle()
            assertTrue(gameVm.state.value.whiteTimeMs >= initialWhiteMs + 14_000L)

            composeRule.onNodeWithTag("timer_open_otb_btn").performClick()
            assertTrue(otbOpened)

            // Untimed game disables timer pause/+15s and renders infinity symbol
            gameVm.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY,
                    timeControl = com.example.chess.engine.TimeControl.UNTIMED,
                    isRated = false
                )
            )
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (gameVm.state.value.config.timeControl.isUntimed) return@repeat
                Thread.sleep(10)
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Timer: Untimed (∞)").performScrollTo().assertIsDisplayed()
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `game pause button pauses untimed match blocks moves and resumes via overlay`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val gameVm = com.example.ui.viewmodel.GameViewModel(repository, com.example.data.SoundEffectManager())
        vmStore.put("pauseGameVm", gameVm)
        try {
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (gameVm.state.value.boardHistory.isNotEmpty()) return@repeat
                Thread.sleep(10)
            }
            gameVm.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY,
                    timeControl = com.example.chess.engine.TimeControl.UNTIMED,
                    isRated = false
                )
            )
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (gameVm.state.value.config.timeControl.isUntimed) return@repeat
                Thread.sleep(10)
            }

            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PlayScreen(
                        gameViewModel = gameVm,
                        settings = com.example.data.preferences.UserSettings(),
                        onAnalyzeMatch = {}
                    )
                }
            }
            composeRule.waitForIdle()

            // Tap Pause button in GameControlsBar even in untimed mode
            composeRule.onNodeWithTag("game_controls_bar")
                .performScrollTo()
                .performScrollToNode(hasTestTag("game_pause_btn"))
            composeRule.onNodeWithTag("game_pause_btn").performClick()
            composeRule.waitForIdle()

            assertTrue(gameVm.state.value.isClockPaused)
            composeRule.onNodeWithTag("game_paused_overlay").performScrollTo().assertIsDisplayed()

            // Moves are blocked while match is paused
            gameVm.onSquareTapped(com.example.chess.engine.Square.of(4, 1))
            gameVm.onSquareTapped(com.example.chess.engine.Square.of(4, 3))
            composeRule.waitForIdle()
            assertTrue(gameVm.state.value.sanHistory.isEmpty())

            // Resume via board pause overlay CTA and verify moves work again
            composeRule.onNodeWithTag("paused_overlay_resume_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertFalse(gameVm.state.value.isClockPaused)

            gameVm.onSquareTapped(com.example.chess.engine.Square.of(4, 1))
            gameVm.onSquareTapped(com.example.chess.engine.Square.of(4, 3))
            composeRule.waitForIdle()
            assertEquals(listOf("e4"), gameVm.state.value.sanHistory)
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `otb dual clock sheet taps increment moves and resets cleanly`() {
        var appliedTc: com.example.chess.engine.TimeControl? = null
        composeRule.setContent {
            GrandmasterTheme(darkTheme = true) {
                com.example.ui.components.ChessTimerSheetContent(
                    initialTimeControl = com.example.chess.engine.TimeControl.PRESETS[3], // 3+2
                    onApplyToNewGame = { tc -> appliedTc = tc },
                    onClose = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("otb_chess_timer_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("otb_pad_white").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("otb_pad_black").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("otb_reset_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("otb_start_match_with_timer_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("3+2", appliedTc?.label)
    }

    @Test
    fun `redesigned home screen exposes otb clock fen import untimed chip and tournament hub`() {
        var timerOpened = false
        var competeOpened = false
        var boardEditorOpened = false

        composeRule.setContent {
            GrandmasterTheme(darkTheme = true) {
                HomeScreen(
                    profile = PlayerProfileEntity(),
                    recentMatches = emptyList(),
                    announcements = emptyList(),
                    dailyRewardBannerXp = null,
                    onClaimDailyReward = {},
                    onDismissRewardBanner = {},
                    onStartGame = {},
                    onOpenFischerHub = {},
                    onOpenDailyPuzzle = {},
                    onOpenMatchAnalysis = {},
                    onOpenCompete = { competeOpened = true },
                    onOpenChessTimer = { timerOpened = true },
                    onOpenBoardEditor = { boardEditorOpened = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_open_timer_btn").performClick()
        assertTrue(timerOpened)

        composeRule.onNodeWithTag("home_open_board_editor_btn").performClick()
        assertTrue(boardEditorOpened)

        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("home_tournaments_card"))
        composeRule.onNodeWithTag("home_tournaments_card").performClick()
        assertTrue(competeOpened)
    }

    @Test
    fun `multi-player scheduled tournament supports win-based scoring and simultaneous play plus organizing`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val dataStore = com.example.data.preferences.SettingsDataStore(context)
        val vmStore = androidx.lifecycle.ViewModelStore()
        val mainVm = com.example.ui.viewmodel.MainViewModel(repository, dataStore)
        vmStore.put("tournVm", mainVm)
        try {
            val tId = repository.createTournament(
                title = "Win Advance Simul",
                systemType = "WIN_ADVANCE",
                variant = GameVariant.STANDARD,
                timeControlLabel = "5+0",
                maxRounds = 3,
                scoringMode = "WIN_ADVANCE",
                simultaneousMode = true,
                multiPlayerSimul = true,
                desiredPlayerCount = 6,
                customPlayers = listOf("Alice_Custom" to 1520, "Bob_Custom" to 1480),
                startDelayMinutes = 0,
                roundIntervalMinutes = 15,
                includeSelf = true
            )

            val participants = repository.observeTournamentParticipants(tId).first()
            assertEquals(6, participants.size)
            assertTrue(participants.any { it.playerName == "Alice_Custom" })
            assertTrue(participants.any { it.playerName == "Bob_Custom" })

            val rd1Matches = repository.observeTournamentMatches(tId).first().filter { it.roundNumber == 1 }
            // Multi-player simul pairs human against multiple opponents concurrently in Round 1
            val humanBoards = rd1Matches.filter { it.isHumanTable }
            assertEquals(3, humanBoards.size)
            assertEquals(4, rd1Matches.size) // 3 human simul boards + 1 adjacent pairing = 4 tables for 6 players

            val profile = repository.profileFlow.first()!!
            val tournaments = repository.tournamentsFlow.first()

            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.CompeteScreen(
                        mainViewModel = mainVm,
                        profile = profile,
                        settings = com.example.data.preferences.UserSettings(),
                        tournaments = tournaments,
                        clubMembers = emptyList(),
                        reports = emptyList(),
                        announcements = emptyList(),
                        matches = emptyList(),
                        onStartTournamentOrChallengeGame = {}
                    )
                }
            }
            composeRule.waitForIdle()

            // Select the newly created tournament card & inspect Live Tables + Schedule
            composeRule.onNodeWithText("Win Advance Simul").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("tournaments_list")
                .performScrollToNode(hasTestTag("tournament_subtab_schedule"))
            composeRule.onNodeWithTag("tournament_subtab_schedule").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("tournaments_list")
                .performScrollToNode(hasTestTag("tournament_schedule_section"))
            composeRule.onNodeWithTag("tournament_schedule_section").assertIsDisplayed()
            composeRule.onNodeWithTag("tournaments_list")
                .performScrollToNode(hasTestTag("schedule_round_1"))
            composeRule.onNodeWithTag("schedule_round_1").assertIsDisplayed()
            composeRule.onNodeWithTag("tournaments_list")
                .performScrollToNode(hasTestTag("schedule_round_3"))
            composeRule.onNodeWithTag("schedule_round_3").assertIsDisplayed()

            // Return to Tables and resolve another table as Organizer while human table #1 stays pending or plays
            composeRule.onNodeWithTag("tournaments_list")
                .performScrollToNode(hasTestTag("tournament_subtab_tables"))
            composeRule.onNodeWithTag("tournament_subtab_tables").performClick()
            composeRule.waitForIdle()
            val nonHumanOrSecondTable = rd1Matches.last()
            val forcedWinForWhite = GameResult.WHITE_WIN
            mainVm.resolveTournamentTable(tId, nonHumanOrSecondTable.id, forcedWinForWhite)
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                val refreshed = repository.observeTournamentMatches(tId).first()
                if (refreshed.first { it.id == nonHumanOrSecondTable.id }.result == "WHITE_WIN") return@repeat
                Thread.sleep(15)
            }

            // Win-based scoring awards 3.0 pts (pointsTimesTwo == 6) for a win!
            val updatedParticipants = repository.observeTournamentParticipants(tId).first()
            val winner = updatedParticipants.first { it.playerName == nonHumanOrSecondTable.whitePlayer }
            assertEquals(1, winner.wins)
            assertEquals(6, winner.pointsTimesTwo)
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `logical graph supports color palette switching and zoom pan controls`() {
        val sampleMoves = listOf(
            com.example.chess.engine.AnalyzedMove(
                plyIndex = 0,
                moveNumber = 1,
                isWhite = true,
                playedSan = "e4",
                bestSan = "e4",
                evalBeforeCp = 15,
                evalAfterCp = 30,
                mateBefore = null,
                mateAfter = null,
                cpLoss = 0,
                classification = com.example.chess.engine.MoveClassification.BEST,
                fenAfter = ChessBoard.STANDARD_FEN
            ),
            com.example.chess.engine.AnalyzedMove(
                plyIndex = 1,
                moveNumber = 1,
                isWhite = false,
                playedSan = "e5",
                bestSan = "e5",
                evalBeforeCp = 30,
                evalAfterCp = 25,
                mateBefore = null,
                mateAfter = null,
                cpLoss = 0,
                classification = com.example.chess.engine.MoveClassification.GOOD,
                fenAfter = ChessBoard.STANDARD_FEN
            ),
            com.example.chess.engine.AnalyzedMove(
                plyIndex = 2,
                moveNumber = 2,
                isWhite = true,
                playedSan = "Qh5",
                bestSan = "Nf3",
                evalBeforeCp = 25,
                evalAfterCp = -180,
                mateBefore = null,
                mateAfter = null,
                cpLoss = 205,
                classification = com.example.chess.engine.MoveClassification.BLUNDER,
                fenAfter = ChessBoard.STANDARD_FEN
            )
        )

        composeRule.setContent {
            GrandmasterTheme(darkTheme = true) {
                com.example.ui.components.LogicalEvalFlowGraph(
                    analyzedMoves = sampleMoves,
                    currentPly = 3,
                    onSelectPly = {},
                    perspectiveSide = com.example.chess.engine.PieceColor.WHITE
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("logical_eval_flow_graph").assertIsDisplayed()
        composeRule.onNodeWithTag("graph_zoom_level").assertTextEquals("1.0x")

        composeRule.onNodeWithTag("graph_color_OCEAN").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("graph_zoom_in_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("graph_zoom_level").assertTextEquals("1.5x")

        composeRule.onNodeWithTag("graph_zoom_reset_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("graph_zoom_level").assertTextEquals("1.0x")
    }

    @Test
    fun `play screen shows pause resign skill option user rating and upgraded coach david`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val gameVm = com.example.ui.viewmodel.GameViewModel(repository, com.example.data.SoundEffectManager())
        vmStore.put("playEnhancementsVm", gameVm)
        try {
            gameVm.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.VS_AI,
                    timeControl = com.example.chess.engine.TimeControl.PRESETS[5], // 10+0 Rapid
                    aiSkillLevel = 4,
                    customOpponentRating = 1400,
                    chosenColor = com.example.chess.engine.PieceColor.WHITE,
                    coachDavidEnabled = true,
                    isRated = true
                )
            )
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (gameVm.state.value.config.coachDavidEnabled) return@repeat
                Thread.sleep(10)
            }

            val adjustedRatings = mutableListOf<Pair<String, Int>>()
            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PlayScreen(
                        gameViewModel = gameVm,
                        settings = com.example.data.preferences.UserSettings(),
                        onAnalyzeMatch = {},
                        playerProfile = PlayerProfileEntity(rapidRating = 1280),
                        onAdjustUserRating = { fmt, delta -> adjustedRatings.add(fmt to delta) }
                    )
                }
            }
            composeRule.waitForIdle()

            // Pause & Resign are prominently available directly in GameControlsBar
            composeRule.onNodeWithTag("game_controls_bar")
                .performScrollTo()
                .performScrollToNode(hasTestTag("game_pause_btn"))
            composeRule.onNodeWithTag("game_pause_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("game_controls_bar")
                .performScrollToNode(hasTestTag("game_resign_btn"))
            composeRule.onNodeWithTag("game_resign_btn").assertIsDisplayed()

            // Live AI Skill switcher works
            composeRule.onNodeWithTag("play_skill_option_chip").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("quick_skill_chip_7").performScrollTo().performClick()
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (gameVm.state.value.config.aiSkillLevel == 7) return@repeat
                Thread.sleep(10)
            }
            assertEquals(7, gameVm.state.value.config.aiSkillLevel)
            assertEquals(2100, gameVm.state.value.blackRating)

            // User Rating pill opens calibration dialog
            composeRule.onNodeWithTag("play_user_rating_pill").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("quick_user_rating_plus_btn").performClick()
            composeRule.waitForIdle()
            assertEquals(listOf("RAPID" to 50), adjustedRatings)
            composeRule.onNodeWithText("Close").performClick()
            composeRule.waitForIdle()

            // Upgraded Coach David: Top 3 Moves + Play Best Move
            composeRule.onNodeWithTag("coach_candidates_btn").performScrollTo().performClick()
            repeat(60) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                val fb = gameVm.state.value.coachFeedback
                if (!gameVm.state.value.isCoachAnalyzing && fb != null && fb.candidateMoves.isNotEmpty()) return@repeat
                Thread.sleep(15)
            }
            val fb = gameVm.state.value.coachFeedback!!
            assertTrue(fb.candidateMoves.size in 1..3)
            assertTrue(fb.depthReached >= 4)

            composeRule.onNodeWithTag("coach_play_best_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertTrue(gameVm.state.value.sanHistory.isNotEmpty())

            // Resign button triggers confirmation and terminates match cleanly
            composeRule.onNodeWithTag("game_controls_bar")
                .performScrollTo()
                .performScrollToNode(hasTestTag("game_resign_btn"))
            composeRule.onNodeWithTag("game_resign_btn").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("confirm_resign_btn").performClick()
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (gameVm.state.value.result != GameResult.IN_PROGRESS) return@repeat
                Thread.sleep(10)
            }
            assertEquals(GameResult.BLACK_WIN, gameVm.state.value.result)
            assertEquals(com.example.chess.engine.TerminationReason.RESIGNATION, gameVm.state.value.termination)
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `settings tab supports user rating calibration 8-tier skill selector untimed clock and game switches`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val settingsStore = com.example.data.preferences.SettingsDataStore(context)
        val vmStore = androidx.lifecycle.ViewModelStore()
        val mainVm = com.example.ui.viewmodel.MainViewModel(repository, settingsStore)
        vmStore.put("settingsFullVm", mainVm)
        try {
            mainVm.openProfileTab(2)
            composeRule.setContent {
                val liveProfile by mainVm.profile.collectAsState()
                val liveSettings by mainVm.settings.collectAsState()
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.ProfileScreen(
                        mainViewModel = mainVm,
                        profile = liveProfile,
                        matches = emptyList(),
                        ratingSnapshots = emptyList(),
                        achievements = emptyList(),
                        settings = liveSettings,
                        onOpenMatchAnalysis = {}
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("profile_settings_list").performScrollToNode(hasTestTag("settings_elo_plus_btn"))
            val beforeRating = mainVm.profile.value.rapidRating
            composeRule.onNodeWithTag("settings_elo_plus_btn").performScrollTo().performClick()
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (mainVm.profile.value.rapidRating == beforeRating + 50) return@repeat
                Thread.sleep(10)
            }
            assertEquals(beforeRating + 50, mainVm.profile.value.rapidRating)

            composeRule.onNodeWithTag("profile_settings_list").performScrollToNode(hasTestTag("settings_skill_row"))
            composeRule.onNodeWithTag("settings_skill_row").performScrollToNode(hasTestTag("settings_skill_chip_6"))
            composeRule.onNodeWithTag("settings_skill_chip_6").performClick()
            repeat(30) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (settingsStore.settingsFlow.first().defaultOpponentElo == 1900) return@repeat
                Thread.sleep(10)
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Default Opponent Elo: 1900").performScrollTo().assertIsDisplayed()

            composeRule.onNodeWithTag("profile_settings_list").performScrollToNode(hasTestTag("untimed_time_chip"))
            composeRule.onNodeWithTag("untimed_time_chip").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("profile_settings_list").performScrollToNode(hasTestTag("settings_notation_UCI"))
            composeRule.onNodeWithTag("settings_notation_UCI").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("profile_settings_list").performScrollToNode(hasTestTag("settings_confirm_move_switch"))
            composeRule.onNodeWithTag("settings_confirm_move_switch").performScrollTo().performClick()
            composeRule.waitForIdle()

            repeat(30) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                val cur = settingsStore.settingsFlow.first()
                if (cur.selectedTimeControlLabel == "Untimed" && cur.notationDisplayMode == "UCI" && cur.confirmMoveBeforeSending) {
                    return@repeat
                }
                Thread.sleep(10)
            }
            val updated = settingsStore.settingsFlow.first()
            assertEquals("Untimed", updated.selectedTimeControlLabel)
            assertEquals("UCI", updated.notationDisplayMode)
            assertTrue(updated.confirmMoveBeforeSending)
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `sound effect manager vibration mode respects on off toggle independently of audio`() {
        val soundMgr = com.example.data.SoundEffectManager()
        soundMgr.attachContext(context)
        try {
            // Vibration ON even when audio is muted
            soundMgr.configure(volume = 0.85f, pack = com.example.data.SoundPack.CLASSIC_WOOD, vibration = true)
            soundMgr.clearRecordedEvents()

            soundMgr.play(com.example.data.SoundEffect.CHECK, enabled = false, vibrate = true)
            assertEquals(1, soundMgr.vibrationCount.value)
            assertEquals(com.example.data.SoundEffect.CHECK, soundMgr.lastVibratedEffect.value)

            // Vibration OFF suppresses haptics even when sound plays
            soundMgr.clearRecordedEvents()
            soundMgr.configure(volume = 0.85f, pack = com.example.data.SoundPack.CLASSIC_WOOD, vibration = false)
            soundMgr.play(com.example.data.SoundEffect.MOVE, enabled = true)
            assertEquals(0, soundMgr.vibrationCount.value)
            assertEquals(null, soundMgr.lastVibratedEffect.value)
            assertEquals(com.example.data.SoundEffect.MOVE, soundMgr.lastPlayedEffect.value)
        } finally {
            soundMgr.release()
        }
    }

    @Test
    fun `minimized move notifier sends check alert and switches channel when vibration off or notifications off`() {
        val notifier = com.example.data.notifications.ChessMoveNotifier(context)
        notifier.setAppForeground(false)

        // Check move while minimized with vibration ON
        notifier.configure(notificationsEnabled = true, vibrationEnabled = true)
        notifier.notifyOpponentOrEndIfMinimized(
            opponentName = "Ares AI",
            moveSan = "Qh4+",
            nextTurnLabel = "White",
            isCheck = true,
            gameOverResult = GameResult.IN_PROGRESS,
            termination = com.example.chess.engine.TerminationReason.NONE
        )
        val checkAlert = notifier.lastAlert.value
        assertNotNull(checkAlert)
        assertTrue(checkAlert!!.isCheck)
        assertTrue(checkAlert.vibrationTriggered)
        assertEquals(com.example.data.notifications.ChessMoveNotifier.CHANNEL_ID, checkAlert.channelUsed)

        // Check move while minimized with vibration OFF uses quiet vibration channel
        notifier.configure(notificationsEnabled = true, vibrationEnabled = false)
        notifier.notifyOpponentOrEndIfMinimized(
            opponentName = "Ares AI",
            moveSan = "Nf6",
            nextTurnLabel = "White",
            isCheck = false,
            gameOverResult = GameResult.IN_PROGRESS,
            termination = com.example.chess.engine.TerminationReason.NONE
        )
        val quietAlert = notifier.lastAlert.value
        assertNotNull(quietAlert)
        assertTrue(!quietAlert!!.vibrationTriggered)
        assertEquals(com.example.data.notifications.ChessMoveNotifier.CHANNEL_ID_QUIET_VIB, quietAlert.channelUsed)

        // Notifications OFF ignores background move alerts
        val quietNotifier = com.example.data.notifications.ChessMoveNotifier(context)
        quietNotifier.setAppForeground(false)
        quietNotifier.configure(notificationsEnabled = false, vibrationEnabled = false)
        quietNotifier.notifyOpponentOrEndIfMinimized(
            opponentName = "Ares AI",
            moveSan = "Bc5",
            nextTurnLabel = "White",
            isCheck = false,
            gameOverResult = GameResult.IN_PROGRESS,
            termination = com.example.chess.engine.TerminationReason.NONE
        )
        assertEquals(null, quietNotifier.lastAlert.value)
    }

    @Test
    fun `analysis viewmodel plays move and check sound effects during exploration`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val soundMgr = com.example.data.SoundEffectManager()
        soundMgr.attachContext(context)
        val vmStore = androidx.lifecycle.ViewModelStore()
        val analysisVm = com.example.ui.viewmodel.AnalysisViewModel(repository, soundMgr)
        vmStore.put("analysisSfx", analysisVm)
        try {
            analysisVm.syncSound(
                enabled = true,
                volume = 0.9f,
                pack = com.example.data.SoundPack.CRYSTAL_GLASS,
                vibration = true
            )
            soundMgr.clearRecordedEvents()

            // Play 1. e4 on analysis board -> MOVE sound
            analysisVm.onSquareTapped(com.example.chess.engine.Square.fromAlgebraic("e2"))
            analysisVm.onSquareTapped(com.example.chess.engine.Square.fromAlgebraic("e4"))
            assertEquals(com.example.data.SoundEffect.MOVE, soundMgr.lastPlayedEffect.value)
            assertEquals(1, soundMgr.vibrationCount.value)
        } finally {
            soundMgr.release()
            vmStore.clear()
        }
    }

    @Test
    fun `play screen quick sound and vibration pills toggle state`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val gameVm = com.example.ui.viewmodel.GameViewModel(repository, com.example.data.SoundEffectManager())
        vmStore.put("gameAudioUi", gameVm)

        try {
            var toggledSound: Boolean? = null
            var toggledVib: Boolean? = null

            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PlayScreen(
                        gameViewModel = gameVm,
                        settings = com.example.data.preferences.UserSettings(),
                        onAnalyzeMatch = {},
                        onToggleSound = { toggledSound = it },
                        onToggleVibration = { toggledVib = it }
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("play_sound_toggle_pill").performScrollTo().performClick()
            composeRule.onNodeWithTag("play_vibration_toggle_pill").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals(false, toggledSound)
            assertEquals(false, toggledVib)
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `profile settings vibration notifications and reset work properly`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val settingsStore = com.example.data.preferences.SettingsDataStore(context)
        settingsStore.updateSettings {
            it.copy(
                vibrationEnabled = false,
                backgroundNotificationsEnabled = false,
                soundVolume = 0.25f,
                soundPack = com.example.data.SoundPack.RETRO_ARCADE
            )
        }
        val vmStore = androidx.lifecycle.ViewModelStore()
        val mainVm = com.example.ui.viewmodel.MainViewModel(repository, settingsStore)
        vmStore.put("mainAudioUi", mainVm)

        suspend fun awaitSettings(predicate: (com.example.data.preferences.UserSettings) -> Boolean): com.example.data.preferences.UserSettings {
            repeat(80) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                composeRule.waitForIdle()
                val current = settingsStore.settingsFlow.first()
                if (predicate(current)) return current
                Thread.sleep(15)
            }
            return settingsStore.settingsFlow.first()
        }

        try {
            mainVm.openProfileTab(2)

            composeRule.setContent {
                val liveSettings by mainVm.settings.collectAsState()
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.ProfileScreen(
                        mainViewModel = mainVm,
                        profile = PlayerProfileEntity(),
                        matches = emptyList(),
                        ratingSnapshots = emptyList(),
                        achievements = emptyList(),
                        settings = liveSettings,
                        onOpenMatchAnalysis = {}
                    )
                }
            }
            composeRule.waitForIdle()
            awaitSettings { !it.vibrationEnabled && !it.backgroundNotificationsEnabled }

            composeRule.onNodeWithTag("profile_settings_list")
                .performScrollToNode(hasTestTag("settings_reset_audio_btn"))
            composeRule.onNodeWithTag("settings_vibration_switch").performScrollTo().performClick()
            val afterVibOn = awaitSettings { it.vibrationEnabled }
            assertEquals(true, afterVibOn.vibrationEnabled)

            composeRule.onNodeWithTag("settings_bg_notifications_switch").performScrollTo().performClick()
            val afterNotifOn = awaitSettings { it.backgroundNotificationsEnabled }
            assertEquals(true, afterNotifOn.backgroundNotificationsEnabled)

            composeRule.onNodeWithTag("settings_vibration_switch").performScrollTo().performClick()
            val afterVibOff = awaitSettings { !it.vibrationEnabled }
            assertEquals(false, afterVibOff.vibrationEnabled)

            composeRule.onNodeWithTag("settings_reset_audio_btn").performScrollTo().performClick()
            val reset = awaitSettings {
                it.soundEnabled &&
                    it.vibrationEnabled &&
                    it.backgroundNotificationsEnabled &&
                    it.soundPack == com.example.data.SoundPack.CLASSIC_WOOD
            }
            assertTrue(reset.soundEnabled)
            assertTrue(reset.vibrationEnabled)
            assertTrue(reset.backgroundNotificationsEnabled)
            assertEquals(com.example.data.SoundPack.CLASSIC_WOOD, reset.soundPack)
            assertEquals(0.85f, reset.soundVolume, 0.01f)
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `uploaded fen is preserved across setup sheet changes timer updates and checkpoint restore`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val customFen = "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1"
        val vmStore = androidx.lifecycle.ViewModelStore()
        val gameVm = com.example.ui.viewmodel.GameViewModel(repository, com.example.data.SoundEffectManager())
        vmStore.put("fenPreservationVm", gameVm)

        try {
            gameVm.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.VS_AI,
                    timeControl = com.example.chess.engine.TimeControl.PRESETS[4], // 5+0
                    chosenColor = com.example.chess.engine.PieceColor.WHITE,
                    coachDavidEnabled = true,
                    initialFen = customFen,
                    isRated = false
                )
            )
            repeat(50) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (gameVm.state.value.startFen == customFen) return@repeat
                Thread.sleep(10)
            }
            assertEquals(customFen, gameVm.state.value.startFen)

            // Updating active match timer keeps the custom FEN and board intact
            gameVm.updateTimeControlForActiveMatch(com.example.chess.engine.TimeControl.PRESETS.first { it.label == "3+2" })
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            assertEquals("3+2", gameVm.state.value.config.timeControl.label)
            assertEquals(customFen, gameVm.state.value.startFen)
            assertEquals(180_000L, gameVm.state.value.whiteTimeMs)

            // Opening NewGameSetupSheet and changing settings preserves the active custom FEN
            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PlayScreen(
                        gameViewModel = gameVm,
                        settings = com.example.data.preferences.UserSettings(),
                        onAnalyzeMatch = {}
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("open_game_setup_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("setup_fen_input").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("start_configured_game_btn").performScrollTo().performClick()
            repeat(50) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (gameVm.state.value.startFen == customFen) return@repeat
                Thread.sleep(10)
            }
            assertEquals(customFen, gameVm.state.value.startFen)
            assertTrue(gameVm.state.value.board.toFen().startsWith("6k1/5ppp/8/8/8/8/5PPP/3R2K1"))
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `notation input bar coordinates and san format toggle work on play screen`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val settingsStore = com.example.data.preferences.SettingsDataStore(context)
        val vmStore = androidx.lifecycle.ViewModelStore()
        val mainVm = com.example.ui.viewmodel.MainViewModel(repository, settingsStore)
        val gameVm = com.example.ui.viewmodel.GameViewModel(repository, com.example.data.SoundEffectManager())
        vmStore.put("notationMain", mainVm)
        vmStore.put("notationGame", gameVm)

        suspend fun awaitPref(predicate: (com.example.data.preferences.UserSettings) -> Boolean) {
            repeat(80) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                composeRule.waitForIdle()
                if (predicate(mainVm.settings.value)) return
                Thread.sleep(15)
            }
        }

        try {
            gameVm.startNewGame(
                com.example.ui.viewmodel.GameSetupConfig(
                    opponentMode = com.example.ui.viewmodel.PlayOpponentMode.PASS_AND_PLAY,
                    chosenColor = com.example.chess.engine.PieceColor.WHITE
                )
            )
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (gameVm.state.value.board.toFen() == ChessBoard.STANDARD_FEN) return@repeat
                Thread.sleep(10)
            }

            composeRule.setContent {
                val liveSettings by mainVm.settings.collectAsState()
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PlayScreen(
                        gameViewModel = gameVm,
                        settings = liveSettings,
                        onAnalyzeMatch = {},
                        onToggleNotationBar = mainVm::setShowNotationBar,
                        onToggleShowCoordinates = mainVm::setShowCoordinates,
                        onToggleCoordinateFormat = mainVm::setUseCoordinateNotation,
                        onSelectNotationDisplayMode = mainVm::setNotationDisplayMode
                    )
                }
            }
            composeRule.waitForIdle()

            // Expand notation input bar & wait for DataStore preference update
            composeRule.onNodeWithTag("notation_toggle_chip").performScrollTo().performClick()
            awaitPref { it.showNotationBar }

            composeRule.onNodeWithTag("notation_move_input").performScrollTo().performTextInput("e4")
            composeRule.onNodeWithTag("notation_move_submit_btn").performScrollTo().performClick()
            composeRule.waitForIdle()

            assertEquals(listOf("e4"), gameVm.state.value.sanHistory)

            // Switch move list display from SAN to Coordinate format ("e2-e4")
            composeRule.onNodeWithTag("notation_format_chip").performScrollTo().performClick()
            awaitPref { it.useCoordinateNotation }
            composeRule.onNodeWithTag("move_history_card").performScrollTo()
            composeRule.onNodeWithText("e2-e4", substring = true).performScrollTo().assertIsDisplayed()
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `puzzles screen supports notation move entry and renders human friendly top 3 fen review`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val settingsStore = com.example.data.preferences.SettingsDataStore(context)
        val vmStore = androidx.lifecycle.ViewModelStore()
        val mainVm = com.example.ui.viewmodel.MainViewModel(repository, settingsStore)
        val puzzleVm = com.example.ui.viewmodel.PuzzleViewModel(repository, com.example.data.SoundEffectManager())
        vmStore.put("puzzleNotationMain", mainVm)
        vmStore.put("puzzleNotationVm", puzzleVm)

        try {
            val backRankPuzzle = com.example.chess.engine.PuzzleLibrary.ALL_PUZZLES.first()
            puzzleVm.loadPuzzle(backRankPuzzle, isDaily = false)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

            val expectedUci = backRankPuzzle.solutionUci.first()
            composeRule.setContent {
                val liveSettings by mainVm.settings.collectAsState()
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PuzzlesScreen(
                        puzzleViewModel = puzzleVm,
                        profile = PlayerProfileEntity(),
                        attempts = emptyList(),
                        clubMembers = emptyList(),
                        settings = liveSettings.copy(showNotationBar = true),
                        onToggleNotationBar = mainVm::setShowNotationBar,
                        onToggleShowCoordinates = mainVm::setShowCoordinates,
                        onToggleCoordinateFormat = mainVm::setUseCoordinateNotation
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("puzzles_tactics_list")
                .performScrollToNode(hasTestTag("notation_move_input"))
            composeRule.onNodeWithTag("notation_move_input").performTextInput(expectedUci)
            composeRule.onNodeWithTag("notation_move_submit_btn").performClick()
            composeRule.waitForIdle()

            assertTrue(puzzleVm.state.value.uciHistory.isNotEmpty())
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `favourites persist in database and toggle in match history filter and postgame`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val settingsStore = com.example.data.preferences.SettingsDataStore(context)
        val vmStore = androidx.lifecycle.ViewModelStore()
        val mainVm = com.example.ui.viewmodel.MainViewModel(repository, settingsStore)
        vmStore.put("favMainVm", mainVm)
        try {
            val savedId = repository.recordCompletedMatch(
                whiteName = "Hero",
                blackName = "Grandmaster AI Lv.4",
                opponentRating = 1400,
                playerSide = PieceColor.WHITE,
                variant = GameVariant.STANDARD,
                category = TimeControlCategory.RAPID,
                timeControlLabel = "10+0",
                chess960Position = 518,
                result = GameResult.WHITE_WIN,
                termination = "Checkmate",
                openingEco = "C20",
                openingName = "King's Pawn Game",
                movesSan = listOf("e4", "e5", "Qh5", "Nc6", "Bc4", "Nf6", "Qxf7#"),
                startFen = ChessBoard.STANDARD_FEN,
                finalFen = ChessBoard.STANDARD_FEN,
                durationSeconds = 45,
                accuracyPercent = 92.0,
                pgnText = "1. e4 e5 2. Qh5 Nc6 3. Bc4 Nf6 4. Qxf7# 1-0",
                isRated = false
            )
            val savedMatch = repository.getMatchById(savedId)!!
            assertFalse(savedMatch.isFavourite)

            mainVm.openProfileTab(1)
            composeRule.setContent {
                val allMatches by mainVm.allMatches.collectAsState()
                val liveProfile by mainVm.profile.collectAsState()
                val liveSettings by mainVm.settings.collectAsState()
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.ProfileScreen(
                        mainViewModel = mainVm,
                        profile = liveProfile,
                        matches = allMatches,
                        ratingSnapshots = emptyList(),
                        achievements = emptyList(),
                        settings = liveSettings,
                        onOpenMatchAnalysis = {}
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("match_favourite_toggle_$savedId").performClick()
            composeRule.waitForIdle()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

            assertTrue(repository.getMatchById(savedId)!!.isFavourite)
            assertTrue(repository.favouriteMatchesFlow.first().any { it.id == savedId })

            composeRule.onNodeWithTag("history_filter_favourites").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("match_favourite_toggle_$savedId").assertIsDisplayed()
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `board editor screen edits pieces validates fen and converts pgn between san and uci`() {
        var playedFen: String? = null
        composeRule.setContent {
            GrandmasterTheme(darkTheme = true) {
                com.example.ui.screens.BoardEditorScreen(
                    settings = com.example.data.preferences.UserSettings(),
                    onAnalyzePosition = { _, _, _, _ -> },
                    onPlayFromFen = { fen -> playedFen = fen }
                )
            }
        }
        composeRule.waitForIdle()

        // Manual board editor controls
        composeRule.onNodeWithTag("board_editor_list")
            .performScrollToNode(hasTestTag("editor_palette_WQ"))
        composeRule.onNodeWithTag("editor_palette_WQ").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("editor_tool_erase").performScrollTo().assertIsDisplayed().performClick()

        // FEN editor tab
        composeRule.onNodeWithTag("editor_tab_fen").performClick()
        composeRule.waitForIdle()
        val kqFen = "7k/8/5K2/8/8/8/6Q1/8 w - - 0 1"
        composeRule.onNodeWithTag("editor_fen_input").performTextClearance()
        composeRule.onNodeWithTag("editor_fen_input").performTextInput(kqFen)
        composeRule.onNodeWithTag("fen_editor_list").performScrollToNode(hasTestTag("editor_fen_play_btn"))
        composeRule.onNodeWithTag("editor_fen_play_btn").performScrollTo().performClick()
        assertEquals(kqFen, playedFen)

        composeRule.onNodeWithTag("fen_editor_list").performScrollToNode(hasTestTag("editor_apply_fen_btn"))
        composeRule.onNodeWithTag("editor_apply_fen_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("board_editor_list").performScrollToNode(hasTestTag("editor_live_fen_text"))
        composeRule.onNodeWithText(kqFen, substring = true).performScrollTo().assertIsDisplayed()

        // PGN & SAN/UCI converter tab
        composeRule.onNodeWithTag("editor_tab_pgn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_pgn_input").performTextClearance()
        composeRule.onNodeWithTag("editor_pgn_input").performTextInput("1. e4 e5 2. Nf3 Nc6")
        composeRule.onNodeWithTag("editor_pgn_parse_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pgn_editor_list").performScrollToNode(hasTestTag("editor_notation_toggle"))
        composeRule.onNodeWithTag("editor_notation_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pgn_editor_list").performScrollToNode(hasTestTag("editor_san_output"))
        composeRule.onNodeWithTag("editor_san_output").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("pgn_editor_list").performScrollToNode(hasTestTag("editor_uci_output"))
        composeRule.onNodeWithTag("editor_uci_output").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("e2e4 e7e5 g1f3 b8c6", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `advance puzzles supports rush survival and animated solution replay`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val puzzleVm = com.example.ui.viewmodel.PuzzleViewModel(repository, com.example.data.SoundEffectManager())
        vmStore.put("advPuzzleVm", puzzleVm)
        try {
            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.PuzzlesScreen(
                        puzzleViewModel = puzzleVm,
                        profile = PlayerProfileEntity(),
                        attempts = emptyList(),
                        clubMembers = emptyList(),
                        settings = com.example.data.preferences.UserSettings()
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("puzzle_mode_PUZZLE_RUSH").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("puzzles_tactics_list")
                .performScrollToNode(hasTestTag("puzzle_rush_banner"))
            composeRule.onNodeWithTag("puzzle_rush_banner").assertIsDisplayed()

            composeRule.onNodeWithTag("puzzles_tactics_list")
                .performScrollToNode(hasTestTag("puzzle_trainer_modes_row"))
            composeRule.onNodeWithTag("puzzle_mode_SURVIVAL").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("puzzles_tactics_list")
                .performScrollToNode(hasTestTag("puzzle_survival_banner"))
            composeRule.onNodeWithTag("puzzle_survival_banner").assertIsDisplayed()

            composeRule.onNodeWithTag("puzzles_tactics_list")
                .performScrollToNode(hasTestTag("puzzle_replay_solution_btn"))
            composeRule.onNodeWithTag("puzzle_replay_solution_btn").performScrollTo().assertIsDisplayed()
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `compete screen renders auto pair leaderboard and round history`() = runBlocking<Unit> {
        repository.ensureSeeded()
        val settingsStore = com.example.data.preferences.SettingsDataStore(context)
        val vmStore = androidx.lifecycle.ViewModelStore()
        val mainVm = com.example.ui.viewmodel.MainViewModel(repository, settingsStore)
        vmStore.put("competeAdvVm", mainVm)
        try {
            val firstTournId = repository.tournamentsFlow.first().first().id
            repository.startOrAdvanceTournamentRound(firstTournId)

            composeRule.setContent {
                val liveProfile by mainVm.profile.collectAsState()
                val liveTournaments by mainVm.tournaments.collectAsState()
                val liveMembers by mainVm.clubMembers.collectAsState()
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.CompeteScreen(
                        mainViewModel = mainVm,
                        profile = liveProfile,
                        tournaments = liveTournaments,
                        clubMembers = liveMembers,
                        reports = emptyList(),
                        announcements = emptyList(),
                        matches = emptyList(),
                        onStartTournamentOrChallengeGame = {}
                    )
                }
            }
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (mainVm.tournaments.value.any { it.id == firstTournId && it.status == "ACTIVE" }) return@repeat
                Thread.sleep(10)
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("tournaments_list")
                .performScrollToNode(hasTestTag("tournament_auto_pair_btn"))
            composeRule.onNodeWithTag("tournament_auto_pair_btn").performScrollTo().assertIsDisplayed()

            composeRule.onNodeWithTag("tournaments_list")
                .performScrollToNode(hasTestTag("tournament_subtab_leaderboard"))
            composeRule.onNodeWithTag("tournament_subtab_leaderboard").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("tournaments_list")
                .performScrollToNode(hasTestTag("tournament_standings_section"))
            composeRule.onNodeWithTag("tournament_standings_section").performScrollTo().assertIsDisplayed()

            composeRule.onNodeWithTag("tournaments_list")
                .performScrollToNode(hasTestTag("tournament_subtab_history"))
            composeRule.onNodeWithTag("tournament_subtab_history").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("tournaments_list")
                .performScrollToNode(hasTestTag("tournament_history_section"))
            composeRule.onNodeWithTag("tournament_history_section").performScrollTo().assertIsDisplayed()
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `endgame screen renders offline tablebase oracle badge and wdl lines`() {
        val vmStore = androidx.lifecycle.ViewModelStore()
        val endgameVm = com.example.ui.viewmodel.EndgameViewModel(com.example.data.SoundEffectManager())
        vmStore.put("endgameTbVm", endgameVm)
        try {
            repeat(50) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (endgameVm.state.value.tablebaseResult != null) return@repeat
                Thread.sleep(15)
            }
            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    com.example.ui.screens.EndgameScreen(
                        endgameViewModel = endgameVm,
                        settings = com.example.data.preferences.UserSettings()
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("endgame_trainer_list")
                .performScrollToNode(hasTestTag("endgame_tablebase_card"))
            composeRule.onNodeWithTag("endgame_tablebase_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("tablebase_wdl_badge").performScrollTo().assertIsDisplayed()
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }
}

