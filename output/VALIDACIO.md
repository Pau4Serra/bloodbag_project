# Validació de Bloodbag Project v0.1

Revisió del 11 de novembre de 2026.

## Compilació

`assembleDebug testDebugUnitTest lintDebug`: **correcte**.

- 7 proves unitàries executades, 0 fallades, 0 errors.
- Android Lint: 0 errors. Queden 7 avisos de versions més noves i preferències d’estil Kotlin; no s’han silenciat.
- APK debug generat i instal·lat en un Pixel 2 emulat amb Android API 37.
- Android 8.0 / API 26 és el mínim configurat. No s’ha fet una prova física en totes les versions compatibles.

## Comprovacions a l’emulador

| Recorregut | Resultat |
| --- | --- |
| Arrencada i entrada a la demo | Correcte |
| Registre de perfil local amb correu institucional | Correcte |
| Reinici de la demo i eliminació del perfil local | Correcte |
| Canvi entre classificació per graus i per classes | Correcte |
| Reserva local de la franja de les 10:00 | Correcte; 0 punts per reservar |
| Validació `DEMO-2026` amb primera donació i cita | Correcte; 100 + 50 + 15 = 165 punts |
| Reserva després de validar l’assistència | Completada; deixa de ser una reserva activa |
| Completar grup sanguini | Correcte; 175 punts acumulats |
| Tornar a canviar grup sanguini | Correcte; es manté en 175 punts |
| Tancar el procés i tornar a obrir l’app | Correcte; perfil, 175 punts i dades conservats |
| Tornar a bescanviar el mateix codi | Rebutjat amb missatge visible; punts sense canvis |

També s’han inspeccionat les captures de benvinguda, inici, classificacions, reserva, formulari, perfil i error de codi duplicat. S’han ajustat espaiats i colors dels diàlegs després de la primera revisió visual.

L’emulador tenia un tutorial del teclat per a llapis que interceptava l’entrada automàtica de text. S’ha desactivat durant la prova i s’ha restaurat la configuració en acabar. Les comprovacions funcionals s’han completat després de resoldre aquesta interferència de l’entorn de proves.

## Límits de la validació

No s’han provat integracions amb el BST, autenticació institucional, correus, dades compartides, notificacions o emissions de codis reals perquè no formen part d’aquesta versió local. L’obertura del navegador i del selector natiu de compartir està implementada; no s’ha enviat cap invitació ni s’ha fet cap reserva externa.

Les captures són a `screenshots/`. L’APK lliurat coincideix per SHA-256 amb el de la compilació revisada.
