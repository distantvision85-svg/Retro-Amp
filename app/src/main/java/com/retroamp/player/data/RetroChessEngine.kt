package com.retroamp.player.data

import kotlin.math.abs

enum class ChessColor {
    WHITE, BLACK;
    fun opposite(): ChessColor = if (this == WHITE) BLACK else WHITE
}

enum class ChessPieceType(val value: Int, val whiteGlyph: String, val blackGlyph: String, val letter: String) {
    PAWN(100, "♙", "♟", ""),
    KNIGHT(320, "♘", "♞", "N"),
    BISHOP(330, "♗", "♝", "B"),
    ROOK(500, "♖", "♜", "R"),
    QUEEN(900, "♕", "♛", "Q"),
    KING(20_000, "♔", "♚", "K")
}

data class ChessPiece(val color: ChessColor, val type: ChessPieceType) {
    val glyph: String get() = if (color == ChessColor.WHITE) type.whiteGlyph else type.blackGlyph
}

data class ChessMove(
    val from: Int,
    val to: Int,
    val promotion: ChessPieceType? = null,
    val isCastle: Boolean = false,
    val isEnPassant: Boolean = false
) {
    fun toUci(): String {
        val base = "${RetroChessEngine.sqToAlg(from)}${RetroChessEngine.sqToAlg(to)}"
        return if (promotion != null) "${base}q" else base
    }
}

enum class ChessStatus {
    IN_PROGRESS,
    CHECK,
    CHECKMATE,
    STALEMATE,
    DRAW_MATERIAL
}

data class ChessState(
    val board: List<ChessPiece?>,
    val turn: ChessColor = ChessColor.WHITE,
    val castlingRights: Int = 0b1111, // bit 0=WK, 1=WQ, 2=BK, 3=BQ
    val enPassantSquare: Int = -1,
    val lastMove: ChessMove? = null,
    val moveHistory: List<String> = emptyList(),
    val capturedByWhite: List<ChessPiece> = emptyList(),
    val capturedByBlack: List<ChessPiece> = emptyList()
)

data class RoomChessSnapshot(
    val state: ChessState,
    val whitePlayerId: String? = null,
    val whiteHandle: String? = null,
    val blackPlayerId: String? = null,
    val blackHandle: String? = null,
    val hasActiveRoomGame: Boolean = false
)

/**
 * Pure-Kotlin standard Chess rules engine + fast 2-ply alpha-beta Retro-Bot AI
 * + compact `[CHESS]` chat-room multiplayer synchronization protocol.
 * Board indexing: 0 = a8 (top-left), 7 = h8 (top-right), 56 = a1, 63 = h1.
 */
object RetroChessEngine {

    const val CHESS_PREFIX = "[CHESS]"
    private const val CASTLE_WK = 1
    private const val CASTLE_WQ = 2
    private const val CASTLE_BK = 4
    private const val CASTLE_BQ = 8

    private val PAWN_PST = intArrayOf(
        0,  0,  0,  0,  0,  0,  0,  0,
        50, 50, 50, 50, 50, 50, 50, 50,
        10, 10, 20, 30, 30, 20, 10, 10,
        5,  5, 10, 25, 25, 10,  5,  5,
        0,  0,  0, 22, 22,  0,  0,  0,
        5, -5,-10,  0,  0,-10, -5,  5,
        5, 10, 10,-20,-20, 10, 10,  5,
        0,  0,  0,  0,  0,  0,  0,  0
    )

    private val KNIGHT_PST = intArrayOf(
        -50,-40,-30,-30,-30,-30,-40,-50,
        -40,-20,  0,  0,  0,  0,-20,-40,
        -30,  0, 10, 15, 15, 10,  0,-30,
        -30,  5, 15, 20, 20, 15,  5,-30,
        -30,  0, 15, 20, 20, 15,  0,-30,
        -30,  5, 10, 15, 15, 10,  5,-30,
        -40,-20,  0,  5,  5,  0,-20,-40,
        -50,-40,-30,-30,-30,-30,-40,-50
    )

