package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.activity.viewModels
import com.example.ui.GameApp
import com.example.ui.GameViewModel
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
  private val gameViewModel: GameViewModel by viewModels()

  override fun onResume() {
    super.onResume()
    gameViewModel.setForeground(true)
  }

  override fun onPause() {
    gameViewModel.setForeground(false)
    super.onPause()
  }
  override fun getAttributionTag(): String? {
    return "default"
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      MyApplicationTheme {
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
          GameApp(
            viewModel = gameViewModel,
            modifier = Modifier.padding(innerPadding)
          )
        }
      }
    }
  }
}
