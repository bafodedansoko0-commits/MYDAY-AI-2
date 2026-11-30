package com.mydayai.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mydayai.app.ui.screens.*
import com.mydayai.app.ui.theme.MyDayTheme
import com.mydayai.app.ui.viewmodel.MyDayViewModel

class MainActivity : ComponentActivity() {

    private val requestNotifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val vm: MyDayViewModel = viewModel()
            val settings by vm.settings.collectAsState()
            val proposal by vm.pendingProposal.collectAsState()
            var selectedTab by remember { mutableIntStateOf(0) }

            MyDayTheme(darkTheme = settings.darkMode) {
                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Accueil") })
                            NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.CalendarToday, null) }, label = { Text("Planning") })
                            NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Default.Alarm, null) }, label = { Text("Réveil") })
                            NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 }, icon = { Icon(Icons.Default.RecordVoiceOver, null) }, label = { Text("Voix") })
                            NavigationBarItem(selected = selectedTab == 4, onClick = { selectedTab = 4 }, icon = { Icon(Icons.Default.CheckCircle, null) }, label = { Text("Tâches") })
                            NavigationBarItem(selected = selectedTab == 5, onClick = { selectedTab = 5 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Réglages") })
                        }
                    }
                ) { innerPadding ->
                    Surface(modifier = Modifier.padding(innerPadding)) {
                        when (selectedTab) {
                            0 -> HomeScreen(vm)
                            1 -> ScheduleScreen(vm)
                            2 -> AlarmScreen(vm)
                            3 -> VoiceAssistantScreen(vm)
                            4 -> ActivitiesScreen(vm)
                            else -> SettingsScreen(vm)
                        }
                    }

                    if (proposal != null) {
                        AlertDialog(
                            onDismissRequest = { vm.confirmProposal(false) },
                            title = { Text("Réorganisation proposée") },
                            text = { Text(proposal!!.summary) },
                            confirmButton = {
                                Button(onClick = { vm.confirmProposal(true) }) { Text("Valider") }
                            },
                            dismissButton = {
                                OutlinedButton(onClick = { vm.confirmProposal(false) }) { Text("Annuler") }
                            }
                        )
                    }
                }
            }
        }
    }
}
