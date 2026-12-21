package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk

enum class StudentSortOrder(val label: String) {
    RECENTLY_ACTIVE("Recently active"),
    HIGHEST_BALANCE("Highest balance"),
    NAME("Name (A–Z)"),
}

@Composable
fun StudentSortMenu(
    current: StudentSortOrder,
    onSelect: (StudentSortOrder) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberLedgerPalette()
    var expanded by remember { mutableStateOf(false) }
    val buttonShape = RoundedCornerShape(12.dp)

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(buttonShape)
                .semantics {
                    role = Role.Button
                    contentDescription = "Sort students"
                }
                .clickable { expanded = true },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(buttonShape)
                    .background(palette.surface)
                    .border(1.dp, palette.line, buttonShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.ArrowUpDown,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = palette.ink,
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = palette.surface,
        ) {
            StudentSortOrder.entries.forEach { order ->
                val isSelected = order == current
                DropdownMenuItem(
                    text = {
                        Text(
                            text = order.label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = HankenGrotesk,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) palette.green else palette.ink,
                            ),
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(order)
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = AppIcons.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = palette.green,
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}
