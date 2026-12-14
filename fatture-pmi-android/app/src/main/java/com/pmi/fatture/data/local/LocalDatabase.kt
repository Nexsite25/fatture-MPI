package com.pmi.fatture.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert

@Entity(tableName = "clienti")
data class ClienteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ragioneSociale: String,
    val piva: String,
    val cf: String,
    val indirizzo: String,
    val cap: String,
    val citta: String,
    val provincia: String,
    val email: String,
    val telefono: String,
    val pec: String = "",
    val codiceDestinatario: String = "",
    val nazione: String = "IT"
)

@Entity(tableName = "prodotti")
data class ProdottoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val codice: String,
    val descrizione: String,
    val prezzo: String,
    val unitaMisura: String,
    val attivo: Boolean
)

@Entity(
    tableName = "fatture",
    indices = [Index(value = ["anno", "numero"], unique = true), Index(value = ["clienteId"])],
    foreignKeys = [
        ForeignKey(
            entity = ClienteEntity::class,
            parentColumns = ["id"],
            childColumns = ["clienteId"],
            onDelete = ForeignKey.RESTRICT
        )
    ]
)
data class FatturaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val numero: Int,
    val anno: Int,
    val data: String,
    val emessaIl: String?,
    val pagataIl: String?,
    val clienteId: Long,
    val clienteDenominazione: String,
    val stato: String,
    val statoFe: String = "BOZZA",
    val feMessaggio: String = "",
    val pagamento: String,
    val note: String,
    val imponibile: String,
    val iva: String,
    val totale: String,
    val righeJson: String,
    val scadenzeJson: String = "[]"
)

@Entity(tableName = "azienda_settings")
data class AziendaSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val json: String
)

@Entity(tableName = "fornitori")
data class FornitoreEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ragioneSociale: String,
    val piva: String,
    val cf: String,
    val indirizzo: String,
    val cap: String,
    val citta: String,
    val provincia: String,
    val email: String,
    val telefono: String
)

@Entity(
    tableName = "documenti_locali",
    indices = [Index(value = ["tipo", "recordId"], unique = true)]
)
data class DocumentoLocaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tipo: String,
    val recordId: Long,
    val json: String
)

@Entity(tableName = "sync_baselines")
data class SyncBaselineEntity(
    @PrimaryKey val key: String,
    val localJson: String?,
    val cloudJson: String?
)

@Dao
interface LocalDao {
    @Query("SELECT * FROM clienti ORDER BY ragioneSociale COLLATE NOCASE")
    suspend fun clienti(): List<ClienteEntity>

    @Query("SELECT * FROM clienti WHERE id = :id")
    suspend fun cliente(id: Long): ClienteEntity?

    @Upsert
    suspend fun salvaCliente(cliente: ClienteEntity): Long

    @Query("DELETE FROM clienti WHERE id = :id")
    suspend fun eliminaCliente(id: Long)

    @Query("SELECT COUNT(*) FROM fatture WHERE clienteId = :clienteId")
    suspend fun fattureCliente(clienteId: Long): Int

    @Query("SELECT * FROM prodotti ORDER BY descrizione COLLATE NOCASE")
    suspend fun prodotti(): List<ProdottoEntity>

    @Query("SELECT * FROM prodotti WHERE id = :id")
    suspend fun prodotto(id: Long): ProdottoEntity?

    @Upsert
    suspend fun salvaProdotto(prodotto: ProdottoEntity): Long

    @Query("DELETE FROM prodotti WHERE id = :id")
    suspend fun eliminaProdotto(id: Long)

    @Query("SELECT * FROM fatture ORDER BY data DESC, numero DESC")
    suspend fun fatture(): List<FatturaEntity>

    @Query("SELECT * FROM fatture WHERE id = :id")
    suspend fun fattura(id: Long): FatturaEntity?

    @Query("SELECT MAX(numero) FROM fatture WHERE anno = :anno")
    suspend fun ultimoNumeroFattura(anno: Int): Int?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun creaFattura(fattura: FatturaEntity): Long

    @Upsert
    suspend fun salvaFattura(fattura: FatturaEntity): Long

    @Query("UPDATE fatture SET stato = :stato, pagataIl = :pagataIl WHERE id = :id")
    suspend fun aggiornaStatoFattura(id: Long, stato: String, pagataIl: String?)

    @Query("DELETE FROM fatture WHERE id = :id")
    suspend fun eliminaFattura(id: Long)

    @Query("SELECT * FROM azienda_settings WHERE id = 1")
    suspend fun impostazioniAzienda(): AziendaSettingsEntity?

    @Upsert
    suspend fun salvaImpostazioniAzienda(settings: AziendaSettingsEntity)

    @Query("SELECT * FROM fornitori ORDER BY ragioneSociale COLLATE NOCASE")
    suspend fun fornitori(): List<FornitoreEntity>

    @Query("SELECT * FROM fornitori WHERE id = :id")
    suspend fun fornitore(id: Long): FornitoreEntity?

    @Upsert
    suspend fun salvaFornitore(fornitore: FornitoreEntity): Long

    @Query("DELETE FROM fornitori WHERE id = :id")
    suspend fun eliminaFornitore(id: Long)

    @Query("SELECT * FROM documenti_locali WHERE tipo = :tipo ORDER BY recordId DESC")
    suspend fun documenti(tipo: String): List<DocumentoLocaleEntity>

    @Query("SELECT * FROM documenti_locali WHERE tipo = :tipo AND recordId = :recordId")
    suspend fun documento(tipo: String, recordId: Long): DocumentoLocaleEntity?

    @Upsert
    suspend fun salvaDocumento(documento: DocumentoLocaleEntity): Long

    @Query("DELETE FROM documenti_locali WHERE tipo = :tipo AND recordId = :recordId")
    suspend fun eliminaDocumento(tipo: String, recordId: Long)

    @Query("SELECT MAX(recordId) FROM documenti_locali WHERE tipo = :tipo")
    suspend fun ultimoIdDocumento(tipo: String): Long?

    @Query("SELECT * FROM sync_baselines")
    suspend fun syncBaselines(): List<SyncBaselineEntity>

    @Upsert
    suspend fun salvaSyncBaseline(baseline: SyncBaselineEntity)

    @Query("DELETE FROM sync_baselines WHERE `key` = :key")
    suspend fun eliminaSyncBaseline(key: String)
}

@Database(
    entities = [
        ClienteEntity::class,
        ProdottoEntity::class,
        FatturaEntity::class,
        AziendaSettingsEntity::class,
        FornitoreEntity::class,
        DocumentoLocaleEntity::class,
        SyncBaselineEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class LocalDatabase : RoomDatabase() {
    abstract fun dao(): LocalDao
}
