package com.example.chess.engine

import java.time.LocalDate

enum class PuzzleDifficulty(val label: String, val ratingRange: IntRange) {
    BEGINNER("Beginner", 800..1150),
    INTERMEDIATE("Intermediate", 1151..1550),
    ADVANCED("Advanced", 1551..1950),
    MASTER("Master", 1951..2400)
}

enum class TacticalThemeFilter(val label: String, val keywords: List<String>) {
    ALL("All Themes", emptyList()),
    BRILLIANT("Brilliant !!", listOf("Brilliant")),
    MIDDLEGAME("Middlegame", listOf("Middlegame", "Midgame")),
    PIN("Pins", listOf("Pin")),
    FORK("Forks", listOf("Fork")),
    SKEWER("Skewers", listOf("Skewer")),
    DISCOVERY("Discoveries", listOf("Discovered", "Discovery"));

    fun matches(puzzle: ChessPuzzle): Boolean =
        if (this == BRILLIANT) {
            puzzle.isBrilliant || puzzle.theme.contains("Brilliant", ignoreCase = true)
        } else {
            keywords.isEmpty() || keywords.any { kw -> puzzle.theme.contains(kw, ignoreCase = true) }
        }
}

data class ChessPuzzle(
    val id: String,
    val title: String,
    val difficulty: PuzzleDifficulty,
    val rating: Int,
    val theme: String,
    val fen: String,
    /**
     * Sequence of UCI moves starting from [fen].
     * Even indices (0, 2, 4...) are player's winning moves; odd indices (1, 3...) are forced opponent replies.
     */
    val solutionUci: List<String>,
    val hintText: String,
    val explanation: String,
    val isBrilliant: Boolean = false
) {
    val isMiddlegame: Boolean
        get() = theme.contains("Middlegame", ignoreCase = true) || theme.contains("Midgame", ignoreCase = true)
}

