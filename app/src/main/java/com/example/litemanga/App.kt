package com.example.litemanga

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import org.conscrypt.Conscrypt
import java.security.Security

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        try { Security.insertProviderAt(Conscrypt.newProvider(), 1) } catch (e: Throwable) {}
        // resume any unfinished downloads when the app starts
        try { if (Q.get(this).isNotEmpty()) ContextCompat.startForegroundService(this, Intent(this, DlService::class.java)) } catch (e: Throwable) {}
    }
}
