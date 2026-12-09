package com.example.umsmartday

import android.content.SharedPreferences
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ClassEntry(val id: String, val subject: String, val day: String, val start: String, val end: String, val location: String, val outdoor: Boolean)
private val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
private fun validTime(s: String) = Regex("(?:[01][0-9]|2[0-3]):[0-5][0-9]").matches(s)
private fun valid(e: ClassEntry) = e.subject.isNotBlank() && e.location.isNotBlank() && e.day in days && validTime(e.start) && validTime(e.end) && e.start < e.end
private fun load(store: SharedPreferences): List<ClassEntry> = runCatching {
    val a = JSONArray(store.getString("timetable", "[]") ?: "[]")
    List(a.length()) { i -> val o = a.getJSONObject(i); ClassEntry(o.getString("id"), o.getString("subject"), o.getString("day"), o.getString("start"), o.getString("end"), o.getString("location"), o.getBoolean("outdoor")) }
}.getOrDefault(emptyList())
private fun save(store: SharedPreferences, entries: List<ClassEntry>) {
    val a = JSONArray(); entries.forEach { e -> a.put(JSONObject().put("id",e.id).put("subject",e.subject).put("day",e.day).put("start",e.start).put("end",e.end).put("location",e.location).put("outdoor",e.outdoor)) }; store.edit().putString("timetable",a.toString()).apply()
}
@Composable
fun TimetableScreen(store: SharedPreferences, back: () -> Unit) {
    var entries by remember { mutableStateOf(load(store)) }
    var editing by remember { mutableStateOf<ClassEntry?>(null) }
    var deleting by remember { mutableStateOf<ClassEntry?>(null) }
    var message by remember { mutableStateOf("") }
    val context = LocalContext.current
    fun update(next: List<ClassEntry>) { entries = next; save(store,next) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val lines = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readLines() } ?: error("Cannot read file")
                require(lines.firstOrNull()?.removePrefix("\uFEFF")?.trim() == "subject,day,start,end,location,type") { "Invalid CSV header" }
                val incoming = lines.drop(1).filter { it.isNotBlank() }.mapIndexed { i, line ->
                    val p = line.split(',').map { it.trim() }; require(p.size == 6) { "Invalid row ${i+2}" }
                    require(p[5].lowercase() in listOf("indoor","outdoor")) { "Invalid activity type on row ${i+2}" }
                    val e = ClassEntry(UUID.randomUUID().toString(),p[0],p[1],p[2],p[3],p[4],p[5].equals("outdoor",true)); require(valid(e)) { "Invalid class on row ${i+2}" }; e
                }
                update((entries + incoming).distinctBy { listOf(it.subject,it.day,it.start,it.end,it.location,it.outdoor.toString()) }); message = "Imported ${incoming.size} valid rows; duplicates skipped."
            } catch (e: Exception) { message = "Import failed: ${e.message}. No changes saved." }
        }
    }
    BackHandler(editing != null) { editing = null }
    val current = editing
    if (current != null) {
        ClassForm(current, { editing = null }) { e -> update(entries.filterNot { it.id == e.id } + e); editing = null; message = "Class saved." }
    } else {
        Text("Weekly timetable", style = MaterialTheme.typography.headlineMedium)
        Primary("Add class") { editing = ClassEntry(UUID.randomUUID().toString(),"",days.first(),"09:00","10:00","",false) }
        OutlinedButton(onClick = { importer.launch(arrayOf("text/*", "application/csv", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth()) { Text("Import CSV timetable") }
        Text("CSV format: subject,day,start,end,location,type", style = MaterialTheme.typography.bodySmall)
        if(message.isNotBlank()) Text(message)
        if(entries.isEmpty()) InfoCard("No classes yet", "Add a class or import the sample CSV.")
        days.forEach { day ->
            Text(day, style = MaterialTheme.typography.titleLarge)
            val classes = entries.filter { it.day == day }.sortedBy { it.start }
            if(classes.isEmpty()) Text("No classes", style = MaterialTheme.typography.bodySmall)
            classes.forEach { e ->
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
                    Text(e.subject, style = MaterialTheme.typography.titleMedium)
                    Text("${e.start} – ${e.end} | ${e.location}")
                    Text(if(e.outdoor) "Outdoor activity" else "Indoor activity")
                    Row { TextButton(onClick = { editing = e }) { Text("Edit") }; TextButton(onClick = { deleting = e }) { Text("Delete") } }
                } }
            }
        }
        TextButton(onClick = back) { Text("Back to home") }
    }
    deleting?.let { e -> AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Delete class?") }, text = { Text(e.subject) }, confirmButton = { TextButton(onClick = { update(entries.filterNot { it.id == e.id }); deleting = null }) { Text("Delete") } }, dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }) }
}
@Composable
private fun ClassForm(initial: ClassEntry, cancel: () -> Unit, submit: (ClassEntry) -> Unit) {
    var e by remember(initial.id) { mutableStateOf(initial) }
    var expanded by remember { mutableStateOf(false) }
    var attempted by remember { mutableStateOf(false) }
    Text("Class details", style = MaterialTheme.typography.headlineMedium)
    OutlinedTextField(e.subject,{ e = e.copy(subject=it) },label={Text("Subject")},modifier=Modifier.fillMaxWidth(),singleLine=true)
    Box { OutlinedButton(onClick={expanded=true}) { Text(e.day) }; DropdownMenu(expanded,{expanded=false}) { days.forEach { day -> DropdownMenuItem(text={Text(day)},onClick={e=e.copy(day=day);expanded=false}) } } }
    OutlinedTextField(e.start,{e=e.copy(start=it)},label={Text("Start time (HH:mm)")},modifier=Modifier.fillMaxWidth(),singleLine=true)
    OutlinedTextField(e.end,{e=e.copy(end=it)},label={Text("End time (HH:mm)")},modifier=Modifier.fillMaxWidth(),singleLine=true)
    OutlinedTextField(e.location,{e=e.copy(location=it)},label={Text("Location")},modifier=Modifier.fillMaxWidth(),singleLine=true)
    PreferenceRow("Outdoor activity","Switch off for indoor classes",e.outdoor){e=e.copy(outdoor=it)}
    if(attempted && !valid(e)) Text("Enter subject, location and valid times. End must be after start.",color=MaterialTheme.colorScheme.error)
    Primary("Save class") { attempted=true; if(valid(e)) submit(e.copy(subject=e.subject.trim(),location=e.location.trim())) }
    TextButton(onClick=cancel){Text("Cancel")}
}