object PuzzleLibrary {
    val ALL_PUZZLES: List<ChessPuzzle> = listOf(
        // --- BEGINNER (Mate in 1 & Elementary Tactics) ---
        ChessPuzzle(
            id = "puz_001",
            title = "Back Rank Thunder",
            difficulty = PuzzleDifficulty.BEGINNER,
            rating = 850,
            theme = "Mate in 1",
            fen = "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1",
            solutionUci = listOf("d1d8"),
            hintText = "Look at Black's undefended 8th rank.",
            explanation = "1. Rd8# delivers an immediate back-rank checkmate because the f7, g7, and h7 pawns block the Black king's escape."
        ),
        ChessPuzzle(
            id = "puz_002",
            title = "Queen's Final Kiss",
            difficulty = PuzzleDifficulty.BEGINNER,
            rating = 900,
            theme = "Mate in 1",
            fen = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4",
            solutionUci = listOf("h5f7"),
            hintText = "Which square near the Black king is attacked by both your queen and bishop?",
            explanation = "Scholar's Mate! 1. Qxf7# is checkmate as the f7 square is supported by the bishop on c4."
        ),
        ChessPuzzle(
            id = "puz_003",
            title = "Royal Knight Fork",
            difficulty = PuzzleDifficulty.BEGINNER,
            rating = 960,
            theme = "Fork",
            fen = "1q6/4k3/8/8/3N4/8/1P6/4K3 w - - 0 1",
            solutionUci = listOf("d4c6", "e7d6", "c6b8"),
            hintText = "Find a square where your knight attacks both the Black king and queen at once.",
            explanation = "1. Nc6+! delivers a Royal Fork against the king on e7 and the queen on b8, winning the queen next move."
        ),
        ChessPuzzle(
            id = "puz_004",
            title = "Family Fork on c7",
            difficulty = PuzzleDifficulty.BEGINNER,
            rating = 1020,
            theme = "Fork",
            fen = "r3k3/8/8/3N4/8/8/1P6/4K3 w - - 0 1",
            solutionUci = listOf("d5c7", "e8d7", "c7a8"),
            hintText = "Attack the king and rook simultaneously with your knight.",
            explanation = "1. Nc7+ forks the Black king on e8 and the rook on a8, winning the rook cleanly."
        ),
        ChessPuzzle(
            id = "puz_005",
            title = "Arabian Mate",
            difficulty = PuzzleDifficulty.BEGINNER,
            rating = 1080,
            theme = "Mate in 1",
            fen = "7k/8/5N2/6R1/8/8/8/6K1 w - - 0 1",
            solutionUci = listOf("g5g8"),
            hintText = "Your knight on f6 covers h7 and supports the g8 square.",
            explanation = "1. Rg8# is the classic Arabian Mate: the knight on f6 takes away h7 and protects the rook on g8."
        ),
        ChessPuzzle(
            id = "puz_006",
            title = "Bishop Skewer",
            difficulty = PuzzleDifficulty.BEGINNER,
            rating = 1120,
            theme = "Skewer",
            fen = "8/8/3k3B/8/1r6/8/1P6/6K1 w - - 0 1",
            solutionUci = listOf("h6f8", "d6e6", "f8b4"),
            hintText = "Use your bishop to give check and skewer the Black rook behind the king.",
            explanation = "1. Bf8+! skewers the Black king on d6 against the rook on b4, winning the rook cleanly."
        ),
        ChessPuzzle(
            id = "puz_007",
            title = "Absolute File Pin",
            difficulty = PuzzleDifficulty.BEGINNER,
            rating = 1140,
            theme = "Pin",
            fen = "4k3/8/4q3/8/8/8/4R3/4K3 w - - 0 1",
            solutionUci = listOf("e2e6"),
            hintText = "The Black queen is pinned to the king—capture it!",
            explanation = "1. Rxe6+ wins the Black queen because it is pinned along the e-file."
        ),
        ChessPuzzle(
            id = "puz_021",
            title = "Deadly Battery on g7",
            difficulty = PuzzleDifficulty.BEGINNER,
            rating = 880,
            theme = "Mate in 1",
            fen = "7k/6pp/8/8/8/2Q5/1B6/6K1 w - - 0 1",
            solutionUci = listOf("c3g7"),
            hintText = "Your queen and bishop form a battery aimed directly at g7.",
            explanation = "1. Qxg7# delivers checkmate supported by the bishop on b2."
        ),
        ChessPuzzle(
            id = "puz_025",
            title = "Dovetail Checkmate",
            difficulty = PuzzleDifficulty.BEGINNER,
            rating = 940,
            theme = "Mate in 1",
            fen = "8/2prp3/2pk4/8/3P4/8/7Q/4K3 w - - 0 1",
            solutionUci = listOf("h2e5"),
            hintText = "Bring your queen directly next to the Black king on a square defended by your d4 pawn.",
            explanation = "1. Qe5# is checkmate: Black's own pieces block d7, c7, e7, and c6, while your queen and pawn cover every remaining square."
        ),
        ChessPuzzle(
            id = "puz_027",
            title = "Deadly Diagonal Pin",
            difficulty = PuzzleDifficulty.BEGINNER,
            rating = 1050,
            theme = "Pin",
            fen = "7k/6pp/5q2/B7/8/8/8/2R3K1 w - - 0 1",
            solutionUci = listOf("a5c3", "f6c3", "c1c3"),
            hintText = "Move your bishop onto the a1-h8 diagonal to pin the Black queen to her king.",
            explanation = "1. Bc3! pins the queen on f6 to the h8 king, winning the queen for a bishop."
        ),

        // --- INTERMEDIATE (Mate in 2, Discovered Attacks, Brilliant Sacrifices) ---
        ChessPuzzle(
            id = "puz_008",
            title = "Smothered Checkmate !!",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1280,
            theme = "Brilliant !! · Mate in 2",
            fen = "5r1k/6pp/7N/8/2Q5/8/8/6K1 w - - 0 1",
            solutionUci = listOf("c4g8", "f8g8", "h6f7"),
            hintText = "Force the rook onto g8 so the Black king has zero escape squares.",
            explanation = "1. Qg8+!! Rxg8 forces Black to block their own escape square, allowing 2. Nf7# smothered mate.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_009",
            title = "Anastasia's Sacrifice !!",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1350,
            theme = "Brilliant !! · Mate in 2",
            fen = "7k/4N1pp/8/7Q/8/8/4R3/6K1 w - - 0 1",
            solutionUci = listOf("h5h7", "h8h7", "e2h2"),
            hintText = "Draw the king onto h7 with a queen sacrifice, then swing your rook to the h-file.",
            explanation = "1. Qxh7+!! Kxh7 2. Rh2# checkmates because the knight on e7 guards g8 and g6.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_010",
            title = "Battery Breach",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1380,
            theme = "Mate in 2",
            fen = "6k1/5ppp/8/8/8/1B6/5Q2/6K1 w - - 0 1",
            solutionUci = listOf("f2f7", "g8h8", "f7f8"),
            hintText = "Attack f7 with the queen supported by the b3 bishop.",
            explanation = "1. Qxf7+ Kh8 2. Qf8# (or Qg8#) finishes the game cleanly."
        ),
        ChessPuzzle(
            id = "puz_011",
            title = "Discovered Check Harvest",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1420,
            theme = "Discovered Attack",
            fen = "3k4/8/8/q7/3B4/8/3R4/4K3 w - - 0 1",
            solutionUci = listOf("d4b6", "d8c8", "b6a5"),
            hintText = "Move your bishop to attack the queen while unleashing a discovered check from your rook.",
            explanation = "1. Bb6+! reveals check from Rd2 while simultaneously attacking the Black queen on a5, winning it next move."
        ),
        ChessPuzzle(
            id = "puz_012",
            title = "Overloaded Back-Rank",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1460,
            theme = "Mate in 2",
            fen = "3r2k1/4qppp/8/8/8/8/3Q1PPP/3R2K1 w - - 0 1",
            solutionUci = listOf("d2d8", "e7d8", "d1d8"),
            hintText = "Black's queen is overloaded defending the d8 rook and the back rank.",
            explanation = "1. Qxd8+! forces 1... Qxd8 (or 1... Qf8 2. Qxf8#), allowing 2. Rxd8# back-rank checkmate."
        ),
        ChessPuzzle(
            id = "puz_013",
            title = "Boden's Crisscross Mate !!",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1520,
            theme = "Brilliant !! · Mate in 2",
            fen = "2kr4/pp1n4/2p5/8/5B2/2Q5/PP6/5BK1 w - - 0 1",
            solutionUci = listOf("c3c6", "b7c6", "f1a6"),
            hintText = "Sacrifice your queen to clear the c6 square for a deadly crisscross bishop mate.",
            explanation = "1. Qxc6+!! bxc6 2. Ba6# is Boden's Mate, utilizing two bishops on intersecting diagonals.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_022",
            title = "Knight Fork on c7",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1220,
            theme = "Fork",
            fen = "q3k3/8/8/3N4/8/8/1P6/4K3 w - - 0 1",
            solutionUci = listOf("d5c7", "e8d7", "c7a8"),
            hintText = "Fork the king and queen on an undefended square!",
            explanation = "1. Nc7+ forks the Black king on e8 and queen on a8, winning the queen next move."
        ),
        ChessPuzzle(
            id = "puz_023",
            title = "E-File Deflection",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1320,
            theme = "Mate in 2",
            fen = "2r3k1/5ppp/8/8/8/4Q3/5PPP/4R1K1 w - - 0 1",
            solutionUci = listOf("e3e8", "c8e8", "e1e8"),
            hintText = "Sacrifice your queen on e8 to deflect the Black rook from defending the back rank.",
            explanation = "1. Qe8+! Rxe8 2. Rxe8# delivers an unstoppable back-rank checkmate."
        ),
        ChessPuzzle(
            id = "puz_024",
            title = "Petrov's Queen Pin",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1480,
            theme = "Pin",
            fen = "rnbqkb1r/ppp2ppp/8/4N3/4n3/8/PPPP1PPP/RNBQKB1R w KQkq - 0 5",
            solutionUci = listOf("d1e2", "e4f6", "e5c6"),
            hintText = "Pin the Black knight on e4 to the Black king!",
            explanation = "1. Qe2! pins the e4 knight against the king on e8. After 1... Nf6, 2. Nc6+ discovers check and wins the Black queen!"
        ),
        ChessPuzzle(
            id = "puz_028",
            title = "H-File Queen Sacrifice",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1390,
            theme = "Mate in 2",
            fen = "6rk/5ppp/8/5P1Q/8/5R2/8/6K1 w - - 0 1",
            solutionUci = listOf("h5h7", "h8h7", "f3h3"),
            hintText = "Blast open the h-file with a queen sacrifice—your f5 pawn seals the escape route!",
            explanation = "1. Qxh7+! Kxh7 2. Rh3# delivers checkmate as Black's own pieces block g8 and g7 while the f5 pawn covers g6."
        ),
        ChessPuzzle(
            id = "puz_029",
            title = "Long Diagonal Skewer",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1360,
            theme = "Skewer",
            fen = "8/1r6/8/3k4/8/7B/P7/6K1 w - - 0 1",
            solutionUci = listOf("h3g2", "d5c4", "g2b7"),
            hintText = "Place your bishop on g2 to check the Black king and skewer the rook behind it.",
            explanation = "1. Bg2+! forces the Black king off the b7-g2 diagonal, winning the undefended rook on b7."
        ),
        ChessPuzzle(
            id = "puz_030",
            title = "Double-Check Discovery",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1240,
            theme = "Discovered Attack",
            fen = "1qbk4/p1p2ppp/8/8/3N4/8/P4PPP/3R2K1 w - - 0 1",
            solutionUci = listOf("d4c6", "d8e8", "c6b8"),
            hintText = "Unleash a discovered check from your d1 rook while jumping your knight to attack the queen!",
            explanation = "1. Nc6+! delivers a double check from both the knight and the d1 rook while attacking the b8 queen—forcing Black's king to move before losing the queen."
        ),

        // --- BRILLIANT MOVE (!!) SHOWCASE PUZZLES ---
        ChessPuzzle(
            id = "puz_031",
            title = "Greek Gift Sacrifice !!",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1480,
            theme = "Brilliant !! · Greek Gift",
            fen = "5bk1/5ppp/4p3/3pP3/8/3B1N2/5PPP/3Q2K1 w - - 0 1",
            solutionUci = listOf("d3h7", "g8h7", "f3g5", "h7g8", "d1h5", "g7g6", "h5h7"),
            hintText = "Smash open the kingside shelter with the classic Greek Gift bishop sacrifice on h7!",
            explanation = "1. Bxh7+!! Kxh7 2. Ng5+ Kg8 3. Qh5 g6 4. Qh7# — Knight and Queen join forces for a textbook Greek Gift mate.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_032",
            title = "Rook G6 Sacrifice !!",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1710,
            theme = "Brilliant !! · Attraction",
            fen = "5r1k/5p1p/6p1/5Q2/8/8/6R1/6K1 w - - 0 1",
            solutionUci = listOf("g2g6", "f7g6", "f5f8"),
            hintText = "Offer your Rook right onto the defended g6 square to deflect the f7 blocker!",
            explanation = "1. Rxg6!! fxg6 (any defense loses to Qh3+ or Qxf8) 2. Qxf8# — sacrificing the Rook clears the f-file for checkmate!",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_033",
            title = "Queen Decoy Deflection !!",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1340,
            theme = "Brilliant !! · Deflection",
            fen = "2r3k1/3q1ppp/8/8/8/2Q5/5PPP/2R3K1 w - - 0 1",
            solutionUci = listOf("c3c8", "d7c8", "c1c8"),
            hintText = "Lure the overloaded Queen off the back rank with a bold Queen sacrifice!",
            explanation = "1. Qxc8+!! Qxc8 2. Rxc8# deflects the Black Queen and delivers an instant back-rank checkmate.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_034",
            title = "Reti Double-Check Sacrifice !!",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1820,
            theme = "Brilliant !! · Discovered Attack",
            fen = "2n1kr2/p1p2ppp/8/8/8/3Q4/3B1PPP/3R2K1 w - - 0 1",
            solutionUci = listOf("d3d8", "e8d8", "d2g5", "d8e8", "d1d8"),
            hintText = "Your d2 Bishop blocks Rd1—sacrifice your Queen on d8 so your Bishop and Rook unleash a deadly double check!",
            explanation = "1. Qd8+!! Kxd8 2. Bg5+! (Double Check) Ke8 3. Rd8# — Richard Reti's immortal Queen-sacrifice double-check geometry.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_035",
            title = "Diamond Bishop + Queen Sac !!",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1690,
            theme = "Brilliant !! · Mate in 2",
            fen = "5r1k/6p1/5p1p/5N2/2B5/7Q/8/6KR w - - 0 1",
            solutionUci = listOf("h3h6", "g7h6", "h1h6"),
            hintText = "Your c4 Bishop already locks g8 — sacrifice the Queen on h6 to clear the h-file!",
            explanation = "1. Qxh6+!! gxh6 2. Rxh6# — the c4 Bishop and f5 Knight seal every single escape square.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_036",
            title = "Saavedra Rook Underpromotion !!",
            difficulty = PuzzleDifficulty.MASTER,
            rating = 2190,
            theme = "Brilliant !! · Underpromotion",
            fen = "8/2P5/8/8/3r4/8/2K5/k7 w - - 0 1",
            solutionUci = listOf("c7c8r", "d4a4", "c2b3"),
            hintText = "If 1. c8=Q, Black draws by 1... Rc4+ 2. Qxc4 stalemate! Find the only brilliant promotion that wins.",
            explanation = "1. c8=R!! avoids stalemate and threatens 2. Ra8#. Forced into 1... Ra4, White seals victory with 2. Kb3! attacking the Rook and threatening Rc1#.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_037",
            title = "2-Horse Quiet Queen Offer !!",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1750,
            theme = "Brilliant !! · Quiet Move",
            fen = "5rk1/5p1p/6p1/5N1Q/4N3/8/5PPP/6K1 w - - 0 1",
            solutionUci = listOf("h5h6", "g6f5", "e4f6", "g8h8", "h6h7"),
            hintText = "Play a shocking quiet move with your Queen — leaving your f5 Knight hanging to set up mate!",
            explanation = "1. Qh6!! ignores the threat on f5 because 1... gxf5 lets the second Knight jump 2. Nf6+ Kh8 3. Qxh7#!",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_038",
            title = "Knight Mate Underpromotion !!",
            difficulty = PuzzleDifficulty.MASTER,
            rating = 2050,
            theme = "Brilliant !! · Underpromotion",
            fen = "6nr/5Ppk/7p/5P2/2B5/8/6K1/8 w - - 0 1",
            solutionUci = listOf("f7f8n"),
            hintText = "1. fxg8=Q+ drops into ...Rxg8 and 1. f8=Q fails to defend — promote to a Knight for instant checkmate!",
            explanation = "1. f8=N#!! Underpromoting to a Knight delivers an immediate checkmate while Black's g8 Knight blocks the Rook from capturing!",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_039",
            title = "Clearance Knight Leap !!",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1640,
            theme = "Brilliant !! · Clearance",
            fen = "5r1k/5ppp/8/8/4N2Q/3B4/5PPP/6K1 w - - 0 1",
            solutionUci = listOf("e4f6", "g7f6", "h4h7"),
            hintText = "Vacate the d3-h7 diagonal with your Knight to open a fatal battery against h7!",
            explanation = "1. Nf6!! clears the d3-h7 battery and forces 1... gxf6 2. Qxh7# checkmate.",
            isBrilliant = true
        ),

        // --- ADVANCED & MASTER (Existing Classics Upgraded with Brilliant Flags) ---
        ChessPuzzle(
            id = "puz_014",
            title = "Légal's Trap Finale !!",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1620,
            theme = "Brilliant !! · Mate in 2",
            fen = "r2qkbnr/ppp2ppp/2np4/4N3/2B1P1b1/2N5/PPPP1PPP/R1BQK2R w KQkq - 0 5",
            solutionUci = listOf("c4f7", "e8e7", "c3d5"),
            hintText = "Ignore the pin on your queen—strike f7 with your bishop!",
            explanation = "1. Bxf7+!! Ke7 2. Nd5# is the famous Légal's Mate with two knights and a bishop.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_015",
            title = "Opera House Checkmate !!",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1680,
            theme = "Brilliant !! · Mate in 2",
            fen = "4kb1r/p2n1ppp/4q3/4p1B1/4P3/1Q6/PPP2PPP/3R2K1 w - - 0 1",
            solutionUci = listOf("b3b8", "d7b8", "d1d8"),
            hintText = "Sacrifice your queen on b8 to deflect the d7 knight from guarding d8.",
            explanation = "1. Qb8+!! Nxb8 2. Rd8# is Paul Morphy's iconic Opera Game finale.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_016",
            title = "Damiano's Rook Sacrifice !!",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1760,
            theme = "Brilliant !! · Mate in 3",
            fen = "5rk1/5pp1/6P1/8/6Q1/8/8/6KR w - - 0 1",
            solutionUci = listOf("h1h8", "g8h8", "g4h4", "h8g8", "h4h7"),
            hintText = "Decoy the Black king into the corner with a rook sacrifice on h8.",
            explanation = "1. Rh8+!! Kxh8 forces the king to h8, allowing 2. Qh4+ Kg8 3. Qh7# supported by the g6 pawn.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_017",
            title = "Windmill Queen Trap",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1850,
            theme = "Discovered Attack",
            fen = "5nk1/6pp/1q6/8/8/8/1B4R1/7K w - - 0 1",
            solutionUci = listOf("g2g7", "g8h8", "g7b7", "h8g8", "b7b6"),
            hintText = "Capture on g7 with check, then unleash a devastating discovered check along the long diagonal.",
            explanation = "1. Rxg7+ Kh8 2. Rb7+! delivers discovered check from the b2 bishop while attacking the Black queen on b6, winning it cleanly."
        ),
        ChessPuzzle(
            id = "puz_018",
            title = "H-File Queen Skewer",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1890,
            theme = "Skewer",
            fen = "8/5ppk/8/8/7q/2N5/PP3PK1/3R4 w - - 0 1",
            solutionUci = listOf("d1h1", "h4h1", "g2h1"),
            hintText = "Swing your rook to the h-file to skewer the Black queen against her king.",
            explanation = "1. Rh1! pins and skewers the queen on h4 to the h7 king, winning the queen for the rook."
        ),
        ChessPuzzle(
            id = "puz_026",
            title = "Clearance Sacrifice Mate in 3",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1790,
            theme = "Mate in 3",
            fen = "5rkb/5ppp/8/8/4R3/7Q/2B2PPP/6K1 w - - 0 1",
            solutionUci = listOf("h3h7", "g8h7", "e4h4", "h7g8", "c2h7"),
            hintText = "Sacrifice your queen on h7, then swing the rook to h4 to clear the c2-h7 diagonal for your bishop!",
            explanation = "1. Qxh7+! Kxh7 2. Rh4+ clears the c2-h7 diagonal while checking the king, forcing 2... Kg8 3. Bh7#!"
        ),
        ChessPuzzle(
            id = "puz_019",
            title = "Philidor's Legacy !!",
            difficulty = PuzzleDifficulty.MASTER,
            rating = 2120,
            theme = "Brilliant !! · Mate in 4",
            fen = "5r1k/6pp/8/6N1/2Q5/8/8/6K1 w - - 0 1",
            solutionUci = listOf("g5f7", "h8g8", "f7h6", "g8h8", "c4g8", "f8g8", "h6f7"),
            hintText = "Start with a knight check, follow with a double check, and finish with a queen sacrifice.",
            explanation = "1. Nf7+ Kg8 2. Nh6+ Kh8 3. Qg8+!! Rxg8 4. Nf7# — Philidor's immortal 4-move Smothered Mate.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_020",
            title = "Knight Underpromotion Rescue !!",
            difficulty = PuzzleDifficulty.MASTER,
            rating = 2280,
            theme = "Brilliant !! · Sacrifice",
            fen = "8/3q1P2/6k1/8/8/8/6PP/7K w - - 0 1",
            solutionUci = listOf("f7f8n", "g6f5", "f8d7"),
            hintText = "Promoting to a Queen allows 1... Qd1+ and 2. Qf1 Qxf1#! Find the only promotion that saves the game and wins.",
            explanation = "1. f8=N+!! Underpromoting to a knight delivers check while forking the Black queen on d7—whereas promoting to a queen, rook, or bishop loses immediately to ...Qd1+!",
            isBrilliant = true
        ),

        // --- MIDDLEGAME TACTICS & COMBINATIONS ---
        ChessPuzzle(
            id = "puz_040",
            title = "Central Pawn Fork Breakthrough",
            difficulty = PuzzleDifficulty.BEGINNER,
            rating = 1090,
            theme = "Middlegame · Fork",
            fen = "r2q1rk1/ppp1b1pp/2npb3/5p2/2PP4/2N2N2/PP2BPPP/R1BQ1RK1 w - - 0 10",
            solutionUci = listOf("d4d5", "e6d7", "d5c6"),
            hintText = "Push your central d-pawn forward to attack two Black minor pieces at once!",
            explanation = "1. d5! forks the Knight on c6 and the Bishop on e6 in the center, winning a clean minor piece after 1... Bd7 2. dxc6."
        ),
        ChessPuzzle(
            id = "puz_041",
            title = "Queenside Outpost c7 Fork",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1280,
            theme = "Middlegame · Fork",
            fen = "r1b2rk1/pp2bppp/q2p1n2/1Np1p3/4P3/3P1N2/PPP1BPPP/R1BQ1RK1 w - - 0 11",
            solutionUci = listOf("b5c7", "a6c6", "c7a8"),
            hintText = "Black's Queen and Rook share a vulnerable Knight-fork target on c7.",
            explanation = "1. Nc7! forks the Queen on a6 and the trapped Rook on a8, winning a full Rook cleanly."
        ),
        ChessPuzzle(
            id = "puz_042",
            title = "Overloaded E-File Queen",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1360,
            theme = "Middlegame · Deflection",
            fen = "4r1k1/pprq1ppp/1bp5/3p4/3P4/2PB4/PP2QPPP/R3R1K1 w - - 0 16",
            solutionUci = listOf("e2e8", "d7e8", "e1e8"),
            hintText = "Black's Queen is the lone defender holding the e8 Rook and the entire back rank.",
            explanation = "1. Qxe8+! deflects the overloaded Queen into 1... Qxe8, allowing 2. Rxe8# checkmate."
        ),
        ChessPuzzle(
            id = "puz_043",
            title = "Italian f7 Middlegame Strike",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1320,
            theme = "Middlegame · Fork",
            fen = "r1b1r1k1/pppq1ppp/2np4/2b1p1N1/2B1P3/2NP4/PPP2PPP/R2Q1RK1 w - - 0 10",
            solutionUci = listOf("c4f7", "g8f8", "f7e8"),
            hintText = "Strike the weak f7 square with your Bishop supported by your Knight on g5!",
            explanation = "1. Bxf7+! forces the King to move while attacking the e8 Rook—winning the Exchange and a key pawn."
        ),
        ChessPuzzle(
            id = "puz_044",
            title = "French Middlegame Greek Gift !!",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1650,
            theme = "Brilliant !! · Middlegame",
            fen = "r4bk1/ppqb1ppp/2n1p3/3pP3/3P4/2PB1N2/PP3PPP/RN1Q1RK1 w - - 0 11",
            solutionUci = listOf("d3h7", "g8h7", "f3g5", "h7g8", "d1h5", "g7g6", "h5h7"),
            hintText = "Launch a classic Greek Gift sacrifice on h7 even with a full middlegame board!",
            explanation = "1. Bxh7+!! Kxh7 2. Ng5+ Kg8 3. Qh5 g6 4. Qh7# — White storms the kingside with Bishop, Knight, and Queen.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_045",
            title = "Sicilian Exchange Sacrifice c3 !!",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1720,
            theme = "Brilliant !! · Middlegame",
            fen = "2r2rk1/1p1n1pbp/pn1pp1p1/q7/8/1BN1P2Q/PPPN1PPP/1K1R3R b - - 0 13",
            solutionUci = listOf("c8c3", "b2c3", "a5c3"),
            hintText = "Sacrifice the Rook for the c3 Knight to rip open White's castled King shelter!",
            explanation = "1... Rxc3!! 2. bxc3 Qxc3 opens the long g7-a1 diagonal and forces unstoppable ...Qa1#.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_046",
            title = "Overloaded Queen on d8 & c5",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1580,
            theme = "Middlegame · Pin",
            fen = "r1br2k1/pp2qppp/2p5/2b5/2B5/2N1B3/PP2QPPP/3R1RK1 w - - 0 16",
            solutionUci = listOf("d1d8", "e7d8", "e3c5"),
            hintText = "Black's Queen is guarding both the d8 Rook and the c5 Bishop at the same time.",
            explanation = "1. Rxd8! forces 1... Qxd8, abandoning the Bishop on c5 to 2. Bxc5! White emerges a full minor piece up."
        ),
        ChessPuzzle(
            id = "puz_047",
            title = "Queen's Gambit Center Invasion",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1460,
            theme = "Middlegame · Fork",
            fen = "r4rk1/2q1bppp/p1n5/1p1pp3/1P1P4/2NBPN2/P1Q2PPP/R1R3K1 w - - 0 16",
            solutionUci = listOf("c3d5", "c7d6", "c2c6", "d6c6", "d5e7"),
            hintText = "Jump your c3 Knight onto d5 to fork Black's Queen and Bishop while opening the c-file!",
            explanation = "1. Nxd5! forks Qc7 and Be7. After 1... Qd6 2. Qxc6! Qxc6, 3. Nxe7+ forks King and Queen to win a piece and pawn."
        ),
        ChessPuzzle(
            id = "puz_048",
            title = "Central Pawn Breakthrough Discovery",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1610,
            theme = "Middlegame · Discovered Attack",
            fen = "r4rk1/pppqbppp/2n1b3/4p3/3P4/2N1BN2/PPQ2PPP/3RR1K1 w - - 0 13",
            solutionUci = listOf("d4d5", "e6d5", "d1d5"),
            hintText = "Advance your d-pawn to fork two pieces and unmask your d1 Rook onto Black's Queen!",
            explanation = "1. d5! forks Nc6 and Be6 while uncovering Rd1 against Qd7. After 1... Bxd5 2. Rxd5!, White wins a piece with tempo."
        ),
        ChessPuzzle(
            id = "puz_049",
            title = "Opposite-Castling Rook Smash !!",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1740,
            theme = "Brilliant !! · Middlegame",
            fen = "2r3rk/ppq2ppp/2np4/4p3/2B1P1Q1/2N2N1R/PPP2PP1/2KR4 w - - 0 16",
            solutionUci = listOf("h3h7", "h8h7", "g4h5"),
            hintText = "Crush the kingside shelter with a bold h7 Rook sacrifice to drag Black's King out!",
            explanation = "1. Rxh7+!! Kxh7 drags the King onto h7, where 2. Qh5# delivers an immediate checkmate.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_050",
            title = "Clearance Bishop Sac & Mate",
            difficulty = PuzzleDifficulty.ADVANCED,
            rating = 1670,
            theme = "Middlegame · Mate in 2",
            fen = "r2q1rk1/pp2bppp/2p2n2/3p2B1/3P4/2PB3Q/PP3PPP/R4RK1 w - - 0 15",
            solutionUci = listOf("g5f6", "g7f6", "h3h7"),
            hintText = "Black's f6 Knight is the only piece guarding h7—eliminate it immediately!",
            explanation = "1. Bxf6! destroys the defender of h7; after 1... gxf6, 2. Qxh7# delivers a clean Bishop-Queen battery mate."
        ),
        ChessPuzzle(
            id = "puz_051",
            title = "Black's f3 Royal Counter-Fork",
            difficulty = PuzzleDifficulty.INTERMEDIATE,
            rating = 1390,
            theme = "Middlegame · Fork",
            fen = "r2q1rk1/pp2bppp/2p5/3pn3/4P3/2NPB1P1/PPPQ1P1P/R3K2R b KQ - 0 11",
            solutionUci = listOf("e5f3", "e1e2", "f3d2"),
            hintText = "White's g3 pawn push weakened the dark f3 square—pounce with your Knight!",
            explanation = "1... Nf3+! forks the King on e1, the Queen on d2, and the Rook on h1, winning White's Queen outright."
        ),
        ChessPuzzle(
            id = "puz_052",
            title = "Windmill Middlegame Masterpiece !!",
            difficulty = PuzzleDifficulty.MASTER,
            rating = 1990,
            theme = "Brilliant !! · Middlegame",
            fen = "2r2bk1/p2n1ppp/1pq1pn2/2bp4/4Q3/1P1B2R1/PB1N1PPP/4R1K1 w - - 0 18",
            solutionUci = listOf("e4h7", "f6h7", "g3g7", "g8h8", "g7h7", "h8g8", "h7h8"),
            hintText = "Sacrifice your Queen on h7 so your Bishop and Rook weave an unstoppable windmill mate!",
            explanation = "1. Qxh7+!! Nxh7 2. Rxg7+ Kh8 3. Rxh7+! Kg8 4. Rh8# — the b2 and d3 Bishops power a classic windmill checkmate.",
            isBrilliant = true
        ),
        ChessPuzzle(
            id = "puz_053",
            title = "2-Horse Middlegame Storm !!",
            difficulty = PuzzleDifficulty.MASTER,
            rating = 2040,
            theme = "Brilliant !! · Middlegame",
            fen = "r4rk1/pp3p1p/1qnpp1p1/5N2/4N3/2P4Q/PP3PPP/R4RK1 w - - 0 16",
            solutionUci = listOf("h3h6", "g6f5", "e4f6", "g8h8", "h6h7"),
            hintText = "Ignore the attack on f5 with a shocking quiet Queen move, preparing your second Knight's leap!",
            explanation = "1. Qh6!! offers the f5 Knight because 1... gxf5 lets the second Knight jump 2. Nf6+ Kh8 3. Qxh7#!",
            isBrilliant = true
        )
    )

