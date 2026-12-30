package com.dailyplannerum

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.dailyplannerum.notifications.LocalAlertScheduler
import com.dailyplannerum.ui.navigation.DailyPlannerApp
import com.dailyplannerum.ui.theme.DailyPlannerUMTheme

class MainActivity : ComponentActivity() {

    private val pendingNotificationTarget = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingNotificationTarget.value = intent?.getStringExtra(LocalAlertScheduler.EXTRA_TARGET_DESTINATION)
        enableEdgeToEdge()
        setContent {
            DailyPlannerUMTheme {
                DailyPlannerApp(
                    notificationTarget = pendingNotificationTarget.value,
                    onNotificationTargetConsumed = { pendingNotificationTarget.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNotificationTarget.value = intent.getStringExtra(LocalAlertScheduler.EXTRA_TARGET_DESTINATION)
    }
}