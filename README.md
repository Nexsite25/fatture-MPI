# Fatture PMI — Gestionale di fatturazione

Applicazione desktop per la gestione della fatturazione di **piccole e medie imprese**,
sviluppata in **Java 25** con interfaccia Swing (tema FlatLaf) e database **MySQL**.

## Funzionalità

- **Clienti**: anagrafica completa (ragione sociale, P.IVA, indirizzo, contatti) con ricerca.
- **Fornitori**: anagrafica fornitori separata dai clienti.
- **IVA**: aliquote configurabili e codici natura IVA italiani N1–N7 con sottocodici
  aggiornati sulle righe di fatture di vendita, preventivi/ordini, DDT e fatture fornitore.
  Nell'inserimento delle righe, un menu a tendina unico permette di scegliere l'aliquota
  configurata oppure una tipologia natura con codice e descrizione; la scelta valorizza
  insieme aliquota e natura per evitare combinazioni incoerenti.
  Le fatture fornitore supportano imponibile, aliquota, natura e importo IVA per riga;
  quelle storiche senza dettaglio non ricevono ripartizioni stimate e restano escluse
  dall'IVA acquisti. La sezione *IVA e versamenti* confronta l'IVA vendite al netto delle
  note di credito, l'IVA acquisti dettagliata e i versamenti registrati manualmente,
  per mese o trimestre. La differenza è solo informativa e non costituisce un saldo fiscale:
  non include crediti, compensazioni o rettifiche.
- **Acquisti**: registro delle fatture fornitore con ricerca, filtro per stato (da pagare,
  scadute, pagate), inserimento e modifica della testata e delle righe IVA, metodo e scadenza
  modificabili e registrazione/riapertura del pagamento. La data effettiva del pagamento viene
  salvata; sono inoltre registrabili tipo acquisto, budget previsto, riferimento all'ordine di
  lavoro e stato di fatturazione. Il registro mostra questi dati insieme alle modalità di
  pagamento standard (RiBa 30/60/90 giorni, bonifico, acconto e consegna/ritiro). Fatture
  generate dagli ordini copiano le righe e il trattamento IVA, mentre quelle registrate dai DDT
  confluiscono nello stesso registro.
- **Prodotti e servizi**: listino con codice, descrizione, prezzo e unità di misura.
- **Fatture**: emissione con numerazione progressiva annuale, basata sul numero massimo già
  assegnato nell'anno (ad esempio `FT-2026-09`, poi `FT-2026-010`); righe con
  quantità/prezzo/sconto/IVA, stati (EMESSA / PAGATA), oggetto, note iniziali, scadenza
  e condizioni di pagamento;
  ricerca per intervallo di data e ora, filtro per stato, ordinamento per importo e priorità
  d'incasso con giorni trascorsi. Le date/ore effettive di emissione e saldo vengono registrate
  da questa versione; per lo storico precedente restano non disponibili.
- **DDT di vendita e acquisto**: numerazione per serie e anno, gestione testata, destinazione
  merce e righe, ricerca e filtri per data/controparte/causale/stato fatturazione, duplicazione, stampa,
  esportazione PDF e allegati salvati nel database (massimo 10 MB per file). I DDT di vendita
  possono generare una fattura attiva oppure collegarsi a una fattura del cliente; i DDT di
  acquisto si collegano a fatture fornitore registrate dall'utente. Una nota di credito può
  essere generata da un DDT di vendita già collegato a una fattura, scegliendo le righe e le
  quantità da stornare; i valori non possono superare il DDT né il residuo della fattura.
