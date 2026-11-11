---
schema: clarification/v1
generated_at: "2026-10-20T07:38:51Z"
scope:
  - frontend
  - backend
  - generic
clarity_score: 0.89
rounds: 1
gaps:
  - id: auth.framework
    resolution: default
    default_used: "preserve existing auth mechanism; detect from codebase"
    note: "JWT è confermato per il server remoto; l'autenticazione locale non è stata specificata."
blocking_gaps: []
---

# Scenario Clarification

## Frontend

- **Target framework**: Android nativo con Kotlin 1.9.24 e Jetpack Compose.
- **Component library**: Jetpack Compose Material 3.
- **Screenshots**: usare l'app desktop esistente come riferimento visivo, senza allegati.
- **Design system**: mantenere palette, gerarchia e struttura desktop, adattando controlli, spaziature e navigazione ai form factor Android.
- **Accessibility**: linee guida Android e WCAG 2.1 AA.
- **Android targets**: Android 7.0/API 24 e successivi; mantenere target SDK 34.
- **Responsive strategy**: mobile-first; stessa gerarchia funzionale con navigazione e layout adattati a telefoni e tablet.
- **Locales**: italiano (it-IT).
- **State management**: mantenere ViewModel e Repository esistenti, estendendoli per le modalità dati.
- **Navigation**: Navigation Compose con drawer adattivo.

## Backend

- **Target framework**: mantenere e completare l'API REST Java esistente per le funzionalità necessarie alla parità Android.
- **API contract preservation**: preservare endpoint e payload esistenti; aggiungere gli endpoint necessari in modo compatibile.
- **Data access protection**: definire esplicitamente gli endpoint per le risorse e le operazioni supportate. Proteggere le API remote con autenticazione e autorizzazione; validare e normalizzare gli input ai confini dell'API prima di elaborare le richieste o accedere ai dati. L'accesso al database deve usare query parametrizzate e non concatenare input nelle query.
- **Data strategy**: offrire modalità selezionabili per database locale e server/cloud. La sincronizzazione è bidirezionale ma solo manuale, avviata dall'utente. Se lo stesso record è stato modificato in entrambi gli archivi, non sovrascrivere i dati: segnalare il conflitto e chiedere all'utente come risolverlo.
- **Authentication**: mantenere Bearer/JWT per il server remoto. La protezione della modalità locale resta da definire.
- **SLA**: nessuna regressione rispetto alla baseline di produzione corrente.

## Generic

- **Success definition**: allineare Android al desktop per funzionalità, struttura e UI, con layout responsive e possibilità di scegliere dati locali o connessione remota server/cloud.
- **Out of scope**: nessuna esclusione indicata.
- **Existing test posture**: tutti i test esistenti devono continuare a passare.
- **Additional constraints**: nessun vincolo aggiuntivo oltre alle decisioni registrate in questa specifica.

## Gaps & Defaults Applied

- **auth.framework** — risolto tramite default: mantenere il meccanismo di autenticazione remoto esistente; la protezione della modalità locale resta da definire.

## Downstream Usage Notes

- Mantenere Kotlin, Jetpack Compose Material 3, ViewModel/Repository e Navigation Compose.
- Usare il desktop come riferimento per palette, gerarchia e struttura; preservare i comportamenti esistenti e adattare l'esperienza a touch, telefoni e tablet.
- Preservare il contratto API REST esistente e aggiungere estensioni compatibili.
- Fornire una scelta esplicita tra archivio locale e server/cloud; la sincronizzazione è bidirezionale e parte solo su azione dell'utente. Rilevare i conflitti senza sovrascrivere e chiedere una decisione per ciascuno.
- Definire gli endpoint remoti in modo esplicito per risorsa e operazione; autenticare e autorizzare le richieste, validare gli input e accedere al database tramite query parametrizzate.
- L'autenticazione della modalità locale resta da definire; mantenere Bearer/JWT per il server remoto.
