# Fatture PMI — App Android (client del gestionale)

Applicazione **Android nativa in Kotlin + Jetpack Compose** per consultare e gestire dati
aziendali da smartphone e tablet, con scelta tra archivio locale sul dispositivo e server cloud.

## Funzionalità

- **Archivio**: scelta tra database locale Room e server remoto con autenticazione Bearer/JWT
  (credenziali cloud conservate in DataStore quando si passa al locale); nessuna sincronizzazione automatica
- **Dashboard**: riepilogo operativo come nella panoramica desktop, con fatturato e incassi
  del mese, crediti aperti, IVA incassata, ordini, preventivi e DDT in schede responsive
- **Reportistica**: pagina dedicata con grafico mensile di fatturato/incassato e classifica
  dei primi 10 clienti per fatturato, filtrabile per anno; l'analisi clienti include grafico
  a doppio asse, legenda fissa, ruoli colore e schede espandibili
- **Clienti**: elenco con ricerca, creazione, modifica ed eliminazione
- **Prodotti e servizi**: elenco con ricerca, creazione, modifica ed eliminazione
- **Fatture**: elenco con ricerca, dettaglio con righe, **emissione nuova fattura**
  (selezione cliente, righe da listino o manuali, sconti/IVA, totali calcolati in tempo reale),
  filtri data/ora/stato e ordinamento, stato pagata
- **Acquisti**: creazione e modifica fatture fornitore con più righe,
  stato pagamento/riapertura ed eliminazione
- **Preventivi e ordini**: creazione, modifica ed eliminazione con righe multiple;
  conversione remota in DDT, fattura di vendita o fattura fornitore
- **DDT**: creazione, modifica, duplica, PDF, allegati, genera/collega/scollega fattura,
  note di credito da DDT collegato
- **Preventivi/ordini**: duplica, PDF, export Excel, conversioni locale/remoto
- **IVA**: riepilogo per mese o trimestre e gestione dei versamenti
- **Import**: dump SQL remoto; CSV/TXT/JSON clienti-prodotti in locale
- **Impostazioni**: branding logo/firma, layout PDF, SMTP locale/remoto, licenza,
  profili cloud multipli (URL+token)
- **Sincronizzazione**: confronto avviato dall'utente tra archivio locale e cloud,
  trasferimento bidirezionale delle modifiche e scelta esplicita per conflitti e cancellazioni
- Layout list-detail su tablet (Compact/Medium/Expanded) e form centrati a max-width
- Menu laterale (Navigation Drawer) con logout

L'interfaccia Android usa la stessa palette blu/navy e le card statistiche pastello
della versione desktop, con navigazione adattiva su telefoni e tablet/pad.

## Modalità dati

- **Locale**: crea o riapre `fatture-pmi.db` nell'area privata dell'app. Clienti, prodotti,
  fatture, righe fattura e impostazioni aziendali sono persistiti sul dispositivo; dashboard
  e statistiche disponibili sono calcolate dai dati locali. Il database non viene sincronizzato
  né incluso nei backup automatici Android.
- **Server/cloud**: usa l'API REST descritta sotto. Il login remoto richiede HTTPS; HTTP è
  ammesso solo per host di sviluppo locali (`localhost`, `127.0.0.1`, `::1`, `10.0.2.2`).
- Le due modalità sono archivi distinti. La sincronizzazione è esclusivamente manuale:
  l'utente confronta gli archivi e la singola modifica unilaterale viene proposta per il
  trasferimento. Le modifiche concorrenti e le cancellazioni richiedono la scelta esplicita
  dell'archivio da mantenere. Le credenziali cloud restano disponibili passando all'archivio
  locale; eseguire logout le rimuove.
- Il server assegna la numerazione delle nuove fatture cloud: se differisce da quella locale,
  l'archivio locale viene allineato alla numerazione restituita e l'app mostra un avviso.
- La configurazione SMTP e la relativa password restano sul server e non vengono sincronizzate.
- L'archivio locale include anche fornitori, fatture fornitore, preventivi/ordini, DDT e
  versamenti IVA. I record sono associati tra archivi tramite chiavi aziendali/documentali;
  se le chiavi non sono univoche, la sincronizzazione si interrompe e richiede di distinguere
  i record. I conflitti non vengono risolti automaticamente.

## Requisiti

- Android Studio Hedgehog (2023.1.1) o successivo
- JDK 17 o 21 (la versione Kotlin del progetto non supporta JDK 25)
- Android SDK 34
- Un backend REST raggiungibile in modalità server/cloud (HTTPS obbligatorio fuori dallo sviluppo locale)

## Configurazione del backend

In modalità server/cloud l'app non si connette direttamente a MySQL/MariaDB. Per ottenere la
parità funzionale con la versione desktop, il server deve implementare il contratto REST
riportato sotto. Base URL e token API Bearer vengono configurati al collegamento. Tutti gli endpoint
devono autenticare/autorizzare le richieste e validare gli input prima dell'accesso ai dati;
usare query parametrizzate. Gli endpoint SMTP rifiutano connessioni non cifrate.