- **Preventivi e ordini**: preventivi di vendita e ordini di acquisto (oltre ai documenti
  dell'altra tipologia), numerazione per serie e anno, validità dei preventivi, date di consegna,
  oggetto e riferimento, stato,
  evasione, righe, duplicazione, filtri, allegati fino a 10 MB, stampa e PDF. I documenti di
  vendita si convertono in DDT o fatture attive; gli ordini di acquisto si convertono in DDT o
  registrano la fattura fornitore, conservando il collegamento all'origine.
- **Stampa ed esportazione**: anteprima di stampa integrata ed esportazione **PDF** con fattura
  in italiano, intestazione aziendale e cliente, dettaglio di quantità/prezzi/sconti/IVA,
  modalità di pagamento, IBAN e riepilogo dei totali. PDF esportato e PDF allegato all'email
  usano lo stesso layout configurabile. Fatture e documenti commerciali
  possono essere esportati anche in **Excel `.xlsx`, `.xls` e `.xlsm`** con righe e totali
  numerici; i file `.xlsm` non includono macro VBA. L'esportazione `.xlsb` non è supportata.
- **Aspetto dei documenti**: logo e firma grafica caricabili da file PNG/JPEG, con anteprima
  nelle impostazioni; il logo aziendale è mostrato anche nella barra laterale dell'applicazione.
  Font e colori sono configurabili con layout A4 condiviso tra fatture, preventivi, ordini e DDT. Nell'editor visuale
  si possono spostare e ridimensionare i riquadri di logo, intestazione aziendale, titolo,
  dati, righe, totali, pagamento, note, piè di pagina e firma. Il nome stampato è la ragione
  sociale configurata nelle Impostazioni. La firma è una resa grafica e non una firma digitale.
- **Invio email fatture**: spedisce al recapito email del cliente registrato, allegando il PDF.
  Configurare server, porta, sicurezza, utente, password e mittente SMTP in *Impostazioni*;
  usare **Test SMTP** prima del primo invio. Le credenziali sono salvate nella configurazione
  locale `~/.fatturazione/config.properties`, con permessi limitati al proprietario sui file
  system che supportano permessi POSIX. Per provider come Gmail usare una password per le app.
- **API REST**: servizio HTTPS opzionale, disattivato per impostazione predefinita e configurabile
  in *Impostazioni*. Supporta operazioni CRUD su clienti, fornitori, prodotti, fatture,
  fatture fornitore, preventivi/ordini, DDT e versamenti IVA; espone inoltre dashboard,
  riepilogo IVA e conversione degli ordini in DDT/fatture. Le richieste usano JSON e il token
  `Authorization: Bearer ...`; il corpo massimo è 1 MiB. L'API non espone impostazioni,
  credenziali SMTP/database o dati di licenza. La rimozione di una fattura fornitore collegata
  a un DDT è rifiutata. Le date richieste nelle conversioni devono essere nel formato
  `AAAA-MM-GG`; valori mancanti o malformati sono rifiutati come richieste non valide.
- **Dashboard**: riepilogo operativo con fatturato e incassi del mese, crediti aperti,
  IVA sulle vendite incassate, ordini in attesa, preventivi prossimi alla scadenza e DDT
  da fatturare. La sezione *Reportistica* mostra l'andamento mensile annuale e, nell'analisi
  clienti, confronta tutti i clienti del periodo: il grafico mostra fatturato e giorni medi
  di pagamento, mentre i quattro estremi (migliore e peggiore fatturato, migliore e peggiore
  pagatore) sono evidenziati con colonne colorate, nomi aziendali completi, etichette dei ruoli
  e legenda; se un cliente ricopre più ruoli, le etichette li mostrano tutti e la colonna usa
  il colore del ruolo in ordine di priorità della legenda. I colori sono blu intenso `#1E3A8A`
  (migliore fatturato), azzurro `#93C5FD` (peggiore fatturato), verde `#10B981` (migliore
  pagatore) e rosso `#EF4444` (peggiore pagatore); gli altri clienti sono grigio ardesia.
  Il grafico usa il fatturato in euro sull'asse sinistro e i giorni medi sull'asse destro,
  con barra di scorrimento orizzontale sempre visibile sotto il grafico e scorrimento verticale
  sul lato destro per mantenere leggibili nomi e ruoli. Il criterio pagamenti è selezionabile
  tra ritardo rispetto alla scadenza (fatture saldate con scadenza registrata; valori negativi
  indicano pagamenti anticipati) e giorni tra emissione e incasso. L'asse e il criterio dei
  migliori/peggiori pagatori seguono la metrica selezionata; quando mancano date di pagamento
  o scadenze necessarie, l'interfaccia lo segnala. Una barra di scorrimento verticale è sempre
  disponibile sul lato destro del grafico. La tabella sottostante mostra tutti i clienti, anche quelli senza
  fatture nel periodo selezionato; il periodo si filtra per anno e mese.
  Nel grafico il fatturato è attribuito alla data della fattura e l'incassato alla data
  effettiva di pagamento; i pagamenti storici privi di data non vengono assegnati a un mese.
  Gli importi sono al netto delle note di credito registrate e includono l'IVA; non
  rappresentano l'utile netto, poiché tutti i costi e le spese non sono gestiti.
- **Importa DB**: dalla Dashboard o dalla barra laterale avvia una procedura guidata per
  importare clienti, fornitori, prodotti e fatture con relative righe da MySQL, PostgreSQL,
  SQLite, SQL Server, MongoDB, CouchDB, database Invoicex e file CSV/TXT/JSON/JSONL. Per i
  database SQL il wizard rileva tabelle e colonne tramite i metadati del motore selezionato
  e propone alias comuni per schemi legacy; per file e sorgenti NoSQL è disponibile la
  mappatura dei campi. Per CouchDB il campo `type` del documento seleziona la categoria.
  Verificare sempre le associazioni e gli ID delle relazioni prima di avviare l'importazione.
  L'importazione rimappa gli ID delle relazioni,
  consente di ignorare, sovrascrivere o duplicare i record già presenti e scrive i dati in
  una singola transazione: un errore SQL interrompe l'operazione e annulla il lotto.
- **Server**: dalla barra laterale si possono configurare più profili MySQL e attivarli senza
  riavviare l'applicazione. Il nuovo pool viene inizializzato e migrato prima di sostituire quello
  corrente; in caso di connessione non riuscita il server attivo non viene cambiato. I profili,
  inclusa la password, sono salvati in `~/.fatturazione/config.properties`.
- **Prestazioni**: Dashboard e tabelle CRUD caricano i dati fuori dall'EDT; importazioni, email,
  anteprime e generazioni PDF/Excel usano un executor condiviso di thread virtuali. I quattro
  totali monetari del riepilogo Dashboard provengono da una singola query SQL aggregata. Gli
  `.xlsx` sono scritti con SXSSF mantenendo in memoria al massimo 100 righe; `.xls` e `.xlsm`
  restano nei rispettivi writer compatibili.
- **Impostazioni**: dati dell'azienda (intestazione fattura), IBAN, IVA predefinita,
  URL del servizio di attivazione.
- **Installazione guidata**: al primo avvio viene richiesta la connessione MySQL; il database
  e le tabelle vengono creati automaticamente. Le nuove colonne del registro acquisti vengono
  aggiunte automaticamente a ogni database selezionato, senza alter manuali.
- **Attivazione licenza**: richiede Internet per l'attivazione online; disponibile modalità
  offline dimostrativa con chiavi `DEMO-XXXX`.

## Requisiti

- **JDK 25** (o superiore)
- **Maven 3.9+**
- **MySQL 8.0+** (o MariaDB 10.6+) in esecuzione e raggiungibile

## Compilazione ed esecuzione

Prima di iniziare, installare **JDK 25 o superiore**, **Maven 3.9 o superiore** e avviare
un server **MySQL 8+ o MariaDB 10.6+**. Aprire un terminale nella cartella principale del
progetto, quella che contiene `pom.xml`.

### Linux e macOS

```bash
cd /percorso/del/progetto/fatturazione-pmi
~/.maven/maven-3.10.0/bin/mvn clean package
java -jar target/fatturazione.jar
```

Se Maven è installato in un'altra posizione, sostituire il percorso con quello corretto;
se il comando `mvn` è già nel `PATH`, si può usare `mvn clean package`.
Per aggiungere l'installazione indicata al `PATH` solo per il terminale corrente:

```bash
export PATH="$HOME/.maven/maven-3.10.0/bin:$PATH"
```

### Layout desktop adattivo

La finestra aggiorna il layout al ridimensionamento tramite `ResponsiveController`:

- **Compact (< 1100 px):** navigazione a icone e form anagrafica/fattura su una colonna,
  con scorrimento verticale.
- **Standard (1200–1920 px):** navigazione completa e form su due colonne.
- **Ultra-wide (> 1920 px):** contenuto centrale limitato a 1600 px; la reportistica
  mostra analisi clienti e riepilogo IVA affiancati (l'andamento annuale resta
  selezionabile in una scheda dedicata); nella pagina IVA, prospetto e versamenti
  sono disposti affiancati.

Il grafico clienti assegna 60–120 px a colonna e abilita lo scorrimento orizzontale
solo quando non riesce a mostrarle tutte. Le tabelle mantengono larghezze minime e
attivano lo scorrimento orizzontale sotto la somma dei minimi; l'editor A4 mantiene
la scala del foglio e lo centra quando lo spazio lo consente.

Su macOS, se si usa XAMPP, avviare prima **MySQL Database** da XAMPP Manager.

Per aggiungere gli indici alle installazioni esistenti, selezionare il database corretto
e applicare `src/main/resources/schema_optimization.sql`. Lo script controlla gli indici
già presenti e non duplica quelli creati automaticamente da InnoDB per le chiavi esterne;
le nuove installazioni ricevono gli indici attraverso `schema.sql`.

### API REST HTTPS

1. In *Impostazioni*, abilita l'API, scegli indirizzo di bind e porta (predefiniti
   `0.0.0.0:8443`), genera un token e seleziona un keystore PKCS12 con password.
