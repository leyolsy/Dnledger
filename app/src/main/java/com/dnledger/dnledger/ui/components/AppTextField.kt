package com.dnledger.dnledger.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import com.dnledger.dnledger.ui.theme.spacing

@Composable
fun AppTextField(
    label: String,
    modifier: Modifier = Modifier,
    value: TextFieldValue? = null,
    onValueChange: ((TextFieldValue) -> Unit)? = null,
    hint: String? = null,
    helperText: String? = null,
    keyboardType: KeyboardType? = null,
    required: Boolean = false,
    errorText: String? = null,
    prefix: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    maxLines: Int = 1,
    enabled: Boolean = true,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    var internalValue by remember { mutableStateOf(TextFieldValue()) }
    val currentValue = value ?: internalValue

    val supporting: (@Composable () -> Unit)? = when {
        errorText != null -> {
            { Text(text = errorText) }
        }

        helperText != null -> {
            { Text(text = helperText) }
        }

        else -> null
    }

    val wrappedPrefix: (@Composable () -> Unit)? = if (prefix != null) {
        {
            Box(modifier = Modifier.padding(start = spacing.md)) {
                prefix()
            }
        }
    } else {
        null
    }

    val placeholderSlot: (@Composable () -> Unit)? = if (hint != null) {
        { Text(text = hint) }
    } else {
        null
    }

    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                modifier = Modifier.weight(1f, fill = false),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
            )
            if (required) {
                Text(
                    text = " *",
                    color = colorScheme.error,
                )
            }
        }
        Spacer(modifier = Modifier.height(spacing.xs))
        TextField(
            value = currentValue,
            onValueChange = { incoming ->
                internalValue = incoming
                onValueChange?.invoke(incoming)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            placeholder = placeholderSlot,
            prefix = wrappedPrefix,
            suffix = suffix,
            supportingText = supporting,
            isError = errorText != null,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType ?: KeyboardType.Text),
            maxLines = maxLines,
        )
    }
}