    fun filterPuzzles(
        difficulty: PuzzleDifficulty? = null,
        theme: TacticalThemeFilter = TacticalThemeFilter.ALL
    ): List<ChessPuzzle> = ALL_PUZZLES.filter { puzzle ->
        (difficulty == null || puzzle.difficulty == difficulty) && theme.matches(puzzle)
    }

    fun puzzleForDate(date: LocalDate = LocalDate.now()): ChessPuzzle {
        val daySeed = (date.year * 372 + date.dayOfYear)
        val idx = ((daySeed % ALL_PUZZLES.size) + ALL_PUZZLES.size) % ALL_PUZZLES.size
        return ALL_PUZZLES[idx]
    }

    /**
     * Progressive tactical ladder for Daily Puzzle Streak mode:
     * starts with today's Daily Challenge (warm-up) then ramps cleanly by rating.
     */
    fun streakLadderForDate(date: LocalDate = LocalDate.now()): List<ChessPuzzle> {
        val daily = puzzleForDate(date)
        val dayOffset = (date.dayOfYear % 3)
        val remaining = ALL_PUZZLES
            .filter { it.id != daily.id }
            .sortedWith(compareBy<ChessPuzzle> { it.difficulty.ordinal }.thenBy { (it.rating + dayOffset * 17) })
        return listOf(daily) + remaining
    }
}
