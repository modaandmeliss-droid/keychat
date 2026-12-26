@file:OptIn(ExperimentalMaterial3Api::class)

package dev.keychat.ui

import dev.keychat.data.tr
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.FilterChip
import androidx.compose.ui.platform.LocalContext
import dev.keychat.data.ProviderType
import dev.keychat.data.readAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import dev.keychat.data.Attachment
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.keychat.data.Chat
import dev.keychat.data.Message
import dev.keychat.data.Role
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    state: ChatUiState,
    onSend: (String, List<Attachment>, Boolean) -> Boolean,
    onStop: () -> Unit,
    onNewChat: () -> Unit,
    onOpenChat: (String) -> Unit,
    onDeleteChat: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissError: () -> Unit,
) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<Chat?>(null) }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(tr("Чати"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        onNewChat()
                        scope.launch { drawer.close() }
                    }) { Icon(Icons.Default.Add, contentDescription = tr("Новий чат")) }
                }
                LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp)) {
                    items(state.chats, key = { it.id }) { chat ->
                        NavigationDrawerItem(
                            label = { Text(chat.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            selected = chat.id == state.activeId,
                            onClick = {
                                onOpenChat(chat.id)
                                scope.launch { drawer.close() }
                            },
                            badge = {
                                IconButton(onClick = { pendingDelete = chat }) {
                                    Icon(Icons.Default.Delete, contentDescription = tr("Видалити"))
                                }
                            },
                        )
                    }
                }
            }
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                state.active?.title ?: tr("Новий чат"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${state.config.type.label} · ${state.config.model}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawer.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = tr("Чати"))
                        }
                    },
                    actions = {
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, contentDescription = tr("Налаштування"))
                        }
                    },
                )
            },
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
            ) {
                val messages = state.active?.messages.orEmpty()
                if (messages.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            if (state.config.keyMissing) tr("Додайте API-ключ у налаштуваннях") else tr("Напишіть повідомлення"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(32.dp),
                        )
                    }
                } else {
                    key(state.activeId) {
                        MessageList(messages, state.streaming, Modifier.weight(1f))
                    }
                }
                state.error?.let { ErrorBanner(it, onDismissError) }
                InputBar(state.streaming, state.activeType == ProviderType.GEMINI, onSend, onStop)
            }
        }
    }

    pendingDelete?.let { chat ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(tr("Видалити чат?")) },
            text = { Text(chat.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteChat(chat.id)
                    pendingDelete = null
                }) { Text(tr("Видалити")) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(tr("Скасувати")) } },
        )
    }
}

// reverseLayout тримає низ списку нерухомим, поки відповідь росте вгору
@Composable
private fun MessageList(messages: List<Message>, streaming: Boolean, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) { listState.scrollToItem(0) }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        reverseLayout = true,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(count = messages.size, key = { messages.lastIndex - it }) { index ->
            MessageItem(messages[messages.lastIndex - index], pending = streaming && index == 0)
        }
    }
}

@Composable
private fun MessageItem(message: Message, pending: Boolean) {
    if (message.role == Role.USER) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                modifier = Modifier.widthIn(max = 320.dp),
            ) {
                SelectionContainer {
                    Text(
                        (message.files.map { "📎 ${it.name}" } + message.text).filter { it.isNotEmpty() }.joinToString("\n"),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }
    } else if (message.text.isEmpty()) {
        if (pending) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
    } else {
        SelectionContainer { Markdown(message.text, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun ErrorBanner(text: String, onDismiss: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
            IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = tr("Закрити")) }
        }
    }
}

@Composable
private fun InputBar(streaming: Boolean, hasTools: Boolean, onSend: (String, List<Attachment>, Boolean) -> Boolean, onStop: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var files by remember { mutableStateOf(emptyList<Attachment>()) }
    var tools by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        scope.launch {
            error = null
            for (uri in uris) {
                withContext(Dispatchers.IO) { runCatching { readAttachment(context, uri) } }
                    .onSuccess { files = files + it }
                    .onFailure { error = it.message }
            }
        }
    }
    Column(Modifier.padding(horizontal = 12.dp)) {
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        for (file in files) TextButton(onClick = { files = files - file }) { Text("📎 ${file.name}  ✕") }
        if (hasTools) FilterChip(
            selected = tools,
            onClick = { tools = !tools },
            label = { Text(tr("Пошук, посилання та запуск коду")) },
        )
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        IconButton(onClick = { picker.launch(arrayOf("*/*")) }) {
            Icon(Icons.Default.Add, contentDescription = tr("Додати файл"))
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text(tr("Повідомлення")) },
            maxLines = 6,
            shape = RoundedCornerShape(24.dp),
        )
        Spacer(Modifier.width(8.dp))
        if (streaming) {
            FilledIconButton(onClick = onStop) {
                Box(Modifier.size(14.dp).background(LocalContentColor.current, RoundedCornerShape(3.dp)))
            }
        } else {
            FilledIconButton(onClick = { if (onSend(text, files, tools && hasTools)) { text = ""; files = emptyList() } },
                enabled = text.isNotBlank() || files.isNotEmpty()) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = tr("Надіслати"))
            }
        }
    }
}
