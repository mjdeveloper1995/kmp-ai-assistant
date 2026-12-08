package dev.mayurjain.saathi.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.mayurjain.saathi.core.ai.ProviderKind
import dev.mayurjain.saathi.core.data.ThemeMode
import dev.mayurjain.saathi.ui.components.accent

class SettingsActions(
    val onBack: (() -> Unit)? = null,
    val onSelectProvider: (ProviderKind) -> Unit = {},
    val onSaveKey: (String) -> Unit = {},
    val onRemoveKey: () -> Unit = {},
    val onModelChange: (String) -> Unit = {},
    val onBaseUrlChange: (String) -> Unit = {},
    val onTestConnection: () -> Unit = {},
    val onThemeChange: (ThemeMode) -> Unit = {},
    val onSystemPromptChange: (String) -> Unit = {},
    val onResetSystemPrompt: () -> Unit = {},
)

private fun ProviderKind.blurb(): String = when (this) {
    ProviderKind.Demo -> "Try the app with sample answers. No key needed."
    ProviderKind.Anthropic -> "Claude by Anthropic. Get a key at platform.claude.com"
    ProviderKind.Gemini -> "Google Gemini. Get a key at aistudio.google.com"
    ProviderKind.OpenAiCompatible -> "Ollama, LM Studio, OpenRouter, Groq or OpenAI"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: SettingsUiState, actions: SettingsActions, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    actions.onBack?.let { IconButton(onClick = it) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 720.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Section("AI provider")
                ProviderKind.entries.forEach { kind ->
                    ProviderCard(kind, selected = kind == state.provider, keySaved = kind in state.settings.keysSaved) {
                        actions.onSelectProvider(kind)
                    }
                }
                if (state.provider != ProviderKind.Demo) ProviderDetails(state, actions)

                Section("Personality")
                SystemPrompt(state.settings.systemPrompt, actions)

                Section("Appearance")
                ThemePicker(state.settings.theme, actions.onThemeChange)

                PrivacyNote()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 12.dp, start = 4.dp),
    )
}

@Composable
private fun ProviderCard(kind: ProviderKind, selected: Boolean, keySaved: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).background(kind.accent(), CircleShape))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(kind.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(kind.blurb(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (keySaved) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.width(4.dp))
                    Text("Key saved", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderDetails(state: SettingsUiState, actions: SettingsActions) {
    val kind = state.provider
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val key = rememberTextFieldState()
            LaunchedEffect(kind) { key.clearText() }
            OutlinedSecureTextField(
                state = key,
                label = { Text(if (kind.needsKey) "API key" else "API key (optional)") },
                placeholder = { Text(if (state.keySaved) "••••••••  saved on this device" else "Paste your key") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { actions.onSaveKey(key.text.toString()); key.clearText() },
                    enabled = key.text.isNotBlank(),
                ) { Text("Save key") }
                if (state.keySaved) TextButton(onClick = actions.onRemoveKey) { Text("Remove key") }
            }

            var model by remember(kind) { mutableStateOf(state.settings.modelFor(kind)) }
            LaunchedEffect(kind, state.settings.modelFor(kind)) { model = state.settings.modelFor(kind) }
            OutlinedTextField(
                value = model,
                onValueChange = { model = it; actions.onModelChange(it) },
                label = { Text("Model") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                kind.suggestedModels.forEach { suggestion ->
                    AssistChip(onClick = { model = suggestion; actions.onModelChange(suggestion) }, label = { Text(suggestion) })
                }
            }

            if (kind == ProviderKind.OpenAiCompatible) {
                var url by remember(kind) { mutableStateOf(state.settings.baseUrlFor(kind)) }
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; actions.onBaseUrlChange(it) },
                    label = { Text("Base URL") },
                    supportingText = { Text("Android emulator → your laptop's Ollama: http://10.0.2.2:11434/v1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = actions.onTestConnection, enabled = state.test !is ConnectionTest.Running) { Text("Test connection") }
                Spacer(Modifier.width(12.dp))
                when (val test = state.test) {
                    ConnectionTest.Idle -> Unit
                    ConnectionTest.Running -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    is ConnectionTest.Success -> Status(Icons.Rounded.CheckCircle, "Works · ${test.millis} ms", MaterialTheme.colorScheme.tertiary)
                    is ConnectionTest.Failed -> Status(Icons.Rounded.ErrorOutline, test.message, MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun Status(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(18.dp), tint = color)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

@Composable
private fun SystemPrompt(prompt: String, actions: SettingsActions) {
    var text by remember { mutableStateOf(prompt) }
    LaunchedEffect(prompt) { if (prompt != text) text = prompt }
    Column {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; actions.onSystemPromptChange(it) },
            label = { Text("How Saathi should answer") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = actions.onResetSystemPrompt) { Text("Reset to default") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemePicker(theme: ThemeMode, onChange: (ThemeMode) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        ThemeMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = mode == theme,
                onClick = { onChange(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
            ) { Text(mode.name) }
        }
    }
}

@Composable
private fun PrivacyNote() {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.padding(top = 12.dp)) {
        Row(Modifier.padding(16.dp)) {
            Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                "Your keys and chats stay on this device. Keys are kept in the Android Keystore, the iOS Keychain, " +
                    "or an owner-only file on desktop. Messages go straight from your device to the provider you pick. No Saathi server, no tracking.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
