# Referits, classificació i exportacions

Cada estudiant pot generar un enllaç per campanya publicada i vigent. Quan un altre estudiant verificat entra amb l’enllaç i té el perfil complet, el servidor atribueix cinc punts al compte que convida. La clau de l’atribució és la parella de campanya i estudiant convidat. També s’aplica als estudiants amb un compte preexistent. Obrir la pàgina web, previsualitzar l’enllaç o compartir-lo no concedeix punts.

| Ruta | Ús |
| --- | --- |
| `referralLinks/{code}` | Codi opac associat a un compte i a una campanya |
| `profiles/{uid}/referralLinks/{campaignId}` | Recuperació del mateix codi en tornar a compartir la campanya |
| `campaigns/{campaignId}/referrals/{guestUid}` | Atribució única i punts concedits |
| `members/{uid}` | Saldo individual. `referralPoints` es considera zero si el camp no existeix |
| `leagueTeams/{yearKey}` | Només identificador de grau, curs i punts totals |
| `exportAudits/{id}` | Administrador, tipus i data de l’exportació generada |

Amb Spark, el codi només permet llegir una invitació concreta amb un compte d’estudiant verificat. Els clients no poden enumerar les invitacions ni llegir els saldos d’altri. La invitació desa l’UID del referent i la seva afiliació d’equip, sense nom, correu ni historial. L’atribució, els cinc punts del referent i el total del seu equip s’actualitzen atòmicament. Les donacions validades també actualitzen el total del seu equip en la mateixa transacció.

Una invitació deixa de funcionar quan la campanya caduca o es despublica. El termini de conservació dels registres personals i d’auditoria l’ha de fixar l’organització abans de programar-ne l’eliminació.

## Compartició

- WhatsApp obre un missatge preparat amb l’enllaç personal.
- «Comparteix a Instagram» obre el compositor amb la imatge de la campanya i copia immediatament l’enllaç. Cal enganxar-lo a l’adhesiu d’enllaç d’Instagram. Des de la v1.1.3, la compilació incorpora l’App ID públic de Meta de BLOODBAG (`1464195181895444`); es pot substituir amb `-PbloodbagMetaAppId=ID_NUMERIC` o la variable `BLOODBAG_META_APP_ID`.
- Android obre l’app mitjançant un App Link verificat. Si un navegador integrat manté la pàgina web, aquesta ofereix «Obre BLOODBAG» als navegadors Android compatibles amb enllaços d’intent. El mateix codi es pot introduir des de Perfil. Les dades de la campanya es carreguen a l’app.

Des de la v1.1.4, «Copia l’enllaç i obre Stories» copia la invitació immediatament en prémer el botó, abans de generar la imatge. En obrir Instagram es mostra la indicació d’enganxar-la a l’adhesiu «Enllaç».

La v1.1.6 simplifica el diàleg a dues accions: WhatsApp i Instagram, sense botons de desar o copiar per separat ni textos explicatius. Manté la còpia automàtica quan es prem Instagram i es tanca després d’obrir el destí. La imatge deixa 936 × 360 píxels lliures per a l’adhesiu i mostra només el nom i el dia de la propera donació; la resta de dades es consulten a l’app.

La v1.1.7 mou la secció d’invitacions i «Tinc un codi d’invitació» d’Inici a Perfil. El botó es diu només «Comparteix», amb el nom de la campanya com a text separat per distingir-les si n’hi ha diverses. El diàleg manté les dues accions i recupera una única frase breu sobre els cinc punts.

La v1.1.5 incorpora la composició amb els colors i logotips del TecnoCampus i BLOODBAG. El 29/11/2026 s’ha comprovat al Pixel connectat que el domini estava verificat però desactivat a la selecció d’enllaços de l’usuari. Després d’activar-lo, la resolució amb `MATCH_DEFAULT_ONLY` selecciona `cat.tecnocampus.bloodbag/.MainActivity`. En altres mòbils es pot revisar a **Configuració → Aplicacions → BLOODBAG → Obre de manera predeterminada → Obre els enllaços compatibles**, activant `bloodbag-project.web.app`. La navegació interna d’Instagram pot mantenir la pàgina web encara que Android tingui el domini verificat; en aquest cas es conserva el botó «Obre BLOODBAG». No es força cap redirecció automàtica que el navegador pugui bloquejar per manca d’un gest de l’usuari.

