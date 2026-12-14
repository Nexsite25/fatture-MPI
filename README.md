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
  salvata; fatture generate dagli ordini copiano le righe e il trattamento IVA, mentre quelle
  registrate dai DDT confluiscono nello stesso registro.
- **Prodotti e servizi**: listino con codice, descrizione, prezzo e unità di misura.
- **Magazzino**: giacenze per prodotto, rettifiche manuali e ricostruzione movimenti da DDT
  (match per descrizione prodotto: +acquisti / −vendite).
- **Fatture**: emissione con numerazione progressiva annuale, basata sul numero massimo già
  assegnato nell'anno (ad esempio `FT-2026-09`, poi `FT-2026-010`); righe con
  quantità/prezzo/sconto/IVA, stati di pagamento (EMESSA / PAGATA), stati di fatturazione
  elettronica (BOZZA / PRONTA / INVIATA / ACCETTATA / RIFIUTATA), oggetto, note iniziali,
  scadenza monolitica oppure **rate** (`scadenze_fattura`), condizioni di pagamento;
  export **XML FatturaPA** (FPR12/FPA12) senza invio automatico allo SDI; ricerca per
  intervallo di data e ora, filtro per stato, ordinamento per importo e priorità
  d'incasso con giorni trascorsi. Le date/ore effettive di emissione e saldo vengono registrate
  da questa versione; per lo storico precedente restano non disponibili.
- **Anagrafica fiscale**: clienti e azienda supportano PEC, codice destinatario SDI (7 caratteri),
  nazione ISO e, per l'azienda, codice fiscale e regime fiscale (es. `RF01`).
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
- **Anteprima fattura e convalida FE**: dall'editor fatture, **Anteprima** costruisce una bozza
  (cliente, righe, scadenze, numero provvisorio) e apre il layout HTML fedele (`InvoiceHtml`)
  con elenco errori/warning da `FatturaPaValidator` (non bloccanti al salvataggio). In elenco
  fatture la toolbar **Anteprima / Stampa** e il doppio click aprono la stessa anteprima.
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
  riepilogo IVA, conversione degli ordini in DDT/fatture e backup/ripristino SQL del database.
  Le richieste CRUD usano JSON; backup e ripristino trasferiscono file SQL fino a 256 MiB.
  Il limite di 1 MiB riguarda i corpi JSON, non i file di backup.
  `Authorization: Bearer ...`; il corpo massimo è 1 MiB. Le impostazioni aziendali e la
  configurazione SMTP (senza password in chiaro in lettura) sono disponibili agli endpoint
  autenticati `company-settings` e `smtp-settings`. Credenziali database e dati di licenza
  non sono esposti. La rimozione di una fattura fornitore collegata
  a un DDT è rifiutata. Le date richieste nelle conversioni devono essere nel formato
  `AAAA-MM-GG`; valori mancanti o malformati sono rifiutati come richieste non valide.
  L'API applica un rate limit di 120 richieste/minuto per indirizzo client (ripristino
  database più restrittivo). Backup/restore, SMTP e rebuild magazzino richiedono ruolo
  `ADMIN` (`app.role` in config). `GET /invoices` supporta filtri `from`/`to`/`status` e
  paginazione opzionale `page`/`size` (envelope `{items,page,size,total}`). Le liste
  principali accettano `updated_since` (ISO-8601) per sync incrementale Android. Health
  e `openapi.yaml` sono pubblici; ogni risposta include `X-Request-Id`. I segreti locali
  (password DB/SMTP, token API, password keystore) in `~/.fatturazione/config.properties`
  vengono cifrati con chiave in `~/.fatturazione/secrets.key`. Backup automatico giornaliero
  in `~/.fatturazione/backups` (`backup.auto.enabled`, retention `backup.auto.retain`).
  Schema evoluto anche via migration versionate in `db/migration/`.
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
- **Backup database**: dalla sezione *Database* dell'app desktop si può esportare un backup SQL completo
  oppure ripristinare un file SQL creato dall'app o da MySQL/phpMyAdmin, inclusi i dump con
  direttive `DELIMITER` e oggetti con `DEFINER`. Il ripristino
  sostituisce i dati correnti, crea prima una copia automatica in
  `~/.fatturazione/backups` e tenta di recuperarla se l'importazione non riesce.
  Il ripristino completo richiede un dump SQL compatibile con MySQL/MariaDB; dopo il ripristino
  l'applicazione aggiorna automaticamente le colonne mancanti dello schema quando possono essere
  aggiunte senza inventare valori per dati esistenti. Se manca una colonna obbligatoria senza
  valore predefinito, il ripristino segnala il problema invece di completare con dati incoerenti.
  Non è necessario eseguire `mariadb-upgrade` per aggiornare lo schema applicativo: quel comando
  aggiorna i metadati interni del server MariaDB dopo un aggiornamento del server stesso. I file
  binari di backup di altri database non sono ripristinabili direttamente. In alternativa, la sezione
  *Database* importa senza sostituire i dati clienti, fornitori e prodotti/servizi da CSV, TSV,
  TXT delimitato, Excel (`.xlsx`, `.xls`, `.xlsm`) e JSON. CSV e TSV devono avere una riga di
  intestazione; Excel usa il primo foglio; JSON accetta un oggetto, un array di oggetti o un array
  sotto la chiave dell'entità (`clienti`, `fornitori` o `prodotti`). Le intestazioni possono essere
  in italiano o nei nomi inglesi comuni (ad esempio `ragione sociale`/`name`, `descrizione`/
  `description`, `prezzo`/`price`). Clienti e fornitori richiedono la ragione sociale; prodotti
  richiedono la descrizione. I record identificabili già presenti vengono ignorati, senza
  sovrascrittura. Formati specifici di altri motori, archivi, dati scientifici e GIS richiedono
  convertitori dedicati e non sono importati da questo flusso.
  Per dump InvoiceX con anagrafiche o testate mancanti è disponibile una migrazione parziale
  del solo profilo aziendale, IBAN univoco e aliquote IVA: riempie i campi vuoti, conserva
  quelli già configurati e non crea fornitori segnaposto né importa documenti scollegati.
  Anche la dashboard Android offre queste operazioni sul server desktop connesso;
  richiede API HTTPS attiva e non è disponibile nell'archivio locale Android.