    private val BISHOP_PST = intArrayOf(
        -20,-10,-10,-10,-10,-10,-10,-20,
        -10,  0,  0,  0,  0,  0,  0,-10,
        -10,  0,  5, 10, 10,  5,  0,-10,
        -10,  5,  5, 10, 10,  5,  5,-10,
        -10,  0, 10, 10, 10, 10,  0,-10,
        -10, 10, 10, 10, 10, 10, 10,-10,
        -10,  5,  0,  0,  0,  0,  5,-10,
        -20,-10,-10,-10,-10,-10,-10,-20
    )

    fun initialState(): ChessState {
        val b = arrayOfNulls<ChessPiece>(64)
        val backRank = listOf(
            ChessPieceType.ROOK, ChessPieceType.KNIGHT, ChessPieceType.BISHOP, ChessPieceType.QUEEN,
            ChessPieceType.KING, ChessPieceType.BISHOP, ChessPieceType.KNIGHT, ChessPieceType.ROOK
        )
        for (c in 0..7) {
            b[c] = ChessPiece(ChessColor.BLACK, backRank[c])
            b[8 + c] = ChessPiece(ChessColor.BLACK, ChessPieceType.PAWN)
            b[48 + c] = ChessPiece(ChessColor.WHITE, ChessPieceType.PAWN)
            b[56 + c] = ChessPiece(ChessColor.WHITE, backRank[c])
        }
        return ChessState(board = b.toList())
    }

    fun sqToAlg(sq: Int): String {
        val file = 'a' + (sq % 8)
        val rank = 8 - (sq / 8)
        return "$file$rank"
    }

    fun algToSq(alg: String): Int {
        if (alg.length != 2) return -1
        val file = alg[0].lowercaseChar() - 'a'
        val rank = alg[1] - '1'
        if (file !in 0..7 || rank !in 0..7) return -1
        return (7 - rank) * 8 + file
    }

    fun findKingSquare(board: List<ChessPiece?>, color: ChessColor): Int {
        for (i in 0..63) {
            val p = board[i]
            if (p != null && p.color == color && p.type == ChessPieceType.KING) return i
        }
        return -1
    }

