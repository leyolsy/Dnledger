package com.dnledger.dnledger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as? DNledgerApplication)?.container
            ?: AppContainer(applicationContext)
        setContent {
            DNledgerApp(container)
        }
    }
}
