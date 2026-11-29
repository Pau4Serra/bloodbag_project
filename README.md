# Bloodbag Project — v1.0

App Android per a la lliga solidària del TecnoCampus, amb Kotlin, Jetpack Compose i Firebase. La **v1.0.0** funciona exclusivament amb comptes i dades de Firebase: accés d’estudiants, administració protegida per rol de servidor, reserves, QR personals i classificacions per graus i cursos.

**APK instal·lable:** `output/Bloodbag-Project-v1.0-debug.apk`. Conserva el paquet `cat.tecnocampus.bloodbag` i incrementa el codi de versió a `10`. Instal·la-la com a actualització de l’APK anterior, sense desinstal·lar ni esborrar les dades, per conservar la sessió. És una compilació signada amb la clau local de desenvolupament, no una entrega signada per publicar a Google Play.

## Accés i sessió

- L’app obre directament la pantalla d’accés. No hi ha modes locals alternatius, estudiants ficticis, simulacions ni selectors de rol.
- Registre d’estudiants amb correu `@edu.tecnocampus.cat` o `@tecnocampus.cat`, contrasenya pròpia de Bloodbag i verificació del correu.
- Firebase Authentication conserva la sessió amb el seu SDK i renova els tokens. L’app no desa contrasenyes ni tokens en documents Firestore o preferències pròpies.
- L’alta de nom, grau i curs només s’obre quan el servidor confirma que no existeix el perfil. Una memòria cau buida, una lectura pendent, una desconnexió o un perfil malformat no es tracten com una nova alta.
- La creació consulta perfil i membre en una transacció i rebutja qualsevol substitució de dades prèvies. No reinicia punts, donacions ni afiliacions d’un compte existent.
- Firestore utilitza memòria cau en memòria, no persistent. Després d’un inici en fred sense connexió, es demana recuperar la connexió per consultar el perfil, no tornar a introduir les dades.
- Els errors de perfil ofereixen recàrrega o contacte amb l’organització. Un perfil incomplet no s’esborra ni es recrea automàticament.

## Funcionalitats

- Perfil privat amb nom, correu, grau i curs; sense grups A/B ni dades de salut.
- Classificacions per graus i cursos. Tot l’alumnat d’un mateix grau i curs suma al mateix equip. El cens oficial permet ponderar per grau; per cursos es mostren punts totals.
- Campanyes publicades per l’organització, reserva d’una franja, cancel·lació i una sola reserva activa per compte.
- QR d’identificació d’estudiant i QR personals de donació, amb caducitat i ús únic.
- 100 punts per donació, +50 per primera participació a la lliga i +15 per reserva de la mateixa campanya, autoritzats per l’organització. Consum, punts, rebut i assistència s’actualitzen atòmicament.
- Historial i punts associats al compte, disponibles en altres dispositius.
- Identitat visual TecnoCampus i logo del Banc de Sang i Teixits a la dreta del header.

Les reserves són registres de l’organització del campus: no creen cites al BST ni imposen aforament màxim per franja. L’app no determina aptitud mèdica; aquesta valoració correspon al personal sanitari.

## Firebase i administració

Projecte **`bloodbag-project`**, Firestore Standard a Madrid (`europe-southwest1`). Operador CLI: **`nsarinenav@edu.tecnocampus.cat`**.

Els administradors són usuaris de **Firebase Authentication** amb correu verificat i custom claim **`admin: true`**, no documents d’una col·lecció d’administradors. El compte aprovisionat és `2001pauserra@gmail.com`. Ser operador del projecte amb Firebase CLI no concedeix automàticament aquest rol a l’app.

El panell permet gestionar campanyes, reserves, cens i emissió de codis després de confirmar una donació. No permet modificar saldos directament. L’app no inclou claus privades ni comptes de servei.