    fun isSquareAttacked(board: List<ChessPiece?>, sq: Int, byColor: ChessColor): Boolean {
        val r = sq / 8
        val c = sq % 8

        // Pawn attacks
        val pawnSrcRow = if (byColor == ChessColor.WHITE) r + 1 else r - 1
        if (pawnSrcRow in 0..7) {
            if (c > 0) {
                val p = board[pawnSrcRow * 8 + c - 1]
                if (p != null && p.color == byColor && p.type == ChessPieceType.PAWN) return true
            }
            if (c < 7) {
                val p = board[pawnSrcRow * 8 + c + 1]
                if (p != null && p.color == byColor && p.type == ChessPieceType.PAWN) return true
            }
        }

        // Knight attacks
        val kOffsets = arrayOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
        for ((dr, dc) in kOffsets) {
            val nr = r + dr
            val nc = c + dc
            if (nr in 0..7 && nc in 0..7) {
                val p = board[nr * 8 + nc]
                if (p != null && p.color == byColor && p.type == ChessPieceType.KNIGHT) return true
            }
        }

        // King adjacency
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = r + dr
                val nc = c + dc
                if (nr in 0..7 && nc in 0..7) {
                    val p = board[nr * 8 + nc]
                    if (p != null && p.color == byColor && p.type == ChessPieceType.KING) return true
                }
            }
        }

        // Rook / Queen orthogonal rays
        val ortho = arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
        for ((dr, dc) in ortho) {
            var nr = r + dr
            var nc = c + dc
            while (nr in 0..7 && nc in 0..7) {
                val p = board[nr * 8 + nc]
                if (p != null) {
                    if (p.color == byColor && (p.type == ChessPieceType.ROOK || p.type == ChessPieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                nr += dr
                nc += dc
            }
        }

        // Bishop / Queen diagonal rays
        val diag = arrayOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
        for ((dr, dc) in diag) {
            var nr = r + dr
            var nc = c + dc
            while (nr in 0..7 && nc in 0..7) {
                val p = board[nr * 8 + nc]
                if (p != null) {
                    if (p.color == byColor && (p.type == ChessPieceType.BISHOP || p.type == ChessPieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                nr += dr
                nc += dc
            }
        }
        return false
    }

    fun isInCheck(board: List<ChessPiece?>, color: ChessColor): Boolean {
        val kSq = findKingSquare(board, color)
        if (kSq < 0) return false
        return isSquareAttacked(board, kSq, color.opposite())
    }

    fun legalMovesForSquare(state: ChessState, sq: Int): List<ChessMove> {
        val piece = state.board.getOrNull(sq) ?: return emptyList()
        if (piece.color != state.turn) return emptyList()
        return pseudoMovesForSquare(state, sq, piece).filter { mv ->
            val next = applyMoveUnchecked(state, mv)
            !isInCheck(next.board, piece.color)
        }
    }

    fun allLegalMoves(state: ChessState): List<ChessMove> {
        val out = ArrayList<ChessMove>(36)
        for (sq in 0..63) {
            val p = state.board[sq]
            if (p != null && p.color == state.turn) {
                out.addAll(legalMovesForSquare(state, sq))
            }
        }
        return out
    }

    fun gameStatus(state: ChessState): ChessStatus {
        val moves = allLegalMoves(state)
        val inCheck = isInCheck(state.board, state.turn)
        if (moves.isEmpty()) {
            return if (inCheck) ChessStatus.CHECKMATE else ChessStatus.STALEMATE
        }
        if (isInsufficientMaterial(state.board)) {
            return ChessStatus.DRAW_MATERIAL
        }
        return if (inCheck) ChessStatus.CHECK else ChessStatus.IN_PROGRESS
    }

    private fun isInsufficientMaterial(board: List<ChessPiece?>): Boolean {
        var minors = 0
        for (p in board) {
            if (p == null || p.type == ChessPieceType.KING) continue
            if (p.type == ChessPieceType.PAWN || p.type == ChessPieceType.ROOK || p.type == ChessPieceType.QUEEN) {
                return false
            }
            minors++
            if (minors > 1) return false
        }
        return true
    }

    fun applyLegalMove(state: ChessState, from: Int, to: Int): ChessState? {
        val match = legalMovesForSquare(state, from).firstOrNull { it.to == to } ?: return null
        return applyMoveUnchecked(state, match)
    }

    fun applyUciMove(state: ChessState, uci: String): ChessState? {
        val clean = uci.trim()
        if (clean.length < 4) return null
        val from = algToSq(clean.substring(0, 2))
        val to = algToSq(clean.substring(2, 4))
        if (from < 0 || to < 0) return null
        return applyLegalMove(state, from, to)
    }

    private fun pseudoMovesForSquare(state: ChessState, sq: Int, piece: ChessPiece): List<ChessMove> {
        val out = ArrayList<ChessMove>(16)
        val board = state.board
        val r = sq / 8
        val c = sq % 8
        val color = piece.color
        val enemy = color.opposite()

        when (piece.type) {
            ChessPieceType.PAWN -> {
                val dir = if (color == ChessColor.WHITE) -1 else 1
                val startRow = if (color == ChessColor.WHITE) 6 else 1
                val promoRow = if (color == ChessColor.WHITE) 0 else 7
                val nr = r + dir
                if (nr in 0..7) {
                    val fwd = nr * 8 + c
                    if (board[fwd] == null) {
                        val promo = if (nr == promoRow) ChessPieceType.QUEEN else null
                        out.add(ChessMove(sq, fwd, promotion = promo))
                        if (r == startRow) {
                            val dbl = (r + dir * 2) * 8 + c
                            if (board[dbl] == null) {
                                out.add(ChessMove(sq, dbl))
                            }
                        }
                    }
                    for (dc in intArrayOf(-1, 1)) {
                        val nc = c + dc
                        if (nc in 0..7) {
                            val capSq = nr * 8 + nc
                            val target = board[capSq]
                            if (target != null && target.color == enemy) {
                                val promo = if (nr == promoRow) ChessPieceType.QUEEN else null
                                out.add(ChessMove(sq, capSq, promotion = promo))
                            } else if (capSq == state.enPassantSquare) {
                                out.add(ChessMove(sq, capSq, isEnPassant = true))
                            }
                        }
                    }
                }
            }
            ChessPieceType.KNIGHT -> {
                val offs = arrayOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
                for ((dr, dc) in offs) {
                    val nr = r + dr
                    val nc = c + dc
                    if (nr in 0..7 && nc in 0..7) {
                        val target = board[nr * 8 + nc]
                        if (target == null || target.color == enemy) {
                            out.add(ChessMove(sq, nr * 8 + nc))
                        }
                    }
                }
            }
            ChessPieceType.BISHOP, ChessPieceType.ROOK, ChessPieceType.QUEEN -> {
                val dirs = ArrayList<Pair<Int, Int>>(8)
                if (piece.type != ChessPieceType.BISHOP) {
                    dirs.add(-1 to 0); dirs.add(1 to 0); dirs.add(0 to -1); dirs.add(0 to 1)
                }
                if (piece.type != ChessPieceType.ROOK) {
                    dirs.add(-1 to -1); dirs.add(-1 to 1); dirs.add(1 to -1); dirs.add(1 to 1)
                }
                for ((dr, dc) in dirs) {
                    var nr = r + dr
                    var nc = c + dc
                    while (nr in 0..7 && nc in 0..7) {
                        val idx = nr * 8 + nc
                        val target = board[idx]
                        if (target == null) {
                            out.add(ChessMove(sq, idx))
                        } else {
                            if (target.color == enemy) out.add(ChessMove(sq, idx))
                            break
                        }
                        nr += dr
                        nc += dc
                    }
                }
            }
            ChessPieceType.KING -> {
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr == 0 && dc == 0) continue
                        val nr = r + dr
                        val nc = c + dc
                        if (nr in 0..7 && nc in 0..7) {
                            val idx = nr * 8 + nc
                            val target = board[idx]
                            if (target == null || target.color == enemy) {
                                out.add(ChessMove(sq, idx))
                            }
                        }
                    }
                }
                // Castling
                if (!isSquareAttacked(board, sq, enemy)) {
                    if (color == ChessColor.WHITE && sq == 60) {
                        if ((state.castlingRights and CASTLE_WK) != 0 &&
                            board[61] == null && board[62] == null &&
                            board[63]?.type == ChessPieceType.ROOK && board[63]?.color == ChessColor.WHITE &&
                            !isSquareAttacked(board, 61, enemy) && !isSquareAttacked(board, 62, enemy)
                        ) {
                            out.add(ChessMove(60, 62, isCastle = true))
                        }
                        if ((state.castlingRights and CASTLE_WQ) != 0 &&
                            board[59] == null && board[58] == null && board[57] == null &&
                            board[56]?.type == ChessPieceType.ROOK && board[56]?.color == ChessColor.WHITE &&
                            !isSquareAttacked(board, 59, enemy) && !isSquareAttacked(board, 58, enemy)
                        ) {
                            out.add(ChessMove(60, 58, isCastle = true))
                        }
                    } else if (color == ChessColor.BLACK && sq == 4) {
                        if ((state.castlingRights and CASTLE_BK) != 0 &&
                            board[5] == null && board[6] == null &&
                            board[7]?.type == ChessPieceType.ROOK && board[7]?.color == ChessColor.BLACK &&
                            !isSquareAttacked(board, 5, enemy) && !isSquareAttacked(board, 6, enemy)
                        ) {
                            out.add(ChessMove(4, 6, isCastle = true))
                        }
                        if ((state.castlingRights and CASTLE_BQ) != 0 &&
                            board[3] == null && board[2] == null && board[1] == null &&
                            board[0]?.type == ChessPieceType.ROOK && board[0]?.color == ChessColor.BLACK &&
                            !isSquareAttacked(board, 3, enemy) && !isSquareAttacked(board, 2, enemy)
                        ) {
                            out.add(ChessMove(4, 2, isCastle = true))
                        }
                    }
                }
            }
        }
        return out
    }

    private fun applyMoveUnchecked(state: ChessState, mv: ChessMove): ChessState {
        val nextBoard = state.board.toMutableList()
        val moving = nextBoard[mv.from] ?: return state
        var captured: ChessPiece? = nextBoard[mv.to]

        nextBoard[mv.from] = null
        if (mv.isEnPassant) {
            val capSq = if (moving.color == ChessColor.WHITE) mv.to + 8 else mv.to - 8
            captured = nextBoard[capSq]
            nextBoard[capSq] = null
        }
        nextBoard[mv.to] = if (mv.promotion != null) ChessPiece(moving.color, mv.promotion) else moving

        if (mv.isCastle) {
            when (mv.to) {
                62 -> { nextBoard[61] = nextBoard[63]; nextBoard[63] = null }
                58 -> { nextBoard[59] = nextBoard[56]; nextBoard[56] = null }
                6 -> { nextBoard[5] = nextBoard[7]; nextBoard[7] = null }
                2 -> { nextBoard[3] = nextBoard[0]; nextBoard[0] = null }
            }
        }

        var rights = state.castlingRights
        if (moving.type == ChessPieceType.KING) {
            rights = if (moving.color == ChessColor.WHITE) rights and (CASTLE_WK or CASTLE_WQ).inv()
            else rights and (CASTLE_BK or CASTLE_BQ).inv()
        }
        if (mv.from == 63 || mv.to == 63) rights = rights and CASTLE_WK.inv()
        if (mv.from == 56 || mv.to == 56) rights = rights and CASTLE_WQ.inv()
        if (mv.from == 7 || mv.to == 7) rights = rights and CASTLE_BK.inv()
        if (mv.from == 0 || mv.to == 0) rights = rights and CASTLE_BQ.inv()

        val nextEp = if (moving.type == ChessPieceType.PAWN && abs(mv.to - mv.from) == 16) {
            (mv.from + mv.to) / 2
        } else {
            -1
        }

        val capW = if (captured != null && moving.color == ChessColor.WHITE) state.capturedByWhite + captured else state.capturedByWhite
        val capB = if (captured != null && moving.color == ChessColor.BLACK) state.capturedByBlack + captured else state.capturedByBlack

        val notation = "${moving.type.letter}${sqToAlg(mv.from)}${if (captured != null) "x" else "-"}${sqToAlg(mv.to)}"
        return ChessState(
            board = nextBoard,
            turn = state.turn.opposite(),
            castlingRights = rights,
            enPassantSquare = nextEp,
            lastMove = mv,
            moveHistory = state.moveHistory + notation,
            capturedByWhite = capW,
            capturedByBlack = capB
        )
    }

    /**
     * Fast 2-ply alpha-beta Retro-Bot AI (instant tactical captures + positional awareness).
     */
    fun chooseBestMove(state: ChessState, depth: Int = 2): ChessMove? {
        val moves = allLegalMoves(state)
        if (moves.isEmpty()) return null
        val maximizing = state.turn == ChessColor.WHITE
        val ordered = moves.sortedByDescending { mv ->
            val cap = state.board[mv.to]?.type?.value ?: 0
            cap * 10 + if (mv.promotion != null) 800 else 0
        }
        var bestMove = ordered.first()
        var bestScore = if (maximizing) Int.MIN_VALUE else Int.MAX_VALUE
        var alpha = -1_000_000
        var beta = 1_000_000

        for (mv in ordered) {
            val child = applyMoveUnchecked(state, mv)
            val score = alphaBeta(child, (depth - 1).coerceAtLeast(0), alpha, beta)
            if (maximizing) {
                if (score > bestScore) {
                    bestScore = score
                    bestMove = mv
                }
                if (score > alpha) alpha = score
            } else {
                if (score < bestScore) {
                    bestScore = score
                    bestMove = mv
                }
                if (score < beta) beta = score
            }
        }
        return bestMove
    }

    private fun alphaBeta(state: ChessState, depth: Int, alphaInit: Int, betaInit: Int): Int {
        val moves = allLegalMoves(state)
        if (moves.isEmpty()) {
            return if (isInCheck(state.board, state.turn)) {
                if (state.turn == ChessColor.WHITE) -50_000 - depth else 50_000 + depth
            } else {
                0
            }
        }
        if (depth <= 0) return evaluateBoard(state.board)

        var alpha = alphaInit
        var beta = betaInit
        val maximizing = state.turn == ChessColor.WHITE
        if (maximizing) {
            var v = -1_000_000
            for (mv in moves) {
                v = maxOf(v, alphaBeta(applyMoveUnchecked(state, mv), depth - 1, alpha, beta))
                alpha = maxOf(alpha, v)
                if (beta <= alpha) break
            }
            return v
        } else {
            var v = 1_000_000
            for (mv in moves) {
                v = minOf(v, alphaBeta(applyMoveUnchecked(state, mv), depth - 1, alpha, beta))
                beta = minOf(beta, v)
                if (beta <= alpha) break
            }
            return v
        }
    }

    private fun evaluateBoard(board: List<ChessPiece?>): Int {
        var score = 0
        for (sq in 0..63) {
            val p = board[sq] ?: continue
            val pstIdx = if (p.color == ChessColor.WHITE) sq else (7 - sq / 8) * 8 + (sq % 8)
            val bonus = when (p.type) {
                ChessPieceType.PAWN -> PAWN_PST[pstIdx]
                ChessPieceType.KNIGHT -> KNIGHT_PST[pstIdx]
                ChessPieceType.BISHOP -> BISHOP_PST[pstIdx]
                else -> 0
            }
            val total = p.type.value + bonus
            score += if (p.color == ChessColor.WHITE) total else -total
        }
        return score
    }

    // === LIVE CHAT ROOM MULTIPLAYER PROTOCOL ===
    fun formatNewGameMessage(): String = "$CHESS_PREFIX NEW"
    fun formatMoveMessage(move: ChessMove): String = "$CHESS_PREFIX MOVE ${move.toUci()}"

    fun isChessProtocolMessage(text: String): Boolean =
        text.trim().startsWith(CHESS_PREFIX, ignoreCase = true)

    fun replayFromChatMessages(messages: List<ChatMessage>): RoomChessSnapshot {
        var state = initialState()
        var whiteId: String? = null
        var whiteHandle: String? = null
        var blackId: String? = null
        var blackHandle: String? = null
        var active = false

        for (msg in messages) {
            val trimmed = msg.text.trim()
            if (!trimmed.startsWith(CHESS_PREFIX, ignoreCase = true)) continue
            val parts = trimmed.substring(CHESS_PREFIX.length).trim().split(Regex("\\s+"))
            val cmd = parts.firstOrNull()?.uppercase() ?: continue
            when (cmd) {
                "NEW" -> {
                    state = initialState()
                    whiteId = msg.senderId
                    whiteHandle = msg.senderHandle
                    blackId = null
                    blackHandle = null
                    active = true
                }
                "MOVE" -> {
                    val uci = parts.getOrNull(1) ?: continue
                    val applied = applyUciMove(state, uci) ?: continue
                    if (!active) active = true
                    if (state.turn == ChessColor.WHITE && whiteId == null) {
                        whiteId = msg.senderId
                        whiteHandle = msg.senderHandle
                    } else if (state.turn == ChessColor.BLACK && blackId == null) {
                        blackId = msg.senderId
                        blackHandle = msg.senderHandle
                    }
                    state = applied
                }
            }
        }
        return RoomChessSnapshot(
            state = state,
            whitePlayerId = whiteId,
            whiteHandle = whiteHandle,
            blackPlayerId = blackId,
            blackHandle = blackHandle,
            hasActiveRoomGame = active
        )
    }
}
