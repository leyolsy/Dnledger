package com.dnledger.dnledger.data.repository

import com.dnledger.dnledger.data.local.StudentDao
import com.dnledger.dnledger.data.local.normalizePhone
import com.dnledger.dnledger.domain.model.Student
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.util.UUID

class StudentRepository(
    private val dao: StudentDao,
    private val clock: () -> Instant = Instant::now,
) {
    suspend fun create(
        name: String,
        nickname: String? = null,
        className: String? = null,
        rollNumber: String? = null,
        phone: String? = null,
        parentContact: String? = null,
        notes: String? = null,
    ): Student {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "Name required." }
        val now = clock()
        val normalizedPhone = phone?.let { normalizePhone(it) }?.takeIf { it.isNotEmpty() }
        val student = Student(
            id = UUID.randomUUID().toString(),
            name = trimmedName,
            nickname = cleanOptional(nickname),
            className = cleanOptional(className),
            rollNumber = cleanOptional(rollNumber),
            phone = normalizedPhone,
            parentContact = parentContact,
            notes = notes,
            createdAt = now,
            updatedAt = now,
        )
        dao.insert(student)
        return student
    }

    suspend fun getById(id: String): Student? = dao.getById(id)

    suspend fun getAll(includeArchived: Boolean = false): List<Student> = dao.getAll(includeArchived)

    fun observeAll(): Flow<List<Student>> = dao.observeAll(activeOnly = true)

    fun observeTotalCount(): Flow<Int> = dao.observeTotalCount()

    suspend fun getByPhone(phone: String): Student? = dao.getByPhone(phone)

    suspend fun update(student: Student) {
        dao.update(student.copy(updatedAt = clock()))
    }

    suspend fun archive(id: String) {
        dao.archive(id, clock())
    }

    suspend fun restore(id: String) {
        dao.restore(id, clock())
    }

    suspend fun delete(id: String) {
        dao.delete(id)
    }

    private fun cleanOptional(value: String?): String? =
        value?.trim()?.takeIf { it.isNotEmpty() }
}
