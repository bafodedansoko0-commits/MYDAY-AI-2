package com.mydayai.app.ui.screens

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mydayai.app.alarm.ExactAlarmScheduler
import com.mydayai.app.data.local.*
import com.mydayai.app.domain.CourseModeGuard
import com.mydayai.app.domain.ScheduleIntelligenceEngine
import com.mydayai.app.ui.viewmodel.MyDayViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(vm: MyDayViewModel) {
    val activities by vm.activities.collectAsState()
    val courseConfig by vm.courseConfig.collectAsState()
    val settings by vm.settings.collectAsState()
    var now by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L)
        }
    }

    val todayActivities = remember(activities, now.dayOfWeek) {
        activities.filter { now.dayOfWeek.value in it.repeatDaysSet() }
            .sortedBy { CourseModeGuard.toMinutes(it.startTime) }
    }
    val nextActivity = remember(todayActivities, now.hour, now.minute) {
        val nowMin = now.hour * 60 + now.minute
        todayActivities.firstOrNull {
            it.status != ActivityStatus.TERMINEE && CourseModeGuard.toMinutes(it.startTime) >= nowMin
        }
    }
    val completedCount = todayActivities.count { it.status == ActivityStatus.TERMINEE }
    val courseActive = CourseModeGuard.isCourseModeActive(now, courseConfig)

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = now.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = now.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH)),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = if (courseActive) "Mode COURS actif — annonces personnelles bloquées" else "Mode Programme normal actif",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (courseActive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { vm.updateSettings(settings.copy(programRunning = !settings.programRunning)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (settings.programRunning) "Programme actif (Mettre en pause)" else "Démarrer le programme")
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Prochaine activité", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (nextActivity != null) {
                        Text("${nextActivity.startTime} — ${nextActivity.name}", style = MaterialTheme.typography.titleLarge)
                        Text(nextActivity.description, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { vm.markCompleted(nextActivity) }) { Text("Terminée") }
                            OutlinedButton(onClick = { vm.postpone5Minutes(nextActivity) }) { Text("+5 min") }
                            OutlinedButton(onClick = { vm.repeatAnnouncement(nextActivity) }) { Text("Répéter") }
                        }
                    } else {
                        Text("Toutes les activités prévues aujourd'hui sont terminées.")
                    }
                    Text("Résumé : $completedCount / ${todayActivities.size} activités terminées")
                }
            }
        }
    }
}

@Composable
fun ScheduleScreen(vm: MyDayViewModel) {
    val activities by vm.activities.collectAsState()
    val courseConfig by vm.courseConfig.collectAsState()
    var selectedDay by remember { mutableIntStateOf(LocalDateTime.now().dayOfWeek.value) }
    var weeklyView by remember { mutableStateOf(false) }

    val dayActivities = remember(activities, selectedDay) {
        activities.filter { selectedDay in it.repeatDaysSet() }
            .sortedBy { CourseModeGuard.toMinutes(it.startTime) }
    }
    val conflicts = remember(activities, selectedDay, courseConfig) {
        ScheduleIntelligenceEngine.detectConflictsForDay(activities, selectedDay, courseConfig)
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !weeklyView, onClick = { weeklyView = false }, label = { Text("Vue quotidienne") })
            FilterChip(selected = weeklyView, onClick = { weeklyView = true }, label = { Text("Vue hebdomadaire") })
        }

        val dayNames = listOf("Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            dayNames.forEachIndexed { idx, label ->
                val day = idx + 1
                FilterChip(
                    selected = selectedDay == day,
                    onClick = { selectedDay = day },
                    label = { Text(label) }
                )
            }
        }

        if (conflicts.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(12.dp)) {
                    conflicts.forEach { Text(it.message, color = MaterialTheme.colorScheme.onErrorContainer) }
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(dayActivities, key = { it.id }) { act ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${act.startTime} – ${act.endTime} · ${act.name}", fontWeight = FontWeight.SemiBold)
                        Text(act.description, style = MaterialTheme.typography.bodySmall)
                        if (!act.isLockedCourse) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { vm.markCompleted(act) }) { Text("Terminée") }
                                TextButton(onClick = { vm.postpone5Minutes(act) }) { Text("Reporter 5 min") }
                                TextButton(onClick = { vm.deleteActivity(act.id) }) { Text("Supprimer") }
                            }
                        } else {
                            Text("Créneau scolaire protégé", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AlarmScreen(vm: MyDayViewModel) {
    val alarm by vm.alarmConfig.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Mon Réveil Intelligent", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Réveil activé (${alarm.time})")
            Switch(checked = alarm.enabled, onCheckedChange = { vm.updateAlarmConfig(alarm.copy(enabled = it)) })
        }
        Text("Volume de sonnerie : ${(alarm.volume * 100).toInt()}%")
        Slider(value = alarm.volume, onValueChange = { vm.updateAlarmConfig(alarm.copy(volume = it)) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = alarm.snoozeMinutes == 5, onClick = { vm.updateAlarmConfig(alarm.copy(snoozeMinutes = 5)) }, label = { Text("Répétition 5 min") })
            FilterChip(selected = alarm.snoozeMinutes == 10, onClick = { vm.updateAlarmConfig(alarm.copy(snoozeMinutes = 10)) }, label = { Text("Répétition 10 min") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.testRingtoneAndVoice() }) { Text("Tester sonnerie + voix") }
            OutlinedButton(onClick = { vm.stopActiveAlarmService() }) { Text("Arrêter") }
        }
        OutlinedButton(onClick = { vm.disableAlarmToday() }) {
            Text("Désactiver temporairement aujourd'hui")
        }
    }
}

