package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.engine.Chess960
import com.example.chess.engine.ChessBoard
import com.example.chess.engine.GameResult
import com.example.chess.engine.GameVariant
import com.example.chess.engine.PieceColor
import com.example.chess.engine.TimeControl
import com.example.data.cloud.CloudMatchRecord
import com.example.data.cloud.CloudTournament
import com.example.data.cloud.FirestoreCloudRepository
import com.example.data.cloud.LeaderboardEntry
import com.example.data.cloud.OnlineMatchRoom
import com.example.data.cloud.UserCloudProfile
import com.example.data.local.MatchHistoryEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.TournamentEntity
import com.example.data.repository.ChessRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

class CloudChessViewModel(
    private val cloudRepo: FirestoreCloudRepository,
    private val localRepo: ChessRepository,
    val currentUserId: String
) : ViewModel() {

    private val _syncNotice = MutableStateFlow("Connected to Cloud Firestore")
    val syncNotice: StateFlow<String> = _syncNotice.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _roomActionError = MutableStateFlow<String?>(null)
    val roomActionError: StateFlow<String?> = _roomActionError.asStateFlow()

    private val _isRoomBusy = MutableStateFlow(false)
    val isRoomBusy: StateFlow<Boolean> = _isRoomBusy.asStateFlow()

    private val _selectedRoomId = MutableStateFlow<String?>(null)
    val selectedRoomId: StateFlow<String?> = _selectedRoomId.asStateFlow()

    private var lastSyncedProfileSignature: String = ""
    private var initialCloudMergeDone = false

    val cloudProfileState: StateFlow<CloudUiState<UserCloudProfile?>> =
        cloudRepo.observeUserProfile(currentUserId)
            .toUiState("Failed to load cloud profile")

    val cloudMatchesState: StateFlow<CloudUiState<List<CloudMatchRecord>>> =
        cloudRepo.observeUserMatches(currentUserId)
            .toUiState("Failed to load cloud match archive")

    val leaderboardState: StateFlow<CloudUiState<List<LeaderboardEntry>>> =
        cloudRepo.observeLeaderboard(50L)
            .toUiState("Failed to load global leaderboard")

    val openRoomsState: StateFlow<CloudUiState<List<OnlineMatchRoom>>> =
        cloudRepo.observeOpenOnlineRooms()
            .toUiState("Failed to load open online rooms")

    val myRoomsState: StateFlow<CloudUiState<List<OnlineMatchRoom>>> =
        cloudRepo.observeMyOnlineRooms(currentUserId)
            .toUiState("Failed to load your online matches")

    val cloudTournamentsState: StateFlow<CloudUiState<List<CloudTournament>>> =
        cloudRepo.observePublicCloudTournaments()
            .toUiState("Failed to load cloud tournaments")

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeRoomState: StateFlow<CloudUiState<OnlineMatchRoom?>> =
        _selectedRoomId.flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) {
                flowOf(CloudUiState.Success(null))
            } else {
                cloudRepo.observeOnlineRoom(roomId)
                    .map<OnlineMatchRoom?, CloudUiState<OnlineMatchRoom?>> { CloudUiState.Success(it) }
                    .catch { err ->
                        val fsErr = unwrapFirestoreException(err)
                        if (fsErr == null && err is CancellationException) throw err
                        val root = fsErr ?: err
                        Log.w(TAG, "Error observing room $roomId", root)
                        emit(CloudUiState.Error(root.message ?: "Failed to sync match room"))
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), CloudUiState.Success(null))

    init {
        bootstrapCloudSync()
    }

    private fun bootstrapCloudSync() {
        viewModelScope.launch {
            if (initialCloudMergeDone) return@launch
            initialCloudMergeDone = true
            _isSyncing.value = true
            val existingRemote = cloudRepo.fetchUserProfileOnce(currentUserId).getOrNull()
            val localProfile = localRepo.getProfileOnce() ?: PlayerProfileEntity()
            if (existingRemote != null && existingRemote.xp > localProfile.xp) {
                localRepo.applyCloudProfileSnapshot(existingRemote.toEntity())
                _syncNotice.value = "Restored cloud profile (${existingRemote.username})"
            } else {
                val res = cloudRepo.syncUserProfileAndLeaderboard(currentUserId, localProfile, listedOnLeaderboard = true)
                _syncNotice.value = if (res.isSuccess) {
                    "Cloud profile synced"
                } else {
                    "Sync warning: ${res.exceptionOrNull()?.localizedMessage ?: "Offline cache active"}"
                }
            }
            _isSyncing.value = false
        }

        viewModelScope.launch {
            cloudMatchesState.collect { st ->
                if (st is CloudUiState.Success && st.data.isNotEmpty()) {
                    localRepo.mergeCloudMatches(st.data.map { it.toEntity() })
                }
            }
        }
    }

    fun syncProfileNow(profile: PlayerProfileEntity, listedOnLeaderboard: Boolean) {
        val signature = "${profile.username}|${profile.countryCode}|${profile.bio}|${profile.xp}|${profile.rapidRating}|${profile.blitzRating}|${profile.bulletRating}|${profile.classicalRating}|${profile.fischerRating}|${profile.puzzleRating}|${profile.totalMatches}|$listedOnLeaderboard"
        if (signature == lastSyncedProfileSignature) return
        lastSyncedProfileSignature = signature
        viewModelScope.launch {
            _isSyncing.value = true
            val res = cloudRepo.syncUserProfileAndLeaderboard(currentUserId, profile, listedOnLeaderboard)
            _syncNotice.value = if (res.isSuccess) {
                "Cloud backup up to date"
            } else {
                "Cloud sync retry pending: ${res.exceptionOrNull()?.localizedMessage ?: "Offline"}"
            }
            _isSyncing.value = false
        }
    }

    fun forceFullBackup(
        profile: PlayerProfileEntity,
        matches: List<MatchHistoryEntity>,
        tournaments: List<TournamentEntity>,
        listedOnLeaderboard: Boolean
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            var failed = 0
            if (cloudRepo.syncUserProfileAndLeaderboard(currentUserId, profile, listedOnLeaderboard).isFailure) {
                failed++
            }
            matches.take(30).forEach { m ->
                if (cloudRepo.uploadMatchRecord(currentUserId, m).isFailure) failed++
            }
            tournaments.take(12).forEach { t ->
                val parts = localRepo.getTournamentParticipantsOnce(t.id)
                if (cloudRepo.syncCloudTournament(currentUserId, profile.username, t, parts, true).isFailure) {
                    failed++
                }
            }
            _syncNotice.value = if (failed == 0) {
                "All profile stats, ${matches.size.coerceAtMost(30)} matches & tournaments backed up"
            } else {
                "Cloud backup finished with $failed warning(s)"
            }
            _isSyncing.value = false
        }
    }

    fun syncSingleMatch(match: MatchHistoryEntity) {
        if (match.id <= 0L) return
        viewModelScope.launch {
            cloudRepo.uploadMatchRecord(currentUserId, match)
        }
    }

    fun syncMatchFavourite(matchId: Long, isFavourite: Boolean) {
        if (matchId <= 0L) return
        viewModelScope.launch {
            cloudRepo.updateMatchFavourite(currentUserId, matchId, isFavourite)
        }
    }

    fun deleteCloudMatch(matchId: Long) {
        if (matchId <= 0L) return
        viewModelScope.launch {
            cloudRepo.deleteCloudMatch(currentUserId, matchId)
        }
    }

    fun syncTournament(ownerName: String, tournament: TournamentEntity) {
        viewModelScope.launch {
            val parts = localRepo.getTournamentParticipantsOnce(tournament.id)
            cloudRepo.syncCloudTournament(currentUserId, ownerName, tournament, parts, listedPublic = true)
        }
    }

    fun createOnlineRoom(
        hostName: String,
        hostRating: Int,
        variant: GameVariant,
        chess960Pos: Int,
        timeControl: TimeControl,
        hostColor: PieceColor,
        onRoomCreated: (OnlineMatchRoom) -> Unit
    ) {
        viewModelScope.launch {
            _isRoomBusy.value = true
            _roomActionError.value = null
            val startFen = if (variant == GameVariant.FISCHER960) {
                Chess960.startingFen(chess960Pos)
            } else {
                ChessBoard.STANDARD_FEN
            }
            val initialMs = if (timeControl.isUntimed) 0L else timeControl.initialSeconds * 1000L
            val res = cloudRepo.createOnlineRoom(
                userId = currentUserId,
                hostName = hostName,
                hostRating = hostRating,
                variant = variant,
                chess960Pos = if (variant == GameVariant.FISCHER960) chess960Pos else Chess960.STANDARD_POSITION_NUMBER,
                timeControlLabel = timeControl.label,
                hostColor = hostColor,
                startFen = startFen,
                initialTimeMs = initialMs
            )
            _isRoomBusy.value = false
            res.onSuccess { room ->
                _selectedRoomId.value = room.safeRoomId
                onRoomCreated(room)
            }.onFailure { err ->
                _roomActionError.value = err.localizedMessage ?: "Failed to create room"
            }
        }
    }

    fun joinOnlineRoom(
        roomCode: String,
        guestName: String,
        guestRating: Int,
        onJoined: (OnlineMatchRoom) -> Unit
    ) {
        viewModelScope.launch {
            _isRoomBusy.value = true
            _roomActionError.value = null
            val res = cloudRepo.joinOnlineRoom(currentUserId, roomCode, guestName, guestRating)
            _isRoomBusy.value = false
            res.onSuccess { room ->
                _selectedRoomId.value = room.safeRoomId
                onJoined(room)
            }.onFailure { err ->
                _roomActionError.value = err.localizedMessage ?: "Could not join room"
            }
        }
    }

    fun selectRoomForPlay(roomId: String?) {
        _selectedRoomId.value = roomId
    }

    fun clearRoomError() {
        _roomActionError.value = null
    }

    fun pushOnlineMove(
        roomId: String,
        nextFen: String,
        movesUciCsv: String,
        movesSanCsv: String,
        nextTurnColor: String,
        whiteTimeMs: Long,
        blackTimeMs: Long,
        result: GameResult,
        termination: String,
        winnerUid: String
    ) {
        viewModelScope.launch {
            cloudRepo.submitOnlineMove(
                userId = currentUserId,
                roomId = roomId,
                nextFen = nextFen,
                movesUciCsv = movesUciCsv,
                movesSanCsv = movesSanCsv,
                nextTurnColor = nextTurnColor,
                whiteTimeMs = whiteTimeMs,
                blackTimeMs = blackTimeMs,
                result = result,
                termination = termination,
                winnerUid = winnerUid
            )
        }
    }

    fun finishOnlineRoom(
        roomId: String,
        result: GameResult,
        termination: String,
        winnerUid: String
    ) {
        viewModelScope.launch {
            cloudRepo.finishOnlineRoom(currentUserId, roomId, result, termination, winnerUid)
        }
    }

    fun cancelWaitingRoom(roomId: String) {
        viewModelScope.launch {
            cloudRepo.cancelWaitingRoom(currentUserId, roomId)
            if (_selectedRoomId.value == roomId) {
                _selectedRoomId.value = null
            }
        }
    }

    private fun <T> Flow<T>.toUiState(defaultError: String): StateFlow<CloudUiState<T>> =
        this.map<T, CloudUiState<T>> { CloudUiState.Success(it) }
            .catch { err ->
                val fsErr = unwrapFirestoreException(err)
                if (fsErr == null && err is CancellationException) throw err
                val root = fsErr ?: err
                Log.w(TAG, defaultError, root)
                emit(CloudUiState.Error(root.message ?: defaultError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = CloudUiState.Loading
            )

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "CloudChessVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
