package com.pmi.fatture

import android.app.Application
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.SessionManager
import com.pmi.fatture.data.local.LocalDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class FattureApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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
            db.execSQL("ALTER TABLE `clienti` ADD COLUMN `pec` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `clienti` ADD COLUMN `codiceDestinatario` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `clienti` ADD COLUMN `nazione` TEXT NOT NULL DEFAULT 'IT'")
        }
    }

    private val migration4To5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `fatture` ADD COLUMN `statoFe` TEXT NOT NULL DEFAULT 'BOZZA'")
            db.execSQL("ALTER TABLE `fatture` ADD COLUMN `feMessaggio` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `fatture` ADD COLUMN `scadenzeJson` TEXT NOT NULL DEFAULT '[]'")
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
        // Migrazione token legacy + bootstrap sincrono per evitare flash login a cold start.
        runBlocking { session.bootstrap() }
        localDatabase = Room.databaseBuilder(
            applicationContext,
            LocalDatabase::class.java,
            "fatture-pmi.db"
        ).addMigrations(migration1To2, migration2To3, migration3To4, migration4To5).build()
        repository = Repository(session, localDatabase)
        appScope.launch {
            // Assicura che eventuali scritture deferred siano flushate.
            session.migrateLegacyPlaintextIfNeeded()
        }
    }
}
