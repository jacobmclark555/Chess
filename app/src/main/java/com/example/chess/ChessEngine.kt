package com.example.chess.engine

import com.example.chess.domain.evaluateForSideToMove
import com.example.chess.domain.materialValue
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.move.Move

/**
 * Negamax search with alpha-beta pruning.
 *
 * All scores are from the point of view of the side to move, so there is no
 * "color" multiplier: whatever is good for the mover is positive.
 *
 * NOTE: this mutates the board it is given (doMove/undoMove). Always pass a COPY,
 * never the board the UI is reading from.
 */
object ChessEngine {

    private const val INF = 1_000_000
    private const val MATE = 100_000

    fun findBestMove(board: Board, depth: Int): Move? {
        val moves = ordered(board, board.legalMoves())
        if (moves.isEmpty()) return null

        var bestMove: Move? = null
        var alpha = -INF

        for (move in moves) {
            board.doMove(move)
            val score = -negamax(board, depth - 1, -INF, -alpha)
            board.undoMove()

            if (bestMove == null || score > alpha) {
                alpha = score
                bestMove = move
            }
        }
        return bestMove
    }

    private fun negamax(board: Board, depth: Int, alpha: Int, beta: Int): Int {
        if (board.isDraw()) return 0

        val moves = board.legalMoves()
        if (moves.isEmpty()) {
            // Checkmate (mover is mated) or stalemate. Adding depth makes faster mates score worse
            // for the side being mated, so the engine prefers the quickest mate.
            return if (board.isKingAttacked()) -(MATE + depth) else 0
        }

        if (depth <= 0) return evaluateForSideToMove(board)

        var currentAlpha = alpha
        var best = -INF

        for (move in ordered(board, moves)) {
            board.doMove(move)
            val score = -negamax(board, depth - 1, -beta, -currentAlpha)
            board.undoMove()

            if (score > best) best = score
            if (best > currentAlpha) currentAlpha = best
            if (currentAlpha >= beta) break // beta cutoff
        }
        return best
    }

    /** Try captures and promotions first (most valuable victim, least valuable attacker). */
    private fun ordered(board: Board, moves: List<Move>): List<Move> =
        moves.sortedByDescending { move ->
            var score = 0
            val victim = board.getPiece(move.to)
            if (victim != Piece.NONE) {
                val attacker = board.getPiece(move.from)
                score += 10 * materialValue(victim.pieceType) -
                        materialValue(attacker.pieceType) / 10
            }
            if (move.promotion != Piece.NONE) score += 800
            score
        }
}