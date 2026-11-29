# Firebase — Bloodbag Project v1.0

Per als canvis de la v1.1 i el seu desplegament, consulta [Referits, classificació i exportacions](REFERRALS_AND_EXPORTS.md).

## Sessió i recuperació del perfil (v1.0)

Authentication desa i renova la sessió amb el seu SDK; no es creen documents de tokens a Firestore ni es desen contrasenyes en preferències de l’app. El rol es llegeix del token vàlid disponible, sense forçar una renovació de xarxa en cada recreació d’Activity. La verificació del correu i el reintent explícit de permisos sí que poden forçar una renovació.

La UI espera el primer estat d’Authentication i separa la càrrega del perfil de la disponibilitat d’altres col·leccions. El listener privat inclou canvis de metadades: una memòria cau buida o una escriptura pendent mai no autoritzen l’alta. Un document malformat mostra un avís de revisió. En recarregar es conserva un perfil vàlid del mateix UID; les respostes de listeners antics es descarten amb una generació de subscripció. La UI es reinicia per UID per no reutilitzar estat d’un altre compte.

La creació de perfil és una transacció amb lectura prèvia de `profiles/{uid}` i `members/{uid}`; si qualsevol dels dos existeix, es rebutja sense canviar dades. Aquesta correcció no requereix migració ni desplegar noves regles. La v1.0 no inclou dades locals alternatives ni modes de demostració.

Les proves Android s’executen amb `connectedIntegrationAndroidTest`, en el paquet separat `cat.tecnocampus.bloodbag.integration`. La configuració i els endpoints d’emulador resideixen només a `app/src/integration/`; no s’empaqueten a les APK normals. El paràmetre antic `-PfirebaseEmulators=true` no canvia la connexió de `assembleDebug` o `assembleRelease`. Consulta el README per executar-les amb un dispositiu seleccionat explícitament.

Validació de la v1.0 (19/11/2026): 15 proves unitàries, 6 proves Android sense omissions, 18 proves de regles Firestore i 3 proves de migració correctes. Les proves Android cobreixen memòria cau buida sense xarxa, renovació explícita de token, recreació d’Activity, retorn del segon pla, reparació d’un perfil malformat i rebuig d’una alta quan ja existeix un saldo. `assembleDebug`, `assembleRelease`, `lintDebug` i `lintRelease` correctes; Lint dona 0 errors i 8 avisos. Auditoria de les dues APK sense modes alternatius ni configuració d’emuladors; control negatiu correcte amb rebuig de la variant `integration`. Signatura compatible amb l’APK anterior per actualitzar sense esborrar dades. Consulta de només lectura al projecte real: tres perfils amb els camps necessaris, sense migracions ni canvis de dades.

## Configuració activa

- Projecte: `bloodbag-project`, aplicació Android `cat.tecnocampus.bloodbag`.
- Operador: `nsarinenav@edu.tecnocampus.cat`. Les ordres especifiquen el compte per no utilitzar accidentalment un altre compte de la CLI.
- Authentication: correu i contrasenya; verificació del correu obligatòria a l’app i a les regles.
- Firestore `(default)`, Standard, `europe-southwest1` (Madrid), nivell gratuït. No s’ha canviat la facturació.
- Regles versionades a `firebase/firestore.rules`, sense mode de prova obert.
- La CLI ha registrat `Default Web App` per aprovisionar Authentication. És configuració de Firebase, no un portal públic de gestió.

La configuració s’ha fet amb Firebase CLI i les API de Firebase, sense controlar el navegador.

## Desplegament i verificació

```powershell
firebase login:list
firebase deploy --only auth --project bloodbag-project --account nsarinenav@edu.tecnocampus.cat
firebase deploy --only firestore:rules,firestore:indexes --project bloodbag-project --account nsarinenav@edu.tecnocampus.cat
node tools/firebase-admin.cjs status
node tools/firebase-admin.cjs audit
```

`audit` comprova Authentication, ubicació i nivell gratuït de Firestore, coincidència exacta de les regles desplegades i rebuig d’una lectura anònima.

El helper reutilitza Firebase CLI instal·lat globalment. Si no el troba, defineix `FIREBASE_TOOLS_DIR` amb la carpeta del paquet. Fa servir els mòduls de la CLI 15.22.3 i comprova el compte abans de fer peticions. No exporta ni imprimeix tokens i no necessita claus de compte de servei.

## Model de dades

