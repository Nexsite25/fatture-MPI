package com.pmi.fatture

import android.app.Application
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.SessionManager
import com.pmi.fatture.data.local.LocalDatabase

class FattureApp : Application() {

    private val migration1To2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `fornitori` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `ragioneSociale` TEXT NOT NULL,
                    `piva` TEXT NOT NULL,
                    `cf` TEXT NOT NULL,
                    `indirizzo` TEXT NOT NULL,
                    `cap` TEXT NOT NULL,
                    `citta` TEXT NOT NULL,
                    `provincia` TEXT NOT NULL,
                    `email` TEXT NOT NULL,
                    `telefono` TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `documenti_locali` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `tipo` TEXT NOT NULL,
                    `recordId` INTEGER NOT NULL,
                    `json` TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_documenti_locali_tipo_recordId` " +
                    "ON `documenti_locali` (`tipo`, `recordId`)"
            )
        }
    }

    private val migration2To3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `sync_baselines` (
                    `key` TEXT NOT NULL,
                    `localJson` TEXT,
                    `cloudJson` TEXT,
                    PRIMARY KEY(`key`)
                )
                """.trimIndent()
            )
        }
    }

    private val migration3To4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE FatturaEntity ADD COLUMN dataScadenza TEXT")
        }
    }

    lateinit var session: SessionManager
        private set
    lateinit var repository: Repository
        private set
    lateinit var localDatabase: LocalDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        session = SessionManager(this)
        localDatabase = Room.databaseBuilder(
            applicationContext,
            LocalDatabase::class.java,
            "fatture-pmi.db"
        ).addMigrations(migration1To2, migration2To3, migration3To4).build()
        repository = Repository(session, localDatabase, applicationContext)
    }
}
