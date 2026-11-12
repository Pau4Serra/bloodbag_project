# Validació — Bloodbag Project v0.4

12 de novembre de 2026.

## Resultat

Entorn local de demostració amb vuit estudiants, sis graus, cens fictici, campanyes relatives a la data de reinici, reserves, emissió de QR, historial i classificacions per graus/classes. Els rols simulats comparteixen el mateix món persistent al dispositiu. Es pot reiniciar des de l'app.

Panell natiu d'administració real amb permisos de Firebase: campanyes, reserves, cens, identificació d'estudiants i emissió de QR personals. El compte `2001pauserra@gmail.com` està creat amb custom claim `admin: true`; l'operador d'aprovisionament i desplegament és `pserrac@edu.tecnocampus.cat`. El titular ha de definir la contrasenya i verificar el correu amb el fitxer privat d'activació. No s'ha enviat correu automàtic.

Les regles d'administració estan desplegades a `bloodbag-project`. Auditoria remota: Authentication habilitat, Firestore Standard a Madrid amb quota gratuïta, regles remotes coincidents amb les locals i lectura anònima denegada. No s'han carregat estudiants, campanyes o donacions fictícies al projecte real.

## Comprovacions

- Compilació final `assembleDebug` correcta; versió 0.4.0, versionCode 4 i `FIREBASE_EMULATORS=false`.
- 14 proves unitàries superades: lògica existent, recorregut de demo, imports, caducitat, destinatari, duplicats, separació dels QR per entorn i codificació/descodificació real de QR.
- 15 proves de Firestore Rules superades en un projecte local: privacitat, rols, Gmail sense rol, verificació de correu, publicació, cens, emissió limitada de codis i consum atòmic protegit.
- 2 proves natives completes superades en un emulador Android 11/API 30 separat. Una cobreix la demo, obertura real de la càmera, emissió i validació de 165 punts, persistència, classificacions i reinici. L'altra cobreix registre/verificació/perfil/reserva de l'estudiant, rebuig de duplicats, entrada d'un administrador amb rol, creació/publicació d'una campanya, emissió de QR de 100 punts i validació des del compte destinatari fins a un total de 265 punts.
- Els QR visibles de les captures de demo i Firebase s'han descodificat amb ZXing, comprovant que són llegibles després del renderitzat.
- Lint: 0 errors i 11 advertiments. `git diff --check`: sense errors.

Total: **31 proves automatitzades superades**. Totes les proves de serveis fan servir exclusivament `demo-bloodbag` als emuladors locals. L'emulador obert per l'usuari a Android Studio no s'ha alterat.

## APK

`output/Bloodbag-Project-v0.4-debug.apk`.

SHA-256:

```text
BA7C44CED45ED798A604B93449C143F9CC4C0BAF35341798408BFB59049407CB
```

Captures revisades a `output/demo-v0.4/`. El guió és a `docs/DEMO.md`. Els canvis encara no s'han publicat a GitHub.

## Límits comprovats

La demo local és pròpia de cada dispositiu; per compartir dades entre mòbils cal el mode Firebase. No s'ha provat una lectura òptica amb dos mòbils físics: s'ha comprovat l'obertura nativa de la càmera i la descodificació dels QR generats i renderitzats. L'app no gestiona aforament màxim per franja ni crea cites als sistemes del BST.
