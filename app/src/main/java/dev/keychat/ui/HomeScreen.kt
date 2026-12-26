package dev.keychat.ui

import dev.keychat.data.tr
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.keychat.R
import dev.keychat.data.ProviderType

private data class Model(val name: String, val company: String, val type: ProviderType)

private val models = listOf(
    Model("ChatGPT", "OpenAI", ProviderType.OPENAI),
    Model("Gemini", "Google", ProviderType.GEMINI),
)

@Composable
fun HomeScreen(onPick: (ProviderType) -> Unit, onSettings: () -> Unit) {
    var query by remember { mutableStateOf("") }

    Box(Modifier.fillMaxSize()) {
        Image(
            painterResource(R.drawable.bg_home),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
        Column(
            Modifier.statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Multi AI",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onSettings) {
                    Icon(Icons.Default.Settings, contentDescription = tr("Налаштування"), tint = Color.White)
                }
            }
            Surface(
                color = Color(0xCC10301A),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(tr("Один додаток — всі ШІ моделі"), style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(tr("Обирай, спілкуйся, досліджуй"), color = Color.LightGray)
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(tr("Пошук моделей...")) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(tr("Популярні моделі"), style = MaterialTheme.typography.titleLarge, color = Color.White)
            ModelCards(query, onPick)
        }
    }
}

@Composable
fun ModelsScreen(onPick: (ProviderType) -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(tr("Моделі"), style = MaterialTheme.typography.headlineMedium, color = Color.White)
        ModelCards("", onPick)
    }
}

@Composable
private fun ModelCards(query: String, onPick: (ProviderType) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for (model in models.filter { it.name.contains(query, ignoreCase = true) }) {
            Surface(
                onClick = { onPick(model.type) },
                color = Color(0xE61B1D1F),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.weight(1f),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(model.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(model.company, color = Color.Gray)
                }
            }
        }
    }
}
