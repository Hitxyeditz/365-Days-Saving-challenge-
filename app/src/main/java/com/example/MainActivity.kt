package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.MoneyChallengeApp
import com.example.ui.theme.MoneyChallengeTheme
import com.example.ui.viewmodel.ChallengeViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val app = application as ChallengeApp
        setContent {
            MoneyChallengeTheme {
                val viewModel: ChallengeViewModel = viewModel(
                    factory = ChallengeViewModel.Factory(app, app.container)
                )
                MoneyChallengeApp(viewModel = viewModel)
            }
        }
    }
}
