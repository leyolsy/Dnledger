package com.dnledger.dnledger.data.service

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.dnledger.dnledger.data.repository.PersonalRepository
import com.dnledger.dnledger.data.repository.StudentRepository
import com.dnledger.dnledger.data.repository.TagRepository
import com.dnledger.dnledger.data.repository.TransactionRepository
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.model.PersonalItem
import com.dnledger.dnledger.domain.model.PersonalRepayment
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.Tag
import com.dnledger.dnledger.domain.model.TagAllocation
import com.dnledger.dnledger.domain.model.TagSubtraction
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.domain.util.AppDate
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.Locale

object ShareService {
    data class JsonExport(
        val payload: String,
        val isPersonalIncluded: Boolean,
    )

    fun buildReminderMessage(student: Student, balance: PaiseBalance): String {
        val name = student.name
        val amount = AppCurrency.formatPaiseUnsigned(balance.absPaise)
        val today = LocalDate.now()
        val dateStr = String.format(
            Locale.ROOT,
            "%02d/%02d/%d",
            today.dayOfMonth,
            today.monthValue,
            today.year,
        )
        return if (balance.isNegative) {
            "Hi $name, your ledger shows more returned than received — please check.\n\nDNledger | $dateStr"
        } else {
            "Hi $name, this is a reminder from DNledger.\n\nAmount held with me: $amount\nDate: $dateStr\n\nCollect it at your convenience."
        }
    }

    fun shareViaWhatsApp(context: Context, student: Student, balance: PaiseBalance): Boolean {
        val message = buildReminderMessage(student, balance)
        val phone = student.phone?.replace(Regex("[^\\d+]"), "").orEmpty()
        val uri = if (phone.isNotEmpty()) {
            Uri.parse("whatsapp://send?phone=$phone&text=${Uri.encode(message)}")
        } else {
            Uri.parse("whatsapp://send?text=${Uri.encode(message)}")
        }
        return launchIfResolvable(context, Intent(Intent.ACTION_VIEW, uri))
    }

    fun shareViaSms(context: Context, student: Student, balance: PaiseBalance): Boolean {
        val message = buildReminderMessage(student, balance)
        val phone = student.phone?.replace(Regex("[^\\d+]"), "").orEmpty()
        val uri = Uri.parse("sms:$phone?body=${Uri.encode(message)}")
        return launchIfResolvable(context, Intent(Intent.ACTION_SENDTO, uri))
    }

