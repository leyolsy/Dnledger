package com.dnledger.dnledger.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.model.PersonalItem
import com.dnledger.dnledger.domain.model.PersonalRepayment
import com.dnledger.dnledger.domain.model.PersonalStatus
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.StudentStatus
import com.dnledger.dnledger.domain.model.Tag
import com.dnledger.dnledger.domain.model.TagAllocation
import com.dnledger.dnledger.domain.model.TagSubtraction
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionCategory
import com.dnledger.dnledger.domain.model.TransactionType
import java.time.Instant

@Entity(tableName = "students")
data class StudentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val nickname: String?,
    val className: String?,
    val rollNumber: String?,
    val phone: String?,
    val parentContact: String?,
    val notes: String?,
    @ColumnInfo(defaultValue = "'active'")
    val status: StudentStatus,
    val createdAt: Instant,
    val updatedAt: Instant,
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(name = "idx_transactions_student", value = ["studentId"]),
        Index(name = "idx_transactions_tag", value = ["tag"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val studentId: String,
    val type: TransactionType,
    val amountPaise: Int,
    val note: String?,
    val source: String?,
    val reference: String?,
    val date: Instant,
    val createdAt: Instant,
    @ColumnInfo(defaultValue = "'student'")
    val category: TransactionCategory,
    @ColumnInfo(defaultValue = "0")
    val isVoided: Boolean,
    val tag: String?,
)

@Entity(tableName = "personal_items")
data class PersonalItemEntity(
    @PrimaryKey val id: String,
    val personName: String,
    val direction: PersonalDirection,
    val originalAmountPaise: Int,
    val note: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val dueDate: Instant?,
    @ColumnInfo(defaultValue = "'active'")
    val status: PersonalStatus,
)

@Entity(
    tableName = "personal_repayments",
    foreignKeys = [
        ForeignKey(
            entity = PersonalItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["personalItemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(name = "idx_repayments_item", value = ["personalItemId"]),
    ],
)
data class PersonalRepaymentEntity(
    @PrimaryKey val id: String,
    val personalItemId: String,
    val amountPaise: Int,
    val timestamp: Instant,
    val note: String?,
    val createdAt: Instant,
)

@Entity(
    tableName = "tags",
    indices = [
        Index(name = "idx_tags_name", value = ["name"], unique = true),
    ],
)
data class TagEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Instant,
    val updatedAt: Instant,
)

@Entity(
    tableName = "tag_allocations",
    foreignKeys = [
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(name = "idx_tag_alloc_unique_student", value = ["tagId", "studentId"], unique = true),
        Index(name = "idx_tag_alloc_tx", value = ["transactionId"]),
        Index(name = "idx_tag_alloc_student", value = ["studentId"]),
    ],
)
data class TagAllocationEntity(
    @PrimaryKey val id: String,
    val tagId: String,
    val transactionId: String,
    val studentId: String,
    val amountPaise: Int,
    val updatedAt: Instant,
)

fun TagEntity.toModel(): Tag = Tag(
    id = id,
    name = name,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun Tag.toEntity(): TagEntity = TagEntity(
    id = id,
    name = name,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

@Entity(
    tableName = "tag_subtractions",
    foreignKeys = [
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(name = "idx_tag_sub_tag", value = ["tagId"]),
    ],
)
data class TagSubtractionEntity(
    @PrimaryKey val id: String,
    val tagId: String,
    val amountPaise: Int,
    val note: String?,
    val date: Instant,
    val createdAt: Instant,
)

fun TagSubtractionEntity.toModel(): TagSubtraction = TagSubtraction(
    id = id,
    tagId = tagId,
    amountPaise = amountPaise,
    note = note,
    date = date,
    createdAt = createdAt,
)

fun TagSubtraction.toEntity(): TagSubtractionEntity = TagSubtractionEntity(
    id = id,
    tagId = tagId,
    amountPaise = amountPaise,
    note = note,
    date = date,
    createdAt = createdAt,
)

fun TagAllocationEntity.toModel(): TagAllocation = TagAllocation(
    id = id,
    tagId = tagId,
    transactionId = transactionId,
    studentId = studentId,
    amountPaise = amountPaise,
    updatedAt = updatedAt,
)

fun TagAllocation.toEntity(): TagAllocationEntity = TagAllocationEntity(
    id = id,
    tagId = tagId,
    transactionId = transactionId,
    studentId = studentId,
    amountPaise = amountPaise,
    updatedAt = updatedAt,
)

fun StudentEntity.toModel(): Student = Student(
    id = id,
    name = name,
    nickname = nickname,
    className = className,
    rollNumber = rollNumber,
    phone = phone,
    parentContact = parentContact,
    notes = notes,
    status = status,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun Student.toEntity(): StudentEntity = StudentEntity(
    id = id,
    name = name,
    nickname = nickname,
    className = className,
    rollNumber = rollNumber,
    phone = phone,
    parentContact = parentContact,
    notes = notes,
    status = status,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun TransactionEntity.toModel(): Transaction = Transaction(
    id = id,
    studentId = studentId,
    type = type,
    amountPaise = amountPaise,
    note = note,
    source = source,
    reference = reference,
    date = date,
    createdAt = createdAt,
    category = category,
    isVoided = isVoided,
    tag = tag,
)

fun Transaction.toEntity(): TransactionEntity = TransactionEntity(
    id = id,
    studentId = studentId,
    type = type,
    amountPaise = amountPaise,
    note = note,
    source = source,
    reference = reference,
    date = date,
    createdAt = createdAt,
    category = category,
    isVoided = isVoided,
    tag = tag,
)

fun PersonalItemEntity.toModel(): PersonalItem = PersonalItem(
    id = id,
    personName = personName,
    direction = direction,
    originalAmountPaise = originalAmountPaise,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    dueDate = dueDate,
    status = status,
)

fun PersonalItem.toEntity(): PersonalItemEntity = PersonalItemEntity(
    id = id,
    personName = personName,
    direction = direction,
    originalAmountPaise = originalAmountPaise,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    dueDate = dueDate,
    status = status,
)

fun PersonalRepaymentEntity.toModel(): PersonalRepayment = PersonalRepayment(
    id = id,
    personalItemId = personalItemId,
    amountPaise = amountPaise,
    timestamp = timestamp,
    note = note,
    createdAt = createdAt,
)

fun PersonalRepayment.toEntity(): PersonalRepaymentEntity = PersonalRepaymentEntity(
    id = id,
    personalItemId = personalItemId,
    amountPaise = amountPaise,
    timestamp = timestamp,
    note = note,
    createdAt = createdAt,
)
