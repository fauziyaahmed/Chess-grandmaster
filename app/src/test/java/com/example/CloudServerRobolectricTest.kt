package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.chess.engine.ChessBoard
import com.example.data.cloud.CloudMatchRecord
import com.example.data.cloud.CloudTournament
import com.example.data.cloud.LeaderboardEntry
import com.example.data.cloud.UserCloudProfile
import com.example.data.local.ChessDatabase
import com.example.data.local.MatchHistoryEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.TournamentEntity
import com.example.data.local.TournamentParticipantEntity
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.UserSettings
import com.example.data.repository.ChessRepository
import com.example.ui.screens.CompeteScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.GrandmasterTheme
import com.example.ui.viewmodel.CloudUiState
import com.example.ui.viewmodel.MainViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CloudServerRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: ChessDatabase
    private lateinit var repository: ChessRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, ChessDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ChessRepository(db.chessDao())
    }

    @After
    fun tearDown() {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        db.close()
    }

    @Test
    fun `firestore payloads match security rule allowlists and constraints`() {
        val profile = PlayerProfileEntity(
            username = "A", // too short -> normalized to Player_A
            countryCode = "x", // normalized to US
            rapidRating = 4200, // clamped to 3500
            blitzRating = 100 // clamped to 400
        )

        val userCreate = UserCloudProfile.toFirestoreFields("uid_123", profile, includeCreatedAt = true)
        assertEquals("uid_123", userCreate["uid"])
        assertTrue((userCreate["username"] as String).length in 2..30)
        assertTrue((userCreate["countryCode"] as String).length in 2..4)
        assertEquals(3500L, userCreate["rapidRating"])
        assertEquals(400L, userCreate["blitzRating"])
        assertTrue(userCreate.containsKey("createdAt"))
        assertTrue(userCreate.containsKey("updatedAt"))

        val userUpdate = UserCloudProfile.toFirestoreFields("uid_123", profile, includeCreatedAt = false)
        assertFalse(userUpdate.containsKey("uid"))
        assertFalse(userUpdate.containsKey("createdAt"))
        assertTrue(userUpdate.containsKey("updatedAt"))

        val match = MatchHistoryEntity(
            id = 42L,
            whiteName = "Alice",
            blackName = "Bob",
            whiteRatingBefore = 1400,
            whiteRatingAfter = 1418,
            blackRatingBefore = 1400,
            blackRatingAfter = 1382,
            playerSide = "WHITE",
            variant = "STANDARD",
            category = "RAPID",
            timeControlLabel = "10+0",
            chess960Position = 518,
            result = "WHITE_WIN",
            termination = "Checkmate",
            openingEco = "C50",
            openingName = "Italian Game",
            movesSanCsv = "e4,e5",
            startFen = ChessBoard.STANDARD_FEN,
            finalFen = ChessBoard.STANDARD_FEN,
            moveCount = 2,
            durationSeconds = 45L,
            accuracyPercent = 92.5,
            pgnText = "1. e4 e5 1-0",
            isFavourite = true
        )
        val matchCreate = CloudMatchRecord.toFirestoreFields("uid_123", match, includeCreatedAt = true)
        assertEquals("uid_123", matchCreate["userId"])
        assertEquals(42L, matchCreate["localMatchId"])
        assertEquals(true, matchCreate["favourite"])
        assertTrue(matchCreate["category"] in listOf("BULLET", "BLITZ", "RAPID", "CLASSICAL"))

        val lbCreate = LeaderboardEntry.toFirestoreFields("uid_123", profile, listed = true, includeCreatedAt = true)
        assertEquals("uid_123", lbCreate["uid"])
        assertEquals(true, lbCreate["listed"])

        val tournament = TournamentEntity(
            id = 7L,
            title = "Weekend Swiss",
            systemType = "SWISS",
            variant = "STANDARD",
            timeControlLabel = "10+0",
            maxRounds = 5,
            currentRound = 1,
            status = "ACTIVE",
            scheduleText = "Today 8 PM",
            prizeText = "Trophy",
            scoringMode = "CLASSIC",
            playerCount = 8
        )
        val participants = listOf(
            TournamentParticipantEntity(
                tournamentId = 7L,
                playerName = "Alice",
                countryCode = "IN",
                rating = 1600,
                isHuman = true,
                pointsTimesTwo = 4,
                wins = 2
            )
        )
        val tournCreate = CloudTournament.toFirestoreFields("uid_123", "Alice", tournament, participants, listedPublic = true, includeCreatedAt = true)
        assertEquals("uid_123", tournCreate["ownerUid"])
        assertEquals("Weekend Swiss", tournCreate["title"])
        assertTrue((tournCreate["topStandings"] as List<*>).size == 1)

        val tournUpdate = CloudTournament.toFirestoreFields("uid_123", "Alice", tournament, participants, listedPublic = true, includeCreatedAt = false)
        assertEquals(setOf("currentRound", "status", "scheduleText", "topStandings", "listedPublic", "updatedAt"), tournUpdate.keys)
    }

    @Test
    fun `profile dashboard shows Firebase cloud server card account details and controls`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val vmStore = androidx.lifecycle.ViewModelStore()
        val mainVm = MainViewModel(repository, SettingsDataStore(context))
        vmStore.put("main", mainVm)
        var backupClicked = false
        var signOutClicked = false
        var toggledLeaderboard: Boolean? = null
        try {
            mainVm.openProfileTab(0)
            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    ProfileScreen(
                        mainViewModel = mainVm,
                        profile = PlayerProfileEntity(username = "CloudGM", rapidRating = 1620),
                        matches = emptyList(),
                        ratingSnapshots = emptyList(),
                        achievements = emptyList(),
                        settings = UserSettings(listedOnLeaderboard = true),
                        onOpenMatchAnalysis = {},
                        cloudUserEmail = "player@example.com",
                        cloudUserUid = "firebase_uid_987654321",
                        cloudSyncNotice = "Synced 3 matches to Firestore",
                        isCloudSyncing = false,
                        cloudSyncedMatchCount = 3,
                        onToggleLeaderboardListing = { toggledLeaderboard = it },
                        onBackupNow = { backupClicked = true },
                        onSignOutGoogle = { signOutClicked = true }
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("profile_dashboard_list")
                .performScrollToNode(hasTestTag("profile_cloud_card"))
            composeRule.onNodeWithTag("profile_cloud_card").assertIsDisplayed()
            composeRule.onNodeWithTag("profile_cloud_backup_btn").performScrollTo().performClick()
            assertTrue(backupClicked)
            composeRule.onNodeWithTag("profile_leaderboard_switch").performScrollTo().performClick()
            assertEquals(false, toggledLeaderboard)
            composeRule.onNodeWithTag("profile_google_signout_btn").performScrollTo().performClick()
            assertTrue(signOutClicked)
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `compete screen shows online 1v1 lobby and live cloud leaderboard and tournaments`() {
        val vmStore = androidx.lifecycle.ViewModelStore()
        val mainVm = MainViewModel(repository, SettingsDataStore(ApplicationProvider.getApplicationContext()))
        vmStore.put("main", mainVm)
        var openedOnline = false
        try {
            composeRule.setContent {
                GrandmasterTheme(darkTheme = true) {
                    CompeteScreen(
                        mainViewModel = mainVm,
                        profile = PlayerProfileEntity(username = "HostPlayer"),
                        settings = UserSettings(),
                        tournaments = emptyList(),
                        clubMembers = emptyList(),
                        reports = emptyList(),
                        announcements = emptyList(),
                        matches = emptyList(),
                        onStartTournamentOrChallengeGame = {},
                        cloudLeaderboard = CloudUiState.Success(
                            listOf(
                                LeaderboardEntry(
                                    uid = "u1",
                                    username = "GrandmasterA",
                                    countryCode = "IN",
                                    rapidRating = 1850,
                                    blitzRating = 1790,
                                    fischerRating = 1810,
                                    totalWins = 12
                                )
                            )
                        ),
                        cloudTournaments = CloudUiState.Success(
                            listOf(
                                CloudTournament(
                                    docId = "t1",
                                    ownerUid = "u1",
                                    ownerName = "GrandmasterA",
                                    title = "Cloud Blitz Arena",
                                    systemType = "ARENA",
                                    status = "ACTIVE",
                                    playerCount = 12,
                                    currentRound = 2,
                                    maxRounds = 5
                                )
                            )
                        ),
                        onOpenOnlineLobby = { openedOnline = true }
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("compete_open_online_lobby_btn").performScrollTo().assertIsDisplayed().performClick()
            assertTrue(openedOnline)

            composeRule.onNodeWithTag("tournaments_list")
                .performScrollToNode(hasTestTag("cloud_tournaments_section"))
            composeRule.onNodeWithTag("cloud_tournaments_section").assertIsDisplayed()

            composeRule.onNodeWithText("Rankings").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("cloud_leaderboard_section").performScrollTo().assertIsDisplayed()
        } finally {
            vmStore.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `auth screen handles missing or uninitialized Firebase gracefully`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        com.google.firebase.FirebaseApp.getApps(context).forEach { app ->
            runCatching { app.delete() }
        }
        var unauthenticatedCalled = false
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)
        com.example.data.cloud.attemptAutoSignIn(
            context = context,
            credentialManager = androidx.credentials.CredentialManager.create(context),
            onAuthSuccess = {},
            onUnauthenticated = { unauthenticatedCalled = true },
            scope = scope
        )
        assertTrue(unauthenticatedCalled)

        composeRule.setContent {
            GrandmasterTheme(darkTheme = true) {
                com.example.ui.screens.AuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_google_signin_btn").performScrollTo().assertIsDisplayed()
    }
}
