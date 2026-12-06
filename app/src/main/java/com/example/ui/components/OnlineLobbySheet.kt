package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.engine.Chess960
import com.example.chess.engine.GameVariant
import com.example.chess.engine.PieceColor
import com.example.chess.engine.TimeControl
import com.example.data.cloud.OnlineMatchRoom
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.CloudUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnlineLobbySheet(
    currentUserId: String,
    playerName: String,
    playerRating: Int,
    defaultTimeControl: TimeControl,
    openRoomsState: CloudUiState<List<OnlineMatchRoom>>,
    myRoomsState: CloudUiState<List<OnlineMatchRoom>>,
    isBusy: Boolean,
    errorMessage: String?,
    onCreateRoom: (variant: GameVariant, chess960Pos: Int, tc: TimeControl, hostColor: PieceColor) -> Unit,
    onJoinRoom: (roomCode: String) -> Unit,
    onResumeRoom: (OnlineMatchRoom) -> Unit,
    onCancelWaitingRoom: (String) -> Unit,
    onDismissError: () -> Unit,
    onClose: () -> Unit
) {
    var joinCodeInput by remember { mutableStateOf("") }
    var selectedVariant by remember { mutableStateOf(GameVariant.STANDARD) }
    var selectedColor by remember { mutableStateOf(PieceColor.WHITE) }
    var selectedTc by remember { mutableStateOf(defaultTimeControl) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Public, contentDescription = null, tint = EmeraldPrimary)
                Column {
                    Text("Online 1v1 Cloud Lobby", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Create a room code or join live games via Cloud Firestore",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.testTag("close_online_lobby_btn")) {
                Icon(Icons.Filled.Close, contentDescription = "Close")
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Surface(
                color = CrimsonRed.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissError, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Join by Room Code
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Join Match by Room Code", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = joinCodeInput,
                        onValueChange = { if (it.length <= 16) joinCodeInput = it.uppercase() },
                        label = { Text("Room Code (e.g. GM4291)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("online_room_code_input")
                    )
                    Button(
                        onClick = { onJoinRoom(joinCodeInput) },
                        enabled = !isBusy && joinCodeInput.trim().length >= 4,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        modifier = Modifier.testTag("online_join_code_btn")
                    ) {
                        Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Join")
                    }
                }
            }
        }

        // Create New Online Room
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Host New 1v1 Room ($playerName · $playerRating)", style = MaterialTheme.typography.titleSmall)

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = selectedVariant == GameVariant.STANDARD,
                        onClick = { selectedVariant = GameVariant.STANDARD },
                        label = { Text("Standard") }
                    )
                    FilterChip(
                        selected = selectedVariant == GameVariant.FISCHER960,
                        onClick = { selectedVariant = GameVariant.FISCHER960 },
                        label = { Text("Chess960") }
                    )
                    FilterChip(
                        selected = selectedColor == PieceColor.WHITE,
                        onClick = { selectedColor = PieceColor.WHITE },
                        label = { Text("Play White") }
                    )
                    FilterChip(
                        selected = selectedColor == PieceColor.BLACK,
                        onClick = { selectedColor = PieceColor.BLACK },
                        label = { Text("Play Black") }
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("3+2", "5+0", "10+0", "15+10", "Untimed").forEach { lbl ->
                        val tc = TimeControl.fromLabel(lbl)
                        FilterChip(
                            selected = selectedTc.label == tc.label,
                            onClick = { selectedTc = tc },
                            label = { Text(lbl) }
                        )
                    }
                }

                Button(
                    onClick = {
                        val pos = if (selectedVariant == GameVariant.FISCHER960) {
                            Chess960.randomPositionNumber()
                        } else {
                            Chess960.STANDARD_POSITION_NUMBER
                        }
                        onCreateRoom(selectedVariant, pos, selectedTc, selectedColor)
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.fillMaxWidth().testTag("create_online_room_btn")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Connecting...")
                    } else {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create & Open Online Room")
                    }
                }
            }
        }

        // My Active / Waiting Rooms
        if (myRoomsState is CloudUiState.Success) {
            val myLive = myRoomsState.data.filter { it.status != "finished" }
            if (myLive.isNotEmpty()) {
                Text("Your Active & Waiting Rooms", style = MaterialTheme.typography.titleSmall, color = ChampionshipGold)
                myLive.forEach { room ->
                    Surface(
                        color = EmeraldPrimary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Room ${room.roomCode} · ${room.status.uppercase()}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = ChampionshipGold
                                )
                                Text(
                                    text = if (room.guestName.isNotBlank()) {
                                        "${room.hostName} vs ${room.guestName} · ${room.timeControlLabel}"
                                    } else {
                                        "Waiting for opponent · ${room.timeControlLabel} · ${room.variant}"
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (room.status == "waiting" && room.hostUid == currentUserId) {
                                    OutlinedButton(
                                        onClick = { onCancelWaitingRoom(room.safeRoomId) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) { Text("Cancel") }
                                }
                                FilledTonalButton(
                                    onClick = { onResumeRoom(room) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Public Open Lobby Rooms
        Text("Public Open Rooms", style = MaterialTheme.typography.titleSmall, color = ElectricBlue)
        when (openRoomsState) {
            is CloudUiState.Loading -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Scanning open rooms...", style = MaterialTheme.typography.bodySmall)
                }
            }
            is CloudUiState.Error -> {
                Text(openRoomsState.message, style = MaterialTheme.typography.bodySmall, color = CrimsonRed)
            }
            is CloudUiState.Success -> {
                val joinable = openRoomsState.data.filter { it.hostUid != currentUserId }
                if (joinable.isEmpty()) {
                    Text(
                        "No other players waiting right now. Host a room above and share the code!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    joinable.forEach { room ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${room.hostName} (${room.hostRating})",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Code: ${room.roomCode} · ${room.timeControlLabel} · ${room.variant}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { onJoinRoom(room.roomCode) },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) { Text("Join") }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
