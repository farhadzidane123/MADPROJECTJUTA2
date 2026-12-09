package com.example.umsmartday

import android.os.Bundle
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SmartDay(getSharedPreferences("smartday", Context.MODE_PRIVATE)) }
    }
}

@Composable
fun SmartDay(store: android.content.SharedPreferences) {
    var screen by rememberSaveable { mutableStateOf(if (store.getBoolean("ready", false)) "home" else "welcome") }
    var name by remember { mutableStateOf(store.getString("name", "") ?: "") }
    var faculty by remember { mutableStateOf(store.getString("faculty", "") ?: "") }
    var year by remember { mutableStateOf(store.getString("year", "") ?: "") }
    var dark by remember { mutableStateOf(store.getBoolean("dark", false)) }
    val scheme = if (dark) darkColorScheme(primary = Color(0xFF9DD8B7)) else lightColorScheme(primary = Color(0xFF176B52), background = Color(0xFFF5F8F5), surface = Color(0xFFFFFFFF))
    BackHandler(screen != "home" && screen != "welcome") { screen = when(screen) { "intro" -> "welcome"; "setup" -> "intro"; "notifications" -> "settings"; else -> "home" } }
    MaterialTheme(colorScheme = scheme) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Text("UM SMARTDAY", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                when(screen) {
                    "welcome" -> {
                        Spacer(Modifier.height(72.dp))
                        Text("Plan smarter.\nLive greener.", style = MaterialTheme.typography.displaySmall)
                        Text("Your climate-aware campus companion.", style = MaterialTheme.typography.bodyLarge)
                        InfoCard("A better campus day", "Organise your classes and personalise your daily reminders.")
                        Primary("Get started") { screen = "intro" }
                    }
                    "intro" -> {
                        Text("Make every day count", style = MaterialTheme.typography.headlineMedium)
                        InfoCard("01  Personalise", "Set up your student profile and preferences.")
                        InfoCard("02  Stay organised", "Manage your weekly classes and activities.")
                        InfoCard("03  Stay climate-aware", "Choose the types of weather and hydration reminders you prefer.")
                        Primary("Continue") { screen = "setup" }
                        TextButton(onClick = { screen = "welcome" }) { Text("Back") }
                    }
                    "setup", "edit" -> ProfileForm(screen == "edit", name, faculty, year, onCancel = { screen = if(screen == "edit") "home" else "intro" }) { n, f, y ->
                        name = n; faculty = f; year = y
                        store.edit().putString("name", n).putString("faculty", f).putString("year", y).putBoolean("ready", true).apply()
                        screen = "home"
                    }
                    "home" -> {
                        Text("Hello, $name", style = MaterialTheme.typography.headlineMedium)
                        Text("Your student space")
                        InfoCard("Your profile", "$faculty · Year $year")
                        Primary("Edit profile") { screen = "edit" }
                        OutlinedButton(onClick = { screen = "settings" }, modifier = Modifier.fillMaxWidth()) { Text("Settings") }
                        Primary("Weekly timetable") { screen = "timetable" }
                    }
                    "timetable" -> TimetableScreen(store) { screen = "home" }
                    "settings" -> {
                        Text("Settings", style = MaterialTheme.typography.headlineMedium)
                        InfoCard("Account", name)
                        Primary("Edit profile") { screen = "edit" }
                        PreferenceRow("Dark mode", "Change the appearance of the app", dark) { dark = it; store.edit().putBoolean("dark", it).apply() }
                        OutlinedButton(onClick = { screen = "notifications" }, modifier = Modifier.fillMaxWidth()) { Text("Notification preferences") }
                        TextButton(onClick = { screen = "home" }) { Text("Back to home") }
                    }
                    "notifications" -> {
                        Text("Notification preferences", style = MaterialTheme.typography.headlineMedium)
                        Text("Choose your preferences. Actual alert delivery will be connected by the team.")
                        listOf(Triple("classes", "Class reminders", "Upcoming classes"), Triple("weather", "Weather alerts", "Weather-related changes"), Triple("hydration", "Hydration reminders", "Stay hydrated on campus")).forEach { (key, title, detail) ->
                            var enabled by remember(key) { mutableStateOf(store.getBoolean(key, true)) }
                            PreferenceRow(title, detail, enabled) { enabled = it; store.edit().putBoolean(key, it).apply() }
                        }
                        Primary("Done") { screen = "settings" }
                    }
                }
            }
        }
    }
}

@Composable
fun Primary(label: String, action: () -> Unit) {
    Button(onClick = action, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(label) }
}
@Composable
fun InfoCard(title: String, detail: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
@Composable
fun PreferenceRow(title: String, detail: String, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleMedium); Text(detail, style = MaterialTheme.typography.bodySmall) }
        Switch(checked = enabled, onCheckedChange = change, modifier = Modifier.preferenceLabel(title))
    }
}
@Composable
fun ProfileForm(edit: Boolean, initialName: String, initialFaculty: String, initialYear: String, onCancel: () -> Unit, onSave: (String, String, String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var faculty by rememberSaveable { mutableStateOf(initialFaculty) }
    var year by rememberSaveable { mutableStateOf(initialYear) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val validYear = year.toIntOrNull()?.let { it in 1..8 } == true
    Text(if(edit) "Edit profile" else "Set up your profile", style = MaterialTheme.typography.headlineMedium)
    Text("Tell us a little about yourself.")
    OutlinedTextField(name, { name = it }, label = { Text("Full name") }, singleLine = true, isError = attempted && name.isBlank(), modifier = Modifier.fillMaxWidth())
    OutlinedTextField(faculty, { faculty = it }, label = { Text("Faculty") }, singleLine = true, isError = attempted && faculty.isBlank(), modifier = Modifier.fillMaxWidth())
    OutlinedTextField(year, { year = it }, label = { Text("Year of study (1–8)") }, singleLine = true, isError = attempted && !validYear, modifier = Modifier.fillMaxWidth())
    if(attempted && (name.isBlank() || faculty.isBlank() || !validYear)) Text("Enter your name, faculty and a valid year (1–8).", color = MaterialTheme.colorScheme.error)
    Primary(if(edit) "Save changes" else "Finish setup") { attempted = true; if(name.isNotBlank() && faculty.isNotBlank() && validYear) onSave(name.trim(), faculty.trim(), year.trim()) }
    TextButton(onClick = onCancel) { Text("Cancel") }
}

private fun Modifier.preferenceLabel(label: String): Modifier = semantics { contentDescription = label }
