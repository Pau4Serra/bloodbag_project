# Bloodbag Project

Primera versió nativa Android per a la lliga solidària del TecnoCampus. Interfície en català, Kotlin i Jetpack Compose. Nom escollit per l’equip: **Bloodbag Project**.

## Obrir a Android Studio

1. **File → Open** i selecciona aquesta carpeta `app` (la que conté `settings.gradle.kts`, no el subdirectori del mòdul).
2. Deixa que Gradle sincronitzi el projecte. Utilitza el JDK integrat d’Android Studio, versió 17 o superior.
3. Instal·la l’SDK **Android 36.1** i **Build Tools 36.0.0** si l’IDE ho demana.
4. Selecciona un emulador o mòbil amb **Android 8.0 / API 26** o superior i prem **Run ▶**.

El fitxer `local.properties` és local i està exclòs de Git. En un altre ordinador, Android Studio el regenerarà amb la seva ruta d’SDK.

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest lintDebug
```

APK generat: `app/build/outputs/apk/debug/app-debug.apk`. També es lliura una còpia de revisió a `output/Bloodbag-Project-v0.1-debug.apk`.

## Què pots provar

- **Benvinguda:** entrar directament a la demo amb el perfil fictici de Pau, o crear un perfil local amb nom, correu institucional, grau, curs i grup. El format del correu es valida; no hi ha autenticació ni verificació del correu.
- **Inici:** objectiu col·lectiu del campus, punts personals, posició de classe, resum de la lliga i propera campanya.
- **Lliga:** dues classificacions. Graus: punts acumulats / nombre de matriculats. Classes: punts absoluts. Els punts que guanyes actualitzen les dues classificacions.
- **Dona:** dues campanyes fictícies, selecció de franja, reserva local i cancel·lació. Només una reserva activa. Un botó separat obre els punts de donació reals del BST.
- **Validació:** introdueix **DEMO-2026**. Suma 100 punts, 50 extra si has indicat que mai havies donat i 15 si tenies reserva de la mateixa campanya. La reserva per si sola no suma punts. Es rebutgen codis desconeguts, reutilitzats i una segona validació de la mateixa campanya.
- **Perfil:** grup sanguini opcional, recompensa de 10 punts una única vegada, historial de moviments, insígnies i referència orientativa entre donacions.
- **Ambaixadors:** compartir una invitació amb el selector natiu d’Android. Compartir no dona punts. La verificació de referits i el bonus de 50 punts requereixen un servidor i no es simulen com si fossin reals.
- **Persistència:** perfil, reserves, punts, codis i insígnies es conserven en tancar l’app. `Perfil → Reinicia la demostració` permet esborrar les dades locals.

### Recorregut de revisió de 3 minuts

1. Entra a la demo i obre **Lliga**. Canvia entre **Per graus** i **Per classes**.
2. A **Dona**, reserva una franja de prova per al 26 de novembre.
3. A **Inici → Ja has fet el teu gest?**, introdueix `DEMO-2026`.
4. Comprova que tens **165 punts** i que la reserva s’ha completat.
5. A **Perfil**, completa el grup sanguini: passaràs a **175 punts**. Canviar-lo novament no tornarà a donar punts.
6. Torna a validar el mateix codi i comprova que es rebutja. Tanca i obre l’app per verificar la persistència.

## Abast de la v0.1

És un prototip acadèmic funcional **local**, amb indicació visible de demostració. Les campanyes, el cens, les donacions col·lectives i els punts d’altres equips són dades fictícies. No s’envien dades, cites ni donacions al TecnoCampus o al BST. L’app no demana permisos de càmera, ubicació ni notificacions, i no té permís d’Internet; només el navegador i el selector de compartir poden obrir serveis externs a petició de l’usuari.

No inclou encara: servidor, SSO o verificació institucional, rànquings compartits en temps real, aforament real, emissió de codis, escaneig QR, referits verificats, administració, notificacions push ni informació clínica o traçabilitat hospitalària. Aquestes integracions han de validar-se amb les entitats abans d’una prova real.

## Decisió sobre la informació de salut

El P104 proposa un `cooldown` de 90/120 dies. La web oficial del BST consultada l’11/11/2026 indica **un mínim de dos mesos entre donacions de sang**, amb límits anuals i valoració sanitària. Per això no es copia aquella regla ni es mostra un estat de «persona apta». El perfil mostra només una referència de dos mesos a partir de l’última validació fictícia, amb accés als criteris oficials. No es recull sexe biològic en aquesta versió.

Tampoc es mostra un recompte de «vides salvades» com si fos un resultat clínic verificat. Es compten donacions de demostració.

Font: [Donació de sang — Banc de Sang i Teixits](https://www.bancsang.net/ca/donacions/sang/). Reserves reals: [On donar](https://www.bancsang.net/ca/donacions/sang/on/).

## Disseny i fonts del projecte

Base visual: ocre inspirat en el Pantone 131 del TecnoCampus, vermell de donació, granat, blanc càlid i tipografia nativa Android. L’app té una marca pròpia provisional; les referències institucionals del peu es presenten en text, sense redibuixar logotips oficials.

Identitat: [Manual del TecnoCampus, gener 2021](https://www.tecnocampus.cat/sites/default/files/2022-08/Manual%20TecnoCampus%20-%20Gener%202021.pdf).

Documents aportats, utilitzats com a material de referència del producte:

- `P101_Exploració_grup_10.pdf`: relleu generacional, comunitat i gamificació.
- `P102 Repte BancSang Fitxa de concepte.pptx.pdf`: perfil, campanyes i competició.
- `P104_Repte_BancSang_Anàlisi_i_disseny.pdf`: classificacions ponderades, classes, codis, punts i ambaixadors.

## Estructura

```text
app/src/main/java/cat/tecnocampus/bloodbag/
  MainActivity.kt        Pantalles i navegació Compose
  ui/Design.kt          Colors, components, icones i il·lustració vectorial
  domain/Models.kt      Models i regles de la lliga, independents d’Android
  data/LocalStore.kt    Persistència local JSON / SharedPreferences
app/src/test/           Proves de punts, validacions i classificacions
```

Versions fixades: AGP 9.2.1, Gradle 9.4.1, Kotlin/Compose Compiler 2.2.10, Compose BOM 2026.02.01 i Activity Compose 1.13.0. AGP 9 incorpora Kotlin. [Compatibilitat oficial](https://developer.android.com/build/releases/agp-9-2-0-release-notes).

## Validació de la primera entrega

Compilació correcta, 7 proves unitàries passades i Android Lint sense errors. Provat en un Pixel 2 emulat: registre i esborrat locals, dues classificacions, reserva sense punts, validació de donació amb 165 punts, bonus de perfil fins a 175, conservació de les dades després de reiniciar i rebuig del codi duplicat. Les captures i l’informe detallat són a `output/` de la carpeta de treball.
