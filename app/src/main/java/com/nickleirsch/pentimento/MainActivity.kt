package com.nickleirsch.pentimento

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nickleirsch.pentimento.ui.PentimentoNavHost
import com.nickleirsch.pentimento.ui.theme.PentimentoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val repository = (application as PentimentoApp).repository
        setContent {
            PentimentoTheme {
                PentimentoNavHost(repository = repository)
            }
        }
    }
}
