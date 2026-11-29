# Identitat visual — v1.0

La interfície s'ha revisat a partir de `guia_estil.pdf`, aportat per l'equip (manual d'identitat corporativa, gener de 2021), i de la [pàgina oficial d'imatge corporativa del TecnoCampus](https://www.tecnocampus.cat/universitat/imatge-corporativa-tecnocampus).

## Logotips

Recursos oficials universitaris en PNG, conservats sense retallar, recolorir ni alterar les proporcions:

- [Versió vertical TecnoCampus–UPF](https://www.tecnocampus.cat/sites/default/files/Imatge%20corporativa/01-logo-cat-cmyk-tcm-V.png): `app/src/main/res/drawable-nodpi/tecnocampus_upf.png`.
- [Versió horitzontal TecnoCampus–UPF](https://www.tecnocampus.cat/sites/default/files/Imatge%20corporativa/01-logo-cat-cmyk-tcm-H.png): `app/src/main/res/drawable-nodpi/tecnocampus_upf_horizontal.png`.
- Logo del Banc de Sang i Teixits aportat per l’equip com a `Logo_BST_2.png`: incorporat sense alterar els píxels a `app/src/main/res/drawable-nodpi/banc_de_sang.png`. El canvi de nom compleix les restriccions dels recursos Android. Es mostra a la dreta del header, en un espai de 116 × 34 dp amb `ContentScale.Fit`, sense retall ni recoloració, i amb descripció accessible «Banc de Sang i Teixits».

La versió horitzontal s'utilitza a les capçaleres estretes del mòbil. El component `CampusLogo` reserva un marge de protecció. El nom de Bloodbag apareix separat del logotip institucional; no es crea una nova composició ni es modifica la marca. Es manté la identificació del projecte com a treball acadèmic.

## Colors

El manual especifica Pantone 131 / CMYK 0–32–100–9 per a impressió, acompanyat de negre i gris 95%. Per a la interfície s'utilitza l'ocre digital `#F5AF03` publicat al CSS de la web oficial consultada el 12/11/2026; no es presenta com una conversió colorimètrica exacta del Pantone.

| Ús | Color |
| --- | --- |
| Botons principals, detalls i línies de secció | `#F5AF03` |
| Text principal, blocs destacats | `#1F1E21` |
| Text d'accent sobre fons clar | `#795600` |
| Superfícies | Blanc / `#F7F7F5` |
| Seleccions i avisos del campus | `#FFF4D6` |
| Text secundari | `#626166` |
| Accent de donació i errors | `#B5243E` |

L'ocre clar es combina amb text negre als botons. Els textos petits d'accent utilitzen ocre fosc per preservar el contrast. El verd identifica estats de confirmació. Els colors de les escoles no es fan servir com a colors dominants.

## Tipografia i composició

El manual proposa Jigsaw Light / Medium per als textos i reserva Jigsaw Stencil per als logotips. El PNG oficial ja incorpora les lletres de marca originals. No s'ha aportat una font Jigsaw amb llicència per distribuir-la dins d'una app: la interfície utilitza la família sans serif del sistema Android, amb pesos Light i Medium, com a alternativa funcional. No s'han extret fonts del PDF.

La composició prioritza blanc, alineació esquerra, marges regulars, títols lleugers i targetes amb cantonades discretes. El nom TecnoCampus es manté amb les majúscules normatives. Els identificadors tècnics i els noms dels edificis no canvien.

La revisió visual afecta la benvinguda, l'accés i el registre, els perfils, la lliga, les campanyes, els diàlegs, la navegació i la icona de Bloodbag. Les dades i el funcionament de Firebase es conserven.

## Stories de la v1.1.6

La imatge de campanya es genera a Android amb `StoryImage.kt` per al compositor d’Instagram. Té format 1080 × 1920, fons ocre `#F5AF03`, negre i blanc, la icona original de BLOODBAG i el PNG oficial horitzontal TecnoCampus–UPF sense recolorir ni deformar. El titular «El campus que dona vida.» es presenta en dues línies compactes i el lema és «Fem equip, donem vida.». La targeta mostra només el nom i el dia de la campanya. Queden 936 × 360 píxels completament lliures per a l’adhesiu d’enllaç real d’Instagram, entre la invitació i el peu institucional.

El renderitzat adapta la mida del títol al límit admès de 100 caràcters. `StoryImageTest` genera PNG amb el mateix flux que Instagram, comprova que la zona de l’adhesiu sigui uniforme i exporta la vista del diàleg reduït a dues accions. Les captures es conserven a `output/v1.1.6/`.

## Històric de validació de la v0.3

`assembleDebug`, `testDebugUnitTest` i `lintDebug` completats el 12/11/2026: 7 proves unitàries superades, 0 errors de Lint i 9 advertiments. Revisió visual de benvinguda, accés i classificació en un emulador Android 17. La benvinguda també s'ha revisat a 320 dp d'amplada i amb text al 130%: la il·lustració es retira per donar espai al titular. Les pantalles es poden desplaçar verticalment.

APK: `output/Bloodbag-Project-v0.3-debug.apk`. Compilació normal amb `FIREBASE_EMULATORS=false`. Captures a `output/corporate-v0.3/`; les xifres de les pantalles de demostració són fictícies. No s'han tornat a executar les proves de regles de Firebase en aquesta revisió visual, perquè no s'han modificat les regles ni l'accés a dades.
