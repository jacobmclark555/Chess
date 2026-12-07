package com.example.chess

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.chess.ui.GameStateView
import com.example.chess.ui.theme.ChessTheme
import com.github.bhlangonijr.chesslib.*;

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ChessTheme { // keep whatever your theme is named
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    GameStateView(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}
