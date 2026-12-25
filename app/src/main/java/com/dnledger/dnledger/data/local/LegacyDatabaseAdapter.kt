package com.dnledger.dnledger.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.dnledger.dnledger.domain.util.AppDate
import com.dnledger.dnledger.domain.util.AppLogger
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object LegacyDatabaseAdapter {
    private val REBUILDS = listOf(
        Rebuild(
            table = "students",
            columns = listOf(
                "id", "name", "nickname", "className", "rollNumber",
                "phone", "parentContact", "notes", "status", "createdAt", "updatedAt",
            ),
            createSql = """
                CREATE TABLE students_new (
                  id TEXT PRIMARY KEY NOT NULL,
                  name TEXT NOT NULL,
                  nickname TEXT,
                  className TEXT,
                  rollNumber TEXT,
                  phone TEXT,
                  parentContact TEXT,
                  notes TEXT,
                  status TEXT NOT NULL DEFAULT 'active',
                  createdAt TEXT NOT NULL,
                  updatedAt TEXT NOT NULL
                )
            """,
        ),
        Rebuild(
            table = "transactions",
            columns = listOf(
                "id", "studentId", "type", "amountPaise", "note",
                "source", "reference", "date", "createdAt", "category", "isVoided", "tag",
            ),
            createSql = """
                CREATE TABLE transactions_new (
                  id TEXT PRIMARY KEY NOT NULL,
                  studentId TEXT NOT NULL,
                  type TEXT NOT NULL,
                  amountPaise INTEGER NOT NULL,
                  note TEXT,
                  source TEXT,
                  reference TEXT,
                  date TEXT NOT NULL,
                  createdAt TEXT NOT NULL,
                  category TEXT NOT NULL DEFAULT 'student',
                  isVoided INTEGER NOT NULL DEFAULT 0,
                  tag TEXT,
                  FOREIGN KEY (studentId) REFERENCES students(id) ON DELETE CASCADE
                )
            """,
            indices = listOf(
                "CREATE INDEX idx_transactions_student ON transactions(studentId)",
                "CREATE INDEX idx_transactions_tag ON transactions(tag)",
            ),
        ),
        Rebuild(
            table = "personal_items",
            columns = listOf(
                "id", "personName", "direction", "originalAmountPaise",
                "note", "createdAt", "updatedAt", "dueDate", "status",
            ),
            createSql = """
                CREATE TABLE personal_items_new (
                  id TEXT PRIMARY KEY NOT NULL,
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
        ),
        Rebuild(
            table = "personal_repayments",
            columns = listOf(
                "id", "personalItemId", "amountPaise", "timestamp", "note", "createdAt",
            ),
            createSql = """
                CREATE TABLE personal_repayments_new (
                  id TEXT PRIMARY KEY NOT NULL,
                  personalItemId TEXT NOT NULL,
                  amountPaise INTEGER NOT NULL,
                  timestamp TEXT NOT NULL,
                  note TEXT,
                  createdAt TEXT NOT NULL,
                  FOREIGN KEY (personalItemId) REFERENCES personal_items(id) ON DELETE CASCADE
                )
            """,
            indices = listOf(
                "CREATE INDEX idx_repayments_item ON personal_repayments(personalItemId)",
            ),
        ),
    )

    private val utcFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT)
            .withZone(ZoneOffset.UTC)

    fun reconcile(context: Context, dbName: String) {
        val dbFile = context.getDatabasePath(dbName)
        if (!dbFile.exists()) return
        val currentVersion = runCatching {
            android.database.sqlite.SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                android.database.sqlite.SQLiteDatabase.OPEN_READONLY,
            ).use { it.version }
        }.getOrDefault(0)

        // Never pre-empt Room-managed migrations (v5+). Only reconcile legacy pre-v5 databases.
        if (currentVersion >= 5) return

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(LegacyCallback())
                .build(),
        )
        try {
            val db = helper.writableDatabase
            rebuildNullablePrimaryKeys(db)
            normalizeTimestamps(db)
        } finally {
            helper.close()
        }
    }

    private class LegacyCallback : SupportSQLiteOpenHelper.Callback(5) {
        override fun onCreate(db: SupportSQLiteDatabase) = Unit

        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
            Migrations.runLegacy(db, oldVersion)
        }
    }

    private class Rebuild(
        val table: String,
        val columns: List<String>,
        val createSql: String,
        val indices: List<String> = emptyList(),
    )

    private fun rebuildNullablePrimaryKeys(db: SupportSQLiteDatabase) {
        val toRebuild = REBUILDS.filter { rebuild ->
            val pkCol = readTableSchema(db, rebuild.table).firstOrNull { it.pk == 1 }
            pkCol != null && pkCol.notNull == 0
        }
        if (toRebuild.isEmpty()) return

        db.beginTransaction()
        try {
            for (rebuild in toRebuild) {
                db.execSQL(rebuild.createSql)
                val cols = rebuild.columns.joinToString(", ")
                db.execSQL("INSERT INTO ${rebuild.table}_new ($cols) SELECT $cols FROM ${rebuild.table}")
                db.execSQL("DROP TABLE ${rebuild.table}")
                db.execSQL("ALTER TABLE ${rebuild.table}_new RENAME TO ${rebuild.table}")
                for (indexSql in rebuild.indices) {
                    db.execSQL(indexSql)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        check(countRows(db, "PRAGMA foreign_key_check") == 0) {
            "Rebuilt tables left foreign-key violations"
        }
    }

    private fun countRows(db: SupportSQLiteDatabase, sql: String): Int {
        db.query(sql).use { cursor ->
            var count = 0
            while (cursor.moveToNext()) count++
            return count
        }
    }

    private fun normalizeTimestamps(db: SupportSQLiteDatabase) {
        val tableColumns = listOf(
            "students" to listOf("createdAt", "updatedAt"),
            "transactions" to listOf("date", "createdAt"),
            "personal_items" to listOf("createdAt", "updatedAt", "dueDate"),
            "personal_repayments" to listOf("timestamp", "createdAt"),
        )
        for ((table, cols) in tableColumns) {
            val schema = readTableSchema(db, table)
            if (schema.isEmpty()) continue
            val existingCols = schema.map { it.name }.toSet()
            for (col in cols) {
                if (!existingCols.contains(col)) continue
                val updates = mutableListOf<Pair<String, String>>()
                db.query("SELECT id, $col FROM $table WHERE $col IS NOT NULL").use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getString(0)
                        val raw = cursor.getString(1) ?: continue
                        try {
                            val normalized = utcFormatter.format(AppDate.parseIsoInstant(raw))
                            if (normalized != raw) {
                                updates.add(id to normalized)
                            }
                        } catch (e: Exception) {
                            AppLogger.debug("Skipping unparseable legacy timestamp in $table.$col", error = e)
                        }
                    }
                }
                if (updates.isNotEmpty()) {
                    db.beginTransaction()
                    try {
                        for ((id, normalized) in updates) {
                            db.execSQL(
                                "UPDATE $table SET $col = ? WHERE id = ?",
                                arrayOf<Any>(normalized, id),
                            )
                        }
                        db.setTransactionSuccessful()
                    } finally {
                        db.endTransaction()
                    }
                }
            }
        }
    }

    private fun readTableSchema(db: SupportSQLiteDatabase, table: String): List<ColumnSchema> {
        val cols = mutableListOf<ColumnSchema>()
        db.query("PRAGMA table_info($table)").use { cursor ->
            while (cursor.moveToNext()) {
                cols.add(
                    ColumnSchema(
                        name = cursor.getString(1),
                        notNull = cursor.getInt(3),
                        pk = cursor.getInt(5),
                    ),
                )
            }
        }
        return cols
    }

    private class ColumnSchema(
        val name: String,
        val notNull: Int,
        val pk: Int,
    )
}
