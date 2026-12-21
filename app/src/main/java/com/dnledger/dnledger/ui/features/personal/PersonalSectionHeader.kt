package com.dnledger.dnledger.ui.features.personal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import java.util.Locale

@Composable
fun PersonalSectionHeader(
    title: String,
    count: Int,
    totalPaise: Int,
    color: Color,
    @Suppress("UNUSED_PARAMETER") badgeBackground: Color = color.copy(alpha = 0.14f),
    modifier: Modifier = Modifier,
) {
    val palette = rememberPersonalPalette()
    val headingText = stringResource(
        R.string.personal_section_heading,
        title.uppercase(Locale.getDefault()),
        count,
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = headingText,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = HankenGrotesk,
                color = palette.textMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.78.sp,
            ),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = AppCurrency.formatPaiseUnsigned(totalPaise),
            maxLines = 1,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = HankenGrotesk,
                color = color,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}
