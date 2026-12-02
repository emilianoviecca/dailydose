# DailyDose

App Android personale (installazione tramite APK, nessuno store) per gestire piani terapeutici, integratori, peso e prestazioni sportive. Tutti i dati restano sul telefono.

## Funzioni
- **Splash** con logo, versione, "powered by Emiliano & C." e verifica automatica di nuove versioni (release GitHub di questo repository).
- **Piani terapeutici**: data di avvio, scadenza, medico; per ogni medicinale nome, dosaggio, tipo, giorni della settimana, momento della giornata (con orario), stomaco pieno, sveglia.
- **Sveglie**: suonano all'orario impostato con notifica e azioni *Presa* / *Non la prendo*; opzionalmente si possono creare anche nell'app Orologio.
- **Widget** "Prossima dose": mostra il medicinale successivo e permette di segnarlo come preso o saltato.
- **Profilo**: nome, foto, peso (con storico) e peso target.
- **Fitness**: 15 sport con metriche dedicate (es. corsa: distanza, tempo, tempo sul km calcolato automaticamente), grafici degli andamenti per sport e metrica, record personali.
- **Google Health Connect** (Profilo): importa allenamenti e peso da Google Fit, Samsung Health, Strava, smartwatch ecc. In modalità *Manuale* (predefinita) c'è il pulsante "Importa ora"; in *Automatico* i dati arrivano a ogni apertura dell'app. Sola lettura, nessun dato esce dal telefono.
- **Backup**: esportazione/importazione completa in Excel (.xlsx) per il cambio di telefono.

## Rilasciare una nuova versione
1. Aggiorna `appVersionName` in `app/build.gradle.kts` (es. `1.0.1`).
2. (Opzionale) aggiungi le note in `release-notes/v1.0.1.md`.
3. Fai push su `main`: GitHub Actions compila l'APK firmato e crea la release `v1.0.1`.
4. All'avvio l'app trova la nuova release e propone il download.

> Il controllo aggiornamenti usa l'API pubblica di GitHub: funziona senza login solo se il repository è **pubblico**.

## Stack
Kotlin · Jetpack Compose · Material 3 · Room · Glance (widget) · AlarmManager. Nessuna libreria di rete o analytics.
