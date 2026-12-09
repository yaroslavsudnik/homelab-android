package com.homelab.feature.chat.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import com.homelab.core.designsystem.theme.AppRadius
import com.homelab.core.designsystem.theme.AppSize
import com.homelab.core.designsystem.theme.AppSpacing
import com.homelab.core.model.ChatLimits
import com.homelab.feature.chat.R

/**
 * Composer of the chat screen: the prompt field capped at [ChatLimits.PROMPT_MAX_CHARS] and the
 * single action button, which becomes Stop while an answer is streaming.
 */
@Composable
internal fun ChatComposer(
    prompt: String,
    streaming: Boolean,
    sendEnabled: Boolean,
    onPromptChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The field owns a TextFieldValue so the selection (the cursor) survives recomposition
    // and is not reset when the value is re-rendered from the state.
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(prompt, selection = TextRange(prompt.length)))
    }
    // External prompt updates (the field is cleared after Send, suggestion chips fill it)
    // are synced into the local value; the echoed keystrokes never touch it.
    LaunchedEffect(prompt) {
        if (prompt != value.text) {
            value = TextFieldValue(prompt, selection = TextRange(prompt.length))
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = AppSize.cardElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.l, vertical = AppSpacing.m),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { changed ->
                        val capped = changed.copy(text = changed.text.take(ChatLimits.PROMPT_MAX_CHARS))
                        value = capped
                        onPromptChange(capped.text)
                    },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(text = stringResource(R.string.chat_composer_placeholder)) },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    shape = RoundedCornerShape(AppRadius.field),
                    maxLines = COMPOSER_MAX_LINES,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                )
                if (streaming) {
                    TextButton(
                        onClick = onStop,
                        modifier = Modifier.defaultMinSize(
                            minWidth = AppSize.minTouchTarget,
                            minHeight = AppSize.minTouchTarget,
                        ),
                        shape = RoundedCornerShape(AppRadius.button),
                    ) {
                        Text(
                            text = stringResource(R.string.chat_stop),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    Button(
                        onClick = onSend,
                        enabled = sendEnabled && prompt.isNotBlank(),
                        modifier = Modifier.defaultMinSize(
                            minWidth = AppSize.minTouchTarget,
                            minHeight = AppSize.minTouchTarget,
                        ),
                        shape = RoundedCornerShape(AppRadius.button),
                    ) {
                        Text(
                            text = stringResource(R.string.chat_send),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            Text(
                text = stringResource(
                    R.string.chat_prompt_counter,
                    prompt.length,
                    ChatLimits.PROMPT_MAX_CHARS,
                ),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = AppSpacing.xs),
            )
        }
    }
}

/** The composer grows with the prompt but never takes the whole screen. */
private const val COMPOSER_MAX_LINES = 6
