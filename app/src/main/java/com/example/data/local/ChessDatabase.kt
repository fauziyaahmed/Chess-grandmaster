package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlayerProfileEntity::class,
        MatchHistoryEntity::class,
        RatingSnapshotEntity::class,
        PuzzleAttemptEntity::class,
        TournamentEntity::class,
        TournamentParticipantEntity::class,
        TournamentMatchEntity::class,
        ClubMemberEntity::class,
        ModerationReportEntity::class,
        AnnouncementEntity::class,
        OngoingGameEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class ChessDatabase : RoomDatabase() {
    abstract fun chessDao(): ChessDao

    companion object {
        @Volatile
        private var INSTANCE: ChessDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ongoing_game` (
                        `id` INTEGER NOT NULL,
                        `startFen` TEXT NOT NULL,
                        `movesUciCsv` TEXT NOT NULL,
                        `movesSanCsv` TEXT NOT NULL,
                        `variant` TEXT NOT NULL,
                        `opponentMode` TEXT NOT NULL,
                        `chess960Pos` INTEGER NOT NULL,
                        `playerSide` TEXT,
                        `whiteName` TEXT NOT NULL,
                        `blackName` TEXT NOT NULL,
                        `whiteRating` INTEGER NOT NULL,
                        `blackRating` INTEGER NOT NULL,
                        `whiteTimeMs` INTEGER NOT NULL,
                        `blackTimeMs` INTEGER NOT NULL,
                        `timeControlLabel` TEXT NOT NULL,
                        `aiSkillLevel` INTEGER NOT NULL,
                        `isRated` INTEGER NOT NULL,
                        `coachDavidEnabled` INTEGER NOT NULL,
                        `isBlindMode` INTEGER NOT NULL,
                        `isLiveAnalysisEnabled` INTEGER NOT NULL,
                        `flipped` INTEGER NOT NULL,
                        `autoSavedHistoryId` INTEGER,
                        `gameStartTimestampMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tournaments` ADD COLUMN `scoringMode` TEXT NOT NULL DEFAULT 'CLASSIC'")
                db.execSQL("ALTER TABLE `tournaments` ADD COLUMN `simultaneousMode` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `tournaments` ADD COLUMN `multiPlayerSimul` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `tournaments` ADD COLUMN `playerCount` INTEGER NOT NULL DEFAULT 8")
                db.execSQL("ALTER TABLE `tournaments` ADD COLUMN `startTimeMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `tournaments` ADD COLUMN `roundIntervalMinutes` INTEGER NOT NULL DEFAULT 15")

                db.execSQL("ALTER TABLE `tournament_matches` ADD COLUMN `tableNumber` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `tournament_matches` ADD COLUMN `scheduledAtMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `tournament_matches` ADD COLUMN `bracketGroup` TEXT NOT NULL DEFAULT 'MAIN'")
                db.execSQL("ALTER TABLE `tournament_matches` ADD COLUMN `isHumanTable` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `tournament_matches` ADD COLUMN `boardFen` TEXT NOT NULL DEFAULT 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1'")
                db.execSQL("ALTER TABLE `tournament_matches` ADD COLUMN `movesSanCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `tournament_matches` ADD COLUMN `whiteTimeMs` INTEGER NOT NULL DEFAULT 300000")
                db.execSQL("ALTER TABLE `tournament_matches` ADD COLUMN `blackTimeMs` INTEGER NOT NULL DEFAULT 300000")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `match_history` ADD COLUMN `isFavourite` INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): ChessDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChessDatabase::class.java,
                    "grandmaster_chess.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
