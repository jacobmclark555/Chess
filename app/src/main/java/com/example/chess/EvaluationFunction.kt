package com.example.chess.domain

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square

// Piece-square tables from Tomasz Michniewski's "Simplified Evaluation Function".
// Each table is written from WHITE's point of view (index 0 = a8, index 63 = h1).
// Black reads the same table mirrored vertically. Values are centipawns.

private val PAWN = intArrayOf(
    0,  0,  0,  0,  0,  0,  0,  0,
    50, 50, 50, 50, 50, 50, 50, 50,
    10, 10, 20, 30, 30, 20, 10, 10,
    5,  5, 10, 25, 25, 10,  5,  5,
    0,  0,  0, 20, 20,  0,  0,  0,
    5, -5,-10,  0,  0,-10, -5,  5,
    5, 10, 10,-20,-20, 10, 10,  5,
    0,  0,  0,  0,  0,  0,  0,  0,
)

private val KNIGHT = intArrayOf(
    -50,-40,-30,-30,-30,-30,-40,-50,
    -40,-20,  0,  0,  0,  0,-20,-40,
    -30,  0, 10, 15, 15, 10,  0,-30,
    -30,  5, 15, 20, 20, 15,  5,-30,
    -30,  0, 15, 20, 20, 15,  0,-30,
    -30,  5, 10, 15, 15, 10,  5,-30,
    -40,-20,  0,  5,  5,  0,-20,-40,
    -50,-40,-30,-30,-30,-30,-40,-50,
)

private val BISHOP = intArrayOf(
    -20,-10,-10,-10,-10,-10,-10,-20,
    -10,  0,  0,  0,  0,  0,  0,-10,
    -10,  0,  5, 10, 10,  5,  0,-10,
    -10,  5,  5, 10, 10,  5,  5,-10,
    -10,  0, 10, 10, 10, 10,  0,-10,
    -10, 10, 10, 10, 10, 10, 10,-10,
    -10,  5,  0,  0,  0,  0,  5,-10,
    -20,-10,-10,-10,-10,-10,-10,-20,
)

private val ROOK = intArrayOf(
    0,  0,  0,  0,  0,  0,  0,  0,
    5, 10, 10, 10, 10, 10, 10,  5,
    -5,  0,  0,  0,  0,  0,  0, -5,
    -5,  0,  0,  0,  0,  0,  0, -5,
    -5,  0,  0,  0,  0,  0,  0, -5,
    -5,  0,  0,  0,  0,  0,  0, -5,
    -5,  0,  0,  0,  0,  0,  0, -5,
    0,  0,  0,  5,  5,  0,  0,  0,
)

private val QUEEN = intArrayOf(
    -20,-10,-10, -5, -5,-10,-10,-20,
    -10,  0,  0,  0,  0,  0,  0,-10,
    -10,  0,  5,  5,  5,  5,  0,-10,
    -5,  0,  5,  5,  5,  5,  0, -5,
    0,  0,  5,  5,  5,  5,  0, -5,
    -10,  5,  5,  5,  5,  5,  0,-10,
    -10,  0,  5,  0,  0,  0,  0,-10,
    -20,-10,-10, -5, -5,-10,-10,-20,
)

private val KING_MIDDLEGAME = intArrayOf(
    -30,-40,-40,-50,-50,-40,-40,-30,
    -30,-40,-40,-50,-50,-40,-40,-30,
    -30,-40,-40,-50,-50,-40,-40,-30,
    -30,-40,-40,-50,-50,-40,-40,-30,
    -20,-30,-30,-40,-40,-30,-30,-20,
    -10,-20,-20,-20,-20,-20,-20,-10,
    20, 20,  0,  0,  0,  0, 20, 20,
    20, 30, 10,  0,  0, 10, 30, 20,
)

private val KING_ENDGAME = intArrayOf(
    -50,-40,-30,-20,-20,-30,-40,-50,
    -30,-20,-10,  0,  0,-10,-20,-30,
    -30,-10, 20, 30, 30, 20,-10,-30,
    -30,-10, 30, 40, 40, 30,-10,-30,
    -30,-10, 30, 40, 40, 30,-10,-30,
    -30,-10, 20, 30, 30, 20,-10,-30,
    -30,-30,  0,  0,  0,  0,-30,-30,
    -50,-30,-30,-30,-30,-30,-30,-50,
)

private val BOARD_SQUARES = Square.values().filter { it != Square.NONE }

/** Base material value in centipawns. */
fun materialValue(type: PieceType): Int = when (type) {
    PieceType.PAWN -> 100
    PieceType.KNIGHT -> 320
    PieceType.BISHOP -> 330
    PieceType.ROOK -> 500
    PieceType.QUEEN -> 900
    PieceType.KING -> 20_000
    else -> 0
}

private fun positionalValue(type: PieceType, side: Side, square: Square, endgame: Boolean): Int {
    val table = when (type) {
        PieceType.PAWN -> PAWN
        PieceType.KNIGHT -> KNIGHT
        PieceType.BISHOP -> BISHOP
        PieceType.ROOK -> ROOK
        PieceType.QUEEN -> QUEEN
        PieceType.KING -> if (endgame) KING_ENDGAME else KING_MIDDLEGAME
        else -> return 0
    }
    val rank = square.rank.ordinal // 0 = rank 1
    val file = square.file.ordinal // 0 = file a
    val row = if (side == Side.WHITE) 7 - rank else rank // mirror for Black
    return table[row * 8 + file]
}

/** Score in centipawns from White's point of view (positive = White is better). */
fun evaluate(board: Board): Int {
    val endgame = isEndgame(board)

    var score = 0
    for (square in BOARD_SQUARES) {
        val piece = board.getPiece(square)
        if (piece == Piece.NONE) continue

        val type = piece.pieceType
        val side = piece.pieceSide
        val value = materialValue(type) + positionalValue(type, side, square, endgame)
        score += if (side == Side.WHITE) value else -value
    }
    return score
}

/** Score from the point of view of the side to move (what negamax expects). */
fun evaluateForSideToMove(board: Board): Int {
    val score = evaluate(board)
    return if (board.sideToMove == Side.WHITE) score else -score
}

/** Endgame if no queens, or every side with a queen has no rooks and at most one minor piece. */
private fun isEndgame(board: Board): Boolean {
    var whiteQueens = 0; var blackQueens = 0
    var whiteRooks = 0; var blackRooks = 0
    var whiteMinors = 0; var blackMinors = 0

    for (square in BOARD_SQUARES) {
        val piece = board.getPiece(square)
        if (piece == Piece.NONE) continue
        val white = piece.pieceSide == Side.WHITE
        when (piece.pieceType) {
            PieceType.QUEEN -> if (white) whiteQueens++ else blackQueens++
            PieceType.ROOK -> if (white) whiteRooks++ else blackRooks++
            PieceType.BISHOP, PieceType.KNIGHT -> if (white) whiteMinors++ else blackMinors++
            else -> Unit
        }
    }

    if (whiteQueens == 0 && blackQueens == 0) return true
    val whiteQuiet = whiteQueens == 0 || (whiteRooks == 0 && whiteMinors <= 1)
    val blackQuiet = blackQueens == 0 || (blackRooks == 0 && blackMinors <= 1)
    return whiteQuiet && blackQuiet
}