- [Operació de Firebase](docs/FIREBASE.md)
- [Esquema de Firestore](docs/DATABASE_SCHEMA.md)
- [Referits, exportacions i desplegament de la v1.1](docs/REFERRALS_AND_EXPORTS.md)
- [Identitat visual i fonts dels logotips](docs/IDENTITAT_VISUAL.md)

## Obrir i compilar

1. Obre el projecte a Android Studio amb JDK 25 i Android SDK 36.1.
2. Desa la configuració real a `app/google-services.json`, amb paquet `cat.tecnocampus.bloodbag`. Aquest fitxer està exclòs de Git.
3. Compila i valida:

```powershell
.\gradlew.bat assembleDebug testIntegrationUnitTest lintDebug
node tools/verify-production-apk.cjs
```

L’APK normal es genera a `app/build/outputs/apk/debug/app-debug.apk` i sempre connecta al projecte del JSON real. `assembleRelease` genera una APK sense signar si no es configura una clau de distribució; no es canvien ni es generen claus de publicació automàticament.

L’auditoria inspecciona els DEX i els recursos de l’APK per comprovar que no s’hi han empaquetat les classes antigues de demostració ni la configuració d’emulador, i que el logo del Banc de Sang hi és present. Rebutja expressament l’APK `integration`.

## Proves automatitzades, fora de l’app distribuïda

La variant **`integration`** és un paquet diferent, `cat.tecnocampus.bloodbag.integration`, amb configuració fictícia versionada a `app/src/integration/` i connexió exclusiva als emuladors de **`demo-bloodbag`**. No reemplaça l’app normal ni accedeix al projecte real. Les variants `debug` i `release` no inclouen aquesta configuració, endpoints d’emulador ni pantalles de prova.

```powershell
npm --prefix backend ci
npm --prefix backend run test:migration
firebase emulators:exec --only firestore --project demo-bloodbag "npm --prefix backend run test:rules"
```

Per a les proves Android, inicia un Android Emulator i executa:

```powershell
npm --prefix functions install
firebase emulators:start --only auth,firestore,functions --project demo-bloodbag
```

En un altre terminal, selecciona explícitament l’emulador, sobretot si tens un mòbil físic connectat:

```powershell
$env:ANDROID_SERIAL="emulator-5554"
.\gradlew.bat connectedIntegrationAndroidTest -Pandroid.injected.device.serial=emulator-5554
```

Les proves cobreixen l’alta real, reserves, codis, privacitat, renovació de token, memòria cau buida sense xarxa, recreació d’Activity, retorn del segon pla, perfil incomplet i protecció de saldos existents. Els tests no esperen una hora per expirar un token: en forcen la renovació explícitament. El paràmetre antic `-PfirebaseEmulators=true` ja no modifica l’APK normal; les proves es fan amb la variant separada.

## Estructura

```text
app/src/main/java/cat/tecnocampus/bloodbag/
  MainActivity.kt              Entrada única a l’app
  ui/ConnectedApp.kt           Sessió, accés, perfil, lliga i campanyes
  ui/AdminPanel.kt             Administració autoritzada
  ui/Design.kt                 Components, tema i logotips
  ui/QrUi.kt                   Lectura i visualització de QR
  domain/Models.kt             Perfil i validació de correu
  domain/ProfileState.kt       Resolució segura de l’estat del perfil
  domain/QrTokens.kt           Formats QR de l’app
  data/FirebaseRepository.kt   Authentication i transaccions Firestore
app/src/debug/, src/release/   Connexió exclusiva al projecte real
app/src/integration/           Configuració exclusiva d’emuladors
app/src/test/, src/androidTest/ Proves automatitzades
firebase/                     Regles i índexs
backend/tests/                Proves de regles i migració
tools/firebase-admin.cjs       Operació administrativa amb OAuth de la CLI
```

Les APK, captures i guions antics de `output/` i `docs/DEMO.md` es conserven com a històric; no formen part de la v1.0. Basat en el Projecte Bloodbag del grup 10. No s’implementen historials clínics, notificacions, referits verificats ni integració amb els sistemes del BST.
