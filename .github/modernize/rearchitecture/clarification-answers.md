---
schema: clarification-answers/v1
status: submitted
generated_at: "2026-10-20T07:38:28.533Z"
scope: [frontend, backend, generic]
questions_file: clarification-questions.json
---

# Rearchitecture Clarification Answers

## 🖥️ Frontend

- **F1** Confermi di mantenere l'app nativa Android esistente in Kotlin 1.9.24 e Jetpack Compose, invece di una soluzione multipiattaforma?
  - answer: Android nativo: Kotlin 1.9.24 + Jetpack Compose (esistente)
  - source: user
- **F2** Quale libreria di componenti Android deve guidare l'allineamento visivo?
  - answer: Jetpack Compose Material 3 (già usata)
  - source: user
- **F3** Per riprodurre con precisione layout e schermate desktop, quali riferimenti visivi fornisci? Puoi indicare percorsi/URL di screenshot o scegliere di usare l'app desktop esistente come riferimento da acquisire.
  - answer: Usare l'app desktop esistente come riferimento visivo, senza allegati
  - source: user
- **F4** Confermi di mantenere palette, gerarchia delle schermate e struttura del desktop, adattando spaziature, controlli e navigazione all'uso touch e agli schermi mobili?
  - answer: Allinearsi a desktop e adattare ai form factor Android
  - source: user
- **F5** Quale livello di accessibilità vuoi richiedere per l'interfaccia Android?
  - answer: Linee guida Android e WCAG 2.1 AA (consigliato)
  - source: user
- **F6** Confermi la compatibilità con Android 7.0/API 24 e successivi, mantenendo target SDK 34 come nell'app attuale?
  - answer: Android 7.0/API 24+; target SDK 34 (configurazione attuale)
  - source: user
- **F7** Quale strategia responsive vuoi per conservare la struttura desktop rendendola pratica su telefoni e tablet?
  - answer: Mobile-first: stessa gerarchia funzionale, navigazione e layout adattati a telefono e tablet
  - source: user
- **F8** Quali lingue devono essere supportate nella versione Android?
  - answer: Italiano (it-IT), come l'app attuale
  - source: user
- **F9** Confermi di mantenere l'architettura Android esistente basata su ViewModel e Repository, estendendola per il database locale e il backend?
  - answer: Mantenere ViewModel + Repository esistenti
  - source: user
- **F10** Confermi di mantenere Navigation Compose e adattare il menu laterale alla navigazione mobile?
  - answer: Navigation Compose con drawer adattivo
  - source: user

## ⚙️ Backend

- **B1** Per la modalità remota, quale backend deve servire l'app Android?
  - answer: Mantenere l'API REST Java 25 esistente; verificare e completare gli endpoint necessari alla parità funzionale
  - source: user
- **B2** Come devono essere gestite le API REST già documentate e usate dall'app Android?
  - answer: Preservare il contratto attuale e aggiungere in modo compatibile gli endpoint necessari alla parità
  - source: user
- **B3** Quale comportamento dei dati vuoi tra database locale e server/cloud? Scegli anche se è richiesta sincronizzazione tra i due archivi.
  - answer: La richiesta indica entrambe le possibilità: DB locale oppure connessione server/cloud. Confermare se le modalità sono alternative senza sync o se serve sincronizzazione offline/online.
  - source: user
- **B4** Confermi l'autenticazione Bearer/JWT già prevista per il server remoto? Come deve comportarsi la modalità locale?
  - answer: Bearer/JWT per il server; comportamento della modalità locale da confermare
  - source: user
- **B5** Quali obiettivi di prestazioni e disponibilità richiedi per la modalità server/cloud?
  - answer: match current production baseline; no regression
  - source: user

## 📋 General

- **G1** Come definire il completamento dell'allineamento Android-desktop?
  - answer: Allineare Android alla versione desktop per funzioni, struttura e UI, con responsive mobile e scelta tra DB locale e connessione remota server/cloud
  - source: user
- **G2** Ci sono parti del gestionale o funzionalità desktop che devono restare fuori da questo allineamento Android?
  - answer: no
  - source: user
- **G3** Quale politica applicare ai test attualmente presenti durante l'allineamento?
  - answer: must pass
  - source: user
- **G5** Aggiungi eventuali vincoli non coperti dalle domande precedenti (dipendenze, scadenze, policy o esclusioni).
  - answer: None beyond the decisions listed in this specification.
  - source: user