- **Impostazioni**: dati dell'azienda (intestazione fattura), IBAN, IVA predefinita,
  URL del servizio di attivazione.
- **Installazione guidata**: al primo avvio viene richiesta la connessione MySQL; il database
  e le tabelle vengono creati automaticamente.
- **Attivazione licenza**: richiede Internet per l'attivazione online; disponibile modalità
  offline dimostrativa con chiavi `DEMO-XXXX`.

## Requisiti

- **JDK 25** (o superiore)
- **Maven 3.9+**
- **MySQL 8.0+** (o MariaDB 10.6+) in esecuzione e raggiungibile,
  oppure **H2 embedded** (scelta al primo avvio, senza server esterno)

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

Su macOS, se si usa XAMPP, avviare prima **MySQL Database** da XAMPP Manager.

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
| GET | `/health`, `/health/ready` | Liveness / readiness DB (senza Bearer) |
| GET | `/openapi.yaml` | Specifica OpenAPI (senza Bearer) |
| GET | `/credit-notes/{id}` | Dettaglio nota di credito |
| GET, POST | `/clients` | Elenco e creazione clienti |
| GET, PUT, DELETE | `/clients/{id}` | Dettaglio, modifica ed eliminazione cliente |
| GET, POST | `/suppliers`, `/products` | Elenco e creazione fornitori/prodotti |
| GET, PUT, DELETE | `/suppliers/{id}`, `/products/{id}` | Dettaglio, modifica ed eliminazione |
| GET, POST | `/invoices`, `/supplier-invoices` | Elenco e creazione fatture |
| GET, PUT, DELETE | `/invoices/{id}`, `/supplier-invoices/{id}` | Dettaglio, modifica ed eliminazione |
| POST | `/invoices/preview` | Anteprima HTML + errori FatturaPA (`{"html","errors"}`) |
| PATCH | `/invoices/{id}/payment`, `/supplier-invoices/{id}/payment` | Aggiorna il pagamento (`{"paid":true}`) |
| GET | `/invoices/{id}/fatturapa` | XML FatturaPA della fattura |
| PATCH | `/invoices/{id}/fe-status` | Aggiorna stato FE (`{"status":"INVIATA","message":"..."}`) |
| GET, POST | `/commercial-documents`, `/delivery-notes` | Elenco e creazione documenti |
| GET, PUT, DELETE | `/commercial-documents/{id}`, `/delivery-notes/{id}` | Dettaglio, modifica ed eliminazione |
| POST | `/commercial-documents/{id}/convert/{delivery-note\|sales-invoice\|purchase-invoice}` | Conversione ordine |
| GET, POST | `/vat-payments` | Elenco annuale e registrazione versamenti IVA |
| GET, PUT, DELETE | `/vat-payments/{id}` | Dettaglio, modifica ed eliminazione versamento |
| GET | `/vat-report?year=2026&period=MENSILE` | Riepilogo IVA mensile o trimestrale |
| GET | `/dashboard` | Riepilogo operativo |
| GET | `/inventory` | Giacenze magazzino |
| POST | `/inventory/rebuild` | Ricostruisce movimenti da DDT |