## Exportacions

Des de la v1.1.8, les dues exportacions es generen a Android amb lectures de servidor de Firestore i el compte d’administració verificat. Funcionen amb Spark i no requereixen Cloud Functions ni habilitar facturació. Les APK anteriors criden l’endpoint `exportData`, que no està desplegat al projecte real i retorna 404.

El panell d’administració ofereix un CSV agregat per campanya i l’exportació completa d’ús operatiu. La completa demana tornar a autenticar-se i triar una frase de pas d’almenys 16 caràcters. Conté CSV de perfils, graus, campanyes, reserves actuals, donacions, punts i referits. Exclou credencials, codis de donació, codis compartibles i registres d’auditoria. Es llegeixen pàgines de fins a 500 documents exclusivament del servidor, amb límits globals de 25.000 documents i 8 MiB de dades seleccionades o CSV sense comprimir. Una exportació que superi aquests límits retorna un error sense oferir fitxers parcials. Les lectures de les diferents col·leccions no constitueixen una instantània atòmica: és una exportació operativa i, si cal quadrar totals exactes, s’ha de fer fora d’una finestra d’escriptures concurrents.

Abans d’oferir el fitxer, l’app confirma al servidor un registre d’auditoria amb UID, modalitat i hora de generació. Les regles només permeten crear registres propis a administradors verificats; l’exportació completa requereix autenticació dels últims cinc minuts. Els clients no poden llegir, modificar ni esborrar els registres. L’auditoria registra la generació, no garanteix que l’usuari hagi acabat el desament al selector d’Android.

Validació del 29/11/2026: 24 proves Kotlin, 19 proves de regles, 6 proves d’auditoria entre les dues polítiques i 4 proves Node superades. La prova Android amb Authentication i Firestore locals ha generat el resum i l’arxiu complet, verificat els totals, els 501 graus paginats, la reautenticació, el rebuig dels estudiants i els dos registres d’auditoria al servidor. El fitxer xifrat generat per Android s’ha obert amb el mateix desxifrador de l’eina d’escriptori. Les dades d’aquesta validació són fictícies. A producció s’han publicat i verificat les regles compatibles amb només el bloc d’auditoria afegit; les altres regles i la facturació no s’han modificat.

Des de la v1.1.9, l’exportació completa es descarrega directament com a `bloodbag-AAAA-MM-DD.zip`, amb tipus MIME `application/zip`. És un ZIP estàndard amb tots set CSV xifrats individualment amb AES-256, generat amb Zip4j. Es pot obrir amb 7-Zip o WinRAR introduint la contrasenya triada, sense Node.js ni cap eina pròpia de BLOODBAG. Els noms genèrics dels CSV són visibles al directori del ZIP; el contingut està xifrat. La contrasenya del ZIP ha de tenir entre 16 i 128 caràcters i ser diferent de la del compte.

Els fitxers `.bloodbag` de versions anteriors es conserven com a format històric; `tools/open-bloodbag-export.mjs` només serveix per obrir aquests fitxers antics. L’app actual ja no els genera.

Validació de la v1.1.9: 24 proves Kotlin, lint sense errors i prova Android de les dues exportacions superades. El ZIP real generat per Android s’ha obert amb el lector independent pyzipper: tots set CSV estan protegits amb AES-256 i es rebutgen les contrasenyes absents o incorrectes. La frescor de la sessió completa es valida amb l’hora del servidor a les regles d’auditoria, evitant errors per desajustos del rellotge del mòbil.

## Proves locals

El desplegament de Cloud Functions requereix un projecte Firebase amb facturació habilitada. Firebase Hosting serveix `bloodbag-project.web.app`; l’identificador del projecte i el domini de l’APK de distribució han de correspondre. Verifica els canvis primer amb projecte local de demostració.

