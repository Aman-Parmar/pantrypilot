package com.singhsec.pantrypilot

import android.app.Application
import com.singhsec.pantrypilot.reminders.Reminders

class PantryApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Reminders.schedule(this)
    }
}