2. Riavvia l'applicazione. Il server accetta solo HTTPS con TLS 1.2 o superiore; se la
   configurazione non è valida, l'app segnala l'errore e l'interfaccia desktop resta disponibile.
3. Conserva token e password del keystore come credenziali: sono memorizzati nella configurazione
   locale `~/.fatturazione/config.properties`. Per disattivare il servizio, deseleziona l'opzione
   e riavvia l'app.

Per generare un keystore di prova (il client deve comunque fidarsi del certificato autofirmato),
esegui `keytool` e inserisci la password quando richiesta:

```bash
keytool -genkeypair -alias fatturazione-api -keyalg RSA -keysize 3072 \
  -storetype PKCS12 -keystore fatturazione-api.p12 -validity 365 \
  -dname "CN=localhost" -ext "SAN=dns:localhost,ip:127.0.0.1"
```

Endpoint disponibili sotto `/api/v1`:

| Metodo | Percorso | Descrizione |
|---|---|---|
| GET | `/health` | Stato del servizio |
| GET, POST | `/clients` | Elenco e creazione clienti |
| GET, PUT, DELETE | `/clients/{id}` | Dettaglio, modifica ed eliminazione cliente |
| GET, POST | `/suppliers`, `/products` | Elenco e creazione fornitori/prodotti |
| GET, PUT, DELETE | `/suppliers/{id}`, `/products/{id}` | Dettaglio, modifica ed eliminazione |
| GET, POST | `/invoices`, `/supplier-invoices` | Elenco e creazione fatture |
| GET, PUT, DELETE | `/invoices/{id}`, `/supplier-invoices/{id}` | Dettaglio, modifica ed eliminazione |
| PATCH | `/invoices/{id}/payment`, `/supplier-invoices/{id}/payment` | Aggiorna il pagamento (`{"paid":true}`) |
| GET, POST | `/commercial-documents`, `/delivery-notes` | Elenco e creazione documenti |
| GET, PUT, DELETE | `/commercial-documents/{id}`, `/delivery-notes/{id}` | Dettaglio, modifica ed eliminazione |
| POST | `/commercial-documents/{id}/convert/{delivery-note\|sales-invoice\|purchase-invoice}` | Conversione ordine |
| GET, POST | `/vat-payments` | Elenco annuale e registrazione versamenti IVA |
| GET, PUT, DELETE | `/vat-payments/{id}` | Dettaglio, modifica ed eliminazione versamento |
| GET | `/vat-report?year=2026&period=MENSILE` | Riepilogo IVA mensile o trimestrale |
| GET | `/dashboard` | Riepilogo operativo |
| GET | `/dashboard/annual?year=2026` | KPI annuali e andamento mensile |
| GET | `/dashboard/customers?year=2026&month=0&page=1&limit=20&metric=OVERDUE` | Analisi clienti paginata con ruoli e metriche di pagamento |

