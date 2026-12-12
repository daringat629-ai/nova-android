package dev.nova.agent

import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.nova.agent.ui.ChatScreen
import dev.nova.agent.ui.FilesScreen
import dev.nova.agent.ui.NovaBackground
import dev.nova.agent.ui.NovaTheme
import dev.nova.agent.ui.SettingsScreen
import dev.nova.agent.vm.ChatViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
        )
        setContent { NovaTheme { NovaApp() } }
    }
}

@Composable
private fun NovaApp(vm: ChatViewModel = viewModel()) {
    var screen by rememberSaveable { mutableStateOf("chat") }
    BackHandler(enabled = screen != "chat") { screen = "chat" }

    Box(Modifier.fillMaxSize()) {
        NovaBackground()
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                (fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 12 }) togetherWith fadeOut(tween(160))
            },
            label = "screen",
        ) { s ->
            when (s) {
                "settings" -> SettingsScreen(vm, onBack = { screen = "chat" })
                "files" -> FilesScreen(vm, onBack = { screen = "chat" })
                else -> ChatScreen(vm, onSettings = { screen = "settings" }, onFiles = { screen = "files" })
            }
        }
    }
}
