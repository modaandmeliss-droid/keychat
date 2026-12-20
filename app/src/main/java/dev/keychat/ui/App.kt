package dev.keychat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun App(vm: ChatViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var settingsOpen by rememberSaveable { mutableStateOf(false) }

    if (settingsOpen) {
        BackHandler { settingsOpen = false }
        SettingsScreen(
            state = state,
            onSave = vm::saveSettings,
            onBack = { settingsOpen = false },
            loadModels = vm::loadModels,
        )
    } else {
        ChatScreen(
            state = state,
            onSend = vm::send,
            onStop = vm::stop,
            onNewChat = vm::newChat,
            onOpenChat = vm::openChat,
            onDeleteChat = vm::deleteChat,
            onOpenSettings = { settingsOpen = true },
            onDismissError = vm::dismissError,
        )
    }
}
