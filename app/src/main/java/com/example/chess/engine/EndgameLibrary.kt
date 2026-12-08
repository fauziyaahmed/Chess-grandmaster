package com.example.chess.engine

enum class EndgameCategory(val label: String) {
    BASIC_MATES("Basic Mates"),
    ROOK_ENDGAMES("Rook Games"),
    MINOR_PIECES("2 Knights & Minor"),
    PAWN_ENDGAMES("Pawn & Promotion"),
    MATING_NETS("Mating Patterns")
}

enum class EndgameDifficulty(val label: String) {
    FUNDAMENTAL("Fundamental"),
    INTERMEDIATE("Intermediate"),
    MASTER("Master")
}

data class EndgameDrill(
    val id: String,
    val title: String,
    val materialCode: String,
    val category: EndgameCategory,
    val difficulty: EndgameDifficulty,
    val fen: String,
    val parMoves: Int,
    val techniqueName: String,
    val strategyGuide: String,
    val stalemateWarning: String
)

object EndgameLibrary {

    val ALL_DRILLS: List<EndgameDrill> = listOf(
        // --- BASIC MATES ---
        EndgameDrill(
            id = "eg_kq_box",
            title = "Queen Checkmate (Box Method)",
            materialCode = "K + Q vs K",
            category = EndgameCategory.BASIC_MATES,
            difficulty = EndgameDifficulty.FUNDAMENTAL,
            fen = "4k3/8/8/8/3Q4/8/4K3/8 w - - 0 1",
            parMoves = 7,
            techniqueName = "Shrink the Queen's Box",
            strategyGuide = "Keep your Queen a knight's jump away from the enemy King to fence it toward the edge, then bring your King in to support the final mate.",
            stalemateWarning = "Never confine the lone King to 1 corner square without leaving it a legal move while your King walks closer!"
        ),
        EndgameDrill(
            id = "eg_kq_corner",
            title = "Queen Edge Finish",
            materialCode = "K + Q vs K",
            category = EndgameCategory.BASIC_MATES,
            difficulty = EndgameDifficulty.FUNDAMENTAL,
            fen = "3k4/8/3K4/8/2Q5/8/8/8 w - - 0 1",
            parMoves = 3,
            techniqueName = "Opposition + Kiss of Death",
            strategyGuide = "Black's King is trapped on the 8th rank. Align your King in opposition or deliver mate directly on a guarded square along the back rank.",
            stalemateWarning = "Watch out for moves like Qc7 or Qb7 if they remove the King's last escape square without giving check!"
        ),
        EndgameDrill(
            id = "eg_kr_box",
            title = "Rook Checkmate (Cutting Off)",
            materialCode = "K + R vs K",
            category = EndgameCategory.BASIC_MATES,
            difficulty = EndgameDifficulty.FUNDAMENTAL,
            fen = "4k3/8/8/8/8/8/4K3/R7 w - - 0 1",
            parMoves = 11,
            techniqueName = "Cut Off Rank & Win Opposition",
            strategyGuide = "Slice the board in half with your Rook first, walk your King up to face the enemy King directly (opposition), and only then check to push the King back a rank.",
            stalemateWarning = "In the corner, make sure the enemy King still has a side-step square before delivering the final Rook check."
        ),
        EndgameDrill(
            id = "eg_kr_edge",
            title = "Rook Mate (Opposition Finale)",
            materialCode = "K + R vs K",
            category = EndgameCategory.BASIC_MATES,
            difficulty = EndgameDifficulty.FUNDAMENTAL,
            fen = "4k3/8/4K3/8/R7/8/8/8 w - - 0 1",
            parMoves = 4,
            techniqueName = "Force the Losing King to Give Way",
            strategyGuide = "Your King already holds direct opposition on e6! Slide your Rook to a waiting square or check along the 8th rank when Black's King steps opposite yours.",
            stalemateWarning = "Do not rush your Rook onto the 7th rank without a spare escape square for Black's King."
        ),
        EndgameDrill(
            id = "eg_krr_ladder",
            title = "Two Rooks Roller (Ladder Mate)",
            materialCode = "K + 2R vs K",
            category = EndgameCategory.BASIC_MATES,
            difficulty = EndgameDifficulty.FUNDAMENTAL,
            fen = "3k4/8/8/8/8/1R6/R7/4K3 w - - 0 1",
            parMoves = 4,
            techniqueName = "Alternating Rook Staircase",
            strategyGuide = "Alternate checks rank by rank with both Rooks so one guards the cutoff rank while the other delivers check — pushing the King up to the 8th rank.",
            stalemateWarning = "Keep the two Rooks on separate ranks so the enemy King cannot capture an undefended Rook."
        ),
        EndgameDrill(
            id = "eg_kqq_roller",
            title = "Double Queens Blitz Mate",
            materialCode = "K + 2Q vs K",
            category = EndgameCategory.BASIC_MATES,
            difficulty = EndgameDifficulty.FUNDAMENTAL,
            fen = "4k3/8/8/8/8/2Q5/1Q6/4K3 w - - 0 1",
            parMoves = 3,
            techniqueName = "Dual Queen Staircase",
            strategyGuide = "Keep both Queens on adjacent ranks and roll alternating checks toward the 8th rank for an instant finish.",
            stalemateWarning = "Double Queens take away huge numbers of squares — always check on the edge!"
        ),

        // --- ROOK GAMES ---
        EndgameDrill(
            id = "eg_lucena_bridge",
            title = "Lucena Position (Building the Bridge)",
            materialCode = "K + R + P vs K + R",
            category = EndgameCategory.ROOK_ENDGAMES,
            difficulty = EndgameDifficulty.MASTER,
            fen = "4K3/2k1P3/8/8/8/8/3r4/R7 w - - 0 1",
            parMoves = 10,
            techniqueName = "Build the 4th-Rank Rook Bridge",
            strategyGuide = "Check Black's King away with Rc1+ or step out toward the 4th rank, then shield your King from vertical Rook checks by placing your Rook on the 4th rank to promote e8=Q!",
            stalemateWarning = "After queening on e8, watch out for desperate Rook checks hoping for stalemate."
        ),
        EndgameDrill(
            id = "eg_rook_behind_pawn",
            title = "Tarrasch Rule (Rook Behind Pawn)",
            materialCode = "K + R + P vs K + R",
            category = EndgameCategory.ROOK_ENDGAMES,
            difficulty = EndgameDifficulty.INTERMEDIATE,
            fen = "8/8/P1k5/8/5K2/8/1r6/R7 w - - 0 1",
            parMoves = 8,
            techniqueName = "Push Behind Your Active Rook",
            strategyGuide = "Tarrasch's golden rule: Rooks belong behind passed pawns! Push a7 while your Rook defends from a1 and your King marches up to assist promotion.",
            stalemateWarning = "Don't allow Black's Rook to drop behind a7 without first forcing a decisive deflection or promotion."
        ),
        EndgameDrill(
            id = "eg_rook_cut_king",
            title = "Rook Cutoff & Central March",
            materialCode = "K + R + P vs K + R",
            category = EndgameCategory.ROOK_ENDGAMES,
            difficulty = EndgameDifficulty.INTERMEDIATE,
            fen = "8/5k2/3P4/4K3/8/8/r7/2R5 w - - 0 1",
            parMoves = 8,
            techniqueName = "Cut Off Along the 7th & Shoulder King",
            strategyGuide = "Deliver Rc7+ to drive Black's King back to the 8th rank, seize key promotion squares with your King, and advance d7-d8=Q.",
            stalemateWarning = "Check that advancing d7 doesn't trap your King against perpetual Rook checks from behind."
        ),
        EndgameDrill(
            id = "eg_rook_7th_rank",
            title = "Double Rooks on the 7th Rank",
            materialCode = "K + 2R vs K + R + 2P",
            category = EndgameCategory.ROOK_ENDGAMES,
            difficulty = EndgameDifficulty.INTERMEDIATE,
            fen = "5rk1/R2R1ppp/8/8/8/8/6PP/6K1 w - - 0 1",
            parMoves = 6,
            techniqueName = "Seventh-Rank Pig Invasion",
            strategyGuide = "With both Rooks entrenched on the 7th rank, unleash relentless checks on g7 and f7 to crush Black's Rook defense and force checkmate.",
            stalemateWarning = "Watch your own 1st rank so Black cannot spring a surprise back-rank checkmate!"
        ),
        EndgameDrill(
            id = "eg_rook_vs_bishop",
            title = "Rook vs. Bishop Conversion",
            materialCode = "K + R + P vs K + B",
            category = EndgameCategory.ROOK_ENDGAMES,
            difficulty = EndgameDifficulty.INTERMEDIATE,
            fen = "4kb2/7R/8/4K3/4P3/8/8/8 w - - 0 1",
            parMoves = 9,
            techniqueName = "Domination on Wrong-Color Squares",
            strategyGuide = "Advance your pawn on squares opposite the enemy Bishop's color, push Black's King back with Rook checks, and win the Bishop or promote!",
            stalemateWarning = "Even if Black sacrifices the Bishop for your pawn, K + R vs K still wins cleanly."
        ),
        EndgameDrill(
            id = "eg_rook_vs_knight",
            title = "Rook Traps Cornered Knight",
            materialCode = "K + R vs K + N",
            category = EndgameCategory.ROOK_ENDGAMES,
            difficulty = EndgameDifficulty.MASTER,
            fen = "kn6/8/2K5/8/8/8/8/3R4 w - - 0 1",
            parMoves = 6,
            techniqueName = "Pin & Separate Knight from King",
            strategyGuide = "Play Rd8 immediately to pin the Knight against the cornered King! Separate them cleanly, win the Knight, and finish K + R vs K checkmate.",
            stalemateWarning = "Careful when closing in with Kc7 — never accidentally stalemate the cornered King after winning the Knight."
        ),
        EndgameDrill(
            id = "eg_rook_pawn_race",
            title = "Rook & Wing Pawns Breakthrough",
            materialCode = "K + R + 2P vs K + R + P",
            category = EndgameCategory.ROOK_ENDGAMES,
            difficulty = EndgameDifficulty.INTERMEDIATE,
            fen = "6k1/8/6p1/5PP1/6K1/8/7r/4R3 w - - 0 1",
            parMoves = 7,
            techniqueName = "Open File Attack + Active King",
            strategyGuide = "Activate your Rook along the e-file or h-file while pushing f6 to carve a mating net around Black's King on g8.",
            stalemateWarning = "Keep your King sheltered from horizontal checks once the f-pawn advances."
        ),

        // --- 2 KNIGHTS & MINOR PIECES ---
        EndgameDrill(
            id = "eg_knn_troitsky",
            title = "2 Knights vs Pawn (Troitsky Mate)",
            materialCode = "K + 2N vs K + P",
            category = EndgameCategory.MINOR_PIECES,
            difficulty = EndgameDifficulty.MASTER,
            fen = "7k/8/p5K1/5N2/4N3/8/8/8 w - - 0 1",
            parMoves = 3,
            techniqueName = "Two Horses Lock Corner While Pawn Moves",
            strategyGuide = "Because Black still has a pawn on a6, freezing the King in the corner is NOT stalemate! Play Nf6 to lock h8 while Nd6-f7# delivers the classic Two-Knight checkmate.",
            stalemateWarning = "If you capture the a6 pawn before mating, K + 2N vs K becomes a draw against best play!"
        ),
        EndgameDrill(
            id = "eg_knn_deep_herd",
            title = "2 Knights Herd & Corner Net",
            materialCode = "K + 2N vs K + P",
            category = EndgameCategory.MINOR_PIECES,
            difficulty = EndgameDifficulty.MASTER,
            fen = "6k1/8/p4K2/6N1/4N3/8/8/8 w - - 0 1",
            parMoves = 6,
            techniqueName = "Blockade & Two-Knight Squeeze",
            strategyGuide = "Coordinate both Knights on the same color complex to herd Black's King onto h8 while Black's a6 pawn stays alive to prevent stalemate.",
            stalemateWarning = "Never let the Black King escape past f7 into the center, and don't win the a-pawn early."
        ),
        EndgameDrill(
            id = "eg_knn_finale",
            title = "2 Knights Corner Checkmate",
            materialCode = "K + 2N vs K",
            category = EndgameCategory.MINOR_PIECES,
            difficulty = EndgameDifficulty.FUNDAMENTAL,
            fen = "7k/8/5NK1/4N3/8/8/8/8 w - - 0 1",
            parMoves = 1,
            techniqueName = "Pure Two-Horse Mate Geometry",
            strategyGuide = "See how two Knights mate: Nf6 seals g8 and h7 alongside Kg6, freeing the second Knight on e5 to leap onto f7# for checkmate!",
            stalemateWarning = "In K + 2N vs K, moving the wrong Knight immediately causes stalemate — find the mating leap!"
        ),
        EndgameDrill(
            id = "eg_knnp_breakthrough",
            title = "2 Knights + Pawn Conversion",
            materialCode = "K + 2N + P vs K",
            category = EndgameCategory.MINOR_PIECES,
            difficulty = EndgameDifficulty.INTERMEDIATE,
            fen = "6k1/8/4PK2/5N2/3N4/8/8/8 w - - 0 1",
            parMoves = 6,
            techniqueName = "Two Horses Escort Passed Pawn",
            strategyGuide = "Unlike bare K + 2N vs K, adding one pawn crushes every defense! Use your two Knights to drive the enemy King back and promote e8=Q.",
            stalemateWarning = "After queening, avoid accidental stalemate on the edge."
        ),
        EndgameDrill(
            id = "eg_kbb_corner",
            title = "Two Bishops Checkmate",
            materialCode = "K + 2B vs K",
            category = EndgameCategory.MINOR_PIECES,
            difficulty = EndgameDifficulty.INTERMEDIATE,
            fen = "3k4/8/3K4/8/2BB4/8/8/8 w - - 0 1",
            parMoves = 9,
            techniqueName = "Dual-Diagonal Corner Squeeze",
            strategyGuide = "Place both Bishops side-by-side to seal off two adjacent diagonals, driving Black's King into either corner with your King assisting.",
            stalemateWarning = "Be careful not to take away all corner flight squares before checking with the opposite-color Bishop."
        ),
        EndgameDrill(
            id = "eg_kbn_w_corner",
            title = "Bishop & Knight (Light Corner h8)",
            materialCode = "K + B + N vs K",
            category = EndgameCategory.MINOR_PIECES,
            difficulty = EndgameDifficulty.MASTER,
            fen = "5k2/8/5K2/8/4BN2/8/8/8 w - - 0 1",
            parMoves = 8,
            techniqueName = "Drive to the Matching Bishop Corner (h8)",
            strategyGuide = "Your Bishop runs on light squares, so h8 is the mating corner! Coordinate King, Knight, and light-squared Bishop to seal f8 and force Black toward h8.",
            stalemateWarning = "The defending King will try to escape toward a8 (the dark-squared safe corner) — guard f7/e8 carefully."
        ),
        EndgameDrill(
            id = "eg_kbn_dark_corner",
            title = "Bishop & Knight (Dark Corner a8)",
            materialCode = "K + B + N vs K",
            category = EndgameCategory.MINOR_PIECES,
            difficulty = EndgameDifficulty.MASTER,
            fen = "1k6/8/1K6/8/1BN5/8/8/8 w - - 0 1",
            parMoves = 7,
            techniqueName = "Dark-Squared W-Maneuver to a8",
            strategyGuide = "Your Bishop moves on dark squares, matching the a8 corner! Use Knight jumps on d6/c5 and dark-diagonal Bishop checks to finish in a8.",
            stalemateWarning = "Keep c7/b7 guarded so Black cannot slip out toward h8."
        ),
        EndgameDrill(
            id = "eg_knight_vs_pawn",
            title = "Knight + Pawn Escort & Mate",
            materialCode = "K + N + P vs K",
            category = EndgameCategory.MINOR_PIECES,
            difficulty = EndgameDifficulty.FUNDAMENTAL,
            fen = "4k3/8/4K3/4P3/5N2/8/8/8 w - - 0 1",
            parMoves = 7,
            techniqueName = "Knight Covers Key Promotion Square",
            strategyGuide = "Use your Knight to shoulder Black's King off e7/f8, escort the e-pawn to e8=Q, and wrap up the checkmate.",
            stalemateWarning = "Be careful not to stalemate on the 8th rank right as the pawn reaches e7."
        ),

        // --- PAWN & PROMOTION ---
        EndgameDrill(
            id = "eg_kp_opposition",
            title = "King & Pawn Opposition + Mate",
            materialCode = "K + P vs K",
            category = EndgameCategory.PAWN_ENDGAMES,
            difficulty = EndgameDifficulty.INTERMEDIATE,
            fen = "4k3/8/8/4P3/4K3/8/8/8 w - - 0 1",
            parMoves = 10,
            techniqueName = "Lead with the King, Promote & Mate",
            strategyGuide = "Do NOT push e6 immediately! Step forward with your King to seize the key squares in front of the pawn, outflank Black's King, queen the pawn, and finish the mate.",
            stalemateWarning = "When escorting a pawn to the 7th rank, check that your Queen promotion won't instantly stalemate the cornered King!"
        ),
        EndgameDrill(
            id = "eg_kp_outside",
            title = "Key Squares & Wing Breakthrough",
            materialCode = "K + 2P vs K + P",
            category = EndgameCategory.PAWN_ENDGAMES,
            difficulty = EndgameDifficulty.INTERMEDIATE,
            fen = "8/5pk1/8/6P1/4K2P/8/8/8 w - - 0 1",
            parMoves = 11,
            techniqueName = "Create a Protected Passed Pawn",
            strategyGuide = "Push your wing pawns and shoulder Black's King out with Kf5/Kg4 to crown a Queen and convert the endgame cleanly.",
            stalemateWarning = "After promoting, remember the Box Method to avoid accidental stalemate against a single remaining pawn or lone King."
        ),
        EndgameDrill(
            id = "eg_three_pawn_break",
            title = "3 vs 3 Classic Pawn Breakthrough",
            materialCode = "K + 3P vs K + 3P",
            category = EndgameCategory.PAWN_ENDGAMES,
            difficulty = EndgameDifficulty.MASTER,
            fen = "8/ppp3k1/8/PPP5/3K4/8/8/8 w - - 0 1",
            parMoves = 8,
            techniqueName = "Sacrifice b6 to Force an Unstoppable Passer",
            strategyGuide = "Play 1. b6!! If 1... cxb6, strike 2. a6! If 1... axb6, strike 2. c6! Either way one pawn rockets past the defenders straight to promotion.",
            stalemateWarning = "Advance your King actively if Black tries racing on the opposite wing."
        ),
        EndgameDrill(
            id = "eg_distant_opposition",
            title = "Distant Opposition Outflank",
            materialCode = "K + P vs K",
            category = EndgameCategory.PAWN_ENDGAMES,
            difficulty = EndgameDifficulty.INTERMEDIATE,
            fen = "4k3/8/8/8/8/4P3/8/4K3 w - - 0 1",
            parMoves = 12,
            techniqueName = "Odd-Square Distant Opposition",
            strategyGuide = "Put an odd number of squares between the Kings (1. Ke2! or step opposite after Black moves) to claim distant opposition, march past the e-pawn, and promote.",
            stalemateWarning = "Keep your King at least 1 rank ahead of the e-pawn!"
        ),
        EndgameDrill(
            id = "eg_underpromotion_win",
            title = "Knight Underpromotion Endgame",
            materialCode = "K + 3P vs K + Q",
            category = EndgameCategory.PAWN_ENDGAMES,
            difficulty = EndgameDifficulty.MASTER,
            fen = "8/3q1P2/6k1/8/8/8/6PP/7K w - - 0 1",
            parMoves = 9,
            techniqueName = "Promote to Knight (f8=N+!) to Fork Queen",
            strategyGuide = "Promoting to a Queen loses immediately to ...Qd1+! Only 1. f8=N+! saves you, forks the Black Queen on d7, and converts the remaining pawns to victory.",
            stalemateWarning = "After winning the Queen, use your King and g/h pawns carefully to avoid corner stalemate."
        ),

        // --- MATING PATTERNS ---
        EndgameDrill(
            id = "eg_arabian_mate",
            title = "Arabian Mate Pattern",
            materialCode = "K + R + N vs K",
            category = EndgameCategory.MATING_NETS,
            difficulty = EndgameDifficulty.FUNDAMENTAL,
            fen = "7k/8/8/6K1/5N2/8/1R6/8 w - - 0 1",
            parMoves = 4,
            techniqueName = "Knight + Rook Edge Coordination",
            strategyGuide = "Place your Knight on f6 (or h6) to guard the corner escape while sealing the edge with your Rook for the classic Arabian Mate!",
            stalemateWarning = "Leave Black at least one corner oscillation square until your Knight or Rook delivers the final check."
        ),
        EndgameDrill(
            id = "eg_backrank_rook",
            title = "Back-Rank Mating Net",
            materialCode = "K + Q + R vs K + R + 3P",
            category = EndgameCategory.MATING_NETS,
            difficulty = EndgameDifficulty.FUNDAMENTAL,
            fen = "5rk1/5ppp/8/8/8/8/4QPPP/4R1K1 w - - 0 1",
            parMoves = 2,
            techniqueName = "Deflection & Back-Rank Strike",
            strategyGuide = "Black's King is entombed behind its own pawns on g8. Exploit the overloaded defender on f8 to crash through on e8!",
            stalemateWarning = "Force the exchange in the right move order so your Rook remains active on the 8th rank."
        ),
        EndgameDrill(
            id = "eg_queen_vs_rook",
            title = "Queen vs. Rook Conversion",
            materialCode = "K + Q vs K + R",
            category = EndgameCategory.MATING_NETS,
            difficulty = EndgameDifficulty.MASTER,
            fen = "6k1/8/6K1/4Q3/8/8/8/5r2 w - - 0 1",
            parMoves = 8,
            techniqueName = "Double-Attack & Skewer Checks",
            strategyGuide = "With Black's Rook separated from its King, use sharp Queen checks to fork King and Rook, or weave an immediate back-rank mating net!",
            stalemateWarning = "Watch for Rook stalemate tricks where Black sacrifices its Rook with check to force a draw!"
        ),
        EndgameDrill(
            id = "eg_anastasia_endgame",
            title = "Anastasia's Mate Endgame",
            materialCode = "K + Q + R + N vs K + 2P",
            category = EndgameCategory.MATING_NETS,
            difficulty = EndgameDifficulty.INTERMEDIATE,
            fen = "7k/4N1pp/8/7Q/8/8/4R3/6K1 w - - 0 1",
            parMoves = 2,
            techniqueName = "Queen Decoy + Rook H-File Mate",
            strategyGuide = "Sacrifice your Queen on h7 to drag Black's King onto the open h-file while your Knight on e7 seals g8 and g6 for Rh2#!",
            stalemateWarning = "Give the Rook check only after the Knight controls both escape squares."
        ),
        EndgameDrill(
            id = "eg_epaulette_mate",
            title = "Epaulette Checkmate Pattern",
            materialCode = "K + Q vs K + 2R",
            category = EndgameCategory.MATING_NETS,
            difficulty = EndgameDifficulty.FUNDAMENTAL,
            fen = "3rkr2/8/8/8/2Q5/8/8/4K3 w - - 0 1",
            parMoves = 2,
            techniqueName = "Pin Symmetrical Rook Epaulettes",
            strategyGuide = "Black's own Rooks on d8 and f8 act like shoulder epaulettes trapping the King! Strike the e6/e7 axis with your Queen for a surgical mate.",
            stalemateWarning = "Check that neither enemy Rook can interpose when you give check."
        )
    )

    fun drillsForCategory(category: EndgameCategory?): List<EndgameDrill> =
        if (category == null) ALL_DRILLS else ALL_DRILLS.filter { it.category == category }
}
