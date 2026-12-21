package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dnledger.dnledger.domain.model.TagSummary
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.AmountTextStyles
import com.dnledger.dnledger.ui.theme.DNledgerTheme
import com.dnledger.dnledger.ui.theme.spacing
import java.util.Locale

@Composable
fun TagSummaryContent(
    viewModel: StudentsViewModel,
    initialTag: String?,
    onDismiss: () -> Unit,
    onOpenStudentDetail: (String) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var summaries by remember { mutableStateOf<List<TagSummary>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedTag by remember { mutableStateOf<TagSummary?>(null) }
    var tagTransactions by remember { mutableStateOf<List<Transaction>>(emptyList()) }
    var loadingTransactions by remember { mutableStateOf(false) }

    fun select(tag: TagSummary) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        selectedTag = tag
        loadingTransactions = true
    }

    LaunchedEffect(Unit) {
        try {
            summaries = viewModel.getTagSummaries()
        } catch (_: Exception) {
        }
        isLoading = false
        if (initialTag != null) {
            val matched = summaries.firstOrNull {
                it.tag.lowercase(Locale.ROOT) == initialTag.lowercase(Locale.ROOT)
            } ?: TagSummary(initialTag, 0, 0, 0, 0)
            select(matched)
        }
    }

    LaunchedEffect(selectedTag) {
        val tag = selectedTag ?: return@LaunchedEffect
        try {
            tagTransactions = viewModel.getTransactionsByTag(tag.tag)
        } catch (_: Exception) {
        }
        loadingTransactions = false
    }

    val currentTag = selectedTag
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (currentTag != null) {
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedTag = null
                        tagTransactions = emptyList()
                    },
                ) {
                    Icon(
                        imageVector = AppIcons.ArrowLeft,
                        contentDescription = "Back to all tags",
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(spacing.radiusSm))
                        .background(colorScheme.secondary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.Tags,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = colorScheme.secondary,
                    )
                }
            }
            Spacer(modifier = Modifier.width(spacing.sm))
            Text(
                text = if (currentTag != null) "#${currentTag.tag}" else "Tags Summary",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = AppIcons.X,
                    contentDescription = "Close",
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                currentTag != null -> {
                    TagDetailBody(
                        tag = currentTag,
                        transactions = tagTransactions,
                        isLoading = loadingTransactions,
                        students = uiState.students,
                        onOpenStudentDetail = onOpenStudentDetail,
                    )
                }
                else -> {
                    TagListBody(
                        summaries = summaries,
                        onSelect = ::select,
                    )
                }
            }
        }
    }
}

@Composable
private fun TagListBody(
    summaries: List<TagSummary>,
    onSelect: (TagSummary) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    if (summaries.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.padding(spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = AppIcons.Tag,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                )
                Spacer(modifier = Modifier.height(spacing.md))
                Text(
                    text = "No tagged transactions yet",
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                Text(
                    text = "Add tags when recording transactions (e.g. #exam, #picnic, #uniform) to track event and purpose totals here.",
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = spacing.md, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        items(summaries, key = { it.tag }) { item ->
            TagCard(
                item = item,
                onSelect = { onSelect(item) },
            )
        }
    }
}

@Composable
private fun TagCard(
    item: TagSummary,
    onSelect: () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(spacing.radiusMd)
    val netColor = moneyColor(item.netPaise, colorScheme)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainerHighest.copy(alpha = 0.35f))
            .border(1.dp, colorScheme.outlineVariant.copy(alpha = 0.3f), shape)
            .clickable(onClick = onSelect)
            .padding(spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(spacing.radiusSm))
                .background(colorScheme.secondary.copy(alpha = 0.12f))
                .padding(horizontal = spacing.sm, vertical = spacing.xs),
        ) {
            Text(
                text = "#${item.tag}",
                modifier = Modifier.widthIn(max = 160.dp),
                color = colorScheme.secondary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        Spacer(modifier = Modifier.width(spacing.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${item.transactionCount} transaction${if (item.transactionCount == 1) "" else "s"}",
                color = colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = "Received: ${AppCurrency.formatPaise(item.totalReceivedPaise)}  •  Returned: ${AppCurrency.formatPaise(item.totalGivenPaise)}",
                color = colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = AppCurrency.formatPaise(item.netPaise),
                style = AmountTextStyles.small.copy(
                    color = netColor,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = "Net",
                color = colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
            )
        }
        Spacer(modifier = Modifier.width(spacing.xs))
        Icon(
            imageVector = AppIcons.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = colorScheme.onSurfaceVariant,
        )
    }
}

@Preview
@Composable
private fun TagSummaryListPreview() {
    DNledgerTheme {
        TagListBody(
            summaries = listOf(
                TagSummary("exam", 150000, 50000, 100000, 4),
                TagSummary("picnic", 0, 25000, -25000, 2),
                TagSummary("uniform", 32000, 0, 32000, 1),
            ),
            onSelect = {},
        )
    }
}