`GET /invoices` restituisce una pagina, ordinata dalla fattura più recente:
`?page=1&limit=20`. I parametri predefiniti sono `page=1` e `limit=20`;
`limit` è compreso tra 1 e 100. La risposta contiene `items`, `page`, `limit`,
`total` e `totalPages`. Per esempio:

```bash
curl --cacert certificato-ca.pem \
  -H "Authorization: ******" \
  "https://localhost:8443/api/v1/invoices?page=1&limit=20"
```

`GET /dashboard/customers` accetta `month` da 0 (anno intero) a 12 e `metric`
`OVERDUE` o `PAYMENT`; include i ruoli `BEST_REVENUE`, `WORST_REVENUE`,
`BEST_PAYER` e `WORST_PAYER`. `datiPagamentoMancanti` segnala metriche non
disponibili per il periodo. Gli endpoint annuale e clienti evitano al client
mobile di scaricare tutte le fatture per costruire dashboard e grafici.

La UI Swing e il controller REST condividono `FatturaService`, che applica le
regole di validazione prima di delegare la persistenza a `FatturaRepository`;
`FatturaDaoRepository` collega il repository al DAO JDBC esistente.

Tutte le richieste, incluse quelle di lettura, richiedono
`Authorization: Bearer <TOKEN>`; gli endpoint con corpo accettano `application/json`
e sono limitati a 1 MiB. Per esempio:

