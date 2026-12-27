# FotoLuce (prima PeppeRaw)
Sviluppo di foto RAW per Android. © 2026 Giuseppe Madonia

- `app/src/main/cpp/motore.*`: il motore, C++ portabile (Android, Mac, Windows)
- `app/src/main/cpp/libraw`: LibRaw 0.22.3 (LGPL 2.1 / CDDL), lettura dei RAW
- `app/src/main/java`: l'app
- ramo `lavoro`: prove automatiche; ramo `main`: compila e pubblica tra le Releases
- ramo `modelli`: `persona.onnx`, il modello che riconosce la persona. La compilazione lo copia in `app/src/main/assets` (per compilare a mano: `git show origin/modelli:persona.onnx > app/src/main/assets/persona.onnx`)
- `app/src/main/cpp/ia.cpp`: riconoscimento; `persona.inc`: ritocco e Fluidifica; `sfondo.inc`: scontorno, maschere, sfondi e luci
- `profili.inc`, `profili_dati.inc`: profili colore (Nikon Standard ricavato dai JPEG della D750)
- `ScattoActivity.java`: fotocamera; `Libreria.java`, `Zip.java`: foto del telefono, importazione e ZIP
- `Cataloghi.java`, `CataloghiUI.java`, `Blocco.java`, `PinSchermo.java`, `Avvisi.java`, `Fuori.java`: cataloghi, album, riservati, PIN, avvisi Telegram e invio delle foto riservate; `Passaggio.java`, `Busta.java`, `Rullino.java`: catalogo delle foto del telefono, catalogo in un file, password e pezzi; `Anteprime.java` e `cpp/anteprima.inc`: anteprime di lavoro
- `Coppia.java`, `CoppiaActivity.java`: due dispositivi insieme (Bluetooth RFCOMM e rete locale, ECDH con codice di conferma, AES-GCM); `cpp/finitura.inc`: i passaggi della pagina Finitura
- `strumenti/murale.py`: disegna `assets/murale.webp`
- `docs/index.html`: la pagina per scegliere le foto, pubblicata con GitHub Pages e dentro l'app; `Scelte.java`, `SceltaUI.java`: preparazione del file, link con Drive e cuori ricevuti
