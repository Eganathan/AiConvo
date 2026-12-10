package dev.eknath.aiconvo.presentation.presentation.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import dev.eknath.aiconvo.presentation.presentation.components.ConversationContentUI
import dev.eknath.aiconvo.presentation.presentation.components.QuoteCard
import dev.eknath.aiconvo.presentation.presentation.states.UiState
import dev.eknath.aiconvo.presentation.presentation.viewmodels.ConvoViewModel

//TODO("Remove this Screen Params")
@Stable
data class ScreenParams(
    val navController: NavController,
    val viewModel: ConvoViewModel,
    val onOpenSettings: () -> Unit = {},
)

@Composable
internal fun ChatScreen(data: ScreenParams) {

    val chatContent by data.viewModel.covUiData.collectAsState()
    val busy by data.viewModel.busy.collectAsState()
    var prompt by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    fun send() {
        if (prompt.isNotBlank() && !busy) {
            data.viewModel.generateContent(prompt)
            prompt = ""
        }
    }

    Scaffold(
        topBar = {
            ActivityScreenTopBar(
                title = "AI-Covo",
                enabled = true,
                onBackPressed = { data.navController.navigateUp() })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .fillMaxSize()
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (chatContent.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = listState,
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        items(items = chatContent, key = { it.id }) {
                            ConversationContentUI(
                                input = it,
                                isLast = it.id == chatContent.last().id,
                                busy = busy,
                                onRetry = data.viewModel::retry
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        QuoteCard(
                            data.viewModel.techQuote.value?.quote,
                            data.viewModel.techQuote.value?.author
                        )
                        HorizontalDivider(modifier = Modifier.fillMaxWidth(0.6f))
                        Spacer(modifier = Modifier.height(25.dp))
                        Button(onClick = { data.viewModel.generateContent("Hello!") }) {
                            Text(text = "Start with a Hello?")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                    placeholder = { Text("Ask anything") },
                    shape = RoundedCornerShape(28.dp),
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                )
                if (busy) {
                    FilledTonalIconButton(
                        onClick = data.viewModel::stopAnswering,
                        modifier = Modifier.size(56.dp)
                    ) { Icon(Icons.Rounded.Close, contentDescription = "Stop") }
                } else {
                    FilledIconButton(
                        onClick = ::send,
                        enabled = prompt.isNotBlank(),
                        modifier = Modifier.size(56.dp)
                    ) { Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send") }
                }
            }
        }

        // Follow the reply as it is written, but only while the newest message is being added.
        val last = chatContent.lastOrNull()
        LaunchedEffect(chatContent.size, last?.value?.length) {
            if (chatContent.isNotEmpty()) listState.scrollToItem(chatContent.lastIndex, scrollOffset = Int.MAX_VALUE)
        }
    }
}