| Endpoint | Metodo | Descrizione |
|---|---|---|
| `/api/v1/health` | GET | Verifica connessione; richiede Bearer |
| `/api/v1/clients` | GET/POST | Elenco e creazione clienti |
| `/api/v1/clients/{id}` | GET/PUT/DELETE | Dettaglio, modifica, eliminazione cliente |
| `/api/v1/products` | GET/POST | Elenco e creazione prodotti/servizi |
| `/api/v1/products/{id}` | GET/PUT/DELETE | Dettaglio, modifica, eliminazione prodotto |
| `/api/v1/invoices` | GET/POST | Fatture paginabili con `page` e `limit`; creazione e numerazione lato server |
| `/api/v1/invoices/{id}` | GET/PUT/DELETE | Dettaglio, modifica ed eliminazione fattura |
| `/api/v1/invoices/{id}/payment` | PATCH `{paid: boolean}` | Segna pagata o riapre una fattura |
| `/api/v1/supplier-invoices` | GET/POST | Elenco e registrazione fatture fornitore |
| `/api/v1/dashboard` | GET | Riepilogo operativo della dashboard desktop |
| `/api/v1/dashboard/annual?year=2026` | GET | KPI annuali e statistiche mensili |
| `/api/v1/dashboard/customers?year=2026&month=0&page=1&limit=20&metric=OVERDUE` | GET | Analisi clienti paginata e ruoli della dashboard |
| `/api/v1/commercial-documents` | GET/POST | Preventivi e ordini commerciali |
| `/api/v1/delivery-notes` | GET/POST | DDT di vendita e acquisto |
| `/api/v1/vat-payments` | GET/POST | Versamenti IVA |
| `/api/v1/vat-payments?all=true` | GET | Elenco completo dei versamenti per la sincronizzazione |
| `/api/v1/vat-report` | GET | Riepilogo IVA per anno e periodo |
| `/api/v1/company-settings` | GET/PUT | Impostazioni aziendali |
| `/api/v1/smtp-settings` | PUT | Configurazione SMTP (password mai restituita) |
| `/api/v1/smtp-settings/test` | POST | Test della configurazione SMTP |
| `/api/v1/invoices/{id}/pdf` | GET | Download del PDF fattura |
| `/api/v1/invoices/{id}/email` | POST | Invio fattura all'indirizzo del cliente |
| `/api/v1/delivery-notes/{id}/pdf` | GET | PDF DDT |
| `/api/v1/delivery-notes/{id}/credit-note` | POST | Nota di credito da DDT |
| `/api/v1/delivery-notes/{id}/generate-invoice` | POST | Genera fattura da DDT |
| `/api/v1/delivery-notes/{id}/link-invoice` | POST | Collega fattura a DDT |
| `/api/v1/delivery-notes/{id}/unlink-invoice` | POST | Scollega fattura |
| `/api/v1/delivery-notes/{id}/duplicate` | POST | Duplica DDT |
| `/api/v1/delivery-notes/{id}/attachments` | GET/POST | Allegati DDT |
| `/api/v1/commercial-documents/{id}/pdf` | GET | PDF commerciale |
| `/api/v1/commercial-documents/{id}/duplicate` | POST | Duplica commerciale |
| `/api/v1/commercial-documents/{id}/attachments` | GET/POST | Allegati commerciali |
| `/api/v1/company-settings` | GET/PUT | Include logo/firma e layout PDF |

L'accesso agli endpoint è protetto da token Bearer; PDF/email, NC, allegati e
configurazione aziendale/SMTP sono disponibili tramite il backend aggiornato.
La sincronizzazione richiede inoltre `all=true` per ottenere l'intero registro
dei versamenti IVA.

Autenticazione: header `Authorization: Bearer <token>`.

Tutte le rotte richiedono un token Bearer API (almeno 32 caratteri), configurato nelle
impostazioni del gestionale desktop e inserito nell'app. Il server deve applicare le
autorizzazioni utente, validare gli input, ricalcolare i totali, imporre l'unicità
`(anno, numero)` e custodire le credenziali SMTP. La password SMTP va accettata solo
su HTTPS, mai restituita o scritta nei log. In aggiornamento SMTP, una password vuota
deve lasciare invariata quella già custodita dal server.

## Build dell'APK

Il repository include il Gradle Wrapper. Dopo Gradle Sync, scegliere **Build > Build App
Bundle(s)/APK(s) > Build APK(s)**. Da terminale, dalla cartella `fatture-pmi-android`:

```bash
./gradlew testDebugUnitTest assembleDebug
./gradlew assembleRelease    # APK release (firmare per distribuzione)
```

Per firmare e pubblicare: *Build > Generate Signed App Bundle/APK* con un keystore.

## Struttura

```
app/src/main/java/com/pmi/fatture/
├── MainActivity.kt            Entry point Compose + Navigation
├── FattureApp.kt              Application (SessionManager + Repository)
├── data/
│   ├── model/Models.kt        DTO (cliente, prodotto, fattura, acquisti, stats)
│   ├── local/LocalDatabase.kt Database Room e DAO locali
│   ├── api/ApiService.kt      Contratto REST del backend desktop
│   ├── api/ApiClient.kt       Retrofit + OkHttp + header auth
│   ├── SessionManager.kt      Modalità dati, token e URL backend (DataStore)
│   └── Repository.kt          Accesso ai dati locali e remoti
└── ui/
    ├── login/                 Login
    ├── dashboard/             Dashboard
    ├── clienti/               Lista + editor
    ├── prodotti/              Listino
    ├── fatture/               Lista, dettaglio, EMISSIONE
    ├── acquisti/              Documenti fornitore
    ├── registri/              Preventivi, ordini, DDT e registri IVA
    ├── common/                Componenti condivisi
    └── theme/                 Tema Material 3
```

## Note

- La numerazione fattura è calcolata dal server in modalità cloud e localmente in modalità
  database; è mostrata come `09`, `010`, `011`.
- Le API remote condividono il database aziendale tramite il server desktop HTTPS; l'app Android
  non si connette direttamente a MySQL/MariaDB.
- Formati data scambiati: ISO `aaaa-mm-gg` (JSON), mostrati così com'è nelle liste;
  aggiungere formattazione locale se necessario.
- Dashboard, CRUD, filtri, PDF/stampa, email e impostazioni cloud richiedono gli endpoint server
  descritti sopra per lavorare sui dati condivisi.
