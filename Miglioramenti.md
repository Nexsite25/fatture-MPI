# Gestionale Fatture PMI  
Architettura, Moduli, Funzionalità e Impostazioni

---

## 1. Panoramica del Progetto
Gestionale desktop per PMI, sviluppato con Java Swing (FlatLaf), orientato alla gestione completa del ciclo documentale: clienti, prodotti, preventivi, DDT, fatture, acquisti, pagamenti e analisi.

L’applicazione utilizza un’architettura modulare con separazione chiara tra UI, logica, servizi, repository e database.

---

## 2. Architettura del Sistema

### Interfaccia Utente (Swing + FlatLaf)
- Dashboard  
- Gestione Fatture  
- Gestione Clienti  
- Gestione DDT  
- Gestione Preventivi  
- Gestione Acquisti  
- Reportistica

### Presenters / Controllers
- Comunicazione tramite Event Bus  
- Gestione eventi UI → Servizi  
- Validazione input  
- Coordinamento tra moduli

### Servizi e Repository
Servizi:
- FatturaService  
- DDTService  
- PreventivoService  
- AcquistiService  
- ClienteService  
- ProdottoService  
- EmailService  
- DctiBeService

Repository:
- FatturaRepository  
- DDTRepository  
- PreventivoRepository  
- AcquistiRepository  
- ClienteRepository  
- ProdottoRepository

### Licenza & Attivazione
- Attivazione Online  
- Modalità DEMO Offline

### Data Access Layer (DAO)
- ClienteDao  
- FatturaDao  
- DDTDao  
- ProdottoDao  
- PreventivoDao  
- AcquistiDao

### Database
- MySQL / MariaDB  
- Connessione tramite HikariCP

### Email & Allegati
- SMTP  
- File Storage  
- Generazione PDF  
- Invio email documenti

---

# 3. Moduli Funzionali

---

## 3.1 Modulo Acquisti

### Funzionalità
- Gestione ordini di acquisto  
- Stato ordine (attesa, confermato, spedito, consegnato)  
- Stato fatturazione  
- Stato pagamento (RiBa 30/60gg, bonifico, acconto)  
- Data prevista consegna  
- Data pagamento effettivo  
- Collegamento ordine → DDT → fattura acquisto

### Campi principali
- Fornitore  
- Numero ordine  
- Data ordine  
- Metodo pagamento  
- Allegati (ordine, conferma, DDT, fattura)

---

## 3.2 Modulo Fatture (Vendita e Acquisto)

### Nuovi campi
- Oggetto documento  
- Note all’inizio  
- Validità  
- Subtotale  
- Natura IVA (menu a tendina)

### Calcoli IVA
- IVA scorporata  
- IVA imponibile  
- IVA incassata  
- IVA versata  
- Saldo IVA mensile/trimestrale

### Struttura documento
- Oggetto  
- Note iniziali  
- Corpo fattura  
- Subtotale  
- IVA  
- Totale  
- Scadenze  
- Modalità pagamento

---

## 3.3 Modulo Preventivi (Acquisto/Vendita)

### Requisiti
- Numerazione seriale progressiva  
- Subtotale  
- Validità  
- Natura IVA selezionabile  
- Conversione documento

### Dettagli riga
- Prezzo cadauno  
- Descrizione  
- Unità di misura  
- Sconto  
- Imponibile  
- IVA scorporata  
- IVA imponibile  
- Totale riga

---

## 3.4 Modulo DDT

### Campi
- Cliente  
- Destinazione merce  
- Numero di serie  
- Data  
- Causale  
- Collegamento a ordine/preventivo

### Dettagli riga
- Descrizione  
- Quantità  
- Unità di misura  
- Prezzo cadauno  
- Sconto  
- Imponibile  
- IVA scorporata  
- IVA imponibile  
- Subtotale  
- Totale documento

---

## 3.5 Sezione Impostazioni

### Funzionalità principali
Configurazione grafica e amministrativa dell’azienda, applicata a tutti i documenti generati.

### Logo aziendale
- Upload PNG/JPG/SVG  
- Ridimensionamento automatico  
- Anteprima live  
- Utilizzo in intestazioni PDF, email, dashboard e documenti fiscali

### Dicitura aziendale
- Inserimento diciture ufficiali  
- Supporto slogan e claim  
- Dicitura fiscale (regime, note obbligatorie)  
- Selezione tramite menu a tendina