```powershell
npm --prefix functions install
npm --prefix functions test
firebase emulators:exec --only auth,firestore,functions --project demo-bloodbag "npm --prefix functions run test:emulator"
firebase emulators:exec --only firestore --project demo-bloodbag "npm --prefix backend run test:rules"
```

## Demostració a Android

`./tools/start-bloodbag-demo.ps1` inicia els emuladors de Spark i carrega una campanya publicada per a d’aquí a dos dies, un grau i tres comptes ficticis verificats. Mantingues aquest terminal obert mentre provis l’app. Per executar la bateria de regles amb `-Check`, instal·la abans les dependències amb `npm --prefix backend ci`.

A Android Studio, selecciona la variant `integration` i executa **Bloodbag Demo** en un Android Emulator. També es pot instal·lar amb `./gradlew.bat :app:installIntegration` si l’emulador és l’únic dispositiu connectat. Els enllaços d’aquesta variant obren una pàgina local dins de l’emulador.

| Compte | Correu fictici |
| --- | --- |
| Administració | `gestio.demo@edu.tecnocampus.cat` |
| Estudiant que convida | `aina.demo@edu.tecnocampus.cat` |
| Estudiant convidat | `nil.demo@edu.tecnocampus.cat` |

La contrasenya dels tres és `Bloodbag-Demo-2026!`.

1. Entra com a Aina i comparteix l’enllaç de la campanya de demostració des de **Perfil → Comparteix**. Instagram el copia automàticament al porta-retalls.
2. Tanca la sessió, entra com a Nil i enganxa l’enllaç a **Perfil → Tinc un codi d’invitació**. També pots obrir-lo a Chrome dins de l’emulador per veure la pàgina.
3. Torna a entrar com a Aina. El perfil i la lliga han de mostrar **5 punts**. Tornar a fer servir el mateix enllaç amb el Nil no ha de sumar-ne més.
4. A **Dona**, pots reservar una franja amb qualsevol estudiant. Des del panell d’administració també pots generar un QR de donació per validar el flux de donació de principi a fi.

Per provar les exportacions de la v1.1.8, només calen els emuladors d’Authentication i Firestore. `functions/integration/seed-export-demo.mjs` prepara dades fictícies, inclosos 501 graus per validar la paginació; `AdminExportIntegrationTest` comprova amb el mateix repositori que utilitza el panell les dues modalitats, el xifrat, la reautenticació i el rebuig dels estudiants. Les proves de regles addicionals es poden executar amb `npm --prefix backend run test:exports` dins de l’emulador de Firestore.

L’enllaç local serveix dins de l’Android Emulator. Per provar la distribució a mòbils reals via WhatsApp o Instagram cal el desplegament de Hosting i l’APK de distribució.

## Activació al projecte real

### Hosting publicat el 29/11/2026

S’ha desplegat únicament Hosting amb `firebase.spark.json` al projecte `bloodbag-project`, amb l’operador `pserrac@edu.tecnocampus.cat`. Les rutes `/i/{code}` i `/i/{code}/`, el JavaScript, el CSS i `/.well-known/assetlinks.json` retornen HTTP 200. S’ha comprovat al navegador que es mostra el codi i el botó «Obre BLOODBAG». Aquest desplegament no modifica Firestore ni activa Cloud Functions.

L’associació d’Android correspon al certificat SHA-256 `88:E9:EE:7D:6A:11:66:25:F2:09:2E:64:47:C0:EE:74:10:E5:EF:75:ED:FD:40:B8:A6:CE:5F:90:BF:DF:CD:BF`, compartit per les APK locals v1.1.3 i v1.1.4. No s’ha publicat l’instal·lador. L’obertura de Stories amb la v1.1.3 està confirmada per l’usuari; queda pendent validar al mòbil la còpia immediata de la v1.1.4 i l’acceptació d’una invitació real des d’Instagram.

### Pla Spark

