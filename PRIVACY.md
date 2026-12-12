# SwipeMute privacy policy

Last updated: 2026-12-12

SwipeMute has no internet access. The app does not request the `INTERNET` permission, so nothing it reads can leave your phone through the app. It has no accounts, no analytics, no advertising and no crash reporting.

## What the app reads, and why

- **Volume changes and the call state.** SwipeMute watches the volume and the phone's audio mode to tell when you are in an internet call and when you swipe the call volume on your Bluetooth earbuds.
- **The windows of Google Meet and Microsoft Teams, through the accessibility service.** The service receives events from these two apps only. To find the meeting's window it checks which app each open window belongs to. It ignores every window that is not Meet or Teams and keeps nothing from it. On Android 12, Android hands over part of each window's content along with that check; SwipeMute discards it. In the meeting's window it looks for the microphone button and presses it when you swipe, so the meeting shows you as muted. During a call it also receives key events, only to tell the phone's volume keys apart from earbud swipes. Key events are passed on untouched. The accessibility service is optional, and it stays inactive until you agree to a notice in the app.
- **The ongoing notifications of Meet and Teams, through notification access.** SwipeMute reads only the names of the notification's buttons, to find a mute button that also works while the phone is locked, and taps that button when you swipe. It never reads the notification's text. For other apps it only checks which app posted a notification. Notification access is optional.
- **The Bluetooth call audio state.** SwipeMute notes when call audio moves to or from the earbuds.

Without either optional access, SwipeMute uses the system microphone mute, which works in every internet call app.

## What the app stores

- Your settings, such as which switches are on, and where you left the floating bubble.
- Which mutes SwipeMute set itself, so it can lift them after a restart.
- An event log in the app's private storage: times, volume levels, the meeting app's package name, the mute commands and their results. The log never holds audio, call participants, message text or contact names. It is limited to about 1 MB, and older lines are dropped. When you share the log, a copy is written to the app's private cache first.

All of this stays on your phone. Android backup and device-to-device transfer are turned off for the app, so none of it is copied to Google's servers or to a new phone.

## What the app shares

Nothing, unless you ask. The share button on the event log screen hands a copy of the log to the app you choose, for example to send it with a bug report. Only you decide where it goes.

## Permissions

| Permission | Why |
|---|---|
| Foreground service, connected device | Keeps listening for swipes while your earbuds are connected |
| Bluetooth connect | Android requires it for a foreground service that works with Bluetooth devices |
| Notifications | Shows the listening notification and tells you when a mute is still in place in the meeting |
| Modify audio settings | Turns the system microphone mute on and off |
| Display over other apps | Shows the optional floating bubble with the microphone state, and lets a long press on it open the app |
| Vibrate | Confirms a mute or unmute from a swipe, or tells you it could not be done |
| Run at startup | Resumes listening after a restart, if you left it on |
| Wake lock | Wakes the screen for a moment so the meeting's button can be pressed while the phone is locked |

## Contact

Questions and reports: https://github.com/RisorseArtificiali/swipemute/issues

---

# Informativa sulla privacy di SwipeMute

Ultimo aggiornamento: 2026-12-12

SwipeMute non ha accesso a internet: l'app non chiede il permesso `INTERNET`, quindi niente di ciò che legge può uscire dal telefono attraverso l'app. Non ci sono account, statistiche d'uso, pubblicità o segnalazioni automatiche di errori.

## Cosa legge e perché

- **Cambi di volume e stato della chiamata**, per capire quando sei in una chiamata via internet e quando fai uno swipe sul volume di chiamata degli auricolari Bluetooth.
- **Le finestre di Google Meet e Microsoft Teams, tramite il servizio di accessibilità.** Il servizio riceve eventi solo da queste due app. Per trovare la finestra della riunione controlla a quale app appartiene ogni finestra aperta; ignora quelle che non sono Meet o Teams e non ne conserva nulla. Su Android 12, insieme a quel controllo Android consegna anche parte del contenuto di ogni finestra; SwipeMute lo scarta. Nella finestra della riunione cerca il pulsante del microfono e lo preme quando fai lo swipe, così la riunione ti mostra in muto. Durante una chiamata riceve anche i tasti, solo per distinguere i tasti volume del telefono dagli swipe, e li lascia passare senza modificarli. Il servizio è facoltativo e resta inattivo finché non accetti un'informativa nell'app.
- **Le notifiche in corso di Meet e Teams, tramite l'accesso alle notifiche**: legge solo i nomi dei pulsanti della notifica, per trovare un pulsante di muto che funzioni anche a telefono bloccato, e lo tocca quando fai lo swipe. Non legge mai il testo delle notifiche. Per le altre app controlla solo quale app ha pubblicato la notifica. Facoltativo.
- **Lo stato dell'audio di chiamata Bluetooth**, per sapere quando l'audio della chiamata passa agli auricolari o ne esce.

Senza nessuno dei due accessi facoltativi, SwipeMute usa il muto di sistema del microfono, che funziona in ogni app di chiamata via internet.

## Cosa conserva

- Le tue impostazioni e la posizione della bolla.
- Quali muti ha messo SwipeMute, per poterli togliere dopo un riavvio.
- Un registro eventi nella memoria privata dell'app: orari, livelli di volume, nome del pacchetto dell'app di riunione, comandi di muto e loro esito. Mai audio, partecipanti, testi o nomi di contatti. Al massimo circa 1 MB; le righe più vecchie vengono eliminate. Quando condividi il registro, una copia viene scritta prima nella cache privata dell'app.

Tutto resta sul telefono. Il backup di Android e il trasferimento tra dispositivi sono disattivati per l'app.

## Cosa condivide

Niente, a meno che tu non lo chieda: il pulsante di condivisione del registro passa una copia all'app che scegli tu, ad esempio per allegarla a una segnalazione.

## Permessi

| Permesso | Perché |
|---|---|
| Servizio in primo piano, dispositivo connesso | Continua ad ascoltare gli swipe mentre gli auricolari sono connessi |
| Connessione Bluetooth | Android lo richiede per un servizio in primo piano che lavora con dispositivi Bluetooth |
| Notifiche | Mostra la notifica di ascolto e ti avvisa quando un muto è ancora attivo nella riunione |
| Modifica delle impostazioni audio | Attiva e disattiva il muto di sistema del microfono |
| Mostra sopra altre app | Mostra la bolla flottante facoltativa con lo stato del microfono, e permette di aprire l'app con una pressione lunga sulla bolla |
| Vibrazione | Conferma il muto o la riattivazione dopo uno swipe, o ti avvisa che non è stato possibile |
| Avvio all'accensione | Riprende l'ascolto dopo un riavvio, se lo avevi lasciato attivo |
| Wake lock | Accende lo schermo per un attimo, per premere il pulsante della riunione a telefono bloccato |

## Contatti

https://github.com/RisorseArtificiali/swipemute/issues
