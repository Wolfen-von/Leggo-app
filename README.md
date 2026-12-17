# Leggo per Android

Lettore immersivo per imparare le lingue: libri EPUB e TXT, traduzione al tocco con dizionario
offline, parole colorate, ripasso a ripetizione dilazionata, sintesi vocale, audiolibri e un widget
per la schermata Home con la copertina del libro che stai leggendo.

App Android nativa costruita con Capacitor 8 (Android 7.0 o successivo).

## Privacy: 100% offline

- L'app **non ha il permesso INTERNET**: Android stesso le impedisce di usare la rete.
- Il codice non contiene nessuna chiamata di rete (la GitHub Action controlla anche questo a ogni build)
  e una Content-Security-Policy blocca ogni richiesta verso l'esterno.
- Niente account, statistiche, pubblicità né IA online. Traduzioni e grammatica vengono dal dizionario
  incluso nell'app (`www/dict/`).
- Il backup automatico di Android è disattivato (`allowBackup="false"`): i dati non vanno a Google Drive.
  Per spostarli su un altro telefono usa **Libreria › Esporta backup**.
- La voce usa solo le **voci installate sul telefono** (quelle che richiedono un server vengono ignorate).
  Dopo aver scaricato i dati vocali italiani dalle impostazioni di Android, funziona senza internet.
- Non c'è nessun link verso siti esterni.

## Ottenere l'APK con GitHub

1. Crea un repository **privato** su GitHub (la chiave di firma è nel repository).
2. Carica questa cartella:
   ```bash
   cd leggo-android
   git init -b main
   git add .
   git commit -m "Leggo 1.1"
   git remote add origin git@github.com:TUO-UTENTE/leggo.git
   git push -u origin main
   ```
3. Su GitHub apri **Actions**: il flusso "Compila APK" parte da solo e dura circa 5 minuti.
4. Alla fine apri **Releases** dal telefono e scarica `Leggo-1.1.N.apk`.
5. Apri il file e consenti l'installazione da questa fonte.

## Aggiornare senza perdere i dati

Ogni `git push` su `main` crea una versione nuova che si installa **sopra** la precedente e
mantiene libri, parole, ripassi e posizione di lettura. Funziona finché si rispettano queste regole:

1. **Non cambiare mai la chiave** `android/app/leggo.keystore` (né alias e password in `android/app/build.gradle`).
   Con un'altra chiave Android rifiuta l'aggiornamento e serve disinstallare, perdendo tutto.
   **Tieni una copia del file `leggo.keystore` in un posto sicuro.**
2. **Non cambiare l'id** `app.leggo.reader`.
3. **Non cambiare** `server.androidScheme` in `capacitor.config.json` (resta `https`): cambierebbe
   l'origine del WebView e i dati salvati diventerebbero invisibili.
4. Il numero di versione (`versionCode`) cresce da solo a ogni build di GitHub (101, 102, …).
   Le build fatte da Android Studio hanno 100, quindi una build di GitHub è sempre un aggiornamento.
5. Se modifichi la struttura dei dati, aggiungi una migrazione in `migrateWord` / `loadWords`
   (in `www/index.html`) e, se serve, alza la versione di IndexedDB in `idb.open` senza cancellare gli store esistenti.
6. **Disinstallare l'app cancella i dati.** Prima di farlo, o prima di cambiare telefono, esporta un backup.

Consiglio: ogni tanto usa **Libreria › Esporta backup** e salva il file fuori dal telefono.

## Compilare in locale

Servono Node 22, JDK 21 e l'SDK Android (con Android Studio, oppure `sdkmanager`).

```bash
npm ci
npx cap sync android
cd android
./gradlew assembleRelease
# APK: android/app/build/outputs/apk/release/app-release.apk
adb install -r app/build/outputs/apk/release/app-release.apk
```

Oppure `npx cap open android` per aprire il progetto in Android Studio e premere Run.
Dopo ogni modifica a `www/index.html` esegui di nuovo `npx cap sync android`.

Il progetto usa Gradle 9.8 e Android Gradle Plugin 9.4.1 con due opzioni di compatibilità in
`android/gradle.properties` (`android.newDsl=false`, `android.builtInKotlin=false`), perché i plugin
Capacitor usano ancora il DSL classico.

## Colori e dizionario

- **Rossa**: parola nuova, che non hai ancora segnato. **Gialla**: «Non la so», è nel ripasso.
  **Lilla**: ti dà problemi (la scegli tu, oppure succede da sola dopo 2 errori di fila o 3 in totale nel ripasso).
  **Bianca**: la sai (la scegli tu, oppure succede da sola quando il ripasso arriva a 21 giorni), oppure l'hai ignorata.
- Tutte le parole stanno nel **Dizionario** (scheda in alto), salvate in IndexedDB sul telefono.
- **Avvio rapido** nel Dizionario: segna come conosciute (bianche) le 250–5.000 parole italiane più frequenti.
- Alla fine di ogni capitolo un pulsante segna come conosciute tutte le parole rosse rimaste.

## Stile Hyprland

L'interfaccia segue la «Guía de estilo Hyprland»: finestre in mosaico con angoli vivi su un fondo grigio
scuro (`#1B1B1F`, finestre `#2A2A2F`), bordo di 2 px rosa → lilla (`#F5C2E7` → `#CBA6F7`) sulla finestra
attiva e grigio (`#6A6878`) sulle altre, carattere JetBrains Mono e una barra in alto tipo waybar
(`1 leggi`, `2 libri`, `3 dizionario`, `4 ripasso`). La palette è fissa e scura. Il testo dei libri
può essere in JetBrains Mono (predefinito) o in Literata: pulsante **Aa** o Libreria › Impostazioni.

## Widget «In lettura»

Tieni premuto sulla schermata Home › Widget › Leggo › **In lettura**. Mostra la copertina del libro aperto,
il titolo, l'autore e la percentuale letta; toccandolo si apre l'app. Da 3×2 in su c'è tutto,
a 2×2 solo la copertina e la barra. Si aggiorna da solo quando leggi (nessun timer, nessuna connessione).

- La copertina viene dall'EPUB al momento dell'importazione. Per i libri importati con la versione 1.1,
  importa di nuovo lo stesso EPUB: l'app riconosce il libro, aggiunge la copertina e tiene la posizione.
- I libri senza copertina (TXT, testi incollati) ne ricevono una disegnata nello stile Hyprland.
- Codice: `LeggoWidget.java` (il widget), `LeggoWidgetPlugin.java` (riceve i dati dall'app web),
  layout `res/layout/leggo_widget*.xml`.

## Dizionario offline

`www/dict/` contiene un dizionario italiano → spagnolo/inglese: circa 296.000 forme flesse con forma base
e grammatica (tempo, persona, genere, numero), preposizioni articolate e pronomi attaccati ai verbi.
È generato da Apertium (GPL, vedi `www/dict/COPYING-apertium.txt`) e FrequencyWords (MIT) con gli script in `tools/dict/`.

## Struttura

- `www/index.html`: tutta l'app (HTML, CSS, JavaScript), font e JSZip in locale
- `capacitor.config.json`: id `app.leggo.reader`, schema `https` (non cambiare), barre di sistema scure
- `android/`: progetto Android generato da Capacitor, con icona, splash, firma e il widget «In lettura»
- `.github/workflows/android.yml`: compilazione automatica e pubblicazione dell'APK
