package com.pmi.fatture

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.navigation.compose.rememberNavController
import com.pmi.fatture.navigation.NavGraph
import com.pmi.fatture.ui.theme.FattureTheme

class MainActivity : ComponentActivity() {

    private val app: FattureApp get() = application as FattureApp

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            FattureTheme {
                val nav = rememberNavController()
                NavGraph(app = app, nav = nav)
            }
        }
    }
}
