# Validació Firebase — Bloodbag Project v0.2

Data: 12 de novembre de 2026.

## Configuració real comprovada

- Projecte `bloodbag-project`, administrat mitjançant Firebase CLI amb `pserrac@edu.tecnocampus.cat`.
- Authentication amb correu i contrasenya habilitat. L'app exigeix verificació del correu institucional.
- Firestore Standard a `europe-southwest1` (Madrid), amb quota gratuïta habilitada.
- Regles desplegades coincidents amb el fitxer local; lectura anònima denegada en una comprovació remota.
- Configuració Android a `app/google-services.json`, exclosa de Git. Dependències i compilador Kotlin compatibles.
- Sis graus inicials amb cens zero, mostrat com a pendent. Cap campanya fictícia publicada.

## Verificació

- Compilació normal `assembleDebug` completada, amb `FIREBASE_EMULATORS=false`.
- 7 proves unitàries: sense errors.
- 11 proves de regles amb Firestore Emulator: superades. Inclouen privacitat, dominis institucionals, punts autoritzats, reserves, caducitat i prevenció de reutilització dels codis.
- 1 prova nativa completa amb Android 17 i emuladors Firebase: superada. Cobreix inici de sessió, verificació del correu, creació de perfil, reserva, validació de 165 punts, persistència després de recrear l'activitat, classificació, rebuig de duplicats i tancament de sessió.
- Lint: 0 errors, 9 advertiments.
- `git diff --check`: sense errors de format.

Les proves utilitzen exclusivament `demo-bloodbag` en emuladors locals. No han creat estudiants, donacions ni reserves de prova al projecte real. No s'ha comprovat l'entrega d'un correu real ni l'execució en un mòbil físic.

## APK lliurat

`Bloodbag-Project-v0.2-debug.apk` (compilació de desenvolupament connectada al projecte real).

SHA-256:

```text
173B9C0502F3C6064770E7C9768880F7B9A19A10AC98E860A28FDDF2569CBD19
```

## Dades pendents de l'organització

Cal introduir el cens oficial dels graus i les campanyes reals amb dates i franges. Les reserves es desen per a l'organització del campus; no generen cites al sistema del BST. Aquesta versió no gestiona l'aforament màxim per franja.

El procediment d'administració i d'emissió dels codis personals és a `docs/FIREBASE.md`. Els canvis d'aquesta versió encara no s'han publicat a GitHub.
