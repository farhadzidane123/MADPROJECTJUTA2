package com.dailyplannerum

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dailyplannerum.ui.navigation.DailyPlannerApp
import com.dailyplannerum.ui.theme.DailyPlannerUMTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DailyPlannerUMTheme {
                DailyPlannerApp()
            }
        }
    }
}