package dev.keychat.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import dev.keychat.R
import dev.keychat.data.tr
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val extensions = mapOf(
    "html" to "html", "css" to "css", "javascript" to "js", "js" to "js", "kotlin" to "kt",
    "java" to "java", "python" to "py", "rust" to "rs", "json" to "json", "xml" to "xml", "svg" to "svg",
)

@Composable
fun CodeBlock(code: String, language: String) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var preview by remember { mutableStateOf(false) }
    var full by remember { mutableStateOf(false) }
    val lang = language.lowercase()
    val start = code.trimStart()
    val canPreview = lang == "html" || lang == "svg" ||
        start.startsWith("<!doctype html", ignoreCase = true) || start.startsWith("<svg")

    val save = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri != null) {
            val result = runCatching {
                context.contentResolver.openOutputStream(uri)!!.use { it.write(code.toByteArray()) }
            }
            Toast.makeText(context, if (result.isSuccess) tr("Збережено") else tr("Не вдалося зберегти"), Toast.LENGTH_SHORT).show()
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (canPreview) {
                    FilterChip(selected = !preview, onClick = { preview = false }, label = { Text(tr("Код")) })
                    Spacer(Modifier.width(6.dp))
                    FilterChip(selected = preview, onClick = { preview = true }, label = { Text(tr("Перегляд")) })
                }
                Spacer(Modifier.weight(1f))
                ActionIcon(R.drawable.ic_copy, tr("Копіювати")) { clipboard.setText(AnnotatedString(code)) }
                ActionIcon(R.drawable.ic_download, tr("Зберегти")) { save.launch("code." + (extensions[lang] ?: "txt")) }
                ActionIcon(R.drawable.ic_expand, tr("Розгорнути")) { full = true }
            }
            CodeBody(code, preview && canPreview, Modifier.fillMaxWidth(), Modifier.height(360.dp))
        }
    }

    if (full) {
        Dialog(
            onDismissRequest = { full = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.safeDrawingPadding()) {
                    TextButton(onClick = { full = false }) { Text(tr("Закрити")) }
                    CodeBody(code, preview && canPreview, Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun ActionIcon(icon: Int, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(painterResource(icon), contentDescription = label, modifier = Modifier.size(20.dp)) }
}

@Composable
private fun CodeBody(code: String, preview: Boolean, textModifier: Modifier, webModifier: Modifier) {
    if (preview) {
        key(code) {
            AndroidView(
                modifier = webModifier.fillMaxWidth(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        loadDataWithBaseURL(null, code, "text/html", "utf-8", null)
                    }
                },
                onRelease = { it.destroy() },
            )
        }
    } else {
        Box(textModifier) {
            Text(
                text = code,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            )
        }
    }
}

/** ZIP з блоків коду, для яких модель вказала ім'я файлу. */
@Composable
fun ZipButton(files: Map<String, String>) {
    val context = LocalContext.current
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            val result = runCatching {
                ZipOutputStream(context.contentResolver.openOutputStream(uri)!!).use { zip ->
                    for ((name, text) in files) {
                        zip.putNextEntry(ZipEntry(name))
                        zip.write(text.toByteArray())
                        zip.closeEntry()
                    }
                }
            }
            Toast.makeText(context, if (result.isSuccess) tr("Збережено") else tr("Не вдалося зберегти"), Toast.LENGTH_SHORT).show()
        }
    }
    FilledTonalButton(onClick = { save.launch("files.zip") }) {
        Icon(painterResource(R.drawable.ic_download), contentDescription = tr("Зберегти"))
        Text("  ZIP · ${files.size}")
    }
}
