package com.dnledger.dnledger.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.Locale
import java.util.UUID

@Database(
    entities = [
        StudentEntity::class,
        TransactionEntity::class,
        PersonalItemEntity::class,
        PersonalRepaymentEntity::class,
        TagEntity::class,
        TagAllocationEntity::class,
        TagSubtractionEntity::class,
    ],
    version = 8,
    exportSchema = false,
)
@TypeConverters(RoomConverters::class)
abstract class DnledgerDatabase : RoomDatabase() {
    abstract fun studentDao(): StudentDao
    abstract fun transactionDao(): TransactionDao
    abstract fun personalDao(): PersonalDao
    abstract fun tagDao(): TagDao
}

object Migrations {
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN category TEXT NOT NULL DEFAULT 'student'")
        }
    }

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE customers RENAME TO students")
            db.execSQL(
                """
                CREATE TABLE transactions_v3 (
                  id TEXT PRIMARY KEY,
                  studentId TEXT NOT NULL,
                  type TEXT NOT NULL,
                  amountPaise INTEGER NOT NULL,
                  note TEXT,
                  date TEXT NOT NULL,
                  createdAt TEXT NOT NULL,
                  category TEXT NOT NULL DEFAULT 'student',
                  isVoided INTEGER NOT NULL DEFAULT 0,
                  FOREIGN KEY (studentId) REFERENCES students(id) ON DELETE CASCADE
                )
                """,
            )
            db.execSQL(
                """
                INSERT INTO transactions_v3 (
                  id,
                  studentId,
                  type,
                  amountPaise,
                  note,
                  date,
                  createdAt,
                  category,
                  isVoided
                )
                SELECT
                  id,
                  customerId,
                  CASE WHEN type = 'got' THEN 'received' WHEN type = 'gave' THEN 'returned' ELSE type END,
                  CAST(ROUND(amount * 100) AS INTEGER),
                  note,
                  date,
                  createdAt,
                  category,
                  0
                FROM transactions
                """,
            )
            db.execSQL("DROP TABLE transactions")
            db.execSQL("ALTER TABLE transactions_v3 RENAME TO transactions")
            db.execSQL("CREATE INDEX idx_transactions_student ON transactions(studentId)")
        }
    }

    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            listOf(
                "nickname TEXT",
                "className TEXT",
                "rollNumber TEXT",
                "parentContact TEXT",
            ).forEach { columnDef ->
                addColumnIfMissing(db, "students", columnDef)
            }
            addColumnIfMissing(db, "students", "status TEXT NOT NULL DEFAULT 'active'")
            addColumnIfMissing(db, "transactions", "source TEXT")
            addColumnIfMissing(db, "transactions", "reference TEXT")
            db.execSQL("UPDATE transactions SET type = 'given' WHERE type = 'returned'")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS personal_items (
                  id TEXT PRIMARY KEY,
                  personName TEXT NOT NULL,
                  direction TEXT NOT NULL,
                  originalAmountPaise INTEGER NOT NULL,
                  note TEXT,
                  createdAt TEXT NOT NULL,
                  updatedAt TEXT NOT NULL,
                  dueDate TEXT,
                  status TEXT NOT NULL DEFAULT 'active'
                )
                """,
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS personal_repayments (
                  id TEXT PRIMARY KEY,
                  personalItemId TEXT NOT NULL,
                  amountPaise INTEGER NOT NULL,
                  timestamp TEXT NOT NULL,
                  note TEXT,
                  createdAt TEXT NOT NULL,
                  FOREIGN KEY (personalItemId) REFERENCES personal_items(id) ON DELETE CASCADE
                )
                """,
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_repayments_item ON personal_repayments(personalItemId)")
        }
    }

    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            addColumnIfMissing(db, "transactions", "tag TEXT")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_transactions_tag ON transactions(tag)")
        }
    }

    val MIGRATION_5_6: Migration = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Remove previously voided transactions so they never resurrect into active balances.
            db.execSQL("DELETE FROM transactions WHERE isVoided = 1")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS tags (
                  id TEXT PRIMARY KEY NOT NULL,
                  name TEXT NOT NULL,
                  createdAt TEXT NOT NULL,
                  updatedAt TEXT NOT NULL
                )
                """,
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_tags_name ON tags(name)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS tag_allocations (
                  id TEXT PRIMARY KEY NOT NULL,
                  tagId TEXT NOT NULL,
                  transactionId TEXT NOT NULL,
                  studentId TEXT NOT NULL,
                  amountPaise INTEGER NOT NULL,
                  updatedAt TEXT NOT NULL,
                  FOREIGN KEY(tagId) REFERENCES tags(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                  FOREIGN KEY(transactionId) REFERENCES transactions(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                  FOREIGN KEY(studentId) REFERENCES students(id) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """,
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS idx_tag_alloc_unique_student ON tag_allocations(tagId, studentId)",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_tag_alloc_tx ON tag_allocations(transactionId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_tag_alloc_student ON tag_allocations(studentId)")

            // Migrate legacy inline transactions.tag strings into tags + tag_allocations,
            // guaranteeing each student appears at most once per tag (keeping most recent).
            val tagIdsByLower = mutableMapOf<String, String>()
            val seenPairs = mutableSetOf<Pair<String, String>>()

            db.query(
                """
                SELECT id, studentId, amountPaise, tag, date, createdAt
                FROM transactions
                WHERE tag IS NOT NULL AND TRIM(tag) != '' AND category = 'student' AND amountPaise != 0
                ORDER BY date DESC, createdAt DESC
                """,
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val txId = cursor.getString(0)
                    val studentId = cursor.getString(1)
                    val rawAmount = cursor.getInt(2)
                    val rawTag = cursor.getString(3) ?: continue
                    val txDate = cursor.getString(4) ?: cursor.getString(5) ?: "1970-01-01T00:00:00.000Z"
                    val cleanName = rawTag.trim().replace(Regex("^#+"), "").trim()
                    if (cleanName.isEmpty()) continue
                    val key = cleanName.lowercase(Locale.ROOT)
                    val tagId = tagIdsByLower.getOrPut(key) {
                        val newId = UUID.randomUUID().toString()
                        db.execSQL(
                            "INSERT INTO tags (id, name, createdAt, updatedAt) VALUES (?, ?, ?, ?)",
                            arrayOf<Any>(newId, cleanName, txDate, txDate),
                        )
                        newId
                    }
                    val pair = tagId to studentId
                    if (seenPairs.add(pair)) {
                        val absAmount = kotlin.math.abs(rawAmount)
                        if (absAmount > 0) {
                            db.execSQL(
                                "INSERT INTO tag_allocations (id, tagId, transactionId, studentId, amountPaise, updatedAt) VALUES (?, ?, ?, ?, ?, ?)",
                                arrayOf<Any>(UUID.randomUUID().toString(), tagId, txId, studentId, absAmount, txDate),
                            )
                        }
                    }
                }
            }

            db.execSQL("UPDATE transactions SET tag = NULL WHERE tag IS NOT NULL")
        }
    }

    /**
     * Repairs devices that installed v1.3.27 where LegacyDatabaseAdapter pre-bumped
     * SQLite user_version to 6 before Room updated room_master_table's identity hash.
     * Ensures tags & tag_allocations match Room's exact schema and migrates any remaining inline tags.
     */
    val MIGRATION_6_7: Migration = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_5_6.migrate(db)
        }
    }

    val MIGRATION_7_8: Migration = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS tag_subtractions (
                  id TEXT PRIMARY KEY NOT NULL,
                  tagId TEXT NOT NULL,
                  amountPaise INTEGER NOT NULL,
                  note TEXT,
                  date TEXT NOT NULL,
                  createdAt TEXT NOT NULL,
                  FOREIGN KEY(tagId) REFERENCES tags(id) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """,
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_tag_sub_tag ON tag_subtractions(tagId)")
        }
    }

    fun runLegacy(db: SupportSQLiteDatabase, oldVersion: Int) {
        if (oldVersion < 2) MIGRATION_1_2.migrate(db)
        if (oldVersion < 3) MIGRATION_2_3.migrate(db)
        if (oldVersion < 4) MIGRATION_3_4.migrate(db)
        if (oldVersion < 5) MIGRATION_4_5.migrate(db)
    }

    fun run(db: SupportSQLiteDatabase, oldVersion: Int) {
        runLegacy(db, oldVersion)
        if (oldVersion < 6) MIGRATION_5_6.migrate(db)
        if (oldVersion < 7) MIGRATION_6_7.migrate(db)
        if (oldVersion < 8) MIGRATION_7_8.migrate(db)
    }

    private fun addColumnIfMissing(db: SupportSQLiteDatabase, table: String, columnDef: String) {
        val columnName = columnDef.substringBefore(' ').trim()
        val existing = linkedSetOf<String>()
        db.query("PRAGMA table_info($table)").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                existing.add(cursor.getString(nameIdx))
            }
        }
        if (existing.contains(columnName)) return
        db.execSQL("ALTER TABLE $table ADD COLUMN $columnDef")
    }
}
