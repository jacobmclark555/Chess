package com.example.chess.ui

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.chess.R
import com.example.chess.viewmodel.GameStatus
import com.example.chess.viewmodel.GameUiState
import com.example.chess.viewmodel.GameViewModel
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import java.util.Locale

@Composable
fun GameStateView(
    modifier: Modifier = Modifier,
    viewModel: GameViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    GameStateContent(
        state = state,
        onSquareTap = viewModel::onSquareTapped,
        onUndo = viewModel::undo,
        onNewGame = viewModel::newGame,
        onPromotionChosen = viewModel::onPromotionChosen,
        onPromotionCancel = viewModel::onPromotionCancelled,
        onToggleVsComputer = viewModel::toggleVsComputer,
        modifier = modifier,
    )
}

/** Helper function taking Context to update configuration and recreate the Activity */
fun setLocale(context: Context, languageCode: String) {
    val locale = Locale(languageCode)
    Locale.setDefault(locale)

    val resources: Resources = context.resources
    val config: Configuration = resources.configuration
    config.setLocale(locale)
    resources.updateConfiguration(config, resources.displayMetrics)

    // Persist the choice so it survives app restarts
    val prefs: SharedPreferences = context.getSharedPreferences("GamePrefs", Context.MODE_PRIVATE)
    prefs.edit().putString("Selected_Language", languageCode).apply()

    // Recreate the activity to apply the new strings across all views
    if (context is Activity) {
        context.recreate()
    }
}

@Composable
fun GameStateContent(
    state: GameUiState,
    onSquareTap: (Square) -> Unit,
    onUndo: () -> Unit,
    onNewGame: () -> Unit,
    onPromotionChosen: (PieceType) -> Unit,
    onPromotionCancel: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleVsComputer: () -> Unit,
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        StatusBanner(state)
        ChessBoard(state = state, onSquareTap = onSquareTap)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onUndo, enabled = state.canUndo) {
                Text(stringResource(R.string.undo))
            }
            Button(onClick = onNewGame) {
                Text(stringResource(R.string.new_game))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val currentLang = Locale.getDefault().language
                val newLang = if (currentLang == "de") "en" else "de"
                setLocale(context, newLang)
            }) {
                Text(if (Locale.getDefault().language == "de") "EN" else "DE")
            }
            Button(onClick = onToggleVsComputer) {
                Text(stringResource(if (state.isVsComputerEnabled) R.string.play_player else R.string.play_computer))
            }
        }

        MoveHistory(
            history = state.moveHistory,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
    }

    if (state.pendingPromotion != null) {
        PromotionDialog(
            side = state.sideToMove,
            onChosen = onPromotionChosen,
            onCancel = onPromotionCancel,
        )
    }
}

@Composable
private fun StatusBanner(state: GameUiState) {
    val mover = if (state.sideToMove == Side.WHITE) stringResource(R.string.white) else stringResource(R.string.black)
    val winner = if (state.sideToMove == Side.WHITE) stringResource(R.string.black) else stringResource(R.string.white)

    val text = when (state.status) {
        GameStatus.IN_PROGRESS -> stringResource(R.string.to_move, mover)
        GameStatus.CHECK -> stringResource(R.string.in_check, mover)
        GameStatus.CHECKMATE -> stringResource(R.string.checkmate, winner)
        GameStatus.STALEMATE -> stringResource(R.string.stalemate)
        GameStatus.DRAW -> stringResource(R.string.draw)
    }
    val color = when (state.status) {
        GameStatus.CHECK, GameStatus.CHECKMATE -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Text(text = text, style = MaterialTheme.typography.titleMedium, color = color)
}

@Composable
private fun ChessBoard(
    state: GameUiState,
    onSquareTap: (Square) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f),
    ) {
        val squareSize = maxWidth / 8
        val glyphSize = (squareSize.value * 0.72f).sp

        Column {
            for (rank in 7 downTo 0) {
                Row {
                    for (file in 0..7) {
                        val square = Square.squareAt(rank * 8 + file)
                        BoardSquare(
                            piece = state.pieces[square],
                            isLight = (rank + file) % 2 == 1,
                            isSelected = square == state.selected,
                            isLastMove = state.lastMove?.let { square == it.first || square == it.second } == true,
                            isCheck = square == state.checkedKing,
                            isTarget = square in state.legalTargets,
                            size = squareSize,
                            glyphSize = glyphSize,
                            onClick = { onSquareTap(square) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardSquare(
    piece: Piece?,
    isLight: Boolean,
    isSelected: Boolean,
    isLastMove: Boolean,
    isCheck: Boolean,
    isTarget: Boolean,
    size: Dp,
    glyphSize: androidx.compose.ui.unit.TextUnit,
    onClick: () -> Unit,
) {
    val background = when {
        isCheck -> Color(0xFFE57373)
        isSelected -> Color(0xFFF6F669)
        isLastMove -> if (isLight) Color(0xFFCDD26A) else Color(0xFFAAA23A)
        isLight -> Color(0xFFF0D9B5)
        else -> Color(0xFFB58863)
    }

    Box(
        modifier = Modifier
            .size(size)
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (piece != null) {
            val isWhite = piece.pieceSide == Side.WHITE
            Text(
                text = piece.glyph(),
                fontSize = glyphSize,
                color = if (isWhite) Color.White else Color.Black,
                style = TextStyle(
                    shadow = Shadow(
                        color = if (isWhite) Color.Black else Color.Transparent,
                        offset = Offset.Zero,
                        blurRadius = 6f,
                    ),
                ),
            )
        }

        if (isTarget) {
            if (piece == null) {
                Box(
                    Modifier
                        .size(size * 0.3f)
                        .clip(CircleShape)
                        .background(Color(0x66000000)),
                )
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .border(3.dp, Color(0x66000000), CircleShape),
                )
            }
        }
    }
}

@Composable
private fun MoveHistory(history: List<String>, modifier: Modifier = Modifier) {
    val rows = history.chunked(2)
    val listState = rememberLazyListState()

    LaunchedEffect(rows.size) {
        if (rows.isNotEmpty()) listState.animateScrollToItem(rows.lastIndex)
    }

    LazyColumn(state = listState, modifier = modifier) {
        itemsIndexed(rows) { index, pair ->
            Text(
                text = "${index + 1}.  ${pair.joinToString("    ")}",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun PromotionDialog(
    side: Side,
    onChosen: (PieceType) -> Unit,
    onCancel: () -> Unit,
) {
    val options = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.promote_pawn)) },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { type ->
                    TextButton(onClick = { onChosen(type) }) {
                        Text(Piece.make(side, type).glyph(), fontSize = 32.sp)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}

// ---- Helpers ----------------------------------------------------------------

private fun Piece.glyph(): String = when (pieceType) {
    PieceType.KING -> "\u265A\uFE0E"
    PieceType.QUEEN -> "\u265B\uFE0E"
    PieceType.ROOK -> "\u265C\uFE0E"
    PieceType.BISHOP -> "\u265D\uFE0E"
    PieceType.KNIGHT -> "\u265E\uFE0E"
    PieceType.PAWN -> "\u265F\uFE0E"
    else -> ""
}

@Preview(showBackground = true)
@Composable
private fun GameStateViewPreview() {
    MaterialTheme {
        GameStateContent(
            state = GameViewModel().uiState.value,
            onSquareTap = {},
            onUndo = {},
            onNewGame = {},
            onPromotionChosen = {},
            onPromotionCancel = {},
            onToggleVsComputer = {},
        )
    }
}