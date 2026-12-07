package com.example.chess.engine

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.move.Move
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ChessEngineService {

    // Runs move calculations in background threads
    suspend fun computeBestMove(board: Board, depth: Int = 3): Move? {
        return withContext(Dispatchers.Default) {
            ChessEngine.findBestMove(board, depth)
        }
    }
}