```bash
curl --cacert certificato-ca.pem \
  -H "Authorization: Bearer <TOKEN>" \
  https://localhost:8443/api/v1/clients
```

Usa un certificato emesso da una CA attendibile per i client reali e non esporre il servizio
su reti non attendibili. Il token e la password del keystore sono salvati localmente nella
configurazione dell'applicazione; proteggi l'accesso al tuo account macOS,Linux,Windows.

### Logo, firma e layout dei documenti

1. In *Impostazioni*, inserisci la ragione sociale che vuoi mostrare e carica logo e firma
   grafica dal computer. Sono supportati PNG e JPEG fino a 5 MB e 20 megapixel.
2. Apri **Editor visuale del layout PDF**. Seleziona un riquadro sul foglio, trascinalo per
   spostarlo oppure trascina l'angolo inferiore destro per ridimensionarlo. Puoi configurare
   font, colore principale, colore delle intestazioni e margine della pagina.
3. Premi **Salva layout**; poi **Salva impostazioni** per salvare nome e immagini. Le modifiche
   al layout sono condivise da fatture, preventivi, ordini e DDT e vengono usate nei PDF e
   nell'invio email delle fatture.

Le immagini vengono copiate in `~/.fatturazione/branding`; le impostazioni del layout sono
memorizzate nel database. In caso di migrazione su un altro computer, trasferire anche le immagini
e ricaricarle dalle Impostazioni. La firma grafica è solo visiva e non sostituisce una firma
digitale qualificata. Il font selezionato viene usato se disponibile sul sistema di rendering;
in caso contrario è applicato il fallback sans-serif del PDF.

### Creazione del DMG su macOS

Dopo aver installato JDK 25 e Maven, eseguire dalla cartella principale del progetto:

```bash
~/.maven/maven-3.10.0/bin/mvn clean package
jpackage \
  --name FatturazionePMI \
  --input target \
  --main-jar fatturazione.jar \
  --main-class com.pmi.fatture.Main \
  --type dmg \
  --icon src/main/resources/app-icon.icns
```

L'opzione `--icon` imposta l'icona dell'applicazione nel DMG. `jpackage` su macOS
richiede un file `.icns`: non usa direttamente `logo.svg` o i file PNG.

### Creazione dei pacchetti Windows e Linux

Windows e Linux richiedono strumenti di packaging disponibili solo sui rispettivi
sistemi. Su Linux, dopo aver installato JDK 25, Maven e gli strumenti per il formato
scelto (`dpkg-deb` per DEB, `rpmbuild` per RPM), eseguire dalla cartella principale:

```bash
mvn clean package
jpackage \
  --name FatturazionePMI \
  --app-version 1.0.0 \
  --input target \
  --main-jar fatturazione.jar \
  --main-class com.pmi.fatture.Main \
  --type deb \
  --icon src/main/resources/app-icon.png \
  --linux-package-name fatturazione-pmi \
  --linux-menu-group Office \
  --linux-shortcut
```

