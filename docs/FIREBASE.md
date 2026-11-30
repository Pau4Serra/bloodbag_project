# Firebase — BLOODBAG

Guia de configuració i administració del prototipus Android. El repositori actual conserva l’aplicació Kotlin, les regles de Firestore i el Hosting estàtic; els scripts JavaScript administratius i la implementació alternativa amb Cloud Functions s’han retirat.

## Configuració de l’entorn

| Element | Valor |
| --- | --- |
| Projecte Firebase | `bloodbag-project` |
| Base de dades | Cloud Firestore `(default)`, Standard |
| Regió | `europe-southwest1` — Madrid |
| Paquet Android | `cat.tecnocampus.bloodbag` |
| Identificació | Correu i contrasenya amb Firebase Authentication |
| Domini d’invitacions | `bloodbag-project.web.app` |

La configuració de l’app es desa a `app/google-services.json`, exclòs de Git. Els comptes d’estudiant utilitzen els dominis institucionals i han de verificar el correu.

## Sessió i perfil

Firebase Authentication conserva i renova la sessió amb el seu SDK. L’app no desa contrasenyes ni tokens en documents Firestore o preferències pròpies.

L’alta del perfil només s’ofereix quan el servidor confirma que no existeix. Perfil i membre es creen conjuntament després de comprovar que cap dels dos documents existeix. Una lectura pendent, una desconnexió o un perfil malformat no autoritzen a substituir dades prèvies.

Firestore utilitza memòria cau en memòria. En un inici en fred sense connexió, l’app demana recuperar-la per consultar el perfil. La renovació del token, la recreació de l’Activity i el retorn del segon pla es tracten sense reiniciar els punts ni les afiliacions.

## Administració

Els administradors són comptes de Firebase Authentication amb correu verificat i el custom claim de servidor `admin: true`. El claim s’ha de gestionar amb eines administratives de confiança; no es pot atribuir des de l’app. L’accés a Firebase CLI no concedeix automàticament aquest rol.

El panell Android permet gestionar campanyes, reserves, cens i emissió de QR després de confirmar una donació. També ofereix un resum CSV i una exportació completa protegida amb contrasenya.

Els antics helpers JavaScript de provisió d’administradors, migració, reset, càrrega de dades i auditoria ja no formen part d’aquesta còpia del projecte. Les operacions administratives fora del panell requereixen eines pròpies i una revisió prèvia de l’esquema i les relacions.

## Regles i configuracions

| Configuració | Regles | Ús |
| --- | --- | --- |
| `firebase.spark.json` | `firebase/firestore.spark-compat.rules` | Política compatible amb l’entorn actual |
| `firebase.json` | `firebase/firestore.rules` | Política completa, amb restriccions addicionals |

La política completa requereix que les APK actualitzin el total de l’equip en les transaccions de punts i que els documents `leagueTeams` siguin coherents amb els saldos de `members`. Abans de canviar de política, cal revisar les APK distribuïdes i els totals existents.

Per publicar expressament les regles compatibles i els índexs amb Firebase CLI autenticada:

```powershell
firebase deploy --config firebase.spark.json --only firestore --project bloodbag-project
```

Aquesta ordre és una instrucció de desplegament: no s’executa en compilar l’app ni en consultar aquesta guia.

## Hosting i enllaços

Les dues configuracions serveixen els recursos de `hosting/` i dirigeixen `/i/**` a `invitation.html`. La pàgina és HTML i CSS estàtic. Si Android no obre directament l’app, explica com copiar el codi final de l’adreça i introduir-lo a **Perfil → Tinc un codi d’invitació**.

Per preparar l’associació del domini amb el certificat de l’APK:

```powershell
.\tools\prepare-invitation-hosting.ps1 -Apk RUTA_APK_SIGNAT -ApkSigner RUTA_APKSIGNER
```

L’eina comprova el paquet i el manifest de l’APK i genera `hosting/.well-known/assetlinks.json`. La descàrrega de l’instal·lador només s’inclou si es passa `-IncludeInstaller`.

Per publicar únicament el Hosting:

```powershell
firebase deploy --config firebase.spark.json --only hosting --project bloodbag-project
```

## Entorn local de proves

La variant `integration` utilitza el paquet `cat.tecnocampus.bloodbag.integration` i es connecta als emuladors locals de `demo-bloodbag`. Les variants `debug` i `release` utilitzen la configuració real i no incorporen els endpoints dels emuladors.

Amb Firebase CLI instal·lada, es poden iniciar els serveis locals així:

```powershell
firebase emulators:start --config firebase.spark.json --only auth,firestore,hosting --project demo-bloodbag
```

Les proves unitàries i instrumentades Android es conserven al projecte. Algunes proves instrumentades requereixen dades específiques a Authentication i Firestore; els scripts JavaScript que les preparaven i les antigues proves Node de regles s’han retirat.

## Integritat de les dades

Les afiliacions utilitzen `degreeId`, `year` i `yearKey`, amb el format `{degreeId}-{year}`. Els antics camps `group` i `classKey` pertanyen a versions anteriors. Una correcció administrativa ha de conservar els saldos, els rebuts i les relacions amb campanyes i reserves, i recalcular els totals dels equips quan correspongui.

El conjunt preparat per a la presentació conté dades fictícies i no representa donacions reals. Les còpies de seguretat i la configuració local estan excloses de Git.

- [Esquema de dades](DATABASE_SCHEMA.md)
- [Referits i exportacions](REFERRALS_AND_EXPORTS.md)
- [Instruccions de compilació](../README.md#instal·lació-i-compilació)