`firebase.spark.json` utilitza `firebase/firestore.spark-compat.rules`, que conserva la política transitòria desplegada al projecte i hi afegeix únicament la creació d’auditories d’exportació. `firebase/firestore.rules` conté la versió completa més restrictiva, també amb la mateixa política d’auditoria. No substitueixis les regles compatibles per les completes sense seguir la migració descrita a continuació.

El 28/11/2026 s’ha publicat una versió transitòria de les regles al projecte real. Accepta els referits de Spark i conserva la validació de QR de les APK existents. La versió completa del repositori restringeix addicionalment les lectures de saldos i requereix actualitzar el total de l’equip en els QR. Cal distribuir l’APK nova abans de publicar aquesta versió completa.

1. Executa les proves de regles amb `firebase emulators:exec --config firebase.spark.json --only firestore --project demo-bloodbag "npm --prefix backend run test:rules"`.
2. Prepara una APK actualitzada, signada amb el certificat de distribució, i executa l’eina de preparació de Hosting que es descriu més avall. Això genera `/.well-known/assetlinks.json` amb la signatura de l’APK, sense publicar el fitxer instal·lable.
3. Preomple `leagueTeams` a partir dels saldos existents amb `node functions/rebuild-league.mjs bloodbag-project` i credencials d’operador. Fes-ho durant la finestra d’actualització, abans de permetre noves validacions de donacions o referits.
4. Quan vulguis activar les regles completes, desplega-les explícitament amb `firebase deploy --config firebase.json --only firestore --project bloodbag-project`; publica Hosting amb `firebase deploy --config firebase.spark.json --only hosting --project bloodbag-project` i distribueix l’APK actualitzada. Les APK anteriors no inclouen el total d’equip a la transacció de donar punts i les regles completes els denegaran aquesta escriptura. Per a la reparació d’exportacions de la v1.1.8 només es desplega la versió compatible, no aquesta migració.
5. Prova amb dos estudiants verificats que el botó **Comparteix** obre un enllaç, que el convidat pot acceptar-lo i que el saldo del referent i el seu equip augmenten exactament cinc punts, també després de reintentar.

Si només s’actualitzen la pàgina i el certificat, el desplegament es pot limitar a `firebase deploy --config firebase.spark.json --only hosting --project bloodbag-project`. Verifica que l’URL pública `https://bloodbag-project.web.app/.well-known/assetlinks.json` serveix el certificat exacte de l’APK distribuïda. En Android 12 o posterior, revisa l’estat amb `adb shell pm get-app-links cat.tecnocampus.bloodbag`. Obre un enllaç real des de fora de Chrome per comprovar que BLOODBAG rep el codi i mostra la campanya.

### Variant amb Cloud Functions

Per preparar Hosting, cal l’APK definitiu i l’`apksigner.bat` dels Android Build Tools. L’script comprova el paquet i el manifest de l’APK i genera la declaració d’App Links amb el certificat real. Si la variant amb Cloud Functions ha d’oferir la descàrrega de l’APK, afegeix `-IncludeInstaller` explícitament.

```powershell
./tools/prepare-invitation-hosting.ps1 -Apk RUTA_APK_SIGNAT -ApkSigner RUTA_APKSIGNER
```

1. Desplega les funcions al projecte correcte. L’operador ha de tenir els permisos de desplegament de Firebase.
2. Amb credencials d’operador configurades com a Application Default Credentials, executa `node functions/rebuild-league.mjs bloodbag-project` per omplir els totals amb els saldos existents. Es pot repetir la mateixa ordre després d’un reinici administratiu.
3. Desplega les regles de Firestore durant la distribució de l’APK actualitzat. L’APK anterior intenta llegir els documents individuals de tot el campus, una lectura que les noves regles rebutgen.
4. Desplega Hosting amb l’APK preparat. Comprova `/.well-known/assetlinks.json`, el botó d’instal·lació i els enllaços amb un dispositiu Android. Valida WhatsApp i, si hi ha configuració de Meta, l’editor de Stories.
