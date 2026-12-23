package com.singhsec.pantrypilot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.singhsec.pantrypilot.reminders.Reminders
import com.singhsec.pantrypilot.ui.PantryLedgerApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Reminders.schedule(this)
        setContent { PantryLedgerApp() }
    }
}