### Font moderni per documenti
Libreria font professionali:
- Inter  
- Roboto  
- Source Sans Pro  
- Noto Sans  
- IBM Plex Sans  
- Lato  

Applicazione a:
- fatture  
- preventivi  
- DDT  
- ordini  
- report PDF  
- email  

Anteprima live del font selezionato.

### Impostazioni aggiuntive
- Colori tema documenti  
- Layout PDF (margini, intestazioni, righe totali)  
- Firma digitale/grafica  
- Configurazione SMTP  
- Numerazione documenti (prefissi, formati, progressivi)

---

# 4. Dashboard e Reportistica

## 4.1 Home Dashboard (Nuova)

### Modifiche
- Rimozione grafico attuale  
- Inserimento riassunto visivo:
  - Totale fatturato mese  
  - Totale incassato  
  - Totale da incassare  
  - IVA incassata / versata  
  - Ordini in attesa  
  - Preventivi in scadenza  
  - DDT da fatturare  

---

## 4.2 Pagina Grafici Avanzati

### Grafico a barre
- Cliente  
- Totale fatturato  
- Tempi medi pagamento  
- Percentuali assolvimento

### Funzionalità
- Grafico cliccabile  
- Espandibile  
- Dettaglio fatture  
- Storico annuale

---

# 5. Roadmap Priorità

| Priorità | Task | Impatto |
|----------|------|----------|
| 🔥 Alta | Modulo Acquisti | Ciclo ordine → fattura |
| 🔥 Alta | Migliorie Fatture | Conformità fiscale |
| 🔥 Alta | Preventivi seriali | Tracciabilità |
| 🔥 Alta | DDT avanzati | Logistica |
| 🔥 Alta | Dashboard Home | Stato aziendale |
| ⭐ Media | Grafici avanzati | Analisi clienti |
| ⭐ Bassa | API REST | Integrazione |

---

# 6. Autore
**Luca Faggi — 2026**
# 7. Schema Database (MySQL/MariaDB)

Di seguito lo schema database consigliato per il gestionale.  
La struttura è modulare e segue i componenti del sistema: clienti, prodotti, preventivi, DDT, fatture, acquisti, impostazioni, pagamenti.

---

## 7.1 Tabella CLIENTI

