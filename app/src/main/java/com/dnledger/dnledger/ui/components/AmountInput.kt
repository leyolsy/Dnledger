package com.dnledger.dnledger.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import com.dnledger.dnledger.ui.theme.AmountTextStyles
import com.dnledger.dnledger.ui.theme.spacing

private val amountFilter = Regex("""^\d{0,9}(\.\d{0,2})?""")
private const val maxAmountChars = 12

internal fun filterAmount(value: TextFieldValue): TextFieldValue {
    val matched = amountFilter.find(value.text)?.value ?: ""
    val truncated = matched.take(maxAmountChars)
    return if (truncated == value.text) {
        value
    } else {
        TextFieldValue(
            text = truncated,
            selection = TextRange(truncated.length),
        )
    }
}

@Composable
fun AmountInput(
    modifier: Modifier = Modifier,
    value: TextFieldValue? = null,
    onValueChange: ((TextFieldValue) -> Unit)? = null,
    label: String = "Amount",
    hint: String? = null,
    errorText: String? = null,
) {
    val spacing = MaterialTheme.spacing
    var internalValue by remember { mutableStateOf(TextFieldValue()) }
    val currentValue = value ?: internalValue
    val focusRequester = remember { FocusRequester() }

    val supporting: (@Composable () -> Unit)? = if (errorText != null) {
        { Text(text = errorText) }
    } else {
        null
    }

    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        TextField(
            value = currentValue,
            onValueChange = { incoming ->
                val filtered = filterAmount(incoming)
                internalValue = filtered
                onValueChange?.invoke(filtered)
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            textStyle = AmountTextStyles.amount,
            placeholder = {
                Text(
                    text = hint ?: "0",
                    style = AmountTextStyles.amount,
                )
            },
            prefix = {
                Text(
                    text = "₹ ",
                    style = AmountTextStyles.amount,
                )
            },
            supportingText = supporting,
            isError = errorText != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
    }

    LaunchedEffect(focusRequester) {
        focusRequester.requestFocus()
    }
}
