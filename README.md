# Bloodbag Project

App Android per a la lliga solidària del TecnoCampus. Kotlin, Jetpack Compose i Firebase. La **v0.4** afegeix una demostració completa amb estudiants i organització, panell d’administració real protegit per rol de servidor i QR personals. Conserva la identitat corporativa del TecnoCampus i els comptes amb dades compartides.

**Presentació:** consulta el [guió de la demo](docs/DEMO.md). APK actualitzada per graus i cursos: `output/Bloodbag-Project-v0.4-cursos-debug.apk`.

## Obrir a Android Studio

1. Obre la carpeta que conté `settings.gradle.kts` amb **File → Open**.
2. Desa la configuració Android de Firebase a **`app/google-services.json`**. El paquet ha de ser `cat.tecnocampus.bloodbag`. El fitxer és local i està exclòs de Git.
3. Sincronitza Gradle. Fes servir el JDK d’Android Studio; el projecte configura el daemon amb JDK 25 i genera bytecode Java 17.
4. Instal·la l’SDK **Android 36.1** i **Build Tools 36.0.0** si l’IDE ho demana.
5. Executa el mòdul `app` en un mòbil o emulador amb Android 8.0 / API 26 o superior.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

La compilació normal connecta amb el projecte del JSON. L’APK es genera a `app/build/outputs/apk/debug/app-debug.apk`.

## Compte real

Prem **Entra amb el teu compte**. Dins de la demo: **Demo → Entra amb el teu compte real**.

- Registre amb una contrasenya pròpia de Bloodbag i un correu `@edu.tecnocampus.cat` o `@tecnocampus.cat`.
- Verificació del correu obligatòria abans d’accedir a Firestore. La contrasenya de Bloodbag és independent de la del correu universitari.
- Perfil privat amb nom, correu, grau i curs, sense grups A/B. La creació del perfil i de la pertinença a la lliga és atòmica, amb zero punts inicials.
- Classificacions compartides per graus i cursos: tot l’alumnat d’un mateix grau i curs suma al mateix equip. El càlcul ponderat per grau necessita el cens oficial; fins que hi sigui, s’indica **Cens pendent** i es mostren els totals. Per cursos es mostren els punts totals.
- Campanyes publicades per l’organització, reserva d’una franja, cancel·lació i una única reserva activa per compte.
- Codis personals d’un sol ús. Els punts els autoritza l’organització, no el mòbil. La validació actualitza codi, saldo, historial i assistència atòmicament.
- Perfil i historial conservats al compte en tornar a iniciar sessió o canviar de dispositiu.

Les reserves són registres de l’organització del campus. No creen cites als sistemes del BST. Aquesta entrega no implementa aforament màxim per franja.

La lliga comparteix identificadors d’equip i comptadors. Els noms, correus i historials només són accessibles pel propietari i pels administradors autoritzats. El mode connectat no demana ni importa el grup sanguini de la demo.

## Demostració local

**Explora la demostració** obre un món local amb vuit estudiants, sis graus, cens fictici, campanyes amb dates relatives i un esborrany. Els dos rols comparteixen les mateixes reserves, donacions i classificacions dins del dispositiu.

- Botó **Admin / Estudiant** per alternar rols simulats.
- Panell amb resum, campanyes, reserves, cens i emissió de QR personals.
- 100 punts per donació, +50 per primera donació a la lliga i +15 per reserva de la mateixa campanya.
- QR d’identificació de l’estudiant i QR de donació amb destinatari, caducitat i ús únic.
- **Simula la lectura com a estudiant** permet presentar el recorregut amb un sol mòbil.
- **Demo** permet canviar d’estudiant i reiniciar el món fictici. Les dades persisteixen en tancar i tornar a obrir l’app.

La simulació local no requereix compte ni connexió. No envia dades a Firebase i no concedeix permisos al projecte real. El codi fix `DEMO-2026` de la v0.1 ja no és el recorregut de demostració: ara els codis els emet el panell Admin. No es demanen dades de salut.

## Firebase i administració

Projecte: **`bloodbag-project`**. Operador indicat per l’equip: **`nsarinenav@edu.tecnocampus.cat`**. Authentication amb correu/contrasenya i Firestore Standard a Madrid (`europe-southwest1`).

