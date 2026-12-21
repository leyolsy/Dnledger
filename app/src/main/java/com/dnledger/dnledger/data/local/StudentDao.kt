package com.dnledger.dnledger.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.dnledger.dnledger.domain.model.Student
import kotlinx.coroutines.flow.Flow
import java.time.Instant

fun normalizePhone(phone: String): String {
    val digits = buildString {
        for (ch in phone) {
            if (ch.isDigit()) append(ch)
        }
    }
    return if (digits.length > 10 && digits.startsWith("91")) {
        digits.substring(2)
    } else {
        digits
    }
}

@Dao
interface StudentDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStudentEntity(entity: StudentEntity)

    suspend fun insert(student: Student) {
        insertStudentEntity(student.toEntity())
    }

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun updateStudentEntity(entity: StudentEntity)

    suspend fun update(student: Student) {
        updateStudentEntity(student.toEntity())
    }

    @Query("SELECT * FROM students WHERE id = :id")
    suspend fun getById(id: String): Student?

    @Query("SELECT * FROM students WHERE status = 'active' ORDER BY name ASC")
    suspend fun queryAllActive(): List<Student>

    @Query("SELECT * FROM students ORDER BY name ASC")
    suspend fun queryAllIncludingArchived(): List<Student>

    suspend fun getAll(includeArchived: Boolean = false): List<Student> =
        if (includeArchived) queryAllIncludingArchived() else queryAllActive()

    @Query("SELECT * FROM students WHERE status = 'active' ORDER BY name ASC")
    fun observeActiveStudents(): Flow<List<Student>>

    @Query("SELECT * FROM students ORDER BY name ASC")
    fun observeAllStudents(): Flow<List<Student>>

    fun observeAll(activeOnly: Boolean): Flow<List<Student>> =
        if (activeOnly) observeActiveStudents() else observeAllStudents()

    @Query("SELECT * FROM students WHERE phone = :phone LIMIT 1")
    suspend fun queryByPhone(phone: String): Student?

    suspend fun getByPhone(phone: String): Student? {
        val normalized = normalizePhone(phone)
        if (normalized.isEmpty()) return queryByPhone(phone)
        val exact = queryByPhone(phone)
        if (exact != null) return exact
        return queryAllActive().firstOrNull { student ->
            val candidate = student.phone ?: return@firstOrNull false
            normalizePhone(candidate) == normalized
        }
    }

    @Query("UPDATE students SET status = 'archived', updatedAt = :updatedAt WHERE id = :id")
    suspend fun archive(id: String, updatedAt: Instant)

    @Query("UPDATE students SET status = 'active', updatedAt = :updatedAt WHERE id = :id")
    suspend fun restore(id: String, updatedAt: Instant)

    @Query("DELETE FROM students WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT COUNT(*) FROM students")
    fun observeTotalCount(): Flow<Int>

    @Query("DELETE FROM students")
    suspend fun deleteAll()
}