| Ruta | Contingut | Accés des de l’app |
| --- | --- | --- |
| `profiles/{uid}` | Nom, correu, grau, curs i `yearKey` | Propietari verificat i administradors autoritzats |
| `profiles/{uid}/donations/{campaignId}` | Rebut i punts de donació | Propietari i administradors; creació amb transacció vàlida |
| `members/{uid}` | Grau, curs, `yearKey`, punts i comptador | Saldo individual, accessible pel titular i administració a partir de la v1.1 |
| `leagueTeams/{yearKey}` | Grau, curs i punts totals | Lectura institucional o administració a partir de la v1.1 |
| `degrees/{id}` | Nom i cens oficial de matriculats | Lectura verificada; escriptura administrativa |
| `campaigns/{id}` | Dates, lloc, franges i publicació | Estudiants: publicades; administració: totes i escriptura validada |
| `reservations/{uid}` | Una reserva actual, amb estat | Propietari i administradors; reserva/cancel·lació del propietari |
| `donationCodes/{sha256}` | Destinatari, campanya, punts i caducitat | Lectura puntual del destinatari; sense llistat; consum atòmic |

Un perfil nou sempre comença amb zero punts. El client no pot canviar grau o curs després de crear-lo per traslladar punts entre equips; les correccions corresponen a l’organització. `yearKey` és sempre `{degreeId}-{year}`, per exemple `info-4`; ja no es desen `group` ni `classKey`. Els antics grups A/B d’un mateix grau i curs comparteixen equip. La classificació per cursos suma punts totals; el cens continua essent per grau.

L’[esquema complet](DATABASE_SCHEMA.md) detalla els tipus, les relacions i les restriccions.

### Migració de classes a cursos

Amb Firebase CLI autenticada amb l’operador indicat, executa primer la comprovació sense escriptures i les proves:

```powershell
node tools/firestore-year-migration.cjs --dry-run
npm --prefix backend run test:migration
firebase emulators:exec --only firestore --project demo-bloodbag "npm --prefix backend run test:rules"
```

La migració és idempotent i modifica només `year`, `yearKey`, `group` i `classKey` dels parells perfil/membre. Elimina els dos camps antics, conserva els saldos, les dates, els historials i les reserves, i rebutja parells incomplets o incoherents abans d’escriure. Desa els documents originals en un fitxer privat de còpia local a `%LOCALAPPDATA%/Temp/opencode`, fora del repositori; no el comparteixis ni el pugis a Artifacts. Cada parell s’actualitza atòmicament amb precondicions `updateTime`; si hi ha una escriptura concurrent, s’atura sense sobreescriure-la i es pot tornar a executar. Si s’atura a mig procés, els parells ja migrats no es tornen a modificar.

Ordre de desplegament: prepara i prova l’APK actualitzat; migra els documents; desplega les regles estrictes i distribueix l’APK. Evita altes amb l’APK antiga durant aquesta finestra i repeteix la comprovació després de desplegar:

```powershell
node tools/firestore-year-migration.cjs --apply
firebase deploy --only firestore:rules --project bloodbag-project --account nsarinenav@edu.tecnocampus.cat
node tools/firestore-year-migration.cjs --dry-run
node tools/firebase-admin.cjs audit
```

Les APK antigues encara envien els camps de classe i no poden donar d’alta perfils amb les noves regles. Cal actualitzar-les. La nova app pot llegir perfils i membres antics mentre es completa la migració.

Migració aplicada a `bloodbag-project` el **19 de novembre de 2026**, amb `nsarinenav@edu.tecnocampus.cat`: tres parells perfil/membre migrats. La verificació posterior dona zero parells pendents, confirma que tots els camps aliens a l’agrupació dels sis documents es conserven i comprova que les regles desplegades coincideixen amb les locals i rebutgen lectures anònimes. La còpia prèvia es conserva només al directori temporal local de l’operador.

Validació històrica d’aquest canvi a la v0.4: 16 proves unitàries Kotlin, 18 proves de regles/integració Firestore, 3 proves del planificador de migració i 4 proves Android correctes (sense proves omeses). Lint sense errors; 10 avisos sobre versions, orientació i suggeriments KTX. L’APK `output/Bloodbag-Project-v0.4-cursos-debug.apk` es va compilar amb `-PfirebaseEmulators=false`. La v1.0 substitueix aquest mecanisme per la variant de proves separada descrita al principi de la guia.

No es demana ni es carrega grup sanguini al núvol. Firestore utilitza memòria cau en memòria per no deixar perfils en una memòria cau persistent després de tancar la sessió. Authentication conserva la sessió amb el mecanisme del seu SDK.

## Graus i cens

S’ha creat el catàleg dels sis graus de la primera versió amb `enrolled: 0`: significa **cens oficial pendent**. No s’han copiat els nombres ficticis de la demo. Actualitza aquest camp com a enter positiu quan hi hagi el cens oficial; l’app calcularà els punts per estudiant.

```powershell
node tools/firebase-admin.cjs seed
```

El seed crea els graus que falten i conserva els documents existents.

## Campanyes

El panell **Campanyes** de l’app permet crear esborranys, publicar-los i editar-los. **Resum** permet modificar el cens. Les dates s’introdueixen en format ISO i les franges HH:mm; el final es fixa 30 minuts després de l’última franja. El formulari preserva les franges i la data si ja hi ha reserves actives. Aquesta comprovació de gestió no és una reserva d’aforament atòmica.

