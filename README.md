<div align="center">

# BLOODBAG

### La lliga solidària del TecnoCampus

**El teu gest fa equip.**

Aplicació Android per apropar les campanyes de donació de sang a la comunitat universitària.

**Kotlin · Jetpack Compose · Firebase · Android 8.0 o superior**

[Context](#context-del-projecte) · [Equip](#equip) · [Funcionalitats](#funcionalitats) · [Instal·lació](#instal·lació-i-compilació) · [Documentació](#documentació)

</div>

## Context del projecte

Bloodbag és un projecte acadèmic desenvolupat al **TecnoCampus** dins de l’assignatura **Comunicació Corporativa i Màrqueting en Internet**. Parteix del repte del **Banc de Sang i Teixits** d’apropar la donació de sang als joves i contribuir al relleu generacional dels donants.

La proposta combina comunicació digital i gamificació: una lliga solidària entre graus i cursos que transforma la participació individual en un objectiu compartit. L’aplicació facilita la consulta de campanyes, la reserva de franges, la validació de donacions i la difusió entre companys. L’objectiu és reduir les barreres per participar-hi i reforçar el sentiment de pertinença a la comunitat universitària.

## Equip

**Grup 10 · TecnoCampus**

| Integrants |
| --- |
| Gerard Navarro |
| Marzia Raposo |
| Noel Sariñena |
| Pau Serra |

## Una mirada a l’aplicació

<p align="center">
  <img src="docs/images/inici.png" width="200" alt="Pantalla d’inici de Bloodbag amb l’accés a les campanyes">
  &nbsp;&nbsp;
  <img src="docs/images/lliga.png" width="200" alt="Classificació solidària per graus del TecnoCampus">
  &nbsp;&nbsp;
  <img src="docs/images/perfil.png" width="200" alt="Perfil d’estudiant amb correu verificat i punts solidaris">
</p>

<p align="center"><em>Inici, lliga i perfil. Captures del prototipus amb dades preparades per a la presentació.</em></p>

## Funcionalitats

### Per a l’alumnat

- **Accés institucional:** registre amb correu `@edu.tecnocampus.cat` o `@tecnocampus.cat`, contrasenya pròpia de Bloodbag i verificació del correu.
- **Perfil personal:** nom, grau, curs, punts acumulats i historial de donacions comptabilitzades.
- **Campanyes i reserves:** consulta de jornades publicades, selecció d’una franja i cancel·lació. Cada compte pot tenir una sola reserva activa.
- **Identificació i validació amb QR:** QR d’estudiant i codis personals de donació amb caducitat i ús únic.
- **Lliga solidària:** puntuacions col·lectives per graus i cursos. Els estudiants d’un mateix grau i curs comparteixen equip.
- **Invitacions:** enllaços personals per campanya, compartició per WhatsApp i Instagram i acceptació de codis des del perfil.
- **Continuïtat entre dispositius:** sessió, historial i punts vinculats al compte de Firebase.

### Per a l’organització

- Resum de les donacions, els estudiants i les reserves actives del campus.
- Creació, edició i publicació de campanyes, amb dates, ubicació i franges horàries.
- Gestió del cens per grau i emissió de codis després de confirmar una donació.
- Exportació d’un **resum CSV per campanya** i d’un **ZIP amb set CSV protegits amb AES-256**. L’exportació completa requereix reautenticació i una contrasenya d’entre 16 i 128 caràcters.

Les exportacions es generen a Android amb lectures del servidor de Firestore i un registre d’auditoria. Funcionen amb el pla Spark de Firebase.

## Com funciona la lliga

| Acció | Punts |
| --- | ---: |
| Donació validada | 100 |
| Primera donació comptabilitzada a la lliga | +50 |
| Reserva prèvia de la mateixa campanya | +15 |
| Un altre estudiant verificat accepta una invitació vàlida amb el perfil complet | +5 |

L’organització autoritza els punts de cada donació. Quan l’estudiant valida el codi, el sistema actualitza conjuntament el seu saldo, el rebut, el total de l’equip i, si correspon, l’assistència de la reserva. Una mateixa donació no es pot comptabilitzar dues vegades.

Les invitacions atorguen punts una sola vegada per persona convidada i campanya. Compartir o previsualitzar l’enllaç no suma punts per si sol.

La classificació per graus es pondera amb el cens quan està disponible; si és incomplet, es mostren els totals. La classificació per cursos utilitza els punts totals.

## Tecnologia

| Component | Implementació |
| --- | --- |
| Aplicació | Kotlin i Jetpack Compose, amb components Material 3 |
| Identificació | Firebase Authentication |
| Persistència | Cloud Firestore |
| Enllaços d’invitació | Firebase Hosting i Android App Links |
| Lectura de QR | ZXing Android Embedded |
| Exportació completa | ZIP amb xifratge AES-256 mitjançant Zip4j |
| Proves Android | JUnit i Compose UI Test |

**Versió:** `1.1.9` · **Codi de versió:** `20` · **Paquet:** `cat.tecnocampus.bloodbag`.

## Instal·lació i compilació

### Requisits

- Android Studio amb **JDK 25** i **Android SDK 36.1**.
- Un dispositiu amb **Android 8.0 (API 26)** o superior, o un emulador compatible.
- La configuració de Firebase de l’entorn que es vulgui utilitzar.

### Preparar el projecte

1. Obre la carpeta del repositori a Android Studio i sincronitza Gradle.
2. Desa la configuració de l’aplicació Firebase a `app/google-services.json`, amb el paquet `cat.tecnocampus.bloodbag`. Aquest fitxer està exclòs de Git.
3. Compila l’aplicació:

```powershell
.\gradlew.bat assembleDebug
```

L’APK es genera a `app/build/outputs/apk/debug/app-debug.apk`. Les variants `debug` i `release` es connecten al projecte definit en la configuració real de Firebase.

La còpia local de la versió preparada per a la presentació és `output/Bloodbag-Project-v1.1.9-debug.apk`. La carpeta `output/` està exclosa de Git i aquest fitxer pot no existir en una còpia nova del repositori. Instal·la les actualitzacions compatibles sense desinstal·lar l’app per conservar les dades i la sessió.

Les APK locals estan signades amb la clau de desenvolupament. `assembleRelease` genera una APK sense signar si no es configura una clau de distribució.

## Proves Android

Per executar les proves unitàries i la revisió estàtica:

```powershell
.\gradlew.bat testIntegrationUnitTest lintDebug
```

Les proves instrumentades es conserven a `app/src/androidTest/`. Utilitzen la variant **`integration`**, amb el paquet separat `cat.tecnocampus.bloodbag.integration` i la configuració fictícia versionada a `app/src/integration/`. Aquesta variant es connecta als emuladors locals de Firebase del projecte `demo-bloodbag`.

Per executar-les cal preparar els emuladors i les dades que requereixi cada prova. Els antics scripts JavaScript de càrrega, migració, auditoria i proves de regles s’han retirat del repositori.

## Firebase i administració

L’entorn del projecte és **`bloodbag-project`**, amb Firestore Standard a **Madrid (`europe-southwest1`)**. Els administradors són comptes de Firebase Authentication amb correu verificat i el rol de servidor `admin: true`. Tenir accés al projecte des de Firebase CLI no concedeix automàticament aquest rol dins de l’app.

Firebase Authentication conserva la sessió amb el seu SDK i renova els tokens. L’alta del perfil només s’obre quan el servidor confirma que no existeix; una lectura pendent o una desconnexió ofereixen opcions de recuperació. L’app conserva els punts, les donacions i les afiliacions dels comptes existents.

Les regles compatibles amb l’entorn actual són les de `firebase.spark.json`. La política completa de `firebase.json` incorpora restriccions addicionals i requereix comprovar la compatibilitat de les APK i dels totals dels equips abans de desplegar-la.

La pàgina d’invitacions del repositori és HTML i CSS estàtic. Els Android App Links permeten obrir els enllaços compatibles amb l’app; si el navegador manté la pàgina web, s’hi explica com recuperar el codi de l’adreça i introduir-lo al perfil.

## Estructura del repositori

```text
app/
  src/main/java/cat/tecnocampus/bloodbag/
    MainActivity.kt             Entrada de l’aplicació
    ui/                         Accés, campanyes, lliga, perfil i administració
    domain/                     Models, validacions, QR i exportacions
    data/                       Repositori Firebase i lectures per exportar
  src/debug/                    Configuració de l’app normal
  src/release/                  Configuració de distribució
  src/integration/              Variant exclusiva dels emuladors
  src/test/                     Proves unitàries
  src/androidTest/              Proves instrumentades
firebase/                       Regles, índexs i plantilles
hosting/                        Pàgina estàtica d’invitacions i Android App Links
tools/                          Preparació de Hosting amb PowerShell
docs/                           Guies tècniques i captures del prototipus
```

## Documentació

| Guia | Contingut |
| --- | --- |
| [Firebase](docs/FIREBASE.md) | Configuració, administració i desplegament |
| [Esquema de dades](docs/DATABASE_SCHEMA.md) | Col·leccions, camps, relacions i integritat |
| [Referits i exportacions](docs/REFERRALS_AND_EXPORTS.md) | Invitacions, enllaços i formats d’exportació |
| [Identitat visual](docs/IDENTITAT_VISUAL.md) | Logotips, colors, tipografia i criteris de composició |

## Abast del prototipus

Bloodbag gestiona la participació en les campanyes del campus. Les reserves no creen cites als sistemes del Banc de Sang i Teixits ni imposen un aforament màxim per franja. La valoració de l’aptitud per donar sang correspon al personal sanitari; l’aplicació no recull historials clínics.

Els registres preparats per a la presentació són dades fictícies i no representen donacions reals. Les APK i els guions antics conservats a `output/` i `docs/DEMO.md` formen part de l’històric del desenvolupament.