Tutte le richieste (tranne health) richiedono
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

### Download pronti e packaging locale

La cartella `web/` ospita la landing page di download e gli installer pubblicati:

| Percorso | Contenuto |
|---|---|
| `web/pacchetto linux/*.run` | Installer interattivo Linux x86_64 (scelta percorso + icona Desktop) |
| `web/pacchetto linux/deb/*.deb` | Pacchetto Debian/Ubuntu |
| `web/pacchetto linux/rpm/*.rpm` | Pacchetto Fedora/RHEL (se `rpmbuild` disponibile) |
| `web/pacchetto windows/*.exe` | Setup Windows (Inno Setup / script PowerShell) |
| `web/pacchetto osx/*.dmg` | Immagine macOS |
| `web/apk android/*.apk` | APK Android |
| `web/assets/app-icon.png` | Icona app (hero HTML e favicon) |

Icone applicazione (desktop e packaging): `src/main/resources/app-icon.png`,
`app-icon-256.png`, `app-icon.ico`, `app-icon.icns` (gradiente Nexsite ciano→blu→viola).

Su Linux, dopo `mvn clean package`:

```bash
bash web/packaging/linux/build-linux-packages.sh
```

Su Windows:

```powershell
powershell -ExecutionPolicy Bypass -File web\packaging\windows\build-windows-exe.ps1
```

Dettagli in `web/packaging/README.md`. In alternativa, la workflow GitHub Actions
**Package desktop installers** produce artifact MSI/DEB/RPM; avviarla da **Actions**
oppure pubblicando un tag `v*`.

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
Il ruolo locale `ADMIN`/`OPERATORE` (Impostazioni) limita accesso a Database/Impostazioni
e all'eliminazione anagrafiche. Con motore H2 i file del database sono in
`~/.fatturazione/data/`.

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
├── service/FatturaService.java     Salvataggio, rate, stati FE
├── service/fe/                     Validazione/export XML FatturaPA
├── service/InvoiceHtml.java   Layout HTML della fattura
├── service/PdfExporter.java  Esportazione PDF (openhtmltopdf)
└── ui/                        Dashboard, Clienti, Fornitori, Prodotti, Fatture,
                               Preventivi/Ordini, DDT,
                               Impostazioni, wizard installazione/attivazione
src/main/resources/schema.sql  Schema MySQL (eseguito automaticamente)
src/main/resources/app-icon.* Icona applicazione (PNG/ICO/ICNS/SVG)
web/                          Landing download + installer + APK
fatture-pmi-android/          Client Android (Compose) dual-mode locale/cloud
```

## App Android

Vedi `fatture-pmi-android/README.md`. In sintesi: modalità locale (Room) o cloud (API HTTPS),
anteprima fattura HTML (WebView; cloud via `POST /invoices/preview`, locale via HTML Kotlin),
natura IVA in editor, convalida FatturaPA essenziale, backup/restore SQL sul server con
conferma step-up, token sessione in EncryptedSharedPreferences.

## Note

- La numerazione delle fatture è progressiva e univoca per anno (vincolo `UNIQUE(numero, anno)`);
  il progressivo viene presentato nel formato `09`, `010`, `011` e prosegue senza troncamenti.
- L'eliminazione di una fattura elimina anche le relative righe (cascade su chiave esterna).
- Target Java 25; MySQL Connector/J 8.4 (linea LTS).
