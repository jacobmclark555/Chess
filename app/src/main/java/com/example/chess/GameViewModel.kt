package com.example.chess.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.engine.ChessEngineService
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class GameViewModel : ViewModel() {

    private var board = Board()
    private val moves = mutableListOf<Move>()

    var isVsComputerEnabled by mutableStateOf(false)
        private set

    private val _uiState = MutableStateFlow(buildState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val engineService = ChessEngineService()


    fun toggleVsComputer() {
        isVsComputerEnabled = !isVsComputerEnabled
        // Start a fresh game when toggling modes
        board = Board()
        moves.clear()
        publish()

        // If toggled ON and it's Black's turn (e.g. if AI plays white/black rules apply), trigger engine
        if (isVsComputerEnabled && board.sideToMove == Side.BLACK && !board.isGameOver) {
            triggerEngineMove()
        }
    }

    // Checks if move is valid using chesslib
    fun onSquareTapped(square: Square) {
        val state = _uiState.value
        if (state.isGameOver || state.pendingPromotion != null) return

        val selected = state.selected
        if (selected == null) {
            if (isOwnPiece(square)) publish(selected = square)
            return
        }

        val candidates = board.legalMoves().filter { it.from == selected && it.to == square }
        when {
            candidates.isEmpty() ->
                publish(selected = if (square != selected && isOwnPiece(square)) square else null)

            // Pawn reaching the last rank: ask which piece to promote to.
            candidates.any { it.promotion != Piece.NONE } ->
                publish(pending = PendingPromotion(selected, square))

            else -> play(candidates.first())
        }
    }

    fun onPromotionChosen(type: PieceType) {
        val pending = _uiState.value.pendingPromotion ?: return
        val piece = Piece.make(board.sideToMove, type)
        val move = board.legalMoves().firstOrNull {
            it.from == pending.from && it.to == pending.to && it.promotion == piece
        }
        if (move != null) play(move) else publish()
    }

    fun onPromotionCancelled() = publish()

    fun undo() {
        if (moves.isEmpty()) return
        board.undoMove()
        moves.removeAt(moves.lastIndex)
        publish()
    }

    fun newGame() {
        board = Board()
        moves.clear()
        publish()
    }

    // Main game internals

    private fun play(move: Move) {
        board.doMove(move)
        moves.add(move)
        publish()

        // After a valid player move, if AI mode is enabled and it's Black's turn, trigger engine
        if (isVsComputerEnabled && board.sideToMove == Side.BLACK && !board.isGameOver) {
            triggerEngineMove()
        }
    }

    private fun triggerEngineMove() {
        viewModelScope.launch {
            // Compute the best move asynchronously on a background thread
            val bestMove = engineService.computeBestMove(board, depth = 3)
            if (bestMove != null && !board.isGameOver) {
                board.doMove(bestMove)
                moves.add(bestMove)
                publish()
            }
        }
    }

    private fun isOwnPiece(square: Square): Boolean {
        val piece = board.getPiece(square)
        return piece != Piece.NONE && piece.pieceSide == board.sideToMove
    }

    private fun publish(selected: Square? = null, pending: PendingPromotion? = null) {
        _uiState.value = buildState(selected, pending)
    }

    private fun buildState(
        selected: Square? = null,
        pending: PendingPromotion? = null,
    ): GameUiState {
        val side = board.sideToMove

        val status = when {
            board.isMated() -> GameStatus.CHECKMATE
            board.isStaleMate() -> GameStatus.STALEMATE
            board.isDraw() -> GameStatus.DRAW
            board.isKingAttacked() -> GameStatus.CHECK
            else -> GameStatus.IN_PROGRESS
        }

        val pieces = Square.values()
            .filter { it != Square.NONE }
            .mapNotNull { sq ->
                val piece = board.getPiece(sq)
                if (piece == Piece.NONE) null else sq to piece
            }
            .toMap()

        val targets = if (selected != null) {
            board.legalMoves().filter { it.from == selected }.map { it.to }.toSet()
        } else {
            emptySet()
        }

        val kingInCheck = if (status == GameStatus.CHECK || status == GameStatus.CHECKMATE) {
            board.getKingSquare(side)
        } else {
            null
        }

        return GameUiState(
            pieces = pieces,
            sideToMove = side,
            selected = selected,
            legalTargets = targets,
            lastMove = moves.lastOrNull()?.let { it.from to it.to },
            checkedKing = kingInCheck,
            status = status,
            moveHistory = moves.map { it.toString() }, // coordinate notation, e.g. "e2e4"
            pendingPromotion = pending,
            canUndo = moves.isNotEmpty(),
            isVsComputerEnabled = isVsComputerEnabled,
        )
    }
}

val Board.isGameOver: Boolean
    get() = isMated() || isStaleMate() || isDraw()