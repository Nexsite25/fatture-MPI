-- Timestamp di modifica per sync incrementale.
-- Errori "duplicate column/index" sono ignorati dal MigrationRunner.
ALTER TABLE clienti ADD COLUMN aggiornato_il TIMESTAMP NULL;
ALTER TABLE fornitori ADD COLUMN aggiornato_il TIMESTAMP NULL;
ALTER TABLE prodotti ADD COLUMN aggiornato_il TIMESTAMP NULL;
ALTER TABLE fatture ADD COLUMN aggiornato_il TIMESTAMP NULL;
ALTER TABLE fatture_fornitori ADD COLUMN aggiornato_il TIMESTAMP NULL;
ALTER TABLE documenti_trasporto ADD COLUMN aggiornato_il TIMESTAMP NULL;
ALTER TABLE preventivi_ordini ADD COLUMN aggiornato_il TIMESTAMP NULL;
ALTER TABLE versamenti_iva ADD COLUMN aggiornato_il TIMESTAMP NULL;

CREATE INDEX IF NOT EXISTS idx_clienti_aggiornato ON clienti (aggiornato_il);
CREATE INDEX IF NOT EXISTS idx_fornitori_aggiornato ON fornitori (aggiornato_il);
CREATE INDEX IF NOT EXISTS idx_prodotti_aggiornato ON prodotti (aggiornato_il);
CREATE INDEX IF NOT EXISTS idx_fatture_aggiornato ON fatture (aggiornato_il);
CREATE INDEX IF NOT EXISTS idx_ff_aggiornato ON fatture_fornitori (aggiornato_il);
CREATE INDEX IF NOT EXISTS idx_ddt_aggiornato ON documenti_trasporto (aggiornato_il);
CREATE INDEX IF NOT EXISTS idx_po_aggiornato ON preventivi_ordini (aggiornato_il);
CREATE INDEX IF NOT EXISTS idx_iva_aggiornato ON versamenti_iva (aggiornato_il);