```sql
CREATE TABLE clienti (
    id INT AUTO_INCREMENT PRIMARY KEY,
    ragione_sociale VARCHAR(255) NOT NULL,
    partita_iva VARCHAR(20),
    codice_fiscale VARCHAR(20),
    indirizzo VARCHAR(255),
    cap VARCHAR(10),
    citta VARCHAR(100),
    provincia VARCHAR(5),
    nazione VARCHAR(50),
    email VARCHAR(255),
    telefono VARCHAR(50),
    pec VARCHAR(255),
    codice_destinatario VARCHAR(20),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);


CREATE TABLE prodotti (
    id INT AUTO_INCREMENT PRIMARY KEY,
    codice VARCHAR(50) UNIQUE,
    descrizione VARCHAR(255) NOT NULL,
    unita_misura VARCHAR(20),
    prezzo DECIMAL(10,2),
    iva INT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE preventivi (
    id INT AUTO_INCREMENT PRIMARY KEY,
    numero_seriale VARCHAR(50) UNIQUE NOT NULL,
    cliente_id INT NOT NULL,
    oggetto VARCHAR(255),
    note TEXT,
    validita INT,
    stato VARCHAR(50),
    subtotale DECIMAL(10,2),
    iva_totale DECIMAL(10,2),
    totale DECIMAL(10,2),
    natura_iva VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (cliente_id) REFERENCES clienti(id)
);

CREATE TABLE preventivi_righe (
    id INT AUTO_INCREMENT PRIMARY KEY,
    preventivo_id INT NOT NULL,
    prodotto_id INT,
    descrizione VARCHAR(255),
    quantita DECIMAL(10,2),
    prezzo DECIMAL(10,2),
    sconto DECIMAL(10,2),
    imponibile DECIMAL(10,2),
    iva_scoporata DECIMAL(10,2),
    iva_imponibile DECIMAL(10,2),
    totale_riga DECIMAL(10,2),
    FOREIGN KEY (preventivo_id) REFERENCES preventivi(id),
    FOREIGN KEY (prodotto_id) REFERENCES prodotti(id)
);

CREATE TABLE ddt (
    id INT AUTO_INCREMENT PRIMARY KEY,
    numero_serie VARCHAR(50) UNIQUE NOT NULL,
    cliente_id INT NOT NULL,
    destinazione_merce VARCHAR(255),
    data_ddt DATE NOT NULL,
    causale VARCHAR(100),
    collegamento_preventivo INT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (cliente_id) REFERENCES clienti(id)
);

CREATE TABLE ddt_righe (
    id INT AUTO_INCREMENT PRIMARY KEY,
    ddt_id INT NOT NULL,
    prodotto_id INT,
    descrizione VARCHAR(255),
    quantita DECIMAL(10,2),
    unita_misura VARCHAR(20),
    prezzo DECIMAL(10,2),
    sconto DECIMAL(10,2),
    imponibile DECIMAL(10,2),
    iva_scoporata DECIMAL(10,2),
    iva_imponibile DECIMAL(10,2),
    totale_riga DECIMAL(10,2),
    FOREIGN KEY (ddt_id) REFERENCES ddt(id),
    FOREIGN KEY (prodotto_id) REFERENCES prodotti(id)
);

CREATE TABLE fatture (
    id INT AUTO_INCREMENT PRIMARY KEY,
    numero_fattura VARCHAR(50) UNIQUE NOT NULL,
    cliente_id INT NOT NULL,
    oggetto VARCHAR(255),
    note TEXT,
    validita INT,
    subtotale DECIMAL(10,2),
    iva_totale DECIMAL(10,2),
    totale DECIMAL(10,2),
    natura_iva VARCHAR(50),
    metodo_pagamento VARCHAR(50),
    data_scadenza DATE,
    data_pagamento DATE,
    stato_pagamento VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (cliente_id) REFERENCES clienti(id)
);

CREATE TABLE fatture_righe (
    id INT AUTO_INCREMENT PRIMARY KEY,
    fattura_id INT NOT NULL,
    prodotto_id INT,
    descrizione VARCHAR(255),
    quantita DECIMAL(10,2),
    unita_misura VARCHAR(20),
    prezzo DECIMAL(10,2),
    sconto DECIMAL(10,2),
    imponibile DECIMAL(10,2),
    iva_scoporata DECIMAL(10,2),
    iva_imponibile DECIMAL(10,2),
    totale_riga DECIMAL(10,2),
    FOREIGN KEY (fattura_id) REFERENCES fatture(id),
    FOREIGN KEY (prodotto_id) REFERENCES prodotti(id)
);

CREATE TABLE acquisti (
    id INT AUTO_INCREMENT PRIMARY KEY,
    fornitore VARCHAR(255) NOT NULL,
    numero_ordine VARCHAR(50) UNIQUE NOT NULL,
    data_ordine DATE NOT NULL,
    stato_ordine VARCHAR(50),
    stato_fatturazione VARCHAR(50),
    metodo_pagamento VARCHAR(50),
    data_prevista_consegna DATE,
    data_pagamento DATE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE acquisti_righe (
    id INT AUTO_INCREMENT PRIMARY KEY,
    acquisto_id INT NOT NULL,
    descrizione VARCHAR(255),
    quantita DECIMAL(10,2),
    prezzo DECIMAL(10,2),
    iva INT,
    totale_riga DECIMAL(10,2),
    FOREIGN KEY (acquisto_id) REFERENCES acquisti(id)
);

CREATE TABLE impostazioni (
    id INT AUTO_INCREMENT PRIMARY KEY,
    logo LONGBLOB,
    dicitura_aziendale TEXT,
    font_documenti VARCHAR(100),
    colore_tema VARCHAR(20),
    firma_digitale LONGBLOB,
    smtp_host VARCHAR(255),
    smtp_port INT,
    smtp_user VARCHAR(255),
    smtp_password VARCHAR(255),
    prefisso_fatture VARCHAR(20),
    prefisso_preventivi VARCHAR(20),
    prefisso_ddt VARCHAR(20),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE pagamenti (
    id INT AUTO_INCREMENT PRIMARY KEY,
    fattura_id INT,
    metodo VARCHAR(50),
    importo DECIMAL(10,2),
    data_pagamento DATE,
    FOREIGN KEY (fattura_id) REFERENCES fatture(id)
);

CREATE TABLE audit_log (
    id INT AUTO_INCREMENT PRIMARY KEY,
    utente VARCHAR(255),
    azione VARCHAR(255),
    dettagli TEXT,
    ip VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

# 8. Diagramma ERD (Mermaid) con Indici e ON DELETE CASCADE

```mermaid
erDiagram

    CLIENTI ||--o{ PREVENTIVI : "cliente_id"
    CLIENTI ||--o{ FATTURE : "cliente_id"
    CLIENTI ||--o{ DDT : "cliente_id"

    PRODOTTI ||--o{ PREVENTIVI_RIGHE : "prodotto_id"
    PRODOTTI ||--o{ FATTURE_RIGHE : "prodotto_id"
    PRODOTTI ||--o{ DDT_RIGHE : "prodotto_id"

    PREVENTIVI ||--o{ PREVENTIVI_RIGHE : "preventivo_id"
    PREVENTIVI ||--o{ DDT : "collegamento_preventivo"

    FATTURE ||--o{ FATTURE_RIGHE : "fattura_id"
    FATTURE ||--o{ PAGAMENTI : "fattura_id"

    DDT ||--o{ DDT_RIGHE : "ddt_id"

    ACQUISTI ||--o{ ACQUISTI_RIGHE : "acquisto_id"

    CLIENTI {
        int id PK
        string ragione_sociale
        string partita_iva
        string codice_fiscale
        string indirizzo
        string email
        string telefono
        string pec
        string codice_destinatario
    }

    PRODOTTI {
        int id PK
        string codice
        string descrizione
        string unita_misura
        decimal prezzo
        int iva
    }

    PREVENTIVI {
        int id PK
        string numero_seriale
        int cliente_id FK
        string oggetto
        string note
        int validita
        decimal subtotale
        decimal iva_totale
        decimal totale
        string natura_iva
    }

    PREVENTIVI_RIGHE {
        int id PK
        int preventivo_id FK
        int prodotto_id FK
        string descrizione
        decimal quantita
        decimal prezzo
        decimal sconto
        decimal imponibile
        decimal iva_scoporata
        decimal iva_imponibile
        decimal totale_riga
    }

    DDT {
        int id PK
        string numero_serie
        int cliente_id FK
        string destinazione_merce
        date data_ddt
        string causale
        int collegamento_preventivo FK
    }

    DDT_RIGHE {
        int id PK
        int ddt_id FK
        int prodotto_id FK
        string descrizione
        decimal quantita
        decimal prezzo
        decimal imponibile
        decimal iva_scoporata
        decimal iva_imponibile
        decimal totale_riga
    }

    FATTURE {
        int id PK
        string numero_fattura
        int cliente_id FK
        string oggetto
        string note
        decimal subtotale
        decimal iva_totale
        decimal totale
        string natura_iva
        string metodo_pagamento
        date data_scadenza
        date data_pagamento
        string stato_pagamento
    }

    FATTURE_RIGHE {
        int id PK
        int fattura_id FK
        int prodotto_id FK
        string descrizione
        decimal quantita
        decimal prezzo
        decimal imponibile
        decimal iva_scoporata
        decimal iva_imponibile
        decimal totale_riga
    }

    PAGAMENTI {
        int id PK
        int fattura_id FK
        string metodo
        decimal importo
        date data_pagamento
    }

    ACQUISTI {
        int id PK
        string fornitore
        string numero_ordine
        date data_ordine
        string stato_ordine
        string stato_fatturazione
        string metodo_pagamento
        date data_prevista_consegna
        date data_pagamento
    }

    ACQUISTI_RIGHE {
        int id PK
        int acquisto_id FK
        string descrizione
        decimal quantita
        decimal prezzo
        int iva
        decimal totale_riga
    }

    IMPOSTAZIONI {
        int id PK
        blob logo
        string dicitura_aziendale
        string font_documenti
        string colore_tema
        blob firma_digitale
        string smtp_host
        int smtp_port
        string smtp_user
        string smtp_password
        string prefisso_fatture
        string prefisso_preventivi
        string prefisso_ddt
    }

    AUDIT_LOG {
        int id PK
        string utente
        string azione
        string dettagli
        string ip
        datetime created_at
    }