Crea un document a `campaigns` amb aquests camps:

| Camp | Tipus | Valor |
| --- | --- | --- |
| `title` | string | Títol aprovat |
| `location` | string | Lloc aprovat |
| `startAt` | timestamp | Inici real |
| `endAt` | timestamp | Final real posterior a l’inici |
| `slots` | array de strings | Franges, per exemple `10:00`, `10:30` |
| `published` | boolean | `false` en esborrany; `true` quan es pugui anunciar |

La plantilla a `firebase/templates/` és només una referència. No s’ha publicat cap campanya fictícia al projecte real. L’app mostra les publicades i no finalitzades, en hora de Madrid.

Les reserves es desen a Firestore. Aquesta versió no inclou aforament màxim ni sincronització amb cites del BST; cal acordar aquestes funcions abans d’utilitzar-la per controlar aforament.

## Administració i activació

`2001pauserra@gmail.com` està aprovisionat amb la custom claim `admin: true`. Aquest rol només es pot assignar amb credencials administratives; una adreça Gmail escrita al formulari no concedeix cap privilegi. Cal correu verificat tant al client com a les regles. Els administradors no creen un perfil d’estudiant.

```powershell
node tools/firebase-admin.cjs check-admin
node tools/firebase-admin.cjs provision-admin
```

`provision-admin` conserva el compte i les altres claims si ja existeix. No canvia la contrasenya d’un compte existent. Genera enllaços temporals per definir la contrasenya i verificar el correu a `output/activa-admin.local.html`; el fitxer és privat i està exclòs de Git. No envia cap correu. Si els enllaços caduquen, es poden regenerar amb l’ordre o fer servir les opcions de recuperació i verificació de l’app.

## Codis de donació

El panell **Validació** identifica l’estudiant per QR o selector, tria una campanya publicada i demana confirmar que el personal autoritzat ha validat la donació. Calcula 100 punts, +50 si és la primera donació registrada a la lliga i +15 si hi ha reserva activa d’aquella campanya. Emet un QR personal amb 128 bits aleatoris, amb caducitat limitada pel final de campanya i un màxim de set dies. El document guarda només SHA-256, destinatari, import, `issuedBy` i `createdAt`.

L’estudiant obre **Dona → Valida una donació → Escaneja el QR de donació**. La càmera es demana només quan s’obre l’escàner. La introducció manual continua disponible. El QR d’identificació no dona punts ni permet accedir a un perfil privat sense permisos.

Formats: `bloodbag://student/v1/UID` i `bloodbag://donation/v1/TOKEN`. Els antics formats de simulació no s’accepten. Els QR no contenen dades de salut ni privilegis d’administració.

L’eina CLI continua disponible:

L’organització ha de verificar la donació i els bonus abans d’emetre el codi. Identifica l’UID de l’estudiant a `profiles` i l’ID de campanya.

```powershell
node tools/firebase-admin.cjs issue-code UID_ESTUDIANT ID_CAMPANYA 165
```

Imports admesos: `100` per donació, `150` amb primera donació, `115` amb assistència i `165` amb tots dos bonus. L’operador determina l’import; no es confia en un import demanat pel mòbil.

El helper genera 128 bits aleatoris, desa el hash SHA-256 amb destinatari i caducitat de set dies, i mostra el codi de 32 caràcters perquè l’operador el lliuri privadament. No envia cap missatge automàtic. Cal emetre un codi per donació i campanya.

La transacció i les regles obliguen a actualitzar consum, saldo i rebut alhora. Es rebutgen codis caducats, destinataris incorrectes, imports alterats i una segona donació de la mateixa campanya, encara que es provi amb un altre codi.

## Proves i abast

Les proves de regles cobreixen accessos anònims, correu no verificat, dominis falsos, privacitat, reserves, punts injectats, consum atòmic, imports i duplicats.

La prova nativa utilitza exclusivament els emuladors de `demo-bloodbag`, amb una aplicació Firebase separada anomenada `bloodbag-emulator`. Esborra només les dades d’aquest projecte local de prova i no toca els usuaris o les donacions del projecte real.

En aquesta primera integració els rànquings es calculen a partir dels comptadors compartits dels membres. Quan augmenti l’ús, caldrà passar a agregats mantinguts per servidor per reduir lectures i fer paginació. Els punts ja estan protegits independentment d’aquesta futura optimització.

## Fonts oficials

- [Rols amb custom claims](https://firebase.google.com/docs/auth/admin/custom-claims)
- [ZXing Android Embedded](https://github.com/journeyapps/zxing-android-embedded)
- [Firebase per a Android](https://firebase.google.com/docs/android/setup)
- [Proveïdors amb Firebase CLI](https://firebase.google.com/docs/auth/configure-providers-cli)
- [Transaccions i validació amb getAfter](https://firebase.google.com/docs/firestore/manage-data/transactions)
- [Ubicacions de Firestore](https://firebase.google.com/docs/firestore/locations)