Per generare un RPM, sostituire `--type deb` con `--type rpm`. L'icona PNG usata
dal comando è `src/main/resources/app-icon.png`; non è presente un file
`icons/logo.png` nel progetto.

In alternativa, la workflow GitHub Actions **Package desktop installers** crea:

- un installer **MSI** per Windows (con WiX Toolset e l'icona `.ico`);
- un pacchetto **DEB** e uno **RPM** per Linux (con l'icona PNG).

Per avviare la creazione manualmente, aprire **Actions** su GitHub, selezionare
**Package desktop installers** e premere **Run workflow**. La workflow parte anche
automaticamente quando viene pubblicato un tag che inizia con `v`. Al termine,
scaricare gli installer dagli artifact `fatturazione-pmi-windows-msi` e
`fatturazione-pmi-linux-deb-rpm` dell'esecuzione.

### Windows (PowerShell)

```powershell
Set-Location "C:\percorso\del\progetto\fatturazione-pmi"
mvn.cmd clean package
java -jar target\fatturazione.jar
```

Il comando `clean package` compila il progetto e crea il JAR eseguibile in `target`.
Per i successivi avvii, con il database già attivo, è sufficiente eseguire il comando
`java -jar` indicato per il proprio sistema operativo.

Al primo avvio:

1. **Configurazione database** — inserire host, porta, nome database (default `fatturazione`),
   utente e password di MySQL. Il database e le tabelle vengono creati automaticamente.
2. **Attivazione** — inserire la chiave di licenza e premere *Attiva online*
   (richiede connessione a Internet verso l'URL configurato nelle Impostazioni),
   oppure usare una chiave dimostrativa `DEMO-XXXX` con *Attiva offline*.

I dati di configurazione sono salvati in `~/.fatturazione/config.properties`.

## Servizio di attivazione (licenze online)

L'applicazione contatta con una richiesta HTTP GET:

```
<activation.url>?key=<CHIAVE>
```

e considera la licenza valida se la risposta HTTP è `200` con corpo contenente `OK`.
L'URL predefinito è configurabile da *Impostazioni*. Per la prova senza server di licenze
usare il pulsante **Attiva offline** con chiavi nel formato `DEMO-XXXX`.

## Struttura del progetto

```
src/main/java/com/pmi/fatture/
├── Main.java                  Avvio, setup DB, attivazione
├── config/AppConfig.java      Configurazione locale (file properties)
├── db/Database.java           Pool HikariCP + creazione automatica schema
├── db/ClienteDao.java         Accesso dati clienti
├── db/ProdottoDao.java        Accesso dati prodotti/servizi
├── db/FatturaDao.java         Accesso dati fatture + statistiche
├── db/DocumentoTrasportoDao.java  DDT, righe, collegamenti e allegati
├── db/DocumentoCommercialeDao.java Preventivi, ordini, conversioni e allegati
├── db/ImpostazioniDao.java    Chiave/valore per le impostazioni
├── model/Cliente.java         Record cliente
├── model/Prodotto.java        Record prodotto/servizio
├── model/RigaFattura.java     Riga fattura + calcoli
├── model/Fattura.java         Fattura con totali
├── model/DocumentoTrasporto.java DDT di vendita/acquisto
├── model/DocumentoCommerciale.java Preventivi e ordini
├── service/ActivationService.java  Attivazione online/offline
├── service/InvoiceHtml.java   Layout HTML della fattura
├── service/PdfExporter.java  Esportazione PDF (openhtmltopdf)
└── ui/                        Dashboard, Clienti, Fornitori, Prodotti, Fatture,
                               Preventivi/Ordini, DDT,
                               Impostazioni, wizard installazione/attivazione
src/main/resources/schema.sql  Schema MySQL (eseguito automaticamente)
src/main/resources/app-icon.svg Icona applicazione in SVG e PNG
```

## Note

- La numerazione delle fatture è progressiva e univoca per anno (vincolo `UNIQUE(numero, anno)`);
  il progressivo viene presentato nel formato `09`, `010`, `011` e prosegue senza troncamenti.
- L'eliminazione di una fattura elimina anche le relative righe (cascade su chiave esterna).
- Target Java 25; MySQL Connector/J 8.4 (linea LTS).