La configuració d’Authentication és a `firebase.json`; les regles i els índexs són a `firebase/`. Per desplegar, preparar campanyes i emetre codis, consulta **[la guia de Firebase](docs/FIREBASE.md)**. L’**[esquema de la base de dades](docs/DATABASE_SCHEMA.md)** detalla les col·leccions, els camps, les relacions i les restriccions.

El compte **2001pauserra@gmail.com** té el rol `admin` assignat al servidor. Després d’activar-lo i verificar el correu, l’app mostra el panell d’administració automàticament. La interfície no concedeix permisos a partir del correu. L’alta d’estudiants continua limitada als dominis institucionals.

Els administradors poden crear/editar/publicar campanyes, consultar estudiants i reserves, modificar el cens i emetre QR després de confirmar la donació. Els punts es registren quan l’estudiant valida el QR; el panell no modifica saldos directament.

No cal posar claus privades ni comptes de servei a l’app. Els scripts administratius reutilitzen la sessió OAuth de Firebase CLI amb el compte indicat.

## Proves locals

Les proves de regles i d’integració utilitzen exclusivament el projecte local **`demo-bloodbag`**. No creen estudiants, reserves ni donacions fictícies al projecte real.

```powershell
npm --prefix backend ci
firebase emulators:exec --only firestore --project demo-bloodbag "npm --prefix backend run test:rules"
```

Per a la prova nativa, inicia un Android Emulator i, en un altre terminal, els dos emuladors Firebase:

```powershell
firebase emulators:start --only auth,firestore --project demo-bloodbag
.\gradlew.bat connectedDebugAndroidTest -PfirebaseEmulators=true
```

`-PfirebaseEmulators=true` crea una instància separada amb projecte `demo-bloodbag`, clau fictícia i servidors `10.0.2.2:9099` / `10.0.2.2:8080`. No distribueixis aquesta compilació com a connexió al projecte real. La compilació normal no porta aquest paràmetre.

## Estructura

```text
app/src/main/java/cat/tecnocampus/bloodbag/
  MainActivity.kt              Demo i entrada al mode connectat
  ui/Design.kt                 Components i identitat visual
  ui/ConnectedApp.kt           Accés, verificació, perfil i pantalles connectades
  domain/Models.kt             Regles i dades de demostració
  ui/DemoApp.kt               Recorregut complet de presentació
  ui/AdminPanel.kt            Administració compartida per demo i comptes autoritzats
  ui/QrUi.kt                  Càmera i visualització dels QR
  domain/DemoEngine.kt        Regles de la simulació
  domain/QrTokens.kt          Formats QR separats per entorn
  data/DemoRepository.kt      Món fictici persistent, sense connexió
  data/FirebaseRepository.kt   Authentication, listeners i transaccions Firestore
app/src/test/                 Proves de la lògica local
app/src/androidTest/          Prova nativa contra emuladors Firebase
firebase/                     Regles, índexs i plantilla de campanya
backend/tests/                Proves de regles d’accés i d’integritat
tools/firebase-admin.cjs      Administració amb Firebase CLI
docs/FIREBASE.md              Model de dades i operació
```

Versions principals: AGP 9.2.1, Gradle 9.4.1, Kotlin/Compose Compiler 2.4.21, Compose BOM 2026.02.01, Google Services 4.5.0 i Firebase BoM 35.1.0. Firebase Auth 25 conté metadades Kotlin 2.4 i requereix aquest compilador actualitzat. S’utilitzen els mòduls principals de Firebase, sense les antigues dependències `-ktx`.

## Referències de producte

Basat en P101, P102 i P104 del Projecte Bloodbag del grup 10. Nom escollit per l’equip: **Bloodbag Project**. Identitat visual basada en la guia d’estil aportada i els [recursos oficials del TecnoCampus](https://www.tecnocampus.cat/universitat/imatge-corporativa-tecnocampus). La implementació, les fonts dels recursos i les decisions de contrast es documenten a [IDENTITAT_VISUAL.md](docs/IDENTITAT_VISUAL.md).

L’app no determina si una persona és apta per donar; aquesta valoració correspon al personal del Banc de Sang i Teixits. La integració amb historials clínics, notificacions, referits verificats i sistemes del BST queda fora d’aquesta entrega.
