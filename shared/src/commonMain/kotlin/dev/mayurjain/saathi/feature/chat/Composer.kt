package dev.mayurjain.saathi.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.mayurjain.saathi.core.ai.SmartAction
import dev.mayurjain.saathi.ui.theme.Brand

// The value-based BasicTextField keeps the draft in the ViewModel as a plain String, which keeps it easy to test.
@Suppress("DEPRECATION")
@Composable
fun Composer(
    input: String,
    selectedAction: SmartAction?,
    isStreaming: Boolean,
    canSend: Boolean,
    onInputChange: (String) -> Unit,
    onActionSelected: (SmartAction?) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 10.dp)) {
        val chips = rememberLazyListState()
        LaunchedEffect(selectedAction) {
            selectedAction?.let { chips.animateScrollToItem(it.ordinal) }
        }
        LazyRow(
            state = chips,
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(SmartAction.entries) { action ->
                FilterChip(
                    selected = action == selectedAction,
                    onClick = { onActionSelected(action) },
                    label = { Text("${action.emoji}  ${action.label}") },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(horizontal = 12.dp).padding(top = 4.dp).fillMaxWidth(),
        ) {
            Row(Modifier.padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
                Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    if (input.isEmpty()) {
                        Text(
                            selectedAction?.hint ?: "Message Saathi",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = input,
                        onValueChange = onInputChange,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("composer")
                            .onPreviewKeyEvent { event ->
                                // Desktop: Enter sends, Shift+Enter adds a new line.
                                if (event.key == Key.Enter && event.type == KeyEventType.KeyDown && !event.isShiftPressed) {
                                    if (canSend) onSend()
                                    true
                                } else {
                                    false
                                }
                            },
                    )
                }
                SendButton(isStreaming, canSend, onSend, onStop)
            }
        }
    }
}

@Composable
private fun SendButton(isStreaming: Boolean, canSend: Boolean, onSend: () -> Unit, onStop: () -> Unit) {
    val enabled = isStreaming || canSend
    IconButton(
        onClick = if (isStreaming) onStop else onSend,
        enabled = enabled,
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .then(
                if (enabled) Modifier.background(Brand.gradient)
                else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest),
            )
            .testTag("send"),
    ) {
        Icon(
            if (isStreaming) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
            contentDescription = if (isStreaming) "Stop" else "Send",
            tint = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}
