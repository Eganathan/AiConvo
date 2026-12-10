package dev.eknath.aiconvo.presentation.presentation

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import dev.eknath.aiconvo.ai.AiProvider
import dev.eknath.aiconvo.ai.OnDeviceAi
import dev.eknath.aiconvo.ai.loadAiSettings
import dev.eknath.aiconvo.ai.saveAiSettings

@Composable
fun Application(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    var settings by remember { mutableStateOf(context.loadAiSettings()) }
    var showSettings by remember { mutableStateOf(false) }
    var nanoLost by remember { mutableStateOf(false) }

    // A saved Gemini Nano choice can stop working (system update, restored backup, another phone).
    // Check once at launch and move to a normal provider instead of failing silently later.
    LaunchedEffect(Unit) {
        if (settings.provider == AiProvider.GEMINI_NANO &&
            OnDeviceAi.availability() == OnDeviceAi.Availability.UNSUPPORTED
        ) {
            settings = settings.copy(provider = AiProvider.GEMINI).also { context.saveAiSettings(it) }
            nanoLost = true
        }
    }

    if (nanoLost) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Gemini Nano is not available") },
            text = { Text("This phone can no longer run Gemini Nano, so AiConvo needs another provider. Please choose one.") },
            confirmButton = { TextButton(onClick = { nanoLost = false; showSettings = true }) { Text("Choose provider") } },
        )
    }

    // First run (or a broken setup) cannot be dismissed; afterwards it can be opened from Home.
    if (!nanoLost && (!settings.isConfigured || showSettings)) {
        AiSettingsDialog(
            initial = settings,
            onDismiss = if (settings.isConfigured) ({ showSettings = false }) else null,
            onSave = {
                settings = it
                context.saveAiSettings(it)
                showSettings = false
            },
        )
    }

    AppNavigation(settings = settings, onOpenSettings = { showSettings = true })
}
