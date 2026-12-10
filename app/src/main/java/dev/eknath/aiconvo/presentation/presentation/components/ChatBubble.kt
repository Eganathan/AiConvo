package dev.eknath.aiconvo.presentation.presentation.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import dev.eknath.aiconvo.R
import dev.eknath.aiconvo.presentation.presentation.helpers.shareNote
import dev.eknath.aiconvo.presentation.presentation.states.UiState
import dev.eknath.aiconvo.presentation.presentation.viewmodels.Conv
import dev.eknath.aiconvo.presentation.presentation.viewmodels.Owner

private val UserShape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)
private val BotShape = RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp)

/** One line of the conversation: the person's message, the model's reply, a loader or an error. */
@Composable
fun ConversationContentUI(input: Conv, isLast: Boolean, busy: Boolean, onRetry: () -> Unit) {
    val fromUser = input.owner == Owner.USER
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start
    ) {
        when {
            input.state is UiState.Loading -> BubbleLoading(true)
            input.state is UiState.Error -> ErrorBubble(input.value, onRetry = if (isLast) onRetry else null)
            fromUser -> UserBubble(input.value)
            else -> BotBubble(input.value, finished = !(isLast && busy))
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    Surface(
        shape = UserShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.padding(start = 48.dp)
    ) {
        SelectionContainer {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun BotBubble(text: String, finished: Boolean) {
    val context = LocalContext.current
    Column(modifier = Modifier.padding(end = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)) {
            Icon(
                painter = painterResource(id = R.drawable.ic_bot),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Surface(
            shape = BotShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            SelectionContainer {
                Markdown(
                    content = text,
                    colors = markdownColor(
                        text = MaterialTheme.colorScheme.onSurface,
                        codeBackground = MaterialTheme.colorScheme.surfaceContainerHighest,
                        inlineCodeBackground = MaterialTheme.colorScheme.surfaceContainerHighest,
                        dividerColor = MaterialTheme.colorScheme.outlineVariant,
                        tableBackground = Color.Transparent,
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
        if (finished) {
            Row {
                TextButton(onClick = { context.copyToClipboard(text) }) { Text("Copy") }
                IconButton(onClick = { context.shareNote("", text) }) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ErrorBubble(message: String, onRetry: (() -> Unit)?) {
    Surface(
        shape = BotShape,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.padding(end = 24.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = "Something went wrong",
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            if (onRetry != null) {
                TextButton(onClick = onRetry) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Try again", modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

private fun Context.copyToClipboard(text: String) {
    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("AI reply", text))
    Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
}
