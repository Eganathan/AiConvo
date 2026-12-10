package dev.eknath.aiconvo.presentation.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.eknath.aiconvo.ai.AiProvider
import com.google.mlkit.genai.common.DownloadStatus
import dev.eknath.aiconvo.ai.AiSettings
import dev.eknath.aiconvo.ai.OnDeviceAi
import kotlinx.coroutines.launch
import dev.eknath.aiconvo.util.animatedGradientBackground

/**
 * Choose where answers come from: an online provider with your own key, or a model running on
 * your own computer. [onDismiss] is null while nothing is configured yet, so the dialog cannot be skipped.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiSettingsDialog(
    initial: AiSettings,
    onDismiss: (() -> Unit)?,
    onSave: (AiSettings) -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    var nano by remember { mutableStateOf<OnDeviceAi.Availability?>(null) }
    var recheck by remember { mutableIntStateOf(0) }
    var showNanoUnavailable by remember { mutableStateOf(false) }

    // Not every phone has Gemini Nano, so find out as soon as the dialog opens.
    LaunchedEffect(recheck) { nano = OnDeviceAi.availability() }

    if (showNanoUnavailable) {
        AlertDialog(
            onDismissRequest = { showNanoUnavailable = false },
            title = { Text("Gemini Nano is not available") },
            text = {
                Text(
                    "This phone cannot run Gemini Nano. It needs Android AICore, which only some " +
                        "phones have (for example recent Pixel and Samsung flagships).\n\n" +
                        "Choose Gemini, OpenAI, Claude, OpenRouter or Ollama instead."
                )
            },
            confirmButton = { TextButton(onClick = { showNanoUnavailable = false }) { Text("OK") } },
        )
    }
    val provider = draft.provider

    Dialog(onDismissRequest = { onDismiss?.invoke() }) {
        // Surface picks the matching on-colour for everything inside, in light and dark.
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp).padding(20.dp)) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("AI settings", style = MaterialTheme.typography.titleLarge)
            Text(
                "Pick who answers. Keys stay on this phone and are only sent to the provider you choose.",
                style = MaterialTheme.typography.bodySmall,
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AiProvider.entries.forEach { p ->
                    val blocked = p == AiProvider.GEMINI_NANO && nano == OnDeviceAi.Availability.UNSUPPORTED
                    FilterChip(
                        selected = p == provider,
                        onClick = {
                            when {
                                blocked -> showNanoUnavailable = true
                                p == AiProvider.GEMINI_NANO && nano == null -> Unit // still checking
                                else -> draft = draft.copy(provider = p)
                            }
                        },
                        label = { Text(p.chip) },
                        modifier = Modifier.alpha(if (blocked) 0.5f else 1f),
                    )
                }
            }

            if (provider.needsKey) {
                OutlinedTextField(
                    value = draft.apiKey,
                    onValueChange = { draft = draft.copy(apiKeys = draft.apiKeys + (provider to it.trim())) },
                    label = { Text("${provider.label} API key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                provider.keyUrl?.let { Text("Get a key at $it", style = MaterialTheme.typography.bodySmall) }

                Text("Model", style = MaterialTheme.typography.titleSmall)
                provider.models.forEach { m ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { draft = draft.copy(modelIds = draft.modelIds + (provider to m.id)) },
                    ) {
                        RadioButton(
                            selected = draft.modelId == m.id,
                            onClick = { draft = draft.copy(modelIds = draft.modelIds + (provider to m.id)) },
                        )
                        Text(m.id)
                    }
                }
            } else if (provider.kind == AiProvider.Kind.ON_DEVICE) {
                OnDeviceSection(availability = nano, onDownloaded = { recheck++ })
            } else {
                OutlinedTextField(
                    value = draft.ollamaUrl,
                    onValueChange = { draft = draft.copy(ollamaUrl = it.trim()) },
                    label = { Text("Ollama address") },
                    supportingText = {
                        Text("Emulator: ${AiProvider.DEFAULT_OLLAMA_URL}. A real phone: http://<your computer's IP>:11434")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.modelIds[provider].orEmpty(),
                    onValueChange = { draft = draft.copy(modelIds = draft.modelIds + (provider to it.trim())) },
                    label = { Text("Model name") },
                    placeholder = { Text(provider.defaultModelId) },
                    supportingText = { Text("Any model you have pulled, e.g. llama3.2, qwen3, gemma3") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

        }
        Column(modifier = Modifier.padding(top = 12.dp)) {
            Button(
                onClick = { onSave(draft) },
                enabled = draft.isConfigured &&
                    (provider != AiProvider.GEMINI_NANO || nano == OnDeviceAi.Availability.READY),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text("Save") }
            if (onDismiss != null) {
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
            }
        }
        }
        }
    }
}

@Composable
private fun OnDeviceSection(availability: OnDeviceAi.Availability?, onDownloaded: () -> Unit) {
    var progress by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Text("Runs Google's Gemini Nano on this phone: private, free, no API key, works offline.", style = MaterialTheme.typography.bodySmall)
    Text(availability?.message ?: "Checking this phone…", fontWeight = FontWeight.SemiBold)
    progress?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

    if (availability == OnDeviceAi.Availability.NEEDS_DOWNLOAD) {
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                scope.launch {
                    OnDeviceAi.download().collect { status ->
                        progress = when (status) {
                            is DownloadStatus.DownloadStarted -> "Starting download…"
                            is DownloadStatus.DownloadProgress -> "Downloaded ${status.totalBytesDownloaded / 1_000_000} MB"
                            is DownloadStatus.DownloadCompleted -> "Done".also { onDownloaded() }
                            is DownloadStatus.DownloadFailed -> "Download failed: ${status.e.message}"
                        }
                    }
                }
            },
        ) { Text("Download model") }
    }
}
