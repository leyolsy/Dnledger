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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dnledger.dnledger.data.repository.TagRepository
import com.dnledger.dnledger.data.service.TagSummaryPdfService
import com.dnledger.dnledger.domain.model.TagSummary
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.components.DialogTone
import com.dnledger.dnledger.ui.components.DnDialogActionRow
import com.dnledger.dnledger.ui.components.DnDialogContainer
import com.dnledger.dnledger.ui.components.rememberConfirmDialog
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
fun TagSummaryContent(
    viewModel: StudentsViewModel,
    initialTag: String?,
    onDismiss: () -> Unit,
    onOpenStudentDetail: (String) -> Unit,
    initialTagId: String? = null,
) {
    val palette = rememberLedgerPalette()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val confirm = rememberConfirmDialog()

    val summaries by viewModel.observeTagSummaries().collectAsStateWithLifecycle(initialValue = emptyList())
    var selectedTagId by remember(initialTagId) { mutableStateOf(initialTagId) }
    var resolvedInitial by remember(initialTag, initialTagId) { mutableStateOf(initialTagId != null || initialTag == null) }
    var searchQuery by remember { mutableStateOf("") }

    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf("") }
    var renameError by remember { mutableStateOf<String?>(null) }

    var showSubtractDialog by remember { mutableStateOf(false) }
    var subtractAmountInput by remember { mutableStateOf("") }
    var subtractNoteInput by remember { mutableStateOf("") }
    var subtractError by remember { mutableStateOf<String?>(null) }

    var moreExpanded by remember { mutableStateOf(false) }
    var isExportingPdf by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(summaries, initialTag, resolvedInitial) {
        if (!resolvedInitial && initialTag != null && summaries.isNotEmpty()) {
            val match = summaries.firstOrNull { it.tag.equals(initialTag, ignoreCase = true) }
            if (match != null) {
                selectedTagId = match.tagId
            }
            resolvedInitial = true
        }
    }

    val currentTag = remember(summaries, selectedTagId) {
        selectedTagId?.let { id -> summaries.firstOrNull { it.tagId == id } }
    }
    val members by remember(currentTag?.tagId) {
        val id = currentTag?.tagId
        if (id != null) viewModel.observeTagMembers(id) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val subtractions by remember(currentTag?.tagId) {
        val id = currentTag?.tagId
        if (id != null) viewModel.observeTagSubtractions(id) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val filteredSummaries = remember(summaries, searchQuery) {
        val q = searchQuery.trim().removePrefix("#").lowercase(Locale.ROOT)
        if (q.isEmpty()) summaries
        else summaries.filter { it.tag.lowercase(Locale.ROOT).contains(q) }
    }

    fun exportAllTagsPdf() {
        if (isExportingPdf || summaries.isEmpty()) return
        isExportingPdf = true
        scope.launch {
            try {
                val bytes = TagSummaryPdfService.generateAllTagsReport(context, summaries)
                val today = LocalDate.now(ZoneId.systemDefault()).toString()
                TagSummaryPdfService.printTagReport(context, "tags-summary-$today.pdf", bytes)
            } catch (e: Exception) {
                statusNotice = "PDF export failed: ${e.message ?: ""}"
            } finally {
                isExportingPdf = false
            }
        }
    }

    fun exportSingleTagPdf(tag: TagSummary) {
        if (isExportingPdf) return
        isExportingPdf = true
        scope.launch {
            try {
                val bytes = TagSummaryPdfService.generateSingleTagReport(context, tag, members, subtractions)
                val safeTag = Regex("[^a-zA-Z0-9_-]").replace(tag.tag, "_")
                val today = LocalDate.now(ZoneId.systemDefault()).toString()
                TagSummaryPdfService.printTagReport(context, "tag-$safeTag-$today.pdf", bytes)
            } catch (e: Exception) {
                statusNotice = "PDF export failed: ${e.message ?: ""}"
            } finally {
                isExportingPdf = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (currentTag != null) {
                HeaderIconButton(
                    icon = AppIcons.ArrowLeft,
                    contentDescription = "Back to tags",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedTagId = null
                        statusNotice = null
                    },
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.greenSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.Tags,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                        tint = palette.green,
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (currentTag != null) "#${currentTag.tag}" else "Tags",
                    modifier = Modifier.semantics { heading() },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.ink,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp,
                    ),
                )
                val subtitle = if (currentTag != null) {
                    if (currentTag.settledCount > 0) {
                        "${currentTag.studentCount} in · ${currentTag.settledCount} settled"
                    } else if (currentTag.studentCount == 1) {
                        "1 student"
                    } else {
                        "${currentTag.studentCount} students"
                    }
                } else {
                    val totalEntries = summaries.sumOf { it.studentCount }
                    "${summaries.size} ${if (summaries.size == 1) "tag" else "tags"} · $totalEntries ${if (totalEntries == 1) "entry" else "entries"}"
                }
                Text(
                    text = subtitle,
                    maxLines = 1,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.muted,
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }

            if (currentTag != null) {
                HeaderIconButton(
                    icon = AppIcons.Minus,
                    contentDescription = "Subtract from tag",
                    tint = palette.amber,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        subtractAmountInput = ""
                        subtractNoteInput = ""
                        subtractError = null
                        showSubtractDialog = true
                    },
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box {
                    HeaderIconButton(
                        icon = AppIcons.MoreVertical,
                        contentDescription = "More tag actions",
                        onClick = { moreExpanded = true },
                    )
                    DropdownMenu(
                        expanded = moreExpanded,
                        onDismissRequest = { moreExpanded = false },
                        containerColor = palette.surface,
                    ) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = AppIcons.FileText,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = palette.ink,
                                )
                            },
                            text = { Text("Export PDF summary", color = palette.ink) },
                            enabled = !isExportingPdf,
                            onClick = {
                                moreExpanded = false
                                exportSingleTagPdf(currentTag)
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = AppIcons.SlidersHorizontal,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = palette.ink,
                                )
                            },
                            text = { Text("Rename or merge", color = palette.ink) },
                            onClick = {
                                moreExpanded = false
                                renameInput = currentTag.tag
                                renameError = null
                                showRenameDialog = true
                            },
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = palette.line,
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = AppIcons.Trash2,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = palette.danger,
                                )
                            },
                            text = { Text("Delete tag", color = palette.danger) },
                            onClick = {
                                moreExpanded = false
                                scope.launch {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val countText = if (currentTag.studentCount == 1) "1 student" else "${currentTag.studentCount} students"
                                    val confirmed = confirm.show(
                                        title = "Delete #${currentTag.tag}?",
                                        message = if (currentTag.totalSubtractedPaise > 0) {
                                            "This removes the tag label from $countText and restores its subtracted amounts back to each student's main balance."
                                        } else {
                                            "This removes the tag label from $countText. Student transactions and balances won't change."
                                        },
                                        confirmLabel = "Delete tag",
                                        isDestructive = true,
                                        detailLabel = "#${currentTag.tag} · $countText · Remaining ${AppCurrency.formatPaise(currentTag.netPaise)}",
                                    )
                                    if (confirmed) {
                                        viewModel.deleteTag(currentTag.tagId)
                                        selectedTagId = null
                                        statusNotice = "Deleted #${currentTag.tag}"
                                    }
                                }
                            },
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
            } else if (summaries.isNotEmpty()) {
                HeaderIconButton(
                    icon = AppIcons.FileText,
                    contentDescription = "Export all tags PDF",
                    onClick = { exportAllTagsPdf() },
                )
                Spacer(modifier = Modifier.width(6.dp))
            }

            HeaderIconButton(
                icon = AppIcons.X,
                contentDescription = "Close",
                onClick = onDismiss,
            )
        }

        statusNotice?.let { notice ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.ink)
                    .clickable { statusNotice = null }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.onInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }

        if (currentTag != null) {
            TagDetailBody(
                tag = currentTag,
                members = members,
                subtractions = subtractions,
                viewModel = viewModel,
                onOpenStudentDetail = onOpenStudentDetail,
                onFeedback = { msg -> statusNotice = msg },
            )
        } else {
            TagListBody(
                summaries = filteredSummaries,
                totalCount = summaries.size,
                searchQuery = searchQuery,
                onSearchChange = { searchQuery = it },
                onSelect = { item ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    statusNotice = null
                    selectedTagId = item.tagId
                },
            )
        }
    }

    // Subtract from tag pool dialog
    val tagForSub = currentTag
    if (showSubtractDialog && tagForSub != null) {
        val currentNet = tagForSub.netPaise
        val parsedPreview = runCatching { AppCurrency.parseRupeesToPaise(subtractAmountInput) }.getOrNull() ?: 0
        val projectedNet = currentNet - parsedPreview
        val positiveCount = remember(members) { members.count { it.isCredit && it.amountPaise > 0 } }

        DnDialogContainer(
            title = "Subtract from #${tagForSub.tag}",
            subtitle = "Remaining ${AppCurrency.formatPaise(currentNet)}" +
                if (positiveCount > 0) " · split by share" else "",
            icon = AppIcons.Minus,
            tone = DialogTone.WARNING,
            onDismissRequest = { showSubtractDialog = false },
        ) {
            OutlinedTextField(
                value = subtractAmountInput,
                onValueChange = {
                    subtractAmountInput = it
                    subtractError = null
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("Amount to subtract") },
                prefix = { Text("₹ ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.amber,
                    unfocusedBorderColor = palette.line,
                ),
            )

            if (currentNet > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val halfPaise = currentNet / 2
                    if (halfPaise > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(palette.shareTrack)
                                .clickable {
                                    subtractAmountInput = paiseToPlainRupees(halfPaise)
                                    subtractError = null
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "Half (${AppCurrency.formatPaiseUnsigned(halfPaise)})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = HankenGrotesk,
                                    color = palette.ink,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(palette.shareTrack)
                            .clickable {
                                subtractAmountInput = paiseToPlainRupees(currentNet)
                                subtractError = null
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "All (${AppCurrency.formatPaiseUnsigned(currentNet)})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.ink,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = subtractNoteInput,
                onValueChange = { subtractNoteInput = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("Note (optional, e.g. Bus advance)") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.amber,
                    unfocusedBorderColor = palette.line,
                ),
            )

            if (parsedPreview > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                val isOver = projectedNet < 0
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isOver) palette.amberSoft else palette.shareTrack)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    val splitInfo = if (positiveCount > 0) {
                        " · auto-split across $positiveCount ${if (positiveCount == 1) "student" else "students"} and deducted from main balances"
                    } else ""
                    Text(
                        text = "New remaining: ${AppCurrency.formatPaise(projectedNet)}$splitInfo",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = if (isOver) palette.amber else palette.ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }

            subtractError?.let { err ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.danger,
                        fontSize = 12.sp,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
            DnDialogActionRow(
                cancelLabel = "Cancel",
                confirmLabel = "Subtract",
                tone = DialogTone.WARNING,
                confirmEnabled = parsedPreview > 0,
                onCancel = { showSubtractDialog = false },
                onConfirm = {
                    val amt = runCatching { AppCurrency.parseRupeesToPaise(subtractAmountInput) }.getOrNull()
                    if (amt == null || amt <= 0) {
                        subtractError = "Enter an amount above ₹0."
                    } else {
                        scope.launch {
                            try {
                                viewModel.addTagSubtraction(tagForSub.tagId, amt, subtractNoteInput)
                                showSubtractDialog = false
                                statusNotice = "Subtracted ${AppCurrency.formatPaiseUnsigned(amt)} from #${tagForSub.tag}"
                            } catch (e: Exception) {
                                subtractError = e.message ?: "Could not subtract."
                            }
                        }
                    }
                },
            )
        }
    }

    // Rename / Merge dialog
    val tagForRename = currentTag
    if (showRenameDialog && tagForRename != null) {
        val cleaned = TagRepository.cleanTagName(renameInput)
        val mergeTarget = remember(summaries, cleaned, tagForRename.tagId) {
            if (cleaned == null) null
            else summaries.firstOrNull {
                it.tagId != tagForRename.tagId && it.tag.equals(cleaned, ignoreCase = true)
            }
        }
        DnDialogContainer(
            title = if (mergeTarget != null) "Merge tags?" else "Rename #${tagForRename.tag}",
            subtitle = if (mergeTarget != null) "Combines into #${mergeTarget.tag}" else "Updates every entry in place",
            icon = if (mergeTarget != null) AppIcons.Tags else AppIcons.Tag,
            tone = if (mergeTarget != null) DialogTone.WARNING else DialogTone.NORMAL,
            onDismissRequest = { showRenameDialog = false },
        ) {
            OutlinedTextField(
                value = renameInput,
                onValueChange = {
                    renameInput = it
                    renameError = null
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("New tag name") },
                prefix = { Text("#") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.green,
                    unfocusedBorderColor = palette.line,
                ),
            )
            if (mergeTarget != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.amberSoft)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = "#${mergeTarget.tag} already exists. Saving combines both tags into one, keeping each student listed only once.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.amber,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        ),
                    )
                }
            }
            renameError?.let { err ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.danger,
                        fontSize = 12.sp,
                    ),
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            DnDialogActionRow(
                cancelLabel = "Cancel",
                confirmLabel = if (mergeTarget != null) "Merge" else "Rename",
                tone = if (mergeTarget != null) DialogTone.WARNING else DialogTone.NORMAL,
                confirmEnabled = cleaned != null,
                onCancel = { showRenameDialog = false },
                onConfirm = {
                    val target = cleaned ?: return@DnDialogActionRow
                    scope.launch {
                        try {
                            val result = viewModel.renameOrMergeTag(tagForRename.tagId, target)
                            showRenameDialog = false
                            if (result.wasMerged) {
                                selectedTagId = mergeTarget?.tagId
                                val capNote = if (result.cappedStudents > 0) {
                                    " (${result.cappedStudents} capped to entry amount)"
                                } else ""
                                statusNotice = "Merged into #${result.finalTagName}$capNote"
                            } else {
                                statusNotice = "Renamed to #${result.finalTagName}"
                            }
                        } catch (e: Exception) {
                            renameError = e.message ?: "Could not rename tag."
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun TagListBody(
    summaries: List<TagSummary>,
    totalCount: Int,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onSelect: (TagSummary) -> Unit,
) {
    val palette = rememberLedgerPalette()
    val cardShape = RoundedCornerShape(18.dp)

    val totalIn = remember(summaries) { summaries.sumOf { it.totalReceivedPaise } }
    val totalOut = remember(summaries) { summaries.sumOf { it.totalOutPaise } }
    val totalNet = totalIn - totalOut
    val totalVolume = remember(summaries) { summaries.sumOf { abs(it.netPaise).toLong() } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (totalCount > 0) {
            item(key = "tags-summary-card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(palette.surface)
                        .border(1.dp, palette.line, cardShape)
                        .padding(16.dp),
                ) {
                    Text(
                        text = "REMAINING TAGGED",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.muted,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.7.sp,
                        ),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = AppCurrency.formatPaise(totalNet),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = HankenGrotesk,
                            color = when {
                                totalNet > 0 -> palette.green
                                totalNet < 0 -> palette.amber
                                else -> palette.muted
                            },
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(palette.shareTrack),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        val positiveParts = summaries.map { abs(it.netPaise) }.filter { it > 0 }
                        val sumPos = positiveParts.sum().coerceAtLeast(1)
                        positiveParts.take(6).forEachIndexed { idx, amt ->
                            val weight = (amt.toFloat() / sumPos.toFloat()).coerceAtLeast(0.03f)
                            val alpha = when (idx % 3) {
                                0 -> 1f
                                1 -> 0.6f
                                else -> 0.35f
                            }
                            Box(
                                modifier = Modifier
                                    .weight(weight)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(palette.green.copy(alpha = alpha)),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "In ${AppCurrency.formatPaise(totalIn)}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = HankenGrotesk,
                                color = if (totalIn > 0) palette.green else palette.muted,
                                fontSize = 12.sp,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                        Text(
                            text = "Out ${AppCurrency.formatPaise(-totalOut)}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = HankenGrotesk,
                                color = if (totalOut > 0) palette.amber else palette.muted,
                                fontSize = 12.sp,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }
            }
        }

        if (totalCount > 3) {
            item(key = "tags-search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text("Search tags") },
                    leadingIcon = {
                        Icon(
                            imageVector = AppIcons.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = palette.muted,
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.green,
                        unfocusedBorderColor = palette.line,
                        focusedContainerColor = palette.surface,
                        unfocusedContainerColor = palette.surface,
                    ),
                )
            }
        }

        item(key = "tags-list-card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.surface)
                    .border(1.dp, palette.line, cardShape),
            ) {
                if (summaries.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (searchQuery.isNotBlank()) "No matching tags" else "No tags yet",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.ink,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "Try a different search."
                            } else {
                                "Tap any student transaction to assign a full or partial tag."
                            },
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.muted,
                                fontSize = 12.5.sp,
                            ),
                        )
                    }
                } else {
                    summaries.forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(thickness = 1.dp, color = palette.line)
                        }
                        val shareFraction = if (totalVolume > 0L) {
                            (abs(item.netPaise).toFloat() / totalVolume.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        TagListRow(
                            item = item,
                            shareFraction = shareFraction,
                            onSelect = { onSelect(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TagListRow(
    item: TagSummary,
    shareFraction: Float,
    onSelect: () -> Unit,
) {
    val palette = rememberLedgerPalette()
    val netColor = when {
        item.netPaise > 0 -> palette.green
        item.netPaise < 0 -> palette.amber
        else -> palette.muted
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clickable(onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (item.netPaise < 0) palette.amberSoft else palette.greenSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = AppIcons.Tag,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = if (item.netPaise < 0) palette.amber else palette.green,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "#${item.tag}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(modifier = Modifier.height(2.dp))
            val studentText = if (item.studentCount == 1) "1 student" else "${item.studentCount} students"
            val pctText = if (shareFraction > 0f) " · ${(shareFraction * 100f).roundToInt().coerceAtLeast(1)}%" else ""
            Text(
                text = "$studentText$pctText",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.muted,
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                ),
            )
            if (shareFraction > 0f) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(palette.shareTrack),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(shareFraction.coerceAtLeast(0.04f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (item.netPaise < 0) palette.amber else palette.green),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = if (item.netPaise == 0) "Settled" else AppCurrency.formatPaise(item.netPaise),
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = HankenGrotesk,
                    color = netColor,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
            )
            Text(
                text = if (item.totalSubtractedPaise > 0) {
                    "of ${AppCurrency.formatPaiseUnsigned(item.totalReceivedPaise)}"
                } else {
                    "In ${AppCurrency.formatPaiseUnsigned(item.totalReceivedPaise)}"
                },
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.muted,
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = AppIcons.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = palette.chevron,
        )
    }
}

@Composable
internal fun HeaderIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color? = null,
) {
    val palette = rememberLedgerPalette()
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.line, shape)
            .semantics { role = Role.Button }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(18.dp),
            tint = tint ?: palette.ink,
        )
    }
}
