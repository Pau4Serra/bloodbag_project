# Guió de presentació — Bloodbag Project v0.4

> Document històric de la v0.4. La v1.0 ha eliminat tots els modes de demostració de l’app i obre exclusivament l’accés de Firebase. Aquest guió no és aplicable a l’APK actual; consulta el README.

## Abans de presentar

Instal·la `output/Bloodbag-Project-v0.4-cursos-debug.apk` i obre **Explora la demostració**. Prem **Demo → Reinicia les dades de la demo**. Això prepara vuit estudiants ficticis, sis graus, cens de mostra, dues campanyes futures i un esborrany. Les dates es calculen de nou quan es reinicia, de manera que la presentació no depèn del novembre de 2026.

El perfil inicial és Pau Serra, de 4t curs d’Enginyeria Informàtica, amb zero punts. La lliga ja conté altres equips i una campanya anterior perquè el canvi sigui visible. Totes aquestes xifres són fictícies. No hi ha separació per grups A/B: Laia i Pol sumen junts a 2n curs d’Infermeria (330 punts inicials).

## Recorregut amb un únic mòbil

1. **Inici:** presenta el projecte i els totals del campus.
2. **Lliga:** mostra les dues classificacions, **Per graus** i **Per cursos**. Explica el cens ponderat per grau i els punts totals per curs.
3. **Perfil → Mostra el meu QR d’estudiant:** és un identificador per al personal de la campanya. No concedeix punts.
4. **Dona:** tria la campanya «El campus que dona vida», reserva les 10:00 i comprova la reserva.
5. **Admin:** entra al panell simulat. A **Resum**, mostra estudiants, reserves i cens. A **Campanyes**, mostra l’esborrany i el formulari de creació/publicació.
6. **Validació:** selecciona Pau Serra i la campanya reservada. Marca la confirmació de la donació i prem **Emet QR personal de donació**.
7. Mostra el QR de **165 punts**: 100 per donació + 50 per primera participació a la lliga + 15 per reserva.
8. Prem **Simula la lectura com a estudiant**. Es torna al perfil del destinatari i s’omple el codi; encara cal prémer **Valida**.
9. Comprova el missatge, l’historial, l’assistència de la reserva i les dues classificacions. Tanca i torna a obrir l’app si vols mostrar que les dades persisteixen; entra de nou a la demo.
10. Intenta comptabilitzar la mateixa campanya una altra vegada: es rebutja. Canvia d’estudiant des de **Demo** per explorar un altre equip.

El món de demostració és local a cada dispositiu. La lectura simulada permet completar el recorregut sense un segon mòbil. La càmera també funciona amb QR d’aquest mateix món, però un altre mòbil amb una demo independent no comparteix els codis emesos. Per presentar sincronització entre dispositius, utilitza els comptes reals de Firebase.

## Administració real

1. Obre el fitxer privat `output/activa-admin.local.html`, defineix una contrasenya pròpia de Bloodbag i verifica el correu. No cal proporcionar la contrasenya de Gmail.
2. A la benvinguda, prem **Entra amb el teu compte** i entra amb `2001pauserra@gmail.com`.
3. El rol administratiu de Firebase obre el panell automàticament. L’app exigeix verificació del correu.
4. Crea una campanya amb dades reals i publica-la. Introdueix el cens real quan estigui disponible.
5. Un estudiant amb correu institucional verificat crea el perfil i reserva una franja al seu mòbil.
6. El personal identifica l’estudiant amb el seu QR o selector, confirma la donació i emet el QR personal.
7. L’estudiant l’escaneja des de **Dona → Valida una donació**. Es consumeix una vegada, i els punts i la reserva s’actualitzen als dos dispositius.

No s’han publicat estudiants o campanyes fictícies al projecte real. El compte d’administració sol·licitat sí que s’ha creat al projecte real, amb enllaços d’activació personals i temporals.

## Abast

La reserva correspon a l’organització del campus. L’app no crea cites als sistemes del BST, no determina aptitud mèdica ni controla aforament màxim per franja. La confirmació de l’administrador és el pas humà que autoritza l’emissió del codi; reservar, mostrar el QR d’estudiant o escanejar un text arbitrari no concedeix punts.
