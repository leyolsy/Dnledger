package com.dnledger.dnledger.ui.features.home.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.features.home.rememberHomePalette
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StudentRosterSnippet(
    students: List<Student>,
    balances: Map<String, PaiseBalance>,
    totalStudentCount: Int = students.size,
    onViewAll: (() -> Unit)?,
    onStudentTap: (String) -> Unit,
) {
    if (students.isEmpty()) return

    val palette = rememberHomePalette()
    val listState = rememberLazyListState()
    val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    val positiveCustodyTotal = remember(balances) {
        balances.values.filter { it.paise > 0 }.sumOf { it.paise.toLong() }.toFloat()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.home_active_custody_count, totalStudentCount)
                    .uppercase(Locale.ROOT),
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.78.sp,
                ),
            )
            if (onViewAll != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onViewAll)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.action_view_all),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.green,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                    Icon(
                        imageVector = AppIcons.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = palette.green,
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val cardWidth = (maxWidth * 0.72f).coerceIn(236.dp, 310.dp)

            LazyRow(
                state = listState,
                flingBehavior = snapBehavior,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(students, key = { it.id }) { student ->
                    val balancePaise = balances[student.id]?.paise ?: 0
                    val shareFraction = if (balancePaise > 0 && positiveCustodyTotal > 0f) {
                        (balancePaise.toFloat() / positiveCustodyTotal).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val sharePct = shareFraction * 100f
                    val balanceText = if (balancePaise < 0) {
                        AppCurrency.formatPaise(balancePaise)
                    } else {
                        AppCurrency.formatPaiseUnsigned(balancePaise)
                    }
                    val shareLabel = when {
                        balancePaise < 0 -> stringResource(R.string.home_overdrawn)
                        balancePaise == 0 -> stringResource(R.string.home_pct_of_custody, 0)
                        sharePct < 1f -> stringResource(R.string.home_pct_less_than_one)
                        else -> stringResource(R.string.home_pct_of_custody, sharePct.roundToInt())
                    }
                    val balanceColor = when {
                        balancePaise < 0 -> palette.danger
                        balancePaise > 0 -> palette.green
                        else -> palette.muted
                    }
                    val barColor = if (balancePaise < 0) palette.danger else palette.green
                    val barFillWidth = when {
                        balancePaise > 0 -> shareFraction.coerceAtLeast(0.02f)
                        else -> 0f
                    }

                    val cardShape = RoundedCornerShape(18.dp)
                    val a11yLabel = "${student.name}, balance $balanceText"

                    Column(
                        modifier = Modifier
                            .width(cardWidth)
                            .clip(cardShape)
                            .background(palette.surface)
                            .border(1.dp, palette.line, cardShape)
                            .clickable { onStudentTap(student.id) }
                            .semantics { contentDescription = a11yLabel }
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(palette.greenSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = safeInitial(student.name),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = HankenGrotesk,
                                        color = palette.green,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = student.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = HankenGrotesk,
                                        color = palette.ink,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                )
                                Text(
                                    text = if (student.phone.isNullOrBlank()) "—" else student.phone,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = HankenGrotesk,
                                        color = palette.muted,
                                        fontSize = 12.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }
                            Icon(
                                imageVector = AppIcons.ChevronRight,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = palette.chevron,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(palette.shareTrack),
                        ) {
                            if (barFillWidth > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(barFillWidth)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(barColor),
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = palette.line,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                Text(
                                    text = shareLabel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = HankenGrotesk,
                                        color = palette.muted,
                                        fontSize = 12.sp,
                                    ),
                                )
                                Text(
                                    text = balanceText,
                                    maxLines = 1,
                                    softWrap = false,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = HankenGrotesk,
                                        color = balanceColor,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun safeInitial(name: String): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "S"
    val cp = trimmed.codePointAt(0)
    return String(Character.toChars(cp)).uppercase(Locale.ROOT)
}
