package com.dnledger.dnledger.ui.features.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.theme.HankenGrotesk

@Composable
internal fun PersonalBalanceSummaryCard(
    owesMeTotalPaise: Int,
    iOweTotalPaise: Int,
    modifier: Modifier = Modifier,
) {
    val palette = rememberPersonalPalette()
    val netBalancePaise = owesMeTotalPaise - iOweTotalPaise
    val netColor = when {
        netBalancePaise > 0 -> palette.owesMeAccent
        netBalancePaise < 0 -> palette.iOweAccent
        else -> palette.textPrimary
    }
    val cardShape = RoundedCornerShape(22.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.surface)
            .border(1.dp, palette.border, cardShape)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1.35f),
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    text = stringResource(R.string.personal_net_balance),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                Spacer(modifier = Modifier.height(6.dp))
                BasicText(
                    text = AppCurrency.formatPaise(netBalancePaise),
                    maxLines = 1,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = HankenGrotesk,
                        color = netColor,
                        fontSize = 21.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp,
                        fontFeatureSettings = "tnum",
                    ),
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 13.sp,
                        maxFontSize = 21.sp,
                        stepSize = 1.sp,
                    ),
                )
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 10.dp)
                    .fillMaxHeight(0.86f)
                    .width(1.dp)
                    .background(palette.divider),
            )

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.personal_owed_to_you),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.textMuted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                Spacer(modifier = Modifier.height(7.dp))
                BasicText(
                    text = AppCurrency.formatPaiseUnsigned(owesMeTotalPaise),
                    maxLines = 1,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.owesMeAccent,
                        fontSize = 15.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 11.sp,
                        maxFontSize = 15.5.sp,
                        stepSize = 0.5.sp,
                    ),
                )
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 10.dp)
                    .fillMaxHeight(0.86f)
                    .width(1.dp)
                    .background(palette.divider),
            )

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.personal_you_owe),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.textMuted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                Spacer(modifier = Modifier.height(7.dp))
                BasicText(
                    text = AppCurrency.formatPaiseUnsigned(iOweTotalPaise),
                    maxLines = 1,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.iOweAccent,
                        fontSize = 15.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 11.sp,
                        maxFontSize = 15.5.sp,
                        stepSize = 0.5.sp,
                    ),
                )
            }
        }
    }
}
