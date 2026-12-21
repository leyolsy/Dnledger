package com.dnledger.dnledger.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StudentEntity::class,
        TransactionEntity::class,
        PersonalItemEntity::class,
        PersonalRepaymentEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
@TypeConverters(RoomConverters::class)
abstract class DnledgerDatabase : RoomDatabase() {
    abstract fun studentDao(): StudentDao
    abstract fun transactionDao(): TransactionDao
    abstract fun personalDao(): PersonalDao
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

    fun run(db: SupportSQLiteDatabase, oldVersion: Int) {
        if (oldVersion < 2) MIGRATION_1_2.migrate(db)
        if (oldVersion < 3) MIGRATION_2_3.migrate(db)
        if (oldVersion < 4) MIGRATION_3_4.migrate(db)
        if (oldVersion < 5) MIGRATION_4_5.migrate(db)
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
