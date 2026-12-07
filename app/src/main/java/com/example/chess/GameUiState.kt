package com.example.chess.viewmodel

import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square

enum class GameStatus { IN_PROGRESS, CHECK, CHECKMATE, STALEMATE, DRAW }

// For if a pawn is pending promotion
data class PendingPromotion(val from: Square, val to: Square)

// Immutable UI snapshot for drawing the game state
data class GameUiState(
    val pieces: Map<Square, Piece> = emptyMap(),
    val sideToMove: Side = Side.WHITE,
    val selected: Square? = null,
    val legalTargets: Set<Square> = emptySet(),
    val lastMove: Pair<Square, Square>? = null,
    val checkedKing: Square? = null,
    val status: GameStatus = GameStatus.IN_PROGRESS,
    val moveHistory: List<String> = emptyList(),
    val pendingPromotion: PendingPromotion? = null,
    val canUndo: Boolean = false,
    val isVsComputerEnabled: Boolean = false,
) {
    val isGameOver: Boolean
        get() = status == GameStatus.CHECKMATE ||
                status == GameStatus.STALEMATE ||
                status == GameStatus.DRAW
}