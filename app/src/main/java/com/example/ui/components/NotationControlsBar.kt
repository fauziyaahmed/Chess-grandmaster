package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChessNotationSection(
    showNotationBar: Boolean,
    showCoordinates: Boolean,
    useCoordinateNotation: Boolean,
    onToggleNotationBar: (Boolean) -> Unit,
    onToggleShowCoordinates: (Boolean) -> Unit,
    onToggleCoordinateNotation: (Boolean) -> Unit,
    onSubmitNotationMove: ((String) -> Boolean)? = null,
    isMoveInputEnabled: Boolean = true,
    notationDisplayMode: String = if (useCoordinateNotation) "COORD" else "SAN",
    onSelectNotationDisplayMode: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val effectiveMode = notationDisplayMode.uppercase()
    var draftMove by remember { mutableStateOf("") }
    var invalidMoveError by remember { mutableStateOf<String?>(null) }

    fun submitCurrentDraft() {
        val submit = onSubmitNotationMove ?: return
        val trimmed = draftMove.trim()
        if (trimmed.isEmpty()) return
        val accepted = submit(trimmed)
        if (accepted) {
            draftMove = ""
            invalidMoveError = null
        } else {
            invalidMoveError = "Invalid or illegal move \"$trimmed\""
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("notation_controls_bar")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (onSubmitNotationMove != null) {
                    FilterChip(
                        selected = showNotationBar,
                        onClick = { onToggleNotationBar(!showNotationBar) },
                        leadingIcon = {
                            Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Notation") },
                        modifier = Modifier.testTag("notation_toggle_chip")
                    )
                }
                FilterChip(
                    selected = showCoordinates,
                    onClick = { onToggleShowCoordinates(!showCoordinates) },
                    leadingIcon = {
                        Icon(Icons.Filled.GridOn, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = { Text("Coords a–h") },
                    modifier = Modifier.testTag("notation_coords_chip")
                )
                FilterChip(
                    selected = effectiveMode != "SAN",
                    onClick = {
                        val selector = onSelectNotationDisplayMode
                        if (selector != null) {
                            val next = when (effectiveMode) {
                                "SAN" -> "COORD"
                                "COORD" -> "UCI"
                                else -> "SAN"
                            }
                            selector(next)
                        } else {
                            onToggleCoordinateNotation(!useCoordinateNotation)
                        }
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = {
                        Text(
                            when (effectiveMode) {
                                "UCI" -> "Format: UCI"
                                "COORD" -> "Format: Coord"
                                else -> "Format: SAN"
                            }
                        )
                    },
                    modifier = Modifier.testTag("notation_format_chip")
                )
            }

            if (onSubmitNotationMove != null) {
                AnimatedVisibility(visible = showNotationBar) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = draftMove,
                                onValueChange = {
                                    draftMove = it
                                    if (invalidMoveError != null) invalidMoveError = null
                                },
                                label = { Text("Move notation (e4, Nf3, O-O, e2e4)") },
                                singleLine = true,
                                enabled = isMoveInputEnabled,
                                isError = invalidMoveError != null,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { submitCurrentDraft() }),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("notation_move_input")
                            )
                            Button(
                                onClick = { submitCurrentDraft() },
                                enabled = isMoveInputEnabled && draftMove.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("notation_move_submit_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Play Notation Move", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Play")
                            }
                        }
                        if (invalidMoveError != null) {
                            Text(
                                text = invalidMoveError ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonRed,
                                modifier = Modifier.testTag("notation_move_error")
                            )
                        }
                    }
                }
            }
        }
    }
}
