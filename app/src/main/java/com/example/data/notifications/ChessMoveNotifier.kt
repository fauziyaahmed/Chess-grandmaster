package com.example.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.chess.engine.GameResult
import com.example.chess.engine.TerminationReason
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MoveNotificationEvent(
    val title: String,
    val message: String,
    val san: String,
    val isCheckmate: Boolean,
    val isCheck: Boolean = false,
    val vibrationTriggered: Boolean = true,
    val channelUsed: String = ChessMoveNotifier.CHANNEL_ID,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Posts high-visibility Android notifications when the opponent or AI makes a move
 * (or delivers check / checkmate / end-of-game) while the app is minimized or another app is on screen.
 * Tapping the notification returns directly to the active match in MainActivity.
 */
class ChessMoveNotifier(private val context: Context? = null) {

    @Volatile
    var isAppForeground: Boolean = true
        private set

    @Volatile
    var notificationsEnabled: Boolean = true
        private set

    @Volatile
    var vibrationEnabled: Boolean = true
        private set

    private val _lastAlert = MutableStateFlow<MoveNotificationEvent?>(null)
    val lastAlert: StateFlow<MoveNotificationEvent?> = _lastAlert.asStateFlow()

    init {
        ensureChannels()
    }

    fun configure(notificationsEnabled: Boolean, vibrationEnabled: Boolean) {
        this.notificationsEnabled = notificationsEnabled
        this.vibrationEnabled = vibrationEnabled
        ensureChannels()
    }

    fun setAppForeground(inForeground: Boolean) {
        isAppForeground = inForeground
        if (inForeground) {
            clearMoveNotifications()
        }
    }

    private fun ensureChannels() {
        val ctx = context ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Opponent Moves & Checkmate Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts you with move details and sound when the AI or opponent moves while Grandmaster is minimized."
                    setSound(null, null) // SoundEffectManager plays move/check/checkmate SFX directly
                    enableVibration(true)
                }
                nm.createNotificationChannel(channel)
            }
            if (nm.getNotificationChannel(CHANNEL_ID_QUIET_VIB) == null) {
                val quietVibChannel = NotificationChannel(
                    CHANNEL_ID_QUIET_VIB,
                    "Opponent Moves (No Vibration)",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Visual move alerts without device vibration when Vibration Mode is off."
                    setSound(null, null)
                    enableVibration(false)
                }
                nm.createNotificationChannel(quietVibChannel)
            }
        }
    }

    fun notifyOpponentOrEndIfMinimized(
        opponentName: String,
        moveSan: String,
        nextTurnLabel: String,
        isCheck: Boolean,
        gameOverResult: GameResult,
        termination: TerminationReason
    ) {
        if (isAppForeground || !notificationsEnabled) return

        val isCheckmate = termination == TerminationReason.CHECKMATE
        val title = when {
            isCheckmate -> "Checkmate! ${gameOverResult.displayLabel}"
            gameOverResult != GameResult.IN_PROGRESS -> "${gameOverResult.displayLabel} · ${termination.label}"
            isCheck -> "$opponentName played $moveSan+ (Check!)"
            else -> "$opponentName played $moveSan"
        }
        val body = when {
            isCheckmate -> "Winning move: $moveSan — Tap to view & analyze the game."
            gameOverResult != GameResult.IN_PROGRESS -> "Game ended (${termination.label}). Tap to view results."
            isCheck -> "Your King is in check! ($nextTurnLabel to move) — Tap to return."
            else -> "Your turn ($nextTurnLabel to move) — Tap to resume match."
        }
        val targetChannel = if (vibrationEnabled) CHANNEL_ID else CHANNEL_ID_QUIET_VIB

        val event = MoveNotificationEvent(
            title = title,
            message = body,
            san = moveSan,
            isCheckmate = isCheckmate,
            isCheck = isCheck,
            vibrationTriggered = vibrationEnabled,
            channelUsed = targetChannel
        )
        _lastAlert.value = event

        val ctx = context ?: return
        ensureChannels()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                ctx,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        try {
            val intent = Intent(ctx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_PLAY_ROUTE, true)
            }
            val pendingIntent = PendingIntent.getActivity(
                ctx,
                NOTIFICATION_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(ctx, targetChannel)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_EVENT)
                .setAutoCancel(true)
                .setSound(null) // Custom chess move/check/checkmate audio plays via SoundEffectManager
                .setContentIntent(pendingIntent)

            if (!vibrationEnabled) {
                builder.setVibrate(longArrayOf(0L))
            }

            NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID, builder.build())
        } catch (_: Throwable) {
            // Safe fallback if notification service unavailable in test sandbox
        }
    }

    fun clearMoveNotifications() {
        val ctx = context ?: return
        try {
            NotificationManagerCompat.from(ctx).cancel(NOTIFICATION_ID)
        } catch (_: Throwable) {
            // Ignore in test environments
        }
    }

    companion object {
        const val CHANNEL_ID = "chess_move_alerts"
        const val CHANNEL_ID_QUIET_VIB = "chess_move_alerts_quiet_vib"
        const val NOTIFICATION_ID = 7001
        const val NOTIFICATION_REQUEST_CODE = 7002
        const val EXTRA_OPEN_PLAY_ROUTE = "extra_open_play_route"
    }
}
