package com.dnledger.dnledger.ui.features.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.model.PersonalItem
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import java.util.Locale

@Composable
fun PersonalItemCard(
    item: PersonalItem,
    remainingPaise: Int,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberPersonalPalette()
    val isOwesMe = item.direction == PersonalDirection.OWES_ME
    val accent = if (isOwesMe) palette.owesMeAccent else palette.iOweAccent
    val avatarBg = if (isOwesMe) palette.owesMeAvatarBg else palette.iOweAvatarBg

    val initials = item.personName.trim()
        .split(Regex("""\s+"""))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { part ->
            part.first().toString().uppercase(Locale.ROOT)
        }

    val cardShape = RoundedCornerShape(20.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(cardShape)
            .background(palette.surface)
            .border(1.dp, palette.border, cardShape)
            .clickable { onTap() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(avatarBg, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (initials.isNotEmpty()) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = HankenGrotesk,
                            color = accent,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                } else {
                    Icon(
                        imageVector = AppIcons.User,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = accent,
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.personName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                val note = item.note
                if (!note.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = note,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.textMuted,
                            fontSize = 12.sp,
                        ),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = AppCurrency.formatPaiseUnsigned(remainingPaise),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = HankenGrotesk,
                        color = accent,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                )
                if (remainingPaise != item.originalAmountPaise) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = "of ${AppCurrency.formatPaiseUnsigned(item.originalAmountPaise)}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.textMuted,
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }
    }
}
