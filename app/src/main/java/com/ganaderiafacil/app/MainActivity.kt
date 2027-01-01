package com.ganaderiafacil.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ganaderiafacil.app.ui.navigation.GanaderiaNavHost
import com.ganaderiafacil.app.ui.theme.GanaderiaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = (application as GanaderiaApp).container.repository

        setContent {
            val handsBusyMode by repository.handsBusyMode.collectAsStateWithLifecycle(initialValue = false)
            GanaderiaTheme(handsBusyMode = handsBusyMode) {
                GanaderiaNavHost(repository = repository)
            }
        }
    }
}
