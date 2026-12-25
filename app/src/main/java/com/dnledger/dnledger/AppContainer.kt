package com.dnledger.dnledger

import android.content.Context
import android.content.SharedPreferences
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.dnledger.dnledger.data.local.DnledgerDatabase
import com.dnledger.dnledger.data.local.LegacyDatabaseAdapter
import com.dnledger.dnledger.data.local.Migrations
import com.dnledger.dnledger.data.repository.PersonalRepository
import com.dnledger.dnledger.data.repository.StudentRepository
import com.dnledger.dnledger.data.repository.TagRepository
import com.dnledger.dnledger.data.repository.TransactionRepository
import com.dnledger.dnledger.ui.features.home.DashboardViewModel
import com.dnledger.dnledger.ui.features.ledger.StudentsViewModel
import com.dnledger.dnledger.ui.features.personal.PersonalViewModel
import com.dnledger.dnledger.ui.features.settings.SettingsViewModel

class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    val database: DnledgerDatabase = buildDatabase(appContext)
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val studentRepository: StudentRepository = StudentRepository(database.studentDao())
    val transactionRepository: TransactionRepository = TransactionRepository(database.transactionDao())
    val personalRepository: PersonalRepository = PersonalRepository(database.personalDao())
    val tagRepository: TagRepository = TagRepository(database, database.tagDao(), database.transactionDao())

    val studentsViewModel: StudentsViewModel by lazy {
        StudentsViewModel(studentRepository, transactionRepository, tagRepository)
    }

    val personalViewModel: PersonalViewModel by lazy {
        PersonalViewModel(personalRepository)
    }

    val dashboardViewModel: DashboardViewModel by lazy {
        DashboardViewModel(
            transactionRepo = transactionRepository,
            studentRepo = studentRepository,
            personalRepo = personalRepository,
            tagRepo = tagRepository,
            prefs = prefs,
        )
    }

    val settingsViewModel: SettingsViewModel by lazy {
        SettingsViewModel(
            prefs = prefs,
            appContext = appContext,
            studentRepository = studentRepository,
            transactionRepository = transactionRepository,
            personalRepository = personalRepository,
            tagRepository = tagRepository,
            database = database,
        )
    }

    private fun buildDatabase(context: Context): DnledgerDatabase {
        val baseFactory = FrameworkSQLiteOpenHelperFactory()
        val reconcilingFactory = SupportSQLiteOpenHelper.Factory { config ->
            val delegate = baseFactory.create(config)
            object : SupportSQLiteOpenHelper by delegate {
                private var reconciled = false

                override val writableDatabase: SupportSQLiteDatabase
                    get() = synchronized(this) {
                        if (!reconciled) {
                            LegacyDatabaseAdapter.reconcile(context, config.name ?: DATABASE_NAME)
                            reconciled = true
                        }
                        delegate.writableDatabase
                    }

                override val readableDatabase: SupportSQLiteDatabase
                    get() = synchronized(this) {
                        if (!reconciled) {
                            LegacyDatabaseAdapter.reconcile(context, config.name ?: DATABASE_NAME)
                            reconciled = true
                        }
                        delegate.readableDatabase
                    }
            }
        }

        return Room.databaseBuilder(context, DnledgerDatabase::class.java, DATABASE_NAME)
            .openHelperFactory(reconcilingFactory)
            .addMigrations(
                Migrations.MIGRATION_1_2,
                Migrations.MIGRATION_2_3,
                Migrations.MIGRATION_3_4,
                Migrations.MIGRATION_4_5,
                Migrations.MIGRATION_5_6,
                Migrations.MIGRATION_6_7,
                Migrations.MIGRATION_7_8,
            )
            .build()
    }

    companion object {
        private const val DATABASE_NAME = "dnledger.db"
        private const val PREFS_NAME = "dnledger_prefs"
    }
}
