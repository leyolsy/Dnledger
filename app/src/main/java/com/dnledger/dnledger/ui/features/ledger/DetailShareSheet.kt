package com.dnledger.dnledger.ui.features.ledger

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dnledger.dnledger.data.service.ShareService
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.DNledgerTheme
import com.dnledger.dnledger.ui.theme.spacing
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DetailShareContent(
    student: Student,
    balance: PaiseBalance,
    transactions: List<Transaction>,
    onDismiss: () -> Unit,
    onLoadStatementData: (suspend () -> Triple<Student, PaiseBalance, List<Transaction>>)? = null,
    onLaunchFailed: () -> Unit = {},
    onCopied: () -> Unit = {},
    onPdfFailed: () -> Unit = {},
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var isGeneratingPdf by remember { mutableStateOf(false) }

    fun shareAndReport(launch: () -> Boolean) {
        scope.launch(Dispatchers.IO) {
            val launched = try {
                launch()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            withContext(Dispatchers.Main) {
                onDismiss()
                if (!launched) {
                    onLaunchFailed()
                }
            }
        }
    }

    fun generateAndSharePdf() {
        if (isGeneratingPdf) return
        isGeneratingPdf = true
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            try {
                val (freshStudent, freshBalance, freshTransactions) =
                    onLoadStatementData?.invoke() ?: Triple(student, balance, transactions)
                val pdfBytes = StudentStatementPdfServiceBridge.generateStatement(
                    context = context,
                    student = freshStudent,
                    balance = freshBalance,
                    transactions = freshTransactions,
                )
                val today = DateTimeFormatter.ISO_LOCAL_DATE.format(LocalDate.now())
                val sanitized = Regex("[^a-zA-Z0-9_-]").replace(freshStudent.name, "_")
                StudentStatementPdfServiceBridge.printStatementPdf(
                    context = context,
                    documentName = "statement-$sanitized-$today.pdf",
                    bytes = pdfBytes,
                )
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onPdfFailed()
            } finally {
                isGeneratingPdf = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
            .padding(bottom = spacing.md),
    ) {
        Text(
            text = "Share & Export",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        Text(
            text = "Remind via message or export official PDF statement",
            color = colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(modifier = Modifier.height(spacing.md))

        Row(modifier = Modifier.fillMaxWidth()) {
            ShareOption(
                icon = AppIcons.MessageCircle,
                label = "WhatsApp",
                modifier = Modifier.weight(1f),
                onTap = {
                    shareAndReport { ShareService.shareViaWhatsApp(context, student, balance) }
                },
            )
            ShareOption(
                icon = AppIcons.MessageSquare,
                label = "SMS",
                modifier = Modifier.weight(1f),
                onTap = {
                    shareAndReport { ShareService.shareViaSms(context, student, balance) }
                },
            )
            ShareOption(
                icon = AppIcons.Copy,
                label = "Copy",
                modifier = Modifier.weight(1f),
                onTap = {
                    onDismiss()
                    scope.launch(Dispatchers.IO) {
                        try {
                            ShareService.copyToClipboard(context, student, balance)
                            withContext(Dispatchers.Main) {
                                onCopied()
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        }
                    }
                },
            )
            ShareOption(
                icon = AppIcons.Share,
                label = "More",
                modifier = Modifier.weight(1f),
                onTap = {
                    shareAndReport { ShareService.shareGeneric(context, student, balance) }
                },
            )
        }

        Spacer(modifier = Modifier.height(spacing.md))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(spacing.md))

        val pdfShape = RoundedCornerShape(spacing.radiusMd)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(pdfShape)
                .background(colorScheme.surfaceContainerLow)
                .border(1.dp, colorScheme.outlineVariant, pdfShape)
                .clickable(enabled = !isGeneratingPdf) { generateAndSharePdf() }
                .padding(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(spacing.radiusSm))
                    .background(colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (isGeneratingPdf) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = colorScheme.onPrimaryContainer,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = AppIcons.FileText,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(modifier = Modifier.width(spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Statement PDF",
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Authoritative A4 ledger with running balance",
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = colorScheme.outline,
            )
        }
        Spacer(modifier = Modifier.height(spacing.xs))
    }
}

private typealias StudentStatementPdfServiceBridge = com.dnledger.dnledger.data.service.StudentStatementPdfService

@Composable
private fun ShareOption(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(spacing.radiusMd))
            .clickable(onClick = onTap)
            .padding(spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(spacing.radiusMd))
                .background(colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = colorScheme.onPrimaryContainer,
            )
        }
        Spacer(modifier = Modifier.height(spacing.xs))
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Preview
@Composable
private fun DetailShareSheetPreview() {
    val instant = Instant.parse("2024-01-01T00:00:00Z")
    DNledgerTheme {
        Surface {
            DetailShareContent(
                student = Student(
                    id = "s1",
                    name = "Aarav Sharma",
                    phone = "+91 98765 43210",
                    createdAt = instant,
                    updatedAt = instant,
                ),
                balance = PaiseBalance(125000),
                transactions = listOf(
                    Transaction(
                        id = "t1",
                        studentId = "s1",
                        type = TransactionType.RECEIVED,
                        amountPaise = 150000,
                        note = "Term 2 fees",
                        date = instant,
                        createdAt = instant,
                    ),
                ),
                onDismiss = {},
            )
        }
    }
}