@Composable
fun VoiceAssistantScreen(vm: MyDayViewModel) {
    val voice by vm.voiceConfig.collectAsState()
    val voices = remember { vm.getFrenchVoices() }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Mon Assistant Vocal", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Annonces vocales actives")
                Switch(checked = voice.enabled, onCheckedChange = { vm.updateVoiceConfig(voice.copy(enabled = it)) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = voice.preferredGender == "FEMALE", onClick = { vm.updateVoiceConfig(voice.copy(preferredGender = "FEMALE")) }, label = { Text("Voix féminine") })
                FilterChip(selected = voice.preferredGender == "MALE", onClick = { vm.updateVoiceConfig(voice.copy(preferredGender = "MALE")) }, label = { Text("Voix masculine") })
            }
            Text("Vitesse : ${String.format("%.1f", voice.rate)}x")
            Slider(value = voice.rate, valueRange = 0.6f..1.5f, onValueChange = { vm.updateVoiceConfig(voice.copy(speechRate = it)) })
            Text("Volume : ${(voice.volume * 100).toInt()}%")
            Slider(value = voice.volume, onValueChange = { vm.updateVoiceConfig(voice.copy(volume = it)) })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    vm.voiceEngine.speak("Bonjour ! Je suis MYDAY AI, ton assistant personnel hors connexion.", voice)
                }) { Text("Tester la voix") }
                OutlinedButton(onClick = { vm.stopVoice() }) { Text("Interrompre") }
            }
        }
        items(voices) { option ->
            OutlinedButton(
                onClick = { vm.updateVoiceConfig(voice.copy(selectedVoiceName = option.name)) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("${option.label} ${if (option.isOfflineReady) "· Hors ligne" else ""}")
            }
        }
    }
}

@Composable
fun ActivitiesScreen(vm: MyDayViewModel) {
    val activities by vm.activities.collectAsState()
    val history by vm.history.collectAsState()

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Mes Activités", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        items(activities) { act ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${act.startTime} · ${act.name} (${act.status.name})", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.markCompleted(act) }) { Text("Activité terminée") }
                        OutlinedButton(onClick = { vm.postpone5Minutes(act) }) { Text("Reporter 5 min") }
                        OutlinedButton(onClick = { vm.repeatAnnouncement(act) }) { Text("Répéter") }
                    }
                }
            }
        }
        item { Text("Historique récent", style = MaterialTheme.typography.titleMedium) }
        items(history.take(20)) { log ->
            Text("${log.action} · ${log.activityName} — ${log.detail}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun SettingsScreen(vm: MyDayViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val courseConfig by vm.courseConfig.collectAsState()
    val scope = rememberCoroutineScope()
    var backupPreview by remember { mutableStateOf("") }

    val canExact = ExactAlarmScheduler.canScheduleExactAlarms(context)
    val pm = context.getSystemService(PowerManager::class.java)
    val ignoringBattery = pm.isIgnoringBatteryOptimizations(context.packageName)

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Paramètres & Permissions", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Mode sombre")
                Switch(checked = settings.darkMode, onCheckedChange = { vm.updateSettings(settings.copy(darkMode = it)) })
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Mode Vacances (suspendre le Mode Cours)")
                Switch(checked = courseConfig.vacationMode, onCheckedChange = { vm.updateCourseConfig(courseConfig.copy(vacationMode = it)) })
            }
            Text("Langue : Français (par défaut)")
            Text("Alarmes exactes : ${if (canExact) "Autorisées" else "À activer dans les paramètres Android"}")
            if (!canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Button(onClick = {
                    context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                }) { Text("Autoriser Alarmes et rappels") }
            }
            Text("Optimisation batterie : ${if (ignoringBattery) "Désactivée (recommandé)" else "Restreinte"}")
            if (!ignoringBattery) {
                OutlinedButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")))
                }) { Text("Exempter de l'optimisation batterie") }
            }
            Button(onClick = {
                scope.launch { backupPreview = vm.exportBackup() }
            }) { Text("Exporter une sauvegarde locale JSON") }
            if (backupPreview.isNotBlank()) {
                Text(backupPreview.take(400), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
