package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.SeismicViewModel
import com.example.ui.TarakanQuakeApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before setContent or ViewModel initialization
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val viewModel: SeismicViewModel = viewModel()
            TarakanQuakeApp(viewModel = viewModel)
        }
    }
}
