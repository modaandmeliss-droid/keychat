package dev.keychat.ui

import dev.keychat.data.tr
import dev.keychat.data.Attachment
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.keychat.R
import dev.keychat.data.ProviderType

private val tabs = listOf(
    "Головна" to R.drawable.ic_home,
    "Чати" to R.drawable.ic_chat,
    "Моделі" to R.drawable.ic_grid,
    "Профіль" to R.drawable.ic_user,
)

@Composable
fun App(vm: ChatViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(enabled = tab != 0) { tab = 0 }

    fun pick(type: ProviderType) {
        vm.newChat()
        vm.saveSettings(type, state.configs, state.systemPrompt)
        tab = 1
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(painterResource(icon), contentDescription = null) },
                        label = { Text(tr(label)) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
            when (tab) {
                0 -> HomeScreen(onPick = ::pick, onSettings = { tab = 3 })
                1 -> ChatScreen(
                    state = state,
                    onSend = vm::send,
                    onStop = vm::stop,
                    onNewChat = vm::newChat,
                    onOpenChat = vm::openChat,
                    onDeleteChat = vm::deleteChat,
                    onOpenSettings = { tab = 3 },
                    onDismissError = vm::dismissError,
                )
                2 -> ModelsScreen(onPick = ::pick)
                else -> SettingsScreen(
                    state = state,
                    onSave = vm::saveSettings,
                    onBack = { tab = 0 },
                    loadModels = vm::loadModels,
                )
            }
        }
    }
}
