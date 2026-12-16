package com.gradus.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.view.WindowCompat
import com.gradus.app.ui.theme.GradusTheme
import com.gradus.app.presentation.GradusApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val repository = (application as GradusApplication).repository
            val profile by repository.profile.collectAsStateWithLifecycle(initialValue = null)
            val darkTheme = profile?.darkTheme ?: true
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            GradusTheme(darkTheme = darkTheme) {
                val startDestination = if (intent.getBooleanExtra(EXTRA_OPEN_INSIGHTS, false)) "insights" else "home"
                GradusApp(repository, startDestination)
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_INSIGHTS = "com.gradus.app.OPEN_INSIGHTS"
    }
}