    fun copyToClipboard(context: Context, student: Student, balance: PaiseBalance) {
        val message = buildReminderMessage(student, balance)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("DNledger", message))
    }

    fun shareGeneric(context: Context, student: Student, balance: PaiseBalance): Boolean {
        val uri = Uri.Builder()
            .scheme("mailto")
            .appendQueryParameter("subject", "Custody reminder - ${student.name}")
            .appendQueryParameter("body", buildReminderMessage(student, balance))
            .build()
        return launchIfResolvable(context, Intent(Intent.ACTION_SENDTO, uri))
    }

    private fun launchIfResolvable(context: Context, intent: Intent): Boolean {
        if (intent.resolveActivity(context.packageManager) == null) return false
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun shareTextFile(context: Context, name: String, contents: String, mimeType: String): Boolean {
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val file = File(dir, name)
        return try {
            file.writeText(contents)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (intent.resolveActivity(context.packageManager) == null) return false
            context.startActivity(Intent.createChooser(intent, "DNledger backup"))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareText(context: Context, text: String): Boolean {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        if (intent.resolveActivity(context.packageManager) == null) return false
        return try {
            context.startActivity(Intent.createChooser(intent, null))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun buildCsv(
        students: List<Student>,
        transactions: List<Transaction>,
        personalItems: List<PersonalItem>? = null,
        repayments: List<PersonalRepayment>? = null,
        tags: List<Tag>? = null,
        tagAllocations: List<TagAllocation>? = null,
        tagSubtractions: List<TagSubtraction>? = null,
    ): String {
        val sb = StringBuilder("students\nid,name,nickname,className,rollNumber,phone,parentContact,notes,status,createdAt,updatedAt\n")
        for (s in students) {
            val row = listOf(
                s.id,
                s.name,
                s.nickname.orEmpty(),
                s.className.orEmpty(),
                s.rollNumber.orEmpty(),
                s.phone.orEmpty(),
                s.parentContact.orEmpty(),
                s.notes.orEmpty(),
                s.status.dbValue,
                AppDate.toDartIso8601(s.createdAt),
                AppDate.toDartIso8601(s.updatedAt),
            )
            sb.append(row.joinToString(",") { csvField(it) }).append('\n')
        }

        sb.append("\ntransactions\nid,studentId,type,amountPaise,note,source,reference,date,createdAt,category,isVoided,tag\n")
        for (t in transactions) {
            val row = listOf(
                t.id,
                t.studentId,
                t.type.dbValue,
                t.amountPaise.toString(),
                t.note.orEmpty(),
                t.source.orEmpty(),
                t.reference.orEmpty(),
                AppDate.toDartIso8601(t.date),
                AppDate.toDartIso8601(t.createdAt),
                t.category.dbValue,
                if (t.isVoided) "1" else "0",
                t.tag.orEmpty(),
            )
            sb.append(row.joinToString(",") { csvField(it) }).append('\n')
        }

        if (personalItems != null) {
            sb.append("\npersonal_items\nid,personName,direction,originalAmountPaise,note,createdAt,updatedAt,dueDate,status\n")
            for (p in personalItems) {
                val row = listOf(
                    p.id,
                    p.personName,
                    if (p.direction == PersonalDirection.I_OWE) "iOwe" else "owesMe",
                    p.originalAmountPaise.toString(),
                    p.note.orEmpty(),
                    AppDate.toDartIso8601(p.createdAt),
                    AppDate.toDartIso8601(p.updatedAt),
                    p.dueDate?.let { AppDate.toDartIso8601(it) }.orEmpty(),
                    p.status.dbValue,
                )
                sb.append(row.joinToString(",") { csvField(it) }).append('\n')
            }

            if (repayments != null) {
                sb.append("\npersonal_repayments\nid,personalItemId,amountPaise,timestamp,note,createdAt\n")
                for (r in repayments) {
                    val row = listOf(
                        r.id,
                        r.personalItemId,
                        r.amountPaise.toString(),
                        AppDate.toDartIso8601(r.timestamp),
                        r.note.orEmpty(),
                        AppDate.toDartIso8601(r.createdAt),
                    )
                    sb.append(row.joinToString(",") { csvField(it) }).append('\n')
                }
            }
        }
        if (tags != null) {
            sb.append("\ntags\nid,name,createdAt,updatedAt\n")
            for (tg in tags) {
                val row = listOf(
                    tg.id,
                    tg.name,
                    AppDate.toDartIso8601(tg.createdAt),
                    AppDate.toDartIso8601(tg.updatedAt),
                )
                sb.append(row.joinToString(",") { csvField(it) }).append('\n')
            }
        }
        if (tagAllocations != null) {
            sb.append("\ntag_allocations\nid,tagId,transactionId,studentId,amountPaise,updatedAt\n")
            for (a in tagAllocations) {
                val row = listOf(
                    a.id,
                    a.tagId,
                    a.transactionId,
                    a.studentId,
                    a.amountPaise.toString(),
                    AppDate.toDartIso8601(a.updatedAt),
                )
                sb.append(row.joinToString(",") { csvField(it) }).append('\n')
            }
        }
        if (tagSubtractions != null) {
            sb.append("\ntag_subtractions\nid,tagId,amountPaise,note,date,createdAt\n")
            for (s in tagSubtractions) {
                val row = listOf(
                    s.id,
                    s.tagId,
                    s.amountPaise.toString(),
                    s.note.orEmpty(),
                    AppDate.toDartIso8601(s.date),
                    AppDate.toDartIso8601(s.createdAt),
                )
                sb.append(row.joinToString(",") { csvField(it) }).append('\n')
            }
        }
        return sb.toString()
    }

    fun buildJsonPayload(
        students: List<Student>,
        transactions: List<Transaction>,
        personalItems: List<PersonalItem>? = null,
        repayments: List<PersonalRepayment>? = null,
        tags: List<Tag>? = null,
        tagAllocations: List<TagAllocation>? = null,
        tagSubtractions: List<TagSubtraction>? = null,
    ): JsonExport {
        val root = JSONObject()
        root.put("exportedAt", AppDate.dartLocalNow())
        root.put("students", studentsJson(students.map { it.toMap() }))
        root.put("transactions", studentsJson(transactions.map { it.toMap() }))
        if (tags != null) {
            root.put("tags", studentsJson(tags.map { it.toMap() }))
        }
        if (tagAllocations != null) {
            root.put("tagAllocations", studentsJson(tagAllocations.map { it.toMap() }))
        }
        if (tagSubtractions != null) {
            root.put("tagSubtractions", studentsJson(tagSubtractions.map { it.toMap() }))
        }
        val isPersonalIncluded = if (personalItems != null) {
            root.put("personalItems", studentsJson(personalItems.map { it.toMap() }))
            root.put("personalRepayments", studentsJson((repayments ?: emptyList()).map { it.toMap() }))
            true
        } else {
            false
        }
        return JsonExport(payload = root.toString(), isPersonalIncluded = isPersonalIncluded)
    }

    private fun studentsJson(rows: List<Map<String, Any?>>): JSONArray {
        val arr = JSONArray()
        for (row in rows) {
            val obj = JSONObject()
            for ((k, v) in row) {
                obj.put(k, v ?: JSONObject.NULL)
            }
            arr.put(obj)
        }
        return arr
    }

    fun exportDateStamp(now: LocalDate = LocalDate.now()): String =
        String.format(Locale.ROOT, "%04d-%02d-%02d", now.year, now.monthValue, now.dayOfMonth)

    suspend fun exportCsv(
        context: Context,
        studentRepo: StudentRepository,
        transactionRepo: TransactionRepository,
        personalRepo: PersonalRepository? = null,
        tagRepo: TagRepository? = null,
    ): Boolean {
        val students = studentRepo.getAll()
        val transactions = transactionRepo.getAll()
        val personalItems = personalRepo?.getAll(includeArchived = true)
        val repayments = personalRepo?.getAllRepayments()
        val tags = tagRepo?.getAllTags()
        val allocations = tagRepo?.getAllAllocations()
        val subtractions = tagRepo?.getAllSubtractions()
        val csv = buildCsv(students, transactions, personalItems, repayments, tags, allocations, subtractions)
        return shareTextFile(context, "dnledger-export-${exportDateStamp()}.csv", csv, "text/csv")
    }

    suspend fun exportJson(
        context: Context,
        studentRepo: StudentRepository,
        transactionRepo: TransactionRepository,
        personalRepo: PersonalRepository? = null,
        tagRepo: TagRepository? = null,
    ): Boolean {
        val students = studentRepo.getAll()
        val transactions = transactionRepo.getAll()
        val personalItems = personalRepo?.getAll(includeArchived = true)
        val repayments = personalRepo?.getAllRepayments()
        val tags = tagRepo?.getAllTags()
        val allocations = tagRepo?.getAllAllocations()
        val subtractions = tagRepo?.getAllSubtractions()
        val export = buildJsonPayload(students, transactions, personalItems, repayments, tags, allocations, subtractions)
        return shareTextFile(context, "dnledger-export-${exportDateStamp()}.json", export.payload, "application/json")
    }

    private fun csvField(value: String): String {
        if (!value.contains(',') && !value.contains('"') && !value.contains('\n')) {
            return value
        }
        return "\"${value.replace("\"", "\"\"")}\""
    }
}
