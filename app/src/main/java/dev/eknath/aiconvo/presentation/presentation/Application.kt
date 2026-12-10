package dev.eknath.aiconvo.presentation.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import dev.eknath.aiconvo.ai.loadAiSettings
import dev.eknath.aiconvo.ai.saveAiSettings

@Composable
fun Application(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    var settings by remember { mutableStateOf(context.loadAiSettings()) }
    var showSettings by remember { mutableStateOf(false) }

    // First run (or a broken setup) cannot be dismissed; afterwards it can be opened from Home.
    if (!settings.isConfigured || showSettings) {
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
