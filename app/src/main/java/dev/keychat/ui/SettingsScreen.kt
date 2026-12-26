@file:OptIn(ExperimentalMaterial3Api::class)

package dev.keychat.ui

import dev.keychat.data.tr
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.keychat.data.ProviderConfig
import dev.keychat.data.ProviderType
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    state: ChatUiState,
    onSave: (ProviderType, Map<ProviderType, ProviderConfig>, String) -> Unit,
    onBack: () -> Unit,
    loadModels: suspend (ProviderConfig) -> Result<List<String>>,
) {
    var type by remember { mutableStateOf(state.activeType) }
    var configs by remember { mutableStateOf(state.configs) }
    var system by remember { mutableStateOf(state.systemPrompt) }
    var showKey by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var models by remember { mutableStateOf<List<String>?>(null) }
    var modelError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val config = configs.getValue(type)

    fun edit(change: (ProviderConfig) -> ProviderConfig) {
        configs = configs + (type to change(configs.getValue(type)))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Налаштування")) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Назад"))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (option in ProviderType.entries) {
                    FilterChip(
                        selected = option == type,
                        onClick = {
                            type = option
                            models = null
                            modelError = null
                        },
                        label = { Text(option.label) },
                    )
                }
            }

            if (type == ProviderType.OPENAI) {
                OutlinedTextField(
                    value = config.baseUrl,
                    onValueChange = { value -> edit { it.copy(baseUrl = value) } },
                    label = { Text("Base URL") },
                    supportingText = { Text(tr("OpenAI, OpenRouter, DeepSeek, Groq, Mistral та інші")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            OutlinedTextField(
                value = config.apiKey,
                onValueChange = { value -> edit { it.copy(apiKey = value) } },
                label = { Text(tr("API-ключ")) },
                supportingText = {
                    if (type == ProviderType.GEMINI) Text(tr("Ключ із Google AI Studio"))
                },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                trailingIcon = {
                    TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) tr("Сховати") else tr("Показати")) }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = config.model,
                    onValueChange = { value -> edit { it.copy(model = value) } },
                    label = { Text(tr("Модель")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    enabled = !loading,
                    onClick = {
                        scope.launch {
                            loading = true
                            modelError = null
                            loadModels(config)
                                .onSuccess { list ->
                                    if (list.isEmpty()) modelError = tr("Провайдер повернув порожній список") else models = list
                                }
                                .onFailure { modelError = it.message ?: tr("Не вдалося завантажити список") }
                            loading = false
                        }
                    },
                ) {
                    if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(tr("Список"))
                }
            }
            modelError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            val langContext = androidx.compose.ui.platform.LocalContext.current
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                for ((code, name) in dev.keychat.data.Lang.all) {
                    androidx.compose.material3.FilterChip(
                        selected = dev.keychat.data.Lang.code == code,
                        onClick = { dev.keychat.data.Lang.set(langContext, code) },
                        label = { Text(name) },
                    )
                }
            }

            OutlinedTextField(
                value = system,
                onValueChange = { system = it },
                label = { Text(tr("Системний промпт")) },
                minLines = 2,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    onSave(type, configs, system)
                    onBack()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(tr("Зберегти")) }
        }
    }

    models?.let { list ->
        ModelPicker(
            models = list,
            onPick = { picked ->
                edit { it.copy(model = picked) }
                models = null
            },
            onDismiss = { models = null },
        )
    }
}

@Composable
private fun ModelPicker(models: List<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = remember(models, query) { models.filter { it.contains(query, ignoreCase = true) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Модель")) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(tr("Пошук")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(shown, key = { it }) { name ->
                        ListItem(
                            headlineContent = { Text(name) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { onPick(name) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Закрити")) } },
    )
}
