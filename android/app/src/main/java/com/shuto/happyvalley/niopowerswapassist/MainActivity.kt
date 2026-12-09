package com.shuto.happyvalley.niopowerswapassist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.shuto.happyvalley.niopowerswapassist.feature.navigation.NioAssistRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val appContainer = (application as NioAssistApplication).container
        setContent {
            NioAssistRoot(container = appContainer)
        }
    }
}
