package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import com.example.data.ReelRepository
import com.example.ui.screens.GuardOnboarding
import com.example.ui.screens.GuardScaffold
import com.example.ui.theme.GuardTheme

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        if (ReelGuardApplication.isInitialized()) ReelGuardApplication.instance.repository.stopSession()
    }

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        val repo=(application as ReelGuardApplication).repository
        val prefs=getSharedPreferences(ReelRepository.PREFS_NAME,Context.MODE_PRIVATE)
        setContent {
            val appearance by repo.appearance.collectAsState()
            GuardTheme(appearance) {
                var complete by remember { mutableStateOf(prefs.getBoolean("onboarding_complete",false)) }
                if (complete) GuardScaffold(repo)
                else GuardOnboarding(repo) {
                    prefs.edit().putBoolean("onboarding_complete",true).apply()
                    complete=true
                }
            }
        }
    }
}
