-- Eseguire sul database Fatture PMI selezionato. Le verifiche evitano indici duplicati,
-- inclusi quelli che InnoDB crea automaticamente per soddisfare una chiave esterna.

SET @needs_index = NOT EXISTS (
  SELECT 1 FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'fatture'
    AND index_name = 'idx_fatture_anno_data_stato'
);
SET @ddl = IF(@needs_index,
  'CREATE INDEX idx_fatture_anno_data_stato ON fatture (anno, data, stato)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @needs_index = NOT EXISTS (
  SELECT 1 FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'fatture'
    AND index_name = 'idx_fatture_stato_pagata_il'
);
SET @ddl = IF(@needs_index,
  'CREATE INDEX idx_fatture_stato_pagata_il ON fatture (stato, pagata_il)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @needs_index = NOT EXISTS (
  SELECT 1 FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'fatture_fornitori'
    AND index_name = 'idx_fatture_fornitori_ciclo'
);
SET @ddl = IF(@needs_index,
  'CREATE INDEX idx_fatture_fornitori_ciclo ON fatture_fornitori (tipo_acquisto, stato_fatturazione, data_effettiva_pagamento)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Aggiunge l'indice solo se nessun indice esistente parte già dalla colonna FK.
SET @needs_index = NOT EXISTS (
  SELECT 1 FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'righe_fattura'
    AND column_name = 'fattura_id' AND seq_in_index = 1
);
SET @ddl = IF(@needs_index,
  'CREATE INDEX idx_righe_fattura_testata ON righe_fattura (fattura_id)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @needs_index = NOT EXISTS (
  SELECT 1 FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'righe_fatture_fornitori'
    AND column_name = 'fattura_fornitore_id' AND seq_in_index = 1
);
SET @ddl = IF(@needs_index,
  'CREATE INDEX idx_righe_fatture_fornitori_testata ON righe_fatture_fornitori (fattura_fornitore_id)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @needs_index = NOT EXISTS (
  SELECT 1 FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'righe_documento_trasporto'
    AND column_name = 'ddt_id' AND seq_in_index = 1
);
SET @ddl = IF(@needs_index,
  'CREATE INDEX idx_righe_documento_trasporto_testata ON righe_documento_trasporto (ddt_id)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @needs_index = NOT EXISTS (
  SELECT 1 FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'righe_nota_credito'
    AND column_name = 'nota_credito_id' AND seq_in_index = 1
);
SET @ddl = IF(@needs_index,
  'CREATE INDEX idx_righe_nota_credito_testata ON righe_nota_credito (nota_credito_id)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @needs_index = NOT EXISTS (
  SELECT 1 FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'righe_preventivi_ordini'
    AND column_name = 'documento_id' AND seq_in_index = 1
);
SET @ddl = IF(@needs_index,
  'CREATE INDEX idx_righe_preventivi_ordini_testata ON righe_preventivi_ordini (documento_id)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
