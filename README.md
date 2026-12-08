# Tirety

<img src="design/icon-512.png" alt="" width="96" height="96">

Neuf tirettes d’orgue, trois commutateurs et un fader de volume sur un téléphone Android. Le mode USB fonctionne directement avec le port MIDI de l’ordinateur. En Wi-Fi, Tirety se connecte au pont Windows en scannant son QR code.

_Android MIDI control surface with nine organ drawbars, three switches and a volume fader. USB works out of the box. For Wi-Fi, run the desktop bridge on the same local network._

## Première connexion en USB

1. Branchez le téléphone au PC avec un **câble USB de données**.
2. Sur le téléphone, choisissez **« MIDI »** dans la notification « Utiliser l'USB pour »
   (ou, une fois pour toutes : Options pour les développeurs → Configuration USB par défaut → MIDI).
3. Ouvrez Tirety : l'indicateur passe au **vert**.

Puis, une seule fois dans votre VST ou DAW, utilisez le **MIDI Learn** : bougez une tirette, le paramètre est assigné.

## Mapping CC par défaut

Le mapping par défaut suit les orgues **Hammond XK-3c / IK B-3X** (tirettes CC 12–20, Leslie CC 1,
percussion CC 36, vibrato CC 40, volume CC 11). Des profils sont intégrés pour **Native Instruments B4 / EVB3**
et **setBfree** (tirettes inversées incluses) ; chaque CC reste modifiable dans Réglages → Mapping MIDI.
Détails et sources : [docs/mapping-cc.md](docs/mapping-cc.md).

## Connexion Wi-Fi / Wi-Fi setup

1. Connectez le téléphone et le PC au même réseau. Ouvrez **Tirety.exe** sur le PC. Si Windows le demande, autorisez le pont sur le réseau privé.
2. Sur Android, touchez **Scanner le QR code du pont**, au premier lancement ou dans les réglages. Visez le QR code affiché sur le PC. Autorisez la caméra et, si Android le demande, le réseau local. Tirety mémorise cette connexion.
3. Dans votre logiciel musical, choisissez **Tirety** comme entrée MIDI. Choisissez aussi **Tirety** comme sortie pour que les contrôles du téléphone suivent le logiciel. L’indicateur vert confirme que le pont répond.

Le pont est un exécutable Windows x64 portable. Il crée le port virtuel avec Windows MIDI Services lorsque ce composant est actif. Sur un Windows plus ancien, dont Windows 10, il faut disposer de ports MIDI virtuels. Le pont Python reste disponible pour Linux et macOS. [Compatibilité et compilation](bridge/README.md)

_On Windows, open Tirety.exe and scan its QR code from the Android app. Both devices must share a trusted local network. On supported Windows 11 systems, select Tirety as the MIDI input and output in your DAW._

## Réception MIDI et presets

- **Suivre le synthé** permet aux tirettes et aux boutons de suivre les Control Change du canal et du mapping actifs. En USB, le périphérique doit aussi fournir un port de retour.
- **Transition douce** fait glisser les tirettes et le volume en 250 ms, 500 ms ou 1 s. Les boutons changent à mi-parcours. Touchez un contrôle pour reprendre la main.
- Les boutons **Leslie, Vibrato et Percussion** peuvent être placés à gauche ou à droite. Le volume reste à droite.

_MIDI input and smooth preset transitions are opt-in. USB, instant recall and switches on the right are the defaults for new and existing installations._

## Compatibilité testée

| Version | Environnement | Vérification |
| --- | --- | --- |
| 1.0 | Pixel 8 Pro, Android 17, Debian 13, Waterfall B3 | Contrôle MIDI USB. [Fiche MVP](docs/validation-mvp.md) |
| 1.2 | Debian 13, ALSA | Trajet UDP → port MIDI virtuel et retour. [Fiche v1.2](docs/validation-v1.2.md) |
| 1.3 | Émulateur Android 17, EXE x64 sous Wine, ports ALSA | Scan par caméra du QR affiché par l’EXE, connexion et mémorisation de la destination. Aller-retour de Control Change vérifié. |

La création des ports natifs par Windows MIDI Services reste à vérifier sur un PC Windows 11. Tirety 1.3 utilise un nouvel identifiant Android et s’installe à côté des versions 1.0 à 1.2. Les réglages et presets de l’ancienne application restent dans son stockage. [Icône dans le lanceur Android](design/screenshot-home.png)

## Confidentialité

En mode USB, l’application n’ouvre aucun socket réseau. Le mode Wi-Fi communique en UDP avec l’adresse et le port configurés. Il utilise les permissions Android `INTERNET` et `ACCESS_LOCAL_NETWORK`. Sur Android 17 et versions ultérieures, l’autorisation de réseau local est demandée au choix du Wi-Fi. Le pont est destiné à un réseau de confiance.

Le scanner décode le QR code sur le téléphone. Il utilise la caméra uniquement à la demande.

Aucun compte, aucune publicité, aucune télémétrie. _No network sockets in USB mode. Wi-Fi sends MIDI and heartbeats to the configured bridge. No accounts, advertising or analytics._

## Développement

```bash
./gradlew testDebugUnitTest          # tests de logique (sans téléphone)
./gradlew connectedDebugAndroidTest  # tests d'interface (téléphone branché)
./gradlew assembleDebug              # APK de debug
bridge/windows/build.sh              # EXE Windows x64 avec MinGW-w64
python3 -m unittest discover -s bridge -v   # pont et sockets UDP locaux
```

[Contribuer au projet](CONTRIBUTING.md) · [Licence MIT](LICENSE)

Les quatre icônes d’interface proviennent de Google Material Icons, distribuées sous licence Apache 2.0. [Material Icons](https://fonts.google.com/icons) · [Licence des icônes](app/src/main/assets/licenses/material-icons.txt)

Le scanner Android utilise ZXing Android Embedded et ZXing Core sous licence Apache 2.0. [JourneyApps](https://github.com/journeyapps/zxing-android-embedded) · [ZXing](https://github.com/zxing/zxing)
