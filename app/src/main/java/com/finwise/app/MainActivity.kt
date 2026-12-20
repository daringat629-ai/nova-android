package com.finwise.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finwise.app.data.AppSettings
import com.finwise.app.navigation.FinWiseNavHost
import com.finwise.app.presentation.screens.LockScreen
import com.finwise.app.presentation.theme.FinWiseTheme

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33) {
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
                .launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val container = (application as FinWiseApp).container
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val s = settings
            val dark = when (s?.theme) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }
            FinWiseTheme(darkTheme = dark) {
                if (s != null) AppRoot(s, this)
            }
        }
    }
}

@Composable
private fun AppRoot(s: AppSettings, activity: AppCompatActivity) {
    var unlocked by rememberSaveable { mutableStateOf(false) }
    if (s.pinHash != null && !unlocked) {
        LockScreen(pinHash = s.pinHash, biometric = s.biometric, activity = activity, onUnlock = { unlocked = true })
    } else {
        FinWiseNavHost()
    }
}
