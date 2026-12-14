CREATE TABLE IF NOT EXISTS clienti (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  ragione_sociale VARCHAR(150) NOT NULL,
  piva VARCHAR(20) NOT NULL DEFAULT '',
  cf VARCHAR(20) NOT NULL DEFAULT '',
  indirizzo VARCHAR(150) NOT NULL DEFAULT '',
  cap VARCHAR(10) NOT NULL DEFAULT '',
  citta VARCHAR(100) NOT NULL DEFAULT '',
  provincia VARCHAR(50) NOT NULL DEFAULT '',
  email VARCHAR(120) NOT NULL DEFAULT '',
  telefono VARCHAR(30) NOT NULL DEFAULT '',
  pec VARCHAR(120) NOT NULL DEFAULT '',
  codice_destinatario VARCHAR(7) NOT NULL DEFAULT '',
  nazione VARCHAR(2) NOT NULL DEFAULT 'IT'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS prodotti (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  codice VARCHAR(30) NOT NULL DEFAULT '',
  descrizione VARCHAR(250) NOT NULL,
  prezzo DECIMAL(12,2) NOT NULL DEFAULT 0,
  unita_misura VARCHAR(10) NOT NULL DEFAULT 'pz',
  attivo TINYINT(1) NOT NULL DEFAULT 1
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fatture (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  numero INT NOT NULL,
  anno INT NOT NULL,
  data DATE NOT NULL,
  oggetto VARCHAR(255) NOT NULL DEFAULT '',
  data_scadenza DATE NULL,
  emessa_il DATETIME NULL,
  pagata_il DATETIME NULL,
  cliente_id BIGINT NOT NULL,
  stato VARCHAR(15) NOT NULL DEFAULT 'EMESSA',
  stato_fe VARCHAR(20) NOT NULL DEFAULT 'BOZZA',
  fe_messaggio VARCHAR(500) NOT NULL DEFAULT '',
  pagamento VARCHAR(100) NOT NULL DEFAULT '',
  note VARCHAR(500) NOT NULL DEFAULT '',
  UNIQUE KEY uq_numero_anno (numero, anno),
  CONSTRAINT fk_fattura_cliente FOREIGN KEY (cliente_id) REFERENCES clienti(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS scadenze_fattura (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  fattura_id BIGINT NOT NULL,
  numero_rata INT NOT NULL,
  data_scadenza DATE NOT NULL,
  importo DECIMAL(12,2) NOT NULL DEFAULT 0,
  pagata_il DATETIME NULL,
  note VARCHAR(255) NOT NULL DEFAULT '',
  CONSTRAINT fk_scadenza_fattura FOREIGN KEY (fattura_id) REFERENCES fatture(id) ON DELETE CASCADE,
  UNIQUE KEY uq_scadenza_fattura_rata (fattura_id, numero_rata)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fornitori (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  ragione_sociale VARCHAR(150) NOT NULL,
  piva VARCHAR(20) NOT NULL DEFAULT '',
  cf VARCHAR(20) NOT NULL DEFAULT '',
  indirizzo VARCHAR(150) NOT NULL DEFAULT '',
  cap VARCHAR(10) NOT NULL DEFAULT '',
  citta VARCHAR(100) NOT NULL DEFAULT '',
  provincia VARCHAR(50) NOT NULL DEFAULT '',
  email VARCHAR(120) NOT NULL DEFAULT '',
  telefono VARCHAR(30) NOT NULL DEFAULT ''
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fatture_fornitori (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  fornitore_id BIGINT NOT NULL,
  numero VARCHAR(60) NOT NULL,
  data DATE NOT NULL,
  totale DECIMAL(12,2) NOT NULL DEFAULT 0,
  metodo_pagamento VARCHAR(100) NOT NULL DEFAULT '',
  data_scadenza DATE NULL,
  pagata_il DATE NULL,
  note VARCHAR(500) NOT NULL DEFAULT '',
  CONSTRAINT fk_fattura_fornitore FOREIGN KEY (fornitore_id) REFERENCES fornitori(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS righe_fatture_fornitori (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  fattura_fornitore_id BIGINT NOT NULL,
  descrizione VARCHAR(300) NOT NULL,
  quantita DECIMAL(12,3) NOT NULL DEFAULT 1,
  prezzo_unitario DECIMAL(12,2) NOT NULL DEFAULT 0,
  sconto_percentuale DECIMAL(5,2) NOT NULL DEFAULT 0,
  aliquota_iva DECIMAL(5,2) NOT NULL DEFAULT 22,
  natura_iva VARCHAR(5) NOT NULL DEFAULT '',
  CONSTRAINT fk_riga_fattura_fornitore FOREIGN KEY (fattura_fornitore_id)
    REFERENCES fatture_fornitori(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS documenti_trasporto (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tipo VARCHAR(12) NOT NULL,
  serie VARCHAR(10) NOT NULL DEFAULT '',
  numero INT NOT NULL,
  anno INT NOT NULL,
  data DATE NOT NULL,
  cliente_id BIGINT NULL,
  fornitore_id BIGINT NULL,
  destinazione_merce VARCHAR(255) NOT NULL DEFAULT '',
  causale VARCHAR(120) NOT NULL DEFAULT '',
  note VARCHAR(500) NOT NULL DEFAULT '',
  fattura_id BIGINT NULL,
  UNIQUE KEY uq_ddt_tipo_serie_numero_anno (tipo, serie, numero, anno),
  CONSTRAINT fk_ddt_cliente FOREIGN KEY (cliente_id) REFERENCES clienti(id),
  CONSTRAINT fk_ddt_fornitore FOREIGN KEY (fornitore_id) REFERENCES fornitori(id),
  CONSTRAINT fk_ddt_fattura FOREIGN KEY (fattura_id) REFERENCES fatture(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS righe_documento_trasporto (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  ddt_id BIGINT NOT NULL,
  descrizione VARCHAR(300) NOT NULL,
  quantita DECIMAL(12,3) NOT NULL DEFAULT 1,
  prezzo_unitario DECIMAL(12,2) NOT NULL DEFAULT 0,
  sconto_percentuale DECIMAL(5,2) NOT NULL DEFAULT 0,
  aliquota_iva DECIMAL(5,2) NOT NULL DEFAULT 22,
  natura_iva VARCHAR(5) NOT NULL DEFAULT '',
  CONSTRAINT fk_riga_ddt FOREIGN KEY (ddt_id) REFERENCES documenti_trasporto(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS allegati_ddt (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  ddt_id BIGINT NOT NULL,
  nome_file VARCHAR(255) NOT NULL,
  tipo_mime VARCHAR(120) NOT NULL DEFAULT 'application/octet-stream',
  contenuto MEDIUMBLOB NOT NULL,
  caricato_il TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_allegato_ddt FOREIGN KEY (ddt_id) REFERENCES documenti_trasporto(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ddt_fatture_fornitori (
  ddt_id BIGINT NOT NULL,
  fattura_fornitore_id BIGINT NOT NULL,
  PRIMARY KEY (ddt_id, fattura_fornitore_id),
  CONSTRAINT fk_ddt_fornitore_link_ddt FOREIGN KEY (ddt_id)
    REFERENCES documenti_trasporto(id) ON DELETE CASCADE,
  CONSTRAINT fk_ddt_fornitore_link_fattura FOREIGN KEY (fattura_fornitore_id)
    REFERENCES fatture_fornitori(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS note_credito (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  serie VARCHAR(10) NOT NULL DEFAULT '',
  numero INT NOT NULL,
  anno INT NOT NULL,
  data DATE NOT NULL,
  cliente_id BIGINT NOT NULL,
  fattura_id BIGINT NOT NULL,
  ddt_id BIGINT NOT NULL,
  causale VARCHAR(120) NOT NULL DEFAULT '',
  note VARCHAR(500) NOT NULL DEFAULT '',
  UNIQUE KEY uq_nota_credito_serie_numero_anno (serie, numero, anno),
  UNIQUE KEY uq_nota_credito_ddt (ddt_id),
  CONSTRAINT fk_nota_credito_cliente FOREIGN KEY (cliente_id) REFERENCES clienti(id),
  CONSTRAINT fk_nota_credito_fattura FOREIGN KEY (fattura_id) REFERENCES fatture(id),
  CONSTRAINT fk_nota_credito_ddt FOREIGN KEY (ddt_id) REFERENCES documenti_trasporto(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS righe_nota_credito (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  nota_credito_id BIGINT NOT NULL,
  ddt_riga_id BIGINT NOT NULL,
  descrizione VARCHAR(300) NOT NULL,
  quantita DECIMAL(12,3) NOT NULL DEFAULT 1,
  prezzo_unitario DECIMAL(12,2) NOT NULL DEFAULT 0,
  sconto_percentuale DECIMAL(5,2) NOT NULL DEFAULT 0,
  aliquota_iva DECIMAL(5,2) NOT NULL DEFAULT 22,
  natura_iva VARCHAR(5) NOT NULL DEFAULT '',
  CONSTRAINT fk_riga_nota_credito FOREIGN KEY (nota_credito_id)
    REFERENCES note_credito(id) ON DELETE CASCADE,
  CONSTRAINT fk_riga_nota_credito_ddt FOREIGN KEY (ddt_riga_id)
    REFERENCES righe_documento_trasporto(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS preventivi_ordini (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  categoria VARCHAR(12) NOT NULL,
  tipo VARCHAR(12) NOT NULL,
  serie VARCHAR(10) NOT NULL DEFAULT '',
  numero INT NOT NULL,
  anno INT NOT NULL,
  data DATE NOT NULL,
  consegna DATE NULL,
  valido_fino_al DATE NULL,
  cliente_id BIGINT NULL,
  fornitore_id BIGINT NULL,
  oggetto VARCHAR(255) NOT NULL DEFAULT '',
  riferimento VARCHAR(160) NOT NULL DEFAULT '',
  stato VARCHAR(30) NOT NULL DEFAULT 'BOZZA',
  evaso TINYINT(1) NOT NULL DEFAULT 0,
  note VARCHAR(500) NOT NULL DEFAULT '',
  ddt_id BIGINT NULL,
  fattura_id BIGINT NULL,
  fattura_fornitore_id BIGINT NULL,
  UNIQUE KEY uq_preventivo_ordine (categoria,tipo,serie,numero,anno),
  UNIQUE KEY uq_preventivo_ordine_ddt (ddt_id),
  UNIQUE KEY uq_preventivo_ordine_fattura (fattura_id),
  UNIQUE KEY uq_preventivo_ordine_fattura_fornitore (fattura_fornitore_id),
  CONSTRAINT fk_po_cliente FOREIGN KEY (cliente_id) REFERENCES clienti(id),
  CONSTRAINT fk_po_fornitore FOREIGN KEY (fornitore_id) REFERENCES fornitori(id),
  CONSTRAINT fk_po_ddt FOREIGN KEY (ddt_id) REFERENCES documenti_trasporto(id),
  CONSTRAINT fk_po_fattura FOREIGN KEY (fattura_id) REFERENCES fatture(id),
  CONSTRAINT fk_po_fattura_fornitore FOREIGN KEY (fattura_fornitore_id) REFERENCES fatture_fornitori(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS righe_preventivi_ordini (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  documento_id BIGINT NOT NULL,
  descrizione VARCHAR(300) NOT NULL,
  quantita DECIMAL(12,3) NOT NULL DEFAULT 1,
  prezzo_unitario DECIMAL(12,2) NOT NULL DEFAULT 0,
  sconto_percentuale DECIMAL(5,2) NOT NULL DEFAULT 0,
  aliquota_iva DECIMAL(5,2) NOT NULL DEFAULT 22,
  natura_iva VARCHAR(5) NOT NULL DEFAULT '',
  CONSTRAINT fk_riga_preventivo_ordine FOREIGN KEY (documento_id)
    REFERENCES preventivi_ordini(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS allegati_preventivi_ordini (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  documento_id BIGINT NOT NULL,
  nome_file VARCHAR(255) NOT NULL,
  tipo_mime VARCHAR(120) NOT NULL DEFAULT 'application/octet-stream',
  contenuto MEDIUMBLOB NOT NULL,
  caricato_il TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_allegato_preventivo_ordine FOREIGN KEY (documento_id)
    REFERENCES preventivi_ordini(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS righe_fattura (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  fattura_id BIGINT NOT NULL,
  descrizione VARCHAR(300) NOT NULL,
  quantita DECIMAL(12,3) NOT NULL DEFAULT 1,
  prezzo_unitario DECIMAL(12,2) NOT NULL DEFAULT 0,
  sconto_percentuale DECIMAL(5,2) NOT NULL DEFAULT 0,
  aliquota_iva DECIMAL(5,2) NOT NULL DEFAULT 22,
  natura_iva VARCHAR(5) NOT NULL DEFAULT '',
  CONSTRAINT fk_riga_fattura FOREIGN KEY (fattura_id) REFERENCES fatture(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS impostazioni (
  chiave VARCHAR(80) PRIMARY KEY,
  valore TEXT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS versamenti_iva (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tipo_periodo VARCHAR(12) NOT NULL,
  anno SMALLINT NOT NULL,
  periodo TINYINT NOT NULL,
  data_versamento DATE NOT NULL,
  importo DECIMAL(12,2) NOT NULL,
  riferimento VARCHAR(160) NOT NULL DEFAULT '',
  note VARCHAR(500) NOT NULL DEFAULT '',
  CONSTRAINT ck_versamento_iva_tipo CHECK (tipo_periodo IN ('MENSILE','TRIMESTRALE')),
  CONSTRAINT ck_versamento_iva_importo CHECK (importo > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS movimenti_magazzino (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  prodotto_id BIGINT NOT NULL,
  data DATE NOT NULL,
  quantita DECIMAL(12,3) NOT NULL,
  causale VARCHAR(40) NOT NULL,
  riferimento VARCHAR(120) NOT NULL DEFAULT '',
  ddt_id BIGINT NULL,
  note VARCHAR(255) NOT NULL DEFAULT '',
  CONSTRAINT fk_movimento_prodotto FOREIGN KEY (prodotto_id) REFERENCES prodotti(id),
  CONSTRAINT fk_movimento_ddt FOREIGN KEY (ddt_id) REFERENCES documenti_trasporto(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX IF NOT EXISTS idx_fatture_cliente ON fatture (cliente_id);
CREATE INDEX IF NOT EXISTS idx_fatture_data ON fatture (data);
CREATE INDEX IF NOT EXISTS idx_fatture_stato ON fatture (stato);
CREATE INDEX IF NOT EXISTS idx_fatture_stato_fe ON fatture (stato_fe);
CREATE INDEX IF NOT EXISTS idx_righe_fattura_fattura ON righe_fattura (fattura_id);
CREATE INDEX IF NOT EXISTS idx_scadenze_fattura_fattura ON scadenze_fattura (fattura_id);
CREATE INDEX IF NOT EXISTS idx_ff_fornitore ON fatture_fornitori (fornitore_id);
CREATE INDEX IF NOT EXISTS idx_ff_data ON fatture_fornitori (data);
CREATE INDEX IF NOT EXISTS idx_ff_pagata ON fatture_fornitori (pagata_il);
CREATE INDEX IF NOT EXISTS idx_ddt_data ON documenti_trasporto (data);
CREATE INDEX IF NOT EXISTS idx_ddt_cliente ON documenti_trasporto (cliente_id);
CREATE INDEX IF NOT EXISTS idx_ddt_fornitore ON documenti_trasporto (fornitore_id);
CREATE INDEX IF NOT EXISTS idx_ddt_fattura ON documenti_trasporto (fattura_id);
CREATE INDEX IF NOT EXISTS idx_po_data ON preventivi_ordini (data);
CREATE INDEX IF NOT EXISTS idx_po_cliente ON preventivi_ordini (cliente_id);
CREATE INDEX IF NOT EXISTS idx_po_fornitore ON preventivi_ordini (fornitore_id);
CREATE INDEX IF NOT EXISTS idx_po_stato ON preventivi_ordini (stato);
CREATE INDEX IF NOT EXISTS idx_magazzino_prodotto ON movimenti_magazzino (prodotto_id);
CREATE INDEX IF NOT EXISTS idx_magazzino_data ON movimenti_magazzino (data);
CREATE INDEX IF NOT EXISTS idx_clienti_ragione ON clienti (ragione_sociale);
CREATE INDEX IF NOT EXISTS idx_fornitori_ragione ON fornitori (ragione_sociale);
CREATE INDEX IF NOT EXISTS idx_prodotti_descrizione ON prodotti (descrizione);
