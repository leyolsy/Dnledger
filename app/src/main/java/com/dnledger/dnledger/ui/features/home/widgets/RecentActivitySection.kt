package com.dnledger.dnledger.ui.features.home.widgets

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionTagView
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.domain.util.AppDate
import com.dnledger.dnledger.ui.features.home.rememberHomePalette
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import com.dnledger.dnledger.ui.util.rememberReduceMotion
import java.util.Locale
import kotlin.math.abs

enum class ActivityFilter(val labelRes: Int) {
    ALL(R.string.action_all),
    IN(R.string.home_filter_in),
    OUT(R.string.home_filter_out),
}

@Composable
fun RecentActivitySection(
    transactions: List<Transaction>,
    studentNames: Map<String, String>,
    selectedFilter: ActivityFilter,
    onSelectFilter: (ActivityFilter) -> Unit,
    onTransactionTap: (String) -> Unit,
    onTagTap: (String) -> Unit,
    modifier: Modifier = Modifier,
    tagsByTransaction: Map<String, List<TransactionTagView>> = emptyMap(),
) {
    val palette = rememberHomePalette()
    val cardShape = RoundedCornerShape(18.dp)
    val filterDesc = stringResource(R.string.home_filter_activity)

    val filteredTransactions = remember(transactions, selectedFilter) {
        when (selectedFilter) {
            ActivityFilter.ALL -> transactions
            ActivityFilter.IN -> transactions.filter { it.signedAmountPaise > 0 }
            ActivityFilter.OUT -> transactions.filter { it.signedAmountPaise < 0 }
        }
    }

    val groupedByDate = remember(filteredTransactions) {
        buildList<Pair<String, MutableList<Transaction>>> {
            for (tx in filteredTransactions) {
                val label = AppDate.formatShort(tx.date)
                val last = lastOrNull()
                if (last != null && last.first == label) {
                    last.second.add(tx)
                } else {
                    add(label to mutableListOf(tx))
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 24.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.home_recent_activity).uppercase(Locale.ROOT),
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
            Row(
                modifier = Modifier
                    .selectableGroup()
                    .semantics { contentDescription = filterDesc },
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ActivityFilter.entries.forEach { filter ->
                    val isSelected = selectedFilter == filter
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (isSelected) palette.ink else palette.surface)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) palette.ink else palette.line,
                                shape = RoundedCornerShape(99.dp),
                            )
                            .semantics {
                                role = Role.RadioButton
                                selected = isSelected
                            }
                            .clickable { onSelectFilter(filter) }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(filter.labelRes),
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = HankenGrotesk,
                                color = if (isSelected) palette.onInk else palette.muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(palette.surface)
                .border(1.dp, palette.line, cardShape),
        ) {
            if (groupedByDate.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_no_entries),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 28.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.muted,
                        fontSize = 13.sp,
                    ),
                )
            } else {
                var runningIndex = 0
                groupedByDate.forEachIndexed { groupIndex, (dateLabel, groupItems) ->
                    if (groupIndex > 0) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = palette.line,
                        )
                    }
                    val netPaise = groupItems
                        .sumOf { it.signedAmountPaise }
                    val countLabel = if (groupItems.size == 1) {
                        stringResource(R.string.home_entry_count_one)
                    } else {
                        stringResource(R.string.home_entry_count_other, groupItems.size)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.dayBg)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = dateLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                        Text(
                            text = "$countLabel · ${AppCurrency.formatPaise(netPaise)}",
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = palette.line,
                    )

                    groupItems.forEachIndexed { index, tx ->
                        if (index > 0) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = palette.line,
                            )
                        }
                        val animDelay = (runningIndex * 40).coerceAtMost(280)
                        runningIndex++
                        HomeActivityRow(
                            transaction = tx,
                            tags = tagsByTransaction[tx.id].orEmpty(),
                            studentName = studentNames[tx.studentId] ?: stringResource(R.string.tx_default_student),
                            animDelayMs = animDelay,
                            filterKey = selectedFilter,
                            onTap = { onTransactionTap(tx.studentId) },
                            onTagTap = onTagTap,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeActivityRow(
    transaction: Transaction,
    tags: List<TransactionTagView>,
    studentName: String,
    animDelayMs: Int,
    filterKey: ActivityFilter,
    onTap: () -> Unit,
    onTagTap: (String) -> Unit,
) {
    val palette = rememberHomePalette()
    val reduceMotion = rememberReduceMotion()
    var visible by remember(transaction.id, filterKey) { mutableStateOf(reduceMotion) }
    LaunchedEffect(transaction.id, filterKey) {
        visible = true
    }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(durationMillis = 360, delayMillis = animDelayMs, easing = EaseOutCubic)
        },
        label = "txRowAlpha",
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 12f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(durationMillis = 360, delayMillis = animDelayMs, easing = EaseOutCubic)
        },
        label = "txRowOffset",
    )

    val activeTags = tags.filter { it.amountPaise > 0 }
    val isCredit = transaction.isCredit
    val hasTags = activeTags.isNotEmpty()
    val accent = if (isCredit) palette.green else palette.amber
    val iconBg = if (isCredit) palette.greenSoft else palette.amberSoft
    val rowBg = if (hasTags) iconBg.copy(alpha = 0.25f) else androidx.compose.ui.graphics.Color.Transparent
    val txAbsPaise = abs(transaction.amountPaise)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .graphicsLayer {
                this.alpha = alpha
                translationY = offsetY
            }
            .clickable(onClick = onTap)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isCredit) AppIcons.ArrowDownLeft else AppIcons.ArrowUpRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = accent,
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = studentName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(modifier = Modifier.height(3.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = transaction.type.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.muted,
                        fontSize = 12.sp,
                    ),
                )
                if (transaction.type == TransactionType.RECEIVED &&
                    transaction.paymentMode != null
                ) {
                    ActivityTagPill(
                        label = transaction.paymentMode!!.label,
                        bgColor = palette.tagBg,
                        textColor = palette.ink,
                    )
                }
                activeTags.forEach { tagView ->
                    val label = if (tagView.amountPaise < txAbsPaise || activeTags.size > 1) {
                        "#${tagView.tagName} · ${AppCurrency.formatPaiseUnsigned(tagView.amountPaise)}"
                    } else {
                        "#${tagView.tagName}"
                    }
                    ActivityTagPill(
                        label = label,
                        bgColor = iconBg,
                        textColor = accent,
                        onClick = { onTagTap(tagView.tagId) },
                    )
                }
                val note = transaction.note
                if (!note.isNullOrBlank()) {
                    Text(
                        text = "· $note",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.muted,
                            fontSize = 12.sp,
                        ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(2.dp))

        Text(
            text = AppCurrency.formatPaise(transaction.signedAmountPaise),
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = HankenGrotesk,
                color = accent,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

@Composable
private fun ActivityTagPill(
    label: String,
    bgColor: androidx.compose.ui.graphics.Color,
    textColor: androidx.compose.ui.graphics.Color,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
            )
            .padding(horizontal = 7.dp, vertical = 1.dp),
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = HankenGrotesk,
                color = textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}
