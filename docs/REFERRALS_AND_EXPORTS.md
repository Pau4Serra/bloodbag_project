# Referits, classificació i exportacions

Aquesta guia descriu la implementació Android actual. Els antics scripts JavaScript i la implementació alternativa amb Cloud Functions s’han retirat del repositori.

## Invitacions i atribució de punts

Cada estudiant pot generar un enllaç personal per campanya publicada i vigent. Quan un altre estudiant verificat accepta una invitació vàlida i té el perfil complet, el sistema atribueix cinc punts al compte que convida i al seu equip.

L’atribució és única per campanya i persona convidada. També es pot aplicar a un compte preexistent. Compartir l’enllaç, obrir-ne la pàgina o previsualitzar-lo no concedeix punts per si sol, i un estudiant no pot obtenir punts acceptant la seva pròpia invitació.

| Ruta de Firestore | Ús |
| --- | --- |
| `referralLinks/{code}` | Invitació vinculada a un estudiant i una campanya |
| `profiles/{uid}/referralLinks/{campaignId}` | Recuperació del mateix codi en tornar a compartir |
| `campaigns/{campaignId}/referrals/{guestUid}` | Atribució única dels punts |
| `referralActions/{uid}` | Acció utilitzada per validar l’atribució atòmica |
| `members/{uid}` | Saldo individual i punts per invitacions |
| `leagueTeams/{yearKey}` | Punts totals d’un grau i curs |
| `exportAudits/{id}` | Administrador, modalitat i hora de l’exportació |

L’atribució, els cinc punts individuals i el total de l’equip s’actualitzen atòmicament. Una invitació deixa de ser vàlida quan la campanya es tanca o es despublica. La invitació conserva identificadors i afiliació, sense incorporar nom, correu ni historial de l’estudiant.

## Compartició des de l’app

La secció d’invitacions és a **Perfil**. Cada campanya mostra un botó **Comparteix** i el diàleg ofereix WhatsApp i Instagram.

- **WhatsApp:** prepara un missatge amb l’enllaç personal.
- **Instagram:** copia immediatament l’enllaç i obre el compositor de Stories amb la imatge de la campanya. L’estudiant l’ha d’enganxar a l’adhesiu d’enllaç.
- **Codi manual:** el destinatari pot introduir el codi des de **Perfil → Tinc un codi d’invitació**.

La compilació incorpora l’App ID públic de Meta configurat al projecte. Es pot substituir amb la propietat Gradle `bloodbagMetaAppId` o la variable d’entorn `BLOODBAG_META_APP_ID`.

## Android App Links i pàgina d’invitació

El domini `bloodbag-project.web.app` pot associar-se al certificat de l’APK mitjançant `/.well-known/assetlinks.json`. L’eina PowerShell `tools/prepare-invitation-hosting.ps1` genera aquest fitxer a partir de la signatura de l’instal·lador.

La pàgina del repositori és HTML i CSS estàtic, sense JavaScript. Si el navegador manté la pàgina, s’hi explica com recuperar de l’adreça el codi de 22 caràcters que segueix `/i/` i introduir-lo a l’app. Aquesta versió estàtica no extreu el codi ni genera el botó personalitzat d’obertura que oferia l’antic script.

En Android es pot revisar l’associació a **Configuració → Aplicacions → BLOODBAG → Obre de manera predeterminada → Obre els enllaços compatibles**. Els navegadors integrats d’altres aplicacions poden mantenir la pàgina web encara que el domini estigui verificat.

## Classificacions

Les donacions i els referits actualitzen `leagueTeams` en la mateixa operació que els punts individuals. Tot l’alumnat d’un mateix grau i curs comparteix equip, amb una clau com `info-4`.

La vista per cursos utilitza els punts totals. La vista per graus ofereix la ponderació pel cens quan està disponible per als graus de la classificació; si és incomplet, mostra els totals. El cens correspon a matriculats del grau, no al nombre de comptes registrats a l’app.

## Exportacions

Les exportacions es generen a Android a partir de lectures del servidor de Firestore amb un compte d’administració verificat. Funcionen amb Spark i no requereixen Cloud Functions.

| Modalitat | Contingut | Protecció |
| --- | --- | --- |
| Resum CSV | Reserves actuals, donacions i punts agregats per campanya | Accés d’administració |
| ZIP complet | Set CSV: perfils, graus, campanyes, reserves actuals, punts, donacions i referits | Reautenticació i contrasenya del ZIP |

Des de la versió 1.1.9, l’arxiu complet és un ZIP estàndard amb tots set CSV xifrats individualment amb AES-256 mitjançant Zip4j. Es pot obrir amb un lector compatible, com 7-Zip o WinRAR. Els noms genèrics dels fitxers són visibles al directori del ZIP; el seu contingut està xifrat.

La contrasenya del ZIP ha de tenir entre 16 i 128 caràcters i ser diferent de la del compte. L’exportació exclou credencials, codis de donació, codis compartibles i registres d’auditoria.

### Límits i auditoria

Les lectures es paginen en blocs de fins a 500 documents i tenen límits globals de 25.000 documents i 8 MiB de dades seleccionades o CSV sense comprimir. Si se supera un límit, l’app retorna un error sense oferir fitxers parcials.

Les lectures de les diferents col·leccions no constitueixen una instantània atòmica. Per quadrar totals en un moment concret cal evitar escriptures concurrents durant l’exportació.

Abans d’oferir el fitxer, l’app confirma al servidor un registre d’auditoria amb l’administrador, la modalitat i l’hora de generació. L’exportació completa requereix una autenticació dels últims cinc minuts, validada amb l’hora del servidor. L’auditoria registra la generació del fitxer, no la finalització del desament al selector d’Android.

Els antics arxius `.bloodbag` pertanyen a versions anteriors i ja no es generen. L’eina JavaScript que els desxifrava també s’ha retirat.

## Desplegament i proves

Consulta [la guia de Firebase](FIREBASE.md) per preparar el Hosting, distingir les regles compatibles de les completes i iniciar els emuladors locals.

Les proves unitàries Kotlin i les instrumentades Android es conserven. Les proves instrumentades d’exportació requereixen dades específiques a l’entorn local; els antics generadors de dades i les proves Node ja no formen part del repositori.

Les captures utilitzades per documentar el prototipus mostren dades preparades per a la presentació. Els registres de donacions i els punts d’aquest escenari són ficticis.
